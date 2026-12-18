package com.example.graphics

import android.opengl.Matrix

object GlMath {
    fun identity(m: FloatArray) = Matrix.setIdentityM(m, 0)

    fun copy(dst: FloatArray, src: FloatArray) {
        System.arraycopy(src, 0, dst, 0, 16)
    }

    fun perspective(m: FloatArray, fovDeg: Float, aspect: Float, near: Float, far: Float) {
        Matrix.perspectiveM(m, 0, fovDeg, aspect, near, far)
    }

    fun lookAt(
        m: FloatArray,
        eyeX: Float, eyeY: Float, eyeZ: Float,
        centerX: Float, centerY: Float, centerZ: Float,
        upX: Float = 0f, upY: Float = 1f, upZ: Float = 0f,
    ) {
        Matrix.setLookAtM(m, 0, eyeX, eyeY, eyeZ, centerX, centerY, centerZ, upX, upY, upZ)
    }

    fun multiply(out: FloatArray, a: FloatArray, b: FloatArray) {
        Matrix.multiplyMM(out, 0, a, 0, b, 0)
    }

    fun translate(m: FloatArray, x: Float, y: Float, z: Float) {
        Matrix.translateM(m, 0, x, y, z)
    }

    fun rotateY(m: FloatArray, deg: Float) {
        Matrix.rotateM(m, 0, deg, 0f, 1f, 0f)
    }

    fun rotateX(m: FloatArray, deg: Float) {
        Matrix.rotateM(m, 0, deg, 1f, 0f, 0f)
    }

    fun rotateZ(m: FloatArray, deg: Float) {
        Matrix.rotateM(m, 0, deg, 0f, 0f, 1f)
    }

    fun scale(m: FloatArray, sx: Float, sy: Float, sz: Float) {
        Matrix.scaleM(m, 0, sx, sy, sz)
    }
}
