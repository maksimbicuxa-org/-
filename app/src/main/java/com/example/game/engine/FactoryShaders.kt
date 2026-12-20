package com.example.game.engine

object FactoryShaders {
    const val WORLD_VERTEX = """
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;

        uniform mat4 uMVP;
        uniform mat4 uModel;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vTexCoord;

        void main() {
            vec4 worldPos = uModel * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(vec3(uModel * vec4(aNormal, 0.0)));
            vTexCoord = aTexCoord;
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    const val WORLD_FRAGMENT = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif

        uniform sampler2D uAlbedo;
        uniform vec3 uCamPos;
        uniform vec3 uFlashPos;
        uniform vec3 uFlashDir;
        uniform float uFlashIntensity;
        uniform float uExposure;
        uniform float uTime;
        uniform float uDanger;
        uniform float uQuality; // 0 = low, 1 = med, 2 = high
        uniform float uRoughness; // 0.15 wet -> 0.85 matte
        uniform float uEmissive;

        // 8 dynamic closest point lights
        uniform vec3 uLightPos[8];
        uniform vec3 uLightColor[8];
        uniform float uLightRadius[8];

        // Denis's ominous amber headlamp
        uniform vec3 uDenisLightPos;
        uniform vec3 uDenisLightDir;
        uniform float uDenisLightStrength;

        uniform vec3 uFogColor;
        uniform float uFogDensity;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vTexCoord;

        float luma(vec3 c) {
            return dot(c, vec3(0.299, 0.587, 0.114));
        }

        // ACES-like filmic curve for deep cinematic shadows and crisp highlights
        vec3 filmicToneMap(vec3 x) {
            x *= uExposure;
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec3 texColor = texture2D(uAlbedo, vTexCoord).rgb;
            vec3 N = normalize(vNormal);

            // Cheap procedural bump perturbation from texture contrast for crisp gritty relief
            if (uQuality >= 1.0) {
                float eps = 0.004;
                float h0 = luma(texColor);
                float hx = luma(texture2D(uAlbedo, vTexCoord + vec2(eps, 0.0)).rgb) - h0;
                float hy = luma(texture2D(uAlbedo, vTexCoord + vec2(0.0, eps)).rgb) - h0;
                vec3 tangent = abs(N.y) > 0.7 ? vec3(1.0, 0.0, 0.0) : normalize(cross(vec3(0.0, 1.0, 0.0), N));
                vec3 bitangent = normalize(cross(N, tangent));
                N = normalize(N - tangent * hx * 2.2 - bitangent * hy * 2.2);
            }

            vec3 V = normalize(uCamPos - vWorldPos);

            // Cold steel hemisphere ambient + subtle danger red bleed
            float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 ambient = mix(vec3(0.025, 0.032, 0.042), vec3(0.055, 0.075, 0.095), hemi);
            ambient += vec3(0.04, 0.008, 0.008) * uDanger;

            vec3 lit = texColor * ambient + texColor * uEmissive;

            // Specular sharpness from roughness (oil puddles on wet concrete glint!)
            float specPow = mix(96.0, 10.0, uRoughness);
            float wetness = clamp((0.55 - uRoughness) * 2.0, 0.0, 1.0);
            if (uQuality >= 1.0 && abs(vNormal.y) > 0.8 && vWorldPos.y < 0.2) {
                // Wet puddle variation on floor
                float puddle = smoothstep(0.24, 0.34, 1.0 - luma(texColor));
                specPow = mix(14.0, 110.0, puddle);
                wetness = puddle * 0.9;
            }

            // 1. Player Flashlight (warm tungsten center + crisp penumbra)
            if (uFlashIntensity > 0.01) {
                vec3 toLight = uFlashPos - vWorldPos;
                float dist = length(toLight);
                vec3 L = toLight / max(dist, 0.001);
                float cosAngle = dot(-L, normalize(uFlashDir));
                float spot = smoothstep(0.68, 0.94, cosAngle);
                float core = smoothstep(0.88, 0.985, cosAngle);
                float atten = 1.0 / (1.0 + 0.08 * dist + 0.018 * dist * dist);
                float diff = max(dot(N, L), 0.0);
                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), specPow) * (0.25 + wetness * 1.45);
                vec3 flashCol = mix(vec3(0.95, 0.88, 0.72), vec3(1.0, 0.98, 0.92), core);
                float power = (spot * 1.7 + core * 1.1) * atten * uFlashIntensity;
                lit += (texColor * diff + vec3(spec)) * flashCol * power;
            }

            // 2. Denis's menacing amber headlamp scanning the dark!
            if (uDenisLightStrength > 0.01) {
                vec3 toD = uDenisLightPos - vWorldPos;
                float dDist = length(toD);
                vec3 dL = toD / max(dDist, 0.001);
                float dCos = dot(-dL, normalize(uDenisLightDir));
                float dSpot = smoothstep(0.55, 0.90, dCos);
                float dAtten = 1.0 / (1.0 + 0.12 * dDist + 0.03 * dDist * dDist);
                float dDiff = max(dot(N, dL), 0.0);
                vec3 dH = normalize(dL + V);
                float dSpec = pow(max(dot(N, dH), 0.0), specPow) * (0.25 + wetness);
                vec3 amber = vec3(1.0, 0.42, 0.10);
                lit += (texColor * dDiff + vec3(dSpec)) * amber * dSpot * dAtten * uDenisLightStrength * 2.5;
            }

            // 3. Dynamic Factory Point Lights (sirens, fluorescents, furnaces, sparks)
            int maxLights = uQuality >= 2.0 ? 8 : (uQuality >= 1.0 ? 6 : 4);
            for (int i = 0; i < 8; i++) {
                if (i >= maxLights) break;
                float rad = uLightRadius[i];
                if (rad <= 0.1) continue;
                vec3 lVec = uLightPos[i] - vWorldPos;
                float d = length(lVec);
                if (d >= rad) continue;
                vec3 L = lVec / max(d, 0.001);
                float normD = d / rad;
                float atten = (1.0 - normD * normD);
                atten = atten * atten;
                float diff = max(dot(N, L), 0.0);
                float spec = 0.0;
                if (uQuality >= 1.0) {
                    vec3 H = normalize(L + V);
                    spec = pow(max(dot(N, H), 0.0), specPow) * (0.18 + wetness * 0.95);
                }
                lit += (texColor * diff + vec3(spec)) * uLightColor[i] * atten * 1.35;
            }

            // Subtle Fresnel cold rim glint on wet/metallic edges
            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * wetness * 0.25;
            lit += vec3(0.18, 0.28, 0.34) * fresnel;

            // Distance exponential-squared volumetric fog
            float camDist = length(uCamPos - vWorldPos);
            float fogFactor = 1.0 - exp(-pow(camDist * uFogDensity, 1.85));
            fogFactor = clamp(fogFactor, 0.0, 0.96);
            vec3 fogCol = mix(uFogColor, vec3(0.14, 0.025, 0.02), uDanger * 0.45);
            vec3 finalCol = mix(lit, fogCol, fogFactor);

            // Subtle animated film grain on high quality
            finalCol = filmicToneMap(finalCol);
            if (uQuality >= 2.0) {
                float grain = fract(sin(dot(gl_FragCoord.xy + vec2(uTime * 13.7, uTime * 7.3), vec2(12.9898, 78.233))) * 43758.5453);
                finalCol += (grain - 0.5) * 0.028;
            }

            gl_FragColor = vec4(clamp(finalCol, 0.0, 1.0), 1.0);
        }
    """

    const val SPRITE_VERTEX = """
        attribute vec3 aPosition;
        attribute vec2 aTexCoord;
        attribute vec4 aColor;
        attribute float aSize;

        uniform mat4 uViewProj;
        varying vec2 vTexCoord;
        varying vec4 vColor;

        void main() {
            vTexCoord = aTexCoord;
            vColor = aColor;
            vec4 clip = uViewProj * vec4(aPosition, 1.0);
            gl_Position = clip;
            gl_PointSize = clamp(aSize / max(clip.w, 0.5), 1.5, 180.0);
        }
    """

    const val SPRITE_FRAGMENT = """
        precision mediump float;
        uniform sampler2D uSpriteTex;
        varying vec4 vColor;

        void main() {
            vec4 tex = texture2D(uSpriteTex, gl_PointCoord);
            float a = tex.a * vColor.a;
            if (a < 0.01) discard;
            gl_FragColor = vec4(tex.rgb * vColor.rgb * a, a);
        }
    """

    const val SOLID_VERTEX = """
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        uniform mat4 uMVP;
        uniform mat4 uModel;
        varying vec3 vNormal;
        varying vec3 vWorldPos;
        void main() {
            vec4 wp = uModel * vec4(aPosition, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(vec3(uModel * vec4(aNormal, 0.0)));
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    const val SOLID_FRAGMENT = """
        precision mediump float;
        uniform vec3 uColor;
        uniform vec3 uEmissive;
        uniform vec3 uCamPos;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        varying vec3 vNormal;
        varying vec3 vWorldPos;
        void main() {
            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            float rim = pow(1.0 - max(dot(N, V), 0.0), 2.5);
            float d = max(dot(N, normalize(vec3(0.2, 0.85, 0.45))), 0.15);
            vec3 col = uColor * (0.35 + d * 0.65) + uEmissive + vec3(0.55, 0.25, 0.12) * rim * 0.4;
            float dist = length(uCamPos - vWorldPos);
            float fog = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.85)), 0.0, 0.96);
            gl_FragColor = vec4(mix(col, uFogColor, fog), 1.0);
        }
    """
}
