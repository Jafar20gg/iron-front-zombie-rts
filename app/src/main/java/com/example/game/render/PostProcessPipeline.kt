package com.example.game.render

import android.opengl.GLES30

class PostProcessPipeline {
    private var brightProgram = 0
    private var blurProgram = 0
    private var compositeProgram = 0
    private var emptyVao = 0

    private var sceneFbo = 0
    private var sceneColorTex = 0
    private var sceneDepthRb = 0

    private var bloomFboA = 0
    private var bloomTexA = 0
    private var bloomFboB = 0
    private var bloomTexB = 0

    private var width = 0
    private var height = 0
    private var halfW = 0
    private var halfH = 0
    var isReady = false
        private set

    // Uniform locations
    private var uBrightScene = 0
    private var uBrightThreshold = 0
    private var uBlurTex = 0
    private var uBlurDir = 0
    private var uCompScene = 0
    private var uCompBloom = 0
    private var uCompStrength = 0
    private var uCompExposure = 0

    fun initPrograms(compileProgram: (String, String) -> Int) {
        brightProgram = compileProgram(PbrShaders.FULLSCREEN_VS, PbrShaders.BRIGHT_FS)
        uBrightScene = GLES30.glGetUniformLocation(brightProgram, "uScene")
        uBrightThreshold = GLES30.glGetUniformLocation(brightProgram, "uThreshold")

        blurProgram = compileProgram(PbrShaders.FULLSCREEN_VS, PbrShaders.BLUR_FS)
        uBlurTex = GLES30.glGetUniformLocation(blurProgram, "uTex")
        uBlurDir = GLES30.glGetUniformLocation(blurProgram, "uDir")

        compositeProgram = compileProgram(PbrShaders.FULLSCREEN_VS, PbrShaders.COMPOSITE_FS)
        uCompScene = GLES30.glGetUniformLocation(compositeProgram, "uScene")
        uCompBloom = GLES30.glGetUniformLocation(compositeProgram, "uBloom")
        uCompStrength = GLES30.glGetUniformLocation(compositeProgram, "uBloomStrength")
        uCompExposure = GLES30.glGetUniformLocation(compositeProgram, "uExposure")

        val vaos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        emptyVao = vaos[0]
    }

    fun ensureSize(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        if (w == width && h == height && isReady) return
        if (brightProgram == 0 || blurProgram == 0 || compositeProgram == 0) {
            isReady = false
            return
        }
        deleteFbos()
        width = w
        height = h
        halfW = (w / 2).coerceAtLeast(1)
        halfH = (h / 2).coerceAtLeast(1)

        // Use universal GL_RGBA8 across Android GPUs to avoid driver bugs with RGBA16F linear filtering
        isReady = createFbos(useFloat = false)
        if (!isReady) {
            deleteFbos()
        }
    }

    private fun createFbos(useFloat: Boolean): Boolean {
        val internalFmt = if (useFloat) GLES30.GL_RGBA16F else GLES30.GL_RGBA8
        val dataType = if (useFloat) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE

        // Main Scene FBO + Depth Renderbuffer
        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glGenRenderbuffers(1, rbs, 0)
        sceneFbo = fbos[0]
        sceneColorTex = texs[0]
        sceneDepthRb = rbs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, width, height, 0, GLES30.GL_RGBA, dataType, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, sceneDepthRb)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, width, height)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, sceneColorTex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, sceneDepthRb)
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            return false
        }

        // Half-res Bloom Ping-Pong FBOs
        fun makeBloom(w: Int, h: Int): Pair<Int, Int>? {
            val f = IntArray(1)
            val t = IntArray(1)
            GLES30.glGenFramebuffers(1, f, 0)
            GLES30.glGenTextures(1, t, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t[0])
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, w, h, 0, GLES30.GL_RGBA, dataType, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, f[0])
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, t[0], 0)
            return if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) {
                f[0] to t[0]
            } else null
        }

        val a = makeBloom(halfW, halfH) ?: run {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            return false
        }
        val b = makeBloom(halfW, halfH) ?: run {
            GLES30.glDeleteFramebuffers(1, intArrayOf(a.first), 0)
            GLES30.glDeleteTextures(1, intArrayOf(a.second), 0)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            return false
        }
        bloomFboA = a.first; bloomTexA = a.second
        bloomFboB = b.first; bloomTexB = b.second
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return true
    }

    fun beginScene() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glViewport(0, 0, width, height)
    }

    fun applyBloomAndComposite(bloomStrength: Float, threshold: Float, exposure: Float, extraBlurPasses: Int) {
        if (!isReady || brightProgram == 0 || blurProgram == 0 || compositeProgram == 0) return
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glBindVertexArray(emptyVao)

        // 1. Bright extract -> bloomFboA
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
        GLES30.glViewport(0, 0, halfW, halfH)
        GLES30.glUseProgram(brightProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
        GLES30.glUniform1i(uBrightScene, 0)
        GLES30.glUniform1f(uBrightThreshold, threshold)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        // 2. Separable Gaussian blur ping-pong
        GLES30.glUseProgram(blurProgram)
        GLES30.glUniform1i(uBlurTex, 0)
        val passes = extraBlurPasses.coerceIn(1, 3)
        for (i in 0 until passes) {
            val spread = 1.1f + i * 0.5f
            // Horizontal: A -> B
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
            GLES30.glUniform2f(uBlurDir, spread / halfW, 0f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

            // Vertical: B -> A
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexB)
            GLES30.glUniform2f(uBlurDir, 0f, spread / halfH)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        }

        // 3. Final ACESFilmicToneMapping + selective bloom composite to screen
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glUseProgram(compositeProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
        GLES30.glUniform1i(uCompScene, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
        GLES30.glUniform1i(uCompBloom, 1)
        GLES30.glUniform1f(uCompStrength, bloomStrength)
        GLES30.glUniform1f(uCompExposure, exposure)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        GLES30.glBindVertexArray(0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
    }

    private fun deleteFbos() {
        val fbos = intArrayOf(sceneFbo, bloomFboA, bloomFboB).filter { it != 0 }.toIntArray()
        if (fbos.isNotEmpty()) GLES30.glDeleteFramebuffers(fbos.size, fbos, 0)
        val texs = intArrayOf(sceneColorTex, bloomTexA, bloomTexB).filter { it != 0 }.toIntArray()
        if (texs.isNotEmpty()) GLES30.glDeleteTextures(texs.size, texs, 0)
        if (sceneDepthRb != 0) GLES30.glDeleteRenderbuffers(1, intArrayOf(sceneDepthRb), 0)
        sceneFbo = 0; bloomFboA = 0; bloomFboB = 0
        sceneColorTex = 0; bloomTexA = 0; bloomTexB = 0
        sceneDepthRb = 0
        isReady = false
    }

    fun release() {
        deleteFbos()
        if (emptyVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(emptyVao), 0)
        emptyVao = 0
        if (brightProgram != 0) GLES30.glDeleteProgram(brightProgram)
        if (blurProgram != 0) GLES30.glDeleteProgram(blurProgram)
        if (compositeProgram != 0) GLES30.glDeleteProgram(compositeProgram)
        brightProgram = 0; blurProgram = 0; compositeProgram = 0
    }
}
