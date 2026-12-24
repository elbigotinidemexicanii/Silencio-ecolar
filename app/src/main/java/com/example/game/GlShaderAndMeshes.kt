package com.example.game

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

object GlShaders {
    const val VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec4 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        void main() {
            vec4 worldPos = uModelMatrix * aPosition;
            vWorldPos = worldPos.xyz;
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vTexCoord = aTexCoord;
            gl_Position = uMVPMatrix * aPosition;
        }
    """

    const val FRAGMENT_SHADER = """
        precision mediump float;
        uniform sampler2D uTexture;
        uniform vec3 uColorTint;
        uniform vec3 uAmbientColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform vec3 uCameraPos;
        uniform vec3 uFlashDir;
        uniform float uFlashOn;
        uniform float uEmissive;
        uniform vec3 uLightPos;
        uniform vec3 uLightColor;
        uniform float uLightStrength;
        uniform float uCctvMode;
        uniform float uTime;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vTexCoord;

        void main() {
            vec4 tex = texture2D(uTexture, vTexCoord);
            vec3 baseColor = tex.rgb * uColorTint;
            vec3 n = normalize(vNormal);

            // Base ambient + hemisphere tint
            float hemi = 0.72 + 0.28 * n.y;
            vec3 lit = baseColor * uAmbientColor * hemi;

            // Directional subtle sun/moonlight
            vec3 sunDir = normalize(vec3(0.35, 0.85, 0.42));
            float diffSun = max(dot(n, sunDir), 0.0);
            lit += baseColor * uAmbientColor * diffSun * 0.48;

            // Local flickering school fluorescent light
            vec3 toLight = uLightPos - vWorldPos;
            float distL = length(toLight);
            if (distL < 16.0) {
                vec3 lDir = toLight / max(distL, 0.001);
                float att = 1.0 / (1.0 + 0.065 * distL * distL);
                float diffL = max(dot(n, lDir), 0.0) * 0.85 + 0.15;
                lit += baseColor * uLightColor * diffL * att * uLightStrength;
            }

            // Luisa's handheld flashlight cone spotlight
            if (uFlashOn > 0.5) {
                vec3 toFrag = vWorldPos - uCameraPos;
                float distF = length(toFrag);
                if (distF < 20.0) {
                    vec3 fDir = toFrag / max(distF, 0.001);
                    float spot = dot(fDir, normalize(uFlashDir));
                    float cone = smoothstep(0.76, 0.96, spot);
                    float attF = 1.0 / (1.0 + 0.045 * distF * distF);
                    float diffF = max(dot(n, -fDir), 0.0) * 0.8 + 0.2;
                    lit += baseColor * vec3(1.0, 0.95, 0.82) * cone * attF * diffF * 1.95;
                }
            }

            // Emissive objects (eyes, EXIT sign, fluorescent strips, golden Master Key)
            vec3 finalColor = mix(lit, baseColor * 1.25, uEmissive);

            // Exponential atmospheric distance fog
            float camDist = length(vWorldPos - uCameraPos);
            float fogFactor = clamp(exp(-pow(camDist * uFogDensity, 1.55)), 0.0, 1.0);
            finalColor = mix(uFogColor, finalColor, fogFactor);

            // CCTV Security Camera night-vision phosphor filter + scanlines
            if (uCctvMode > 0.5) {
                float lum = dot(finalColor, vec3(0.299, 0.587, 0.114));
                lum = clamp(lum * 1.85 + 0.05, 0.0, 1.0);
                float scan = 0.86 + 0.14 * sin(gl_FragCoord.y * 1.65 + uTime * 9.0);
                finalColor = vec3(lum * 0.42, lum * 1.05, lum * 0.58) * scan;
            }

            gl_FragColor = vec4(finalColor, 1.0);
        }
    """

    fun compileProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }
}

/**
 * Unit cube mesh centered at (0,0,0) with side length 1.0,
 * proper outward face normals and UV coordinates for sharp lighting.
 */
class UnitCubeMesh {
    private val vertices = floatArrayOf(
        // Front (+Z)
        -0.5f, -0.5f, 0.5f,  0f, 0f, 1f,  0f, 1f,
         0.5f, -0.5f, 0.5f,  0f, 0f, 1f,  1f, 1f,
         0.5f,  0.5f, 0.5f,  0f, 0f, 1f,  1f, 0f,
        -0.5f,  0.5f, 0.5f,  0f, 0f, 1f,  0f, 0f,
        // Back (-Z)
         0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 0f, 1f,
        -0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 1f, 1f,
        -0.5f,  0.5f, -0.5f, 0f, 0f, -1f, 1f, 0f,
         0.5f,  0.5f, -0.5f, 0f, 0f, -1f, 0f, 0f,
        // Left (-X)
        -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, 0f, 1f,
        -0.5f, -0.5f,  0.5f, -1f, 0f, 0f, 1f, 1f,
        -0.5f,  0.5f,  0.5f, -1f, 0f, 0f, 1f, 0f,
        -0.5f,  0.5f, -0.5f, -1f, 0f, 0f, 0f, 0f,
        // Right (+X)
         0.5f, -0.5f,  0.5f, 1f, 0f, 0f,  0f, 1f,
         0.5f, -0.5f, -0.5f, 1f, 0f, 0f,  1f, 1f,
         0.5f,  0.5f, -0.5f, 1f, 0f, 0f,  1f, 0f,
         0.5f,  0.5f,  0.5f, 1f, 0f, 0f,  0f, 0f,
        // Top (+Y)
        -0.5f,  0.5f,  0.5f, 0f, 1f, 0f,  0f, 1f,
         0.5f,  0.5f,  0.5f, 0f, 1f, 0f,  1f, 1f,
         0.5f,  0.5f, -0.5f, 0f, 1f, 0f,  1f, 0f,
        -0.5f,  0.5f, -0.5f, 0f, 1f, 0f,  0f, 0f,
        // Bottom (-Y)
        -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0f, 1f,
         0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 1f, 1f,
         0.5f, -0.5f,  0.5f, 0f, -1f, 0f, 1f, 0f,
        -0.5f, -0.5f,  0.5f, 0f, -1f, 0f, 0f, 0f
    )

    private val indices = shortArrayOf(
        0, 1, 2, 0, 2, 3,
        4, 5, 6, 4, 6, 7,
        8, 9, 10, 8, 10, 11,
        12, 13, 14, 12, 14, 15,
        16, 17, 18, 16, 18, 19,
        20, 21, 22, 20, 22, 23
    )

    val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(vertices)
        .apply { position(0) }

    val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
        .order(ByteOrder.nativeOrder())
        .asShortBuffer()
        .put(indices)
        .apply { position(0) }

    val indexCount = indices.size
    val strideBytes = 8 * 4
}
