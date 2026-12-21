package com.example.game.render

object PbrShaders {

    const val SHADOW_VS = """#version 300 es
        layout(location=0) in vec3 aPos;
        uniform mat4 uMvp;
        void main() {
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val SHADOW_FS = """#version 300 es
        precision mediump float;
        void main() {}
    """

    // ---- Ultra-Compatible Fallback Lit Shader (used only if PBR_FS fails to compile on a GPU) ----
    const val FALLBACK_VS = """#version 300 es
        layout(location=0) in vec3 aPos;
        layout(location=1) in vec3 aNorm;
        layout(location=2) in vec2 aUv;
        layout(location=3) in vec3 aCol;

        uniform mat4 uMvp;
        uniform mat4 uModel;
        out vec3 vNormal;
        out vec2 vUv;
        out vec3 vCol;

        void main() {
            vNormal = normalize(mat3(uModel) * aNorm);
            vUv = aUv;
            vCol = aCol;
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val FALLBACK_FS = """#version 300 es
        precision mediump float;
        in vec3 vNormal;
        in vec2 vUv;
        in vec3 vCol;

        uniform vec3 uSunDir;
        uniform vec3 uTint;
        uniform float uAlpha;
        uniform sampler2D uTex;
        uniform int uUseTex;
        uniform int uShaderMode;
        out vec4 fragColor;

        void main() {
            vec3 N = length(vNormal) > 0.0001 ? normalize(vNormal) : vec3(0.0, 1.0, 0.0);
            vec3 base = vCol * uTint;
            if (uUseTex == 1) {
                vec4 ts = texture(uTex, vUv);
                if (uShaderMode == 2 && ts.a < 0.38) discard;
                base *= mix(vec3(1.0), ts.rgb, 0.72);
            }
            float ndl = max(dot(N, normalize(uSunDir)), 0.0);
            vec3 lit = base * (0.46 + ndl * 0.68);
            fragColor = vec4(clamp(lit, 0.0, 1.0), uAlpha);
        }
    """

    // ---- Main Cook-Torrance GGX PBR + Terrain Splatting + Foliage Wind Shader ----
    // uShaderMode: 0 = Standard PBR, 1 = Multi-layer Terrain, 2 = Swaying Cutout Foliage
    const val PBR_VS = """#version 300 es
        layout(location=0) in vec3 aPos;
        layout(location=1) in vec3 aNorm;
        layout(location=2) in vec2 aUv;
        layout(location=3) in vec3 aCol;

        uniform mat4 uMvp;
        uniform mat4 uModel;
        uniform mat4 uLightVp;
        uniform float uTime;
        uniform float uUvOffsetX;
        uniform float uUvScale;
        uniform int uShaderMode;
        uniform float uSwayAmp;

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;
        out vec3 vCol;
        out float vDist;
        out vec4 vShadowCoord;

        void main() {
            vec3 localPos = aPos;
            vec4 world = uModel * vec4(localPos, 1.0);
            if (uShaderMode == 2 && uSwayAmp > 0.001) {
                float edgeMask = clamp(aPos.y * 0.55 + length(aPos.xz) * 0.65, 0.0, 1.0);
                float gust = sin(uTime * 1.9 + world.x * 0.42 + world.z * 0.37)
                           + 0.45 * sin(uTime * 3.1 + world.z * 0.7);
                world.x += gust * uSwayAmp * edgeMask;
                world.z += cos(uTime * 1.6 + world.x * 0.5) * uSwayAmp * 0.55 * edgeMask;
            }
            vWorldPos = world.xyz;
            vNormal = normalize(mat3(uModel) * aNorm);
            vUv = aUv * uUvScale + vec2(uUvOffsetX, 0.0);
            vCol = aCol;
            vShadowCoord = uLightVp * world;
            vec4 clip = uMvp * vec4(localPos, 1.0);
            if (uShaderMode == 2 && uSwayAmp > 0.001) {
                // Re-apply subtle sway offset in clip-friendly approx
                float edgeMask = clamp(aPos.y * 0.55 + length(aPos.xz) * 0.65, 0.0, 1.0);
                float gust = sin(uTime * 1.9 + world.x * 0.42 + world.z * 0.37);
                clip.x += gust * uSwayAmp * edgeMask * 0.35;
            }
            gl_Position = clip;
            vDist = clip.w;
        }
    """

    const val PBR_FS = """#version 300 es
        precision highp float;

        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;
        in vec3 vCol;
        in float vDist;
        in vec4 vShadowCoord;

        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uTint;
        uniform vec3 uEmissive;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uAlpha;
        uniform float uMetallic;
        uniform float uRoughness;
        uniform float uNormalStrength;
        uniform float uFlash;
        uniform float uWaterLevel;
        uniform float uHighGround;
        uniform float uShadowSize;
        uniform int uPcfSamples;
        uniform int uShaderMode;
        uniform int uUseTex;
        uniform int uUseNormalMap;
        uniform int uUseRoughMap;
        uniform int uUseShadow;
        uniform int uToneMapInline;
        uniform int uIsDesert;

        uniform sampler2D uTex;
        uniform sampler2D uNormalMap;
        uniform sampler2D uRoughMap;
        uniform sampler2D uRockTex;
        uniform sampler2D uRockNormalMap;
        uniform sampler2D uShadowMap;

        out vec4 fragColor;

        const float PI = 3.14159265;

        // Robust screen-space cotangent frame for normal mapping without tangent vertex attributes
        mat3 cotangentFrame(vec3 N, vec3 p, vec2 uv) {
            vec3 dp1 = dFdx(p);
            vec3 dp2 = dFdy(p);
            vec2 duv1 = dFdx(uv);
            vec2 duv2 = dFdy(uv);
            vec3 dp2perp = cross(dp2, N);
            vec3 dp1perp = cross(N, dp1);
            vec3 T = dp2perp * duv1.x + dp1perp * duv2.x;
            vec3 B = dp2perp * duv1.y + dp1perp * duv2.y;
            float maxLen = max(dot(T, T), dot(B, B));
            if (maxLen < 1e-6) return mat3(1.0);
            float invmax = inversesqrt(maxLen);
            return mat3(T * invmax, B * invmax, N);
        }

        vec3 perturbNormal(vec3 N, vec3 worldPos, vec2 uv, vec3 mapN, float strength) {
            vec3 n = mapN * 2.0 - 1.0;
            n.xy *= strength;
            mat3 TBN = cotangentFrame(N, worldPos, uv);
            vec3 res = TBN * n;
            return length(res) > 1e-5 ? normalize(res) : N;
        }

        float distributionGGX(float ndh, float roughness) {
            float a = roughness * roughness;
            float a2 = a * a;
            float denom = (ndh * ndh * (a2 - 1.0) + 1.0);
            return a2 / max(PI * denom * denom, 0.0001);
        }

        float geometrySchlickGGX(float ndv, float roughness) {
            float r = (roughness + 1.0);
            float k = (r * r) / 8.0;
            return ndv / max(ndv * (1.0 - k) + k, 0.0001);
        }

        vec3 fresnelSchlick(float cosTheta, vec3 F0) {
            return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
        }

        float calcShadow(vec4 sc, float ndl) {
            vec3 p = sc.xyz / sc.w * 0.5 + 0.5;
            if (p.x < 0.0 || p.x > 1.0 || p.y < 0.0 || p.y > 1.0 || p.z > 1.0) return 0.0;
            float bias = max(0.0032 * (1.0 - ndl), 0.0009);
            float texel = 1.0 / uShadowSize;
            float sum = 0.0;
            if (uPcfSamples >= 9) {
                for (int x = -1; x <= 1; x++) {
                    for (int y = -1; y <= 1; y++) {
                        float d = texture(uShadowMap, p.xy + vec2(float(x), float(y)) * texel * 1.15).r;
                        sum += (p.z - bias > d) ? 1.0 : 0.0;
                    }
                }
                return sum / 9.0;
            } else {
                for (int x = -1; x <= 1; x += 2) {
                    for (int y = -1; y <= 1; y += 2) {
                        float d = texture(uShadowMap, p.xy + vec2(float(x), float(y)) * texel).r;
                        sum += (p.z - bias > d) ? 1.0 : 0.0;
                    }
                }
                return sum * 0.25;
            }
        }

        vec3 acesToneMap(vec3 x) {
            const float a = 2.51;
            const float b = 0.03;
            const float c = 2.43;
            const float d = 0.59;
            const float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            vec3 N = length(vNormal) > 1e-5 ? normalize(vNormal) : vec3(0.0, 1.0, 0.0);
            if (uShaderMode == 2 && !gl_FrontFacing) N = -N;

            vec3 albedo = vCol * uTint;
            float roughness = uRoughness;
            float metallic = uMetallic;
            float ao = 1.0;

            if (uShaderMode == 1) {
                // Multi-layer high-res terrain splatting using height, slope, road tint, and dampness
                vec2 uvDetail = vWorldPos.xz * 0.085;
                vec2 uvMacro = vWorldPos.xz * 0.021;
                vec4 detSample = texture(uTex, uvDetail);
                vec4 macSample = texture(uTex, uvMacro);
                vec3 rghInfo = texture(uRoughMap, uvDetail).rgb;
                vec3 rockAlb = texture(uRockTex, vWorldPos.xz * 0.11).rgb;

                float slope = clamp(1.0 - N.y, 0.0, 1.0);
                float rockBlend = smoothstep(0.16, 0.36, slope);
                float dampBank = (uIsDesert == 1) ? 0.0 : (1.0 - smoothstep(uWaterLevel - 0.1, uWaterLevel + 0.95, vWorldPos.y));
                float dryHigh = smoothstep(uHighGround - 0.6, uHighGround + 1.4, vWorldPos.y);

                vec3 baseSoil = vCol * (detSample.rgb * 0.68 + macSample.rgb * 0.38);
                // Dry golden-olive ridge variation
                vec3 dryTint = (uIsDesert == 1) ? vec3(1.08, 1.02, 0.88) : vec3(1.08, 1.01, 0.84);
                baseSoil = mix(baseSoil, baseSoil * dryTint, dryHigh * 0.38);
                // Wet shoreline mud darkening
                baseSoil = mix(baseSoil, baseSoil * vec3(0.55, 0.50, 0.44), dampBank * 0.72);
                // Blend cracked stratified rock on cliffs
                vec3 terrainAlbedo = mix(baseSoil, rockAlb * vec3(0.84, 0.81, 0.74), rockBlend);

                albedo = terrainAlbedo;
                roughness = clamp(rghInfo.r * (1.0 - dampBank * 0.55) + rockBlend * 0.06, 0.24, 0.96);
                ao = mix(rghInfo.g, 0.85, rockBlend * 0.4);
                metallic = 0.02;

                if (uUseNormalMap == 1) {
                    vec3 nGround = texture(uNormalMap, uvDetail).rgb;
                    vec3 nRock = texture(uRockNormalMap, vWorldPos.xz * 0.11).rgb;
                    vec3 nMix = mix(nGround, nRock, rockBlend);
                    N = perturbNormal(N, vWorldPos, uvDetail, nMix, mix(0.85, 1.15, rockBlend));
                }
            } else {
                if (uUseTex == 1) {
                    vec4 ts = texture(uTex, vUv);
                    if (uShaderMode == 2 && ts.a < 0.38) discard;
                    albedo *= ts.rgb;
                }
                if (uUseRoughMap == 1) {
                    vec3 rm = texture(uRoughMap, vUv).rgb;
                    roughness = clamp(rm.r * uRoughness * 1.35, 0.18, 0.95);
                    metallic = clamp(rm.g * uMetallic * 1.35, 0.0, 0.94);
                    ao = rm.b;
                }
                if (uUseNormalMap == 1) {
                    vec3 nSample = texture(uNormalMap, vUv).rgb;
                    N = perturbNormal(N, vWorldPos, vUv, nSample, uNormalStrength);
                }
            }

            // Convert albedo from sRGB-ish to linear working space for physically plausible lighting
            albedo = pow(max(albedo, vec3(0.0)), vec3(1.95));

            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(V + L);

            float ndl = max(dot(N, L), 0.0);
            float ndv = max(dot(N, V), 0.001);
            float ndh = max(dot(N, H), 0.0);
            float hdv = max(dot(H, V), 0.0);

            vec3 F0 = mix(vec3(0.04), albedo, metallic);
            float D = distributionGGX(ndh, roughness);
            float G = geometrySchlickGGX(ndv, roughness) * geometrySchlickGGX(ndl, roughness);
            vec3 F = fresnelSchlick(hdv, F0);

            vec3 kD = (1.0 - F) * (1.0 - metallic);
            vec3 spec = clamp((D * G * F) / max(4.0 * ndv * ndl, 0.001), vec3(0.0), vec3(1.8));

            float shadow = (uUseShadow == 1) ? calcShadow(vShadowCoord, ndl) : 0.0;
            vec3 directSun = (kD * albedo * 0.96 + spec * 0.65) * uSunColor * ndl * (1.0 - shadow * 0.56);

            // Foliage warm subsurface wrap scattering when backlit by sun
            if (uShaderMode == 2) {
                float wrap = max(0.0, dot(N, L) * 0.5 + 0.5);
                directSun += albedo * uSunColor * wrap * 0.22 * (1.0 - shadow * 0.45);
            }

            // Rich hemisphere sky/ground ambient (clear contrast without dark crush or whiteout)
            float hemi = N.y * 0.5 + 0.5;
            vec3 skyAmb = vec3(0.46, 0.52, 0.58);
            vec3 gndAmb = vec3(0.24, 0.20, 0.14);
            vec3 ambient = mix(gndAmb, skyAmb, hemi) * albedo * ao * (1.0 - metallic * 0.35);

            // Subtle Fresnel rim glint on metallic armor & damp mud
            float envFres = pow(clamp(1.0 - ndv, 0.0, 1.0), 4.0);
            vec3 envSpec = mix(skyAmb * 0.38, uSunColor * 0.22, ndl) * envFres * (1.0 - roughness) * (0.25 + metallic * 0.45);

            vec3 color = ambient + directSun + envSpec + clamp(uEmissive, vec3(0.0), vec3(1.6));
            color = mix(color, vec3(1.4, 1.15, 0.8), uFlash);

            // Subtle atmospheric distance haze only on very far horizon (never whites out center)
            float fogAmt = 1.0 - exp(-pow(max(vDist * uFogDensity, 0.0), 2.0));
            fogAmt = clamp(fogAmt, 0.0, 0.24);
            vec3 fogLin = pow(max(uFogColor, vec3(0.0)), vec3(1.95));
            color = mix(color, fogLin, fogAmt);

            if (uToneMapInline == 1) {
                color = acesToneMap(color * 1.0);
                color = pow(max(color, vec3(0.0)), vec3(1.0 / 2.2));
            }
            fragColor = vec4(clamp(color, 0.0, 1.5), uAlpha);
        }
    """

    // ---- Animated Water Shader (Ripples, Depth Color, Shoreline Foam, Fresnel Reflections) ----
    const val WATER_VS = """#version 300 es
        layout(location=0) in vec3 aPos;
        layout(location=1) in vec3 aNorm;
        layout(location=2) in vec2 aUv;
        layout(location=3) in vec3 aCol; // aCol.r stores water depth (0=shore, 1=deep)

        uniform mat4 uMvp;
        uniform mat4 uModel;
        uniform float uTime;

        out vec3 vWorldPos;
        out vec2 vUv;
        out float vDepth;
        out float vDist;

        void main() {
            vec3 pos = aPos;
            float wave = sin(pos.x * 0.45 + uTime * 1.8) * 0.055
                       + cos(pos.z * 0.52 - uTime * 1.5) * 0.045;
            pos.y += wave * clamp(aCol.r * 2.0, 0.15, 1.0);
            vec4 world = uModel * vec4(pos, 1.0);
            vWorldPos = world.xyz;
            vUv = world.xz * 0.12;
            vDepth = aCol.r;
            gl_Position = uMvp * vec4(pos, 1.0);
            vDist = gl_Position.w;
        }
    """

    const val WATER_FS = """#version 300 es
        precision highp float;

        in vec3 vWorldPos;
        in vec2 vUv;
        in float vDepth;
        in float vDist;

        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uShallowColor;
        uniform vec3 uDeepColor;
        uniform vec3 uSkyColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uTime;
        uniform int uToneMapInline;
        uniform sampler2D uWaterNormal;

        out vec4 fragColor;

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            // Strictly confine water to actual river/basin channels — never cover dry land!
            if (vDepth <= 0.025) discard;

            vec2 uv1 = vUv + vec2(uTime * 0.032, uTime * 0.018);
            vec2 uv2 = vUv * 1.45 - vec2(uTime * 0.025, -uTime * 0.030);
            vec3 n1 = texture(uWaterNormal, uv1).rgb * 2.0 - 1.0;
            vec3 n2 = texture(uWaterNormal, uv2).rgb * 2.0 - 1.0;
            vec3 N = normalize(vec3((n1.x + n2.x) * 0.55, 1.65, (n1.y + n2.y) * 0.55));

            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(V + L);

            float fresnel = pow(clamp(1.0 - max(dot(N, V), 0.0), 0.0, 1.0), 3.6);
            vec3 shallowLin = pow(max(uShallowColor, vec3(0.0)), vec3(1.95));
            vec3 deepLin = pow(max(uDeepColor, vec3(0.0)), vec3(1.95));
            vec3 skyLin = pow(max(uSkyColor, vec3(0.0)), vec3(1.95));

            float depthT = clamp(vDepth * 1.35, 0.0, 1.0);
            vec3 waterCol = mix(shallowLin, deepLin, depthT);

            // Subtle sky reflection gradient
            vec3 refl = skyLin * (0.65 + 0.25 * N.x);
            waterCol = mix(waterCol, refl, clamp(0.14 + fresnel * 0.45, 0.0, 0.55));

            // Controlled golden sun glints (never whiteout)
            float spec = pow(max(dot(N, H), 0.0), 96.0);
            float broad = pow(max(dot(N, H), 0.0), 16.0);
            waterCol += uSunColor * min(spec * 0.85 + broad * 0.14, 0.90);

            // Animated shoreline foam edge
            float foamWave = sin(vWorldPos.x * 2.1 + vWorldPos.z * 1.7 + uTime * 2.6) * 0.5 + 0.5;
            float foamMask = (1.0 - smoothstep(0.02, 0.20, vDepth)) * (0.35 + foamWave * 0.45);
            waterCol = mix(waterCol, vec3(0.68, 0.72, 0.70), foamMask * 0.55);

            float alpha = clamp(0.58 + depthT * 0.32 + foamMask * 0.20, 0.55, 0.92);

            float fogAmt = clamp(1.0 - exp(-pow(max(vDist * uFogDensity, 0.0), 2.0)), 0.0, 0.24);
            vec3 fogLin = pow(max(uFogColor, vec3(0.0)), vec3(1.95));
            waterCol = mix(waterCol, fogLin, fogAmt);

            if (uToneMapInline == 1) {
                waterCol = pow(acesToneMap(waterCol * 1.0), vec3(1.0 / 2.2));
            }
            fragColor = vec4(clamp(waterCol, 0.0, 1.2), alpha);
        }
    """

    // ---- Hardware-Instanced Swaying Grass / Ferns / Bushes ----
    const val INSTANCED_GRASS_VS = """#version 300 es
        layout(location=0) in vec3 aPos;
        layout(location=2) in vec2 aUv;
        // Per-instance attributes (divisor = 1)
        layout(location=4) in vec4 aInstPosScale; // x, y, z, scaleXZ
        layout(location=5) in vec4 aInstMisc;     // scaleY, yaw, phase, pad
        layout(location=6) in vec3 aInstColor;

        uniform mat4 uVp;
        uniform mat4 uLightVp;
        uniform float uTime;

        out vec2 vUv;
        out vec3 vCol;
        out float vDist;
        out vec4 vShadowCoord;
        out float vHeightT;

        void main() {
            float sxz = aInstPosScale.w;
            float sy = aInstMisc.x;
            float yaw = aInstMisc.y;
            float phase = aInstMisc.z;
            float c = cos(yaw);
            float s = sin(yaw);
            vec3 p = vec3(aPos.x * sxz, aPos.y * sy, aPos.z * sxz);
            vec3 rp = vec3(p.x * c - p.z * s, p.y, p.x * s + p.z * c);

            float hT = clamp(aPos.y, 0.0, 1.0);
            float gust = sin(uTime * 2.1 + phase + aInstPosScale.x * 0.25) * 0.14 * hT * hT;
            rp.x += gust;
            rp.z += cos(uTime * 1.65 + phase) * 0.08 * hT * hT;

            vec3 worldPos = aInstPosScale.xyz + rp;
            vUv = aUv;
            vCol = aInstColor;
            vHeightT = hT;
            vShadowCoord = uLightVp * vec4(worldPos, 1.0);
            gl_Position = uVp * vec4(worldPos, 1.0);
            vDist = gl_Position.w;
        }
    """

    const val INSTANCED_GRASS_FS = """#version 300 es
        precision mediump float;

        in vec2 vUv;
        in vec3 vCol;
        in float vDist;
        in vec4 vShadowCoord;
        in float vHeightT;

        uniform sampler2D uTex;
        uniform sampler2D uShadowMap;
        uniform vec3 uSunColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uShadowSize;
        uniform int uUseShadow;
        uniform int uToneMapInline;

        out vec4 fragColor;

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec4 ts = texture(uTex, vUv);
            if (ts.a < 0.36) discard;

            float shadow = 0.0;
            if (uUseShadow == 1) {
                vec3 p = vShadowCoord.xyz / vShadowCoord.w * 0.5 + 0.5;
                if (p.x >= 0.0 && p.x <= 1.0 && p.y >= 0.0 && p.y <= 1.0 && p.z <= 1.0) {
                    float d = texture(uShadowMap, p.xy).r;
                    shadow = (p.z - 0.0025 > d) ? 1.0 : 0.0;
                }
            }

            vec3 base = pow(max(ts.rgb * vCol, vec3(0.0)), vec3(1.95));
            // Darker AO near roots, brighter sunlit tips
            float tipLift = 0.52 + vHeightT * 0.65;
            vec3 col = base * tipLift * (vec3(0.38, 0.42, 0.38) + uSunColor * 0.68 * (1.0 - shadow * 0.56));

            float fogAmt = clamp(1.0 - exp(-pow(max(vDist * uFogDensity, 0.0), 2.0)), 0.0, 0.24);
            col = mix(col, pow(max(uFogColor, vec3(0.0)), vec3(1.95)), fogAmt);

            if (uToneMapInline == 1) {
                col = pow(acesToneMap(col * 1.0), vec3(1.0 / 2.2));
            }
            fragColor = vec4(clamp(col, 0.0, 1.2), 1.0);
        }
    """

    // ---- Unlit / Additive Bloom-Ready VFX Shader ----
    const val UNLIT_VS = """#version 300 es
        layout(location=0) in vec3 aPos;
        layout(location=2) in vec2 aUv;
        uniform mat4 uMvp;
        out vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val UNLIT_FS = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform vec4 uColor;
        uniform sampler2D uTex;
        uniform int uUseTex;
        uniform int uToneMapInline;
        out vec4 fragColor;
        void main() {
            vec4 t = (uUseTex == 1) ? texture(uTex, vUv) : vec4(1.0);
            vec4 c = t * uColor;
            if (c.a < 0.03) discard;
            if (uToneMapInline == 1) {
                c.rgb = clamp(c.rgb, 0.0, 1.0);
            }
            fragColor = c;
        }
    """

    // ---- Volumetric Headlamp & Airship Searchlight Cone Shader ----
    const val VOLUMETRIC_VS = """#version 300 es
        layout(location=0) in vec3 aPos;
        layout(location=1) in vec3 aNorm;
        layout(location=2) in vec2 aUv;
        uniform mat4 uMvp;
        uniform mat4 uModel;
        out vec3 vNormal;
        out vec3 vWorldPos;
        out float vFalloff;
        void main() {
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(mat3(uModel) * aNorm);
            vFalloff = clamp(aUv.y, 0.0, 1.0);
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val VOLUMETRIC_FS = """#version 300 es
        precision mediump float;
        in vec3 vNormal;
        in vec3 vWorldPos;
        in float vFalloff;
        uniform vec3 uCamPos;
        uniform vec4 uColor;
        out vec4 fragColor;
        void main() {
            vec3 V = normalize(uCamPos - vWorldPos);
            float edge = pow(abs(dot(normalize(vNormal), V)), 1.6);
            float alpha = uColor.a * edge * (1.0 - vFalloff) * (1.0 - vFalloff * 0.4);
            if (alpha < 0.01) discard;
            fragColor = vec4(uColor.rgb * alpha, alpha);
        }
    """

    // ---- Post-Processing Selective Bloom + ACESFilmicToneMapping ----
    const val FULLSCREEN_VS = """#version 300 es
        out vec2 vUv;
        void main() {
            vec2 pos = vec2(
                (gl_VertexID == 1) ? 3.0 : -1.0,
                (gl_VertexID == 2) ? 3.0 : -1.0
            );
            vUv = pos * 0.5 + 0.5;
            gl_Position = vec4(pos, 0.0, 1.0);
        }
    """

    const val BRIGHT_FS = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform sampler2D uScene;
        uniform float uThreshold;
        out vec4 fragColor;
        void main() {
            vec3 col = clamp(texture(uScene, vUv).rgb, vec3(0.0), vec3(8.0));
            float lum = dot(col, vec3(0.2126, 0.7152, 0.0722));
            float soft = smoothstep(uThreshold * 0.75, uThreshold * 1.45, lum);
            fragColor = vec4(col * soft, 1.0);
        }
    """

    const val BLUR_FS = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform sampler2D uTex;
        uniform vec2 uDir;
        out vec4 fragColor;
        void main() {
            float w0 = 0.227027;
            float w1 = 0.1945946;
            float w2 = 0.1216216;
            float w3 = 0.054054;
            vec3 res = texture(uTex, vUv).rgb * w0;
            res += texture(uTex, vUv + uDir * 1.0).rgb * w1;
            res += texture(uTex, vUv - uDir * 1.0).rgb * w1;
            res += texture(uTex, vUv + uDir * 2.0).rgb * w2;
            res += texture(uTex, vUv - uDir * 2.0).rgb * w2;
            res += texture(uTex, vUv + uDir * 3.0).rgb * w3;
            res += texture(uTex, vUv - uDir * 3.0).rgb * w3;
            fragColor = vec4(res, 1.0);
        }
    """

    const val COMPOSITE_FS = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform sampler2D uScene;
        uniform sampler2D uBloom;
        uniform float uBloomStrength;
        uniform float uExposure;
        out vec4 fragColor;

        vec3 acesToneMap(vec3 x) {
            const float a = 2.51;
            const float b = 0.03;
            const float c = 2.43;
            const float d = 0.59;
            const float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            vec3 baseCol = clamp(texture(uScene, vUv).rgb, vec3(0.0), vec3(1.4));
            vec3 bloomCol = clamp(texture(uBloom, vUv).rgb, vec3(0.0), vec3(0.8));
            vec3 hdr = baseCol + bloomCol * uBloomStrength;
            vec3 mapped = acesToneMap(hdr * uExposure);
            // Subtle warm tactical vignette
            vec2 vigUv = vUv * (1.0 - vUv.yx);
            float vig = pow(clamp(vigUv.x * vigUv.y * 15.0, 0.0, 1.0), 0.12);
            mapped *= mix(0.88, 1.0, vig);
            // Gamma to sRGB
            vec3 srgb = pow(max(mapped, vec3(0.0)), vec3(1.0 / 2.2));
            fragColor = vec4(srgb, 1.0);
        }
    """
}
