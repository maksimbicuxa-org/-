package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.audio.ProceduralHorrorAudio
import com.example.game.model.DenisState
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.InteractableItem
import com.example.game.model.InteractableType
import com.example.game.model.LightKind
import com.example.game.model.LockerSpot
import com.example.game.model.TrackerBlip
import com.example.game.model.Vec3
import com.example.game.world.FactoryMap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class FactoryGlRenderer(
    private val map: FactoryMap,
    private val audio: ProceduralHorrorAudio,
    private val onHudUpdate: (GameHudState) -> Unit,
    private val onHapticPulse: (Long) -> Unit
) : GLSurfaceView.Renderer {

    private val textures = ProceduralTextures()
    private val cutscene = CutsceneDirector(map)

    // GL Programs
    private var worldProg = 0
    private var spriteProg = 0
    private var solidProg = 0

    // World shader handles
    private var wPos = 0; private var wNorm = 0; private var wUv = 0
    private var wMvp = 0; private var wModel = 0; private var wAlbedo = 0
    private var wCamPos = 0; private var wFlashPos = 0; private var wFlashDir = 0; private var wFlashInt = 0
    private var wExposure = 0; private var wTime = 0; private var wDanger = 0; private var wQuality = 0
    private var wRough = 0; private var wEmissive = 0; private var wFogColor = 0; private var wFogDensity = 0
    private var wLightPos = 0; private var wLightCol = 0; private var wLightRad = 0
    private var wDenisPos = 0; private var wDenisDir = 0; private var wDenisStr = 0

    // Sprite shader handles
    private var sPos = 0; private var sCol = 0; private var sSize = 0
    private var sVp = 0; private var sTex = 0

    // Solid shader handles
    private var cPos = 0; private var cNorm = 0; private var cMvp = 0; private var cModel = 0
    private var cColor = 0; private var cEmissive = 0; private var cCamPos = 0; private var cFogColor = 0; private var cFogDensity = 0

    // Static Meshes
    private lateinit var meshConcreteWalls: GlMesh
    private lateinit var meshSteelWalls: GlMesh
    private lateinit var meshFurnaces: GlMesh
    private lateinit var meshPillars: GlMesh
    private lateinit var meshFloor: GlMesh
    private lateinit var meshCeiling: GlMesh
    private lateinit var meshLockers: GlMesh
    private lateinit var meshUnitBox: GlMesh

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    // Pre-allocated light uniform arrays
    private val lightPosArr = FloatArray(24)
    private val lightColArr = FloatArray(24)
    private val lightRadArr = FloatArray(8)

    // Particle pool (sparks + steam + dust)
    private class Particle {
        var x = 0f; var y = 0f; var z = 0f
        var vx = 0f; var vy = 0f; var vz = 0f
        var life = 0f; var maxLife = 1f
        var size = 10f
        var r = 1f; var g = 1f; var b = 1f; var a = 1f
        var isSpark = false
    }
    private val maxParticles = 140
    private val particles = Array(maxParticles) { Particle() }
    private lateinit var particlePosBuf: FloatBuffer
    private lateinit var particleColBuf: FloatBuffer
    private lateinit var particleSizeBuf: FloatBuffer
    private val particlePosArr = FloatArray(maxParticles * 3)
    private val particleColArr = FloatArray(maxParticles * 4)
    private val particleSizeArr = FloatArray(maxParticles)

    // Viewport
    private var viewWidth = 1280
    private var viewHeight = 720

    // Input state (written from UI thread)
    @Volatile var moveForward = 0f
    @Volatile var moveStrafe = 0f
    @Volatile private var pendingLookYaw = 0f
    @Volatile private var pendingLookPitch = 0f
    @Volatile private var sprintHeld = false
    @Volatile private var crouchToggle = false
    @Volatile private var flashlightRequested = true
    @Volatile private var settings = GameSettings()
    @Volatile private var phase = GamePhase.MENU
    @Volatile private var trackerOpen = true
    @Volatile private var bestTimeSeconds: Int? = null

    private var interactQueued = false
    private var shoutQueued = false
    private var pauseToggleQueued = false
    private var pendingCommand: (() -> Unit)? = null

    // Timing & simulation
    private var lastFrameNs = 0L
    private var totalTime = 0f
    private var elapsedGameSec = 0f
    private var hudEmitTimer = 0f
    private var cutsceneTime = 0f
    private var sparkTimer = 0f

    // Player state
    private var playerX = map.playerSpawn.x
    private var playerY = 1.68f
    private var playerZ = map.playerSpawn.z
    private var playerYawDeg = 0f // 0 = facing North (-Z)
    private var playerPitchDeg = 0f
    private var headBobPhase = 0f
    private var stepDistAccum = 0f
    private var stamina = 1f
    private var battery = 1f
    private var hidingLocker: LockerSpot? = null
    private var savedOutsideX = 0f
    private var savedOutsideZ = 0f
    private var noiseLevel = 0f
    private var shoutCooldown = 0f
    private var timesHided = 0
    private var shoutsUsed = 0
    private var caughtCount = 0

    // World interactables
    private var items = map.createInteractables().toMutableList()
    private var powerRestored = false
    private var lastZoneName = "ЮЖНАЯ ПРОХОДНАЯ"
    private var zoneBannerText: String? = null
    private var zoneBannerTimer = 0f
    private var subtitleText: String? = null
    private var subtitleTimer = 0f
    private var flashOverlayAlpha = 0f
    private var lockerSlitVisual = 0f

    // Denis AI state
    private var denisX = map.denisSpawn.x
    private var denisZ = map.denisSpawn.z
    private var denisYawDeg = 180f
    private var denisHeadYawOffset = 0f
    private var denisWalkPhase = 0f
    private var denisStepAccum = 0f
    private var denisState = DenisState.PATROL
    private var denisTargetX = map.cellCenterX(12)
    private var denisTargetZ = map.cellCenterZ(24)
    private var denisStateTimer = 0f
    private var denisSightMemory = 0f
    private var denisPatrolIdx = 0
    private var denisPathTimer = 0f
    private var denisNextWaypoint: Vec3? = null
    private var denisSawHideLockerId: String? = null

    // Motion tracker radar
    private var trackerSweepDeg = 0f
    private var trackerPingTimer = 0f
    private var lastTrackerBlip: TrackerBlip? = null
    private var blipFade = 0f

    // Public control API called from ViewModel / UI
    fun addLookDelta(dx: Float, dy: Float) {
        val sens = 0.16f * settings.lookSensitivity
        pendingLookYaw -= dx * sens
        val dir = if (settings.invertY) 1f else -1f
        pendingLookPitch += dy * sens * dir
    }

    fun setSprint(held: Boolean) {
        sprintHeld = held
    }

    fun toggleCrouch() {
        crouchToggle = !crouchToggle
    }

    fun toggleFlashlight() {
        if (battery > 0.02f) {
            flashlightRequested = !flashlightRequested
            audio.play(ProceduralHorrorAudio.SoundType.FLASH_CLICK, gain = 0.8f)
        }
    }

    fun toggleTracker() {
        trackerOpen = !trackerOpen
        audio.play(ProceduralHorrorAudio.SoundType.FLASH_CLICK, gain = 0.45f, pitch = 1.4f)
    }

    fun triggerInteract() {
        interactQueued = true
    }

    fun triggerShout() {
        shoutQueued = true
    }

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
        trackerOpen = newSettings.showTracker
    }

    fun setBestTime(sec: Int?) {
        bestTimeSeconds = sec
    }

    fun startCutscene() {
        pendingCommand = {
            resetWorldState()
            cutsceneTime = 0f
            phase = GamePhase.CUTSCENE
            flashOverlayAlpha = 0.8f
        }
    }

    fun skipCutsceneToPlay() {
        pendingCommand = {
            resetWorldState()
            phase = GamePhase.PLAYING
            flashOverlayAlpha = 0.45f
            lockerSlitVisual = 0f
            showSubtitle("Найди 3 предохранителя: Котельная, РМЦ и Насосная.", 5.0f)
            audio.play(ProceduralHorrorAudio.SoundType.FLASH_CLICK, gain = 0.9f)
        }
    }

    fun startDirectPlay() {
        pendingCommand = {
            resetWorldState()
            phase = GamePhase.PLAYING
            flashOverlayAlpha = 0.35f
            showSubtitle("Тише... Денис где-то в цеху. Включай детектор и ищи предохранители.", 4.8f)
        }
    }

    fun pauseGame() {
        if (phase == GamePhase.PLAYING || phase == GamePhase.CUTSCENE) {
            phase = GamePhase.PAUSED
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
            lastFrameNs = 0L
        }
    }

    fun returnToMenu() {
        pendingCommand = {
            phase = GamePhase.MENU
            lockerSlitVisual = 0f
            subtitleText = null
            zoneBannerText = null
        }
    }

    private fun resetWorldState() {
        playerX = map.playerSpawn.x
        playerZ = map.playerSpawn.z
        playerY = 1.68f
        playerYawDeg = 0f
        playerPitchDeg = 0f
        stamina = 1f
        battery = 1f
        flashlightRequested = true
        crouchToggle = false
        sprintHeld = false
        hidingLocker = null
        noiseLevel = 0f
        shoutCooldown = 0f
        elapsedGameSec = 0f
        timesHided = 0
        shoutsUsed = 0
        powerRestored = false
        items = map.createInteractables().toMutableList()
        lastZoneName = map.getZoneName(playerX, playerZ)
        zoneBannerText = lastZoneName
        zoneBannerTimer = 3.2f
        lockerSlitVisual = 0f

        denisX = map.denisSpawn.x
        denisZ = map.denisSpawn.z
        denisYawDeg = 180f
        denisState = DenisState.PATROL
        denisPatrolIdx = 0
        val firstGoal = map.patrolCells[0]
        denisTargetX = map.cellCenterX(firstGoal.first)
        denisTargetZ = map.cellCenterZ(firstGoal.second)
        denisSightMemory = 0f
        denisStateTimer = 0f
        denisSawHideLockerId = null
        denisNextWaypoint = null
        denisPathTimer = 0f
        blipFade = 0f
        lastTrackerBlip = null
    }

    private fun showSubtitle(text: String, duration: Float) {
        subtitleText = text
        subtitleTimer = duration
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.024f, 0.035f, 0.047f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        textures.initAll()
        buildShaders()
        buildWorldGeometry()
        initParticles()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        updateProjection(62f)
    }

    private fun updateProjection(fovDeg: Float) {
        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, fovDeg, aspect, 0.15f, 115f)
    }

    private fun buildShaders() {
        worldProg = linkProgram(FactoryShaders.WORLD_VERTEX, FactoryShaders.WORLD_FRAGMENT)
        wPos = GLES20.glGetAttribLocation(worldProg, "aPosition")
        wNorm = GLES20.glGetAttribLocation(worldProg, "aNormal")
        wUv = GLES20.glGetAttribLocation(worldProg, "aTexCoord")
        wMvp = GLES20.glGetUniformLocation(worldProg, "uMVP")
        wModel = GLES20.glGetUniformLocation(worldProg, "uModel")
        wAlbedo = GLES20.glGetUniformLocation(worldProg, "uAlbedo")
        wCamPos = GLES20.glGetUniformLocation(worldProg, "uCamPos")
        wFlashPos = GLES20.glGetUniformLocation(worldProg, "uFlashPos")
        wFlashDir = GLES20.glGetUniformLocation(worldProg, "uFlashDir")
        wFlashInt = GLES20.glGetUniformLocation(worldProg, "uFlashIntensity")
        wExposure = GLES20.glGetUniformLocation(worldProg, "uExposure")
        wTime = GLES20.glGetUniformLocation(worldProg, "uTime")
        wDanger = GLES20.glGetUniformLocation(worldProg, "uDanger")
        wQuality = GLES20.glGetUniformLocation(worldProg, "uQuality")
        wRough = GLES20.glGetUniformLocation(worldProg, "uRoughness")
        wEmissive = GLES20.glGetUniformLocation(worldProg, "uEmissive")
        wFogColor = GLES20.glGetUniformLocation(worldProg, "uFogColor")
        wFogDensity = GLES20.glGetUniformLocation(worldProg, "uFogDensity")
        wLightPos = GLES20.glGetUniformLocation(worldProg, "uLightPos[0]").takeIf { it >= 0 }
            ?: GLES20.glGetUniformLocation(worldProg, "uLightPos")
        wLightCol = GLES20.glGetUniformLocation(worldProg, "uLightColor[0]").takeIf { it >= 0 }
            ?: GLES20.glGetUniformLocation(worldProg, "uLightColor")
        wLightRad = GLES20.glGetUniformLocation(worldProg, "uLightRadius[0]").takeIf { it >= 0 }
            ?: GLES20.glGetUniformLocation(worldProg, "uLightRadius")
        wDenisPos = GLES20.glGetUniformLocation(worldProg, "uDenisLightPos")
        wDenisDir = GLES20.glGetUniformLocation(worldProg, "uDenisLightDir")
        wDenisStr = GLES20.glGetUniformLocation(worldProg, "uDenisLightStrength")

        spriteProg = linkProgram(FactoryShaders.SPRITE_VERTEX, FactoryShaders.SPRITE_FRAGMENT)
        sPos = GLES20.glGetAttribLocation(spriteProg, "aPosition")
        sCol = GLES20.glGetAttribLocation(spriteProg, "aColor")
        sSize = GLES20.glGetAttribLocation(spriteProg, "aSize")
        sVp = GLES20.glGetUniformLocation(spriteProg, "uViewProj")
        sTex = GLES20.glGetUniformLocation(spriteProg, "uSpriteTex")

        solidProg = linkProgram(FactoryShaders.SOLID_VERTEX, FactoryShaders.SOLID_FRAGMENT)
        cPos = GLES20.glGetAttribLocation(solidProg, "aPosition")
        cNorm = GLES20.glGetAttribLocation(solidProg, "aNormal")
        cMvp = GLES20.glGetUniformLocation(solidProg, "uMVP")
        cModel = GLES20.glGetUniformLocation(solidProg, "uModel")
        cColor = GLES20.glGetUniformLocation(solidProg, "uColor")
        cEmissive = GLES20.glGetUniformLocation(solidProg, "uEmissive")
        cCamPos = GLES20.glGetUniformLocation(solidProg, "uCamPos")
        cFogColor = GLES20.glGetUniformLocation(solidProg, "uFogColor")
        cFogDensity = GLES20.glGetUniformLocation(solidProg, "uFogDensity")
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vs)
        GLES20.glAttachShader(p, fs)
        GLES20.glLinkProgram(p)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    private fun buildWorldGeometry() {
        val concrete = MeshBuilder()
        val steel = MeshBuilder()
        val furnaces = MeshBuilder()
        val pillars = MeshBuilder()
        val floor = MeshBuilder()
        val ceiling = MeshBuilder()
        val lockers = MeshBuilder()

        val cs = map.cellSize
        val wh = map.wallHeight

        for (z in 0 until map.height) {
            for (x in 0 until map.width) {
                val tile = map.grid[z][x]
                val x0 = x * cs; val x1 = x0 + cs
                val z0 = z * cs; val z1 = z0 + cs
                if (tile == 0) {
                    // Floor quad (+Y normal)
                    floor.addQuad(x0, 0f, z1, 0f, 1.5f, x1, 0f, z1, 1.5f, 1.5f, x1, 0f, z0, 1.5f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                    // Ceiling quad (-Y normal)
                    ceiling.addQuad(x0, wh, z0, 0f, 1.0f, x1, wh, z0, 1.0f, 1.0f, x1, wh, z1, 1.0f, 0f, x0, wh, z1, 0f, 0f, 0f, -1f, 0f)
                } else {
                    val target = when (tile) {
                        2 -> steel
                        3 -> furnaces
                        4 -> pillars
                        else -> concrete
                    }
                    if (tile == 4) {
                        // Slim chamfered support pillar centered inside cell + floor/ceiling around it!
                        floor.addQuad(x0, 0f, z1, 0f, 1.5f, x1, 0f, z1, 1.5f, 1.5f, x1, 0f, z0, 1.5f, 0f, x0, 0f, z0, 0f, 0f, 0f, 1f, 0f)
                        ceiling.addQuad(x0, wh, z0, 0f, 1.0f, x1, wh, z0, 1.0f, 1.0f, x1, wh, z1, 1.0f, 0f, x0, wh, z1, 0f, 0f, 0f, -1f, 0f)
                        target.addBox(x0 + cs * 0.5f, wh * 0.5f, z0 + cs * 0.5f, 1.15f, wh, 1.15f, 1f, 1f)
                    } else {
                        // Emit only exposed wall faces for blazingly fast FPS
                        if (!map.isSolid(x, z + 1)) {
                            target.addQuad(x0, 0f, z1, 0f, 1f, x1, 0f, z1, 1f, 1f, x1, wh, z1, 1f, 0f, x0, wh, z1, 0f, 0f, 0f, 0f, 1f)
                        }
                        if (!map.isSolid(x, z - 1)) {
                            target.addQuad(x1, 0f, z0, 0f, 1f, x0, 0f, z0, 1f, 1f, x0, wh, z0, 1f, 0f, x1, wh, z0, 0f, 0f, 0f, 0f, -1f)
                        }
                        if (!map.isSolid(x + 1, z)) {
                            target.addQuad(x1, 0f, z1, 0f, 1f, x1, 0f, z0, 1f, 1f, x1, wh, z0, 1f, 0f, x1, wh, z1, 0f, 0f, 1f, 0f, 0f)
                        }
                        if (!map.isSolid(x - 1, z)) {
                            target.addQuad(x0, 0f, z0, 0f, 1f, x0, 0f, z1, 1f, 1f, x0, wh, z1, 1f, 0f, x0, wh, z0, 0f, 0f, -1f, 0f, 0f)
                        }
                    }
                }
            }
        }

        // Hiding lockers placed along corridors
        for (l in map.lockers) {
            lockers.addBox(l.pos.x, 1.15f, l.pos.z, 0.96f, 2.3f, 0.72f)
        }

        meshConcreteWalls = concrete.build()
        meshSteelWalls = steel.build()
        meshFurnaces = furnaces.build()
        meshPillars = pillars.build()
        meshFloor = floor.build()
        meshCeiling = ceiling.build()
        meshLockers = lockers.build()
        meshUnitBox = MeshBuilder.unitBox()
    }

    private fun initParticles() {
        particlePosBuf = ByteBuffer.allocateDirect(maxParticles * 3 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        particleColBuf = ByteBuffer.allocateDirect(maxParticles * 4 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        particleSizeBuf = ByteBuffer.allocateDirect(maxParticles * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in particles.indices) {
            respawnAmbientParticle(particles[i], i)
        }
    }

    private fun respawnAmbientParticle(p: Particle, idx: Int) {
        if (idx < 45) {
            // Dust motes floating softly near player
            p.isSpark = false
            p.x = playerX + (Random.nextFloat() - 0.5f) * 18f
            p.y = 0.4f + Random.nextFloat() * 3.4f
            p.z = playerZ + (Random.nextFloat() - 0.5f) * 18f
            p.vx = (Random.nextFloat() - 0.5f) * 0.25f
            p.vy = 0.08f + Random.nextFloat() * 0.14f
            p.vz = (Random.nextFloat() - 0.5f) * 0.25f
            p.maxLife = 4f + Random.nextFloat() * 4f
            p.life = Random.nextFloat() * p.maxLife
            p.size = 24f + Random.nextFloat() * 34f
            p.r = 0.65f; p.g = 0.78f; p.b = 0.85f; p.a = 0.22f
        } else if (idx < 95) {
            // Volumetric steam plumes rising from factory vents
            val vent = map.steamVents[idx % map.steamVents.size]
            p.isSpark = false
            p.x = vent.x + (Random.nextFloat() - 0.5f) * 1.1f
            p.y = vent.y
            p.z = vent.z + (Random.nextFloat() - 0.5f) * 1.1f
            p.vx = (Random.nextFloat() - 0.5f) * 0.35f
            p.vy = 0.85f + Random.nextFloat() * 0.75f
            p.vz = (Random.nextFloat() - 0.5f) * 0.35f
            p.maxLife = 2.6f + Random.nextFloat() * 2.4f
            p.life = Random.nextFloat() * p.maxLife
            p.size = 180f + Random.nextFloat() * 140f
            p.r = 0.45f; p.g = 0.56f; p.b = 0.62f; p.a = 0.20f
        } else {
            // Welding / short-circuit sparks bursting down from broken cabinets
            val emit = map.sparkEmitters[idx % map.sparkEmitters.size]
            p.isSpark = true
            p.x = emit.x + (Random.nextFloat() - 0.5f) * 0.35f
            p.y = emit.y + (Random.nextFloat() - 0.5f) * 0.35f
            p.z = emit.z + (Random.nextFloat() - 0.5f) * 0.35f
            p.vx = (Random.nextFloat() - 0.5f) * 3.2f
            p.vy = 0.4f + Random.nextFloat() * 2.2f
            p.vz = (Random.nextFloat() - 0.5f) * 3.2f
            p.maxLife = 0.65f + Random.nextFloat() * 0.85f
            p.life = Random.nextFloat() * p.maxLife
            p.size = 28f + Random.nextFloat() * 24f
            p.r = 1.0f; p.g = 0.68f + Random.nextFloat() * 0.28f; p.b = 0.22f; p.a = 0.95f
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val cmd = pendingCommand
        if (cmd != null) {
            pendingCommand = null
            cmd()
        }

        val now = System.nanoTime()
        val dt = if (lastFrameNs == 0L) 0.016f else ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        totalTime += dt

        // Update flash fade & subtitle
        flashOverlayAlpha = (flashOverlayAlpha - dt * 1.4f).coerceAtLeast(0f)
        if (zoneBannerTimer > 0f) {
            zoneBannerTimer -= dt
            if (zoneBannerTimer <= 0f) zoneBannerText = null
        }
        if (subtitleTimer > 0f) {
            subtitleTimer -= dt
            if (subtitleTimer <= 0f) subtitleText = null
        }
        if (shoutCooldown > 0f) shoutCooldown = (shoutCooldown - dt).coerceAtLeast(0f)

        var camX = playerX
        var camY = playerY
        var camZ = playerZ
        var lookAtX = playerX
        var lookAtY = playerY
        var lookAtZ = playerZ - 1f
        var flashInt = 0f
        var dangerVisual = 0f
        var sirenAudio = 0f
        var fov = 64f
        var activeAudio = false

        when (phase) {
            GamePhase.MENU -> {
                // Live moody background tour when menu renders behind glass
                val sweep = sin(totalTime * 0.22f)
                camX = map.cellCenterX(12) + sweep * 2.2f
                camY = 2.0f
                camZ = map.cellCenterZ(26)
                lookAtX = map.cellCenterX(12) - sweep * 1.4f
                lookAtY = 1.6f
                lookAtZ = map.cellCenterZ(18)
                denisX = map.cellCenterX(12)
                denisZ = map.cellCenterZ(18)
                denisYawDeg = 0f
                denisHeadYawOffset = sin(totalTime * 0.7f) * 20f
                flashInt = 0f
                fov = 58f
                activeAudio = false
            }

            GamePhase.CUTSCENE -> {
                cutsceneTime += dt
                val cf = cutscene.evaluate(cutsceneTime)
                camX = cf.camPos.x; camY = cf.camPos.y; camZ = cf.camPos.z
                lookAtX = cf.lookAt.x; lookAtY = cf.lookAt.y; lookAtZ = cf.lookAt.z
                fov = cf.fov
                flashInt = cf.flashIntensity
                denisX = cf.denisPos.x; denisZ = cf.denisPos.z
                denisYawDeg = cf.denisYawDeg
                denisHeadYawOffset = cf.denisHeadYawOffset
                denisWalkPhase += dt * 4.2f
                subtitleText = if (settings.showSubtitles) cf.subtitle else null
                subtitleTimer = 1f
                sirenAudio = cf.sirenBoost
                dangerVisual = cf.dangerBoost
                lockerSlitVisual = cf.lockerSlitAlpha
                if (cf.flashBang > flashOverlayAlpha) flashOverlayAlpha = cf.flashBang
                activeAudio = true

                // Footsteps & spark crackle during cutscene
                if (cutsceneTime > 10.5f && cutsceneTime < 21.5f) {
                    denisStepAccum += dt
                    if (denisStepAccum > 0.75f) {
                        denisStepAccum = 0f
                        audio.play(ProceduralHorrorAudio.SoundType.DENIS_STEP, gain = 0.65f, pitch = 0.9f + Random.nextFloat() * 0.2f)
                    }
                }
                if (cf.finished) {
                    resetWorldState()
                    phase = GamePhase.PLAYING
                    flashOverlayAlpha = 0.45f
                    showSubtitle("Найди 3 предохранителя: Котельная, РМЦ и Насосная.", 5.0f)
                }
            }

            GamePhase.PLAYING -> {
                elapsedGameSec += dt
                activeAudio = true
                updatePlayer(dt)
                updateDenisAI(dt)
                updateMotionTracker(dt)
                val dist = hypot(denisX - playerX, denisZ - playerZ)
                dangerVisual = when {
                    denisState == DenisState.HUNT -> (1.0f - (dist / 28f)).coerceIn(0.45f, 1f)
                    dist < 16f -> ((16f - dist) / 16f) * 0.65f
                    else -> 0f
                }
                sirenAudio = if (denisState == DenisState.HUNT) 0.55f else if (powerRestored) 0.25f else 0f

                // Camera with smooth head-bob & panic sway
                val bobY = if (!crouchToggle && hidingLocker == null && (abs(moveForward) > 0.1f || abs(moveStrafe) > 0.1f)) {
                    sin(headBobPhase) * (if (sprintHeld) 0.085f else 0.042f)
                } else 0f
                val bobSide = if (hidingLocker == null) cos(headBobPhase * 0.5f) * 0.02f * dangerVisual else 0f
                val shake = if (denisState == DenisState.HUNT && dist < 12f) sin(totalTime * 34f) * 0.028f else 0f
                val yawRad = Math.toRadians(playerYawDeg.toDouble())
                val pitchRad = Math.toRadians(playerPitchDeg.toDouble())
                camX = playerX + (cos(yawRad).toFloat() * bobSide) + shake
                camY = playerY + bobY + shake
                camZ = playerZ + (sin(yawRad).toFloat() * bobSide)
                val fx = -sin(yawRad).toFloat() * cos(pitchRad).toFloat()
                val fy = sin(pitchRad).toFloat()
                val fz = -cos(yawRad).toFloat() * cos(pitchRad).toFloat()
                lookAtX = camX + fx
                lookAtY = camY + fy
                lookAtZ = camZ + fz
                fov = if (sprintHeld && stamina > 0.08f && hidingLocker == null) 71f else 64f

                val flicker = if (battery < 0.22f && sin(totalTime * 27f) > 0.55f) 0.25f else 1f
                flashInt = if (flashlightRequested && battery > 0.01f && hidingLocker == null) {
                    (0.55f + battery * 0.65f) * flicker
                } else 0f
            }

            GamePhase.PAUSED, GamePhase.ESCAPED -> {
                val yawRad = Math.toRadians(playerYawDeg.toDouble())
                val pitchRad = Math.toRadians(playerPitchDeg.toDouble())
                lookAtX = camX - sin(yawRad).toFloat() * cos(pitchRad).toFloat()
                lookAtY = camY + sin(pitchRad).toFloat()
                lookAtZ = camZ - cos(yawRad).toFloat() * cos(pitchRad).toFloat()
                dangerVisual = if (denisState == DenisState.HUNT) 0.4f else 0f
                activeAudio = false
            }

            GamePhase.CAUGHT -> {
                // Dramatic jumpscare camera locked directly onto Denis's glowing amber visor!
                activeAudio = true
                dangerVisual = 1f
                val dx = denisX - playerX
                val dz = denisZ - playerZ
                val len = hypot(dx, dz).coerceAtLeast(0.01f)
                camX = denisX - (dx / len) * 1.45f + sin(totalTime * 38f) * 0.06f
                camY = 1.62f + cos(totalTime * 31f) * 0.05f
                camZ = denisZ - (dz / len) * 1.45f
                lookAtX = denisX
                lookAtY = 1.72f
                lookAtZ = denisZ
                flashInt = 0.65f
                fov = 52f
            }
        }

        // Update ambient spark audio bursts occasionally
        sparkTimer += dt
        if (sparkTimer > 3.6f) {
            sparkTimer = 0f
            if (phase == GamePhase.PLAYING || phase == GamePhase.CUTSCENE) {
                val nearestSpark = map.sparkEmitters.minOf { it.distXZ(camX, camZ) }
                if (nearestSpark < 18f) {
                    audio.play(ProceduralHorrorAudio.SoundType.SPARK, gain = ((18f - nearestSpark) / 18f) * 0.55f)
                }
            }
        }

        val denisDist = hypot(denisX - playerX, denisZ - playerZ)
        val denisProx = ((24f - denisDist) / 24f).coerceIn(0f, 1f)
        audio.updateState(settings.volume, dangerVisual, if (phase == GamePhase.PLAYING) denisProx else 0f, sirenAudio, activeAudio)

        updateParticles(dt)
        updateProjection(fov)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookAtX, lookAtY, lookAtZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        renderScene(camX, camY, camZ, lookAtX - camX, lookAtY - camY, lookAtZ - camZ, flashInt, dangerVisual)

        hudEmitTimer += dt
        if (hudEmitTimer >= 0.05f) {
            hudEmitTimer = 0f
            emitHud(dangerVisual)
        }
    }

    private fun updatePlayer(dt: Float) {
        // Apply look deltas
        playerYawDeg = (playerYawDeg + pendingLookYaw) % 360f
        pendingLookYaw = 0f
        playerPitchDeg = (playerPitchDeg + pendingLookPitch).coerceIn(-68f, 68f)
        pendingLookPitch = 0f

        // Smooth locker slit overlay
        val targetSlit = if (hidingLocker != null) 0.94f else 0f
        lockerSlitVisual += (targetSlit - lockerSlitVisual) * (dt * 7f).coerceAtMost(1f)

        // Flashlight battery drain
        if (flashlightRequested && battery > 0f && hidingLocker == null) {
            battery = (battery - dt * 0.0042f).coerceAtLeast(0f)
            if (battery <= 0.001f) {
                flashlightRequested = false
                audio.play(ProceduralHorrorAudio.SoundType.FLASH_CLICK)
            }
        }

        // Shout distraction mechanic (draws Denis away from choke points!)
        if (shoutQueued) {
            shoutQueued = false
            if (shoutCooldown <= 0f) {
                shoutCooldown = 6.5f
                shoutsUsed++
                noiseLevel = 1f
                audio.play(ProceduralHorrorAudio.SoundType.SHOUT_ECHO, gain = 1f)
                onHapticPulse(55L)
                showSubtitle("САНЯ: «Эй, Денис! Я здесь!»", 2.2f)
                if (denisState != DenisState.HUNT) {
                    denisState = DenisState.INVESTIGATE
                    denisTargetX = playerX
                    denisTargetZ = playerZ
                    denisStateTimer = 10f
                    denisNextWaypoint = null
                }
            }
        }

        // Interaction handling
        if (interactQueued) {
            interactQueued = false
            handleInteract()
        }

        // Movement locked inside locker (can still peek slightly!)
        if (hidingLocker != null) {
            noiseLevel = (noiseLevel - dt * 1.4f).coerceAtLeast(0f)
            stamina = (stamina + dt * 0.25f).coerceAtMost(1f)
            val lk = hidingLocker!!
            val desiredYaw = lk.facingYawDeg
            // Allow peeking +/- 28 degrees out the locker vents
            val rel = wrapAngle180(playerYawDeg - desiredYaw).coerceIn(-28f, 28f)
            playerYawDeg = desiredYaw + rel
            playerY += (1.56f - playerY) * (dt * 8f).coerceAtMost(1f)
            return
        }

        val moving = abs(moveForward) > 0.05f || abs(moveStrafe) > 0.05f
        val canSprint = sprintHeld && moving && !crouchToggle && stamina > 0.05f
        val speed = when {
            canSprint -> 6.8f
            crouchToggle -> 2.1f
            else -> 4.1f
        }

        if (canSprint) {
            stamina = (stamina - dt * 0.22f).coerceAtLeast(0f)
        } else {
            stamina = (stamina + dt * (if (moving) 0.11f else 0.22f)).coerceAtMost(1f)
        }

        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val fwdX = -sin(yawRad).toFloat()
        val fwdZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()

        var vx = fwdX * moveForward + rightX * moveStrafe
        var vz = fwdZ * moveForward + rightZ * moveStrafe
        val vLen = hypot(vx, vz)
        if (vLen > 1f) { vx /= vLen; vz /= vLen }

        val targetX = playerX + vx * speed * dt
        val targetZ = playerZ + vz * speed * dt
        val resolved = map.resolveCollision(targetX, targetZ, 0.56f)
        val movedDist = hypot(resolved.first - playerX, resolved.second - playerZ)
        playerX = resolved.first
        playerZ = resolved.second

        val targetY = if (crouchToggle) 1.12f else 1.68f
        playerY += (targetY - playerY) * (dt * 9f).coerceAtMost(1f)

        // Head-bob & footsteps
        if (movedDist > 0.002f) {
            headBobPhase += movedDist * (if (canSprint) 2.5f else 2.0f)
            stepDistAccum += movedDist
            val stepThresh = if (canSprint) 2.25f else if (crouchToggle) 1.8f else 2.0f
            if (stepDistAccum >= stepThresh) {
                stepDistAccum = 0f
                val gain = if (canSprint) 0.58f else if (crouchToggle) 0.14f else 0.34f
                audio.play(ProceduralHorrorAudio.SoundType.PLAYER_STEP, gain = gain, pitch = 0.85f + Random.nextFloat() * 0.3f)
            }
            val moveNoise = if (canSprint) 0.92f else if (crouchToggle) 0.10f else 0.42f
            noiseLevel = maxOf(noiseLevel - dt * 0.6f, moveNoise)
        } else {
            noiseLevel = (noiseLevel - dt * 1.1f).coerceAtLeast(0f)
        }

        // Zone transition banner
        val curZone = map.getZoneName(playerX, playerZ)
        if (curZone != lastZoneName) {
            lastZoneName = curZone
            zoneBannerText = curZone
            zoneBannerTimer = 2.8f
        }
    }

    private fun handleInteract() {
        if (hidingLocker != null) {
            // Exit locker
            playerX = savedOutsideX
            playerZ = savedOutsideZ
            hidingLocker = null
            audio.play(ProceduralHorrorAudio.SoundType.LOCKER_CREAK, gain = 0.8f)
            return
        }

        // Check nearby interactable items first
        val nearestItem = findNearestInteractable()
        if (nearestItem != null) {
            when (nearestItem.type) {
                InteractableType.FUSE -> {
                    val idx = items.indexOfFirst { it.id == nearestItem.id }
                    if (idx >= 0) {
                        items[idx] = nearestItem.copy(collected = true)
                        val count = items.count { it.type == InteractableType.FUSE && it.collected }
                        audio.play(ProceduralHorrorAudio.SoundType.FUSE_PICKUP, gain = 0.95f)
                        onHapticPulse(45L)
                        flashOverlayAlpha = 0.22f
                        if (count >= 3) {
                            showSubtitle("Все 3 предохранителя у тебя! Иди на север — к Подстанции.", 4.5f)
                        } else {
                            showSubtitle("Взял ${nearestItem.title} ($count / 3)", 2.8f)
                        }
                        // Noise alerts Denis subtly
                        if (denisState == DenisState.PATROL) {
                            denisState = DenisState.INVESTIGATE
                            denisTargetX = playerX; denisTargetZ = playerZ
                            denisStateTimer = 7f
                            denisNextWaypoint = null
                        }
                    }
                    return
                }
                InteractableType.BATTERY -> {
                    val idx = items.indexOfFirst { it.id == nearestItem.id }
                    if (idx >= 0) {
                        items[idx] = nearestItem.copy(collected = true)
                        battery = 1f
                        audio.play(ProceduralHorrorAudio.SoundType.FUSE_PICKUP, gain = 0.7f, pitch = 1.25f)
                        onHapticPulse(30L)
                        showSubtitle("Батарея Д-37 установлена. Фонарик заряжен на 100%.", 2.6f)
                    }
                    return
                }
                InteractableType.SUBSTATION -> {
                    val fuses = items.count { it.type == InteractableType.FUSE && it.collected }
                    if (fuses >= 3 && !powerRestored) {
                        powerRestored = true
                        audio.play(ProceduralHorrorAudio.SoundType.POWER_UP, gain = 1f)
                        onHapticPulse(180L)
                        flashOverlayAlpha = 0.75f
                        showSubtitle("ПИТАНИЕ ПОДАНО! Беги на юг к воротам проходной!", 5.0f)
                        // Substation rumble draws Denis hard!
                        denisState = DenisState.INVESTIGATE
                        denisTargetX = playerX; denisTargetZ = playerZ
                        denisStateTimer = 14f
                        denisNextWaypoint = null
                    } else if (!powerRestored) {
                        showSubtitle("Не хватает предохранителей ($fuses / 3).", 2.4f)
                    }
                    return
                }
                InteractableType.EXIT_GATE -> {
                    if (powerRestored) {
                        audio.play(ProceduralHorrorAudio.SoundType.POWER_UP, gain = 0.9f, pitch = 1.3f)
                        onHapticPulse(120L)
                        phase = GamePhase.ESCAPED
                        val sec = elapsedGameSec.toInt()
                        if (bestTimeSeconds == null || sec < bestTimeSeconds!!) {
                            bestTimeSeconds = sec
                        }
                    } else {
                        showSubtitle("Ворота обесточены. Сначала запусти подстанцию на севере.", 3.2f)
                    }
                    return
                }
            }
        }

        // Check nearby hiding locker
        val locker = findNearestLocker()
        if (locker != null) {
            savedOutsideX = playerX
            savedOutsideZ = playerZ
            hidingLocker = locker
            playerX = locker.pos.x
            playerZ = locker.pos.z
            playerYawDeg = locker.facingYawDeg
            timesHided++
            flashlightRequested = false
            // Did Denis have direct line-of-sight right when we entered?
            denisSawHideLockerId = if (denisState == DenisState.HUNT &&
                hypot(denisX - playerX, denisZ - playerZ) < 11f &&
                map.hasLineOfSight(denisX, denisZ, playerX, playerZ)
            ) locker.id else null
            audio.play(ProceduralHorrorAudio.SoundType.LOCKER_CREAK, gain = 0.85f)
            onHapticPulse(35L)
            showSubtitle("Ты в шкафу. Смотри через щели и не шуми...", 2.6f)
        }
    }

    private fun findNearestInteractable(): InteractableItem? {
        return items
            .filter { !it.collected }
            .filter { it.type != InteractableType.SUBSTATION || !powerRestored }
            .filter { it.pos.distXZ(playerX, playerZ) < 3.4f }
            .minByOrNull { it.pos.distXZ(playerX, playerZ) }
    }

    private fun findNearestLocker(): LockerSpot? {
        return map.lockers
            .filter { it.pos.distXZ(playerX, playerZ) < 2.8f }
            .minByOrNull { it.pos.distXZ(playerX, playerZ) }
    }

    private fun updateDenisAI(dt: Float) {
        val dist = hypot(playerX - denisX, playerZ - denisZ)
        val hasLos = map.hasLineOfSight(denisX, denisZ, playerX, playerZ)
        val playerHidden = hidingLocker != null && denisSawHideLockerId != hidingLocker?.id

        // Detection logic (Alien: Isolation–style vision + hearing)
        val detectRange = when {
            flashlightRequested && !playerHidden -> 21f
            crouchToggle -> 9f
            else -> 15f
        }
        val canSee = !playerHidden && hasLos && dist < detectRange
        val canHear = !playerHidden && noiseLevel > 0.72f && dist < 24f

        if (canSee) {
            if (denisState != DenisState.HUNT) {
                audio.play(ProceduralHorrorAudio.SoundType.JUMPSCARE, gain = 0.35f, pitch = 1.4f)
                onHapticPulse(85L)
                showSubtitle("ДЕНИС: «Ага! Вот ты где, Саня!»", 2.2f)
            }
            denisState = DenisState.HUNT
            denisTargetX = playerX
            denisTargetZ = playerZ
            denisSightMemory = 5.5f
        } else if (canHear && denisState != DenisState.HUNT) {
            denisState = DenisState.INVESTIGATE
            denisTargetX = playerX
            denisTargetZ = playerZ
            denisStateTimer = 8.5f
            denisNextWaypoint = null
        }

        // State machine
        when (denisState) {
            DenisState.PATROL -> {
                if (hypot(denisTargetX - denisX, denisTargetZ - denisZ) < 2.2f) {
                    denisPatrolIdx = (denisPatrolIdx + 1 + Random.nextInt(3)) % map.patrolCells.size
                    val cell = map.patrolCells[denisPatrolIdx]
                    denisTargetX = map.cellCenterX(cell.first)
                    denisTargetZ = map.cellCenterZ(cell.second)
                    denisNextWaypoint = null
                }
            }
            DenisState.INVESTIGATE -> {
                denisStateTimer -= dt
                if (hypot(denisTargetX - denisX, denisTargetZ - denisZ) < 2.5f || denisStateTimer <= 0f) {
                    denisState = DenisState.SEARCH
                    denisStateTimer = 5.0f
                }
            }
            DenisState.HUNT -> {
                if (playerHidden) {
                    // Lost sight when Sanya slipped into locker!
                    denisSightMemory -= dt * 2.2f
                } else {
                    denisSightMemory -= dt
                }
                if (denisSightMemory <= 0f) {
                    denisState = DenisState.SEARCH
                    denisStateTimer = 6.0f
                }
            }
            DenisState.SEARCH -> {
                denisStateTimer -= dt
                denisHeadYawOffset = sin(totalTime * 2.6f) * 42f
                if (denisStateTimer <= 0f) {
                    denisState = DenisState.PATROL
                    denisHeadYawOffset = 0f
                    val nextCell = map.patrolCells[Random.nextInt(map.patrolCells.size)]
                    denisTargetX = map.cellCenterX(nextCell.first)
                    denisTargetZ = map.cellCenterZ(nextCell.second)
                    denisNextWaypoint = null
                }
            }
            DenisState.CAUGHT -> return
        }

        val moveSpeed = when (denisState) {
            DenisState.HUNT -> if (powerRestored) 5.55f else 5.05f
            DenisState.INVESTIGATE -> 3.65f
            DenisState.SEARCH -> 1.1f
            DenisState.PATROL -> 2.85f
            DenisState.CAUGHT -> 0f
        }

        if (denisState != DenisState.SEARCH) {
            denisHeadYawOffset *= 0.9f
            denisPathTimer -= dt
            if (denisPathTimer <= 0f || denisNextWaypoint == null) {
                denisPathTimer = 0.45f
                denisNextWaypoint = map.findNextPathStep(denisX, denisZ, denisTargetX, denisTargetZ)
            }
            val wp = denisNextWaypoint ?: Vec3(denisTargetX, 0f, denisTargetZ)
            val dx = wp.x - denisX
            val dz = wp.z - denisZ
            val d = hypot(dx, dz)
            if (d > 0.12f) {
                val nx = denisX + (dx / d) * moveSpeed * dt
                val nz = denisZ + (dz / d) * moveSpeed * dt
                val res = map.resolveCollision(nx, nz, 0.58f)
                val step = hypot(res.first - denisX, res.second - denisZ)
                denisX = res.first
                denisZ = res.second
                denisWalkPhase += step * 2.1f
                denisStepAccum += step
                if (denisStepAccum >= 2.15f) {
                    denisStepAccum = 0f
                    val vol = ((34f - dist) / 34f).coerceIn(0f, 1f)
                    if (vol > 0.05f) {
                        audio.play(ProceduralHorrorAudio.SoundType.DENIS_STEP, gain = vol * vol * 0.95f, pitch = 0.85f + Random.nextFloat() * 0.2f)
                        if (dist < 9f) onHapticPulse(22L)
                    }
                }
                val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val diff = wrapAngle180(targetYaw - denisYawDeg)
                denisYawDeg += diff * (dt * 7.5f).coerceAtMost(1f)
            }
        }

        // Catch check!
        if (!playerHidden && dist < 1.65f && hasLos) {
            denisState = DenisState.CAUGHT
            phase = GamePhase.CAUGHT
            caughtCount++
            flashOverlayAlpha = 0.95f
            onHapticPulse(320L)
            audio.play(ProceduralHorrorAudio.SoundType.JUMPSCARE, gain = 1f)
        }
    }

    private fun updateMotionTracker(dt: Float) {
        val prevSweep = trackerSweepDeg
        trackerSweepDeg = (trackerSweepDeg + dt * 115f) % 360f
        if (blipFade > 0f) blipFade = (blipFade - dt * 0.65f).coerceAtLeast(0f)

        val dist = hypot(denisX - playerX, denisZ - playerZ)
        val range = 34f
        if (trackerOpen && dist < range) {
            trackerPingTimer -= dt
            val cadence = (0.38f + (dist / range) * 1.15f).coerceAtLeast(0.32f)
            if (trackerPingTimer <= 0f || (prevSweep > trackerSweepDeg)) {
                trackerPingTimer = cadence
                val yawRad = Math.toRadians(playerYawDeg.toDouble())
                val dx = denisX - playerX
                val dz = denisZ - playerZ
                // Rotate world delta into player local space (right, forward)
                val cosY = cos(yawRad).toFloat()
                val sinY = sin(yawRad).toFloat()
                val localRight = dx * cosY - dz * sinY
                val localFwd = -dx * sinY - dz * cosY
                lastTrackerBlip = TrackerBlip(
                    relX = (localRight / range).coerceIn(-0.95f, 0.95f),
                    relZ = (localFwd / range).coerceIn(-0.95f, 0.95f),
                    intensity = 1f
                )
                blipFade = 1f
                val pitch = (1.55f - (dist / range) * 0.65f).coerceIn(0.85f, 1.6f)
                val gain = ((range - dist) / range) * 0.6f + 0.12f
                audio.play(ProceduralHorrorAudio.SoundType.TRACKER_PING, gain = gain, pitch = pitch)
            }
        }
    }

    private fun updateParticles(dt: Float) {
        val limit = when (settings.quality) {
            GraphicsQuality.HIGH -> maxParticles
            GraphicsQuality.MEDIUM -> 90
            GraphicsQuality.LOW -> 45
        }
        for (i in 0 until limit) {
            val p = particles[i]
            p.life += dt
            if (p.life >= p.maxLife) {
                respawnAmbientParticle(p, i)
            }
            if (p.isSpark) {
                p.vy -= 8.8f * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                if (p.y < 0.05f) {
                    p.y = 0.05f
                    p.vy = -p.vy * 0.42f
                    p.vx *= 0.65f
                    p.vz *= 0.65f
                }
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
            }
            val fade = 1f - (p.life / p.maxLife)
            val env = sin(fade * PI).toFloat().coerceIn(0f, 1f)
            particlePosArr[i * 3] = p.x
            particlePosArr[i * 3 + 1] = p.y
            particlePosArr[i * 3 + 2] = p.z
            particleColArr[i * 4] = p.r
            particleColArr[i * 4 + 1] = p.g
            particleColArr[i * 4 + 2] = p.b
            particleColArr[i * 4 + 3] = p.a * env
            particleSizeArr[i] = p.size * (if (p.isSpark) fade else (0.75f + (1f - fade) * 0.6f))
        }
    }

    private fun renderScene(
        camX: Float, camY: Float, camZ: Float,
        lookDirX: Float, lookDirY: Float, lookDirZ: Float,
        flashInt: Float, dangerVisual: Float
    ) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val qualityF = when (settings.quality) {
            GraphicsQuality.HIGH -> 2f
            GraphicsQuality.MEDIUM -> 1f
            GraphicsQuality.LOW -> 0f
        }
        val fogR = 0.025f; val fogG = 0.036f; val fogB = 0.048f
        val fogDensity = when (settings.quality) {
            GraphicsQuality.HIGH -> 0.040f
            GraphicsQuality.MEDIUM -> 0.044f
            GraphicsQuality.LOW -> 0.050f
        }

        // Gather closest 8 dynamic lights with atmospheric flicker & spinning siren modulation
        val closest = map.staticLights
            .sortedBy { it.pos.distXZ(camX, camZ) }
            .take(8)
        for (i in 0 until 8) {
            if (i < closest.size) {
                val l = closest[i]
                var mult = l.intensity
                var rr = l.r; var gg = l.g; var bb = l.b
                when (l.kind) {
                    LightKind.FLUORESCENT -> {
                        val flick = sin(totalTime * 19f + i * 3.1f) * sin(totalTime * 7.3f + i)
                        if (flick > 0.78f) mult *= 0.25f
                    }
                    LightKind.EMERGENCY_RED -> {
                        mult *= 0.45f + 0.75f * (0.5f + 0.5f * sin(totalTime * 3.8f + i))
                    }
                    LightKind.FURNACE_AMBER -> {
                        mult *= 0.85f + 0.22f * sin(totalTime * 5.2f + i * 1.7f)
                    }
                    LightKind.SPARK_ARC -> {
                        val burst = sin(totalTime * 23f + i * 4f) * sin(totalTime * 4.2f)
                        mult *= if (burst > 0.55f) 1.5f else 0.15f
                    }
                    LightKind.SUBSTATION_STATUS -> {
                        if (powerRestored) { rr = 0.25f; gg = 0.98f; bb = 0.48f; mult *= 1.15f }
                        else mult *= 0.6f + 0.4f * sin(totalTime * 4f)
                    }
                    LightKind.EXIT_STATUS -> {
                        if (powerRestored) { rr = 0.22f; gg = 1.0f; bb = 0.45f; mult *= 1.35f }
                        else mult *= 0.65f + 0.35f * sin(totalTime * 2.5f)
                    }
                }
                lightPosArr[i * 3] = l.pos.x
                lightPosArr[i * 3 + 1] = l.pos.y
                lightPosArr[i * 3 + 2] = l.pos.z
                lightColArr[i * 3] = rr * mult
                lightColArr[i * 3 + 1] = gg * mult
                lightColArr[i * 3 + 2] = bb * mult
                lightRadArr[i] = l.radius
            } else {
                lightRadArr[i] = 0f
            }
        }

        // Normalize look dir for flashlight
        val lLen = sqrt(lookDirX * lookDirX + lookDirY * lookDirY + lookDirZ * lookDirZ).coerceAtLeast(0.001f)
        val fdx = lookDirX / lLen; val fdy = lookDirY / lLen; val fdz = lookDirZ / lLen

        // Denis's headlamp direction
        val dYawRad = Math.toRadians((denisYawDeg + denisHeadYawOffset).toDouble())
        val dDirX = sin(dYawRad).toFloat()
        val dDirZ = cos(dYawRad).toFloat()

        // ---- 1. WORLD PBR-LITE PASS ----
        GLES20.glUseProgram(worldProg)
        GLES20.glUniform3f(wCamPos, camX, camY, camZ)
        GLES20.glUniform3f(wFlashPos, camX, camY - 0.14f, camZ)
        GLES20.glUniform3f(wFlashDir, fdx, fdy, fdz)
        GLES20.glUniform1f(wFlashInt, flashInt)
        GLES20.glUniform1f(wExposure, settings.exposure)
        GLES20.glUniform1f(wTime, totalTime)
        GLES20.glUniform1f(wDanger, dangerVisual)
        GLES20.glUniform1f(wQuality, qualityF)
        GLES20.glUniform3f(wFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(wFogDensity, fogDensity)
        GLES20.glUniform3fv(wLightPos, 8, lightPosArr, 0)
        GLES20.glUniform3fv(wLightCol, 8, lightColArr, 0)
        GLES20.glUniform1fv(wLightRad, 8, lightRadArr, 0)
        GLES20.glUniform3f(wDenisPos, denisX + dDirX * 0.25f, 1.92f, denisZ + dDirZ * 0.25f)
        GLES20.glUniform3f(wDenisDir, dDirX, -0.18f, dDirZ)
        GLES20.glUniform1f(wDenisStr, 1.0f)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(wAlbedo, 0)

        drawWorldMesh(meshConcreteWalls, textures.wallConcrete, identityMatrix, 0.78f, 0f)
        drawWorldMesh(meshSteelWalls, textures.wallSteel, identityMatrix, 0.34f, 0f)
        drawWorldMesh(meshFurnaces, textures.furnace, identityMatrix, 0.45f, 0.08f)
        drawWorldMesh(meshPillars, textures.pillar, identityMatrix, 0.65f, 0f)
        drawWorldMesh(meshFloor, textures.floorWet, identityMatrix, 0.28f, 0f)
        drawWorldMesh(meshCeiling, textures.ceilingSlab, identityMatrix, 0.85f, 0f)
        drawWorldMesh(meshLockers, textures.locker, identityMatrix, 0.38f, 0f)

        // Exit Security Gate
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, map.exitGatePos.x, 2.0f, map.exitGatePos.z)
        Matrix.scaleM(modelMatrix, 0, map.cellSize * 2.1f, 4.0f, 0.35f)
        drawWorldMesh(meshUnitBox, textures.exitGate, modelMatrix, 0.42f, if (powerRestored) 0.14f else 0.02f)

        // Interactive Fuseboxes, Batteries, and Substation Console
        for (item in items) {
            if (item.collected) continue
            val pulse = 0.55f + 0.45f * sin(totalTime * 4.5f)
            Matrix.setIdentityM(modelMatrix, 0)
            when (item.type) {
                InteractableType.FUSE -> {
                    Matrix.translateM(modelMatrix, 0, item.pos.x, item.pos.y + sin(totalTime * 2.6f) * 0.06f, item.pos.z)
                    Matrix.rotateM(modelMatrix, 0, totalTime * 28f, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.52f, 0.64f, 0.38f)
                    drawWorldMesh(meshUnitBox, textures.fuseBox, modelMatrix, 0.32f, 0.42f + pulse * 0.28f)
                }
                InteractableType.BATTERY -> {
                    Matrix.translateM(modelMatrix, 0, item.pos.x, item.pos.y + sin(totalTime * 3.1f) * 0.05f, item.pos.z)
                    Matrix.rotateM(modelMatrix, 0, totalTime * 36f, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.38f, 0.32f, 0.24f)
                    drawWorldMesh(meshUnitBox, textures.fuseBox, modelMatrix, 0.28f, 0.55f)
                }
                InteractableType.SUBSTATION -> {
                    Matrix.translateM(modelMatrix, 0, item.pos.x, 1.35f, item.pos.z)
                    Matrix.scaleM(modelMatrix, 0, 2.2f, 2.6f, 0.85f)
                    drawWorldMesh(meshUnitBox, textures.fuseBox, modelMatrix, 0.36f, if (powerRestored) 0.55f else 0.18f + pulse * 0.2f)
                }
                InteractableType.EXIT_GATE -> Unit
            }
        }

        // ---- 2. ARTICULATED 3D DENIS FOREMAN + CEILING LAMPS ----
        GLES20.glUseProgram(solidProg)
        GLES20.glUniform3f(cCamPos, camX, camY, camZ)
        GLES20.glUniform3f(cFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(cFogDensity, fogDensity)

        renderDenisFigure()
        renderCeilingLampFixtures()

        // ---- 3. VOLUMETRIC SPARKS, STEAM, AND DUST PARTICLES ----
        if (settings.quality != GraphicsQuality.LOW) {
            renderParticles()
        }
    }

    private fun drawWorldMesh(mesh: GlMesh, texId: Int, model: FloatArray, roughness: Float, emissive: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(wMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(wModel, 1, false, model, 0)
        GLES20.glUniform1f(wRough, roughness)
        GLES20.glUniform1f(wEmissive, emissive)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)

        val stride = 8 * 4
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(wPos)
        GLES20.glVertexAttribPointer(wPos, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        mesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(wNorm)
        GLES20.glVertexAttribPointer(wNorm, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        mesh.buffer.position(6)
        GLES20.glEnableVertexAttribArray(wUv)
        GLES20.glVertexAttribPointer(wUv, 2, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawSolidBox(
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        er: Float = 0f, eg: Float = 0f, eb: Float = 0f,
        yawDeg: Float = 0f,
        localPivotY: Float = 0f,
        swingXDeg: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (swingXDeg != 0f) {
            Matrix.translateM(modelMatrix, 0, 0f, localPivotY, 0f)
            Matrix.rotateM(modelMatrix, 0, swingXDeg, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, 0f, -localPivotY, 0f)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(cModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(cColor, r, g, b)
        GLES20.glUniform3f(cEmissive, er, eg, eb)

        val stride = 8 * 4
        meshUnitBox.buffer.position(0)
        GLES20.glEnableVertexAttribArray(cPos)
        GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, stride, meshUnitBox.buffer)
        meshUnitBox.buffer.position(3)
        GLES20.glEnableVertexAttribArray(cNorm)
        GLES20.glVertexAttribPointer(cNorm, 3, GLES20.GL_FLOAT, false, stride, meshUnitBox.buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, meshUnitBox.vertexCount)
    }

    private fun renderDenisFigure() {
        val swing = sin(denisWalkPhase) * (if (denisState == DenisState.HUNT) 34f else 22f)
        val breathe = sin(totalTime * 2.8f) * 0.025f
        val baseRad = Math.toRadians(denisYawDeg.toDouble())
        val rightX = cos(baseRad).toFloat()
        val rightZ = -sin(baseRad).toFloat()
        val fwdX = sin(baseRad).toFloat()
        val fwdZ = cos(baseRad).toFloat()

        // Heavy armored boots & legs
        drawSolidBox(denisX - rightX * 0.2f, 0.45f, denisZ - rightZ * 0.2f, 0.26f, 0.90f, 0.28f, 0.12f, 0.13f, 0.15f, yawDeg = denisYawDeg, localPivotY = 0.42f, swingXDeg = swing)
        drawSolidBox(denisX + rightX * 0.2f, 0.45f, denisZ + rightZ * 0.2f, 0.26f, 0.90f, 0.28f, 0.12f, 0.13f, 0.15f, yawDeg = denisYawDeg, localPivotY = 0.42f, swingXDeg = -swing)

        // Broad dark foreman torso + oiled welding apron
        drawSolidBox(denisX, 1.32f + breathe, denisZ, 0.78f, 0.92f, 0.44f, 0.14f, 0.17f, 0.19f, yawDeg = denisYawDeg)
        drawSolidBox(denisX + fwdX * 0.23f, 1.24f + breathe, denisZ + fwdZ * 0.23f, 0.48f, 0.76f, 0.08f, 0.26f, 0.19f, 0.12f, yawDeg = denisYawDeg)
        // High-vis hazard stripes on chest
        drawSolidBox(denisX + fwdX * 0.25f, 1.48f + breathe, denisZ + fwdZ * 0.25f, 0.56f, 0.07f, 0.05f, 0.75f, 0.55f, 0.18f, er = 0.15f, eg = 0.10f, eb = 0.02f, yawDeg = denisYawDeg)

        // Menacing arms swinging
        drawSolidBox(denisX - rightX * 0.51f, 1.26f + breathe, denisZ - rightZ * 0.51f, 0.24f, 0.88f, 0.24f, 0.13f, 0.15f, 0.17f, yawDeg = denisYawDeg, localPivotY = 0.40f, swingXDeg = -swing * 0.9f)
        drawSolidBox(denisX + rightX * 0.51f, 1.26f + breathe, denisZ + rightZ * 0.51f, 0.24f, 0.88f, 0.24f, 0.13f, 0.15f, 0.17f, yawDeg = denisYawDeg, localPivotY = 0.40f, swingXDeg = swing * 0.9f)

        // Welding helmet / gas mask head with burning amber-red visor slit!
        val headYaw = denisYawDeg + denisHeadYawOffset
        val hRad = Math.toRadians(headYaw.toDouble())
        val hFx = sin(hRad).toFloat(); val hFz = cos(hRad).toFloat()
        drawSolidBox(denisX, 1.98f + breathe, denisZ, 0.36f, 0.40f, 0.38f, 0.19f, 0.20f, 0.22f, yawDeg = headYaw)
        // Visor slit glow (bright crimson-amber when hunting!)
        val hunt = if (denisState == DenisState.HUNT) 1f else 0f
        drawSolidBox(
            denisX + hFx * 0.19f, 2.00f + breathe, denisZ + hFz * 0.19f,
            0.27f, 0.08f, 0.06f,
            1.0f, 0.55f - hunt * 0.32f, 0.12f,
            er = 1.6f, eg = 0.58f - hunt * 0.35f, eb = 0.08f,
            yawDeg = headYaw
        )
        // Side respirator canisters
        val hRx = cos(hRad).toFloat(); val hRz = -sin(hRad).toFloat()
        drawSolidBox(denisX + hFx * 0.14f - hRx * 0.16f, 1.84f + breathe, denisZ + hFz * 0.14f - hRz * 0.16f, 0.11f, 0.13f, 0.14f, 0.26f, 0.27f, 0.29f, yawDeg = headYaw)
        drawSolidBox(denisX + hFx * 0.14f + hRx * 0.16f, 1.84f + breathe, denisZ + hFz * 0.14f + hRz * 0.16f, 0.11f, 0.13f, 0.14f, 0.26f, 0.27f, 0.29f, yawDeg = headYaw)
    }

    private fun renderCeilingLampFixtures() {
        for (i in map.staticLights.indices) {
            val l = map.staticLights[i]
            if (l.kind == LightKind.SPARK_ARC) continue
            val isRed = l.kind == LightKind.EMERGENCY_RED || (l.kind == LightKind.EXIT_STATUS && !powerRestored) || (l.kind == LightKind.SUBSTATION_STATUS && !powerRestored)
            val isGreen = (l.kind == LightKind.EXIT_STATUS || l.kind == LightKind.SUBSTATION_STATUS) && powerRestored
            val pulse = if (isRed) 0.5f + 0.5f * sin(totalTime * 3.8f + i) else 0.9f
            val (er, eg, eb) = when {
                isGreen -> Triple(0.25f, 1.3f, 0.55f)
                isRed -> Triple(1.25f * pulse, 0.16f, 0.12f)
                l.kind == LightKind.FURNACE_AMBER -> Triple(1.1f, 0.52f, 0.15f)
                else -> Triple(0.75f, 0.92f, 1.0f)
            }
            val sx = if (l.kind == LightKind.FLUORESCENT) 1.55f else 0.36f
            val sz = if (l.kind == LightKind.FLUORESCENT) 0.26f else 0.36f
            drawSolidBox(l.pos.x, map.wallHeight - 0.12f, l.pos.z, sx, 0.18f, sz, 0.2f, 0.2f, 0.2f, er = er, eg = eg, eb = eb)
        }
    }

    private fun renderParticles() {
        val count = when (settings.quality) {
            GraphicsQuality.HIGH -> maxParticles
            GraphicsQuality.MEDIUM -> 90
            GraphicsQuality.LOW -> 45
        }
        particlePosBuf.position(0); particlePosBuf.put(particlePosArr, 0, count * 3); particlePosBuf.position(0)
        particleColBuf.position(0); particleColBuf.put(particleColArr, 0, count * 4); particleColBuf.position(0)
        particleSizeBuf.position(0); particleSizeBuf.put(particleSizeArr, 0, count); particleSizeBuf.position(0)

        GLES20.glUseProgram(spriteProg)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        GLES20.glUniformMatrix4fv(sVp, 1, false, vpMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.softGlow)
        GLES20.glUniform1i(sTex, 0)

        GLES20.glEnableVertexAttribArray(sPos)
        GLES20.glVertexAttribPointer(sPos, 3, GLES20.GL_FLOAT, false, 0, particlePosBuf)
        GLES20.glEnableVertexAttribArray(sCol)
        GLES20.glVertexAttribPointer(sCol, 4, GLES20.GL_FLOAT, false, 0, particleColBuf)
        GLES20.glEnableVertexAttribArray(sSize)
        GLES20.glVertexAttribPointer(sSize, 1, GLES20.GL_FLOAT, false, 0, particleSizeBuf)

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun emitHud(dangerVisual: Float) {
        val fusesCollected = items.count { it.type == InteractableType.FUSE && it.collected }
        val (objTitle, objHint, targetPos) = when {
            fusesCollected < 3 -> Triple(
                "Найти 3 предохранителя",
                items.filter { it.type == InteractableType.FUSE && !it.collected }
                    .joinToString(" • ") { it.zoneName },
                items.firstOrNull { it.type == InteractableType.FUSE && !it.collected }?.pos ?: map.exitGatePos
            )
            !powerRestored -> Triple(
                "Запустить подстанцию",
                "Северный сектор • Подстанция",
                items.first { it.type == InteractableType.SUBSTATION }.pos
            )
            else -> Triple(
                "Выбраться через ворота",
                "Юг • Южная проходная",
                map.exitGatePos
            )
        }

        val nearestItem = findNearestInteractable()
        val nearestLocker = findNearestLocker()
        val prompt = when {
            hidingLocker != null -> "Выйти из шкафа"
            nearestItem != null -> when (nearestItem.type) {
                InteractableType.FUSE -> "Взять: ${nearestItem.title}"
                InteractableType.BATTERY -> "Взять батарею Д-37"
                InteractableType.SUBSTATION -> if (fusesCollected >= 3) "Включить рубильник" else "Нужно 3 предохранителя ($fusesCollected/3)"
                InteractableType.EXIT_GATE -> if (powerRestored) "Открыть ворота и сбежать!" else "Ворота обесточены"
            }
            nearestLocker != null -> "Спрятаться в шкафу"
            else -> null
        }

        val heading = ((-playerYawDeg) % 360f + 360f) % 360f
        val compassDir = when {
            heading < 22.5f || heading >= 337.5f -> "С"
            heading < 67.5f -> "СВ"
            heading < 112.5f -> "В"
            heading < 157.5f -> "ЮВ"
            heading < 202.5f -> "Ю"
            heading < 247.5f -> "ЮЗ"
            heading < 292.5f -> "З"
            else -> "СЗ"
        }

        // Compute in-game night clock starting from 03:17
        val totalMin = 3 * 60 + 17 + (elapsedGameSec / 8f).toInt()
        val clockStr = "%02d:%02d".format((totalMin / 60) % 24, totalMin % 60)

        // Bearing angle to active objective
        val tdx = targetPos.x - playerX
        val tdz = targetPos.z - playerZ
        val tDist = hypot(tdx, tdz)
        val tBear = Math.toDegrees(atan2(tdx.toDouble(), (-tdz).toDouble())).toFloat()
        val relAngle = wrapAngle180(tBear - heading)

        onHudUpdate(
            GameHudState(
                phase = phase,
                stamina = stamina,
                battery = battery,
                flashlightOn = flashlightRequested && battery > 0.01f,
                crouching = crouchToggle,
                sprinting = sprintHeld && stamina > 0.05f,
                hiding = hidingLocker != null,
                noiseLevel = noiseLevel,
                fusesCollected = fusesCollected,
                fusesTotal = 3,
                powerRestored = powerRestored,
                objectiveTitle = objTitle,
                objectiveHint = objHint,
                currentZone = lastZoneName,
                zoneBannerText = zoneBannerText,
                interactionPrompt = prompt,
                canInteract = prompt != null,
                subtitle = if (settings.showSubtitles) subtitleText else null,
                compassHeadingDeg = heading,
                compassDir = compassDir,
                targetAngleDeg = relAngle,
                targetDistMeters = tDist,
                clockText = clockStr,
                denisDistance = hypot(denisX - playerX, denisZ - playerZ),
                denisState = denisState,
                dangerLevel = maxOf(dangerVisual, lockerSlitVisual * 0.1f),
                flashAlpha = flashOverlayAlpha,
                cutsceneProgress = (cutsceneTime / cutscene.durationSec).coerceIn(0f, 1f),
                trackerOpen = trackerOpen,
                trackerBlip = lastTrackerBlip?.copy(intensity = blipFade),
                trackerSweepDeg = trackerSweepDeg,
                elapsedSeconds = elapsedGameSec.toInt(),
                timesHided = timesHided,
                shoutsUsed = shoutsUsed,
                caughtCount = caughtCount,
                shoutCooldown = shoutCooldown,
                playerX = playerX,
                playerZ = playerZ,
                playerYawRad = Math.toRadians(playerYawDeg.toDouble()).toFloat(),
                denisX = denisX,
                denisZ = denisZ,
                settings = settings,
                bestTimeSeconds = bestTimeSeconds
            )
        )
    }

    private fun wrapAngle180(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    /** Expose locker-slit alpha so Compose overlay draws crisp steel louver bars during shot 4 & hiding */
    fun getLockerSlitAlpha(): Float = lockerSlitVisual
}
