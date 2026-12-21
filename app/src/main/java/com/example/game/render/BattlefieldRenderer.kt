package com.example.game.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.data.BuildingType
import com.example.game.data.CampaignId
import com.example.game.data.GameCatalog
import com.example.game.data.GamePhase
import com.example.game.data.GraphicsQuality
import com.example.game.data.ProjectedItem
import com.example.game.data.RenderBuilding
import com.example.game.data.RenderMuzzleFlash
import com.example.game.data.RenderPlane
import com.example.game.data.RenderSnapshot
import com.example.game.data.RenderUnit
import com.example.game.data.RenderWreck
import com.example.game.data.Team
import com.example.game.data.UnitType
import com.example.game.sim.TerrainMap
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class BattlefieldRenderer(
    private val snapshotProvider: () -> RenderSnapshot,
    private val terrainProvider: () -> TerrainMap,
    private val cameraProvider: () -> CameraStateSnapshot,
    private val onProjectedItems: (List<ProjectedItem>, Int, Int) -> Unit,
    private val onFrameTick: (Float) -> Unit
) : GLSurfaceView.Renderer {

    data class CameraStateSnapshot(
        val targetX: Float,
        val targetZ: Float,
        val distance: Float,
        val yaw: Float,
        val pitch: Float,
        val shake: Float,
        val phase: GamePhase,
        val showHpBars: Boolean,
        val showUnitIcons: Boolean,
        val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH
    )

    // Shader programs
    private var pbrProgram = 0
    private var fallbackProgram = 0
    private var usingFallback = false
    private var waterProgram = 0
    private var grassProgram = 0
    private var unlitProgram = 0
    private var volumetricProgram = 0
    private var shadowProgram = 0
    private val postProcess = PostProcessPipeline()

    // Fallback lit shader uniforms
    private var uFMvp = 0; private var uFModel = 0; private var uFSunDir = 0
    private var uFTint = 0; private var uFAlpha = 0; private var uFTex = 0
    private var uFUseTex = 0; private var uFShaderMode = 0

    // Active quality state (switches live on GL thread)
    private var activeQuality: GraphicsQuality = GraphicsQuality.HIGH

    // Directional sun shadow map FBO
    private var shadowSize = 2048
    private var shadowFbo = 0
    private var shadowTex = 0
    private var shadowReady = false
    private val lightProj = FloatArray(16)
    private val lightView = FloatArray(16)
    private val lightVp = FloatArray(16)

    // Shadow shader uniforms
    private var uSMvp = 0

    // PBR shader uniforms
    private var uMvp = 0; private var uModel = 0; private var uLightVp = 0
    private var uCamPos = 0; private var uSunDir = 0; private var uSunColor = 0
    private var uTint = 0; private var uEmissive = 0; private var uFogColor = 0
    private var uFogDensity = 0; private var uAlpha = 0
    private var uMetallic = 0; private var uRoughness = 0; private var uNormalStrength = 0
    private var uFlash = 0; private var uWaterLevel = 0; private var uHighGround = 0
    private var uShadowSize = 0; private var uPcfSamples = 0
    private var uShaderMode = 0; private var uTime = 0
    private var uUvOffsetX = 0; private var uUvScale = 0; private var uSwayAmp = 0
    private var uUseTex = 0; private var uUseNormalMap = 0; private var uUseRoughMap = 0
    private var uUseShadow = 0; private var uToneMapInline = 0; private var uIsDesert = 0
    private var uTex = 0; private var uNormalMap = 0; private var uRoughMap = 0
    private var uRockTex = 0; private var uRockNormalMap = 0; private var uShadowMap = 0

    // Water shader uniforms
    private var uWMvp = 0; private var uWModel = 0; private var uWTime = 0
    private var uWCamPos = 0; private var uWSunDir = 0; private var uWSunColor = 0
    private var uWShallow = 0; private var uWDeep = 0; private var uWSky = 0
    private var uWFogColor = 0; private var uWFogDensity = 0; private var uWToneMap = 0
    private var uWNormalTex = 0

    // Instanced grass shader uniforms
    private var uGVp = 0; private var uGLightVp = 0; private var uGTime = 0
    private var uGTex = 0; private var uGShadowMap = 0; private var uGSunColor = 0
    private var uGFogColor = 0; private var uGFogDensity = 0; private var uGShadowSize = 0
    private var uGUseShadow = 0; private var uGToneMap = 0

    // Unlit shader uniforms
    private var uUMvp = 0; private var uUColor = 0; private var uUTex = 0
    private var uUUseTex = 0; private var uUToneMap = 0

    // Volumetric cone shader uniforms
    private var uVMvp = 0; private var uVModel = 0; private var uVCamPos = 0; private var uVColor = 0

    // Textures & meshes
    private val textures = ProceduralTextures()
    private var terrainMesh: GlMesh? = null
    private var waterMesh: GlMesh? = null
    private var grassBatch: InstancedGrassBatch? = null
    private var fernBatch: InstancedGrassBatch? = null
    private var bushBatch: InstancedGrassBatch? = null
    private var builtCampaignId: CampaignId? = null
    private var builtFoliageQuality: GraphicsQuality? = null

    private var boxMesh: GlMesh? = null
    private var quadMesh: GlMesh? = null
    private var vQuadMesh: GlMesh? = null
    private var cylMesh: GlMesh? = null
    private var coneMesh: GlMesh? = null
    private var slopedHullMesh: GlMesh? = null
    private var slopedTurretMesh: GlMesh? = null
    private var sandbagMesh: GlMesh? = null
    private var boulderMesh: GlMesh? = null
    private var pineTierMesh: GlMesh? = null
    private var oakCardMesh: GlMesh? = null
    private var blimpHullMesh: GlMesh? = null
    private var volConeMesh: GlMesh? = null
    private var barbedCoilMesh: GlMesh? = null

    // Matrices & scratch buffers
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val scratchIn = FloatArray(4)
    private val scratchOut = FloatArray(4)
    private var camPosX = 0f; private var camPosY = 25f; private var camPosZ = 25f

    @Volatile var viewportW = 1280
        private set
    @Volatile var viewportH = 720
        private set
    @Volatile private var latestInvVp = FloatArray(16)
    @Volatile private var latestVp = FloatArray(16)
    private var lastFrameNs = 0L
    private var initStage = 0
    private var inlineToneMap = 0
    private var currentSunDir = floatArrayOf(0.55f, 0.72f, 0.42f)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        // Progressive warm-up so frame 0 swaps immediately (<15ms), preventing
        // Android 14+ SurfaceSyncGroup 1000ms transaction timeouts.
        initStage = 0
        shadowReady = false
        builtCampaignId = null
        builtFoliageQuality = null
        terrainMesh = null
        waterMesh = null
        lastFrameNs = System.nanoTime()
    }

    private fun initShaders() {
        shadowProgram = compileProgram(PbrShaders.SHADOW_VS, PbrShaders.SHADOW_FS)
        if (shadowProgram != 0) {
            uSMvp = GLES30.glGetUniformLocation(shadowProgram, "uMvp")
        }

        fallbackProgram = compileProgram(PbrShaders.FALLBACK_VS, PbrShaders.FALLBACK_FS)
        if (fallbackProgram != 0) {
            uFMvp = GLES30.glGetUniformLocation(fallbackProgram, "uMvp")
            uFModel = GLES30.glGetUniformLocation(fallbackProgram, "uModel")
            uFSunDir = GLES30.glGetUniformLocation(fallbackProgram, "uSunDir")
            uFTint = GLES30.glGetUniformLocation(fallbackProgram, "uTint")
            uFAlpha = GLES30.glGetUniformLocation(fallbackProgram, "uAlpha")
            uFTex = GLES30.glGetUniformLocation(fallbackProgram, "uTex")
            uFUseTex = GLES30.glGetUniformLocation(fallbackProgram, "uUseTex")
            uFShaderMode = GLES30.glGetUniformLocation(fallbackProgram, "uShaderMode")
        }

        pbrProgram = compileProgram(PbrShaders.PBR_VS, PbrShaders.PBR_FS)
        usingFallback = (pbrProgram == 0 && fallbackProgram != 0)
        if (usingFallback) {
            android.util.Log.w("BattlefieldRenderer", "PBR shader unavailable; using compatible fallback shader")
        }
        if (pbrProgram != 0) {
            uMvp = GLES30.glGetUniformLocation(pbrProgram, "uMvp")
            uModel = GLES30.glGetUniformLocation(pbrProgram, "uModel")
            uLightVp = GLES30.glGetUniformLocation(pbrProgram, "uLightVp")
            uCamPos = GLES30.glGetUniformLocation(pbrProgram, "uCamPos")
            uSunDir = GLES30.glGetUniformLocation(pbrProgram, "uSunDir")
            uSunColor = GLES30.glGetUniformLocation(pbrProgram, "uSunColor")
            uTint = GLES30.glGetUniformLocation(pbrProgram, "uTint")
            uEmissive = GLES30.glGetUniformLocation(pbrProgram, "uEmissive")
            uFogColor = GLES30.glGetUniformLocation(pbrProgram, "uFogColor")
            uFogDensity = GLES30.glGetUniformLocation(pbrProgram, "uFogDensity")
            uAlpha = GLES30.glGetUniformLocation(pbrProgram, "uAlpha")
            uMetallic = GLES30.glGetUniformLocation(pbrProgram, "uMetallic")
            uRoughness = GLES30.glGetUniformLocation(pbrProgram, "uRoughness")
            uNormalStrength = GLES30.glGetUniformLocation(pbrProgram, "uNormalStrength")
            uFlash = GLES30.glGetUniformLocation(pbrProgram, "uFlash")
            uWaterLevel = GLES30.glGetUniformLocation(pbrProgram, "uWaterLevel")
            uHighGround = GLES30.glGetUniformLocation(pbrProgram, "uHighGround")
            uShadowSize = GLES30.glGetUniformLocation(pbrProgram, "uShadowSize")
            uPcfSamples = GLES30.glGetUniformLocation(pbrProgram, "uPcfSamples")
            uShaderMode = GLES30.glGetUniformLocation(pbrProgram, "uShaderMode")
            uTime = GLES30.glGetUniformLocation(pbrProgram, "uTime")
            uUvOffsetX = GLES30.glGetUniformLocation(pbrProgram, "uUvOffsetX")
            uUvScale = GLES30.glGetUniformLocation(pbrProgram, "uUvScale")
            uSwayAmp = GLES30.glGetUniformLocation(pbrProgram, "uSwayAmp")
            uUseTex = GLES30.glGetUniformLocation(pbrProgram, "uUseTex")
            uUseNormalMap = GLES30.glGetUniformLocation(pbrProgram, "uUseNormalMap")
            uUseRoughMap = GLES30.glGetUniformLocation(pbrProgram, "uUseRoughMap")
            uUseShadow = GLES30.glGetUniformLocation(pbrProgram, "uUseShadow")
            uToneMapInline = GLES30.glGetUniformLocation(pbrProgram, "uToneMapInline")
            uIsDesert = GLES30.glGetUniformLocation(pbrProgram, "uIsDesert")
            uTex = GLES30.glGetUniformLocation(pbrProgram, "uTex")
            uNormalMap = GLES30.glGetUniformLocation(pbrProgram, "uNormalMap")
            uRoughMap = GLES30.glGetUniformLocation(pbrProgram, "uRoughMap")
            uRockTex = GLES30.glGetUniformLocation(pbrProgram, "uRockTex")
            uRockNormalMap = GLES30.glGetUniformLocation(pbrProgram, "uRockNormalMap")
            uShadowMap = GLES30.glGetUniformLocation(pbrProgram, "uShadowMap")
        }

        waterProgram = compileProgram(PbrShaders.WATER_VS, PbrShaders.WATER_FS)
        if (waterProgram != 0) {
            uWMvp = GLES30.glGetUniformLocation(waterProgram, "uMvp")
            uWModel = GLES30.glGetUniformLocation(waterProgram, "uModel")
            uWTime = GLES30.glGetUniformLocation(waterProgram, "uTime")
            uWCamPos = GLES30.glGetUniformLocation(waterProgram, "uCamPos")
            uWSunDir = GLES30.glGetUniformLocation(waterProgram, "uSunDir")
            uWSunColor = GLES30.glGetUniformLocation(waterProgram, "uSunColor")
            uWShallow = GLES30.glGetUniformLocation(waterProgram, "uShallowColor")
            uWDeep = GLES30.glGetUniformLocation(waterProgram, "uDeepColor")
            uWSky = GLES30.glGetUniformLocation(waterProgram, "uSkyColor")
            uWFogColor = GLES30.glGetUniformLocation(waterProgram, "uFogColor")
            uWFogDensity = GLES30.glGetUniformLocation(waterProgram, "uFogDensity")
            uWToneMap = GLES30.glGetUniformLocation(waterProgram, "uToneMapInline")
            uWNormalTex = GLES30.glGetUniformLocation(waterProgram, "uWaterNormal")
        }

        grassProgram = compileProgram(PbrShaders.INSTANCED_GRASS_VS, PbrShaders.INSTANCED_GRASS_FS)
        if (grassProgram != 0) {
            uGVp = GLES30.glGetUniformLocation(grassProgram, "uVp")
            uGLightVp = GLES30.glGetUniformLocation(grassProgram, "uLightVp")
            uGTime = GLES30.glGetUniformLocation(grassProgram, "uTime")
            uGTex = GLES30.glGetUniformLocation(grassProgram, "uTex")
            uGShadowMap = GLES30.glGetUniformLocation(grassProgram, "uShadowMap")
            uGSunColor = GLES30.glGetUniformLocation(grassProgram, "uSunColor")
            uGFogColor = GLES30.glGetUniformLocation(grassProgram, "uFogColor")
            uGFogDensity = GLES30.glGetUniformLocation(grassProgram, "uFogDensity")
            uGShadowSize = GLES30.glGetUniformLocation(grassProgram, "uShadowSize")
            uGUseShadow = GLES30.glGetUniformLocation(grassProgram, "uUseShadow")
            uGToneMap = GLES30.glGetUniformLocation(grassProgram, "uToneMapInline")
        }

        unlitProgram = compileProgram(PbrShaders.UNLIT_VS, PbrShaders.UNLIT_FS)
        if (unlitProgram != 0) {
            uUMvp = GLES30.glGetUniformLocation(unlitProgram, "uMvp")
            uUColor = GLES30.glGetUniformLocation(unlitProgram, "uColor")
            uUTex = GLES30.glGetUniformLocation(unlitProgram, "uTex")
            uUUseTex = GLES30.glGetUniformLocation(unlitProgram, "uUseTex")
            uUToneMap = GLES30.glGetUniformLocation(unlitProgram, "uToneMapInline")
        }

        volumetricProgram = compileProgram(PbrShaders.VOLUMETRIC_VS, PbrShaders.VOLUMETRIC_FS)
        if (volumetricProgram != 0) {
            uVMvp = GLES30.glGetUniformLocation(volumetricProgram, "uMvp")
            uVModel = GLES30.glGetUniformLocation(volumetricProgram, "uModel")
            uVCamPos = GLES30.glGetUniformLocation(volumetricProgram, "uCamPos")
            uVColor = GLES30.glGetUniformLocation(volumetricProgram, "uColor")
        }

        postProcess.initPrograms(::compileProgram)
    }

    private fun initMeshes() {
        boxMesh = MeshBuilder.buildBox(1f, 1f, 1f, 1f, 1f, 1f)
        quadMesh = MeshBuilder.buildFlatQuad()
        vQuadMesh = GeometryFactory.buildVerticalQuad()
        cylMesh = MeshBuilder.buildCylinder(0.5f, 1f, 16)
        coneMesh = MeshBuilder.buildCone(0.5f, 1f, 12)
        slopedHullMesh = GeometryFactory.buildSlopedHull()
        slopedTurretMesh = GeometryFactory.buildSlopedTurret()
        sandbagMesh = GeometryFactory.buildSandbagMesh()
        boulderMesh = GeometryFactory.buildBoulderMesh(7)
        pineTierMesh = GeometryFactory.buildPineTierMesh()
        oakCardMesh = GeometryFactory.buildCrossCardMesh(isFlatCluster = true)
        blimpHullMesh = GeometryFactory.buildBlimpHullMesh()
        volConeMesh = GeometryFactory.buildVolumetricConeMesh(18)
        barbedCoilMesh = GeometryFactory.buildBarbedCoilMesh()
    }

    private fun initShadowFbo(size: Int) {
        if (shadowFbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
        if (shadowTex != 0) GLES30.glDeleteTextures(1, intArrayOf(shadowTex), 0)
        shadowSize = size
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        shadowFbo = fbos[0]
        shadowTex = texs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            shadowSize, shadowSize, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
            GLES30.GL_TEXTURE_2D, shadowTex, 0
        )
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        shadowReady = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 1.0f, 3000.0f)
        if (initStage >= 5 && activeQuality == GraphicsQuality.ULTRA && activeQuality.enableBloom) {
            postProcess.ensureSize(viewportW, viewportH)
        }
    }

    private var glFaultLogged = false

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
        lastFrameNs = nowNs

        try {
            // Progressive warm-up: frame 0 clears to #101511 and swaps in <15ms
            if (initStage < 5) {
                GLES30.glViewport(0, 0, viewportW, viewportH)
                GLES30.glClearColor(0.063f, 0.082f, 0.067f, 1f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
                when (initStage) {
                    0 -> {
                        activeQuality = cameraProvider().graphicsQuality
                        initStage = 1
                    }
                    1 -> {
                        initShaders()
                        initStage = 2
                    }
                    2 -> {
                        initMeshes()
                        initStage = 3
                    }
                    3 -> {
                        try {
                            textures.createTerrainStage(activeQuality)
                            textures.createStructureStage(activeQuality)
                        } catch (oom: OutOfMemoryError) {
                            android.util.Log.e("BattlefieldRenderer", "OOM generating PBR textures; downgrading to MEDIUM", oom)
                            activeQuality = GraphicsQuality.MEDIUM
                            System.gc()
                            textures.createTerrainStage(activeQuality)
                            textures.createStructureStage(activeQuality)
                        }
                        initStage = 4
                    }
                    4 -> {
                        textures.createNatureAndVfxStage()
                        initShadowFbo(activeQuality.shadowSize)
                        if (activeQuality == GraphicsQuality.ULTRA && activeQuality.enableBloom) {
                            postProcess.ensureSize(viewportW, viewportH)
                        }
                        initStage = 5
                    }
                }
                return
            }
            renderSceneFrame(dt)
        } catch (t: Throwable) {
            if (!glFaultLogged) {
                glFaultLogged = true
                android.util.Log.e("BattlefieldRenderer", "Recovered from GL frame error", t)
            }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, viewportW.coerceAtLeast(1), viewportH.coerceAtLeast(1))
            GLES30.glClearColor(0.063f, 0.082f, 0.067f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        }
    }

    private fun renderSceneFrame(dt: Float) {

        onFrameTick(dt)

        val snap = snapshotProvider()
        val terrain = terrainProvider()
        val cam = cameraProvider()
        val camp = terrain.campaign

        // Live Graphics Quality tier switching
        if (cam.graphicsQuality != activeQuality) {
            val prev = activeQuality
            activeQuality = cam.graphicsQuality
            if (prev.shadowSize != activeQuality.shadowSize) {
                initShadowFbo(activeQuality.shadowSize)
            }
            if (prev.terrainTexSize != activeQuality.terrainTexSize) {
                textures.createTerrainStage(activeQuality)
            }
            if (prev.propTexSize != activeQuality.propTexSize) {
                textures.createStructureStage(activeQuality)
            }
            if (activeQuality == GraphicsQuality.ULTRA && activeQuality.enableBloom) {
                postProcess.ensureSize(viewportW, viewportH)
            }
            builtFoliageQuality = null
        }

        if (builtCampaignId != snap.campaignId || terrainMesh == null) {
            terrainMesh?.release()
            waterMesh?.release()
            terrainMesh = MeshBuilder.buildTerrain(terrain)
            waterMesh = if (!camp.isDesert) GeometryFactory.buildWaterGrid(terrain, 56) else null
            builtCampaignId = snap.campaignId
            builtFoliageQuality = null
        }

        if (builtFoliageQuality != activeQuality) {
            rebuildGrassBatches(terrain, activeQuality)
            builtFoliageQuality = activeQuality
        }

        val sunLen = sqrt(camp.sunDirX * camp.sunDirX + camp.sunDirY * camp.sunDirY + camp.sunDirZ * camp.sunDirZ)
        val sx = camp.sunDirX / sunLen; val sy = camp.sunDirY / sunLen; val sz = camp.sunDirZ / sunLen
        currentSunDir[0] = sx; currentSunDir[1] = sy; currentSunDir[2] = sz

        val fogDensity = 0.0010f
        val fogR = camp.fogColorR * 0.36f
        val fogG = camp.fogColorG * 0.38f
        val fogB = camp.fogColorB * 0.42f
        val sunR = 1.38f; val sunG = 1.24f; val sunB = 1.00f
        val useBloom = (activeQuality == GraphicsQuality.ULTRA && activeQuality.enableBloom && postProcess.isReady && !usingFallback)
        inlineToneMap = if (useBloom) 0 else 1

        // ---- PASS 1: PCF Soft Shadow Map ----
        if (shadowReady && shadowProgram != 0 && !usingFallback) {
            val orthoExtent = 62f
            Matrix.orthoM(lightProj, 0, -orthoExtent, orthoExtent, -orthoExtent, orthoExtent, 6f, 210f)
            Matrix.setLookAtM(
                lightView, 0,
                cam.targetX + sx * 85f, 2f + sy * 85f, cam.targetZ + sz * 85f,
                cam.targetX, 1.2f, cam.targetZ, 0f, 1f, 0f
            )
            Matrix.multiplyMM(lightVp, 0, lightProj, 0, lightView, 0)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glViewport(0, 0, shadowSize, shadowSize)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glCullFace(GLES30.GL_FRONT)
            GLES30.glUseProgram(shadowProgram)
            renderShadowCasters(snap, cam.targetX, cam.targetZ)
            GLES30.glCullFace(GLES30.GL_BACK)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        }

        // Compute camera world position for PBR Fresnel / specular / water reflections
        val shakeX = if (cam.shake > 0.01f) sin(snap.timeSec * 52f) * cam.shake * 0.85f else 0f
        val shakeY = if (cam.shake > 0.01f) cos(snap.timeSec * 47f) * cam.shake * 0.55f else 0f
        val targetY = terrain.heightAt(cam.targetX, cam.targetZ) + shakeY
        camPosX = cam.targetX + shakeX + cos(cam.yaw) * cos(cam.pitch) * cam.distance
        camPosY = targetY + sin(cam.pitch) * cam.distance
        camPosZ = cam.targetZ + sin(cam.yaw) * cos(cam.pitch) * cam.distance

        GlMath.buildViewMatrix(viewMatrix, cam.targetX + shakeX, targetY, cam.targetZ, cam.distance, cam.yaw, cam.pitch)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.invertM(invVpMatrix, 0, vpMatrix, 0)
        synchronized(this) {
            System.arraycopy(vpMatrix, 0, latestVp, 0, 16)
            System.arraycopy(invVpMatrix, 0, latestInvVp, 0, 16)
        }

        // ---- PASS 2: Main Battlefield Scene ----
        if (useBloom) {
            postProcess.beginScene()
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, viewportW, viewportH)
        }
        // Natural blue-slate sky / desert dusk horizon (never pure blinding white)
        if (camp.isDesert) {
            GLES30.glClearColor(0.26f, 0.22f, 0.16f, 1f)
        } else {
            GLES30.glClearColor(0.14f, 0.21f, 0.28f, 1f)
        }
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        val shadowFlag = if (shadowReady && !usingFallback) 1 else 0
        val useNrm = if (activeQuality.enableNormalMaps && !usingFallback) 1 else 0

        bindMainLitProgram(sx, sy, sz, sunR, sunG, sunB, fogR, fogG, fogB, fogDensity, camp, snap.timeSec, shadowFlag)

        // 1. Multi-layer 1024x1024 PBR Terrain with normal/roughness splatting (opaque)
        bindPbrMaterial(textures.terrainDetailTex, textures.terrainNormalTex, textures.terrainRoughnessTex, useNrm, 1, 0.02f, 0.85f, 1.0f, shaderMode = 1)
        setIdentity(modelMatrix)
        drawPbrMesh(terrainMesh, 1f, 1f, 1f)

        // 2. Detailed Props with smart distance culling for smooth FPS on 320x320+ maps
        val maxPropDist = (cam.distance * 2.15f + 95f).coerceIn(135f, 240f)
        val maxPropDistSq = maxPropDist * maxPropDist
        for (prop in snap.props) {
            val dx = prop.x - cam.targetX
            val dz = prop.z - cam.targetZ
            if (prop.kind != 17 && dx * dx + dz * dz > maxPropDistSq) continue
            when (prop.kind) {
                0 -> drawPineTree(prop.x, prop.y, prop.z, prop.scale, snap.timeSec, prop.x * 0.4f, useNrm)
                1 -> drawPalmTree(prop.x, prop.y, prop.z, prop.scale, snap.timeSec, prop.z * 0.4f, useNrm)
                2 -> drawBunker(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                3 -> drawRock(prop.x, prop.y, prop.z, prop.scale, prop.yaw, useNrm)
                4 -> drawSandbagWall(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                5 -> drawCamoTent(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                6 -> drawAmmoCrates(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                7 -> drawSupplyTruck(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                8 -> drawTrench(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                9 -> drawBarbedWire(prop.x, prop.y, prop.z, prop.yaw, prop.scale)
                10 -> drawOakTree(prop.x, prop.y, prop.z, prop.scale, prop.yaw, snap.timeSec, useNrm)
                11 -> drawRubble(prop.x, prop.y, prop.z, prop.scale, prop.yaw, useNrm)
                12 -> drawPuddle(prop.x, prop.y, prop.z, prop.scale, prop.yaw)
                13 -> drawFence(prop.x, prop.y, prop.z, prop.yaw, prop.scale)
                14 -> drawRuinedHouse(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                15 -> drawRuinedWarehouse(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                16 -> drawConcreteBlock(prop.x, prop.y, prop.z, prop.yaw, prop.scale, useNrm)
                17 -> drawZombieHive(prop.x, prop.y, prop.z, prop.scale, snap.timeSec)
            }
        }

        // 3. Hardware-instanced lush grass tufts, ferns, and bushes (alpha-cutout, opaque depth)
        drawInstancedVegetation(snap.timeSec, camp, fogR, fogG, fogB, sunR, sunG, sunB, fogDensity, shadowFlag)

        // 4. Strategic capture flags (opaque)
        useMainLitProgram()
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDepthMask(true)
        for (f in snap.flags) {
            drawFlag(f.x, f.y, f.z, f.owner, f.wavePhase, f.captureProgress, snap.timeSec)
        }

        // 5. Buildings & Fortifications (opaque)
        bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.25f, 0.72f, 0.9f)
        for (b in snap.buildings) {
            if (!b.revealed) continue
            drawBuilding(b, snap.showTeamColors, snap.timeSec, useNrm)
        }

        // 6. Burning destroyed tank wrecks (opaque)
        for (w in snap.wrecks) {
            drawWreck(w, useNrm)
        }

        // 7. Detailed PBR Tanks, Artillery, Commander Vehicles, AT Infantry & Zombie Hordes (opaque)
        for (u in snap.units) {
            drawUnit(u, snap.showTeamColors, useNrm, snap.timeSec)
        }

        // 8. Fighter-Bombers + Atmospheric Patrolling Observation Airships/Blimps (opaque)
        for (pl in snap.planes) {
            drawPlane(pl, snap.timeSec, useNrm)
        }
        drawPatrolAirships(snap, terrain, useNrm)

        // ---- Transparent / Blended Passes ----
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        // 9. Ground decals (scorched bomb craters + fading glowing embers + tank treads)
        drawDecals(snap)

        // 10. Animated Water & Rivers (dual normal ripples, shoreline foam, depth tint, dry pixels discarded)
        drawWater(snap, terrain, fogDensity, fogR, fogG, fogB, sunR, sunG, sunB)

        // 11. Volumetric light cones (tank headlamps + blimp sweeping searchlights)
        drawVolumetricLights(snap, terrain)

        // 12. Projectiles, muzzle flashes, selection rings & layered VFX particles
        drawProjectiles(snap)
        drawMuzzleFlashes(snap.muzzleFlashes)
        drawRingsAndOverlays(snap, terrain)
        drawParticles(snap)

        // ---- PASS 3: Subtle Selective Bloom (ULTRA only) + ACES ToneMap Composite ----
        if (useBloom) {
            postProcess.applyBloomAndComposite(
                bloomStrength = 0.12f,
                threshold = 1.38f,
                exposure = 1.0f,
                extraBlurPasses = 2
            )
        }

        // Emit world-to-screen projected HUD overlay data
        emitProjections(snap, cam)
    }

    private fun useMainLitProgram() {
        val prog = if (usingFallback) fallbackProgram else pbrProgram
        if (prog != 0) GLES30.glUseProgram(prog)
    }

    private fun setEmissive(r: Float, g: Float, b: Float) {
        if (!usingFallback && pbrProgram != 0) {
            GLES30.glUniform3f(uEmissive, r * 0.55f, g * 0.55f, b * 0.55f)
        }
    }

    private fun setFlash(f: Float) {
        if (!usingFallback && pbrProgram != 0) {
            GLES30.glUniform1f(uFlash, f)
        }
    }

    private fun setLitAlpha(a: Float) {
        if (usingFallback) {
            if (fallbackProgram != 0) GLES30.glUniform1f(uFAlpha, a)
        } else if (pbrProgram != 0) {
            GLES30.glUniform1f(uAlpha, a)
        }
    }

    private fun bindMainLitProgram(
        sx: Float, sy: Float, sz: Float,
        sunR: Float, sunG: Float, sunB: Float,
        fogR: Float, fogG: Float, fogB: Float,
        fogDensity: Float, camp: com.example.game.data.CampaignDef,
        timeSec: Float, shadowFlag: Int
    ) {
        if (usingFallback) {
            if (fallbackProgram == 0) return
            GLES30.glUseProgram(fallbackProgram)
            GLES30.glUniform3f(uFSunDir, sx, sy, sz)
            GLES30.glUniform1f(uFAlpha, 1f)
            GLES30.glUniform1i(uFTex, 0)
            GLES30.glUniform1i(uFUseTex, 0)
            GLES30.glUniform1i(uFShaderMode, 0)
            return
        }
        if (pbrProgram == 0) return
        GLES30.glUseProgram(pbrProgram)
        GLES30.glUniform3f(uCamPos, camPosX, camPosY, camPosZ)
        GLES30.glUniform3f(uSunDir, sx, sy, sz)
        GLES30.glUniform3f(uSunColor, sunR, sunG, sunB)
        GLES30.glUniform3f(uFogColor, fogR, fogG, fogB)
        GLES30.glUniform1f(uFogDensity, fogDensity)
        GLES30.glUniformMatrix4fv(uLightVp, 1, false, lightVp, 0)
        GLES30.glUniform1f(uAlpha, 1f)
        GLES30.glUniform1f(uFlash, 0f)
        GLES30.glUniform3f(uEmissive, 0f, 0f, 0f)
        GLES30.glUniform1f(uTime, timeSec)
        GLES30.glUniform1f(uUvOffsetX, 0f)
        GLES30.glUniform1f(uUvScale, 1f)
        GLES30.glUniform1f(uSwayAmp, 0f)
        GLES30.glUniform1f(uWaterLevel, camp.waterLevel)
        GLES30.glUniform1f(uHighGround, camp.highGroundThreshold)
        GLES30.glUniform1f(uShadowSize, shadowSize.toFloat())
        GLES30.glUniform1i(uPcfSamples, activeQuality.pcfSamples)
        GLES30.glUniform1i(uUseShadow, shadowFlag)
        GLES30.glUniform1i(uToneMapInline, inlineToneMap)
        GLES30.glUniform1i(uIsDesert, if (camp.isDesert) 1 else 0)

        // Bind static texture slots: 1=Normal, 2=Rough, 3=Rock, 4=RockNormal, 5=Shadow
        GLES30.glActiveTexture(GLES30.GL_TEXTURE5)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (shadowReady) shadowTex else 0)
        GLES30.glUniform1i(uShadowMap, 5)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rockTex)
        GLES30.glUniform1i(uRockTex, 3)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rockNormalTex)
        GLES30.glUniform1i(uRockNormalMap, 4)
        GLES30.glUniform1i(uTex, 0)
        GLES30.glUniform1i(uNormalMap, 1)
        GLES30.glUniform1i(uRoughMap, 2)
    }

    private fun rebuildGrassBatches(terrain: TerrainMap, quality: GraphicsQuality) {
        grassBatch?.release(); grassBatch = null
        fernBatch?.release(); fernBatch = null
        bushBatch?.release(); bushBatch = null
        val all = terrain.grassInstances
        val limit = (all.size * quality.foliageMultiplier).toInt().coerceAtLeast(1)
        val subset = all.take(limit)
        val grasses = subset.filter { it.kind == 0 }
        val ferns = subset.filter { it.kind == 1 }
        val bushes = subset.filter { it.kind == 2 }
        if (grasses.isNotEmpty()) grassBatch = GeometryFactory.buildInstancedGrassBatch(grasses, isFlatCluster = false)
        if (ferns.isNotEmpty()) fernBatch = GeometryFactory.buildInstancedGrassBatch(ferns, isFlatCluster = false)
        if (bushes.isNotEmpty()) bushBatch = GeometryFactory.buildInstancedGrassBatch(bushes, isFlatCluster = true)
    }

    private fun bindPbrMaterial(
        albedoTex: Int, normalTex: Int, roughTex: Int,
        useNrm: Int, useRgh: Int,
        metallic: Float, roughness: Float, normalStrength: Float,
        shaderMode: Int = 0, uvScale: Float = 1f, uvOffsetX: Float = 0f, swayAmp: Float = 0f
    ) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, albedoTex)
        if (usingFallback) {
            if (fallbackProgram != 0) {
                GLES30.glUniform1i(uFUseTex, if (albedoTex != 0) 1 else 0)
                GLES30.glUniform1i(uFShaderMode, shaderMode)
            }
            return
        }
        GLES30.glUniform1i(uUseTex, if (albedoTex != 0) 1 else 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (useNrm == 1) normalTex else 0)
        GLES30.glUniform1i(uUseNormalMap, if (useNrm == 1 && normalTex != 0) 1 else 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (useRgh == 1) roughTex else 0)
        GLES30.glUniform1i(uUseRoughMap, if (useRgh == 1 && roughTex != 0) 1 else 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1f(uMetallic, metallic)
        GLES30.glUniform1f(uRoughness, roughness)
        GLES30.glUniform1f(uNormalStrength, normalStrength)
        GLES30.glUniform1i(uShaderMode, shaderMode)
        GLES30.glUniform1f(uUvScale, uvScale)
        GLES30.glUniform1f(uUvOffsetX, uvOffsetX)
        GLES30.glUniform1f(uSwayAmp, swayAmp)
    }

    private fun renderShadowCasters(snap: RenderSnapshot, targetX: Float, targetZ: Float) {
        val cullSq = 72f * 72f
        fun cast(mesh: GlMesh?) {
            if (mesh == null) return
            Matrix.multiplyMM(mvpMatrix, 0, lightVp, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uSMvp, 1, false, mvpMatrix, 0)
            mesh.draw()
        }
        for (u in snap.units) {
            val dx = u.x - targetX; val dz = u.z - targetZ
            if (dx * dx + dz * dz > cullSq) continue
            val s = u.scale
            setTransform(u.x, u.y + 0.6f * s, u.z, u.bodyYaw, 2.5f * s, 1.15f * s, 1.55f * s)
            cast(slopedHullMesh)
        }
        for (w in snap.wrecks) {
            val dx = w.x - targetX; val dz = w.z - targetZ
            if (dx * dx + dz * dz > cullSq) continue
            setTransform(w.x, w.y + 0.48f * w.scale, w.z, w.yaw, 2.4f * w.scale, 0.9f * w.scale, 1.5f * w.scale)
            cast(slopedHullMesh)
        }
        for (b in snap.buildings) {
            if (!b.revealed || b.type.isMine) continue
            val dx = b.x - targetX; val dz = b.z - targetZ
            if (dx * dx + dz * dz > cullSq) continue
            val h = when (b.type) {
                BuildingType.HQ -> 2.7f
                BuildingType.TANK_FACTORY -> 2.3f
                BuildingType.WATCHTOWER -> 4.6f
                BuildingType.CONCRETE_WALL, BuildingType.ARMORED_GATE -> 2.1f
                else -> 1.5f
            }
            val sx = if (b.type.isWall) 4.2f else b.radius * 1.4f
            val sz = if (b.type.isWall) 1.0f else b.radius * 1.2f
            setTransform(b.x, b.y + h * 0.5f, b.z, b.yaw, sx, h, sz)
            cast(boxMesh)
        }
        for (prop in snap.props) {
            val dx = prop.x - targetX; val dz = prop.z - targetZ
            if (dx * dx + dz * dz > cullSq) continue
            when (prop.kind) {
                0 -> {
                    setTransform(prop.x, prop.y + 1.4f * prop.scale, prop.z, 0f, 1.6f * prop.scale, 2.9f * prop.scale, 1.6f * prop.scale)
                    cast(coneMesh)
                }
                10 -> {
                    setTransform(prop.x, prop.y + 2.0f * prop.scale, prop.z, prop.yaw, 2.5f * prop.scale, 2.2f * prop.scale, 2.5f * prop.scale)
                    cast(boulderMesh)
                }
                1 -> {
                    setTransform(prop.x, prop.y + 1.3f * prop.scale, prop.z, 0f, 0.45f * prop.scale, 2.6f * prop.scale, 0.45f * prop.scale)
                    cast(cylMesh)
                }
                2, 5, 7 -> {
                    setTransform(prop.x, prop.y + 0.8f * prop.scale, prop.z, prop.yaw, 3.0f * prop.scale, 1.5f * prop.scale, 2.1f * prop.scale)
                    cast(boxMesh)
                }
                14 -> {
                    setTransform(prop.x, prop.y + 1.8f * prop.scale, prop.z, prop.yaw, 5.0f * prop.scale, 3.6f * prop.scale, 4.4f * prop.scale)
                    cast(boxMesh)
                }
                15 -> {
                    setTransform(prop.x, prop.y + 2.0f * prop.scale, prop.z, prop.yaw, 8.2f * prop.scale, 4.0f * prop.scale, 5.0f * prop.scale)
                    cast(boxMesh)
                }
                3, 11 -> {
                    setTransform(prop.x, prop.y + 0.5f * prop.scale, prop.z, prop.yaw, 1.8f * prop.scale, 1.1f * prop.scale, 1.4f * prop.scale)
                    cast(boulderMesh)
                }
                4 -> {
                    setTransform(prop.x, prop.y + 0.42f * prop.scale, prop.z, prop.yaw, 2.8f * prop.scale, 0.85f * prop.scale, 0.65f * prop.scale)
                    cast(boxMesh)
                }
            }
        }
        for (pl in snap.planes) {
            setTransform(pl.x, pl.y, pl.z, pl.yaw, 4.0f, 0.6f, 5.4f)
            cast(boxMesh)
        }
    }

    private fun drawWater(
        snap: RenderSnapshot, terrain: TerrainMap, fogDensity: Float,
        fogR: Float, fogG: Float, fogB: Float, sunR: Float, sunG: Float, sunB: Float
    ) {
        val mesh = waterMesh ?: return
        if (waterProgram == 0) return
        val c = terrain.campaign
        GLES30.glUseProgram(waterProgram)
        GLES30.glDepthMask(false)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -0.04f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uWMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uWModel, 1, false, modelMatrix, 0)
        GLES30.glUniform1f(uWTime, snap.timeSec)
        GLES30.glUniform3f(uWCamPos, camPosX, camPosY, camPosZ)
        GLES30.glUniform3f(uWSunDir, currentSunDir[0], currentSunDir[1], currentSunDir[2])
        GLES30.glUniform3f(uWSunColor, sunR, sunG, sunB)
        GLES30.glUniform3f(uWShallow, (c.riverColorR + 0.14f).coerceAtMost(1f), (c.riverColorG + 0.16f).coerceAtMost(1f), (c.riverColorB + 0.08f).coerceAtMost(1f))
        GLES30.glUniform3f(uWDeep, c.riverColorR * 0.42f, c.riverColorG * 0.48f, c.riverColorB * 0.62f)
        GLES30.glUniform3f(uWSky, c.skyColorR * 0.55f, c.skyColorG * 0.62f, c.skyColorB * 0.72f)
        GLES30.glUniform3f(uWFogColor, fogR, fogG, fogB)
        GLES30.glUniform1f(uWFogDensity, fogDensity)
        GLES30.glUniform1i(uWToneMap, inlineToneMap)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.waterNormalTex)
        GLES30.glUniform1i(uWNormalTex, 0)
        mesh.draw()
        GLES30.glDepthMask(true)
    }

    private fun drawInstancedVegetation(
        timeSec: Float, camp: com.example.game.data.CampaignDef,
        fogR: Float, fogG: Float, fogB: Float,
        sunR: Float, sunG: Float, sunB: Float, fogDensity: Float, shadowFlag: Int
    ) {
        if (grassProgram == 0) return
        GLES30.glUseProgram(grassProgram)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUniformMatrix4fv(uGVp, 1, false, vpMatrix, 0)
        GLES30.glUniformMatrix4fv(uGLightVp, 1, false, lightVp, 0)
        GLES30.glUniform1f(uGTime, timeSec)
        GLES30.glUniform3f(uGSunColor, sunR, sunG, sunB)
        GLES30.glUniform3f(uGFogColor, fogR, fogG, fogB)
        GLES30.glUniform1f(uGFogDensity, fogDensity)
        GLES30.glUniform1f(uGShadowSize, shadowSize.toFloat())
        GLES30.glUniform1i(uGUseShadow, shadowFlag)
        GLES30.glUniform1i(uGToneMap, inlineToneMap)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE5)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (shadowReady) shadowTex else 0)
        GLES30.glUniform1i(uGShadowMap, 5)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1i(uGTex, 0)

        grassBatch?.let {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.grassTuftTex)
            it.draw()
        }
        fernBatch?.let {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.fernTex)
            it.draw()
        }
        bushBatch?.let {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.oakFoliageTex)
            it.draw()
        }
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    // Multi-tier alpha-cutout Pine Tree with fissured bark trunk & subtle wind sway
    private fun drawPineTree(x: Float, y: Float, z: Float, scale: Float, timeSec: Float, phase: Float, useNrm: Int) {
        bindPbrMaterial(textures.barkTex, 0, 0, 0, 0, 0.0f, 0.92f, 0.5f)
        setTransform(x, y + 0.95f * scale, z, 0f, 0.28f * scale, 1.95f * scale, 0.28f * scale)
        drawPbrMesh(cylMesh, 0.92f, 0.88f, 0.82f)

        GLES30.glDisable(GLES30.GL_CULL_FACE)
        bindPbrMaterial(textures.pineBranchTex, 0, 0, 0, 0, 0.0f, 0.84f, 0.4f, shaderMode = 2, swayAmp = 0.06f)
        val tiers = 4
        for (t in 0 until tiers) {
            val ht = y + (1.15f + t * 0.62f) * scale
            val rad = (1.55f - t * 0.29f) * scale
            val rot = phase + t * 1.1f
            val tint = 0.86f + t * 0.08f
            setTransform(x, ht, z, rot, rad, 1.18f * scale, rad)
            drawPbrMesh(pineTierMesh, tint, tint * 1.04f, tint * 0.92f)
        }
        GLES30.glUniform1i(uShaderMode, 0)
        GLES30.glUniform1f(uSwayAmp, 0f)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    // Lush multi-card Oak Tree with spreading bark trunk
    private fun drawOakTree(x: Float, y: Float, z: Float, scale: Float, yaw: Float, timeSec: Float, useNrm: Int) {
        bindPbrMaterial(textures.barkTex, 0, 0, 0, 0, 0.0f, 0.92f, 0.5f)
        setTransform(x, y + 0.88f * scale, z, yaw, 0.42f * scale, 1.85f * scale, 0.42f * scale)
        drawPbrMesh(cylMesh, 0.88f, 0.82f, 0.74f)

        GLES30.glDisable(GLES30.GL_CULL_FACE)
        bindPbrMaterial(textures.oakFoliageTex, 0, 0, 0, 0, 0.0f, 0.82f, 0.4f, shaderMode = 2, swayAmp = 0.08f)
        setTransform(x, y + 2.3f * scale, z, yaw, 2.7f * scale, 2.2f * scale, 2.7f * scale)
        drawPbrMesh(oakCardMesh, 0.96f, 1.0f, 0.90f)
        setTransform(x + cos(yaw) * 0.65f * scale, y + 2.0f * scale, z + sin(yaw) * 0.65f * scale, yaw + 1.05f, 1.8f * scale, 1.55f * scale, 1.8f * scale)
        drawPbrMesh(oakCardMesh, 0.86f, 0.94f, 0.80f)
        setTransform(x - cos(yaw) * 0.55f * scale, y + 2.55f * scale, z - sin(yaw) * 0.55f * scale, yaw + 2.1f, 1.7f * scale, 1.45f * scale, 1.7f * scale)
        drawPbrMesh(oakCardMesh, 1.04f, 1.05f, 0.92f)
        GLES30.glUniform1i(uShaderMode, 0)
        GLES30.glUniform1f(uSwayAmp, 0f)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun drawPalmTree(x: Float, y: Float, z: Float, scale: Float, timeSec: Float, phase: Float, useNrm: Int) {
        bindPbrMaterial(textures.barkTex, 0, 0, 0, 0, 0.0f, 0.90f, 0.4f)
        setTransform(x, y + 1.25f * scale, z, phase, 0.24f * scale, 2.5f * scale, 0.24f * scale)
        drawPbrMesh(cylMesh, 1.1f, 0.92f, 0.68f)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        bindPbrMaterial(textures.fernTex, 0, 0, 0, 0, 0.0f, 0.78f, 0.4f, shaderMode = 2, swayAmp = 0.12f)
        for (k in 0 until 5) {
            val a = phase + k * 1.256f
            setTransformTilted(x + cos(a) * 0.55f * scale, y + 2.45f * scale, z + sin(a) * 0.55f * scale, a, 0.58f, 1.65f * scale, 0.72f * scale, 0.85f * scale)
            drawPbrMesh(oakCardMesh, 0.76f, 0.92f, 0.52f)
        }
        GLES30.glUniform1i(uShaderMode, 0)
        GLES30.glUniform1f(uSwayAmp, 0f)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun drawBunker(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, 0, useNrm, 0, 0.08f, 0.88f, 1.1f)
        setTransform(x, y + 0.56f * scale, z, yaw, 3.05f * scale, 1.18f * scale, 2.45f * scale)
        drawPbrMesh(boxMesh, 0.82f, 0.80f, 0.74f)
        // Reinforced overhanging roof slab
        setTransform(x, y + 1.25f * scale, z, yaw, 3.45f * scale, 0.30f * scale, 2.85f * scale)
        drawPbrMesh(boxMesh, 0.66f, 0.64f, 0.58f)
        // Dark firing slit
        GLES30.glUniform1i(uUseTex, 0)
        setTransform(x + cos(yaw) * 1.48f * scale, y + 0.76f * scale, z + sin(yaw) * 1.48f * scale, yaw, 0.18f, 0.24f, 1.55f * scale)
        drawPbrMesh(boxMesh, 0.06f, 0.06f, 0.05f)
        // Exposed rusted rebar rods at damaged corner
        val rx = x + cos(yaw + 0.8f) * 1.55f * scale
        val rz = z + sin(yaw + 0.8f) * 1.55f * scale
        setTransformTilted(rx, y + 1.44f * scale, rz, yaw + 0.3f, 0.32f, 0.06f, 0.55f * scale, 0.06f)
        drawPbrMesh(boxMesh, 0.44f, 0.24f, 0.14f)
        setTransformTilted(rx + 0.14f, y + 1.38f * scale, rz - 0.12f, yaw - 0.4f, -0.25f, 0.05f, 0.48f * scale, 0.05f)
        drawPbrMesh(boxMesh, 0.42f, 0.22f, 0.12f)
    }

    private fun drawRock(x: Float, y: Float, z: Float, scale: Float, yaw: Float, useNrm: Int) {
        bindPbrMaterial(textures.rockTex, textures.rockNormalTex, 0, useNrm, 0, 0.04f, 0.90f, 1.25f)
        setTransform(x, y + 0.40f * scale, z, yaw, 1.35f * scale, 0.95f * scale, 1.15f * scale)
        drawPbrMesh(boulderMesh, 0.92f, 0.90f, 0.84f)
        setTransform(x + cos(yaw) * 0.45f * scale, y + 0.72f * scale, z + sin(yaw) * 0.45f * scale, yaw + 1.2f, 0.85f * scale, 0.68f * scale, 0.78f * scale)
        drawPbrMesh(boulderMesh, 1.0f, 0.97f, 0.90f)
    }

    private fun drawRubble(x: Float, y: Float, z: Float, scale: Float, yaw: Float, useNrm: Int) {
        bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, 0, useNrm, 0, 0.04f, 0.92f, 1.1f)
        for (i in 0 until 3) {
            val a = yaw + i * 2.09f
            val r = 0.45f * scale
            setTransform(x + cos(a) * r, y + 0.16f * scale, z + sin(a) * r, a, 0.48f * scale, 0.34f * scale, 0.42f * scale)
            drawPbrMesh(boulderMesh, 0.78f, 0.74f, 0.68f)
        }
    }

    private fun drawPuddle(x: Float, y: Float, z: Float, scale: Float, yaw: Float) {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)
        bindPbrMaterial(0, textures.waterNormalTex, 0, 1, 0, 0.08f, 0.09f, 0.25f)
        setLitAlpha(0.62f)
        setTransform(x, y + 0.02f, z, yaw, scale * 1.45f, 1f, scale)
        drawPbrMesh(quadMesh, 0.24f, 0.30f, 0.34f)
        setLitAlpha(1f)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawFence(x: Float, y: Float, z: Float, yaw: Float, scale: Float) {
        bindPbrMaterial(textures.barkTex, 0, 0, 0, 0, 0.0f, 0.92f, 0.4f)
        val dx = cos(yaw); val dz = sin(yaw)
        for (i in -1..1) {
            setTransform(x + dx * i * 1.3f * scale, y + 0.42f * scale, z + dz * i * 1.3f * scale, yaw, 0.12f, 0.88f * scale, 0.12f)
            drawPbrMesh(boxMesh, 0.68f, 0.56f, 0.40f)
        }
        setTransform(x, y + 0.34f * scale, z, yaw, 2.95f * scale, 0.09f, 0.06f)
        drawPbrMesh(boxMesh, 0.72f, 0.58f, 0.42f)
        setTransform(x, y + 0.64f * scale, z, yaw, 2.95f * scale, 0.09f, 0.06f)
        drawPbrMesh(boxMesh, 0.72f, 0.58f, 0.42f)
    }

    // Individual pillowy rounded burlap sandbags stacked into staggered courses!
    private fun drawSandbagWall(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(textures.sandbagTex, textures.sandbagNormalTex, 0, useNrm, 0, 0.0f, 0.96f, 1.0f)
        val dx = cos(yaw); val dz = sin(yaw)
        for (row in 0..2) {
            val count = if (row == 2) 3 else 4
            val halfSpan = (count - 1) * 0.36f * scale
            val ry = y + (0.16f + row * 0.28f) * scale
            val stagger = if (row % 2 == 1) 0.18f * scale else 0f
            for (i in 0 until count) {
                val off = -halfSpan + i * 0.72f * scale + stagger
                setTransform(x + dx * off, ry, z + dz * off, yaw + (i - 1) * 0.04f, 0.78f * scale, 0.86f * scale, 0.92f * scale)
                drawPbrMesh(sandbagMesh, 1.0f - row * 0.04f, 0.94f - row * 0.04f, 0.78f - row * 0.03f)
            }
        }
    }

    private fun drawCamoTent(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(textures.camoTex, textures.sandbagNormalTex, 0, useNrm, 0, 0.0f, 0.94f, 0.45f)
        setTransform(x, y + 0.70f * scale, z, yaw, 3.3f * scale, 1.2f * scale, 2.3f * scale)
        drawPbrMesh(boxMesh, 0.92f, 0.92f, 0.82f)
        setTransform(x, y + 1.48f * scale, z, yaw, 3.55f * scale, 0.48f * scale, 1.72f * scale)
        drawPbrMesh(boxMesh, 1.0f, 0.96f, 0.85f)
        setTransform(x, y + 1.80f * scale, z, yaw, 3.55f * scale, 0.25f * scale, 0.70f * scale)
        drawPbrMesh(boxMesh, 0.88f, 0.84f, 0.74f)
    }

    private fun drawAmmoCrates(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(textures.barkTex, textures.armorNormalTex, 0, useNrm, 0, 0.12f, 0.85f, 0.5f)
        setTransform(x, y + 0.30f * scale, z, yaw, 1.05f * scale, 0.58f * scale, 0.68f * scale)
        drawPbrMesh(boxMesh, 0.58f, 0.62f, 0.34f)
        setTransform(x + cos(yaw) * 0.62f, y + 0.30f * scale, z + sin(yaw) * 0.62f, yaw + 0.14f, 0.92f * scale, 0.55f * scale, 0.62f * scale)
        drawPbrMesh(boxMesh, 0.68f, 0.58f, 0.32f)
        setTransform(x + cos(yaw) * 0.25f, y + 0.78f * scale, z + sin(yaw) * 0.25f, yaw - 0.10f, 0.78f * scale, 0.46f * scale, 0.56f * scale)
        drawPbrMesh(boxMesh, 0.50f, 0.56f, 0.30f)
    }

    private fun drawSupplyTruck(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(textures.camoTex, textures.sandbagNormalTex, 0, useNrm, 0, 0.05f, 0.88f, 0.5f)
        setTransform(x - cos(yaw) * 0.45f, y + 0.78f * scale, z - sin(yaw) * 0.45f, yaw, 2.0f * scale, 1.15f * scale, 1.25f * scale)
        drawPbrMesh(boxMesh, 0.88f, 0.90f, 0.74f)
        bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.45f, 0.55f, 0.75f)
        setTransform(x + cos(yaw) * 0.95f, y + 0.62f * scale, z + sin(yaw) * 0.95f, yaw, 0.98f * scale, 0.92f * scale, 1.18f * scale)
        drawPbrMesh(slopedHullMesh, 0.40f, 0.46f, 0.28f)
        bindPbrMaterial(0, 0, 0, 0, 0, 0.2f, 0.7f, 0.5f)
        setTransform(x, y + 0.24f * scale, z, yaw, 2.85f * scale, 0.32f * scale, 1.2f * scale)
        drawPbrMesh(boxMesh, 0.14f, 0.14f, 0.13f)
    }

    private fun drawTrench(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(0, 0, 0, 0, 0, 0.0f, 0.95f, 0.5f)
        setTransform(x, y + 0.05f, z, yaw, 4.4f * scale, 0.12f, 1.5f * scale)
        drawPbrMesh(boxMesh, 0.20f, 0.16f, 0.11f)
        bindPbrMaterial(textures.sandbagTex, textures.sandbagNormalTex, 0, useNrm, 0, 0.0f, 0.95f, 0.95f)
        val perpX = -sin(yaw) * 0.9f * scale
        val perpZ = cos(yaw) * 0.9f * scale
        setTransform(x + perpX, y + 0.26f * scale, z + perpZ, yaw, 4.5f * scale, 0.44f * scale, 0.52f * scale)
        drawPbrMesh(boxMesh, 0.92f, 0.84f, 0.68f)
        setTransform(x - perpX, y + 0.20f * scale, z - perpZ, yaw, 4.5f * scale, 0.34f * scale, 0.46f * scale)
        drawPbrMesh(boxMesh, 0.82f, 0.74f, 0.58f)
    }

    private fun drawBarbedWire(x: Float, y: Float, z: Float, yaw: Float, scale: Float) {
        bindPbrMaterial(textures.barkTex, 0, 0, 0, 0, 0.0f, 0.92f, 0.3f)
        val dx = cos(yaw) * 1.1f * scale; val dz = sin(yaw) * 1.1f * scale
        setTransformTilted(x - dx, y + 0.36f * scale, z - dz, yaw, 0.28f, 0.08f, 0.78f * scale, 0.08f)
        drawPbrMesh(boxMesh, 0.34f, 0.26f, 0.18f)
        setTransformTilted(x + dx, y + 0.36f * scale, z + dz, yaw, -0.28f, 0.08f, 0.78f * scale, 0.08f)
        drawPbrMesh(boxMesh, 0.34f, 0.26f, 0.18f)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        bindPbrMaterial(0, 0, 0, 0, 0, 0.85f, 0.42f, 0.5f)
        setTransform(x, y, z, yaw, scale, scale, scale)
        drawPbrMesh(barbedCoilMesh, 0.36f, 0.34f, 0.32f)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun drawRuinedHouse(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, 0, useNrm, 0, 0.05f, 0.92f, 1.1f)
        setTransform(x, y + 1.8f * scale, z, yaw, 5.2f * scale, 3.6f * scale, 4.4f * scale)
        drawPbrMesh(boxMesh, 0.56f, 0.53f, 0.48f)
        // Broken slanted roof cornice
        setTransformTilted(x, y + 3.65f * scale, z, yaw, 0.09f, 5.6f * scale, 0.42f * scale, 4.8f * scale)
        drawPbrMesh(boxMesh, 0.36f, 0.28f, 0.24f)
        // Dark hollow window cutouts
        GLES30.glUniform1i(uUseTex, 0)
        setTransform(x + cos(yaw) * 2.62f * scale, y + 2.0f * scale, z + sin(yaw) * 2.62f * scale, yaw, 0.14f, 0.85f * scale, 1.3f * scale)
        drawPbrMesh(boxMesh, 0.06f, 0.06f, 0.07f)
        setTransform(x - cos(yaw) * 2.62f * scale, y + 2.0f * scale, z - sin(yaw) * 2.62f * scale, yaw, 0.14f, 0.85f * scale, 1.3f * scale)
        drawPbrMesh(boxMesh, 0.06f, 0.06f, 0.07f)
    }

    private fun drawRuinedWarehouse(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, 0, useNrm, 0, 0.08f, 0.90f, 1.1f)
        setTransform(x, y + 2.0f * scale, z, yaw, 8.6f * scale, 4.0f * scale, 5.2f * scale)
        drawPbrMesh(boxMesh, 0.48f, 0.47f, 0.44f)
        bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.55f, 0.62f, 0.9f)
        setTransform(x, y + 4.12f * scale, z, yaw, 9.0f * scale, 0.35f * scale, 5.6f * scale)
        drawPbrMesh(boxMesh, 0.30f, 0.25f, 0.22f)
        GLES30.glUniform1i(uUseTex, 0)
        setTransform(x + cos(yaw) * 4.32f * scale, y + 1.35f * scale, z + sin(yaw) * 4.32f * scale, yaw, 0.22f, 2.7f * scale, 2.6f * scale)
        drawPbrMesh(boxMesh, 0.05f, 0.05f, 0.06f)
    }

    private fun drawConcreteBlock(x: Float, y: Float, z: Float, yaw: Float, scale: Float, useNrm: Int) {
        bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, 0, useNrm, 0, 0.06f, 0.92f, 1.0f)
        setTransform(x, y + 0.45f * scale, z, yaw, 2.8f * scale, 0.9f * scale, 0.78f * scale)
        drawPbrMesh(boxMesh, 0.64f, 0.62f, 0.58f)
    }

    private fun drawZombieHive(x: Float, y: Float, z: Float, scale: Float, timeSec: Float) {
        val pulse = 0.72f + 0.28f * sin(timeSec * 3.8f + x * 0.2f)
        bindPbrMaterial(textures.rockTex, 0, 0, 0, 0, 0.05f, 0.88f, 0.6f)
        setTransform(x, y + 0.5f * scale, z, 0f, 4.2f * scale, 1.1f * scale, 4.2f * scale)
        drawPbrMesh(boulderMesh, 0.22f, 0.26f, 0.18f)
        // Pulsing infected spire & toxic green-crimson beacon
        setEmissive(0.55f * pulse, 2.0f * pulse, 0.25f * pulse)
        setTransform(x, y + 2.1f * scale, z, timeSec * 0.8f, 1.4f * scale, 3.6f * scale, 1.4f * scale)
        drawPbrMesh(coneMesh, 0.45f, 0.95f, 0.22f)
        setEmissive(0f, 0f, 0f)
    }

    private fun drawWreck(w: RenderWreck, useNrm: Int) {
        bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.52f, 0.78f, 1.0f)
        val s = w.scale
        setTransformTilted(w.x, w.y + 0.42f * s, w.z, w.yaw, w.tilt, 2.55f * s, 0.64f * s, 1.60f * s)
        drawPbrMesh(slopedHullMesh, 0.15f, 0.13f, 0.11f)
        setTransformTilted(w.x, w.y + 0.88f * s, w.z, w.yaw + 0.65f, -w.tilt, 1.25f * s, 0.50f * s, 1.12f * s)
        drawPbrMesh(slopedTurretMesh, 0.11f, 0.10f, 0.09f)
        if (w.emberStrength > 0.15f) {
            setEmissive(2.0f * w.emberStrength, 0.75f * w.emberStrength, 0.14f)
            setTransform(w.x, w.y + 0.80f * s, w.z, 0f, 0.58f * s, 0.24f * s, 0.58f * s)
            drawPbrMesh(boxMesh, 1f, 0.45f, 0.1f)
            setEmissive(0f, 0f, 0f)
        }
    }

    private fun drawFlag(x: Float, y: Float, z: Float, owner: Team, wavePhase: Float, progress: Float, timeSec: Float) {
        bindPbrMaterial(textures.concreteTex, 0, 0, 0, 0, 0.15f, 0.8f, 0.5f)
        setTransform(x, y + 0.2f, z, 0f, 1.95f, 0.42f, 1.95f)
        drawPbrMesh(cylMesh, 0.44f, 0.42f, 0.38f)
        bindPbrMaterial(0, 0, 0, 0, 0, 0.85f, 0.35f, 0.5f)
        setTransform(x, y + 2.6f, z, 0f, 0.14f, 5.0f, 0.14f)
        drawPbrMesh(cylMesh, 0.78f, 0.75f, 0.68f)
        val r: Float; val g: Float; val b: Float
        when (owner) {
            Team.PLAYER -> { r = 0.25f; g = 0.82f; b = 0.42f }
            Team.ENEMY -> { r = 0.92f; g = 0.24f; b = 0.20f }
            Team.NEUTRAL -> { r = 0.92f; g = 0.68f; b = 0.20f }
        }
        val lift = 2.6f + abs(progress) * 2.0f
        setTransform(x + 0.88f, y + lift, z + sin(wavePhase) * 0.16f, sin(wavePhase) * 0.18f, 1.75f, 0.98f, 0.08f)
        drawPbrMesh(boxMesh, r, g, b)
        // Glowing beacon finial on flagpole tip
        val pulse = 0.7f + 0.3f * sin(timeSec * 5f)
        setEmissive(r * 1.3f * pulse, g * 1.3f * pulse, b * 1.3f * pulse)
        setTransform(x, y + 5.18f, z, 0f, 0.28f, 0.28f, 0.28f)
        drawPbrMesh(cylMesh, r, g, b)
        setEmissive(0f, 0f, 0f)
    }

    private fun drawBuilding(b: RenderBuilding, showTeamColors: Boolean, timeSec: Float, useNrm: Int) {
        val nation = GameCatalog.nationById(b.nationId)
        val tintR: Float; val tintG: Float; val tintB: Float
        if (showTeamColors) {
            if (b.team == Team.PLAYER) {
                tintR = nation.glR * 0.78f + 0.10f; tintG = nation.glG * 0.78f + 0.18f; tintB = nation.glB * 0.78f + 0.12f
            } else {
                tintR = nation.glR * 0.68f + 0.26f; tintG = nation.glG * 0.68f + 0.05f; tintB = nation.glB * 0.68f + 0.04f
            }
        } else {
            tintR = 0.44f; tintG = 0.46f; tintB = 0.34f
        }
        val beaconPulse = (sin(timeSec * 4.5f + b.id) * 0.5f + 0.5f)

        when (b.type) {
            BuildingType.HQ -> {
                bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.22f, 0.78f, 1.0f)
                setTransform(b.x, b.y + 1.05f, b.z, b.yaw, 5.2f, 2.1f, 4.4f)
                drawPbrMesh(boxMesh, tintR * 0.82f, tintG * 0.82f, tintB * 0.82f)
                // Watchtower command room
                setTransform(b.x, b.y + 2.55f, b.z, b.yaw, 2.95f, 1.05f, 2.55f)
                drawPbrMesh(boxMesh, tintR, tintG, tintB)
                // Warmly glowing watchtower windows
                setEmissive(1.5f, 1.05f, 0.40f)
                setTransform(b.x, b.y + 2.65f, b.z, b.yaw, 3.04f, 0.28f, 1.85f)
                drawPbrMesh(boxMesh, 1f, 0.85f, 0.5f)
                setEmissive(0f, 0f, 0f)
                // Corrugated metal roof overhang + vents
                bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.72f, 0.48f, 0.9f)
                setTransform(b.x, b.y + 3.16f, b.z, b.yaw, 3.35f, 0.18f, 2.95f)
                drawPbrMesh(boxMesh, 0.34f, 0.36f, 0.32f)
                setTransform(b.x - 0.85f, b.y + 3.42f, b.z + 0.55f, b.yaw, 0.55f, 0.45f, 0.55f)
                drawPbrMesh(cylMesh, 0.40f, 0.42f, 0.38f)
                // Communications mast & warning beacon
                setTransform(b.x + 1.15f, b.y + 4.35f, b.z - 0.8f, 0f, 0.12f, 2.9f, 0.12f)
                drawPbrMesh(cylMesh, 0.76f, 0.76f, 0.70f)
                val br = if (b.team == Team.PLAYER) 1.6f else 2.1f
                val bg = if (b.team == Team.PLAYER) 1.1f else 0.30f
                setEmissive(br * beaconPulse, bg * beaconPulse, 0.15f)
                setTransform(b.x + 1.15f, b.y + 5.88f, b.z - 0.8f, 0f, 0.28f, 0.28f, 0.28f)
                drawPbrMesh(cylMesh, 1f, 0.6f, 0.2f)
                setEmissive(0f, 0f, 0f)
            }
            BuildingType.TANK_FACTORY -> {
                bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, 0, useNrm, 0, 0.18f, 0.84f, 1.0f)
                setTransform(b.x, b.y + 0.95f, b.z, b.yaw, 4.65f, 1.95f, 3.85f)
                drawPbrMesh(boxMesh, tintR * 0.80f, tintG * 0.80f, tintB * 0.80f)
                // Corrugated steel roof & vents
                bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.75f, 0.44f, 1.0f)
                setTransform(b.x, b.y + 2.04f, b.z, b.yaw, 4.95f, 0.32f, 4.10f)
                drawPbrMesh(boxMesh, 0.30f, 0.32f, 0.28f)
                // Vehicle bay doorway with warm interior glow
                val bx = b.x + cos(b.yaw) * 2.34f; val bz = b.z + sin(b.yaw) * 2.34f
                setEmissive(0.75f, 0.48f, 0.18f)
                setTransform(bx, b.y + 0.72f, bz, b.yaw, 0.20f, 1.38f, 2.25f)
                drawPbrMesh(boxMesh, 0.45f, 0.32f, 0.18f)
                setEmissive(0f, 0f, 0f)
                // Smokestack & beacon
                setTransform(b.x - 1.3f, b.y + 2.9f, b.z + 1.0f, 0f, 0.45f, 2.4f, 0.45f)
                drawPbrMesh(cylMesh, 0.26f, 0.26f, 0.24f)
                setEmissive(1.8f * beaconPulse, 0.95f * beaconPulse, 0.18f)
                setTransform(b.x + 1.8f, b.y + 2.35f, b.z + 1.4f, 0f, 0.22f, 0.22f, 0.22f)
                drawPbrMesh(cylMesh, 1f, 0.7f, 0.2f)
                setEmissive(0f, 0f, 0f)
            }
            BuildingType.SUPPLY_DEPOT -> {
                bindPbrMaterial(textures.barkTex, 0, 0, 0, 0, 0.0f, 0.88f, 0.5f)
                setTransform(b.x, b.y + 0.62f, b.z, b.yaw, 3.05f, 1.2f, 2.5f)
                drawPbrMesh(boxMesh, 0.62f, 0.52f, 0.34f)
                bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.72f, 0.38f, 0.8f)
                setTransform(b.x + 0.85f, b.y + 0.85f, b.z - 0.65f, 0f, 0.96f, 1.58f, 0.96f)
                drawPbrMesh(cylMesh, tintR, tintG, tintB)
                setTransform(b.x - 0.75f, b.y + 0.85f, b.z + 0.55f, 0f, 0.96f, 1.58f, 0.96f)
                drawPbrMesh(cylMesh, 0.88f, 0.65f, 0.22f)
            }
            BuildingType.MG_TURRET, BuildingType.AT_TURRET -> {
                val isAt = b.type == BuildingType.AT_TURRET
                val ringRad = if (isAt) 1.32f else 1.08f
                // Ring of individual rounded burlap sandbags!
                bindPbrMaterial(textures.sandbagTex, textures.sandbagNormalTex, 0, useNrm, 0, 0.0f, 0.96f, 1.0f)
                for (i in 0 until 8) {
                    val a = (i / 8f) * 6.283f
                    setTransform(b.x + cos(a) * ringRad, b.y + 0.24f, b.z + sin(a) * ringRad, a + 1.57f, 0.72f, 0.92f, 0.88f)
                    drawPbrMesh(sandbagMesh, 0.96f, 0.90f, 0.74f)
                    setTransform(b.x + cos(a + 0.39f) * ringRad * 0.96f, b.y + 0.58f, b.z + sin(a + 0.39f) * ringRad * 0.96f, a + 1.96f, 0.68f, 0.88f, 0.84f)
                    drawPbrMesh(sandbagMesh, 0.92f, 0.86f, 0.70f)
                }
                bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.68f, 0.42f, 0.9f)
                val ts = if (isAt) 1.65f else 1.22f
                setTransform(b.x, b.y + 1.18f, b.z, b.turretYaw, ts * 1.15f, if (isAt) 0.92f else 0.72f, ts)
                drawPbrMesh(slopedTurretMesh, tintR, tintG, tintB)
                val rx = b.recoil * (if (isAt) 0.45f else 0.25f)
                val blen = if (isAt) 2.55f else 1.35f
                val bthick = if (isAt) 0.22f else 0.14f
                setTransform(b.x + cos(b.turretYaw) * (blen * 0.65f - rx), b.y + 1.24f, b.z + sin(b.turretYaw) * (blen * 0.65f - rx), b.turretYaw, blen, bthick, bthick)
                drawPbrMesh(boxMesh, 0.18f, 0.19f, 0.18f)
            }
            BuildingType.BARRACKS -> {
                bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, 0, useNrm, 0, 0.14f, 0.85f, 0.9f)
                setTransform(b.x, b.y + 0.88f, b.z, b.yaw, 4.1f, 1.75f, 3.2f)
                drawPbrMesh(boxMesh, tintR * 0.85f, tintG * 0.92f, tintB * 0.78f)
                setTransform(b.x, b.y + 1.88f, b.z, b.yaw, 4.4f, 0.30f, 3.5f)
                drawPbrMesh(boxMesh, 0.28f, 0.36f, 0.26f)
                // Illuminated doorway & green training beacon
                setEmissive(0.45f, 1.35f, 0.55f)
                setTransform(b.x + cos(b.yaw) * 2.08f, b.y + 0.65f, b.z + sin(b.yaw) * 2.08f, b.yaw, 0.18f, 1.2f, 1.4f)
                drawPbrMesh(boxMesh, 0.35f, 0.9f, 0.45f)
                setTransform(b.x + 1.4f, b.y + 2.25f, b.z + 1.1f, 0f, 0.24f, 0.24f, 0.24f)
                drawPbrMesh(cylMesh, 0.4f, 1f, 0.5f)
                setEmissive(0f, 0f, 0f)
            }
            BuildingType.CONCRETE_WALL -> {
                bindPbrMaterial(textures.concreteTex, textures.concreteNormalTex, 0, useNrm, 0, 0.08f, 0.90f, 1.1f)
                setTransform(b.x, b.y + 0.95f, b.z, b.yaw, 4.25f, 1.95f, 0.92f)
                drawPbrMesh(boxMesh, 0.70f, 0.69f, 0.64f)
                // Top parapet cap & warning stripe
                setTransform(b.x, b.y + 2.0f, b.z, b.yaw, 4.35f, 0.24f, 1.15f)
                drawPbrMesh(boxMesh, 0.54f, 0.53f, 0.48f)
                setTransform(b.x, b.y + 0.32f, b.z, b.yaw, 4.3f, 0.64f, 1.38f)
                drawPbrMesh(boxMesh, 0.58f, 0.56f, 0.52f)
            }
            BuildingType.SANDBAG_BUNKER -> {
                drawSandbagWall(b.x, b.y, b.z, b.yaw, 1.35f, useNrm)
            }
            BuildingType.ARMORED_GATE -> {
                bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.68f, 0.48f, 0.95f)
                val dx = cos(b.yaw); val dz = sin(b.yaw)
                // Twin armored gate pylons
                setTransform(b.x - dx * 1.85f, b.y + 1.35f, b.z - dz * 1.85f, b.yaw, 0.92f, 2.7f, 1.28f)
                drawPbrMesh(boxMesh, 0.42f, 0.45f, 0.40f)
                setTransform(b.x + dx * 1.85f, b.y + 1.35f, b.z + dz * 1.85f, b.yaw, 0.92f, 2.7f, 1.28f)
                drawPbrMesh(boxMesh, 0.42f, 0.45f, 0.40f)
                // Overhead crossbeam
                setTransform(b.x, b.y + 2.55f, b.z, b.yaw, 4.5f, 0.42f, 1.05f)
                drawPbrMesh(boxMesh, tintR * 0.9f, tintG * 0.9f, tintB * 0.9f)
                // Glowing amber ally-pass gate field bar
                setEmissive(0.28f + 0.35f * beaconPulse, 0.95f, 0.52f)
                setTransform(b.x, b.y + 1.15f, b.z, b.yaw, 2.85f, 0.18f, 0.18f)
                drawPbrMesh(boxMesh, 0.35f, 0.95f, 0.55f)
                setEmissive(0f, 0f, 0f)
            }
            BuildingType.WATCHTOWER -> {
                bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.65f, 0.52f, 0.85f)
                // 4 angled support legs + cross platform
                for (ox in arrayOf(-0.85f, 0.85f)) {
                    for (oz in arrayOf(-0.85f, 0.85f)) {
                        setTransform(b.x + ox, b.y + 2.0f, b.z + oz, 0f, 0.22f, 4.0f, 0.22f)
                        drawPbrMesh(boxMesh, 0.32f, 0.34f, 0.30f)
                    }
                }
                setTransform(b.x, b.y + 3.95f, b.z, b.yaw, 2.45f, 0.32f, 2.45f)
                drawPbrMesh(boxMesh, 0.44f, 0.46f, 0.40f)
                // Elevated turret pod + bright rotating searchlight
                setTransform(b.x, b.y + 4.45f, b.z, b.turretYaw, 1.35f, 0.72f, 1.18f)
                drawPbrMesh(slopedTurretMesh, tintR, tintG, tintB)
                val rx = b.recoil * 0.28f
                setTransform(b.x + cos(b.turretYaw) * (1.15f - rx), b.y + 4.52f, b.z + sin(b.turretYaw) * (1.15f - rx), b.turretYaw, 1.8f, 0.16f, 0.16f)
                drawPbrMesh(boxMesh, 0.2f, 0.2f, 0.2f)
                setEmissive(1.8f, 1.65f, 0.95f)
                setTransform(b.x + cos(b.turretYaw) * 0.82f, b.y + 4.86f, b.z + sin(b.turretYaw) * 0.82f, b.turretYaw, 0.36f, 0.32f, 0.36f)
                drawPbrMesh(cylMesh, 1f, 0.96f, 0.72f)
                setEmissive(0f, 0f, 0f)
            }
            BuildingType.MINEFIELD -> {
                bindPbrMaterial(0, 0, 0, 0, 0, 0.65f, 0.5f, 0.5f)
                val offsets = arrayOf(-0.7f to -0.6f, 0.7f to -0.5f, 0f to 0.7f)
                for ((ox, oz) in offsets) {
                    setTransform(b.x + ox, b.y + 0.12f, b.z + oz, 0f, 0.55f, 0.18f, 0.55f)
                    drawPbrMesh(cylMesh, 0.28f, 0.27f, 0.22f)
                    setEmissive(1.6f * beaconPulse, 0.22f, 0.14f)
                    setTransform(b.x + ox, b.y + 0.22f, b.z + oz, 0f, 0.16f, 0.08f, 0.16f)
                    drawPbrMesh(cylMesh, 0.95f, 0.22f, 0.18f)
                    setEmissive(0f, 0f, 0f)
                }
            }
        }
    }

    private fun drawZombieUnit(u: RenderUnit, timeSec: Float) {
        val s = u.scale
        val isBoss = u.type == UnitType.ZOMBIE_BOSS
        val isBrute = u.type == UnitType.ZOMBIE_BRUTE
        val isRunner = u.type == UnitType.ZOMBIE_RUNNER
        val bob = abs(sin(timeSec * (if (isRunner) 11f else 5.5f) + u.id)) * (if (isRunner) 0.18f else 0.09f) * s
        val skinR: Float; val skinG: Float; val skinB: Float
        when {
            isBoss -> { skinR = 0.28f; skinG = 0.56f; skinB = 0.22f }
            isBrute -> { skinR = 0.34f; skinG = 0.40f; skinB = 0.30f }
            isRunner -> { skinR = 0.62f; skinG = 0.30f; skinB = 0.26f }
            else -> { skinR = 0.40f; skinG = 0.48f; skinB = 0.34f }
        }
        bindPbrMaterial(textures.sandbagTex, 0, 0, 0, 0, 0.06f, 0.88f, 0.4f)
        // Torso
        setTransformTilted(u.x, u.y + 0.62f * s + bob, u.z, u.bodyYaw, if (isRunner) 0.32f else 0.14f, 0.58f * s, 0.88f * s, 0.52f * s)
        drawPbrMesh(boxMesh, skinR, skinG, skinB)
        // Head
        setTransform(u.x + cos(u.bodyYaw) * 0.16f * s, u.y + 1.18f * s + bob, u.z + sin(u.bodyYaw) * 0.16f * s, u.bodyYaw, 0.40f * s, 0.38f * s, 0.38f * s)
        drawPbrMesh(sandbagMesh, skinR * 0.9f, skinG * 1.05f, skinB * 0.85f)
        // Outstretched arms
        val px = -sin(u.bodyYaw) * 0.38f * s; val pz = cos(u.bodyYaw) * 0.38f * s
        val fx = cos(u.bodyYaw) * 0.42f * s; val fz = sin(u.bodyYaw) * 0.42f * s
        setTransform(u.x + px + fx, u.y + 0.82f * s + bob, u.z + pz + fz, u.bodyYaw, 0.68f * s, 0.16f * s, 0.16f * s)
        drawPbrMesh(boxMesh, skinR * 0.82f, skinG * 0.9f, skinB * 0.78f)
        setTransform(u.x - px + fx, u.y + 0.82f * s + bob, u.z - pz + fz, u.bodyYaw, 0.68f * s, 0.16f * s, 0.16f * s)
        drawPbrMesh(boxMesh, skinR * 0.82f, skinG * 0.9f, skinB * 0.78f)
        // Armored Brute shoulder plates
        if (isBrute || isBoss) {
            bindPbrMaterial(textures.armorTex, 0, 0, 0, 0, 0.65f, 0.55f, 0.6f)
            setTransform(u.x + px * 1.15f, u.y + 0.95f * s + bob, u.z + pz * 1.15f, u.bodyYaw, 0.45f * s, 0.38f * s, 0.42f * s)
            drawPbrMesh(boxMesh, 0.24f, 0.24f, 0.26f)
            setTransform(u.x - px * 1.15f, u.y + 0.95f * s + bob, u.z - pz * 1.15f, u.bodyYaw, 0.45f * s, 0.38f * s, 0.42f * s)
            drawPbrMesh(boxMesh, 0.24f, 0.24f, 0.26f)
        }
        // Glowing mutant eyes / boss pulsing dorsal spines
        val eyePulse = if (isBoss) (1.2f + 0.6f * sin(timeSec * 6f)) else 1.1f
        setEmissive(if (isRunner || isBrute) 1.6f else 0.4f * eyePulse, if (isBoss) 2.2f * eyePulse else 0.25f, 0.18f)
        setTransform(u.x + cos(u.bodyYaw) * 0.34f * s, u.y + 1.22f * s + bob, u.z + sin(u.bodyYaw) * 0.34f * s, u.bodyYaw, 0.12f * s, 0.10f * s, 0.22f * s)
        drawPbrMesh(boxMesh, if (isBoss) 0.4f else 1f, if (isBoss) 1f else 0.3f, 0.2f)
        if (isBoss) {
            setTransform(u.x - cos(u.bodyYaw) * 0.25f * s, u.y + 1.38f * s + bob, u.z - sin(u.bodyYaw) * 0.25f * s, u.bodyYaw, 0.34f * s, 0.72f * s, 0.34f * s)
            drawPbrMesh(coneMesh, 0.45f, 1.0f, 0.22f)
        }
        setEmissive(0f, 0f, 0f)
        setFlash(0f)
    }

    // High-detail multi-part PBR Tank, Artillery, Commander Vehicle, AT Infantry & Zombie Hordes
    private fun drawUnit(u: RenderUnit, showTeamColors: Boolean, useNrm: Int, timeSec: Float = 0f) {
        if (u.type.isZombie) {
            drawZombieUnit(u, timeSec)
            return
        }
        val nation = GameCatalog.nationById(u.nationId)
        val s = u.scale
        val r: Float; val g: Float; val b: Float
        if (showTeamColors) {
            if (u.team == Team.PLAYER) {
                r = nation.glR; g = nation.glG; b = nation.glB
            } else {
                r = (nation.glR * 0.65f + 0.26f).coerceAtMost(1f)
                g = (nation.glG * 0.65f + 0.06f).coerceAtMost(1f)
                b = (nation.glB * 0.65f + 0.05f).coerceAtMost(1f)
            }
        } else {
            r = if (u.team == Team.PLAYER) 0.40f else 0.42f
            g = if (u.team == Team.PLAYER) 0.44f else 0.43f
            b = if (u.team == Team.PLAYER) 0.28f else 0.40f
        }

        setFlash(u.hitFlash * 0.7f)

        if (u.type.isInfantry) {
            bindPbrMaterial(textures.camoTex, textures.sandbagNormalTex, 0, useNrm, 0, 0.06f, 0.90f, 0.4f)
            val offsets = arrayOf(-0.46f to -0.34f, 0.46f to -0.26f, 0f to 0.46f)
            for ((ox, oz) in offsets) {
                // Torso + backpack + steel helmet
                setTransform(u.x + ox, u.y + 0.42f, u.z + oz, u.bodyYaw, 0.34f, 0.68f, 0.28f)
                drawPbrMesh(boxMesh, r * 0.88f, g * 0.88f, b * 0.88f)
                setTransform(u.x + ox - cos(u.bodyYaw) * 0.16f, u.y + 0.48f, u.z + oz - sin(u.bodyYaw) * 0.16f, u.bodyYaw, 0.18f, 0.36f, 0.24f)
                drawPbrMesh(boxMesh, 0.46f, 0.38f, 0.24f)
                setTransform(u.x + ox, u.y + 0.88f, u.z + oz, u.turretYaw, 0.30f, 0.22f, 0.30f)
                drawPbrMesh(sandbagMesh, 0.30f, 0.34f, 0.22f)
            }
            // Bazooka AT tube
            bindPbrMaterial(textures.armorTex, 0, 0, 0, 0, 0.75f, 0.42f, 0.5f)
            setTransform(u.x + cos(u.turretYaw) * 0.46f, u.y + 0.66f, u.z + sin(u.turretYaw) * 0.46f, u.turretYaw, 1.05f, 0.11f, 0.11f)
            drawPbrMesh(boxMesh, 0.22f, 0.22f, 0.20f)
            setFlash(0f)
            return
        }

        val trackLen = when (u.type) {
            UnitType.SCOUT_TRUCK -> 2.15f * s
            UnitType.LIGHT_TANK -> 2.30f * s
            UnitType.KATYUSHA -> 2.85f * s
            UnitType.SPECIAL_HEAVY -> 3.05f * s
            else -> 2.60f * s
        }
        val trackWid = 0.42f * s
        val hullWid = when (u.type) {
            UnitType.SCOUT_TRUCK -> 1.18f * s
            UnitType.SPECIAL_HEAVY -> 1.98f * s
            else -> 1.54f * s
        }
        val hullH = if (u.type == UnitType.SPECIAL_HEAVY) 0.86f * s else 0.64f * s
        val fwdX = cos(u.bodyYaw); val fwdZ = sin(u.bodyYaw)
        val perpX = -fwdZ; val perpZ = fwdX
        val trackOff = hullWid * 0.53f

        // 1. Moving interlocking steel tracks (scrolling UV driven by treadPhase!)
        bindPbrMaterial(textures.trackTex, textures.armorNormalTex, 0, useNrm, 0, 0.52f, 0.62f, 0.75f, uvScale = 2.0f, uvOffsetX = u.treadPhase * 0.35f)
        setTransform(u.x + perpX * trackOff, u.y + 0.27f * s, u.z + perpZ * trackOff, u.bodyYaw, trackLen, 0.48f * s, trackWid)
        drawPbrMesh(boxMesh, 0.52f, 0.48f, 0.44f)
        setTransform(u.x - perpX * trackOff, u.y + 0.27f * s, u.z - perpZ * trackOff, u.bodyYaw, trackLen, 0.48f * s, trackWid)
        drawPbrMesh(boxMesh, 0.52f, 0.48f, 0.44f)

        // 2. Beveled sloped riveted PBR armored hull + side armor skirts
        bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.68f, 0.42f, 0.95f)
        setTransform(u.x, u.y + 0.52f * s, u.z, u.bodyYaw, trackLen * 0.96f, hullH, hullWid)
        drawPbrMesh(slopedHullMesh, r, g, b)

        // Side skirts over tracks (tanks & heavies)
        if (!u.type.isScout && u.type != UnitType.KATYUSHA) {
            setTransform(u.x + perpX * (trackOff + 0.14f * s), u.y + 0.52f * s, u.z + perpZ * (trackOff + 0.14f * s), u.bodyYaw, trackLen * 0.86f, 0.26f * s, 0.08f * s)
            drawPbrMesh(boxMesh, r * 0.88f, g * 0.88f, b * 0.88f)
            setTransform(u.x - perpX * (trackOff + 0.14f * s), u.y + 0.52f * s, u.z - perpZ * (trackOff + 0.14f * s), u.bodyYaw, trackLen * 0.86f, 0.26f * s, 0.08f * s)
            drawPbrMesh(boxMesh, r * 0.88f, g * 0.88f, b * 0.88f)
        }

        // Rear spare fuel drum & exhaust pipes
        val rearX = u.x - fwdX * (trackLen * 0.46f)
        val rearZ = u.z - fwdZ * (trackLen * 0.46f)
        setTransformTilted(rearX + perpX * 0.34f * s, u.y + 0.72f * s, rearZ + perpZ * 0.34f * s, u.bodyYaw + 1.57f, 1.57f, 0.28f * s, 0.52f * s, 0.28f * s)
        drawPbrMesh(cylMesh, 0.42f, 0.34f, 0.22f)
        setTransform(rearX - perpX * 0.32f * s, u.y + 0.62f * s, rearZ - perpZ * 0.32f * s, u.bodyYaw, 0.36f * s, 0.14f * s, 0.14f * s)
        drawPbrMesh(cylMesh, 0.18f, 0.17f, 0.16f)

        // Glowing twin front headlamps
        val hlX = u.x + fwdX * (trackLen * 0.46f)
        val hlZ = u.z + fwdZ * (trackLen * 0.46f)
        setEmissive(1.35f, 1.18f, 0.72f)
        setTransform(hlX + perpX * 0.44f * s, u.y + 0.64f * s, hlZ + perpZ * 0.44f * s, u.bodyYaw, 0.14f * s, 0.14f * s, 0.14f * s)
        drawPbrMesh(boxMesh, 1f, 0.95f, 0.75f)
        setTransform(hlX - perpX * 0.44f * s, u.y + 0.64f * s, hlZ - perpZ * 0.44f * s, u.bodyYaw, 0.14f * s, 0.14f * s, 0.14f * s)
        drawPbrMesh(boxMesh, 1f, 0.95f, 0.75f)
        setEmissive(0f, 0f, 0f)

        // 3. Turret / Katyusha Rocket Rack / Gun Barrel with Muzzle Brake & Radio Antenna
        if (u.type == UnitType.KATYUSHA || u.barrelStyle == 2) {
            val rx = u.recoil * 0.20f
            setTransform(u.x - cos(u.turretYaw) * 0.2f, u.y + 1.12f * s, u.z - sin(u.turretYaw) * 0.2f, u.turretYaw, 1.85f * s, 0.48f * s, 1.05f * s)
            drawPbrMesh(boxMesh, r * 0.75f, g * 0.75f, b * 0.75f)
            setTransformTilted(u.x + cos(u.turretYaw) * (0.2f - rx), u.y + 1.54f * s, u.z + sin(u.turretYaw) * (0.2f - rx), u.turretYaw, 0.28f, 1.78f * s, 0.28f * s, 0.96f * s)
            drawPbrMesh(boxMesh, 0.88f, 0.48f, 0.18f)
        } else {
            val turretSize = when (u.type) {
                UnitType.SCOUT_TRUCK -> 0.88f * s
                UnitType.SPECIAL_HEAVY -> 1.58f * s
                else -> 1.22f * s
            }
            val turretH = if (u.type == UnitType.SPECIAL_HEAVY) 0.78f * s else 0.56f * s
            setTransform(u.x, u.y + 0.96f * s, u.z, u.turretYaw, turretSize * 1.16f, turretH, turretSize)
            drawPbrMesh(slopedTurretMesh, (r * 1.08f).coerceAtMost(1f), (g * 1.08f).coerceAtMost(1f), (b * 1.08f).coerceAtMost(1f))

            // Commander cupola hatch
            val cupR = if (u.type.isCommander || u.type.isSpecialHeavy) 0.48f * s else 0.34f * s
            setTransform(u.x, u.y + (0.96f + turretH * 0.46f) * s, u.z, u.turretYaw, cupR, 0.20f * s, cupR)
            if (u.type.isCommander || u.type.isSpecialHeavy) {
                drawPbrMesh(cylMesh, 0.90f, 0.68f, 0.24f)
            } else {
                drawPbrMesh(cylMesh, r * 0.9f, g * 0.9f, b * 0.9f)
            }

            // Whip radio antenna on turret rear
            setTransform(u.x - cos(u.turretYaw) * turretSize * 0.38f, u.y + (1.35f + turretH * 0.5f) * s, u.z - sin(u.turretYaw) * turretSize * 0.38f, 0f, 0.03f, 1.35f * s, 0.03f)
            drawPbrMesh(cylMesh, 0.16f, 0.16f, 0.16f)

            // Recoiling gun barrel + muzzle brake collar
            val barrelLen = when {
                u.barrelStyle == 3 -> 1.10f * s
                u.type.isSpecialHeavy -> 2.48f * s
                u.type.isScout -> 1.22f * s
                else -> 1.96f * s
            }
            val barrelThick = when {
                u.barrelStyle == 3 -> 0.34f * s
                u.type.isSpecialHeavy -> 0.22f * s
                u.type.isScout -> 0.11f * s
                else -> 0.16f * s
            }
            val kick = u.recoil * 0.44f * s
            val bx = u.x + cos(u.turretYaw) * (barrelLen * 0.62f + turretSize * 0.26f - kick)
            val bz = u.z + sin(u.turretYaw) * (barrelLen * 0.62f + turretSize * 0.26f - kick)
            setTransform(bx, u.y + 1.00f * s, bz, u.turretYaw, barrelLen, barrelThick, barrelThick)
            drawPbrMesh(boxMesh, 0.24f, 0.25f, 0.23f)

            // Muzzle brake collar at tip
            val mx = u.x + cos(u.turretYaw) * (barrelLen * 1.10f + turretSize * 0.26f - kick)
            val mz = u.z + sin(u.turretYaw) * (barrelLen * 1.10f + turretSize * 0.26f - kick)
            setTransform(mx, u.y + 1.00f * s, mz, u.turretYaw, barrelThick * 1.35f, barrelThick * 1.55f, barrelThick * 1.55f)
            drawPbrMesh(boxMesh, 0.18f, 0.18f, 0.17f)
        }
        setFlash(0f)
    }

    private fun drawPlane(pl: RenderPlane, timeSec: Float, useNrm: Int) {
        bindPbrMaterial(textures.armorTex, textures.armorNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.72f, 0.38f, 0.85f)
        val r = if (pl.team == Team.PLAYER) 0.32f else 0.46f
        val g = if (pl.team == Team.PLAYER) 0.40f else 0.24f
        val b = if (pl.team == Team.PLAYER) 0.26f else 0.22f
        setTransform(pl.x, pl.y, pl.z, pl.yaw, 4.2f, 0.62f, 0.78f)
        drawPbrMesh(slopedHullMesh, r, g, b)
        setTransform(pl.x, pl.y + 0.06f, pl.z, pl.yaw, 1.15f, 0.14f, 5.8f)
        drawPbrMesh(boxMesh, r * 1.12f, g * 1.12f, b * 1.12f)
        val px = -sin(pl.yaw) * 2.1f; val pz = cos(pl.yaw) * 2.1f
        setTransform(pl.x + px, pl.y + 0.07f, pl.z + pz, pl.yaw, 1.16f, 0.16f, 0.78f)
        drawPbrMesh(boxMesh, 0.94f, 0.74f, 0.20f)
        setTransform(pl.x - px, pl.y + 0.07f, pl.z - pz, pl.yaw, 1.16f, 0.16f, 0.78f)
        drawPbrMesh(boxMesh, 0.94f, 0.74f, 0.20f)
        // Spinning nose propeller
        val fx = pl.x + cos(pl.yaw) * 2.18f; val fz = pl.z + sin(pl.yaw) * 2.18f
        setTransformTilted(fx, pl.y, fz, pl.yaw, timeSec * 36f, 0.08f, 1.35f, 0.14f)
        drawPbrMesh(boxMesh, 0.22f, 0.22f, 0.20f)
    }

    // Two atmospheric patrolling observation Airships/Blimps with ribbed fabric, glowing gondola & spinning props
    private fun drawPatrolAirships(snap: RenderSnapshot, terrain: TerrainMap, useNrm: Int) {
        val hqP = terrain.playerHqPos
        val hqE = terrain.enemyHqPos
        drawSingleAirship(hqP.first, hqP.second, snap.timeSec, 0f, isPlayer = true, useNrm = useNrm)
        drawSingleAirship(hqE.first, hqE.second, snap.timeSec + 3.1f, PI.toFloat(), isPlayer = false, useNrm = useNrm)
    }

    private fun drawSingleAirship(cx: Float, cz: Float, timeSec: Float, phase: Float, isPlayer: Boolean, useNrm: Int) {
        val orbitR = 14.5f
        val ang = timeSec * 0.18f + phase
        val bx = cx + cos(ang) * orbitR
        val bz = cz + sin(ang) * orbitR
        val by = 14.2f + sin(timeSec * 0.65f + phase) * 0.45f
        val yaw = ang + 1.57f

        // Stitched metallic-fabric ribbed hull envelope
        bindPbrMaterial(textures.blimpFabricTex, textures.blimpFabricNormalTex, textures.armorRoughnessTex, useNrm, 1, 0.58f, 0.46f, 1.0f)
        setTransform(bx, by, bz, yaw, 1.25f, 1.18f, 1.18f)
        drawPbrMesh(blimpHullMesh, if (isPlayer) 0.72f else 0.56f, if (isPlayer) 0.75f else 0.52f, if (isPlayer) 0.66f else 0.48f)

        // Tail rudder & stabilizer fins
        val tailX = bx - cos(yaw) * 3.85f
        val tailZ = bz - sin(yaw) * 3.85f
        setTransform(tailX, by, tailZ, yaw, 1.65f, 2.35f, 0.10f)
        drawPbrMesh(boxMesh, if (isPlayer) 0.36f else 0.62f, if (isPlayer) 0.48f else 0.24f, 0.22f)
        setTransform(tailX, by, tailZ, yaw, 1.65f, 0.10f, 2.35f)
        drawPbrMesh(boxMesh, 0.48f, 0.46f, 0.42f)

        // Slung gondola under envelope
        setTransform(bx, by - 1.55f, bz, yaw, 2.15f, 0.72f, 0.85f)
        drawPbrMesh(slopedHullMesh, 0.26f, 0.28f, 0.24f)

        // Warmly glowing gondola windows
        setEmissive(1.45f, 1.0f, 0.36f)
        setTransform(bx, by - 1.52f, bz, yaw, 1.75f, 0.22f, 0.90f)
        drawPbrMesh(boxMesh, 1f, 0.88f, 0.55f)
        setEmissive(0f, 0f, 0f)

        // Spinning side propellers
        val px = -sin(yaw) * 0.72f; val pz = cos(yaw) * 0.72f
        val propSpin = timeSec * 28f
        setTransformTilted(bx + px, by - 1.55f, bz + pz, yaw, propSpin, 0.08f, 0.82f, 0.12f)
        drawPbrMesh(boxMesh, 0.18f, 0.18f, 0.16f)
        setTransformTilted(bx - px, by - 1.55f, bz - pz, yaw, -propSpin, 0.08f, 0.82f, 0.12f)
        drawPbrMesh(boxMesh, 0.18f, 0.18f, 0.16f)
    }

    // Sweeping volumetric searchlight cones under airships + tank headlamp beams
    private fun drawVolumetricLights(snap: RenderSnapshot, terrain: TerrainMap) {
        if (volumetricProgram == 0) return
        GLES30.glUseProgram(volumetricProgram)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glUniform3f(uVCamPos, camPosX, camPosY, camPosZ)

        fun drawCone(x: Float, y: Float, z: Float, yaw: Float, tilt: Float, width: Float, length: Float, r: Float, g: Float, b: Float, a: Float) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y, z)
            Matrix.rotateM(modelMatrix, 0, (-yaw * 57.29578f), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, (tilt * 57.29578f), 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, width, length, width)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uVMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniformMatrix4fv(uVModel, 1, false, modelMatrix, 0)
            GLES30.glUniform4f(uVColor, r, g, b, a)
            volConeMesh?.draw()
        }

        // Airship sweeping searchlights
        val spots = listOf(Triple(terrain.playerHqPos.first, terrain.playerHqPos.second, 0f), Triple(terrain.enemyHqPos.first, terrain.enemyHqPos.second, PI.toFloat()))
        for ((cx, cz, ph) in spots) {
            val ang = snap.timeSec * 0.18f + ph
            val bx = cx + cos(ang) * 14.5f
            val bz = cz + sin(ang) * 14.5f
            val by = 12.6f + sin(snap.timeSec * 0.65f + ph) * 0.45f
            val sweep = sin(snap.timeSec * 0.9f + ph) * 0.35f
            drawCone(bx, by, bz, ang + 1.57f, sweep, 3.8f, 13.5f, 1.0f, 0.92f, 0.66f, 0.16f)
        }

        // Watchtower searchlight sweeping beams
        for (b in snap.buildings) {
            if (b.type == BuildingType.WATCHTOWER) {
                drawCone(b.x + cos(b.turretYaw) * 0.8f, b.y + 4.8f, b.z + sin(b.turretYaw) * 0.8f, b.turretYaw, 1.15f, 1.65f, 12.5f, 1.0f, 0.94f, 0.72f, 0.16f)
            }
        }

        // Subtle tank headlamp light cones (on High/Ultra)
        if (activeQuality != GraphicsQuality.MEDIUM) {
            for (u in snap.units) {
                if (u.type.isInfantry || u.type.isZombie) continue
                val s = u.scale
                val fx = u.x + cos(u.bodyYaw) * (1.28f * s)
                val fz = u.z + sin(u.bodyYaw) * (1.28f * s)
                drawCone(fx, u.y + 0.62f * s, fz, u.bodyYaw, 1.38f, 0.72f * s, 2.8f * s, 1.0f, 0.92f, 0.68f, 0.10f)
            }
        }

        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
    }

    private fun drawProjectiles(snap: RenderSnapshot) {
        if (unlitProgram == 0) return
        GLES30.glUseProgram(unlitProgram)
        GLES30.glUniform1i(uUUseTex, 0)
        GLES30.glUniform1i(uUToneMap, inlineToneMap)
        for (pr in snap.projectiles) {
            val yaw = atan2(pr.vz, pr.vx)
            val len = if (pr.isRocket) 1.45f else if (pr.isTracer) 1.55f else 1.0f
            val thick = if (pr.isRocket) 0.24f else if (pr.isTracer) 0.11f else 0.20f
            setTransform(pr.x, pr.y, pr.z, yaw, len, thick, thick)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
            if (pr.isRocket) {
                GLES30.glUniform4f(uUColor, 1.35f, 0.72f, 0.18f, 1f)
            } else {
                GLES30.glUniform4f(uUColor, 1.28f, 1.06f, 0.48f, 1f)
            }
            boxMesh?.draw()
        }
    }

    private fun drawMuzzleFlashes(flashes: List<RenderMuzzleFlash>) {
        if (flashes.isEmpty() || unlitProgram == 0) return
        GLES30.glUseProgram(unlitProgram)
        GLES30.glDepthMask(false)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glUniform1i(uUUseTex, 0)
        GLES30.glUniform1i(uUToneMap, inlineToneMap)
        for (mf in flashes) {
            val cx = mf.x + cos(mf.yaw) * mf.length * 0.5f
            val cz = mf.z + sin(mf.yaw) * mf.length * 0.5f
            setTransform(cx, mf.y, cz, mf.yaw, mf.length * mf.alpha.coerceAtLeast(0.4f), 0.48f * mf.alpha, 0.48f * mf.alpha)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uUColor, 1.35f, 0.88f, 0.24f, mf.alpha * 0.9f)
            boxMesh?.draw()
            setTransform(mf.x + cos(mf.yaw) * mf.length * 0.24f, mf.y, mf.z + sin(mf.yaw) * mf.length * 0.24f, mf.yaw, mf.length * 0.5f, 0.30f * mf.alpha, 0.30f * mf.alpha)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uUColor, 1.45f, 1.28f, 0.92f, mf.alpha * 0.9f)
            boxMesh?.draw()
        }
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(true)
    }

    private fun drawDecals(snap: RenderSnapshot) {
        if (unlitProgram == 0) return
        GLES30.glUseProgram(unlitProgram)
        GLES30.glDepthMask(false)
        GLES30.glUniform1i(uUUseTex, 1)
        GLES30.glUniform1i(uUToneMap, inlineToneMap)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1i(uUTex, 0)
        for (d in snap.decals) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (d.isCrater) textures.craterTex else textures.treadTex)
            setTransform(d.x, d.y + 0.04f, d.z, d.yaw, d.size, 1f, d.size)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uUColor, 1f, 1f, 1f, d.alpha)
            quadMesh?.draw()

            // Slowly cooling glowing ember layer inside fresh bomb craters
            if (d.isCrater && d.emberStrength > 0.02f) {
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                val pulse = 0.72f + 0.28f * sin(snap.timeSec * 5.2f + d.x * 1.7f)
                val em = d.emberStrength * pulse
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.emberTex)
                setTransform(d.x, d.y + 0.06f, d.z, d.yaw, d.size * 0.78f, 1f, d.size * 0.78f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
                GLES30.glUniform4f(uUColor, 1.35f * em, 0.72f * em, 0.20f * em, d.emberStrength)
                quadMesh?.draw()
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            }
        }
        GLES30.glDepthMask(true)
    }

    private fun drawRingsAndOverlays(snap: RenderSnapshot, terrain: TerrainMap) {
        if (unlitProgram == 0) return
        GLES30.glUseProgram(unlitProgram)
        GLES30.glDepthMask(false)
        GLES30.glUniform1i(uUUseTex, 1)
        GLES30.glUniform1i(uUToneMap, inlineToneMap)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.shockwaveTex)

        for (u in snap.units) {
            if (u.selected) {
                setTransform(u.x, u.y + 0.10f, u.z, 0f, 3.3f * u.scale, 1f, 3.3f * u.scale)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
                GLES30.glUniform4f(uUColor, 1.15f, 0.85f, 0.25f, 0.96f)
                quadMesh?.draw()
            }
            if (u.type.isCommander && u.team == Team.PLAYER) {
                setTransform(u.x, u.y + 0.08f, u.z, 0f, GameCatalog.COMMANDER_AURA_RADIUS * 2f, 1f, GameCatalog.COMMANDER_AURA_RADIUS * 2f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
                GLES30.glUniform4f(uUColor, 0.40f, 0.90f, 0.80f, 0.22f)
                quadMesh?.draw()
            }
        }

        for (f in snap.flags) {
            val col = when (f.owner) {
                Team.PLAYER -> floatArrayOf(0.32f, 0.88f, 0.46f, 0.55f)
                Team.ENEMY -> floatArrayOf(0.95f, 0.30f, 0.24f, 0.55f)
                Team.NEUTRAL -> floatArrayOf(0.95f, 0.68f, 0.23f, 0.50f)
            }
            setTransform(f.x, f.y + 0.09f, f.z, 0f, 12.5f, 1f, 12.5f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uUColor, col[0], col[1], col[2], col[3])
            quadMesh?.draw()
        }

        if (snap.airstrikeTargetX != null && snap.airstrikeTargetZ != null) {
            val pulse = 1.0f + sin(snap.timeSec * 12f) * 0.14f
            setTransform(snap.airstrikeTargetX, snap.airstrikeTargetY + 0.16f, snap.airstrikeTargetZ, 0f, 13f * pulse, 1f, 13f * pulse)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uUColor, 1.8f, 0.32f, 0.22f, 0.88f)
            quadMesh?.draw()
        }

        val ghost = snap.placementGhost
        if (ghost != null) {
            val gy = terrain.heightAt(ghost.x, ghost.z)
            GLES30.glUniform1i(uUUseTex, 0)
            val gx = if (ghost.type.isWall) 4.3f else ghost.radius * 1.65f
            val gyScale = if (ghost.type == BuildingType.WATCHTOWER) 4.6f else if (ghost.type.isWall) 2.0f else 1.8f
            val gz = if (ghost.type.isWall) 1.05f else ghost.radius * 1.45f
            setTransform(ghost.x, gy + gyScale * 0.5f, ghost.z, ghost.yaw, gx, gyScale, gz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uUColor, if (ghost.valid) 0.25f else 1.25f, if (ghost.valid) 1.05f else 0.24f, 0.32f, 0.52f)
            boxMesh?.draw()
        }
        GLES30.glDepthMask(true)
    }

    private fun drawParticles(snap: RenderSnapshot) {
        if (unlitProgram == 0) return
        GLES30.glUseProgram(unlitProgram)
        GLES30.glDepthMask(false)
        GLES30.glUniform1i(uUToneMap, inlineToneMap)
        GLES30.glUniform1i(uUUseTex, 1)

        for (pt in snap.particles) {
            val isAdditive = pt.kind == 1 || pt.kind == 5 || pt.kind == 6 || pt.kind == 4
            if (isAdditive) GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            else GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

            when (pt.kind) {
                4 -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.shockwaveTex)
                    setTransform(pt.x, pt.y, pt.z, 0f, pt.size, 1f, pt.size)
                }
                2 -> {
                    GLES30.glUniform1i(uUUseTex, 0)
                    setTransform(pt.x, pt.y, pt.z, pt.x + pt.y, pt.size, pt.size, pt.size)
                }
                6 -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.sparkTex)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
                    Matrix.rotateM(modelMatrix, 0, -45f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, pt.size * 2.2f, pt.size * 0.85f, pt.size)
                }
                else -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.softCircleTex)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
                    Matrix.rotateM(modelMatrix, 0, -52f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, pt.size, pt.size, pt.size)
                }
            }
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uUMvp, 1, false, mvpMatrix, 0)
            val hdrBoost = if (pt.kind == 1 || pt.kind == 5) 1.25f else 0.95f
            GLES30.glUniform4f(uUColor, (pt.r * hdrBoost).coerceAtMost(1.35f), (pt.g * hdrBoost).coerceAtMost(1.35f), (pt.b * hdrBoost).coerceAtMost(1.35f), pt.alpha)
            when (pt.kind) {
                2 -> { boxMesh?.draw(); GLES30.glUniform1i(uUUseTex, 1) }
                4 -> quadMesh?.draw()
                else -> vQuadMesh?.draw()
            }
        }
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(true)
    }

    private fun emitProjections(snap: RenderSnapshot, cam: CameraStateSnapshot) {
        if (cam.phase != GamePhase.PLAYING && cam.phase != GamePhase.PAUSED) {
            onProjectedItems(emptyList(), viewportW, viewportH)
            return
        }
        val list = ArrayList<ProjectedItem>(snap.units.size + snap.buildings.size + snap.flags.size + snap.popups.size)
        for (u in snap.units) {
            val sp = GlMath.projectToScreen(vpMatrix, u.x, u.y + 2.15f * u.scale, u.z, viewportW, viewportH, scratchIn, scratchOut) ?: continue
            if (sp.first in -60f..(viewportW + 60f) && sp.second in -60f..(viewportH + 60f)) {
                list.add(ProjectedItem(sp.first, sp.second, (u.hp / u.maxHp).coerceIn(0f, 1f), u.team, u.type, null, u.selected, u.onHighGround, u.hasCommanderAura, u.controlGroup))
            }
        }
        for (b in snap.buildings) {
            if (!b.revealed || b.type.isMine) continue
            val sp = GlMath.projectToScreen(vpMatrix, b.x, b.y + 3.2f, b.z, viewportW, viewportH, scratchIn, scratchOut) ?: continue
            if (sp.first in -80f..(viewportW + 80f) && sp.second in -80f..(viewportH + 80f)) {
                list.add(ProjectedItem(sp.first, sp.second, (b.hp / b.maxHp).coerceIn(0f, 1f), b.team, null, b.type, b.selected, b.onHighGround, false))
            }
        }
        for (f in snap.flags) {
            val sp = GlMath.projectToScreen(vpMatrix, f.x, f.y + 5.2f, f.z, viewportW, viewportH, scratchIn, scratchOut) ?: continue
            list.add(ProjectedItem(sp.first, sp.second, 1f, f.owner, null, null, false, false, false, isFlag = true, flagProgress = f.captureProgress))
        }
        for (pop in snap.popups) {
            val sp = GlMath.projectToScreen(vpMatrix, pop.x, pop.y, pop.z, viewportW, viewportH, scratchIn, scratchOut) ?: continue
            list.add(ProjectedItem(sp.first, sp.second, 1f, Team.NEUTRAL, null, null, false, false, false, popupText = pop.text, popupColorHex = pop.colorHex, popupAlpha = pop.alpha))
        }
        onProjectedItems(list, viewportW, viewportH)
    }

    fun raycastScreen(screenX: Float, screenY: Float): Pair<Float, Float>? {
        val invCopy = FloatArray(16)
        synchronized(this) { System.arraycopy(latestInvVp, 0, invCopy, 0, 16) }
        return GlMath.raycastTerrain(invCopy, screenX, screenY, viewportW, viewportH, terrainProvider())
    }

    fun projectPoint(wx: Float, wy: Float, wz: Float): Pair<Float, Float>? {
        val vpCopy = FloatArray(16)
        synchronized(this) { System.arraycopy(latestVp, 0, vpCopy, 0, 16) }
        return GlMath.projectToScreen(vpCopy, wx, wy, wz, viewportW, viewportH, FloatArray(4), FloatArray(4))
    }

    fun disposeResources() {
        terrainMesh?.release(); terrainMesh = null
        waterMesh?.release(); waterMesh = null
        grassBatch?.release(); grassBatch = null
        fernBatch?.release(); fernBatch = null
        bushBatch?.release(); bushBatch = null
        boxMesh?.release(); quadMesh?.release(); vQuadMesh?.release()
        cylMesh?.release(); coneMesh?.release()
        slopedHullMesh?.release(); slopedTurretMesh?.release()
        sandbagMesh?.release(); boulderMesh?.release()
        pineTierMesh?.release(); oakCardMesh?.release()
        blimpHullMesh?.release(); volConeMesh?.release(); barbedCoilMesh?.release()
        boxMesh = null; quadMesh = null; vQuadMesh = null; cylMesh = null; coneMesh = null
        slopedHullMesh = null; slopedTurretMesh = null; sandbagMesh = null; boulderMesh = null
        pineTierMesh = null; oakCardMesh = null; blimpHullMesh = null; volConeMesh = null; barbedCoilMesh = null
        textures.deleteAll()
        postProcess.release()
        if (shadowFbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
        if (shadowTex != 0) GLES30.glDeleteTextures(1, intArrayOf(shadowTex), 0)
        shadowFbo = 0; shadowTex = 0
        listOf(pbrProgram, fallbackProgram, waterProgram, grassProgram, unlitProgram, volumetricProgram, shadowProgram).forEach {
            if (it != 0) GLES30.glDeleteProgram(it)
        }
        pbrProgram = 0; fallbackProgram = 0; waterProgram = 0; grassProgram = 0; unlitProgram = 0; volumetricProgram = 0; shadowProgram = 0
        usingFallback = false
    }

    private fun setIdentity(m: FloatArray) = Matrix.setIdentityM(m, 0)

    private fun setTransform(x: Float, y: Float, z: Float, yawRad: Float, sx: Float, sy: Float, sz: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, (-yawRad * 57.29578f), 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
    }

    private fun setTransformTilted(x: Float, y: Float, z: Float, yawRad: Float, tiltRad: Float, sx: Float, sy: Float, sz: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, (-yawRad * 57.29578f), 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, (tiltRad * 57.29578f), 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
    }

    private fun drawPbrMesh(mesh: GlMesh?, r: Float, g: Float, b: Float) {
        if (mesh == null) return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        if (usingFallback) {
            if (fallbackProgram == 0) return
            GLES30.glUniformMatrix4fv(uFMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniformMatrix4fv(uFModel, 1, false, modelMatrix, 0)
            GLES30.glUniform3f(uFTint, r, g, b)
            mesh.draw()
            return
        }
        if (pbrProgram == 0) return
        GLES30.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(uTint, r, g, b)
        mesh.draw()
    }

    private fun compileProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES30.glDeleteShader(vs)
            if (fs != 0) GLES30.glDeleteShader(fs)
            return 0
        }
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, linkStatus, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        if (linkStatus[0] == 0) {
            android.util.Log.e("BattlefieldRenderer", "Program link failed: ${GLES30.glGetProgramInfoLog(prog)}")
            GLES30.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES30.glCreateShader(type)
        GLES30.glShaderSource(id, src)
        GLES30.glCompileShader(id)
        val status = IntArray(1)
        GLES30.glGetShaderiv(id, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val label = if (type == GLES30.GL_VERTEX_SHADER) "VS" else "FS"
            android.util.Log.e("BattlefieldRenderer", "$label compile failed: ${GLES30.glGetShaderInfoLog(id)}")
            GLES30.glDeleteShader(id)
            return 0
        }
        return id
    }
}
