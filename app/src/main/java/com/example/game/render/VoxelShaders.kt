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

uniform mat4 uMvp;
uniform vec3 uCamPos;

out vec2 vUv;
out vec3 vNormal;
out vec3 vViewDir;
out float vAo;
out float vEmissive;
out float vLight;
out float vDist;

void main() {
    gl_Position = uMvp * vec4(aPos, 1.0);
    vec3 toCam = uCamPos - aPos;
    vUv = aUv;
    vNormal = aNormal;
    vViewDir = toCam;
    vAo = aAo;
    vEmissive = aEmissive;
    vLight = aLight;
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

    // Warm sun highlight tint and cool slate/indigo shadow tint
    vec3 warmTint = vec3(1.06, 0.99, 0.87);
    vec3 coolTint = vec3(0.76, 0.83, 1.00);
    float hemi = 0.5 + 0.5 * n.y;
    vec3 ambient = uSkyAmbient * mix(coolTint, vec3(1.02, 1.01, 0.99), hemi) * (0.64 + 0.36 * hemi);
    vec3 sunLit = uSunColor * warmTint * (celFactor * 0.72);

    // Subtle grazing-angle hemisphere rim lift (cubic avoids pow(0.0, 3.0) NaN on some GPUs)
    float rimBase = clamp(1.0 - max(dot(n, v), 0.0), 0.0, 1.0);
    float rim = (rimBase * rimBase * rimBase) * (0.35 + 0.65 * hemi) * 0.14;
    vec3 diffuse = ambient + sunLit + uSkyAmbient * rim;

    vec3 lit = diffuse * mix(0.84, 1.02, vAo) * vLight;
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
out vec3 vRayDir;

void main() {
    gl_Position = vec4(aPos, 0.9999, 1.0);
    vec4 farPos = uInvViewProj * vec4(aPos, 1.0, 1.0);
    vRayDir = normalize(farPos.xyz / farPos.w);
}
"""

    const val SKY_FRAG = """#version 300 es
precision mediump float;

in vec3 vRayDir;
uniform vec3 uZenithColor;
uniform vec3 uHorizonColor;
uniform vec3 uSunDir;
uniform float uNightFactor;
uniform float uTime;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec3 dir = normalize(vRayDir);
    float h = clamp(dir.y, -0.35, 1.0);
    float t = pow(clamp(h, 0.0, 1.0), 0.58);
    vec3 col = mix(uHorizonColor, uZenithColor, t);

    // Subtle below-horizon void fade
    if (dir.y < 0.0) {
        col = mix(uHorizonColor, uZenithColor * 0.45, clamp(-dir.y * 2.2, 0.0, 1.0));
    }

    // Sun disc + glow
    float sunDot = dot(dir, normalize(uSunDir));
    float sunGlow = pow(max(sunDot, 0.0), 28.0) * (1.0 - uNightFactor * 0.8);
    float sunDisc = smoothstep(0.9945, 0.997, sunDot) * (1.0 - uNightFactor);
    col += vec3(1.0, 0.86, 0.58) * sunGlow * 0.55;
    col = mix(col, vec3(1.0, 0.98, 0.85), sunDisc);

    // Moon disc at night
    float moonDot = dot(dir, -normalize(uSunDir));
    float moonDisc = smoothstep(0.995, 0.9975, moonDot) * uNightFactor;
    col = mix(col, vec3(0.84, 0.9, 1.0), moonDisc);

    // Crisp twinkling pixel stars at night
    if (uNightFactor > 0.08 && dir.y > 0.03) {
        vec2 starUv = floor(dir.xz / (dir.y + 0.25) * 42.0);
        float s = hash21(starUv);
        if (s > 0.985) {
            float twinkle = 0.55 + 0.45 * sin(uTime * 3.0 + s * 100.0);
            col += vec3(0.9, 0.94, 1.0) * twinkle * uNightFactor;
        }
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
