package com.example.game.render

import android.opengl.GLES30
import android.util.Log

object VoxelShaders {
    const val WORLD_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in float aAo;
layout(location = 4) in float aEmissive;
layout(location = 5) in float aLight;
layout(location = 6) in float aSkyLight;
layout(location = 7) in float aBlockLight;

uniform mat4 uMvp;
uniform mat4 uModel;
uniform vec3 uCamPos;

out vec2 vUv;
out vec3 vNormal;
out vec3 vViewDir;
out vec3 vWorldPos;
out float vAo;
out float vEmissive;
out float vLight;
out float vSkyLight;
out float vBlockLight;
out float vDist;

void main() {
    vec4 worldPos4 = uModel * vec4(aPos, 1.0);
    vec3 worldPos = worldPos4.xyz;
    gl_Position = uMvp * vec4(aPos, 1.0);
    vec3 toCam = uCamPos - worldPos;
    vec3 mn = mat3(uModel) * aNormal;
    float mnLen = length(mn);
    vUv = aUv;
    vNormal = (mnLen > 1e-5) ? (mn / mnLen) : aNormal;
    vViewDir = toCam;
    vWorldPos = worldPos;
    vAo = aAo;
    vEmissive = aEmissive;
    vLight = aLight;
    vSkyLight = aSkyLight;
    vBlockLight = aBlockLight;
    vDist = length(toCam);
}
"""

    const val WORLD_FRAG = """#version 300 es
precision mediump float;

in highp vec2 vUv;
in vec3 vNormal;
in highp vec3 vViewDir;
in float vAo;
in float vEmissive;
in float vLight;
in highp vec3 vWorldPos;
in float vSkyLight;
in float vBlockLight;
in float vDist;

uniform sampler2D uAtlas;
uniform sampler2D uNormalAtlas;
uniform float uNormalStrength;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyAmbient;
uniform vec3 uFogColor;
uniform float uFogStart;
uniform float uFogEnd;
uniform vec4 uTintColor;
uniform float uAlphaCutoff;
uniform float uDayBrightness;
uniform float uTime;
uniform float uFlashlightOn;
uniform highp vec3 uFlashlightPos;
uniform highp vec3 uFlashlightDir;

out vec4 fragColor;

vec3 perturbNormal(vec3 N, highp vec3 p, highp vec2 uv, vec3 mapN, float strength) {
    highp vec3 dp1 = dFdx(p);
    highp vec3 dp2 = dFdy(p);
    highp vec2 duv1 = dFdx(uv);
    highp vec2 duv2 = dFdy(uv);

    highp vec3 nHigh = normalize(N);
    highp vec3 dp2perp = cross(dp2, nHigh);
    highp vec3 dp1perp = cross(nHigh, dp1);
    highp vec3 T = dp2perp * duv1.x + dp1perp * duv2.x;
    highp vec3 B = dp2perp * duv1.y + dp1perp * duv2.y;

    highp float maxLen2 = max(dot(T, T), dot(B, B));
    if (maxLen2 < 1e-8) return N;
    highp float invMax = inversesqrt(maxLen2);
    highp vec3 tUnit = T * invMax;
    highp vec3 bUnit = B * invMax;

    highp vec3 scaled = normalize(vec3(mapN.xy * strength, max(mapN.z, 0.05)));
    return normalize(tUnit * scaled.x + bUnit * scaled.y + nHigh * scaled.z);
}

void main() {
    vec4 tex = texture(uAtlas, vUv);
    if (tex.a < uAlphaCutoff) discard;

    vec3 n = normalize(vNormal);
    vec3 mapN = texture(uNormalAtlas, vUv).rgb * 2.0 - 1.0;
    if (dot(mapN.xy, mapN.xy) > 0.0004) {
        n = perturbNormal(n, -vViewDir, vUv, mapN, uNormalStrength);
    }

    vec3 l = normalize(uSunDir);
    vec3 v = vViewDir / max(length(vViewDir), 0.0001);
    float ndl = max(dot(n, l), 0.0);

    // Soft 3-band cel-shaded toon ramp (shadow / mid / sunlit)
    float shadowBand = smoothstep(0.08, 0.22, ndl);
    float hiBand = smoothstep(0.56, 0.72, ndl);
    float celFactor = mix(0.08, 0.56, shadowBand) + hiBand * 0.44;

    // Dual-channel voxel lightmap curves (deep dark nights & caves where torches are essential)
    float skyL = clamp(vSkyLight, 0.0, 1.0);
    float blkL = clamp(vBlockLight, 0.0, 1.0);
    float skyCurve = pow(skyL, 1.35);
    float blkCurve = pow(blkL, 1.25);
    float dayBright = clamp(uDayBrightness, 0.0, 1.0);

    // Warm sun highlight tint and cool slate/indigo shadow tint
    vec3 warmTint = vec3(1.06, 0.99, 0.87);
    vec3 coolTint = vec3(0.76, 0.83, 1.00);
    float hemi = 0.5 + 0.5 * n.y;
    float skyScale = mix(0.24, 1.0, dayBright);
    vec3 ambient = uSkyAmbient * mix(coolTint, vec3(1.02, 1.01, 0.99), hemi) * (0.64 + 0.36 * hemi) * skyCurve * skyScale;

    // Direct cel-shaded sun only lands where sky light actually reaches (blocked inside caves & overhangs)
    float sunVis = smoothstep(0.32, 0.88, skyL) * smoothstep(0.06, 0.38, dayBright);
    vec3 sunLit = uSunColor * warmTint * (celFactor * 0.74 * sunVis);

    // Faint cool moonlit rim on outdoor night surfaces so silhouettes remain legible
    vec3 moonDir = -l;
    float moonNdl = max(dot(n, moonDir), 0.0);
    float moonVis = smoothstep(0.35, 0.90, skyL) * (1.0 - dayBright);
    vec3 moonLit = vec3(0.06, 0.085, 0.145) * (0.25 + 0.75 * smoothstep(0.08, 0.45, moonNdl)) * moonVis;

    // Subtle grazing-angle hemisphere rim lift scaled by sky openness
    float rimBase = clamp(1.0 - max(dot(n, v), 0.0), 0.0, 1.0);
    float rim = (rimBase * rimBase * rimBase) * (0.35 + 0.65 * hemi) * 0.14 * skyCurve * mix(0.35, 1.0, dayBright);
    vec3 skyTotal = ambient + sunLit + moonLit + uSkyAmbient * rim;

    // Warm radial block light (torches, lava, lanterns, glowstone, active furnaces) with subtle organic flicker
    float flicker = 0.94 + 0.06 * sin(uTime * 6.5 + vWorldPos.x * 1.7 + vWorldPos.z * 2.3 + vWorldPos.y * 1.1);
    vec3 blockLightCol = vec3(1.06, 0.76, 0.44) * blkCurve * flicker * 1.05;

    // Dynamic player lighting: Cranial Floodlight (4.0), radial flare (3.0), glowstick (2.0), handheld flashlight (1.0)
    vec3 flashCol = vec3(0.0);
    if (uFlashlightOn > 3.5) {
        highp vec3 toFrag = vWorldPos - uFlashlightPos;
        highp float fDist = length(toFrag);
        highp vec3 fDir = toFrag / max(fDist, 0.001);
        float spotCos = dot(fDir, uFlashlightDir);
        float innerCone = smoothstep(0.84, 0.955, spotCos);
        float outerCone = smoothstep(0.62, 0.86, spotCos);
        float fT = clamp(1.0 - fDist / 46.0, 0.0, 1.0);
        float fAtten = fT * fT;
        float fNdl = clamp(dot(n, -fDir) * 0.72 + 0.40, 0.0, 1.0);
        float cT = clamp(1.0 - fDist / 7.5, 0.0, 1.0);
        float closeBounce = cT * cT * 0.36;
        float flashStrength = fAtten * (outerCone * 0.65 + innerCone * 1.08) * fNdl + closeBounce;
        flashCol = vec3(0.95, 0.98, 1.0) * flashStrength * 1.45;
    } else if (uFlashlightOn > 1.5) {
        highp vec3 toFrag = vWorldPos - uFlashlightPos;
        highp float gDist = length(toFrag);
        highp vec3 gDir = toFrag / max(gDist, 0.001);
        float gT = clamp(1.0 - gDist / 10.5, 0.0, 1.0);
        float gNdl = clamp(dot(n, -gDir) * 0.65 + 0.42, 0.0, 1.0);
        float gStrength = gT * gT * gNdl * 0.92;
        vec3 glowHue = (uFlashlightOn > 2.5) ? vec3(1.0, 0.68, 0.34) : vec3(0.42, 1.0, 0.62);
        flashCol = glowHue * gStrength;
    } else if (uFlashlightOn > 0.5) {
        highp vec3 toFrag = vWorldPos - uFlashlightPos;
        highp float fDist = length(toFrag);
        highp vec3 fDir = toFrag / max(fDist, 0.001);
        float spotCos = dot(fDir, uFlashlightDir);
        float innerCone = smoothstep(0.91, 0.975, spotCos);
        float outerCone = smoothstep(0.76, 0.92, spotCos);
        float fT = clamp(1.0 - fDist / 34.0, 0.0, 1.0);
        float fAtten = fT * fT;
        float fNdl = clamp(dot(n, -fDir) * 0.78 + 0.34, 0.0, 1.0);
        float cT = clamp(1.0 - fDist / 5.5, 0.0, 1.0);
        float closeBounce = cT * cT * 0.28;
        float flashStrength = fAtten * (outerCone * 0.55 + innerCone * 0.95) * fNdl + closeBounce;
        flashCol = vec3(1.0, 0.95, 0.82) * flashStrength * 1.15;
    }

    // Near-black indigo minimum visibility floor so sealed caves stay dramatic without pure #000000 clipping
    vec3 minFloor = vec3(0.035, 0.042, 0.065);
    float skyLum = clamp(dot(skyTotal, vec3(0.333)), 0.0, 1.0);
    vec3 diffuse = max(minFloor, skyTotal + blockLightCol * (1.0 - 0.36 * skyLum) + flashCol * (1.0 - 0.22 * skyLum));

    vec3 lit = diffuse * mix(0.80, 1.02, vAo) * vLight;
    vec3 finalRgb = tex.rgb * mix(lit, vec3(1.18), vEmissive) * uTintColor.rgb;

    float fogFactor = clamp((vDist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
    finalRgb = mix(finalRgb, uFogColor, fogFactor * 0.85);

    fragColor = vec4(finalRgb, tex.a * uTintColor.a);
}
"""

    const val SKY_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec2 aPos;
uniform mat4 uInvViewProj;
out highp vec3 vRayDir;
out highp vec2 vNdc;

void main() {
    gl_Position = vec4(aPos, 0.9999, 1.0);
    // Keep unnormalized so interpolation across the fullscreen triangle stays strictly linear
    // (uInvViewProj is rotation-only, so farPos.xyz has magnitude ~1..3 independent of far plane).
    vec4 farPos = uInvViewProj * vec4(aPos, 1.0, 1.0);
    vRayDir = farPos.xyz;
    vNdc = aPos;
}
"""

    const val SKY_FRAG = """#version 300 es
precision mediump float;

in highp vec3 vRayDir;
in highp vec2 vNdc;
uniform vec3 uZenithColor;
uniform vec3 uHorizonColor;
uniform vec3 uSunDir;
uniform highp vec3 uSunClip;
uniform highp float uAspect;
uniform highp float uProjScaleY;
uniform float uNightFactor;
uniform float uTime;
uniform sampler2D uSunTex;
uniform sampler2D uMoonTex;
uniform float uMoonPhaseAngle;
uniform float uBossDim;
uniform float uEndDim;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// Projects onto an isotropic screen-space disc anchored to the exact 3D sun/moon center so
// celestial artwork stays 1:1 circular in every viewing orientation and wide-phone aspect ratio.
vec2 projectDiscUv(highp vec2 ndc, highp vec3 clipXyw, float angularHalfSize) {
    if (clipXyw.z <= 0.08) return vec2(2.0);
    highp vec2 centerNdc = clipXyw.xy / clipXyw.z;
    highp vec2 diffIso = vec2((ndc.x - centerNdc.x) * uAspect, ndc.y - centerNdc.y);
    return diffIso / (angularHalfSize * uProjScaleY);
}

void main() {
    highp vec3 dir = normalize(vRayDir);
    float h = clamp(dir.y, -0.35, 1.0);
    float t = pow(clamp(h, 0.0, 1.0), 0.58);
    vec3 col = mix(uHorizonColor, uZenithColor, t);

    // Subtle below-horizon void fade
    if (dir.y < 0.0) {
        col = mix(uHorizonColor, uZenithColor * 0.45, clamp(-dir.y * 2.2, 0.0, 1.0));
    }

    vec3 sunD = normalize(uSunDir);
    vec3 moonD = -sunD;
    float horizonClip = smoothstep(-0.04, 0.07, dir.y);
    float endFade = 1.0 - clamp(uEndDim, 0.0, 1.0) * 0.92;
    float bossTint = clamp(uBossDim, 0.0, 1.0);

    // Soft atmospheric solar glow behind the cel-shaded sun artwork
    float sunDot = dot(dir, sunD);
    float sunHorizon = smoothstep(-0.12, 0.14, sunD.y);
    float sunGlow = pow(max(sunDot, 0.0), 22.0) * sunHorizon * endFade * (1.0 - uNightFactor * 0.65);
    vec3 glowCol = mix(vec3(1.0, 0.85, 0.54), vec3(1.0, 0.42, 0.56), bossTint * 0.65);
    col += glowCol * sunGlow * 0.52;

    // Crisp twinkling pixel stars at night (drawn behind sun/moon discs)
    if (uNightFactor > 0.06 && dir.y > 0.03) {
        vec2 starUv = floor(dir.xz / (dir.y + 0.25) * 44.0);
        float s = hash21(starUv);
        if (s > 0.983) {
            float twinkle = 0.52 + 0.48 * sin(uTime * 3.0 + s * 100.0);
            float starAlpha = smoothstep(0.03, 0.22, dir.y) * uNightFactor;
            col += vec3(0.90, 0.94, 1.0) * twinkle * starAlpha;
        }
    }

    // Cel-shaded painted Sun sprite with stylized corona & rays
    vec2 sProj = projectDiscUv(vNdc, uSunClip, 0.18);
    if (abs(sProj.x) <= 1.0 && abs(sProj.y) <= 1.0) {
        vec2 suv = vec2(sProj.x * 0.5 + 0.5, 0.5 - sProj.y * 0.5);
        vec4 sTex = texture(uSunTex, suv);
        vec3 sRgb = mix(sTex.rgb, sTex.rgb * vec3(1.08, 0.62, 0.72), bossTint * 0.60);
        float sAlpha = sTex.a * horizonClip * sunHorizon * endFade;
        col = mix(col, sRgb, sAlpha);
    }

    // Cel-shaded painted cratered Moon sprite with live 8-phase spherical terminator shading
    float moonHorizon = smoothstep(-0.12, 0.14, moonD.y);
    float moonGlow = pow(max(dot(dir, moonD), 0.0), 36.0) * moonHorizon * endFade * (0.35 + 0.65 * (0.5 + 0.5 * cos(uMoonPhaseAngle)));
    col += vec3(0.46, 0.62, 0.92) * moonGlow * 0.22;

    vec2 mProj = projectDiscUv(vNdc, -uSunClip, 0.135);
    if (abs(mProj.x) <= 1.0 && abs(mProj.y) <= 1.0) {
        vec2 muv = vec2(mProj.x * 0.5 + 0.5, 0.5 - mProj.y * 0.5);
        vec4 mTex = texture(uMoonTex, muv);
        // Normalize coordinates onto the painted lunar disc (discR = 0.60 in CelestialArtGenerator)
        vec2 sphereXY = vec2(mProj.x, mProj.y) / 0.60;
        float r2 = dot(sphereXY, sphereXY);
        float phaseGlowScale = 0.25 + 0.75 * (0.5 + 0.5 * cos(uMoonPhaseAngle));
        vec3 mRgb = mTex.rgb;
        float mAlpha = mTex.a * horizonClip * moonHorizon * endFade;

        if (r2 <= 1.0) {
            float sz = sqrt(max(1.0 - r2, 0.0));
            vec3 surfN = normalize(vec3(sphereXY, sz));
            vec3 phaseLight = normalize(vec3(sin(uMoonPhaseAngle), 0.08, cos(uMoonPhaseAngle)));
            float ndl = dot(surfN, phaseLight);
            float litBand = smoothstep(-0.08, 0.18, ndl);
            vec3 earthshine = col * 0.35 + vec3(0.055, 0.08, 0.14);
            mRgb = mix(earthshine, mTex.rgb * 1.06, litBand);
            mRgb = mix(mRgb, mRgb * vec3(1.12, 0.72, 0.88), bossTint * 0.55);
        } else {
            mAlpha *= phaseGlowScale;
        }
        col = mix(col, mRgb, mAlpha);
    }

    fragColor = vec4(col, 1.0);
}
"""

    const val COLOR_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
uniform mat4 uMvp;

void main() {
    gl_Position = uMvp * vec4(aPos, 1.0);
}
"""

    const val COLOR_FRAG = """#version 300 es
precision mediump float;
uniform vec4 uColor;
out vec4 fragColor;
void main() {
    fragColor = uColor;
}
"""

    fun compileProgram(vertSrc: String, fragSrc: String, tag: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc, "$tag-VS")
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc, "$tag-FS")
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("VoxelShaders", "Link failed [$tag]: ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String, label: String): Int {
        val sh = GLES30.glCreateShader(type)
        GLES30.glShaderSource(sh, src)
        GLES30.glCompileShader(sh)
        val status = IntArray(1)
        GLES30.glGetShaderiv(sh, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("VoxelShaders", "Compile failed [$label]: ${GLES30.glGetShaderInfoLog(sh)}")
        }
        return sh
    }
}
