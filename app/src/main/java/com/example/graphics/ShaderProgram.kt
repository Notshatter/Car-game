package com.example.graphics

import android.opengl.GLES20
import android.util.Log

class ShaderProgram(vertexSrc: String, fragmentSrc: String) {
    val programId: Int

    val aPosition: Int
    val aNormal: Int
    val aColor: Int

    val uMvp: Int
    val uModel: Int
    val uLightDir: Int
    val uLightColor: Int
    val uSkyAmbient: Int
    val uGroundAmbient: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uCameraPos: Int
    val uTintColor: Int
    val uSpecular: Int
    val uShininess: Int
    val uEmissive: Int
    val uUseVertexColor: Int
    val uAlpha: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
            val status = IntArray(1)
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e("ShaderProgram", "Link failed: ${GLES20.glGetProgramInfoLog(prog)}")
            }
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")

        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(programId, "uLightColor")
        uSkyAmbient = GLES20.glGetUniformLocation(programId, "uSkyAmbient")
        uGroundAmbient = GLES20.glGetUniformLocation(programId, "uGroundAmbient")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uTintColor = GLES20.glGetUniformLocation(programId, "uTintColor")
        uSpecular = GLES20.glGetUniformLocation(programId, "uSpecular")
        uShininess = GLES20.glGetUniformLocation(programId, "uShininess")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uUseVertexColor = GLES20.glGetUniformLocation(programId, "uUseVertexColor")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ShaderProgram", "Compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            void main() {
                vec4 worldPos = uModel * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vColor = aColor;
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """

        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uSkyAmbient;
            uniform vec3 uGroundAmbient;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uCameraPos;
            uniform vec3 uTintColor;
            uniform float uSpecular;
            uniform float uShininess;
            uniform float uEmissive;
            uniform float uUseVertexColor;
            uniform float uAlpha;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            void main() {
                vec3 baseColor = mix(uTintColor, vColor * uTintColor, uUseVertexColor);
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 H = normalize(L + V);

                float ndl = max(dot(N, L), 0.0);
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi);
                float spec = pow(max(dot(N, H), 0.0), uShininess) * uSpecular * (0.25 + ndl * 0.75);
                // Clearcoat Fresnel rim reflection for glossy supercar paint feel
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * uSpecular * 0.45;
                vec3 lit = baseColor * (ambient + uLightColor * ndl)
                         + uLightColor * spec
                         + uSkyAmbient * fresnel
                         + baseColor * uEmissive;

                float dist = length(vWorldPos - uCameraPos);
                float fogFactor = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.6)), 0.0, 1.0);
                vec3 finalColor = mix(lit, uFogColor, fogFactor);
                gl_FragColor = vec4(finalColor, uAlpha);
            }
        """
    }
}
