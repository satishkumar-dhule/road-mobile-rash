package com.satishkumardhule.apexrash.ui.rash.gl3d

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import com.satishkumardhule.apexrash.rash.GameConstants
import com.satishkumardhule.apexrash.rash.PettyAiState
import com.satishkumardhule.apexrash.rash.PickupKind
import com.satishkumardhule.apexrash.rash.PolicePursuitState
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashBiome
import com.satishkumardhule.apexrash.rash.RashCameraView
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeather
import com.satishkumardhule.apexrash.rash.RoadHazardKind
import com.satishkumardhule.apexrash.rash.RouteBranch
import com.satishkumardhule.apexrash.rash.SignalDirection
import com.satishkumardhule.apexrash.rash.TerrainArchetype
import com.satishkumardhule.apexrash.rash.TrafficKind
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * True hardware-accelerated OpenGL ES 3.0 renderer for Signal Trap:
 * - ACESFilmicToneMapping + sRGB + warm directional sunlight + PCFSoftShadowMap
 * - Procedural sky dome with gradient blue sky & soft volumetric clouds
 * - Curved 3D asphalt highway ribbon + rolling sunlit green hillside terrain
 * - Sculpted multi-part vintage 3D sedans with clearcoat paint, procedural env reflections,
 *   rotating 3D wheels, spring-damped body roll/pitch/squat, grounded contact AO shadows,
 *   recessed emissive taillights/brake lights/blinking amber turn signals + additive bloom sprites
 * - Multi-tiered 3D low-poly pine trees, weathered 3D concrete Jersey barriers,
 *   realistic overhead 3D steel gantry trusses with live Exit Sign texture
 * - Smooth spring-follow chase cam with banking, FOV 58 -> 70 widening, and micro-shake
 * - Pooled 3D stylized smoke puffs, sparks, and tumbling debris chunks on spin-out impacts
 */
class SignalTrapGlRenderer : GLSurfaceView.Renderer {

    @Volatile
    var latestState: RashUiState = RashUiState()

    @Volatile
    var renderStateProvider: (() -> RashUiState)? = null

    @Volatile
    var directorCutAngleProvider: (() -> com.satishkumardhule.apexrash.rash.DirectorCutAngle?)? = null

    private var lastDirectorAngle: com.satishkumardhule.apexrash.rash.DirectorCutAngle? = null

    // Shader programs
    private var depthProg = 0
    private var depthInstProg = 0
    private var pbrProg = 0
    private var pbrInstProg = 0
    private var skyProg = 0
    private var spriteProg = 0

    // Shadow map FBO (1024x1024 depth texture)
    private var shadowFbo = 0
    private var shadowTex = 0
    private var shadowsReady = false

    // Textures
    private var roadTexAsphalt = 0
    private var roadTexDesert = 0
    private var roadTexSnow = 0
    private var roadTexDirt = 0
    private var roadTexWetNeon = 0
    private var roadTexSalt = 0
    private var activeRoadTex = 0
    private var contactShadowTex = 0
    private var bloomTex = 0
    private var smokePuffTex = 0
    private var exitSignTex = 0
    private var finishBannerTex = 0
    private var skyEnvTex = 0
    private var plateTex = 0
    private var lastExitNumber = Int.MIN_VALUE
    private var lastExitName = ""
    private var lastExitDistBucket = Int.MIN_VALUE
    private var lastExitIsRight = true

    // Meshes
    private lateinit var sedan: SedanMeshSet
    private lateinit var sportsCoupe: SedanMeshSet
    private lateinit var muscleCar: SedanMeshSet
    private lateinit var suvVehicle: SedanMeshSet
    private lateinit var pickupTruck: SedanMeshSet
    private lateinit var cargoVan: SedanMeshSet
    private lateinit var boxTruck: SedanMeshSet
    private lateinit var policeKit: PoliceKitMeshSet
    private lateinit var taxiKit: TaxiKitMeshSet
    private lateinit var pineTree: GlMesh
    private lateinit var shrub: GlMesh
    private lateinit var barrier: GlMesh
    private lateinit var gantry: GlMesh
    private lateinit var exitPanel: GlMesh
    private lateinit var startFinishArch: GlMesh
    private lateinit var finishBannerPanel: GlMesh
    private lateinit var nitroCanister: GlMesh
    private lateinit var powerupPill: PillMeshSet
    private lateinit var exhaustFlame: GlMesh
    private lateinit var blockerArrow: GlMesh
    private lateinit var debrisChunk: GlMesh
    private lateinit var spareTire: GlMesh
    private lateinit var spareHood: GlMesh
    private lateinit var spareDoor: GlMesh
    private lateinit var spareBumper: GlMesh
    private lateinit var spareGlass: GlMesh
    private lateinit var puffSphere: GlMesh
    private lateinit var horizonRidges: GlMesh
    private lateinit var gtWing: GlMesh
    private lateinit var chevronSign: GlMesh
    private lateinit var stuntRamp: GlMesh
    private lateinit var hazardBarricade: GlMesh
    private lateinit var chicaneBlock: GlMesh
    private lateinit var boulderCluster: GlMesh
    private lateinit var spikeStrip: GlMesh
    private lateinit var speedBreaker: GlMesh
    private lateinit var flatRoadDecal: GlMesh
    private lateinit var crossingProp: GlMesh
    private lateinit var forkGoreIsland: GlMesh
    private lateinit var delineatorPost: GlMesh
    private lateinit var grassTuft: GlMesh
    private lateinit var snowPineTree: GlMesh
    private lateinit var palmTree: GlMesh
    private lateinit var cactusMesh: GlMesh
    private lateinit var skyscraperMesh: GlMesh
    private lateinit var streetLampMesh: GlMesh
    private lateinit var desertMesaMesh: GlMesh
    private lateinit var speedPylonMesh: GlMesh

    // Zero-allocation GPU instancing batches (archetype landmarks, trees, shrubs, barriers, delineators, tufts)
    private lateinit var barrierBatch: InstancedBatch
    private lateinit var barrierShadowBatch: InstancedBatch
    private lateinit var pineBatch: InstancedBatch
    private lateinit var pineShadowBatch: InstancedBatch
    private lateinit var shrubBatch: InstancedBatch
    private lateinit var delineatorBatch: InstancedBatch
    private lateinit var tuftBatch: InstancedBatch
    private lateinit var snowPineBatch: InstancedBatch
    private lateinit var palmBatch: InstancedBatch
    private lateinit var cactusBatch: InstancedBatch
    private lateinit var skyscraperBatch: InstancedBatch
    private lateinit var streetLampBatch: InstancedBatch
    private lateinit var mesaBatch: InstancedBatch
    private lateinit var pylonBatch: InstancedBatch

    // Fullscreen sky quad VAO
    private var skyVao = 0
    private var skyVbo = 0
    // Unit XZ quad for contact shadow + billboard sprite
    private var unitQuadVao = 0
    private var unitQuadVbo = 0
    private var billboardVao = 0
    private var billboardVbo = 0

    // Dynamic curved highway + rolling green hillside terrain + 5th exit lane markings meshes
    private val roadSlices = 64
    private val sliceStepM = 4.2f
    private lateinit var roadMesh: DynamicGlMesh
    private lateinit var hillsMesh: DynamicGlMesh
    private lateinit var goreMesh: DynamicGlMesh
    private lateinit var chevronMesh: DynamicGlMesh
    private val roadBuf = FloatArray(roadSlices * 24 * GlMesh.FLOATS_PER_VERTEX)
    private val hillsBuf = FloatArray(roadSlices * 12 * GlMesh.FLOATS_PER_VERTEX)
    private val goreBuf = FloatArray(560 * 6 * GlMesh.FLOATS_PER_VERTEX)
    private val chevronBuf = FloatArray(260 * 6 * GlMesh.FLOATS_PER_VERTEX)
    private val sliceCenterX = FloatArray(roadSlices + 1)
    private val sliceY = FloatArray(roadSlices + 1)
    private val sliceYaw = FloatArray(roadSlices + 1)

    // Pre-allocated matrices (zero per-frame GC!)
    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val viewProjMat = FloatArray(16)
    private val invProjMat = FloatArray(16)
    private val viewRotOnly = FloatArray(16)
    private val invViewRot = FloatArray(16)
    private val lightViewMat = FloatArray(16)
    private val lightProjMat = FloatArray(16)
    private val lightVPMat = FloatArray(16)
    private val modelMat = FloatArray(16)
    private val subMat = FloatArray(16)
    private val mvpMat = FloatArray(16)

    // Viewport & timing
    private var width = 1
    private var height = 1
    private var lastTimeNs = 0L
    private var elapsedSec = 0f

    // High-angle telephoto 3/4 miniature-diorama chase cam showing cream roofs, interior headrests & blue cast shadows
    private var camX = 0f
    private var camY = 5.15f
    private var camZ = 9.20f
    private var camFov = 35f
    private var camRollRad = 0f
    private var prevShakeAmp = 0f
    private var microShake = 0f
    private var prevRacePos = 0
    private var overtakePunch = 0f
    private var prevNearMissCount = 0
    private var nearMissPunch = 0f
    private var driftSparkCooldown = 0f
    private var smoothLookX = 0f
    private var smoothLookY = 0.60f
    private var smoothLookZ = -10.5f

    // Player suspension, damage smoke & wheel state
    private var playerWheelRot = 0f
    private var playerRoll = 0f
    private var playerPitch = 0f
    private var playerSquat = 0f
    private var playerPrevSpeed = 0f
    private var brakeSmokeCooldown = 0f
    private var damageSmokeCooldown = 0f
    private var wasPlayerWrecked = false

    // Per-traffic-car smoothed 3D state pool (keyed by id, fixed array, zero GC)
    private class CarAnimState {
        var id = -1
        var wheelRot = 0f
        var prevSpeed = 0f
        var brakeFlashTimer = 0f
        var spinAngle = 0f
        var spinOffsetX = 0f
        var spinVelX = 0f
        var wasWrecked = false
        var lastUsedFrame = 0
        var smokeCooldown = 0f
        var bodyRoll = 0f
        var steerYaw = 0f
        var prevX = 0f
        var wasPettyBlocking = false
        var engagementFlashTimer = 0f
    }

    private val carPool = Array(40) { CarAnimState() }
    private var frameCounter = 0
    private var prevPlayerZ = -1f

    // Pooled stylized 3D particles (zero GC during gameplay!)
    private class PuffParticle {
        var active = false
        var kind = KIND_SMOKE
        var x = 0f; var y = 0f; var z = 0f
        var vx = 0f; var vy = 0f; var vz = 0f
        var rot = 0f; var vRot = 0f
        var age = 0f; var life = 1f
        var size = 0.5f
        var growRate = 1.6f
        var maxAlpha = 0.72f
        var r = 0.9f; var g = 0.9f; var b = 0.9f
    }

    private class DebrisParticle {
        var active = false
        var partKind = PART_SCRAP
        var x = 0f; var y = 0f; var z = 0f
        var vx = 0f; var vy = 0f; var vz = 0f
        var rx = 0f; var ry = 0f; var rz = 0f
        var vrx = 4f; var vry = 4f; var vrz = 3f
        var scale = 1f
        var restitution = 0.40f
        var sparkCd = 0f
        var age = 0f; var life = 2.4f
        var r = 0.9f; var g = 0.2f; var b = 0.2f
    }

    private class LensShatter {
        var active = false
        var partKind = PART_GLASS
        var is3dHero = false
        var x = 0f; var y = 0f; var z = -1.2f
        var vx = 0f; var vy = 0f; var vz = 0f
        var rx = 0f; var ry = 0f; var rz = 0f
        var vrx = 2f; var vry = 3f; var vrz = 4f
        var scale = 1f
        var age = 0f; var life = 1.15f
        var maxAlpha = 0.9f
        var r = 0.9f; var g = 0.9f; var b = 0.95f
    }

    private val puffPool = Array(180) { PuffParticle() }
    private val debrisPool = Array(96) { DebrisParticle() }
    private val lensPool = Array(18) { LensShatter() }
    private var puffCursor = 0
    private var debrisCursor = 0
    private var lensCursor = 0
    private var activePuffCount = 0
    private var activeDebrisCount = 0
    private var activeLensCount = 0

    // Hollywood wreck director camera beat state
    private var wreckCamTimer = 0f
    private var wreckCamDuration = 1.15f
    private var wreckCamFocusX = 0f
    private var wreckCamFocusY = 0.9f
    private var wreckCamFocusZ = 0f
    private var wreckCamSide = 1f
    private var wreckSlowMoBeat = 0f
    private var wreckFlashAlpha = 0f
    private var rngState = 0x9E3779B9.toInt()
    private val frameMonitor = com.satishkumardhule.apexrash.rash.AdaptiveFrameMonitor()
    private var autoDowngradedShadowsOff = false
    @Volatile
    var onGraphicsAutoDowngraded: ((String, String, Float) -> Unit)? = null

    private fun nextRand01(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return (x and 0x00FFFFFF) / 16777216f
    }

    // Low golden-hour sunset vector (forward-left, casting dramatic long diagonal shadows across lanes)
    private val sunDir = floatArrayOf(-0.66f, 0.30f, -0.69f)

    // Uniform handles (cached once on surface create)
    private var uPbrModel = 0; private var uPbrViewProj = 0; private var uPbrLightVP = 0
    private var uPbrCamPos = 0; private var uPbrSunDir = 0; private var uPbrSunColor = 0
    private var uPbrSkyColor = 0; private var uPbrGroundColor = 0; private var uPbrFogColor = 0
    private var uPbrFogDensity = 0; private var uPbrTint = 0; private var uPbrUseTint = 0
    private var uPbrMetalness = 0; private var uPbrRoughness = 0; private var uPbrClearcoat = 0
    private var uPbrClearcoatRough = 0; private var uPbrEnvStrength = 0; private var uPbrEmissive = 0
    private var uPbrAlbedoTex = 0; private var uPbrUseTex = 0; private var uPbrUsePackedRough = 0
    private var uPbrShadowMap = 0; private var uPbrShadowsEnabled = 0; private var uPbrEnvMap = 0
    private var uPbrAmbientBoost = 0
    private var uPbrAlpha = 0
    private var uPbrTime = 0
    private var uPbrWetRoad = 0
    private var uPbrDamage = 0

    // Instanced PBR program uniforms
    private var uPbrInstViewProj = 0; private var uPbrInstLightVP = 0
    private var uPbrInstCamPos = 0; private var uPbrInstSunDir = 0; private var uPbrInstSunColor = 0
    private var uPbrInstSkyColor = 0; private var uPbrInstGroundColor = 0; private var uPbrInstFogColor = 0
    private var uPbrInstFogDensity = 0; private var uPbrInstTint = 0; private var uPbrInstUseTint = 0
    private var uPbrInstMetalness = 0; private var uPbrInstRoughness = 0; private var uPbrInstClearcoat = 0
    private var uPbrInstClearcoatRough = 0; private var uPbrInstEnvStrength = 0; private var uPbrInstEmissive = 0
    private var uPbrInstUseTex = 0; private var uPbrInstUsePackedRough = 0
    private var uPbrInstShadowMap = 0; private var uPbrInstShadowsEnabled = 0; private var uPbrInstEnvMap = 0
    private var uPbrInstAmbientBoost = 0
    private var uPbrInstAlpha = 0
    private var uPbrInstTime = 0
    private var uPbrInstWetRoad = 0

    // Dynamic biome lighting cache (updated only when trackIndex changes -> zero per-frame allocations!)
    private var cachedBiomeTrackIdx = -1
    private var biomeIsNight = false
    private var biomeIsWet = false
    private var biomeSkyTop = floatArrayOf(0.28f, 0.24f, 0.44f)
    private var biomeSkyHorizon = floatArrayOf(0.96f, 0.54f, 0.34f)
    private var biomeSunColor = floatArrayOf(1.0f, 0.64f, 0.32f)
    private var biomeSkyAmb = floatArrayOf(0.42f, 0.36f, 0.56f)
    private var biomeGroundAmb = floatArrayOf(0.24f, 0.19f, 0.18f)
    private var biomeFogColor = floatArrayOf(0.88f, 0.56f, 0.40f)
    private var biomeFogDensity = 0.0036f
    private var biomeHillTint = floatArrayOf(1.0f, 1.0f, 1.0f)
    private var biomeRidgeTint = floatArrayOf(1.0f, 1.0f, 1.0f)
    private var biomeFoliageTint = floatArrayOf(1.02f, 0.94f, 0.78f)
    private var biomeBarrierTint = floatArrayOf(1.0f, 1.0f, 1.0f)
    private var biomeNightMix = 0f
    private var activeArchetype = TerrainArchetype.CITY_NEON
    private var biomeWeather = RashWeather.CLEAR
    private var activeSurfaceStyle = GlTextures.RoadSurfaceStyle.ASPHALT
    private var biomeRoadRough = 0.74f
    private var biomeRoadGloss = 0.16f
    private var biomeRoadCcRough = 0.48f
    private var biomeRoadEnv = 0.22f
    private var biomeTreeScaleMult = 1.0f
    private var biomeTreeDensityKeep = 100 // 0..100 % chance per slot
    private var biomeShrubDensityKeep = 66 // 0..100 % chance per slot
    private var biomeShowFarTrees = true

    private var uDepthLightMVP = 0
    private var uDepthInstLightVP = 0
    private var uSkyInvProj = 0; private var uSkyInvViewRot = 0; private var uSkySunDir = 0; private var uSkyTime = 0
    private var uSkyTex = 0
    private var uSkyTintTop = 0; private var uSkyTintHorizon = 0; private var uSkySunGlow = 0; private var uSkyNightMix = 0
    private var uSpriteMVP = 0; private var uSpriteTex = 0; private var uSpriteColor = 0; private var uSpriteUseTex = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glClearColor(0.88f, 0.56f, 0.40f, 1f)

        depthProg = GlShaders.compileProgram(GlShaders.DEPTH_VS, GlShaders.DEPTH_FS)
        depthInstProg = GlShaders.compileProgram(GlShaders.DEPTH_INST_VS, GlShaders.DEPTH_FS)
        pbrProg = GlShaders.compileProgram(GlShaders.PBR_VS, GlShaders.PBR_FS)
        pbrInstProg = GlShaders.compileProgram(GlShaders.PBR_INST_VS, GlShaders.PBR_FS)
        skyProg = GlShaders.compileProgram(GlShaders.SKY_VS, GlShaders.SKY_FS)
        spriteProg = GlShaders.compileProgram(GlShaders.SPRITE_VS, GlShaders.SPRITE_FS)

        cacheUniforms()
        initShadowFbo()
        initQuads()

        // Build procedural mipmapped textures (6 distinct terrain road surfaces cached once!)
        roadTexAsphalt = GlTextures.createRoadTexture(GlTextures.RoadSurfaceStyle.ASPHALT)
        roadTexDesert = GlTextures.createRoadTexture(GlTextures.RoadSurfaceStyle.DESERT_SAND)
        roadTexSnow = GlTextures.createRoadTexture(GlTextures.RoadSurfaceStyle.SNOW_ICE)
        roadTexDirt = GlTextures.createRoadTexture(GlTextures.RoadSurfaceStyle.DIRT_GRAVEL)
        roadTexWetNeon = GlTextures.createRoadTexture(GlTextures.RoadSurfaceStyle.WET_NEON)
        roadTexSalt = GlTextures.createRoadTexture(GlTextures.RoadSurfaceStyle.SALT_FLAT)
        activeRoadTex = roadTexAsphalt
        cachedBiomeTrackIdx = -1
        contactShadowTex = GlTextures.createContactShadowTexture()
        bloomTex = GlTextures.createBloomGlowTexture()
        smokePuffTex = GlTextures.createSmokePuffTexture()
        skyEnvTex = GlTextures.createSkyEnvMapTexture()
        exitSignTex = GlTextures.createOrUpdateExitSignTexture(0, "47", "MIDTOWN RAMP", 300, true)
        finishBannerTex = GlTextures.createFinishBannerTexture()
        plateTex = GlTextures.createLicensePlateTexture("CAL 009")

        // Build sculpted 3D vehicle & prop meshes
        sedan = GlMeshFactory.buildVintageSedan()
        sportsCoupe = GlMeshFactory.buildSportsCoupe()
        muscleCar = GlMeshFactory.buildMuscleCar()
        suvVehicle = GlMeshFactory.buildSuv()
        pickupTruck = GlMeshFactory.buildPickupTruck()
        cargoVan = GlMeshFactory.buildCargoVan()
        boxTruck = GlMeshFactory.buildBoxTruck()
        policeKit = GlMeshFactory.buildPoliceInterceptorKit()
        taxiKit = GlMeshFactory.buildTaxiKit()
        pineTree = GlMeshFactory.buildPineTree()
        shrub = GlMeshFactory.buildShrub()
        barrier = GlMeshFactory.buildJerseyBarrier()
        gantry = GlMeshFactory.buildOverheadGantry()
        exitPanel = GlMeshFactory.buildExitSignPanel()
        startFinishArch = GlMeshFactory.buildStartFinishArch()
        finishBannerPanel = GlMeshFactory.buildFinishBannerPanel()
        nitroCanister = GlMeshFactory.buildNitroCanister()
        powerupPill = GlMeshFactory.buildPowerupPill()
        exhaustFlame = GlMeshFactory.buildExhaustFlameCone()
        blockerArrow = GlMeshFactory.buildBlockerArrow()
        debrisChunk = GlMeshFactory.buildDebrisChunk()
        spareTire = GlMeshFactory.buildSpareTire()
        spareHood = GlMeshFactory.buildSpareHood()
        spareDoor = GlMeshFactory.buildSpareDoor()
        spareBumper = GlMeshFactory.buildSpareBumper()
        spareGlass = GlMeshFactory.buildSpareGlass()
        puffSphere = GlMeshFactory.buildPuffSphere()
        horizonRidges = GlMeshFactory.buildHorizonRidges()
        gtWing = GlMeshFactory.buildGtWing()
        chevronSign = GlMeshFactory.buildChevronSign()
        stuntRamp = GlMeshFactory.buildStuntRamp()
        hazardBarricade = GlMeshFactory.buildHazardBarricade()
        chicaneBlock = GlMeshFactory.buildChicaneBlock()
        boulderCluster = GlMeshFactory.buildBoulderCluster()
        spikeStrip = GlMeshFactory.buildSpikeStrip()
        speedBreaker = GlMeshFactory.buildSpeedBreaker()
        flatRoadDecal = GlMeshFactory.buildFlatRoadDecal()
        crossingProp = GlMeshFactory.buildCrossingProp()
        forkGoreIsland = GlMeshFactory.buildForkGoreIsland()
        delineatorPost = GlMeshFactory.buildDelineatorPost()
        grassTuft = GlMeshFactory.buildGrassTuft()
        snowPineTree = GlMeshFactory.buildSnowPineTree()
        palmTree = GlMeshFactory.buildPalmTree()
        cactusMesh = GlMeshFactory.buildCactus()
        skyscraperMesh = GlMeshFactory.buildSkyscraper()
        streetLampMesh = GlMeshFactory.buildStreetLamp()
        desertMesaMesh = GlMeshFactory.buildDesertMesa()
        speedPylonMesh = GlMeshFactory.buildSpeedPylon()

        barrierBatch = InstancedBatch(barrier, 80)
        barrierShadowBatch = InstancedBatch(barrier, 28)
        pineBatch = InstancedBatch(pineTree, 128)
        pineShadowBatch = InstancedBatch(pineTree, 24)
        shrubBatch = InstancedBatch(shrub, 48)
        delineatorBatch = InstancedBatch(delineatorPost, 64)
        tuftBatch = InstancedBatch(grassTuft, 96)
        snowPineBatch = InstancedBatch(snowPineTree, 96)
        palmBatch = InstancedBatch(palmTree, 72)
        cactusBatch = InstancedBatch(cactusMesh, 64)
        skyscraperBatch = InstancedBatch(skyscraperMesh, 40)
        streetLampBatch = InstancedBatch(streetLampMesh, 36)
        mesaBatch = InstancedBatch(desertMesaMesh, 28)
        pylonBatch = InstancedBatch(speedPylonMesh, 40)

        roadMesh = DynamicGlMesh(roadSlices * 24)
        hillsMesh = DynamicGlMesh(roadSlices * 12)
        goreMesh = DynamicGlMesh(560 * 6)
        chevronMesh = DynamicGlMesh(260 * 6)
        lastTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        this.width = width.coerceAtLeast(1)
        this.height = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, this.width, this.height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastTimeNs) / 1_000_000_000f).coerceIn(0.001f, GameConstants.MAX_CLAMP_DT)
        lastTimeNs = nowNs
        elapsedSec += dt
        frameCounter++

        val state = renderStateProvider?.invoke() ?: latestState
        val speedMps = (state.playerSpeed * 0.44704f).coerceAtLeast(0f)
        syncTrackBiome(state.selectedTrackIndex)

        // Update player suspension, wheel rotation, & spring chase camera
        updatePlayerAndCamera(state, dt, speedMps)

        // Update dynamic exit sign bitmap if objective or distance bucket changed
        updateExitSignTexture(state)

        // Build curved 3D road ribbon, 5th exit lane, diverging Y-junctions, sharp apex curbs & hills
        RoadGeometry.buildHighwayMeshes(
            playerZ = state.playerZ,
            segments = state.segments,
            exitObjective = state.signalTrap.exitObjective,
            forks = state.forks,
            roadSlices = roadSlices,
            sliceStepM = sliceStepM,
            sliceCenterX = sliceCenterX,
            sliceY = sliceY,
            sliceYaw = sliceYaw,
            roadBuf = roadBuf,
            hillsBuf = hillsBuf,
            goreBuf = goreBuf,
            chevronBuf = chevronBuf,
            roadMesh = roadMesh,
            hillsMesh = hillsMesh,
            goreMesh = goreMesh,
            chevronMesh = chevronMesh,
            hillHeightScale = activeArchetype.hillHeightScale
        )

        // Brief Hollywood visual time-dilation beat right as a close wreck shatters mid-air
        if (wreckSlowMoBeat > 0f) {
            wreckSlowMoBeat = (wreckSlowMoBeat - dt).coerceAtLeast(0f)
        }
        val fxDt = if (wreckSlowMoBeat > 0f) dt * 0.42f else dt
        wreckFlashAlpha = (wreckFlashAlpha - dt * 1.45f).coerceAtLeast(0f)

        // Update pooled particles, shattering spares, lens debris & per-car physics/spin-outs
        updateTrafficAnimStates(state, fxDt)
        updateParticles(fxDt, speedMps)
        updateLensShatters(dt)

        // Adaptive P95 frame-time watchdog: gently disable shadow pass on sustained <45 fps devices
        frameMonitor.recordFrameMs(dt * 1000f)?.let { ev ->
            if (ev.toTier == com.satishkumardhule.apexrash.rash.EffectiveGraphicsTier.BALANCED) {
                autoDowngradedShadowsOff = true
            }
            onGraphicsAutoDowngraded?.invoke(ev.fromTier.name, ev.toTier.name, ev.p95Ms)
        }

        // 1) SHADOW DEPTH PASS (PCF soft shadows from warm afternoon directional sun; skipped in BATTERY saver mode)
        val allowShadows = !autoDowngradedShadowsOff && state.graphicsQuality != com.satishkumardhule.apexrash.rash.RashGraphicsQuality.BATTERY
        if (shadowsReady && depthProg != 0 && allowShadows) {
            renderShadowPass(state)
        }

        // 2) MAIN PASS (restore screen viewport)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(biomeFogColor[0], biomeFogColor[1], biomeFogColor[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Draw biome-driven gradient sky dome + drifting volumetric clouds
        renderSkyDome()

        // Draw 3D scene with ACESFilmicToneMapping + FogExp2 + clearcoat + PCF shadows
        renderMainScene(state, speedMps)

        // Draw contact AO shadows, additive bloom light sprites, & stylized smoke puffs
        renderEffectsAndParticles(state)

        // 3) Hollywood lens-skim 3D car spares, glass shards & shockwave impact flash
        renderLensDebrisOverlay(state)
    }

    private fun cacheUniforms() {
        uDepthLightMVP = GLES30.glGetUniformLocation(depthProg, "uLightMVP")
        uDepthInstLightVP = GLES30.glGetUniformLocation(depthInstProg, "uLightVP")

        uPbrModel = GLES30.glGetUniformLocation(pbrProg, "uModel")
        uPbrViewProj = GLES30.glGetUniformLocation(pbrProg, "uViewProj")
        uPbrLightVP = GLES30.glGetUniformLocation(pbrProg, "uLightVP")
        uPbrCamPos = GLES30.glGetUniformLocation(pbrProg, "uCamPos")
        uPbrSunDir = GLES30.glGetUniformLocation(pbrProg, "uSunDir")
        uPbrSunColor = GLES30.glGetUniformLocation(pbrProg, "uSunColor")
        uPbrSkyColor = GLES30.glGetUniformLocation(pbrProg, "uSkyColor")
        uPbrGroundColor = GLES30.glGetUniformLocation(pbrProg, "uGroundColor")
        uPbrFogColor = GLES30.glGetUniformLocation(pbrProg, "uFogColor")
        uPbrFogDensity = GLES30.glGetUniformLocation(pbrProg, "uFogDensity")
        uPbrTint = GLES30.glGetUniformLocation(pbrProg, "uTint")
        uPbrUseTint = GLES30.glGetUniformLocation(pbrProg, "uUseTint")
        uPbrMetalness = GLES30.glGetUniformLocation(pbrProg, "uMetalness")
        uPbrRoughness = GLES30.glGetUniformLocation(pbrProg, "uRoughness")
        uPbrClearcoat = GLES30.glGetUniformLocation(pbrProg, "uClearcoat")
        uPbrClearcoatRough = GLES30.glGetUniformLocation(pbrProg, "uClearcoatRoughness")
        uPbrEnvStrength = GLES30.glGetUniformLocation(pbrProg, "uEnvStrength")
        uPbrEmissive = GLES30.glGetUniformLocation(pbrProg, "uEmissive")
        uPbrAlbedoTex = GLES30.glGetUniformLocation(pbrProg, "uAlbedoTex")
        uPbrUseTex = GLES30.glGetUniformLocation(pbrProg, "uUseTex")
        uPbrUsePackedRough = GLES30.glGetUniformLocation(pbrProg, "uUsePackedRough")
        uPbrShadowMap = GLES30.glGetUniformLocation(pbrProg, "uShadowMap")
        uPbrShadowsEnabled = GLES30.glGetUniformLocation(pbrProg, "uShadowsEnabled")
        uPbrEnvMap = GLES30.glGetUniformLocation(pbrProg, "uEnvMap")
        uPbrAmbientBoost = GLES30.glGetUniformLocation(pbrProg, "uAmbientBoost")
        uPbrAlpha = GLES30.glGetUniformLocation(pbrProg, "uAlpha")
        uPbrTime = GLES30.glGetUniformLocation(pbrProg, "uTime")
        uPbrWetRoad = GLES30.glGetUniformLocation(pbrProg, "uWetRoad")
        uPbrDamage = GLES30.glGetUniformLocation(pbrProg, "uDamage")

        uPbrInstViewProj = GLES30.glGetUniformLocation(pbrInstProg, "uViewProj")
        uPbrInstLightVP = GLES30.glGetUniformLocation(pbrInstProg, "uLightVP")
        uPbrInstCamPos = GLES30.glGetUniformLocation(pbrInstProg, "uCamPos")
        uPbrInstSunDir = GLES30.glGetUniformLocation(pbrInstProg, "uSunDir")
        uPbrInstSunColor = GLES30.glGetUniformLocation(pbrInstProg, "uSunColor")
        uPbrInstSkyColor = GLES30.glGetUniformLocation(pbrInstProg, "uSkyColor")
        uPbrInstGroundColor = GLES30.glGetUniformLocation(pbrInstProg, "uGroundColor")
        uPbrInstFogColor = GLES30.glGetUniformLocation(pbrInstProg, "uFogColor")
        uPbrInstFogDensity = GLES30.glGetUniformLocation(pbrInstProg, "uFogDensity")
        uPbrInstTint = GLES30.glGetUniformLocation(pbrInstProg, "uTint")
        uPbrInstUseTint = GLES30.glGetUniformLocation(pbrInstProg, "uUseTint")
        uPbrInstMetalness = GLES30.glGetUniformLocation(pbrInstProg, "uMetalness")
        uPbrInstRoughness = GLES30.glGetUniformLocation(pbrInstProg, "uRoughness")
        uPbrInstClearcoat = GLES30.glGetUniformLocation(pbrInstProg, "uClearcoat")
        uPbrInstClearcoatRough = GLES30.glGetUniformLocation(pbrInstProg, "uClearcoatRoughness")
        uPbrInstEnvStrength = GLES30.glGetUniformLocation(pbrInstProg, "uEnvStrength")
        uPbrInstEmissive = GLES30.glGetUniformLocation(pbrInstProg, "uEmissive")
        uPbrInstUseTex = GLES30.glGetUniformLocation(pbrInstProg, "uUseTex")
        uPbrInstUsePackedRough = GLES30.glGetUniformLocation(pbrInstProg, "uUsePackedRough")
        uPbrInstShadowMap = GLES30.glGetUniformLocation(pbrInstProg, "uShadowMap")
        uPbrInstShadowsEnabled = GLES30.glGetUniformLocation(pbrInstProg, "uShadowsEnabled")
        uPbrInstEnvMap = GLES30.glGetUniformLocation(pbrInstProg, "uEnvMap")
        uPbrInstAmbientBoost = GLES30.glGetUniformLocation(pbrInstProg, "uAmbientBoost")
        uPbrInstAlpha = GLES30.glGetUniformLocation(pbrInstProg, "uAlpha")
        uPbrInstTime = GLES30.glGetUniformLocation(pbrInstProg, "uTime")
        uPbrInstWetRoad = GLES30.glGetUniformLocation(pbrInstProg, "uWetRoad")

        uSkyInvProj = GLES30.glGetUniformLocation(skyProg, "uInvProj")
        uSkyInvViewRot = GLES30.glGetUniformLocation(skyProg, "uInvViewRot")
        uSkySunDir = GLES30.glGetUniformLocation(skyProg, "uSunDir")
        uSkyTime = GLES30.glGetUniformLocation(skyProg, "uTime")
        uSkyTex = GLES30.glGetUniformLocation(skyProg, "uSkyTex")
        uSkyTintTop = GLES30.glGetUniformLocation(skyProg, "uSkyTintTop")
        uSkyTintHorizon = GLES30.glGetUniformLocation(skyProg, "uSkyTintHorizon")
        uSkySunGlow = GLES30.glGetUniformLocation(skyProg, "uSunGlowColor")
        uSkyNightMix = GLES30.glGetUniformLocation(skyProg, "uSkyNightMix")

        uSpriteMVP = GLES30.glGetUniformLocation(spriteProg, "uMVP")
        uSpriteTex = GLES30.glGetUniformLocation(spriteProg, "uTex")
        uSpriteColor = GLES30.glGetUniformLocation(spriteProg, "uColor")
        uSpriteUseTex = GLES30.glGetUniformLocation(spriteProg, "uUseTex")
    }

    private fun initShadowFbo() {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        shadowFbo = fbos[0]
        shadowTex = texs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            1024, 1024, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowTex, 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        shadowsReady = status == GLES30.GL_FRAMEBUFFER_COMPLETE
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun initQuads() {
        // Sky NDC fullscreen triangle quad
        val skyVerts = floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f)
        val sb = ByteBuffer.allocateDirect(skyVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(skyVerts); position(0)
        }
        val sv = IntArray(1); val sbos = IntArray(1)
        GLES30.glGenVertexArrays(1, sv, 0); GLES30.glGenBuffers(1, sbos, 0)
        skyVao = sv[0]; skyVbo = sbos[0]
        GLES30.glBindVertexArray(skyVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, skyVerts.size * 4, sb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)

        // Unit horizontal XZ quad (contact AO shadow)
        val xzVerts = floatArrayOf(
            -0.5f, 0f, -0.5f, 0f, 0f,
            -0.5f, 0f,  0.5f, 0f, 1f,
             0.5f, 0f,  0.5f, 1f, 1f,
            -0.5f, 0f, -0.5f, 0f, 0f,
             0.5f, 0f,  0.5f, 1f, 1f,
             0.5f, 0f, -0.5f, 1f, 0f
        )
        val xzb = ByteBuffer.allocateDirect(xzVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(xzVerts); position(0)
        }
        val xv = IntArray(1); val xbos = IntArray(1)
        GLES30.glGenVertexArrays(1, xv, 0); GLES30.glGenBuffers(1, xbos, 0)
        unitQuadVao = xv[0]; unitQuadVbo = xbos[0]
        GLES30.glBindVertexArray(unitQuadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, unitQuadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, xzVerts.size * 4, xzb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 20, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 20, 12)

        // Unit vertical XY billboard quad (bloom light halos)
        val xyVerts = floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 0f,
             0.5f, -0.5f, 0f, 1f, 0f,
             0.5f,  0.5f, 0f, 1f, 1f,
            -0.5f, -0.5f, 0f, 0f, 0f,
             0.5f,  0.5f, 0f, 1f, 1f,
            -0.5f,  0.5f, 0f, 0f, 1f
        )
        val xyb = ByteBuffer.allocateDirect(xyVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(xyVerts); position(0)
        }
        val bv = IntArray(1); val bbos = IntArray(1)
        GLES30.glGenVertexArrays(1, bv, 0); GLES30.glGenBuffers(1, bbos, 0)
        billboardVao = bv[0]; billboardVbo = bbos[0]
        GLES30.glBindVertexArray(billboardVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, billboardVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, xyVerts.size * 4, xyb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 20, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 20, 12)
        GLES30.glBindVertexArray(0)
    }

    private fun updatePlayerAndCamera(state: RashUiState, dt: Float, speedMps: Float) {
        // Rotating wheel angle matches road speed precisely (wheel radius = 0.36m)
        playerWheelRot -= (speedMps / VehicleMesh.WHEEL_RADIUS) * dt

        // Spring-damped suspension synced to live physics engine (pitch, roll, bumps, potholes & landings!)
        val targetRoll = (-state.playerLean * 0.105f + state.impactRollOffset * 0.015f).coerceIn(-0.18f, 0.18f)
        playerRoll += (targetRoll - playerRoll) * (dt * 12f).coerceAtMost(1f)

        val accel = (state.playerSpeed - playerPrevSpeed) / dt.coerceAtLeast(0.01f)
        playerPrevSpeed = state.playerSpeed
        val physicsPitch = state.pitch * 0.052f
        val slopePitchBias = (state.roadSlope * 0.20f).coerceIn(-0.075f, 0.075f)
        val targetPitch = when {
            state.playerY > 0.12f -> (kotlin.math.atan2(state.playerVy, speedMps.coerceAtLeast(12f)) * 0.65f).coerceIn(-0.18f, 0.22f)
            state.isBraking -> (physicsPitch + slopePitchBias - 0.028f).coerceIn(-0.12f, 0.06f)
            state.isNitroActive -> (physicsPitch + slopePitchBias + 0.026f).coerceIn(-0.06f, 0.12f)
            else -> (physicsPitch + slopePitchBias + accel * 0.0008f).coerceIn(-0.10f, 0.10f)
        }
        playerPitch += (targetPitch - playerPitch) * (dt * 11f).coerceAtMost(1f)
        val targetSquat = state.suspOffset.coerceIn(-0.09f, 0.09f) +
            (if (state.isBraking) -0.022f else if (state.isNitroActive) -0.016f else 0f)
        playerSquat += (targetSquat - playerSquat) * (dt * 14f).coerceAtMost(1f)

        // Cinema Director State Updates: Rank-Climb Lens Punch & Near-Miss Whip Pulse
        if (prevRacePos in 1..12 && state.position < prevRacePos && state.countdownTimer <= 0f) {
            overtakePunch = 1.0f
            val wx = state.playerX * GameConstants.ROAD_HALF_WIDTH
            spawnSmokePuff(wx, 0.65f, 1.8f, 0.55f, 1.0f, 0.86f, 0.42f)
        }
        prevRacePos = state.position
        overtakePunch = (overtakePunch - dt * 2.2f).coerceAtLeast(0f)

        if (state.raceNearMisses > prevNearMissCount && state.countdownTimer <= 0f) {
            nearMissPunch = 1.0f
        }
        prevNearMissCount = state.raceNearMisses
        nearMissPunch = (nearMissPunch - dt * 3.1f).coerceAtLeast(0f)

        // 6 distinct cinema-choreographed 3D camera rigs driven by state.cameraView
        val playerWorldX = state.playerX * GameConstants.ROAD_HALF_WIDTH
        val speedNorm = ((state.playerSpeed - 28f) / 110f).coerceIn(0f, 1f)
        val accelDolly = (accel / 48f).coerceIn(-0.42f, 0.52f)
        val nitroFovBoost = if (state.isNitroActive) 9.5f else 0f
        val punchFov = overtakePunch * 3.8f + nearMissPunch * 2.4f
        val zPull = (if (state.isNitroActive) 1.05f else if (state.isBraking) -0.62f else 0f) + accelDolly * 0.42f
        val pAirY = state.playerY
        val orbitSway = sin(elapsedSec * 0.72f) * 2.35f + state.playerLean * 1.55f
        val apexLookX = sampleRoadX(28f) * 0.34f + sampleRoadX(54f) * 0.22f
        val driftRad = Math.toRadians(state.driftAngleDeg.toDouble()).toFloat()
        val driftBreath = sin(elapsedSec * 1.8f) * 0.04f * speedNorm

        val targetCamX: Float
        val targetCamY: Float
        val targetCamZ: Float
        val targetFov: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        val targetBank: Float

        val isEndFinish = state.overlay is com.satishkumardhule.apexrash.rash.RashOverlay.RaceFinish
        val isEndFail = state.overlay is com.satishkumardhule.apexrash.rash.RashOverlay.RaceFail
        val dirCutAngle = if (isEndFinish || isEndFail) directorCutAngleProvider?.invoke() else null
        var snapCameraCut = false

        // 1) Multi-angle 3D Director's Cut replay camera rigs when race ends by ANY way
        if (dirCutAngle != null) {
            if (dirCutAngle != lastDirectorAngle) {
                lastDirectorAngle = dirCutAngle
                snapCameraCut = true
            }
            val sideSign = if (state.playerX >= 0f) -1f else 1f
            when (dirCutAngle) {
                com.satishkumardhule.apexrash.rash.DirectorCutAngle.LOW_HERO -> {
                    // Road-hugging rear-3/4 hero tracking shot looking slightly up at the car
                    targetCamX = playerWorldX + sideSign * (2.65f + sin(elapsedSec * 0.65f) * 0.55f) - driftRad * 1.4f
                    targetCamY = 1.25f + pAirY * 0.45f + sin(elapsedSec * 0.9f) * 0.12f
                    targetCamZ = 6.45f + speedNorm * 0.65f
                    targetFov = 54f
                    lookX = playerWorldX + sideSign * 0.25f
                    lookY = 0.85f + pAirY * 0.65f
                    lookZ = -3.8f
                    targetBank = sideSign * 0.055f - driftRad * 0.045f
                }
                com.satishkumardhule.apexrash.rash.DirectorCutAngle.DRONE_ORBIT -> {
                    // Sweeping high drone crane framing track landmarks, rivals & pursuit lights
                    val sweep = elapsedSec * 0.58f
                    targetCamX = playerWorldX + sin(sweep) * 9.8f
                    targetCamY = 5.65f + cos(sweep * 0.7f) * 0.95f + pAirY * 0.4f
                    targetCamZ = 5.2f + cos(sweep) * 7.6f
                    targetFov = 48f
                    lookX = playerWorldX * 0.92f
                    lookY = 0.95f + pAirY * 0.55f
                    lookZ = -2.2f
                    targetBank = -sin(sweep) * 0.032f
                }
                com.satishkumardhule.apexrash.rash.DirectorCutAngle.IMPACT_QUARTER -> {
                    // Tight aggressive dutch-angle quarter action cam close to tires/fenders
                    val driftPush = if (abs(driftRad) > 0.05f) driftRad * 2.1f else sideSign * 0.4f
                    targetCamX = playerWorldX - sideSign * 3.15f + driftPush * 0.35f
                    targetCamY = 1.32f + pAirY * 0.55f + cos(elapsedSec * 1.4f) * 0.14f
                    targetCamZ = (if (isEndFail) -3.95f else 4.35f) + sin(elapsedSec * 0.8f) * 0.55f
                    targetFov = 60f
                    lookX = playerWorldX
                    lookY = 0.82f + pAirY * 0.65f
                    lookZ = if (isEndFail) 0.5f else -1.8f
                    targetBank = sideSign * 0.085f
                }
                com.satishkumardhule.apexrash.rash.DirectorCutAngle.CLIMAX_ORBIT -> {
                    // Smooth low heroic orbit around the final wreck, interceptors, or victory finish
                    val ang = elapsedSec * 0.72f
                    targetCamX = playerWorldX + sin(ang) * 5.85f
                    targetCamY = 2.30f + pAirY * 0.5f + cos(ang * 0.75f) * 0.28f
                    targetCamZ = 1.8f + cos(ang) * 5.45f
                    targetFov = 45f
                    lookX = playerWorldX
                    lookY = 0.88f + pAirY * 0.6f
                    lookZ = -0.6f
                    targetBank = sin(ang * 0.85f) * 0.035f
                }
            }
        } else if (state.wreckSlowMo || (isEndFail && state.playerHp <= 0)) {
            lastDirectorAngle = null
            // Dramatic low-angle Hollywood wreck orbit framing airborne spare parts & towering soot plume
            val ang = elapsedSec * 1.38f
            targetCamX = playerWorldX + sin(ang) * 4.45f
            targetCamY = 1.65f + pAirY * 0.65f + cos(elapsedSec * 1.05f) * 0.42f
            targetCamZ = 5.4f + cos(ang) * 2.4f
            targetFov = 58f + sin(elapsedSec * 2.2f) * 4.5f
            lookX = playerWorldX
            lookY = 0.92f + pAirY * 0.7f
            lookZ = 0f
            targetBank = sin(elapsedSec * 1.45f) * 0.11f
        } else if (state.bustedSlowMo || isEndFail) {
            lastDirectorAngle = null
            targetCamX = playerWorldX + 3.8f + sin(elapsedSec * 0.75f) * 1.2f
            targetCamY = 3.10f + cos(elapsedSec * 0.55f) * 0.35f
            targetCamZ = 7.4f
            targetFov = 50f
            lookX = playerWorldX
            lookY = 0.85f
            lookZ = -2.0f
            targetBank = 0.02f
        } else if (isEndFinish) {
            lastDirectorAngle = null
            targetCamX = playerWorldX + sin(elapsedSec * 0.75f) * 4.4f
            targetCamY = 2.75f + cos(elapsedSec * 0.55f) * 0.30f
            targetCamZ = 6.6f + cos(elapsedSec * 0.75f) * 1.8f
            targetFov = 42f
            lookX = playerWorldX
            lookY = 0.75f
            lookZ = -1.5f
            targetBank = sin(elapsedSec * 0.65f) * 0.035f
        // 2) Establishing 3/4 Crane Reveal sweeping down onto the starting grid during 3-2-1 countdown
        } else if (state.countdownTimer > 0.05f) {
            lastDirectorAngle = null
            val revealT = (state.countdownTimer / 1.8f).coerceIn(0f, 1f)
            val ease = revealT * revealT * (3f - 2f * revealT)
            targetCamX = playerWorldX * 0.84f + ease * 2.85f
            targetCamY = 5.15f + ease * 2.35f
            targetCamZ = 9.20f + ease * 4.40f
            targetFov = 35f + ease * 7f
            lookX = playerWorldX * 0.68f + ease * 0.45f
            lookY = 0.60f + ease * 0.32f
            lookZ = -10.5f - ease * 14f
            targetBank = -ease * 0.035f
        } else when (state.cameraView) {
            RashCameraView.CHASE -> {
                val driftShoulder = driftRad * 1.65f
                val airHeroDrop = (pAirY * 0.32f).coerceAtMost(0.85f)
                targetCamX = playerWorldX * 0.82f + driftShoulder + apexLookX * 0.14f
                targetCamY = (5.12f - speedNorm * 0.38f + pAirY * 0.48f - airHeroDrop + driftBreath).coerceAtLeast(3.6f)
                targetCamZ = 9.18f + speedNorm * 0.72f + zPull - overtakePunch * 0.45f
                targetFov = (35f + speedNorm * 6.5f + nitroFovBoost * 0.65f + punchFov).coerceAtMost(52f)
                lookX = playerWorldX * 0.80f + apexLookX * 0.42f - driftShoulder * 0.28f
                lookY = 0.60f + pAirY * 0.68f - (if (state.isBraking) 0.08f else 0f)
                lookZ = -10.5f - speedNorm * 5.0f
                targetBank = -state.playerLean * 0.044f - driftRad * 0.055f + state.impactRollOffset * 0.006f
            }
            RashCameraView.LOW -> {
                val driftShoulder = driftRad * 1.15f
                targetCamX = playerWorldX * 0.90f + driftShoulder
                targetCamY = 0.70f + pAirY * 0.45f + driftBreath * 0.5f
                targetCamZ = 3.85f + speedNorm * 0.48f + zPull * 0.65f
                targetFov = (68f + speedNorm * 13f + nitroFovBoost + punchFov).coerceAtMost(90f)
                lookX = playerWorldX * 0.86f + apexLookX * 0.55f - driftShoulder * 0.20f
                lookY = 0.92f + pAirY * 0.62f
                lookZ = -34f
                targetBank = -state.playerLean * 0.105f - driftRad * 0.06f + state.impactRollOffset * 0.010f
            }
            RashCameraView.HOOD -> {
                targetCamX = playerWorldX
                targetCamY = 1.20f + pAirY * 0.90f + playerSquat * 0.6f
                targetCamZ = -1.05f
                targetFov = (66f + speedNorm * 12f + nitroFovBoost + punchFov * 0.7f).coerceAtMost(88f)
                lookX = playerWorldX + apexLookX * 0.80f
                lookY = 1.08f + pAirY * 0.85f + playerPitch * 3.2f
                lookZ = -42f
                targetBank = -state.playerLean * 0.105f - driftRad * 0.04f
            }
            RashCameraView.HELMET -> {
                targetCamX = playerWorldX - state.playerLean * 0.14f
                targetCamY = 1.32f + pAirY * 0.92f + playerSquat * 0.7f
                targetCamZ = -0.25f
                targetFov = (64f + speedNorm * 11f + nitroFovBoost + punchFov * 0.6f).coerceAtMost(84f)
                lookX = playerWorldX + apexLookX * 0.90f
                lookY = 1.16f + pAirY * 0.85f + playerPitch * 3.6f
                lookZ = -40f
                targetBank = -state.playerLean * 0.145f - driftRad * 0.045f
            }
            RashCameraView.AERIAL -> {
                targetCamX = playerWorldX * 0.45f + apexLookX * 0.30f
                targetCamY = 12.6f + pAirY * 0.25f + (if (state.isNitroActive) 1.8f else 0f)
                targetCamZ = 12.2f + speedNorm * 1.6f
                targetFov = (56f + speedNorm * 6f + punchFov * 0.5f).coerceAtMost(68f)
                lookX = playerWorldX * 0.42f + apexLookX * 0.55f
                lookY = 0.6f
                lookZ = -24f
                targetBank = -state.playerLean * 0.025f
            }
            RashCameraView.CINEMATIC -> {
                targetCamX = (playerWorldX * 0.70f + orbitSway + driftRad * 2.2f).coerceIn(-9.8f, 9.8f)
                targetCamY = 2.45f + sin(elapsedSec * 0.45f) * 0.62f + pAirY * 0.65f
                targetCamZ = 7.35f + (if (state.isNitroActive) 1.35f else 0f) - overtakePunch * 0.65f
                targetFov = (60f + speedNorm * 10f + nitroFovBoost * 0.75f + punchFov).coerceAtMost(82f)
                lookX = playerWorldX * 0.90f + apexLookX * 0.35f
                lookY = 1.15f + pAirY * 0.65f
                lookZ = -18f
                targetBank = -state.playerLean * 0.088f - driftRad * 0.06f + sin(elapsedSec * 0.72f) * 0.045f
            }
        }

        // Hollywood director camera beat on nearby car wrecks: crash-zoom FOV + dutch tilt + rack pull!
        var dirBeatLookX = lookX
        var dirBeatLookY = lookY
        var dirBeatLookZ = lookZ
        var dirBeatFov = targetFov
        var dirBeatBank = targetBank
        if (wreckCamTimer > 0f && dirCutAngle == null) {
            wreckCamTimer = (wreckCamTimer - dt).coerceAtLeast(0f)
            val wFrac = (wreckCamTimer / wreckCamDuration.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
            val wEase = wFrac * wFrac
            val rackPull = (wEase * 0.34f).coerceIn(0f, 0.34f)
            dirBeatLookX = lookX + (wreckCamFocusX - lookX) * rackPull
            dirBeatLookY = lookY + (wreckCamFocusY - lookY) * (rackPull * 0.7f)
            dirBeatLookZ = lookZ + (wreckCamFocusZ - lookZ) * (rackPull * 0.55f)
            // Dramatic crash-zoom snap in then spring release
            val zoomWave = if (wFrac > 0.72f) -8.5f * ((wFrac - 0.72f) / 0.28f) else 4.2f * wEase
            dirBeatFov += zoomWave
            dirBeatBank += wreckCamSide * 0.13f * wEase
        }

        val archTargetFov = (dirBeatFov + activeArchetype.fovOffsetDeg).coerceIn(32f, 96f)
        if (snapCameraCut) {
            camX = targetCamX
            camY = targetCamY
            camZ = targetCamZ
            camFov = archTargetFov
            smoothLookX = dirBeatLookX
            smoothLookY = dirBeatLookY
            smoothLookZ = dirBeatLookZ
            camRollRad = dirBeatBank
        } else {
            val camDamp = if (state.countdownTimer > 0.05f) 4.2f else if (dirCutAngle != null || wreckCamTimer > 0f) 10.5f else 7.6f
            camX += (targetCamX - camX) * (dt * camDamp).coerceAtMost(1f)
            camFov += (archTargetFov - camFov) * (dt * (if (wreckCamTimer > 0f) 11.5f else 6.5f)).coerceAtMost(1f)
            camY += (targetCamY - camY) * (dt * 6.0f).coerceAtMost(1f)
            camZ += (targetCamZ - camZ) * (dt * 6.2f).coerceAtMost(1f)
            smoothLookX += (dirBeatLookX - smoothLookX) * (dt * 9.5f).coerceAtMost(1f)
            smoothLookY += (dirBeatLookY - smoothLookY) * (dt * 8.0f).coerceAtMost(1f)
            smoothLookZ += (dirBeatLookZ - smoothLookZ) * (dt * 7.5f).coerceAtMost(1f)
        }

        // Emit pooled white-gray tire smoke plumes + warm charge embers from BOTH rear tires during braking or drifting!
        brakeSmokeCooldown = (brakeSmokeCooldown - dt).coerceAtLeast(0f)
        driftSparkCooldown = (driftSparkCooldown - dt).coerceAtLeast(0f)
        val smokingRear = (state.isBraking && state.playerSpeed > 42f) ||
            (state.isDrifting && state.playerSpeed > 28f) ||
            (state.tireSlip > 0.36f && state.playerSpeed > 34f && state.playerY <= 0.08f)
        if (smokingRear && brakeSmokeCooldown <= 0f) {
            brakeSmokeCooldown = if (state.isDrifting) 0.036f else 0.065f
            val pYawRad = state.playerYawDeg * DEG_TO_RAD + sampleRoadYaw(0f) * 0.22f
            val sinY = sin(pYawRad)
            val cosY = cos(pYawRad)
            val puffSize = if (state.isDrifting) 0.48f else 0.36f
            // Rear left & right wheel contact offsets rotated by real chassis yaw
            val rlx = playerWorldX + (-0.78f * cosY + 1.24f * sinY)
            val rlz = 0.78f * sinY + 1.24f * cosY
            val rrx = playerWorldX + (0.78f * cosY + 1.24f * sinY)
            val rrz = -0.78f * sinY + 1.24f * cosY
            spawnSmokePuff(rlx, 0.14f, rlz, puffSize, activeArchetype.sprayR, activeArchetype.sprayG, activeArchetype.sprayB)
            spawnSmokePuff(rrx, 0.14f, rrz, puffSize, activeArchetype.sprayR, activeArchetype.sprayG, activeArchetype.sprayB)
            // Warm glowing drift sparks when drift burst charge is nearly full
            if (state.isDrifting && state.driftCharge > 0.55f && driftSparkCooldown <= 0f) {
                driftSparkCooldown = 0.05f
                val hotLeft = state.driftAngleDeg >= 0f
                val sx = if (hotLeft) rlx else rrx
                val sz = if (hotLeft) rlz else rrz
                spawnSmokePuff(sx, 0.12f, sz, 0.18f, 1.0f, 0.76f, 0.22f)
            }
        }

        // Gradual multi-stage engine damage steam, oil smoke, soot, sparks & fire plumes!
        val hpFrac = (state.playerHp.toFloat() / state.playerMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        val pDamage = if (state.wreckSlowMo) 1f else (1f - hpFrac).coerceIn(0f, 1f)
        damageSmokeCooldown = (damageSmokeCooldown - dt).coerceAtLeast(0f)
        if (state.wreckSlowMo) {
            if (!wasPlayerWrecked) {
                wasPlayerWrecked = true
                val playerColor = RashCatalog.bikeById(state.playerBikeId).primaryColor
                val pushSign = if (state.crashSpin >= 0f) 1f else -1f
                spawnImpactBurst(playerWorldX, 0.75f, 0f, pushSign, playerColor)
            }
        } else {
            wasPlayerWrecked = false
        }
        if (pDamage >= 0.22f && damageSmokeCooldown <= 0f) {
            val pYawRad = state.playerYawDeg * DEG_TO_RAD + sampleRoadYaw(0f) * 0.22f
            val hoodX = playerWorldX - sin(pYawRad) * 1.32f
            val hoodZ = -cos(pYawRad) * 1.32f
            damageSmokeCooldown = emitVehicleDamageEffects(hoodX, 0.88f + pAirY, hoodZ, pDamage, isPlayer = true)
        }

        // Dynamic banking into turns + director wreck dutch-tilt kick
        camRollRad += (dirBeatBank - camRollRad) * (dt * (if (wreckCamTimer > 0f) 10.5f else 6.5f)).coerceAtMost(1f)

        // Micro-screen shake on near misses or ramming impacts (+ punchy whip shake on close wrecks)
        if (state.shakeAmp > prevShakeAmp + 0.015f) {
            microShake = (microShake + state.shakeAmp * 1.4f).coerceAtMost(0.55f)
        }
        prevShakeAmp = state.shakeAmp
        microShake = (microShake - dt * 2.2f).coerceAtLeast(0f)

        val shakeX = if (microShake > 0.002f) sin(elapsedSec * 58f) * microShake * 0.34f else 0f
        val shakeY = if (microShake > 0.002f) cos(elapsedSec * 73f) * microShake * 0.24f else 0f

        val aspect = width.toFloat() / height.toFloat().coerceAtLeast(1f)
        GlMath.perspective(projMat, camFov, aspect, 0.26f, 340f)
        Matrix.invertM(invProjMat, 0, projMat, 0)

        val upX = sin(camRollRad)
        val upY = cos(camRollRad)
        GlMath.lookAt(
            viewMat,
            camX + shakeX, camY + shakeY, camZ,
            smoothLookX, smoothLookY, smoothLookZ,
            upX, upY, 0f
        )
        GlMath.multiply(viewProjMat, projMat, viewMat)

        // Extract pure camera rotation inverse for sky dome direction rays
        GlMath.copy(viewMat, viewRotOnly)
        viewRotOnly[12] = 0f; viewRotOnly[13] = 0f; viewRotOnly[14] = 0f
        Matrix.invertM(invViewRot, 0, viewRotOnly, 0)

        // Tightened orthographic shadow frustum for razor-sharp crisp cool-blue car cast shadows
        val sunFocusX = playerWorldX * 0.4f
        val sunFocusZ = -14f
        GlMath.lookAt(
            lightViewMat,
            sunFocusX + sunDir[0] * 56f, sunDir[1] * 56f, sunFocusZ + sunDir[2] * 56f,
            sunFocusX, 0f, sunFocusZ,
            0f, 1f, 0f
        )
        GlMath.ortho(lightProjMat, -22f, 22f, -14f, 44f, 5f, 128f)
        GlMath.multiply(lightVPMat, lightProjMat, lightViewMat)
    }

    private fun updateExitSignTexture(state: RashUiState) {
        val ex = state.signalTrap.exitObjective ?: return
        val distBucket = (state.signalTrap.exitDistanceM / 10) * 10
        if (
            ex.exitNumber != lastExitNumber ||
            distBucket != lastExitDistBucket ||
            ex.isRightSide != lastExitIsRight ||
            ex.exitName != lastExitName
        ) {
            lastExitNumber = ex.exitNumber
            lastExitName = ex.exitName
            lastExitDistBucket = distBucket
            lastExitIsRight = ex.isRightSide
            exitSignTex = GlTextures.createOrUpdateExitSignTexture(
                exitSignTex, ex.exitNumber.toString(), ex.exitName, distBucket, ex.isRightSide
            )
        }
    }

    private fun sampleRoadX(distAheadM: Float): Float {
        val f = ((distAheadM + 10f) / sliceStepM).coerceIn(0f, (roadSlices - 1).toFloat())
        val idx = f.toInt()
        val t = f - idx
        return sliceCenterX[idx] + (sliceCenterX[idx + 1] - sliceCenterX[idx]) * t
    }

    private fun sampleRoadY(distAheadM: Float): Float {
        val f = ((distAheadM + 10f) / sliceStepM).coerceIn(0f, (roadSlices - 1).toFloat())
        val idx = f.toInt()
        val t = f - idx
        return sliceY[idx] + (sliceY[idx + 1] - sliceY[idx]) * t
    }

    private fun sampleRoadYaw(distAheadM: Float): Float {
        val f = ((distAheadM + 10f) / sliceStepM).coerceIn(0f, (roadSlices - 1).toFloat())
        val idx = f.toInt()
        val t = f - idx
        return sliceYaw[idx] + (sliceYaw[idx + 1] - sliceYaw[idx]) * t
    }

    private fun getCarAnim(id: Int, startX: Float, startSpeed: Float): CarAnimState {
        for (c in carPool) {
            if (c.id == id) {
                c.lastUsedFrame = frameCounter
                return c
            }
        }
        var oldest = carPool[0]
        for (c in carPool) {
            if (c.lastUsedFrame < oldest.lastUsedFrame) oldest = c
        }
        oldest.id = id
        oldest.wheelRot = 0f
        oldest.prevSpeed = startSpeed
        oldest.brakeFlashTimer = 0f
        oldest.spinAngle = 0f
        oldest.spinOffsetX = 0f
        oldest.spinVelX = 0f
        oldest.wasWrecked = false
        oldest.smokeCooldown = 0f
        oldest.bodyRoll = 0f
        oldest.steerYaw = 0f
        oldest.prevX = startX
        oldest.wasPettyBlocking = false
        oldest.engagementFlashTimer = 0f
        oldest.lastUsedFrame = frameCounter
        return oldest
    }

    private fun resetCarAnimPool() {
        for (c in carPool) {
            c.id = -1
            c.spinAngle = 0f
            c.spinOffsetX = 0f
            c.spinVelX = 0f
            c.wasWrecked = false
            c.bodyRoll = 0f
            c.steerYaw = 0f
            c.brakeFlashTimer = 0f
            c.smokeCooldown = 0f
            c.wasPettyBlocking = false
            c.engagementFlashTimer = 0f
        }
    }

    private fun resetFxAndDirectorPools() {
        for (p in puffPool) p.active = false
        for (d in debrisPool) d.active = false
        for (l in lensPool) l.active = false
        puffCursor = 0
        debrisCursor = 0
        lensCursor = 0
        activePuffCount = 0
        activeDebrisCount = 0
        activeLensCount = 0
        wreckCamTimer = 0f
        wreckSlowMoBeat = 0f
        wreckFlashAlpha = 0f
        microShake = 0f
        prevShakeAmp = 0f
        damageSmokeCooldown = 0f
        brakeSmokeCooldown = 0f
        driftSparkCooldown = 0f
        wasPlayerWrecked = false
    }

    private fun updateTrafficAnimStates(state: RashUiState, dt: Float) {
        if (prevPlayerZ >= 0f && state.playerZ < prevPlayerZ - 5f) {
            resetCarAnimPool()
            resetFxAndDirectorPools()
        }
        prevPlayerZ = state.playerZ

        val traffic = state.traffic
        for (i in traffic.indices) {
            val car = traffic[i]
            val dz = car.z - state.playerZ
            if (dz < -16f || dz > 240f) continue
            val anim = getCarAnim(car.id, car.x, car.speed)
            val mps = abs(car.speed) * 0.44704f
            anim.wheelRot -= (mps / VehicleMesh.WHEEL_RADIUS) * dt

            // Detect braking / Petty Blocker engagement flash & subtle exhaust puff!
            val isPetty = car.aiState == PettyAiState.SPEED_MATCH_BLOCK
            if (isPetty && !anim.wasPettyBlocking) {
                anim.wasPettyBlocking = true
                anim.engagementFlashTimer = 0.75f
                val wx = sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH + anim.spinOffsetX
                val wy = sampleRoadY(dz)
                for (pIdx in 0..2) {
                    spawnSmokePuff(
                        wx + 0.54f,
                        wy + 0.28f + pIdx * 0.04f,
                        -dz + 2.25f + pIdx * 0.22f,
                        0.28f + pIdx * 0.04f,
                        0.76f, 0.78f, 0.82f
                    )
                }
            } else if (!isPetty) {
                anim.wasPettyBlocking = false
            }
            anim.engagementFlashTimer = (anim.engagementFlashTimer - dt).coerceAtLeast(0f)

            if (car.speed < anim.prevSpeed - 1.2f) {
                anim.brakeFlashTimer = 0.25f
            } else {
                anim.brakeFlashTimer = (anim.brakeFlashTimer - dt).coerceAtLeast(0f)
            }
            anim.prevSpeed = car.speed

            // Lateral body roll combines actual lane-change velocity and physics impact recoil vx
            val visualVx = (car.x - anim.prevX) / dt.coerceAtLeast(0.01f)
            val vx = if (abs(car.vx) > 0.04f) car.vx * 1.35f + visualVx * 0.4f else visualVx
            anim.prevX = car.x
            anim.bodyRoll += ((-vx * 0.10f).coerceIn(-0.14f, 0.14f) - anim.bodyRoll) * (dt * 9.5f).coerceAtMost(1f)
            val targetSteerYaw = (-visualVx * 0.20f).coerceIn(-MAX_LANE_STEER_RAD, MAX_LANE_STEER_RAD)
            anim.steerYaw += (targetSteerYaw - anim.steerYaw) * (dt * 10f).coerceAtMost(1f)

            val isWrecked = car.aiState == PettyAiState.WRECKED
            val tDamage = if (isWrecked) 1f else (1f - car.stability).coerceIn(0f, 1f)
            if (!isWrecked) {
                anim.wasWrecked = false
                // Mirror elastic non-lethal bump yaw wobble from TrafficAI physics
                anim.spinAngle = car.spinAngle
                anim.spinOffsetX = 0f
                anim.spinVelX = 0f
                anim.smokeCooldown -= dt
                if (tDamage >= 0.22f && anim.smokeCooldown <= 0f && dz in -10f..145f) {
                    val wx = sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.80f
                    anim.smokeCooldown = emitVehicleDamageEffects(wx, wy, -dz - 1.0f, tDamage, isPlayer = false)
                } else if (car.hitCooldown > 0.24f && anim.smokeCooldown <= 0f) {
                    anim.smokeCooldown = 0.06f
                    val wx = sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.65f
                    val pushDir = if (car.x >= state.playerX) 1f else -1f
                    spawnParticle(wx - pushDir * 0.85f, wy, -dz, 0.20f, 1.0f, 0.82f, 0.28f, KIND_SPARK, 0.38f, 0.95f)
                }
            } else {
                if (!anim.wasWrecked) {
                    anim.wasWrecked = true
                    val pushDir = if (car.x >= state.playerX) 1f else -1f
                    val wx = sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.8f
                    val wz = -dz
                    spawnImpactBurst(wx, wy, wz, pushDir, car.color)
                }
                anim.spinAngle = if (abs(car.spinAngle) > 0.01f) car.spinAngle else (anim.spinAngle + 5.6f * dt)
                anim.spinOffsetX = 0f
                anim.spinVelX = 0f
                anim.smokeCooldown -= dt
                if (anim.smokeCooldown <= 0f && dz in -10f..150f) {
                    val wx = sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH + anim.spinOffsetX
                    val wy = sampleRoadY(dz) + 0.84f
                    anim.smokeCooldown = emitVehicleDamageEffects(wx, wy, -dz, 1.0f, isPlayer = false)
                }
            }
        }

        // Police Interceptor anim updates & wreck bursts
        val cops = state.policeUnits
        for (i in cops.indices) {
            val cop = cops[i]
            val dz = cop.z - state.playerZ
            if (dz < -20f || dz > 220f) continue
            val anim = getCarAnim(cop.id, cop.x, cop.speed)
            val mps = abs(cop.speed) * 0.44704f
            anim.wheelRot -= (mps / VehicleMesh.WHEEL_RADIUS) * dt
            val vx = (cop.x - anim.prevX) / dt.coerceAtLeast(0.01f)
            anim.prevX = cop.x
            anim.bodyRoll += ((-vx * 0.08f).coerceIn(-0.08f, 0.08f) - anim.bodyRoll) * (dt * 8f).coerceAtMost(1f)
            val targetSteerYaw = (-vx * 0.20f).coerceIn(-MAX_LANE_STEER_RAD, MAX_LANE_STEER_RAD)
            anim.steerYaw += (targetSteerYaw - anim.steerYaw) * (dt * 10f).coerceAtMost(1f)

            val isWrecked = cop.state == PolicePursuitState.WRECKED
            val copDamage = if (isWrecked) 1f else (1f - (cop.hp / cop.maxHp.coerceAtLeast(1f))).coerceIn(0f, 1f)
            if (!isWrecked) {
                anim.wasWrecked = false
                anim.spinAngle = 0f
                anim.smokeCooldown -= dt
                if (copDamage >= 0.22f && anim.smokeCooldown <= 0f && dz in -14f..145f) {
                    val wx = sampleRoadX(dz) + cop.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.80f
                    anim.smokeCooldown = emitVehicleDamageEffects(wx, wy, -dz - 1.0f, copDamage, isPlayer = false)
                }
            } else {
                if (!anim.wasWrecked) {
                    anim.wasWrecked = true
                    val pushDir = if (cop.x >= state.playerX) 1f else -1f
                    val wx = sampleRoadX(dz) + cop.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.8f
                    spawnImpactBurst(wx, wy, -dz, pushDir, Color(0xFF1E293B))
                }
                anim.spinAngle = Math.toRadians(cop.spinAngle.toDouble()).toFloat()
                anim.smokeCooldown -= dt
                if (anim.smokeCooldown <= 0f && dz in -14f..150f) {
                    val wx = sampleRoadX(dz) + cop.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.84f
                    anim.smokeCooldown = emitVehicleDamageEffects(wx, wy, -dz, 1.0f, isPlayer = false)
                }
            }
        }

        // Independent racing rival car animation states
        val rivals = state.rivals
        for (i in rivals.indices) {
            val r = rivals[i]
            if (r.isCop) continue
            val dz = r.z - state.playerZ
            if (dz < -20f || dz > 240f) continue
            val anim = getCarAnim(r.id, r.x, r.speed)
            val mps = abs(r.speed) * 0.44704f
            anim.wheelRot -= (mps / VehicleMesh.WHEEL_RADIUS) * dt
            val vx = (r.x - anim.prevX) / dt.coerceAtLeast(0.01f)
            anim.prevX = r.x
            anim.bodyRoll += ((-vx * 0.09f).coerceIn(-0.10f, 0.10f) - anim.bodyRoll) * (dt * 8f).coerceAtMost(1f)
            val targetSteerYaw = (-vx * 0.26f).coerceIn(-MAX_LANE_STEER_RAD, MAX_LANE_STEER_RAD)
            anim.steerYaw += (targetSteerYaw - anim.steerYaw) * (dt * 10f).coerceAtMost(1f)
            val rDamage = if (r.wrecked) 1f else (1f - (r.hp.toFloat() / r.maxHp.coerceAtLeast(1).toFloat())).coerceIn(0f, 1f)
            if (!r.wrecked) {
                anim.wasWrecked = false
                anim.spinAngle = 0f
                anim.smokeCooldown -= dt
                if (rDamage >= 0.22f && anim.smokeCooldown <= 0f && dz in -14f..145f) {
                    val wx = sampleRoadX(dz) + r.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.80f
                    anim.smokeCooldown = emitVehicleDamageEffects(wx, wy, -dz - 1.0f, rDamage, isPlayer = false)
                }
            } else {
                if (!anim.wasWrecked) {
                    anim.wasWrecked = true
                    val pushDir = if (r.x >= state.playerX) 1f else -1f
                    val wx = sampleRoadX(dz) + r.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.8f
                    spawnImpactBurst(wx, wy, -dz, pushDir, r.bikeColor)
                }
                anim.spinAngle = r.wreckSpin
                anim.smokeCooldown -= dt
                if (anim.smokeCooldown <= 0f && dz in -14f..150f) {
                    val wx = sampleRoadX(dz) + r.x * GameConstants.ROAD_HALF_WIDTH
                    val wy = sampleRoadY(dz) + 0.84f
                    anim.smokeCooldown = emitVehicleDamageEffects(wx, wy, -dz, 1.0f, isPlayer = false)
                }
            }
        }
    }

    private fun emitVehicleDamageEffects(
        x: Float, y: Float, z: Float, damage: Float, isPlayer: Boolean
    ): Float {
        return when {
            damage >= 0.95f -> {
                // Stage 4: Burning wreck — towering black soot column + raging fire + bouncing sparks
                spawnParticle(x, y + 0.14f, z, 0.82f, 0.14f, 0.13f, 0.13f, KIND_SMOKE, 1.55f, 0.76f)
                spawnParticle(x + (nextRand01() - 0.5f) * 0.5f, y + 0.08f, z, 0.56f, 1.0f, 0.44f, 0.08f, KIND_FIRE, 0.50f, 0.92f)
                if (nextRand01() < 0.72f) {
                    spawnParticle(x, y + 0.10f, z, 0.22f, 1.0f, 0.86f, 0.28f, KIND_SPARK, 0.55f, 1.0f)
                }
                if (isPlayer) 0.045f else 0.070f
            }
            damage >= 0.72f -> {
                // Stage 3: Critical engine damage — thick dark oil smoke, embers & flickering flame licks
                spawnParticle(x, y + 0.08f, z, 0.68f, 0.22f, 0.22f, 0.24f, KIND_SMOKE, 1.25f, 0.68f)
                if (nextRand01() < 0.55f) {
                    spawnParticle(x, y + 0.02f, z, 0.36f, 1.0f, 0.52f, 0.10f, KIND_FIRE, 0.34f, 0.84f)
                }
                if (nextRand01() < 0.42f) {
                    spawnParticle(x, y + 0.05f, z, 0.18f, 1.0f, 0.78f, 0.24f, KIND_SPARK, 0.42f, 0.96f)
                }
                if (isPlayer) 0.055f else 0.095f
            }
            damage >= 0.45f -> {
                // Stage 2: Heavy oil smoke + light gray exhaust billowing across roof
                val gray = 0.64f - (damage - 0.45f) * 0.9f
                spawnParticle(x, y + 0.06f, z, 0.54f, gray, gray + 0.01f, gray + 0.03f, KIND_SMOKE, 1.10f, 0.56f)
                if (nextRand01() < 0.22f) {
                    spawnParticle(x, y + 0.02f, z, 0.14f, 1.0f, 0.74f, 0.22f, KIND_SPARK, 0.30f, 0.88f)
                }
                if (isPlayer) 0.075f else 0.130f
            }
            else -> {
                // Stage 1: Venting white radiator steam wisps from dented hood
                spawnParticle(x, y + 0.04f, z, 0.38f, 0.92f, 0.95f, 0.99f, KIND_STEAM, 0.62f, 0.44f)
                if (isPlayer) 0.115f else 0.185f
            }
        }
    }

    private fun spawnSmokePuff(x: Float, y: Float, z: Float, size: Float, r: Float, g: Float, b: Float) {
        spawnParticle(x, y, z, size, r, g, b, KIND_SMOKE, 0.95f, 0.56f)
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float, size: Float,
        r: Float, g: Float, b: Float,
        kind: Int, lifeSec: Float, maxAlpha: Float
    ) {
        val p = puffPool[puffCursor % puffPool.size]
        puffCursor++
        if (!p.active) activePuffCount++
        p.active = true
        p.kind = kind
        p.x = x + (nextRand01() - 0.5f) * (if (kind == KIND_SPARK) 0.42f else 0.52f)
        p.y = y + nextRand01() * 0.20f
        p.z = z + (nextRand01() - 0.5f) * 0.48f
        when (kind) {
            KIND_SPARK -> {
                p.vx = (nextRand01() - 0.5f) * 5.8f
                p.vy = 2.4f + nextRand01() * 4.4f
                p.vz = (nextRand01() - 0.5f) * 4.2f
                p.growRate = -0.18f
            }
            KIND_FIRE -> {
                p.vx = (nextRand01() - 0.5f) * 1.1f
                p.vy = 2.1f + nextRand01() * 2.2f
                p.vz = (nextRand01() - 0.5f) * 0.9f
                p.growRate = 0.65f
            }
            KIND_STEAM -> {
                p.vx = (nextRand01() - 0.5f) * 1.5f
                p.vy = 2.3f + nextRand01() * 1.8f
                p.vz = (nextRand01() - 0.5f) * 1.1f
                p.growRate = 2.1f
            }
            else -> {
                p.vx = (nextRand01() - 0.5f) * 1.6f
                p.vy = 1.5f + nextRand01() * 2.1f
                p.vz = (nextRand01() - 0.5f) * 1.2f
                p.growRate = 2.4f
            }
        }
        p.rot = nextRand01() * 6.283185f
        p.vRot = (nextRand01() - 0.5f) * (if (kind == KIND_FIRE) 3.4f else 1.8f)
        p.age = 0f
        p.life = lifeSec * (0.82f + nextRand01() * 0.36f)
        p.size = size
        p.maxAlpha = maxAlpha
        p.r = r; p.g = g; p.b = b
    }

    private fun spawnImpactBurst(x: Float, y: Float, z: Float, dir: Float, carColor: Color) {
        // Multi-layered Hollywood eruption: white-hot sparks + expanding fireballs + dense soot cloud
        for (i in 0 until 34) {
            when {
                i < 11 -> spawnParticle(x, y + 0.16f, z, 0.28f, 1.0f, 0.92f, 0.38f, KIND_SPARK, 0.72f, 1.0f)
                i < 22 -> spawnParticle(x, y + 0.22f, z, 0.78f, 1.0f, 0.48f, 0.08f, KIND_FIRE, 0.68f, 0.98f)
                else -> spawnParticle(x, y + 0.36f, z, 1.05f, 0.24f, 0.23f, 0.25f, KIND_SMOKE, 1.75f, 0.76f)
            }
        }

        // Direction vector from wreck toward the camera so hero spares rocket dramatically past the lens!
        val toCamX = camX - x
        val toCamY = (camY + 0.35f) - y
        val toCamZ = camZ - z
        val toCamDist = kotlin.math.sqrt(toCamX * toCamX + toCamY * toCamY + toCamZ * toCamZ).coerceAtLeast(0.5f)
        val nCamX = toCamX / toCamDist
        val nCamY = toCamY / toCamDist
        val nCamZ = toCamZ / toCamDist

        // 28 sculpted 3D car spare parts shattering in full 360° random directions!
        for (i in 0 until 28) {
            val d = debrisPool[debrisCursor % debrisPool.size]
            debrisCursor++
            if (!d.active) activeDebrisCount++
            d.active = true
            d.x = x + (nextRand01() - 0.5f) * 1.15f
            d.y = y + 0.25f + nextRand01() * 0.65f
            d.z = z + (nextRand01() - 0.5f) * 1.6f

            val partKind = when (i) {
                0, 1 -> PART_TIRE
                2 -> PART_HOOD
                3, 4 -> PART_DOOR
                5 -> PART_BUMPER
                in 6..12 -> PART_GLASS
                else -> PART_SCRAP
            }
            d.partKind = partKind

            if (i in 0..2 || i == 6) {
                // Hero spares blasted directly toward the camera viewport for cinematic depth!
                val speedToCam = 13.5f + nextRand01() * 9.5f
                d.vx = nCamX * speedToCam + (nextRand01() - 0.5f) * 4.2f
                d.vy = (nCamY * speedToCam + 2.8f + nextRand01() * 3.8f).coerceAtLeast(2.4f)
                d.vz = nCamZ * speedToCam + (nextRand01() - 0.5f) * 3.5f
            } else {
                // Full 360-degree random spherical explosion scatter
                val azimuth = nextRand01() * (2.0 * PI).toFloat()
                val speedH = 4.2f + nextRand01() * 11.8f
                d.vx = cos(azimuth) * speedH + dir * (1.2f + nextRand01() * 2.5f)
                d.vy = 4.0f + nextRand01() * 8.4f
                d.vz = sin(azimuth) * speedH
            }

            d.rx = nextRand01() * 6.28f
            d.ry = nextRand01() * 6.28f
            d.rz = nextRand01() * 6.28f
            val spinScale = when (partKind) {
                PART_GLASS -> 18f
                PART_TIRE -> 12f
                PART_HOOD, PART_DOOR, PART_BUMPER -> 7.5f
                else -> 14f
            }
            d.vrx = (nextRand01() - 0.5f) * 2f * spinScale
            d.vry = (nextRand01() - 0.5f) * 2f * spinScale
            d.vrz = (nextRand01() - 0.5f) * 2f * spinScale
            d.scale = when (partKind) {
                PART_TIRE -> 0.92f + nextRand01() * 0.34f
                PART_HOOD -> 0.95f + nextRand01() * 0.25f
                PART_DOOR -> 0.92f + nextRand01() * 0.25f
                PART_BUMPER -> 0.92f + nextRand01() * 0.28f
                PART_GLASS -> 0.72f + nextRand01() * 0.95f
                else -> 0.78f + nextRand01() * 0.85f
            }
            d.restitution = when (partKind) {
                PART_TIRE -> 0.64f
                PART_GLASS -> 0.16f
                else -> 0.38f
            }
            d.sparkCd = 0f
            d.age = 0f
            d.life = 2.4f + nextRand01() * 1.4f
            when (partKind) {
                PART_TIRE -> { d.r = 1f; d.g = 1f; d.b = 1f }
                PART_GLASS -> { d.r = 0.78f; d.g = 0.94f; d.b = 1.0f }
                PART_BUMPER -> { d.r = 0.86f; d.g = 0.88f; d.b = 0.92f }
                PART_HOOD, PART_DOOR -> { d.r = carColor.red; d.g = carColor.green; d.b = carColor.blue }
                else -> {
                    when (i % 3) {
                        0 -> { d.r = carColor.red; d.g = carColor.green; d.b = carColor.blue }
                        1 -> { d.r = 0.24f; d.g = 0.25f; d.b = 0.28f }
                        else -> { d.r = 1.0f; d.g = 0.62f; d.b = 0.18f }
                    }
                }
            }
        }

        // Trigger Hollywood director camera drama & screen-covering lens debris when wreck happens nearby!
        val distToCam = toCamDist
        if (distToCam < 44f) {
            triggerWreckDirectorBeat(x, y, z, dir, distToCam, carColor)
        }
    }

    private fun triggerWreckDirectorBeat(x: Float, y: Float, z: Float, dir: Float, distToCam: Float, carColor: Color) {
        val proximity = (1f - (distToCam / 44f)).coerceIn(0.32f, 1f)
        val candDuration = 0.85f + proximity * 0.45f
        // Let the closest/most dramatic wreck own the camera beat rather than a distant secondary blast cutting it short
        if (candDuration >= wreckCamTimer || wreckCamTimer <= 0.12f) {
            wreckCamDuration = candDuration
            wreckCamTimer = candDuration
            wreckCamFocusX = x
            wreckCamFocusY = y + 0.4f
            wreckCamFocusZ = z
            wreckCamSide = if (x >= camX) -1f else 1f
        }
        val candSlowMo = (0.16f + proximity * 0.14f).coerceAtMost(0.30f)
        if (candSlowMo > wreckSlowMoBeat) wreckSlowMoBeat = candSlowMo
        wreckFlashAlpha = (wreckFlashAlpha + 0.48f * proximity).coerceAtMost(0.75f)
        microShake = (microShake + 0.34f * proximity).coerceAtMost(0.62f)

        // 2-3 dramatic 3D hero car spares (tire / bent hood / door) that fly across & briefly cover the screen (0.85-1.35s)!
        val heroCount = if (proximity > 0.62f) 3 else 2
        for (h in 0 until heroCount) {
            val l = lensPool[lensCursor % lensPool.size]
            lensCursor++
            if (!l.active) activeLensCount++
            l.active = true
            l.is3dHero = true
            l.partKind = when (h % 3) {
                0 -> PART_HOOD
                1 -> PART_TIRE
                else -> PART_DOOR
            }
            val startSide = if (h % 2 == 0) -dir else dir
            l.x = startSide * (0.28f + nextRand01() * 0.24f)
            l.y = -0.05f + nextRand01() * 0.24f
            l.z = -1.55f - h * 0.22f
            l.vx = -startSide * (0.24f + nextRand01() * 0.36f)
            l.vy = 0.22f + nextRand01() * 0.30f
            l.vz = 0.28f + nextRand01() * 0.22f // glides briefly near lens then whips past!
            l.rx = nextRand01() * 6.28f
            l.ry = nextRand01() * 6.28f
            l.rz = nextRand01() * 6.28f
            l.vrx = (nextRand01() - 0.5f) * 5.2f
            l.vry = (nextRand01() - 0.5f) * 6.0f
            l.vrz = (nextRand01() - 0.5f) * 4.8f
            l.scale = when (l.partKind) {
                PART_TIRE -> 0.58f + proximity * 0.26f
                PART_HOOD -> 0.62f + proximity * 0.28f
                else -> 0.56f + proximity * 0.24f
            }
            l.age = 0f
            l.life = 0.90f + nextRand01() * 0.45f
            l.maxAlpha = 1f
            if (l.partKind == PART_TIRE) {
                l.r = 1f; l.g = 1f; l.b = 1f
            } else {
                l.r = carColor.red; l.g = carColor.green; l.b = carColor.blue
            }
        }

        // 8-12 gleaming windshield glass shards / soot flecks spraying across the camera lens & sliding down!
        val shardCount = if (proximity > 0.62f) 10 else 6
        for (s in 0 until shardCount) {
            val l = lensPool[lensCursor % lensPool.size]
            lensCursor++
            if (!l.active) activeLensCount++
            l.active = true
            l.is3dHero = false
            l.partKind = if (s % 3 == 0) PART_SCRAP else PART_GLASS
            l.x = (nextRand01() - 0.5f) * 1.72f
            l.y = (nextRand01() - 0.42f) * 1.45f
            l.z = -1.0f
            l.vx = (nextRand01() - 0.5f) * 0.55f
            l.vy = -(0.12f + nextRand01() * 0.34f)
            l.vz = 0f
            l.rx = 0f; l.ry = 0f; l.rz = nextRand01() * 6.28f
            l.vrx = 0f; l.vry = 0f; l.vrz = (nextRand01() - 0.5f) * 4.5f
            l.scale = if (l.partKind == PART_GLASS) (0.14f + nextRand01() * 0.22f) else (0.28f + nextRand01() * 0.34f)
            l.age = 0f
            l.life = 0.85f + nextRand01() * 0.55f
            l.maxAlpha = if (l.partKind == PART_GLASS) (0.48f + nextRand01() * 0.34f) else (0.26f + nextRand01() * 0.28f)
            if (l.partKind == PART_GLASS) {
                l.r = 0.86f; l.g = 0.96f; l.b = 1.0f
            } else {
                l.r = 0.16f; l.g = 0.14f; l.b = 0.12f
            }
        }
    }

    private fun updateLensShatters(dt: Float) {
        if (activeLensCount == 0) return
        var remaining = 0
        for (l in lensPool) {
            if (!l.active) continue
            l.age += dt
            if (l.age >= l.life) { l.active = false; continue }
            if (l.is3dHero) {
                // Hero car spare arcs right across the viewport and drops offscreen under gravity!
                l.vy -= 1.35f * dt
                l.x += l.vx * dt
                l.y += l.vy * dt
                l.z += l.vz * dt
                l.rx += l.vrx * dt
                l.ry += l.vry * dt
                l.rz += l.vrz * dt
            } else {
                // Glass shards & oil/soot splatters briefly stick/slide down the lens
                l.vy -= 0.42f * dt
                l.x += l.vx * dt * 0.55f
                l.y += l.vy * dt
                l.rz += l.vrz * dt * 0.45f
            }
            remaining++
        }
        activeLensCount = remaining
    }

    private fun updateParticles(dt: Float, speedMps: Float) {
        if (activePuffCount == 0 && activeDebrisCount == 0) return
        val driftZ = speedMps * 0.65f * dt
        if (activePuffCount > 0) {
            var remaining = 0
            for (p in puffPool) {
                if (!p.active) continue
                p.age += dt
                if (p.age >= p.life) { p.active = false; continue }
                val t = p.age / p.life
                when (p.kind) {
                    KIND_SPARK -> {
                        p.vy -= 9.81f * dt
                        p.x += p.vx * dt
                        p.y += p.vy * dt
                        if (p.y <= 0.05f && p.vy < 0f) {
                            p.y = 0.05f
                            p.vy = -p.vy * 0.45f
                            p.vx *= 0.78f
                        }
                        p.z += p.vz * dt + driftZ * 0.55f
                    }
                    KIND_FIRE -> {
                        p.vy += 1.6f * dt
                        p.x += (p.vx + sin(elapsedSec * 9f + p.rot) * 0.8f) * dt
                        p.y += p.vy * dt
                        p.z += p.vz * dt + driftZ * 0.45f
                    }
                    else -> {
                        // Thermal buoyancy + gentle curl swirl turbulence for billowing plumes
                        p.vy += 1.15f * dt
                        val swirl = sin(elapsedSec * 3.1f + p.rot + t * 2.5f) * 1.1f
                        p.x += (p.vx + swirl) * dt
                        p.y += p.vy * dt
                        p.z += p.vz * dt + driftZ * (0.48f + t * 0.25f)
                    }
                }
                p.rot += p.vRot * dt
                p.size = (p.size + dt * p.growRate).coerceAtLeast(0.08f)
                remaining++
            }
            activePuffCount = remaining
        }
        if (activeDebrisCount > 0) {
            var remaining = 0
            for (d in debrisPool) {
                if (!d.active) continue
                d.age += dt
                if (d.age >= d.life) { d.active = false; continue }
                d.sparkCd = (d.sparkCd - dt).coerceAtLeast(0f)
                d.vy -= 9.81f * dt
                d.x += d.vx * dt
                val floorY = if (d.partKind == PART_TIRE) 0.34f * d.scale else 0.09f
                d.y += d.vy * dt
                if (d.y <= floorY && d.vy < 0f) {
                    val impactVy = -d.vy
                    d.y = floorY
                    d.vy = impactVy * d.restitution
                    d.vx *= 0.80f
                    d.vz *= 0.85f
                    d.vrx *= 0.84f
                    d.vry *= 0.82f
                    d.vrz *= 0.84f
                    // Metallic spares throw sparks every time they slam onto the asphalt!
                    if (impactVy > 2.2f && d.partKind != PART_TIRE && d.sparkCd <= 0f) {
                        d.sparkCd = 0.14f
                        spawnParticle(d.x, floorY + 0.04f, d.z, 0.18f, 1.0f, 0.84f, 0.28f, KIND_SPARK, 0.36f, 0.95f)
                    }
                }
                d.z += d.vz * dt + driftZ * 0.65f
                d.rx += d.vrx * dt
                d.ry += d.vry * dt
                d.rz += d.vrz * dt
                remaining++
            }
            activeDebrisCount = remaining
        }
    }

    private fun renderShadowPass(state: RashUiState) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glViewport(0, 0, 1024, 1024)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(depthProg)
        GLES30.glCullFace(GLES30.GL_FRONT) // Avoid shadow acne on back faces

        // Player equipped vehicle shadow
        val pBike = RashCatalog.bikeById(state.playerBikeId)
        val pMesh = meshForKind(pBike.carKind)
        val pYaw = if (state.wreckSlowMo) {
            Math.toRadians(state.crashSpin.toDouble()).toFloat()
        } else {
            sampleRoadYaw(0f) * 0.22f + state.playerYawDeg * DEG_TO_RAD
        }
        buildSedanModelMatrix(state.playerX * GameConstants.ROAD_HALF_WIDTH, playerSquat + state.playerY, 0f, pYaw, playerRoll, playerPitch)
        GlMath.multiply(mvpMat, lightVPMat, modelMat)
        GLES30.glUniformMatrix4fv(uDepthLightMVP, 1, false, mvpMat, 0)
        pMesh.bodyPaint.draw()
        pMesh.roofPaint?.draw()
        if (pBike.carKind == TrafficKind.HEAVY_TRUCK) {
            pMesh.trim.draw()
        }

        // Nearby traffic vehicles casting real PCF shadows matching each vehicle's 3D silhouette
        val traffic = state.traffic
        for (i in traffic.indices) {
            val car = traffic[i]
            val dz = car.z - state.playerZ
            if (dz < -12f || dz > 58f) continue
            val anim = getCarAnim(car.id, car.x, car.speed)
            val isWrecked = car.aiState == PettyAiState.WRECKED
            val wx = sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH + (if (isWrecked) anim.spinOffsetX else 0f)
            val wy = sampleRoadY(dz)
            val yaw = computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, car.oncoming, isWrecked, anim.spinAngle)
            val mesh = meshForKind(car.kind)
            buildSedanModelMatrix(wx, wy, -dz, yaw, anim.bodyRoll, 0f)
            GlMath.multiply(mvpMat, lightVPMat, modelMat)
            GLES30.glUniformMatrix4fv(uDepthLightMVP, 1, false, mvpMat, 0)
            mesh.bodyPaint.draw()
            mesh.roofPaint?.draw()
            if (car.kind == TrafficKind.HEAVY_TRUCK) {
                mesh.trim.draw()
            }
        }

        // Nearby Police Interceptor sedans casting PCF shadows
        val cops = state.policeUnits
        for (i in cops.indices) {
            val cop = cops[i]
            val dz = cop.z - state.playerZ
            if (dz < -14f || dz > 58f) continue
            val anim = getCarAnim(cop.id, cop.x, cop.speed)
            val isWrecked = cop.state == PolicePursuitState.WRECKED
            val wx = sampleRoadX(dz) + cop.x * GameConstants.ROAD_HALF_WIDTH
            val wy = sampleRoadY(dz)
            val yaw = computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, false, isWrecked, anim.spinAngle)
            buildSedanModelMatrix(wx, wy, -dz, yaw, anim.bodyRoll, 0f)
            GlMath.multiply(mvpMat, lightVPMat, modelMat)
            GLES30.glUniformMatrix4fv(uDepthLightMVP, 1, false, mvpMat, 0)
            sedan.bodyPaint.draw()
            sedan.roofPaint?.draw()
        }

        // Independent racing rival cars casting PCF shadows
        val rivals = state.rivals
        for (i in rivals.indices) {
            val r = rivals[i]
            if (r.isCop) continue
            val dz = r.z - state.playerZ
            if (dz < -14f || dz > 58f) continue
            val anim = getCarAnim(r.id, r.x, r.speed)
            val wx = sampleRoadX(dz) + r.x * GameConstants.ROAD_HALF_WIDTH
            val wy = sampleRoadY(dz)
            val yaw = computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, false, r.wrecked, anim.spinAngle)
            val rMesh = when (r.id % 3) {
                0 -> meshForKind(TrafficKind.SEDAN)
                1 -> meshForKind(TrafficKind.SPORTS)
                else -> meshForKind(TrafficKind.MUSCLE)
            }
            buildSedanModelMatrix(wx, wy, -dz, yaw, anim.bodyRoll, 0f)
            GlMath.multiply(mvpMat, lightVPMat, modelMat)
            GLES30.glUniformMatrix4fv(uDepthLightMVP, 1, false, mvpMat, 0)
            rMesh.bodyPaint.draw()
            rMesh.roofPaint?.draw()
        }

        val ex = state.signalTrap.exitObjective
        val exitBarrierSide = if (ex == null) 0 else if (ex.isRightSide) 1 else -1

        // Overhead gantry shadow if near (stays in depthProg)
        // First collect & draw instanced shadows for Jersey barriers and front-row pine trees in 2 draw calls!
        val barrierSpacing = 6.0f
        val barrierOffset = state.playerZ % barrierSpacing
        barrierShadowBatch.reset()
        var bz = -barrierOffset + 6f
        while (bz < 56f) {
            val rx = sampleRoadX(bz)
            val ry = sampleRoadY(bz)
            val yaw = sampleRoadYaw(bz)
            val extraExit = RoadGeometry.exitExtraWidthAt(ex, state.playerZ, bz)
            // Left-side barrier only — right side stays clean open grassy shoulder with delineator posts
            val side = -1
            val bx = if (side == exitBarrierSide && extraExit > 0.05f) {
                if (extraExit >= 1.35f) rx + side * (GameConstants.BARRIER_CENTER_OFFSET + extraExit) else null
            } else {
                rx + side * GameConstants.BARRIER_CENTER_OFFSET
            }
            if (bx != null) {
                barrierShadowBatch.push(bx, ry, -bz, 1f, yaw, 1f, 1f, 1f)
            }
            bz += barrierSpacing
        }

        val treeSpacing = 12f
        val firstTreeIdx = ((state.playerZ - 6f) / treeSpacing).toInt()
        pineShadowBatch.reset()
        for (k in 0..5) {
            val treeIdx = firstTreeIdx + k
            val worldZ = treeIdx * treeSpacing
            val dz = worldZ - state.playerZ
            if (dz < -6f || dz > 52f) continue
            val rx = sampleRoadX(dz)
            val ry = sampleRoadY(dz)
            for (side in -1..1 step 2) {
                val baseHash = ((treeIdx * 73856093) xor (side * 19349663)) and 0x7FFFFFFF
                val lh = baseHash and 0xFFFF
                val lateral = GameConstants.BARRIER_CENTER_OFFSET + 4.8f + (lh % 90) * 0.10f
                val tz = dz + ((lh % 17) - 8) * 0.45f
                if (tz < -6f || tz > 52f) continue
                val scale = 0.78f + (lh % 55) * 0.011f
                val rot = (lh % 360) * DEG_TO_RAD
                pineShadowBatch.push(
                    rx + side * lateral,
                    ry + (lateral - GameConstants.ROAD_HALF_WIDTH) * 0.085f,
                    -tz,
                    scale,
                    rot,
                    1f, 1f, 1f
                )
            }
        }

        if (depthInstProg != 0 && (barrierShadowBatch.count > 0 || pineShadowBatch.count > 0)) {
            GLES30.glUseProgram(depthInstProg)
            GLES30.glUniformMatrix4fv(uDepthInstLightVP, 1, false, lightVPMat, 0)
            barrierShadowBatch.uploadAndDraw()
            pineShadowBatch.uploadAndDraw()
            GLES30.glUseProgram(depthProg)
        }

        // Overhead gantry shadow if near
        if (ex != null) {
            val exitDist = state.signalTrap.exitDistanceM.toFloat()
            val g1 = exitDist - 250f
            if (g1 in -6f..54f) {
                drawGantryShadowAt(g1)
            }
            val g2 = exitDist - 60f
            if (g2 in -6f..54f) {
                drawGantryShadowAt(g2)
            }
        }

        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun resolveSurfaceStyle(track: com.satishkumardhule.apexrash.rash.RashTrack): GlTextures.RoadSurfaceStyle {
        val label = track.surfaceLabel.uppercase()
        val name = track.name.uppercase()
        val b = track.biome
        return when {
            label.contains("SALT") || name.contains("SALT") -> GlTextures.RoadSurfaceStyle.SALT_FLAT
            b.weather == RashWeather.SNOW || label.contains("SNOW") || label.contains("ICE") || label.contains("GLACIER") || label.contains("FROST") -> GlTextures.RoadSurfaceStyle.SNOW_ICE
            track.dirtAmount >= 0.60f || label.contains("DIRT") || label.contains("GRAVEL") || label.contains("CLAY") || label.contains("MUD") || label.contains("LATERITE") || label.contains("COBBLE") || label.contains("ASH") || label.contains("POTHOLE") -> {
                if (b.isNight && b.wetAsphalt && track.dirtAmount < 0.50f) GlTextures.RoadSurfaceStyle.WET_NEON
                else GlTextures.RoadSurfaceStyle.DIRT_GRAVEL
            }
            b.weather == RashWeather.DUST || track.isDesert || label.contains("SAND") || label.contains("DESERT") || label.contains("DUST") -> GlTextures.RoadSurfaceStyle.DESERT_SAND
            b.wetAsphalt || b.weather == RashWeather.RAIN || label.contains("WET") || label.contains("NEON") || label.contains("RAIN") || label.contains("MONSOON") -> GlTextures.RoadSurfaceStyle.WET_NEON
            else -> GlTextures.RoadSurfaceStyle.ASPHALT
        }
    }

    private fun liftChannel(v: Float, boost: Float, floor: Float, ceil: Float): Float =
        (v * boost + floor).coerceIn(floor, ceil)

    private fun syncTrackBiome(trackIndex: Int) {
        if (cachedBiomeTrackIdx == trackIndex) return
        cachedBiomeTrackIdx = trackIndex
        val track = RashCatalog.tracks.getOrElse(trackIndex) { RashCatalog.tracks.first() }
        val b: RashBiome = track.biome
        biomeIsNight = b.isNight
        biomeIsWet = b.wetAsphalt || b.weather == RashWeather.RAIN
        biomeNightMix = if (b.isNight) 1f else 0f
        biomeWeather = b.weather
        activeArchetype = TerrainArchetype.forTrack(track)

        activeSurfaceStyle = resolveSurfaceStyle(track)
        activeRoadTex = when (activeSurfaceStyle) {
            GlTextures.RoadSurfaceStyle.ASPHALT -> roadTexAsphalt
            GlTextures.RoadSurfaceStyle.DESERT_SAND -> roadTexDesert
            GlTextures.RoadSurfaceStyle.SNOW_ICE -> roadTexSnow
            GlTextures.RoadSurfaceStyle.DIRT_GRAVEL -> roadTexDirt
            GlTextures.RoadSurfaceStyle.WET_NEON -> roadTexWetNeon
            GlTextures.RoadSurfaceStyle.SALT_FLAT -> roadTexSalt
        }

        // Honor EVERY track's real biome sky, horizon, sun & fog colors with cinematic lift
        val skyLift = if (b.isNight) 1.15f else 1.28f
        val horLift = if (b.isNight) 1.18f else 1.08f
        biomeSkyTop[0] = (b.skyTop.red * skyLift + if (b.isNight) 0.02f else 0.06f).coerceIn(0.03f, 0.96f)
        biomeSkyTop[1] = (b.skyTop.green * skyLift + if (b.isNight) 0.02f else 0.08f).coerceIn(0.04f, 0.96f)
        biomeSkyTop[2] = (b.skyTop.blue * skyLift + if (b.isNight) 0.06f else 0.12f).coerceIn(0.06f, 1.00f)

        biomeSkyHorizon[0] = (b.skyHorizon.red * horLift).coerceIn(0.14f, 1.00f)
        biomeSkyHorizon[1] = (b.skyHorizon.green * horLift).coerceIn(0.10f, 1.00f)
        biomeSkyHorizon[2] = (b.skyHorizon.blue * horLift).coerceIn(0.12f, 1.00f)

        biomeFogColor[0] = (b.fogTint.red * 0.52f + biomeSkyHorizon[0] * 0.48f).coerceIn(0.10f, 0.98f)
        biomeFogColor[1] = (b.fogTint.green * 0.52f + biomeSkyHorizon[1] * 0.48f).coerceIn(0.08f, 0.98f)
        biomeFogColor[2] = (b.fogTint.blue * 0.52f + biomeSkyHorizon[2] * 0.48f).coerceIn(0.10f, 0.98f)

        // Subtle per-track sun azimuth & elevation variation for distinct shadow drama on every circuit
        val azPhase = ((trackIndex * 37) % 100) / 100f
        val sunSide = if ((trackIndex % 3) == 1) 0.58f else -0.68f
        val sunX = sunSide + (azPhase - 0.5f) * 0.24f
        val sunY = when {
            b.isNight -> 0.54f
            b.weather == RashWeather.DUST -> 0.28f + azPhase * 0.12f
            b.weather == RashWeather.SNOW -> 0.42f + azPhase * 0.12f
            else -> 0.34f + azPhase * 0.20f
        }
        val sunZ = -0.62f + (azPhase - 0.5f) * 0.14f
        val sunLen = kotlin.math.sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ).coerceAtLeast(0.001f)
        sunDir[0] = sunX / sunLen; sunDir[1] = sunY / sunLen; sunDir[2] = sunZ / sunLen

        if (b.isNight) {
            biomeSunColor[0] = (0.36f + b.sunColor.red * 0.42f).coerceIn(0.32f, 0.96f)
            biomeSunColor[1] = (0.40f + b.sunColor.green * 0.36f).coerceIn(0.34f, 0.90f)
            biomeSunColor[2] = (0.62f + b.sunColor.blue * 0.32f).coerceIn(0.55f, 1.00f)
            biomeSkyAmb[0] = (0.20f + b.skyMid.red * 0.50f).coerceIn(0.18f, 0.62f)
            biomeSkyAmb[1] = (0.22f + b.skyMid.green * 0.48f).coerceIn(0.20f, 0.62f)
            biomeSkyAmb[2] = (0.36f + b.skyMid.blue * 0.54f).coerceIn(0.32f, 0.78f)
            biomeGroundAmb[0] = 0.14f; biomeGroundAmb[1] = 0.14f; biomeGroundAmb[2] = 0.22f
            biomeFogDensity = 0.0044f
        } else if (b.weather == RashWeather.SNOW) {
            biomeSunColor[0] = (0.86f + b.sunColor.red * 0.14f).coerceIn(0.84f, 1.00f)
            biomeSunColor[1] = (0.90f + b.sunColor.green * 0.10f).coerceIn(0.88f, 1.00f)
            biomeSunColor[2] = 1.00f
            biomeSkyAmb[0] = 0.50f; biomeSkyAmb[1] = 0.62f; biomeSkyAmb[2] = 0.84f
            biomeGroundAmb[0] = 0.42f; biomeGroundAmb[1] = 0.48f; biomeGroundAmb[2] = 0.58f
            biomeFogDensity = 0.0038f
        } else if (b.weather == RashWeather.DUST) {
            biomeSunColor[0] = 1.00f
            biomeSunColor[1] = (0.66f + b.sunColor.green * 0.22f).coerceIn(0.62f, 0.90f)
            biomeSunColor[2] = (0.32f + b.sunColor.blue * 0.20f).coerceIn(0.26f, 0.58f)
            biomeSkyAmb[0] = 0.54f; biomeSkyAmb[1] = 0.38f; biomeSkyAmb[2] = 0.30f
            biomeGroundAmb[0] = 0.34f; biomeGroundAmb[1] = 0.22f; biomeGroundAmb[2] = 0.14f
            biomeFogDensity = 0.0042f
        } else if (b.weather == RashWeather.RAIN) {
            biomeSunColor[0] = (0.68f + b.sunColor.red * 0.22f).coerceIn(0.66f, 0.94f)
            biomeSunColor[1] = (0.76f + b.sunColor.green * 0.18f).coerceIn(0.74f, 0.96f)
            biomeSunColor[2] = (0.86f + b.sunColor.blue * 0.14f).coerceIn(0.82f, 1.00f)
            biomeSkyAmb[0] = (0.34f + b.skyMid.red * 0.28f).coerceIn(0.32f, 0.58f)
            biomeSkyAmb[1] = (0.40f + b.skyMid.green * 0.28f).coerceIn(0.38f, 0.62f)
            biomeSkyAmb[2] = (0.48f + b.skyMid.blue * 0.28f).coerceIn(0.46f, 0.72f)
            biomeGroundAmb[0] = 0.18f; biomeGroundAmb[1] = 0.21f; biomeGroundAmb[2] = 0.24f
            biomeFogDensity = 0.0045f
        } else {
            biomeSunColor[0] = (0.88f + b.sunColor.red * 0.12f).coerceIn(0.85f, 1.00f)
            biomeSunColor[1] = (0.76f + b.sunColor.green * 0.22f).coerceIn(0.72f, 0.98f)
            biomeSunColor[2] = (0.58f + b.sunColor.blue * 0.28f).coerceIn(0.52f, 0.94f)
            biomeSkyAmb[0] = (0.30f + b.skyMid.red * 0.42f).coerceIn(0.28f, 0.64f)
            biomeSkyAmb[1] = (0.38f + b.skyMid.green * 0.42f).coerceIn(0.34f, 0.72f)
            biomeSkyAmb[2] = (0.50f + b.skyMid.blue * 0.46f).coerceIn(0.48f, 0.88f)
            biomeGroundAmb[0] = (0.18f + b.groundA.red * 0.30f).coerceIn(0.18f, 0.44f)
            biomeGroundAmb[1] = (0.18f + b.groundA.green * 0.30f).coerceIn(0.18f, 0.44f)
            biomeGroundAmb[2] = (0.18f + b.groundA.blue * 0.28f).coerceIn(0.18f, 0.44f)
            biomeFogDensity = 0.0022f
        }

        // Pure terrain hillside & mountain ridge colors (meshes now use neutral luminance vertices!)
        val hillBoost = if (b.isNight) 1.05f else 1.38f
        val hillFloor = if (b.isNight) 0.14f else 0.18f
        when (activeSurfaceStyle) {
            GlTextures.RoadSurfaceStyle.SNOW_ICE -> {
                biomeHillTint[0] = liftChannel(b.groundA.red * 0.45f + 0.48f, 1.0f, 0.56f, 0.94f)
                biomeHillTint[1] = liftChannel(b.groundA.green * 0.45f + 0.52f, 1.0f, 0.60f, 0.96f)
                biomeHillTint[2] = liftChannel(b.groundA.blue * 0.45f + 0.58f, 1.0f, 0.66f, 1.00f)
                biomeRidgeTint[0] = liftChannel(b.mountainFar.red * 0.55f + 0.36f, 1.0f, 0.42f, 0.88f)
                biomeRidgeTint[1] = liftChannel(b.mountainFar.green * 0.55f + 0.40f, 1.0f, 0.48f, 0.92f)
                biomeRidgeTint[2] = liftChannel(b.mountainFar.blue * 0.55f + 0.48f, 1.0f, 0.56f, 0.98f)
            }
            GlTextures.RoadSurfaceStyle.SALT_FLAT -> {
                biomeHillTint[0] = 0.84f; biomeHillTint[1] = 0.88f; biomeHillTint[2] = 0.92f
                biomeRidgeTint[0] = 0.62f; biomeRidgeTint[1] = 0.70f; biomeRidgeTint[2] = 0.78f
            }
            GlTextures.RoadSurfaceStyle.DESERT_SAND -> {
                biomeHillTint[0] = liftChannel(b.groundA.red, 1.28f, 0.54f, 0.96f)
                biomeHillTint[1] = liftChannel(b.groundA.green, 1.22f, 0.34f, 0.76f)
                biomeHillTint[2] = liftChannel(b.groundA.blue, 1.15f, 0.18f, 0.52f)
                biomeRidgeTint[0] = liftChannel(b.mountainFar.red, 1.38f, 0.38f, 0.88f)
                biomeRidgeTint[1] = liftChannel(b.mountainFar.green, 1.24f, 0.22f, 0.62f)
                biomeRidgeTint[2] = liftChannel(b.mountainFar.blue, 1.16f, 0.16f, 0.48f)
            }
            else -> {
                biomeHillTint[0] = liftChannel(b.groundA.red, hillBoost, hillFloor, 0.92f)
                biomeHillTint[1] = liftChannel(b.groundA.green, hillBoost, hillFloor, 0.92f)
                biomeHillTint[2] = liftChannel(b.groundA.blue, hillBoost, hillFloor, 0.92f)
                biomeRidgeTint[0] = liftChannel(b.mountainFar.red, if (b.isNight) 1.25f else 1.42f, 0.16f, 0.86f)
                biomeRidgeTint[1] = liftChannel(b.mountainFar.green, if (b.isNight) 1.25f else 1.42f, 0.16f, 0.86f)
                biomeRidgeTint[2] = liftChannel(b.mountainFar.blue, if (b.isNight) 1.35f else 1.48f, 0.20f, 0.92f)
            }
        }

        // Per-terrain road PBR finish, barrier tint & foliage personality (density, scale, tint)
        when (activeSurfaceStyle) {
            GlTextures.RoadSurfaceStyle.WET_NEON -> {
                biomeRoadRough = 0.18f; biomeRoadGloss = 0.72f; biomeRoadCcRough = 0.08f; biomeRoadEnv = 0.68f
                biomeTreeScaleMult = 1.02f; biomeTreeDensityKeep = 82; biomeShrubDensityKeep = 64; biomeShowFarTrees = true
                biomeBarrierTint[0] = 0.78f; biomeBarrierTint[1] = 0.84f; biomeBarrierTint[2] = 0.96f
                biomeFoliageTint[0] = if (b.isNight) 0.44f else 0.64f
                biomeFoliageTint[1] = if (b.isNight) 0.62f else 0.94f
                biomeFoliageTint[2] = if (b.isNight) 0.74f else 0.78f
            }
            GlTextures.RoadSurfaceStyle.SNOW_ICE -> {
                biomeRoadRough = 0.30f; biomeRoadGloss = 0.54f; biomeRoadCcRough = 0.16f; biomeRoadEnv = 0.48f
                biomeTreeScaleMult = 1.12f; biomeTreeDensityKeep = 78; biomeShrubDensityKeep = 40; biomeShowFarTrees = true
                biomeBarrierTint[0] = 0.92f; biomeBarrierTint[1] = 0.96f; biomeBarrierTint[2] = 1.04f
                biomeFoliageTint[0] = 0.86f; biomeFoliageTint[1] = 0.98f; biomeFoliageTint[2] = 1.12f
            }
            GlTextures.RoadSurfaceStyle.SALT_FLAT -> {
                biomeRoadRough = 0.40f; biomeRoadGloss = 0.40f; biomeRoadCcRough = 0.24f; biomeRoadEnv = 0.38f
                biomeTreeScaleMult = 0.50f; biomeTreeDensityKeep = 18; biomeShrubDensityKeep = 22; biomeShowFarTrees = false
                biomeBarrierTint[0] = 0.96f; biomeBarrierTint[1] = 0.98f; biomeBarrierTint[2] = 1.02f
                biomeFoliageTint[0] = 0.94f; biomeFoliageTint[1] = 0.96f; biomeFoliageTint[2] = 0.86f
            }
            GlTextures.RoadSurfaceStyle.DESERT_SAND -> {
                biomeRoadRough = 0.86f; biomeRoadGloss = 0.07f; biomeRoadCcRough = 0.80f; biomeRoadEnv = 0.08f
                biomeTreeScaleMult = 0.64f; biomeTreeDensityKeep = 34; biomeShrubDensityKeep = 48; biomeShowFarTrees = false
                biomeBarrierTint[0] = 1.08f; biomeBarrierTint[1] = 0.90f; biomeBarrierTint[2] = 0.72f
                biomeFoliageTint[0] = 1.18f; biomeFoliageTint[1] = 0.88f; biomeFoliageTint[2] = 0.50f
            }
            GlTextures.RoadSurfaceStyle.DIRT_GRAVEL -> {
                val lushJungle = track.isTropical || b.weather == RashWeather.RAIN
                biomeRoadRough = 0.92f; biomeRoadGloss = 0.04f; biomeRoadCcRough = 0.92f; biomeRoadEnv = 0.05f
                biomeTreeScaleMult = if (lushJungle) 1.18f else 0.78f
                biomeTreeDensityKeep = if (lushJungle) 94 else 52
                biomeShrubDensityKeep = if (lushJungle) 82 else 56
                biomeShowFarTrees = lushJungle
                biomeBarrierTint[0] = if (lushJungle) 0.88f else 1.02f
                biomeBarrierTint[1] = if (lushJungle) 0.86f else 0.84f
                biomeBarrierTint[2] = if (lushJungle) 0.74f else 0.68f
                if (lushJungle) {
                    biomeFoliageTint[0] = 0.72f; biomeFoliageTint[1] = 1.06f; biomeFoliageTint[2] = 0.58f
                } else {
                    biomeFoliageTint[0] = 1.12f; biomeFoliageTint[1] = 0.90f; biomeFoliageTint[2] = 0.54f
                }
            }
            GlTextures.RoadSurfaceStyle.ASPHALT -> {
                biomeRoadRough = if (biomeIsNight) 0.52f else 0.72f
                biomeRoadGloss = if (biomeIsNight) 0.42f else 0.18f
                biomeRoadCcRough = if (biomeIsNight) 0.24f else 0.46f
                biomeRoadEnv = if (biomeIsNight) 0.44f else 0.24f
                biomeTreeScaleMult = if (track.isTropical) 1.16f else 1.0f
                biomeTreeDensityKeep = if (track.isUrban) 60 else 92
                biomeShrubDensityKeep = if (track.isUrban) 48 else 72
                biomeShowFarTrees = !track.isUrban
                biomeBarrierTint[0] = if (b.isNight) 0.74f else 1.0f
                biomeBarrierTint[1] = if (b.isNight) 0.78f else 0.98f
                biomeBarrierTint[2] = if (b.isNight) 0.88f else 0.96f
                biomeFoliageTint[0] = if (b.isNight) 0.48f else if (track.isTropical) 0.76f else 0.92f
                biomeFoliageTint[1] = if (b.isNight) 0.60f else if (track.isTropical) 1.08f else 0.98f
                biomeFoliageTint[2] = if (b.isNight) 0.72f else if (track.isTropical) 0.62f else 0.66f
            }
        }
    }

    private fun renderSkyDome() {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProg)
        GLES30.glUniformMatrix4fv(uSkyInvProj, 1, false, invProjMat, 0)
        GLES30.glUniformMatrix4fv(uSkyInvViewRot, 1, false, invViewRot, 0)
        GLES30.glUniform3f(uSkySunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES30.glUniform1f(uSkyTime, elapsedSec)
        GLES30.glUniform3f(uSkyTintTop, biomeSkyTop[0], biomeSkyTop[1], biomeSkyTop[2])
        GLES30.glUniform3f(uSkyTintHorizon, biomeSkyHorizon[0], biomeSkyHorizon[1], biomeSkyHorizon[2])
        GLES30.glUniform3f(uSkySunGlow, biomeSunColor[0], biomeSunColor[1], biomeSunColor[2])
        GLES30.glUniform1f(uSkyNightMix, biomeNightMix)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, skyEnvTex)
        GLES30.glUniform1i(uSkyTex, 0)
        GLES30.glBindVertexArray(skyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun renderMainScene(state: RashUiState, speedMps: Float) {
        // Explicit opaque depth/cull state hygiene so no blend or depth-mask leak ever makes cars transparent
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glUseProgram(pbrProg)
        GLES30.glUniformMatrix4fv(uPbrViewProj, 1, false, viewProjMat, 0)
        GLES30.glUniformMatrix4fv(uPbrLightVP, 1, false, lightVPMat, 0)
        GLES30.glUniform3f(uPbrCamPos, camX, camY, camZ)
        GLES30.glUniform3f(uPbrSunDir, sunDir[0], sunDir[1], sunDir[2])
        // Live biome-driven atmospheric lighting palette (updates seamlessly per track!)
        GLES30.glUniform3f(uPbrSunColor, biomeSunColor[0], biomeSunColor[1], biomeSunColor[2])
        GLES30.glUniform3f(uPbrSkyColor, biomeSkyAmb[0], biomeSkyAmb[1], biomeSkyAmb[2])
        GLES30.glUniform3f(uPbrGroundColor, biomeGroundAmb[0], biomeGroundAmb[1], biomeGroundAmb[2])
        GLES30.glUniform3f(uPbrFogColor, biomeFogColor[0], biomeFogColor[1], biomeFogColor[2])
        GLES30.glUniform1f(uPbrFogDensity, biomeFogDensity)
        GLES30.glUniform1f(uPbrUsePackedRough, 0f)
        GLES30.glUniform1f(uPbrDamage, 0f)
        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
        GLES30.glUniform1f(uPbrAlpha, 1f)
        GLES30.glUniform1f(uPbrTime, elapsedSec)
        GLES30.glUniform1f(uPbrWetRoad, if (biomeIsWet) 1f else 0f)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
        GLES30.glUniform1i(uPbrShadowMap, 1)
        val allowShadows = state.graphicsQuality != com.satishkumardhule.apexrash.rash.RashGraphicsQuality.BATTERY
        val shadowsFlag = if (shadowsReady && allowShadows) 1f else 0f
        GLES30.glUniform1f(uPbrShadowsEnabled, shadowsFlag)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, skyEnvTex)
        GLES30.glUniform1i(uPbrEnvMap, 2)
        GLES30.glUniform1i(uPbrAlbedoTex, 0)

        // 1) Curved Terrain Highway Ribbon + 5th Exit Deceleration Lane (activeRoadTex + packed PBR roughness!)
        GlMath.identity(modelMat)
        setMaterial(useTint = false, metalness = 0.02f, roughness = biomeRoadRough, clearcoat = biomeRoadGloss, ccRough = biomeRoadCcRough, env = biomeRoadEnv, useTex = true)
        GLES30.glUniform1f(uPbrUsePackedRough, 1f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, activeRoadTex)
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
        roadMesh.draw()
        GLES30.glUniform1f(uPbrUsePackedRough, 0f)

        // 1b) Crisp High-Contrast White Diagonal Chevron Gore Markings & 3 Bright Green Exit Guide Arrows (>>>)
        setMaterial(useTint = false, metalness = 0f, roughness = 0.88f, clearcoat = 0f, ccRough = 1f, env = 0f, useTex = false)
        GLES30.glUniform3f(uPbrEmissive, if (biomeIsNight) 0.32f else 0.14f, if (biomeIsNight) 0.32f else 0.14f, if (biomeIsNight) 0.36f else 0.14f)
        goreMesh.draw()
        val pulse = 0.86f + 0.14f * sin(elapsedSec * 6.5f)
        GLES30.glUniform3f(uPbrEmissive, 0.12f * pulse, 1.15f * pulse, 0.44f * pulse)
        chevronMesh.draw()
        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)

        // 2) Rolling 3D Biome-Tinted Hillside Terrain
        setMaterial(useTint = true, metalness = 0f, roughness = 0.96f, clearcoat = 0f, ccRough = 1f, env = 0f, useTex = false)
        GLES30.glUniform3f(uPbrTint, biomeHillTint[0], biomeHillTint[1], biomeHillTint[2])
        hillsMesh.draw()

        // 2b) Distant Mountain Ridge Silhouettes (tinted seamlessly per track biome!)
        GlMath.identity(modelMat)
        GlMath.translate(modelMat, camX * 0.25f, -1.2f, 0f)
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
        setMaterial(useTint = true, metalness = 0f, roughness = 0.98f, clearcoat = 0f, ccRough = 1f, env = 0f, useTex = false, ambientBoost = 1.25f)
        GLES30.glUniform3f(uPbrTint, biomeRidgeTint[0], biomeRidgeTint[1], biomeRidgeTint[2])
        horizonRidges.draw()
        GLES30.glUniform1f(uPbrUseTint, 0f)

        // 3) GPU-Instanced Concrete Jersey Barriers, Multi-Depth Pine Forest & Roadside Shrubs (3 draw calls total!)
        val ex = state.signalTrap.exitObjective
        val exitBarrierSide = if (ex == null) 0 else if (ex.isRightSide) 1 else -1
        val activeFork = state.forks.firstOrNull { (it.endZ >= state.playerZ - 12f) && (it.startZ <= state.playerZ + roadSlices * sliceStepM) }
        val barrierSpacing = 6.0f
        val barrierOffset = state.playerZ % barrierSpacing
        barrierBatch.reset()
        var bz = -barrierOffset + 6f
        val showBarriers = !activeArchetype.openShoulders
        if (showBarriers) {
            while (bz < 210f) {
                val rx = sampleRoadX(bz)
                val ry = sampleRoadY(bz)
                val yaw = sampleRoadYaw(bz)
                val extraExit = RoadGeometry.exitExtraWidthAt(ex, state.playerZ, bz)
                val extraFork = RoadGeometry.forkSplitOffsetAt(activeFork, state.playerZ, bz)
                val side = -1
                val bx = if (side == exitBarrierSide && extraExit > 0.05f) {
                    if (extraExit >= 1.35f) rx + side * (GameConstants.BARRIER_CENTER_OFFSET + extraExit + extraFork) else null
                } else {
                    rx + side * (GameConstants.BARRIER_CENTER_OFFSET + extraFork)
                }
                if (bx != null) {
                    barrierBatch.push(bx, ry, -bz, 1f, yaw, biomeBarrierTint[0], biomeBarrierTint[1], biomeBarrierTint[2])
                }
                bz += barrierSpacing
            }
        }

        // Populate UNIQUE 3D Biome Landmarks per TerrainArchetype!
        val treeSpacing = 12f
        val firstTreeIdx = ((state.playerZ - 8f) / treeSpacing).toInt()
        pineBatch.reset()
        snowPineBatch.reset()
        palmBatch.reset()
        cactusBatch.reset()
        skyscraperBatch.reset()
        streetLampBatch.reset()
        mesaBatch.reset()
        pylonBatch.reset()
        shrubBatch.reset()

        when (activeArchetype) {
            TerrainArchetype.CITY_NEON -> {
                // Sleek glass skyscraper corridor flanking both sides + cantilevered LED streetlamps!
                val bldgSpacing = 22f
                val firstBldg = ((state.playerZ - 12f) / bldgSpacing).toInt()
                for (k in 0..10) {
                    val bIdx = firstBldg + k
                    val dz = bIdx * bldgSpacing - state.playerZ
                    if (dz < -18f || dz > 245f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    for (side in -1..1 step 2) {
                        val bh = ((bIdx * 73856093) xor (side * 19349663)) and 0x7FFFFFFF
                        val lat = GameConstants.BARRIER_CENTER_OFFSET + 10.8f + (bh % 65) * 0.14f
                        val scale = 0.78f + (bh % 62) * 0.015f
                        val tintR = if (biomeIsNight) 0.74f + (bh % 30) * 0.010f else 0.90f + (bh % 20) * 0.008f
                        val tintG = if (biomeIsNight) 0.78f + ((bh / 3) % 28) * 0.010f else 0.92f + ((bh / 3) % 18) * 0.008f
                        val tintB = if (biomeIsNight) 0.92f + ((bh / 5) % 20) * 0.010f else 0.98f
                        skyscraperBatch.push(rx + side * lat, ry - 0.8f, -dz, scale, if (side > 0) PI.toFloat() else 0f, tintR, tintG, tintB)
                    }
                }
                val lampSpacing = 18f
                val firstLamp = ((state.playerZ - 8f) / lampSpacing).toInt()
                for (k in 0..12) {
                    val lIdx = firstLamp + k
                    val dz = lIdx * lampSpacing - state.playerZ
                    if (dz < -10f || dz > 225f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    val side = if (lIdx % 2 == 0) -1 else 1
                    val lat = GameConstants.BARRIER_CENTER_OFFSET + 0.65f
                    val yaw = if (side > 0) PI.toFloat() else 0f
                    streetLampBatch.push(rx + side * lat, ry, -dz, 1.0f, yaw, 1f, 1f, 1f)
                }
            }
            TerrainArchetype.DESERT_CANYON -> {
                // Iconic flat-top red-rock sandstone mesas + tall saguaro cacti!
                val mesaSpacing = 32f
                val firstMesa = ((state.playerZ - 16f) / mesaSpacing).toInt()
                for (k in 0..7) {
                    val mIdx = firstMesa + k
                    val dz = mIdx * mesaSpacing - state.playerZ
                    if (dz < -20f || dz > 250f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    for (side in -1..1 step 2) {
                        val mh = ((mIdx * 73856093) xor (side * 83492791)) and 0x7FFFFFFF
                        if ((mh % 10) < 3) continue
                        val lat = GameConstants.BARRIER_CENTER_OFFSET + 16.5f + (mh % 120) * 0.14f
                        val scale = 0.95f + (mh % 85) * 0.015f
                        val rot = (mh % 360) * DEG_TO_RAD
                        mesaBatch.push(rx + side * lat, ry - 0.6f, -dz, scale, rot, biomeHillTint[0] * 1.15f, biomeHillTint[1] * 0.98f, biomeHillTint[2] * 0.85f)
                    }
                }
                for (k in 0..17) {
                    val cIdx = firstTreeIdx + k
                    val dz = cIdx * treeSpacing - state.playerZ
                    if (dz < -10f || dz > 225f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    for (side in -1..1 step 2) {
                        val ch = ((cIdx * 73856093) xor (side * 19349663)) and 0x7FFFFFFF
                        if ((ch % 100) >= 58) continue
                        val lat = GameConstants.BARRIER_CENTER_OFFSET + 3.8f + (ch % 110) * 0.14f
                        val cz = dz + ((ch % 13) - 6) * 0.6f
                        if (cz !in -10f..225f) continue
                        val scale = 0.72f + (ch % 52) * 0.012f
                        cactusBatch.push(rx + side * lat, ry + (lat - GameConstants.ROAD_HALF_WIDTH) * 0.08f, -cz, scale, (ch % 360) * DEG_TO_RAD, 0.96f, 1.02f, 0.82f)
                    }
                }
            }
            TerrainArchetype.ALPINE_SNOW -> {
                // Tall snow-laden alpine spruce forest!
                for (k in 0..19) {
                    val treeIdx = firstTreeIdx + k
                    val dz = treeIdx * treeSpacing - state.playerZ
                    if (dz < -10f || dz > 238f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    for (side in -1..1 step 2) {
                        val baseHash = ((treeIdx * 73856093) xor (side * 19349663)) and 0x7FFFFFFF
                        for (layer in 0..1) {
                            val lh = (baseHash + layer * 48611) and 0xFFFF
                            if ((lh % 100) >= 82) continue
                            val lateral = GameConstants.BARRIER_CENTER_OFFSET + 4.8f + layer * 10.5f + (lh % 85) * 0.10f
                            val tz = dz + ((lh % 17) - 8) * 0.45f
                            if (tz < -10f || tz > 240f) continue
                            val scale = (0.85f + (lh % 55) * 0.011f) * (1.0f + layer * 0.18f)
                            val treeY = ry + (lateral - GameConstants.ROAD_HALF_WIDTH) * 0.10f
                            snowPineBatch.push(rx + side * lateral, treeY, -tz, scale, (lh % 360) * DEG_TO_RAD, 0.96f, 0.99f, 1.04f)
                        }
                    }
                }
            }
            TerrainArchetype.TROPICAL_JUNGLE -> {
                // Lush towering curving Coconut Palm Tree corridors + dense jungle shrubs!
                for (k in 0..19) {
                    val pIdx = firstTreeIdx + k
                    val dz = pIdx * treeSpacing - state.playerZ
                    if (dz < -10f || dz > 238f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    for (side in -1..1 step 2) {
                        val ph = ((pIdx * 73856093) xor (side * 19349663)) and 0x7FFFFFFF
                        if ((ph % 100) >= 88) continue
                        val lat = GameConstants.BARRIER_CENTER_OFFSET + 4.2f + (ph % 85) * 0.12f
                        val pz = dz + ((ph % 11) - 5) * 0.55f
                        if (pz !in -10f..238f) continue
                        val scale = 0.88f + (ph % 45) * 0.012f
                        val yaw = (if (side > 0) PI.toFloat() else 0f) + ((ph % 40) - 20) * 0.015f
                        val py = ry + (lat - GameConstants.ROAD_HALF_WIDTH) * 0.07f
                        palmBatch.push(rx + side * lat, py, -pz, scale, yaw, 0.92f * biomeFoliageTint[0].coerceAtLeast(0.7f), 1.05f, 0.88f)
                    }
                }
            }
            TerrainArchetype.RALLY_DIRT -> {
                // Rugged rock mesas + scattered rugged pines & scrub!
                val mesaSpacing = 28f
                val firstMesa = ((state.playerZ - 14f) / mesaSpacing).toInt()
                for (k in 0..8) {
                    val mIdx = firstMesa + k
                    val dz = mIdx * mesaSpacing - state.playerZ
                    if (dz < -18f || dz > 240f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    for (side in -1..1 step 2) {
                        val mh = ((mIdx * 73856093) xor (side * 451237)) and 0x7FFFFFFF
                        if ((mh % 10) < 4) continue
                        val lat = GameConstants.BARRIER_CENTER_OFFSET + 14.0f + (mh % 110) * 0.12f
                        val scale = 0.72f + (mh % 68) * 0.012f
                        mesaBatch.push(rx + side * lat, ry - 0.5f, -dz, scale, (mh % 360) * DEG_TO_RAD, biomeHillTint[0] * 1.05f, biomeHillTint[1] * 0.96f, biomeHillTint[2] * 0.86f)
                    }
                }
                for (k in 0..19) {
                    val treeIdx = firstTreeIdx + k
                    val dz = treeIdx * treeSpacing - state.playerZ
                    if (dz < -10f || dz > 230f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    for (side in -1..1 step 2) {
                        val lh = ((treeIdx * 73856093) xor (side * 19349663)) and 0x7FFFFFFF
                        if ((lh % 100) >= 44) continue
                        val lateral = GameConstants.BARRIER_CENTER_OFFSET + 5.0f + (lh % 90) * 0.12f
                        val tz = dz + ((lh % 15) - 7) * 0.5f
                        if (tz !in -10f..230f) continue
                        val scale = 0.68f + (lh % 40) * 0.011f
                        pineBatch.push(rx + side * lateral, ry + (lateral - GameConstants.ROAD_HALF_WIDTH) * 0.08f, -tz, scale, (lh % 360) * DEG_TO_RAD, biomeFoliageTint[0], biomeFoliageTint[1], biomeFoliageTint[2])
                    }
                }
            }
            TerrainArchetype.SALT_SPEEDWAY -> {
                // Infinite wide-open crystal pan lined solely with sleek aerodynamic glowing speed pylons!
                val pySpacing = 24f
                val firstPy = ((state.playerZ - 12f) / pySpacing).toInt()
                for (k in 0..10) {
                    val pIdx = firstPy + k
                    val dz = pIdx * pySpacing - state.playerZ
                    if (dz < -12f || dz > 245f) continue
                    val rx = sampleRoadX(dz)
                    val ry = sampleRoadY(dz)
                    val yaw = sampleRoadYaw(dz)
                    for (side in -1..1 step 2) {
                        val lat = GameConstants.ROAD_HALF_WIDTH + GameConstants.SHOULDER_WIDTH + 3.2f
                        pylonBatch.push(rx + side * lat, ry, -dz, 1.0f, yaw, 1f, 1f, 1f)
                    }
                }
            }
        }

        // Roadside shrubs (skip in urban neon & salt flats for crisp clean silhouettes!)
        if (activeArchetype != TerrainArchetype.CITY_NEON && activeArchetype != TerrainArchetype.SALT_SPEEDWAY) {
            for (k in 0..17) {
                val treeIdx = firstTreeIdx + k
                val dz = treeIdx * treeSpacing - state.playerZ
                if (dz < -10f || dz > 215f) continue
                val rx = sampleRoadX(dz)
                val ry = sampleRoadY(dz)
                for (side in -1..1 step 2) {
                    val baseHash = ((treeIdx * 73856093) xor (side * 19349663)) and 0x7FFFFFFF
                    val sh = (baseHash + 1299709) and 0xFFFF
                    if ((sh % 100) >= biomeShrubDensityKeep) continue
                    val sLat = GameConstants.BARRIER_CENTER_OFFSET + 2.6f + (sh % 75) * 0.11f
                    val sZ = dz + ((sh % 13) - 6) * 0.55f
                    if (sZ !in -10f..215f) continue
                    val sScale = (0.72f + (sh % 40) * 0.012f) * (0.72f + biomeTreeScaleMult * 0.28f)
                    val sRot = (sh % 360) * DEG_TO_RAD
                    val sTint = 0.86f + (sh % 22) * 0.010f
                    val sY = ry + (sLat - GameConstants.ROAD_HALF_WIDTH) * 0.082f
                    shrubBatch.push(rx + side * sLat, sY, -sZ, sScale, sRot, sTint * biomeFoliageTint[0], sTint * biomeFoliageTint[1], sTint * biomeFoliageTint[2])
                }
            }
        }

        // Crisp white roadside delineator bollard posts with black caps + sparse grass tufts
        val postSpacing = 12f
        val firstPostIdx = ((state.playerZ - 6f) / postSpacing).toInt()
        delineatorBatch.reset()
        tuftBatch.reset()
        for (k in 0..16) {
            val pIdx = firstPostIdx + k
            val dz = pIdx * postSpacing - state.playerZ
            if (dz < -8f || dz > 195f) continue
            val rx = sampleRoadX(dz)
            val ry = sampleRoadY(dz)
            val pYaw = sampleRoadYaw(dz)
            val extraExit = RoadGeometry.exitExtraWidthAt(ex, state.playerZ, dz)
            val extraFork = RoadGeometry.forkSplitOffsetAt(activeFork, state.playerZ, dz)
            val postRightX = rx + GameConstants.ROAD_HALF_WIDTH + GameConstants.SHOULDER_WIDTH + 0.55f + (if (exitBarrierSide > 0) extraExit else 0f) + extraFork
            if (!activeArchetype.openShoulders && (exitBarrierSide <= 0 || extraExit < 0.2f)) {
                delineatorBatch.push(postRightX, ry, -dz, 1.0f, pYaw, 1f, 1f, 1f)
            }
            if (activeArchetype != TerrainArchetype.CITY_NEON && activeArchetype != TerrainArchetype.SALT_SPEEDWAY) {
                for (tSide in -1..1 step 2) {
                    val th = ((pIdx * 2654435761L).toInt() xor (tSide * 97)) and 0x7FFF
                    val tLat = GameConstants.BARRIER_CENTER_OFFSET + 1.8f + (th % 95) * 0.14f
                    val tZ = dz + ((th % 11) - 5) * 0.9f
                    if (tZ in -8f..170f) {
                        val tY = ry + (tLat - GameConstants.ROAD_HALF_WIDTH) * 0.055f
                        val tScale = 0.72f + (th % 40) * 0.014f
                        tuftBatch.push(rx + tSide * tLat, tY, -tZ, tScale, (th % 360) * DEG_TO_RAD, biomeFoliageTint[0], biomeFoliageTint[1], biomeFoliageTint[2])
                    }
                }
            }
        }

        if (pbrInstProg != 0) {
            GLES30.glUseProgram(pbrInstProg)
            GLES30.glUniformMatrix4fv(uPbrInstViewProj, 1, false, viewProjMat, 0)
            GLES30.glUniformMatrix4fv(uPbrInstLightVP, 1, false, lightVPMat, 0)
            GLES30.glUniform3f(uPbrInstCamPos, camX, camY, camZ)
            GLES30.glUniform3f(uPbrInstSunDir, sunDir[0], sunDir[1], sunDir[2])
            GLES30.glUniform3f(uPbrInstSunColor, biomeSunColor[0], biomeSunColor[1], biomeSunColor[2])
            GLES30.glUniform3f(uPbrInstSkyColor, biomeSkyAmb[0], biomeSkyAmb[1], biomeSkyAmb[2])
            GLES30.glUniform3f(uPbrInstGroundColor, biomeGroundAmb[0], biomeGroundAmb[1], biomeGroundAmb[2])
            GLES30.glUniform3f(uPbrInstFogColor, biomeFogColor[0], biomeFogColor[1], biomeFogColor[2])
            GLES30.glUniform1f(uPbrInstFogDensity, biomeFogDensity)
            GLES30.glUniform1f(uPbrInstUseTint, 0f)
            GLES30.glUniform1f(uPbrInstUseTex, 0f)
            GLES30.glUniform1f(uPbrInstUsePackedRough, 0f)
            GLES30.glUniform3f(uPbrInstEmissive, 0f, 0f, 0f)
            GLES30.glUniform1i(uPbrInstShadowMap, 1)
            GLES30.glUniform1f(uPbrInstShadowsEnabled, shadowsFlag)
            GLES30.glUniform1i(uPbrInstEnvMap, 2)
            GLES30.glUniform1f(uPbrInstAlpha, 1f)
            GLES30.glUniform1f(uPbrInstTime, elapsedSec)
            GLES30.glUniform1f(uPbrInstWetRoad, if (biomeIsWet) 1f else 0f)

            // Barriers & delineators
            GLES30.glUniform1f(uPbrInstMetalness, 0.02f)
            GLES30.glUniform1f(uPbrInstRoughness, 0.84f)
            GLES30.glUniform1f(uPbrInstClearcoat, 0f)
            GLES30.glUniform1f(uPbrInstClearcoatRough, 0.9f)
            GLES30.glUniform1f(uPbrInstEnvStrength, 0.04f)
            GLES30.glUniform1f(uPbrInstAmbientBoost, 1.0f)
            barrierBatch.uploadAndDraw()

            GLES30.glUniform1f(uPbrInstRoughness, 0.68f)
            GLES30.glUniform1f(uPbrInstAmbientBoost, 1.05f)
            delineatorBatch.uploadAndDraw()

            // Archetype-specific landmark draw calls (zero unused draw calls!)
            GLES30.glUniform1f(uPbrInstRoughness, 0.92f)
            GLES30.glUniform1f(uPbrInstEnvStrength, 0f)
            GLES30.glUniform1f(uPbrInstAmbientBoost, 1.25f)
            tuftBatch.uploadAndDraw()

            GLES30.glUniform1f(uPbrInstAmbientBoost, 1.50f)
            pineBatch.uploadAndDraw()
            snowPineBatch.uploadAndDraw()
            palmBatch.uploadAndDraw()
            cactusBatch.uploadAndDraw()
            shrubBatch.uploadAndDraw()

            GLES30.glUniform1f(uPbrInstRoughness, 0.88f)
            GLES30.glUniform1f(uPbrInstAmbientBoost, 1.18f)
            mesaBatch.uploadAndDraw()

            // City skyscrapers with sleek glass reflection sheen & subtle ambient glow at night
            GLES30.glUniform1f(uPbrInstMetalness, 0.35f)
            GLES30.glUniform1f(uPbrInstRoughness, 0.32f)
            GLES30.glUniform1f(uPbrInstEnvStrength, 0.38f)
            GLES30.glUniform1f(uPbrInstAmbientBoost, if (biomeIsNight) 1.85f else 1.25f)
            if (biomeIsNight) {
                GLES30.glUniform3f(uPbrInstEmissive, 0.06f, 0.09f, 0.14f)
            }
            skyscraperBatch.uploadAndDraw()

            // Glowing cantilevered highway streetlamps
            GLES30.glUniform3f(uPbrInstEmissive, if (biomeIsNight) 0.28f else 0.06f, if (biomeIsNight) 0.24f else 0.06f, if (biomeIsNight) 0.16f else 0.04f)
            streetLampBatch.uploadAndDraw()

            // Salt Speedway aerodynamic pylons
            GLES30.glUniform3f(uPbrInstEmissive, 0.06f, 0.34f, 0.44f)
            pylonBatch.uploadAndDraw()
            GLES30.glUniform3f(uPbrInstEmissive, 0f, 0f, 0f)

            // Restore standard PBR program for vehicles, gantries, pickups & particles
            GLES30.glUseProgram(pbrProg)
        }
        GLES30.glUniform1f(uPbrAmbientBoost, 1.0f)
        GLES30.glUniform1f(uPbrUseTint, 0f)

        // 5) Dual Physical 3D Overhead Highway Exit Gantries (250m advance + 60m final)
        if (ex != null) {
            val exitDist = state.signalTrap.exitDistanceM.toFloat()
            val g1 = exitDist - 250f
            if (g1 in -10f..255f) drawExitGantryAt(g1)
            val g2 = exitDist - 60f
            if (g2 in -10f..255f) drawExitGantryAt(g2)
        }

        // 5a) Physical 3D Sharp-Turn Chevron Warning Signboards along hairpins, S-chicanes & Z-bends!
        val segs = state.segments
        if (segs.isNotEmpty()) {
            val segLen = RashCatalog.segmentLengthMeters
            val firstSeg = (state.playerZ / segLen).toInt().coerceAtLeast(0)
            setMaterial(useTint = false, metalness = 0.25f, roughness = 0.35f, clearcoat = 0.45f, ccRough = 0.25f, env = 0.22f, useTex = false)
            GLES30.glUniform3f(uPbrEmissive, if (biomeIsNight) 0.55f else 0.16f, if (biomeIsNight) 0.42f else 0.12f, 0.02f)
            for (offset in 0..16) {
                val sIdx = (firstSeg + offset) % segs.size
                val seg = segs[sIdx]
                if (seg.chevronSide == 0) continue
                val dz = (firstSeg + offset) * segLen - state.playerZ
                if (dz < -6f || dz > 220f) continue
                val rx = sampleRoadX(dz)
                val ry = sampleRoadY(dz)
                val extraFork = RoadGeometry.forkSplitOffsetAt(activeFork, state.playerZ, dz)
                val sx = rx + seg.chevronSide * (GameConstants.BARRIER_CENTER_OFFSET + 1.05f + extraFork)
                val faceYaw = sampleRoadYaw(dz)
                GlMath.identity(modelMat)
                GlMath.translate(modelMat, sx, ry, -dz)
                GlMath.rotateY(modelMat, faceYaw + (if (seg.chevronSide > 0) 0.22f else -0.22f))
                if (seg.chevronSide > 0) {
                    // Curve turns LEFT -> mirror chevron arrow to point left
                    GlMath.scale(modelMat, -1.0f, 1.0f, 1.0f)
                }
                GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                chevronSign.draw()
            }
            GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
        }

        // 5a-2) Y-Junction Crash-Cushion Gore Nose placed right at fork split apex!
        if (activeFork != null) {
            val goreDz = (activeFork.commitZ + 12f) - state.playerZ
            if (goreDz in -8f..230f) {
                val gx = sampleRoadX(goreDz)
                val gy = sampleRoadY(goreDz)
                val gPulse = 0.7f + 0.3f * sin(elapsedSec * 9.0f)
                GlMath.identity(modelMat)
                GlMath.translate(modelMat, gx, gy, -goreDz)
                GlMath.rotateY(modelMat, sampleRoadYaw(goreDz))
                setMaterial(useTint = false, metalness = 0.18f, roughness = 0.32f, clearcoat = 0.6f, ccRough = 0.18f, env = 0.3f, useTex = false)
                GLES30.glUniform3f(uPbrEmissive, 0.38f * gPulse, 0.28f * gPulse, 0.02f)
                GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                forkGoreIsland.draw()
                GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
            }
        }

        // 5b) Physical 3D Start/Finish Checkered Overhead Archway at each 2400m lap gate
        val lapLen = GameConstants.LAP_LENGTH_M
        val firstGate = ((state.playerZ + 10f) / lapLen).toInt().coerceAtLeast(1)
        val gateDist = firstGate * lapLen - state.playerZ
        if (gateDist in -10f..255f) {
            val gx = sampleRoadX(gateDist)
            val gy = sampleRoadY(gateDist)
            val gyaw = sampleRoadYaw(gateDist)
            GlMath.identity(modelMat)
            GlMath.translate(modelMat, gx, gy, -gateDist)
            GlMath.rotateY(modelMat, gyaw)
            setMaterial(useTint = false, metalness = 0.42f, roughness = 0.36f, clearcoat = 0.35f, ccRough = 0.28f, env = 0.32f, useTex = false)
            GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
            startFinishArch.draw()

            setMaterial(useTint = false, metalness = 0f, roughness = 0.45f, clearcoat = 0.2f, ccRough = 0.35f, env = 0.12f, useTex = true)
            GLES30.glUniform3f(uPbrEmissive, 0.12f, 0.14f, 0.18f)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, finishBannerTex)
            finishBannerPanel.draw()
            GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
        }

        // 5c) Pooled, floating, glowing 3D Highway Pills & Canisters (Nitro / Health Repair / Lose-Police Stealth)
        val pickups = state.nitroPickups
        if (pickups.isNotEmpty()) {
            val pulseCyan = 0.72f + 0.28f * sin(elapsedSec * 7.2f)
            val pulseStealth = 0.68f + 0.32f * sin(elapsedSec * 10.5f)
            for (i in pickups.indices) {
                val p = pickups[i]
                if (p.collected) continue
                val dz = p.z - state.playerZ
                if (dz < -8f || dz > 225f) continue
                val wx = sampleRoadX(dz) + p.x * GameConstants.ROAD_HALF_WIDTH
                val bob = sin(elapsedSec * 4.5f + p.id) * 0.14f
                when (p.kind) {
                    PickupKind.NITRO -> {
                        val wy = sampleRoadY(dz) + 0.26f + bob
                        setMaterial(useTint = false, metalness = 0.35f, roughness = 0.18f, clearcoat = 0.9f, ccRough = 0.10f, env = 0.55f, useTex = false)
                        GlMath.identity(modelMat)
                        GlMath.translate(modelMat, wx, wy, -dz)
                        GlMath.rotateY(modelMat, elapsedSec * 2.6f + p.id)
                        GlMath.scale(modelMat, 1.15f, 1.15f, 1.15f)
                        GLES30.glUniform3f(uPbrEmissive, 0.08f * pulseCyan, 0.85f * pulseCyan, 1.35f * pulseCyan)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        nitroCanister.draw()
                    }
                    PickupKind.HEALTH -> {
                        val wy = sampleRoadY(dz) + 0.30f + bob
                        GlMath.identity(modelMat)
                        GlMath.translate(modelMat, wx, wy, -dz)
                        GlMath.rotateY(modelMat, elapsedSec * 2.8f + p.id)
                        GlMath.rotateZ(modelMat, 0.38f)
                        GlMath.scale(modelMat, 1.18f, 1.18f, 1.18f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        // Vibrant Emerald Green top capsule + crisp Porcelain White lower half + glowing mint collar
                        setMaterial(useTint = true, metalness = 0.15f, roughness = 0.16f, clearcoat = 1.0f, ccRough = 0.06f, env = 0.55f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, 0.14f, 0.84f, 0.40f)
                        GLES30.glUniform3f(uPbrEmissive, 0.08f * pulseCyan, 0.92f * pulseCyan, 0.36f * pulseCyan)
                        powerupPill.upperHalf.draw()
                        GLES30.glUniform3f(uPbrTint, 0.96f, 0.99f, 0.97f)
                        GLES30.glUniform3f(uPbrEmissive, 0.25f, 0.42f, 0.32f)
                        powerupPill.lowerHalf.draw()
                        GLES30.glUniform3f(uPbrTint, 0.30f, 1.0f, 0.56f)
                        GLES30.glUniform3f(uPbrEmissive, 0.30f * pulseCyan, 1.65f * pulseCyan, 0.68f * pulseCyan)
                        powerupPill.collarCore.draw()
                    }
                    PickupKind.LOSE_POLICE -> {
                        val wy = sampleRoadY(dz) + 0.32f + bob
                        GlMath.identity(modelMat)
                        GlMath.translate(modelMat, wx, wy, -dz)
                        GlMath.rotateY(modelMat, elapsedSec * 3.4f + p.id)
                        GlMath.rotateZ(modelMat, -0.38f)
                        GlMath.scale(modelMat, 1.22f, 1.22f, 1.22f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        // Imperial Gold top capsule + Electric Indigo lower half + radiant strobe collar
                        setMaterial(useTint = true, metalness = 0.25f, roughness = 0.16f, clearcoat = 1.0f, ccRough = 0.06f, env = 0.62f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, 0.98f, 0.80f, 0.14f)
                        GLES30.glUniform3f(uPbrEmissive, 1.15f * pulseStealth, 0.88f * pulseStealth, 0.10f)
                        powerupPill.upperHalf.draw()
                        GLES30.glUniform3f(uPbrTint, 0.35f, 0.32f, 0.96f)
                        GLES30.glUniform3f(uPbrEmissive, 0.28f * pulseStealth, 0.26f * pulseStealth, 1.10f * pulseStealth)
                        powerupPill.lowerHalf.draw()
                        GLES30.glUniform3f(uPbrTint, 1.0f, 0.94f, 0.45f)
                        GLES30.glUniform3f(uPbrEmissive, 1.65f * pulseStealth, 1.35f * pulseStealth, 0.48f)
                        powerupPill.collarCore.draw()
                    }
                }
            }
            GLES30.glUniform1f(uPbrUseTint, 0f)
            GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
        }

        // 5d) Creative 3D Road Impediments (stunt ramps, blinking barricades, chicane gates, boulders, spike strips, oil slicks, puddles, speed breakers, crossing props)
        val hazards = state.hazards
        if (hazards.isNotEmpty()) {
            val hzPulse = 0.65f + 0.35f * sin(elapsedSec * 10.5f)
            for (i in hazards.indices) {
                val hz = hazards[i]
                if (hz.triggered) continue
                if (hz.branch != RouteBranch.MAIN && state.activeBranch != RouteBranch.MAIN && hz.branch != state.activeBranch) continue
                val dz = hz.z - state.playerZ
                if (dz < -8f || dz > 225f) continue
                val hx = sampleRoadX(dz) + hz.x * GameConstants.ROAD_HALF_WIDTH
                val hy = sampleRoadY(dz)
                val hyaw = sampleRoadYaw(dz)
                GlMath.identity(modelMat)
                GlMath.translate(modelMat, hx, hy, -dz)
                GlMath.rotateY(modelMat, hyaw)
                when (hz.kind) {
                    RoadHazardKind.STUNT_RAMP -> {
                        setMaterial(useTint = false, metalness = 0.35f, roughness = 0.28f, clearcoat = 0.8f, ccRough = 0.14f, env = 0.4f, useTex = false)
                        GLES30.glUniform3f(uPbrEmissive, 0.08f * hzPulse, 0.72f * hzPulse, 1.15f * hzPulse)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        stuntRamp.draw()
                    }
                    RoadHazardKind.BARRICADE, RoadHazardKind.ROADWORK_ZONE -> {
                        setMaterial(useTint = false, metalness = 0.16f, roughness = 0.42f, clearcoat = 0.4f, ccRough = 0.25f, env = 0.2f, useTex = false)
                        val warnBlink = if (((elapsedSec * 7f).toInt() + hz.id) % 2 == 0) 0.85f else 0.15f
                        GLES30.glUniform3f(uPbrEmissive, warnBlink * 0.75f, warnBlink * 0.34f, 0.02f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        hazardBarricade.draw()
                    }
                    RoadHazardKind.CHICANE_GATE -> {
                        setMaterial(useTint = false, metalness = 0.10f, roughness = 0.56f, clearcoat = 0.25f, ccRough = 0.4f, env = 0.15f, useTex = false)
                        GLES30.glUniform3f(uPbrEmissive, 0.35f * hzPulse, 0.06f, 0.06f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        chicaneBlock.draw()
                    }
                    RoadHazardKind.LANDSLIDE -> {
                        setMaterial(useTint = false, metalness = 0.04f, roughness = 0.88f, clearcoat = 0f, ccRough = 1f, env = 0.05f, useTex = false)
                        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        boulderCluster.draw()
                    }
                    RoadHazardKind.SPIKE_STRIP -> {
                        setMaterial(useTint = false, metalness = 0.65f, roughness = 0.28f, clearcoat = 0.4f, ccRough = 0.25f, env = 0.5f, useTex = false)
                        GLES30.glUniform3f(uPbrEmissive, 0.78f * hzPulse, 0.08f, 0.12f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        spikeStrip.draw()
                    }
                    RoadHazardKind.SPEED_BREAKER -> {
                        setMaterial(useTint = false, metalness = 0.05f, roughness = 0.62f, clearcoat = 0.15f, ccRough = 0.5f, env = 0.1f, useTex = false)
                        GLES30.glUniform3f(uPbrEmissive, 0.16f, 0.12f, 0.01f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        speedBreaker.draw()
                    }
                    RoadHazardKind.OIL_SLICK -> {
                        setMaterial(useTint = true, metalness = 0.25f, roughness = 0.06f, clearcoat = 1.0f, ccRough = 0.04f, env = 0.92f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, 0.16f, 0.08f, 0.26f)
                        GLES30.glUniform3f(uPbrEmissive, 0.16f, 0.06f, 0.28f)
                        GlMath.scale(modelMat, 1.35f, 1f, 1.45f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        flatRoadDecal.draw()
                    }
                    RoadHazardKind.WATER_PUDDLE -> {
                        setMaterial(useTint = true, metalness = 0.12f, roughness = 0.05f, clearcoat = 1.0f, ccRough = 0.04f, env = 0.98f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, 0.18f, 0.52f, 0.85f)
                        GLES30.glUniform3f(uPbrEmissive, 0.06f, 0.22f, 0.42f)
                        GlMath.scale(modelMat, 1.45f, 1f, 1.55f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        flatRoadDecal.draw()
                    }
                    RoadHazardKind.POTHOLE -> {
                        setMaterial(useTint = true, metalness = 0.0f, roughness = 0.98f, clearcoat = 0f, ccRough = 1f, env = 0f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, 0.06f, 0.06f, 0.08f)
                        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
                        GlMath.scale(modelMat, 0.85f, 1f, 0.85f)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        flatRoadDecal.draw()
                    }
                    RoadHazardKind.CATTLE, RoadHazardKind.DOG_PACK, RoadHazardKind.PEDESTRIAN -> {
                        setMaterial(useTint = false, metalness = 0.05f, roughness = 0.68f, clearcoat = 0.15f, ccRough = 0.5f, env = 0.1f, useTex = false)
                        GLES30.glUniform3f(uPbrEmissive, 0.24f, 0.12f, 0.02f)
                        val bob = kotlin.math.abs(sin(elapsedSec * 9f + hz.id)) * 0.10f
                        GlMath.translate(modelMat, 0f, bob, 0f)
                        if (hz.vx > 0f) GlMath.rotateY(modelMat, -1.57f) else GlMath.rotateY(modelMat, 1.57f)
                        val s = if (hz.kind == RoadHazardKind.CATTLE) 1.38f else if (hz.kind == RoadHazardKind.DOG_PACK) 0.78f else 0.96f
                        GlMath.scale(modelMat, s, s, s)
                        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                        crossingProp.draw()
                    }
                    RoadHazardKind.TRAFFIC_SIGNAL -> Unit
                }
            }
            GLES30.glUniform1f(uPbrUseTint, 0f)
            GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
        }

        // 6) Traffic Sculpted 3D Highway Vehicles (Sports, Muscle, Sedan, Taxi, SUV, Pickup, Van, Heavy Box Truck)
        val blinkOn = state.signalTrap.signalBlinkOn
        val traffic = state.traffic
        for (i in traffic.indices) {
            val car = traffic[i]
            if (car.branch != RouteBranch.MAIN && car.branch != state.activeBranch) continue
            val dz = car.z - state.playerZ
            if (dz < -14f || dz > 225f) continue
            val anim = getCarAnim(car.id, car.x, car.speed)
            val isWrecked = car.aiState == PettyAiState.WRECKED
            val wx = sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH + (if (isWrecked) anim.spinOffsetX else 0f)
            val wy = sampleRoadY(dz)
            val yaw = computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, car.oncoming, isWrecked, anim.spinAngle)
            val isPetty = car.aiState == PettyAiState.SPEED_MATCH_BLOCK
            val engFlashOn = anim.engagementFlashTimer > 0f && ((anim.engagementFlashTimer * 24f).toInt() % 2 == 0)
            val isBraking = anim.brakeFlashTimer > 0f || engFlashOn || (isPetty && ((elapsedSec * 7f).toInt() % 2 == 0))
            val leftSig = car.blinkerDir == SignalDirection.LEFT && blinkOn
            val rightSig = car.blinkerDir == SignalDirection.RIGHT && blinkOn
            val pettyHazard = isPetty && blinkOn
            val tDamage = if (isWrecked) 1f else (1f - car.stability).coerceIn(0f, 1f)
            val mesh = meshForKind(car.kind)
            drawSculptedVehicle(
                mesh = mesh,
                x = wx, y = wy, z = -dz, yaw = yaw, roll = anim.bodyRoll, pitch = 0f, squat = 0f, wheelRot = anim.wheelRot,
                r = car.color.red, g = car.color.green, b = car.color.blue,
                isBraking = isBraking,
                signalLeft = leftSig || pettyHazard,
                signalRight = rightSig || pettyHazard,
                headlightsOn = car.oncoming || engFlashOn || biomeIsNight || biomeIsWet,
                damage = tDamage
            )
            if (car.kind == TrafficKind.TAXI) {
                drawTaxiMedallion(wx, wy, -dz, yaw, anim.bodyRoll, isLit = !isWrecked)
            }
            // Subtle glowing amber/red indicator arrow hovering above active Petty Blocker roof
            if (isPetty) {
                val arrowH = when (car.kind) {
                    TrafficKind.HEAVY_TRUCK -> 3.02f
                    TrafficKind.VAN -> 2.38f
                    TrafficKind.SUV, TrafficKind.PICKUP -> 2.10f
                    else -> 1.86f
                }
                val bobY = wy + arrowH + sin(elapsedSec * 9.5f) * 0.14f
                val pulse = 0.5f + 0.5f * sin(elapsedSec * 12f)
                GlMath.identity(modelMat)
                GlMath.translate(modelMat, wx, bobY, -dz)
                GlMath.rotateY(modelMat, elapsedSec * 2.2f)
                setMaterial(useTint = false, metalness = 0.1f, roughness = 0.25f, clearcoat = 0.6f, ccRough = 0.2f, env = 0.2f, useTex = false)
                GLES30.glUniform3f(uPbrEmissive, 2.8f + pulse * 1.4f, 0.72f - pulse * 0.38f, 0.10f)
                GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                blockerArrow.draw()
                GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
            }
        }

        // 6b) 3D Police Interceptor Vehicles (Black-and-White two-tone, push bumper, alternating Red/Blue roof lightbar)
        val cops = state.policeUnits
        val lightbarRedPhase = ((elapsedSec * 11f).toInt() % 2 == 0)
        for (i in cops.indices) {
            val cop = cops[i]
            val dz = cop.z - state.playerZ
            if (dz < -16f || dz > 225f) continue
            val anim = getCarAnim(cop.id, cop.x, cop.speed)
            val isWrecked = cop.state == PolicePursuitState.WRECKED
            val wx = sampleRoadX(dz) + cop.x * GameConstants.ROAD_HALF_WIDTH
            val wy = sampleRoadY(dz)
            val yaw = computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, false, isWrecked, anim.spinAngle)
            val copDmg = if (isWrecked) 1f else (1f - (cop.hp / cop.maxHp.coerceAtLeast(1f))).coerceIn(0f, 1f)
            drawPoliceInterceptor(
                x = wx,
                y = wy,
                z = -dz,
                yaw = yaw,
                roll = anim.bodyRoll,
                wheelRot = anim.wheelRot,
                isBraking = cop.state == PolicePursuitState.FLANK_AND_BOX,
                redHot = lightbarRedPhase && !isWrecked,
                blueHot = !lightbarRedPhase && !isWrecked,
                damage = copDmg
            )
        }

        // 6c) Independent 3D Racing Rivals (unique vintage-motorsport colors & sculpted silhouettes!)
        val rivalsMain = state.rivals
        for (i in rivalsMain.indices) {
            val r = rivalsMain[i]
            if (r.isCop) continue
            if (r.branch != RouteBranch.MAIN && r.branch != state.activeBranch) continue
            val dz = r.z - state.playerZ
            if (dz < -16f || dz > 225f) continue
            val anim = getCarAnim(r.id, r.x, r.speed)
            val wx = sampleRoadX(dz) + r.x * GameConstants.ROAD_HALF_WIDTH
            val wy = sampleRoadY(dz)
            val yaw = computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, false, r.wrecked, anim.spinAngle)
            val rMesh = when (r.id % 3) {
                0 -> meshForKind(TrafficKind.SEDAN)
                1 -> meshForKind(TrafficKind.SPORTS)
                else -> meshForKind(TrafficKind.MUSCLE)
            }
            val rDmg = if (r.wrecked) 1f else (1f - (r.hp.toFloat() / r.maxHp.coerceAtLeast(1).toFloat())).coerceIn(0f, 1f)
            drawSculptedVehicle(
                mesh = rMesh,
                x = wx,
                y = wy,
                z = -dz,
                yaw = yaw,
                roll = anim.bodyRoll,
                pitch = 0f,
                squat = 0f,
                wheelRot = anim.wheelRot,
                r = r.bikeColor.red,
                g = r.bikeColor.green,
                b = r.bikeColor.blue,
                isBraking = false,
                signalLeft = false,
                signalRight = false,
                headlightsOn = biomeIsNight || biomeIsWet,
                damage = rDmg
            )
        }

        // 7) Player's ACTUAL Equipped 3D Car (mesh, clearcoat paint, GT wing, Police/Taxi livery, brake/signal lights & Nitro flames!)
        val playerBike: RashBikeSpec = RashCatalog.bikeById(state.playerBikeId)
        val playerMesh = meshForKind(playerBike.carKind)
        val pBlink = state.signalTrap.signalBlinkOn
        val hpFrac = (state.playerHp.toFloat() / state.playerMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        val tailFlickerOff = hpFrac < GameConstants.DAMAGE_SMOKE_HEAVY_PCT && ((frameCounter / 4) % 5 == 0)
        val playerYaw = if (state.wreckSlowMo) {
            Math.toRadians(state.crashSpin.toDouble()).toFloat()
        } else {
            sampleRoadYaw(0f) * 0.22f + state.playerYawDeg * DEG_TO_RAD
        }
        val pxWorld = state.playerX * GameConstants.ROAD_HALF_WIDTH
        val pCarY = playerSquat + state.playerY
        val pBraking = state.isBraking && !tailFlickerOff
        val pSigL = state.signalTrap.activeSignal == SignalDirection.LEFT && pBlink
        val pSigR = state.signalTrap.activeSignal == SignalDirection.RIGHT && pBlink
        val pLights = state.isNitroActive || biomeIsNight || biomeIsWet
        val hidePlayerBody = state.cameraView == RashCameraView.HOOD || state.cameraView == RashCameraView.HELMET
        val pDmg = if (state.wreckSlowMo) 1f else (1f - hpFrac).coerceIn(0f, 1f)
        if (!hidePlayerBody) {
            if (playerBike.isPoliceLivery) {
                drawPoliceInterceptor(
                    x = pxWorld,
                    y = pCarY,
                    z = 0f,
                    yaw = playerYaw,
                    roll = playerRoll,
                    wheelRot = playerWheelRot,
                    isBraking = pBraking,
                    redHot = lightbarRedPhase && !state.wreckSlowMo,
                    blueHot = !lightbarRedPhase && !state.wreckSlowMo,
                    pitch = playerPitch,
                    damage = pDmg
                )
            } else {
                drawSculptedVehicle(
                    mesh = playerMesh,
                    x = pxWorld,
                    y = pCarY,
                    z = 0f,
                    yaw = playerYaw,
                    roll = playerRoll,
                    pitch = playerPitch,
                    squat = 0f,
                    wheelRot = playerWheelRot,
                    r = playerBike.primaryColor.red,
                    g = playerBike.primaryColor.green,
                    b = playerBike.primaryColor.blue,
                    isBraking = pBraking,
                    signalLeft = pSigL,
                    signalRight = pSigR,
                    headlightsOn = pLights,
                    damage = pDmg
                )
                if (playerBike.isTaxiLivery) {
                    drawTaxiMedallion(pxWorld, pCarY, 0f, playerYaw, playerRoll, isLit = !state.wreckSlowMo)
                }
                if (playerBike.hasWing) {
                    buildSedanModelMatrix(pxWorld, pCarY, 0f, playerYaw, playerRoll, playerPitch)
                    GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                    setMaterial(useTint = false, metalness = 0.25f, roughness = 0.26f, clearcoat = 0.85f, ccRough = 0.14f, env = 0.45f, useTex = false)
                    gtWing.draw()
                }
            }
            // Twin glowing blue 3D exhaust flames behind player tailpipes when Nitro is active
            if (state.isNitroActive && !state.wreckSlowMo) {
                val flamePulse = 0.88f + 0.28f * sin(elapsedSec * 42f)
                setMaterial(useTint = false, metalness = 0f, roughness = 0.2f, clearcoat = 0f, ccRough = 0.5f, env = 0f, useTex = false)
                GLES30.glUniform3f(uPbrEmissive, 0.25f, 1.45f * flamePulse, 3.2f * flamePulse)
                drawExhaustFlameAt(pxWorld, pCarY, playerYaw, -0.56f, flamePulse)
                drawExhaustFlameAt(pxWorld, pCarY, playerYaw, 0.56f, flamePulse)
                GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
            }
        }

        // 8) Sculpted 3D Shattering Car Spare Parts (tires, hoods, doors, bumpers, glass shards & scrap)
        GLES30.glUniform1f(uPbrDamage, 0f)
        if (activeDebrisCount > 0) {
            for (d in debrisPool) {
                if (!d.active) continue
                GlMath.identity(modelMat)
                GlMath.translate(modelMat, d.x, d.y, d.z)
                GlMath.rotateX(modelMat, d.rx)
                GlMath.rotateY(modelMat, d.ry)
                GlMath.rotateZ(modelMat, d.rz)
                GlMath.scale(modelMat, d.scale, d.scale, d.scale)
                GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                when (d.partKind) {
                    PART_TIRE -> {
                        setMaterial(useTint = false, metalness = 0.25f, roughness = 0.65f, clearcoat = 0.15f, ccRough = 0.45f, env = 0.22f, useTex = false)
                        spareTire.draw()
                    }
                    PART_GLASS -> {
                        setMaterial(useTint = false, metalness = 0.15f, roughness = 0.08f, clearcoat = 1.0f, ccRough = 0.06f, env = 0.85f, useTex = false)
                        GLES30.glUniform3f(uPbrEmissive, 0.22f, 0.30f, 0.38f)
                        spareGlass.draw()
                        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
                    }
                    PART_HOOD -> {
                        setMaterial(useTint = true, metalness = 0.42f, roughness = 0.30f, clearcoat = 0.85f, ccRough = 0.18f, env = 0.45f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, d.r, d.g, d.b)
                        spareHood.draw()
                    }
                    PART_DOOR -> {
                        setMaterial(useTint = true, metalness = 0.40f, roughness = 0.32f, clearcoat = 0.82f, ccRough = 0.20f, env = 0.42f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, d.r, d.g, d.b)
                        spareDoor.draw()
                    }
                    PART_BUMPER -> {
                        setMaterial(useTint = true, metalness = 0.72f, roughness = 0.26f, clearcoat = 0.65f, ccRough = 0.22f, env = 0.55f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, d.r, d.g, d.b)
                        spareBumper.draw()
                    }
                    else -> {
                        setMaterial(useTint = true, metalness = 0.38f, roughness = 0.46f, clearcoat = 0.45f, ccRough = 0.28f, env = 0.28f, useTex = false)
                        GLES30.glUniform3f(uPbrTint, d.r, d.g, d.b)
                        debrisChunk.draw()
                    }
                }
            }
        }
    }

    private fun drawGantryShadowAt(gd: Float) {
        GlMath.identity(modelMat)
        GlMath.translate(modelMat, sampleRoadX(gd), sampleRoadY(gd), -gd)
        GlMath.rotateY(modelMat, sampleRoadYaw(gd))
        GlMath.multiply(mvpMat, lightVPMat, modelMat)
        GLES30.glUniformMatrix4fv(uDepthLightMVP, 1, false, mvpMat, 0)
        gantry.draw()
    }

    private fun drawExitGantryAt(gd: Float) {
        val gx = sampleRoadX(gd)
        val gy = sampleRoadY(gd)
        val gyaw = sampleRoadYaw(gd)
        GlMath.identity(modelMat)
        GlMath.translate(modelMat, gx, gy, -gd)
        GlMath.rotateY(modelMat, gyaw)
        setMaterial(useTint = false, metalness = 0.55f, roughness = 0.42f, clearcoat = 0.1f, ccRough = 0.5f, env = 0.35f, useTex = false)
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
        gantry.draw()

        setMaterial(useTint = false, metalness = 0f, roughness = 0.5f, clearcoat = 0.15f, ccRough = 0.4f, env = 0.10f, useTex = true)
        GLES30.glUniform3f(uPbrEmissive, 0.06f, 0.16f, 0.09f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, exitSignTex)
        exitPanel.draw()
        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
    }

    private fun drawExhaustFlameAt(pxWorld: Float, playerSquat: Float, playerYaw: Float, exSide: Float, flamePulse: Float) {
        buildSedanModelMatrix(pxWorld, playerSquat, 0f, playerYaw, playerRoll, playerPitch)
        GlMath.translate(modelMat, exSide, 0.28f, 2.24f)
        GlMath.scale(modelMat, 1.0f, 1.0f, flamePulse)
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
        exhaustFlame.draw()
    }

    private fun buildSedanModelMatrix(x: Float, y: Float, z: Float, yaw: Float, roll: Float, pitch: Float) {
        GlMath.identity(modelMat)
        GlMath.translate(modelMat, x, y, z)
        GlMath.rotateY(modelMat, yaw)
        GlMath.rotateX(modelMat, pitch)
        GlMath.rotateZ(modelMat, roll)
    }

    private fun meshForKind(kind: TrafficKind): SedanMeshSet = when (kind) {
        TrafficKind.SPORTS -> sportsCoupe
        TrafficKind.MUSCLE -> muscleCar
        TrafficKind.SUV -> suvVehicle
        TrafficKind.PICKUP -> pickupTruck
        TrafficKind.VAN -> cargoVan
        TrafficKind.HEAVY_TRUCK -> boxTruck
        else -> sedan
    }

    private fun drawSculptedSedan(
        x: Float, y: Float, z: Float, yaw: Float, roll: Float, pitch: Float, squat: Float, wheelRot: Float,
        r: Float, g: Float, b: Float,
        isBraking: Boolean, signalLeft: Boolean, signalRight: Boolean, headlightsOn: Boolean,
        drawTwoToneRoof: Boolean = true,
        damage: Float = 0f
    ) {
        drawSculptedVehicle(
            mesh = sedan,
            x = x, y = y, z = z, yaw = yaw, roll = roll, pitch = pitch, squat = squat, wheelRot = wheelRot,
            r = r, g = g, b = b,
            isBraking = isBraking, signalLeft = signalLeft, signalRight = signalRight, headlightsOn = headlightsOn,
            drawTwoToneRoof = drawTwoToneRoof,
            damage = damage
        )
    }

    private fun drawSculptedVehicle(
        mesh: SedanMeshSet,
        x: Float, y: Float, z: Float, yaw: Float, roll: Float, pitch: Float, squat: Float, wheelRot: Float,
        r: Float, g: Float, b: Float,
        isBraking: Boolean, signalLeft: Boolean, signalRight: Boolean, headlightsOn: Boolean,
        drawTwoToneRoof: Boolean = true,
        damage: Float = 0f
    ) {
        val d = damage.coerceIn(0f, 1f)
        // Gradual blown-strut sag, engine shudder, nose droop & chassis crunch across 0 -> 1 damage
        val strutList = if (d > 0.18f) ((d - 0.18f) * 0.085f) else 0f
        val engineShudder = if (d > 0.48f && d < 0.98f) sin(elapsedSec * 48f + x * 3f) * 0.012f * d else 0f
        val noseDroop = if (d > 0.30f) -(d - 0.30f) * 0.055f else 0f
        val crushDrop = -d * 0.045f
        buildSedanModelMatrix(x, y + squat + crushDrop + engineShudder, z, yaw, roll + strutList, pitch + noseDroop)
        if (d > 0.16f) {
            // Subtle progressive hood/roof crumple deformation
            val sY = 1f - d * 0.11f
            val sZ = 1f - d * 0.08f
            GlMath.scale(modelMat, 1f + d * 0.025f, sY, sZ)
        }
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
        GLES30.glUniform1f(uPbrAlpha, 1f)
        GLES30.glUniform1f(uPbrDamage, d)

        // Glossy metallic automotive lacquer paint with crisp clearcoat horizon reflections
        setMaterial(useTint = true, metalness = 0.24f, roughness = 0.22f, clearcoat = 0.90f, ccRough = 0.09f, env = 0.48f, useTex = false)
        GLES30.glUniform3f(uPbrTint, r, g, b)
        mesh.bodyPaint.draw()

        // Signature two-tone ivory-cream overhanging roof cap (useTint = false so cream stays crisp!)
        if (mesh.roofPaint != null) {
            if (drawTwoToneRoof) {
                setMaterial(useTint = false, metalness = 0.10f, roughness = 0.28f, clearcoat = 0.65f, ccRough = 0.16f, env = 0.32f, useTex = false)
            } else {
                // Keep police interceptor roof matched to crisp cruiser white metallic body
                setMaterial(useTint = true, metalness = 0.24f, roughness = 0.22f, clearcoat = 0.90f, ccRough = 0.09f, env = 0.48f, useTex = false)
                GLES30.glUniform3f(uPbrTint, r, g, b)
            }
            mesh.roofPaint.draw()
        }

        // Opaque warm cognac-brown miniature cabin interior (seats, headrests, dash, dark floor tub)
        if (mesh.interior != null) {
            setMaterial(useTint = false, metalness = 0.0f, roughness = 0.84f, clearcoat = 0.0f, ccRough = 0.8f, env = 0.04f, useTex = false)
            mesh.interior.draw()
        }

        // Mirror-sharp chrome bumpers, stalks, wing mirrors, grille, overriders & trim
        setMaterial(useTint = false, metalness = 0.84f, roughness = 0.16f, clearcoat = 0.55f, ccRough = 0.10f, env = 0.72f, useTex = false)
        mesh.trim.draw()

        // Real UV-mapped black California license plate ("CAL 009")
        if (mesh.plateQuad != null && plateTex != 0) {
            setMaterial(useTint = false, metalness = 0.08f, roughness = 0.46f, clearcoat = 0.20f, ccRough = 0.32f, env = 0.12f, useTex = true)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, plateTex)
            mesh.plateQuad.draw()
            GLES30.glUniform1f(uPbrUseTex, 0f)
        }

        // Progressive electrical flicker on damaged headlights & taillights!
        val lightDead = d >= 0.96f
        val lightFlicker = d > 0.56f && (((frameCounter / 3) + (x * 7f).toInt()) % 4 == 0)
        val effBrake = isBraking && !lightDead && !lightFlicker
        val effHead = headlightsOn && !lightDead && !lightFlicker
        val headGain = if (effHead) (3.8f * (1f - d * 0.45f)) else (0.70f * (1f - d * 0.8f))

        // High-contrast glowing ruby taillights / brake lights
        val brakeGlow = if (effBrake) 7.4f else if (lightDead) 0.08f else 0.95f * (1f - d * 0.55f)
        setMaterial(useTint = false, metalness = 0.14f, roughness = 0.12f, clearcoat = 0.85f, ccRough = 0.08f, env = 0.24f, useTex = false)
        GLES30.glUniform3f(uPbrEmissive, brakeGlow, if (effBrake) 0.26f else 0.06f, 0.05f)
        mesh.tailLeft.draw()
        mesh.tailRight.draw()

        // Recessed Amber Turn Signal Lenses (top stacked rear corners + front amber markers)
        val sigPulse = 6.2f + 1.45f * sin(elapsedSec * 18f)
        GLES30.glUniform3f(uPbrEmissive, if (signalLeft && !lightDead) sigPulse else 0.20f, if (signalLeft && !lightDead) sigPulse * 0.48f else 0.11f, 0.02f)
        mesh.signalLeft.draw()
        GLES30.glUniform3f(uPbrEmissive, if (signalRight && !lightDead) sigPulse else 0.20f, if (signalRight && !lightDead) sigPulse * 0.48f else 0.11f, 0.02f)
        mesh.signalRight.draw()

        // Dual Front Headlights
        GLES30.glUniform3f(uPbrEmissive, headGain, headGain * 0.89f, headGain * 0.66f)
        mesh.headlights.draw()
        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)

        // Deep tinted automotive glass with crisp Fresnel sky reflection
        setMaterial(useTint = false, metalness = 0.14f, roughness = (0.08f + d * 0.55f), clearcoat = (0.82f * (1f - d * 0.7f)), ccRough = 0.06f, env = (0.52f * (1f - d * 0.65f)), useTex = false)
        if (mesh.interior != null) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            GLES30.glUniform1f(uPbrAlpha, 0.68f)
            mesh.glass.draw()
            GLES30.glUniform1f(uPbrAlpha, 1f)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        } else {
            mesh.glass.draw()
        }

        // 4 Rotating 3D Wheels (progressive bent camber / collapsed suspension when badly damaged!)
        setMaterial(useTint = false, metalness = 0.22f, roughness = 0.56f, clearcoat = 0f, ccRough = 0.6f, env = 0.18f, useTex = false)
        val wx = mesh.wheelTrackX
        val wy = mesh.wheelRadius
        val wheelCamber = if (d > 0.35f) (d - 0.35f) * 0.38f else 0f
        drawWheelPair(mesh, wx, wy, mesh.frontAxleZ, wheelRot, wheelCamber)
        if (mesh === boxTruck) {
            drawWheelPair(mesh, wx, wy, mesh.rearAxleZ - 1.12f, wheelRot, wheelCamber * 0.5f)
        }
        drawWheelPair(mesh, wx, wy, mesh.rearAxleZ, wheelRot, -wheelCamber * 0.45f)
        // Always reset damage uniform immediately after drawing vehicle!
        GLES30.glUniform1f(uPbrDamage, 0f)
    }

    private fun drawWheelPair(mesh: SedanMeshSet, wx: Float, wy: Float, wz: Float, wheelRot: Float, camberRad: Float = 0f) {
        GlMath.copy(modelMat, subMat)
        GlMath.translate(subMat, -wx, wy, wz)
        if (abs(camberRad) > 0.005f) GlMath.rotateZ(subMat, camberRad)
        GlMath.rotateX(subMat, wheelRot)
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, subMat, 0)
        mesh.wheel.draw()

        GlMath.copy(modelMat, subMat)
        GlMath.translate(subMat, wx, wy, wz)
        if (abs(camberRad) > 0.005f) GlMath.rotateZ(subMat, -camberRad)
        GlMath.rotateX(subMat, wheelRot)
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, subMat, 0)
        mesh.wheel.draw()
    }

    private fun drawTaxiMedallion(x: Float, y: Float, z: Float, yaw: Float, roll: Float, isLit: Boolean) {
        buildSedanModelMatrix(x, y, z, yaw, roll, 0f)
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
        setMaterial(useTint = false, metalness = 0.2f, roughness = 0.38f, clearcoat = 0.4f, ccRough = 0.25f, env = 0.25f, useTex = false)
        taxiKit.roofBase.draw()
        taxiKit.checkerAccent.draw()
        if (isLit) {
            GLES30.glUniform3f(uPbrEmissive, 1.55f, 1.25f, 0.24f)
        } else {
            GLES30.glUniform3f(uPbrEmissive, 0.12f, 0.10f, 0.04f)
        }
        taxiKit.roofBeacon.draw()
        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
    }

    private fun drawPoliceInterceptor(
        x: Float, y: Float, z: Float, yaw: Float, roll: Float, wheelRot: Float,
        isBraking: Boolean, redHot: Boolean, blueHot: Boolean, pitch: Float = 0f,
        damage: Float = 0f
    ) {
        val d = damage.coerceIn(0f, 1f)
        // White police body shell + wheels + glass + tail/headlights (solid white roof)
        drawSculptedSedan(
            x = x, y = y, z = z, yaw = yaw, roll = roll, pitch = pitch, squat = 0f, wheelRot = wheelRot,
            r = 0.95f, g = 0.96f, b = 0.98f,
            isBraking = isBraking, signalLeft = false, signalRight = false, headlightsOn = true,
            drawTwoToneRoof = false,
            damage = d
        )
        // Re-apply base cruiser transform matching gradual damage deformation
        val strutList = if (d > 0.18f) ((d - 0.18f) * 0.085f) else 0f
        val noseDroop = if (d > 0.30f) -(d - 0.30f) * 0.055f else 0f
        val crushDrop = -d * 0.045f
        buildSedanModelMatrix(x, y + crushDrop, z, yaw, roll + strutList, pitch + noseDroop)
        if (d > 0.16f) GlMath.scale(modelMat, 1f + d * 0.025f, 1f - d * 0.11f, 1f - d * 0.08f)
        GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
        GLES30.glUniform1f(uPbrDamage, d)

        setMaterial(useTint = false, metalness = 0.18f, roughness = 0.22f, clearcoat = 0.92f, ccRough = 0.08f, env = 0.52f, useTex = false)
        policeKit.darkLivery.draw()

        setMaterial(useTint = false, metalness = 0.55f, roughness = 0.40f, clearcoat = 0.2f, ccRough = 0.4f, env = 0.28f, useTex = false)
        policeKit.pushBumper.draw()
        policeKit.lightbarBase.draw()

        // Alternating bright emissive Red/Blue roof lightbar lenses (sputters when badly wrecked!)
        val barOn = d < 0.94f
        setMaterial(useTint = false, metalness = 0.1f, roughness = 0.12f, clearcoat = 0.9f, ccRough = 0.08f, env = 0.25f, useTex = false)
        GLES30.glUniform3f(uPbrEmissive, if (redHot && barOn) 5.8f else 0.32f, 0.06f, 0.08f)
        policeKit.lightbarRed.draw()
        GLES30.glUniform3f(uPbrEmissive, 0.06f, if (blueHot && barOn) 1.85f else 0.14f, if (blueHot && barOn) 6.4f else 0.36f)
        policeKit.lightbarBlue.draw()
        GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
        GLES30.glUniform1f(uPbrDamage, 0f)
    }

    private fun setMaterial(
        useTint: Boolean, metalness: Float, roughness: Float,
        clearcoat: Float, ccRough: Float, env: Float, useTex: Boolean,
        ambientBoost: Float = 1.0f
    ) {
        GLES30.glUniform1f(uPbrUseTint, if (useTint) 1f else 0f)
        GLES30.glUniform1f(uPbrMetalness, metalness)
        GLES30.glUniform1f(uPbrRoughness, roughness)
        GLES30.glUniform1f(uPbrClearcoat, clearcoat)
        GLES30.glUniform1f(uPbrClearcoatRough, ccRough)
        GLES30.glUniform1f(uPbrEnvStrength, env)
        GLES30.glUniform1f(uPbrUseTex, if (useTex) 1f else 0f)
        GLES30.glUniform1f(uPbrAmbientBoost, ambientBoost)
    }

    private fun renderEffectsAndParticles(state: RashUiState) {
        GLES30.glUseProgram(spriteProg)
        GLES30.glUniform1i(uSpriteTex, 0)
        GLES30.glUniform1f(uSpriteUseTex, 1f)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)

        // 1) Soft tight ambient-occlusion contact shadows under cars (subtle so directional blue cast shadows stay razor sharp!)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, contactShadowTex)
        GLES30.glBindVertexArray(unitQuadVao)
        GLES30.glUniform4f(uSpriteColor, 0.14f, 0.22f, 0.34f, 0.38f)

        val pBikeShadow = RashCatalog.bikeById(state.playerBikeId)
        val pMeshShadow = meshForKind(pBikeShadow.carKind)
        val shadowScale = (0.80f * (1f + state.playerY * 0.18f)).coerceAtMost(1.48f)
        val playerShadowAlpha = (0.38f / (1f + state.playerY * 0.42f)).coerceIn(0.11f, 0.38f)
        GLES30.glUniform4f(uSpriteColor, 0.14f, 0.22f, 0.34f, playerShadowAlpha)
        drawContactShadow(
            state.playerX * GameConstants.ROAD_HALF_WIDTH,
            0.02f,
            0f,
            if (state.wreckSlowMo) Math.toRadians(state.crashSpin.toDouble()).toFloat()
            else sampleRoadYaw(0f) * 0.22f + state.playerYawDeg * DEG_TO_RAD,
            pMeshShadow.shadowW * shadowScale,
            pMeshShadow.shadowL * shadowScale
        )
        GLES30.glUniform4f(uSpriteColor, 0.14f, 0.22f, 0.34f, 0.38f)
        for (i in state.traffic.indices) {
            val car = state.traffic[i]
            val dz = car.z - state.playerZ
            if (dz < -14f || dz > 140f) continue
            val anim = getCarAnim(car.id, car.x, car.speed)
            val isWrecked = car.aiState == PettyAiState.WRECKED
            val mesh = meshForKind(car.kind)
            drawContactShadow(
                sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH + (if (isWrecked) anim.spinOffsetX else 0f),
                sampleRoadY(dz) + 0.02f,
                -dz,
                computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, car.oncoming, isWrecked, anim.spinAngle),
                mesh.shadowW * 0.80f,
                mesh.shadowL * 0.80f
            )
        }
        for (i in state.rivals.indices) {
            val r = state.rivals[i]
            if (r.isCop) continue
            val dz = r.z - state.playerZ
            if (dz < -16f || dz > 140f) continue
            val anim = getCarAnim(r.id, r.x, r.speed)
            val rMesh = when (r.id % 3) {
                0 -> meshForKind(TrafficKind.SEDAN)
                1 -> meshForKind(TrafficKind.SPORTS)
                else -> meshForKind(TrafficKind.MUSCLE)
            }
            drawContactShadow(
                sampleRoadX(dz) + r.x * GameConstants.ROAD_HALF_WIDTH,
                sampleRoadY(dz) + 0.02f,
                -dz,
                computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, false, r.wrecked, anim.spinAngle),
                rMesh.shadowW * 0.80f,
                rMesh.shadowL * 0.80f
            )
        }
        for (i in state.policeUnits.indices) {
            val cop = state.policeUnits[i]
            val dz = cop.z - state.playerZ
            if (dz < -16f || dz > 140f) continue
            val anim = getCarAnim(cop.id, cop.x, cop.speed)
            val isWrecked = cop.state == PolicePursuitState.WRECKED
            drawContactShadow(
                sampleRoadX(dz) + cop.x * GameConstants.ROAD_HALF_WIDTH,
                sampleRoadY(dz) + 0.02f,
                -dz,
                computeTrafficCarYawRad(sampleRoadYaw(dz), anim.steerYaw, false, isWrecked, anim.spinAngle),
                sedan.shadowW * 0.80f,
                sedan.shadowL * 0.80f
            )
        }

        // Skip tree ground-shadow blobs on City Neon & Salt Speedway where there are no trees
        if (activeArchetype != TerrainArchetype.CITY_NEON && activeArchetype != TerrainArchetype.SALT_SPEEDWAY) {
            GLES30.glUniform4f(uSpriteColor, 0.24f, 0.34f, 0.28f, 0.30f)
            val treeSpacing = 12f
            val firstTreeIdx = ((state.playerZ - 8f) / treeSpacing).toInt()
            for (k in 0..10) {
                val treeIdx = firstTreeIdx + k
                val dz = treeIdx * treeSpacing - state.playerZ
                if (dz < -8f || dz > 118f) continue
                val rx = sampleRoadX(dz)
                val ry = sampleRoadY(dz)
                for (side in -1..1 step 2) {
                    val baseHash = ((treeIdx * 73856093) xor (side * 19349663)) and 0x7FFFFFFF
                    val lh = baseHash and 0xFFFF
                    if ((lh % 100) >= biomeTreeDensityKeep) continue
                    val lateral = GameConstants.BARRIER_CENTER_OFFSET + 4.8f + (lh % 90) * 0.10f
                    val tz = dz + ((lh % 17) - 8) * 0.45f
                    if (tz < -8f || tz > 118f) continue
                    val scale = (0.78f + (lh % 55) * 0.011f) * biomeTreeScaleMult
                    val treeY = ry + (lateral - GameConstants.ROAD_HALF_WIDTH) * 0.085f + 0.05f
                    drawTreeShadow(rx + side * lateral + 0.65f, treeY, -tz + 0.65f, 3.8f * scale)
                }
            }
        }

        // 2) Warm Asphalt Spill Glows under blinking signals, brake lights, Nitro flames, Nitro Pickups & Police Lightbars
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex)
        val pBlink = state.signalTrap.signalBlinkOn
        val px = state.playerX * GameConstants.ROAD_HALF_WIDTH
        if (state.signalTrap.activeSignal == SignalDirection.LEFT && pBlink) {
            drawAsphaltGlowOval(px - 0.96f, 0.03f, 1.95f, 2.1f, 3.8f, 1.0f, 0.62f, 0.12f, 0.54f)
        }
        if (state.signalTrap.activeSignal == SignalDirection.RIGHT && pBlink) {
            drawAsphaltGlowOval(px + 0.96f, 0.03f, 1.95f, 2.1f, 3.8f, 1.0f, 0.62f, 0.12f, 0.54f)
        }
        if (state.isBraking) {
            drawAsphaltGlowOval(px - 0.56f, 0.03f, 2.55f, 1.65f, 4.6f, 1.0f, 0.14f, 0.10f, 0.52f)
            drawAsphaltGlowOval(px + 0.56f, 0.03f, 2.55f, 1.65f, 4.6f, 1.0f, 0.14f, 0.10f, 0.52f)
        }
        if (state.isNitroActive && !state.wreckSlowMo) {
            val nPulse = 0.75f + 0.25f * sin(elapsedSec * 36f)
            drawAsphaltGlowOval(px, 0.03f, 2.85f, 3.2f, 6.2f, 0.12f, 0.78f * nPulse, 1.0f * nPulse, 0.64f)
        }
        for (i in state.nitroPickups.indices) {
            val pk = state.nitroPickups[i]
            if (pk.collected) continue
            val dz = pk.z - state.playerZ
            if (dz < -8f || dz > 140f) continue
            val cx = sampleRoadX(dz) + pk.x * GameConstants.ROAD_HALF_WIDTH
            val cy = sampleRoadY(dz) + 0.03f
            when (pk.kind) {
                PickupKind.NITRO -> drawAsphaltGlow(cx, cy, -dz, 2.8f, 0.14f, 0.86f, 1.0f, 0.50f)
                PickupKind.HEALTH -> drawAsphaltGlow(cx, cy, -dz, 3.0f, 0.14f, 0.96f, 0.44f, 0.58f)
                PickupKind.LOSE_POLICE -> drawAsphaltGlow(cx, cy, -dz, 3.2f, 1.0f, 0.82f, 0.18f, 0.62f)
            }
        }
        val hzGlowPulse = 0.65f + 0.35f * sin(elapsedSec * 9.5f)
        for (i in state.hazards.indices) {
            val hz = state.hazards[i]
            if (hz.triggered) continue
            if (hz.branch != RouteBranch.MAIN && state.activeBranch != RouteBranch.MAIN && hz.branch != state.activeBranch) continue
            val dz = hz.z - state.playerZ
            if (dz < -8f || dz > 145f) continue
            val cx = sampleRoadX(dz) + hz.x * GameConstants.ROAD_HALF_WIDTH
            val cy = sampleRoadY(dz) + 0.03f
            when (hz.kind) {
                RoadHazardKind.STUNT_RAMP -> drawAsphaltGlowOval(cx, cy, -dz, 4.2f, 6.2f, 0.16f, 0.88f * hzGlowPulse, 1.0f * hzGlowPulse, 0.52f)
                RoadHazardKind.BARRICADE, RoadHazardKind.ROADWORK_ZONE -> drawAsphaltGlow(cx, cy, -dz, 4.0f, 1.0f, 0.56f * hzGlowPulse, 0.08f, 0.46f)
                RoadHazardKind.CHICANE_GATE, RoadHazardKind.SPIKE_STRIP -> drawAsphaltGlowOval(cx, cy, -dz, 4.6f, 3.2f, 1.0f, 0.16f, 0.20f, 0.48f * hzGlowPulse)
                RoadHazardKind.OIL_SLICK -> drawAsphaltGlow(cx, cy, -dz, 4.4f, 0.62f, 0.24f, 0.96f, 0.34f)
                RoadHazardKind.WATER_PUDDLE -> drawAsphaltGlow(cx, cy, -dz, 4.8f, 0.18f, 0.64f, 1.0f, 0.34f)
                else -> Unit
            }
        }
        val lightbarRed = ((elapsedSec * 11f).toInt() % 2 == 0)
        for (i in state.policeUnits.indices) {
            val cop = state.policeUnits[i]
            if (cop.state == PolicePursuitState.WRECKED) continue
            val dz = cop.z - state.playerZ
            if (dz < -14f || dz > 150f) continue
            val cx = sampleRoadX(dz) + cop.x * GameConstants.ROAD_HALF_WIDTH
            val cy = sampleRoadY(dz) + 0.04f
            if (lightbarRed) {
                drawAsphaltGlow(cx - 0.6f, cy, -dz, 5.4f, 1.0f, 0.14f, 0.18f, 0.52f)
            } else {
                drawAsphaltGlow(cx + 0.6f, cy, -dz, 5.4f, 0.12f, 0.52f, 1.0f, 0.56f)
            }
        }
        for (i in state.traffic.indices) {
            val car = state.traffic[i]
            val dz = car.z - state.playerZ
            if (dz < -10f || dz > 110f || car.oncoming) continue
            val isPetty = car.aiState == PettyAiState.SPEED_MATCH_BLOCK
            val sigL = (car.blinkerDir == SignalDirection.LEFT || isPetty) && pBlink
            val sigR = (car.blinkerDir == SignalDirection.RIGHT || isPetty) && pBlink
            if (sigL || sigR) {
                val anim = getCarAnim(car.id, car.x, car.speed)
                val cx = sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH + anim.spinOffsetX
                val cy = sampleRoadY(dz) + 0.03f
                if (sigL) drawAsphaltGlow(cx - 0.96f, cy, -dz + 1.95f, 2.0f, 1.0f, 0.62f, 0.12f, 0.44f)
                if (sigR) drawAsphaltGlow(cx + 0.96f, cy, -dz + 1.95f, 2.0f, 1.0f, 0.62f, 0.12f, 0.44f)
            }
        }

        // 3) Strong Additive Bloom Halo Sprites for Brake Lights, Signals, Nitro Exhaust, Pills & Police Lightbars
        GLES30.glBindVertexArray(billboardVao)

        for (i in state.nitroPickups.indices) {
            val pk = state.nitroPickups[i]
            if (pk.collected || pk.kind == PickupKind.NITRO) continue
            val dz = pk.z - state.playerZ
            if (dz < -8f || dz > 150f) continue
            val cx = sampleRoadX(dz) + pk.x * GameConstants.ROAD_HALF_WIDTH
            val cy = sampleRoadY(dz) + 1.05f + sin(elapsedSec * 4.5f + pk.id) * 0.14f
            if (pk.kind == PickupKind.HEALTH) {
                GLES30.glUniform4f(uSpriteColor, 0.18f, 0.98f, 0.46f, 0.78f)
                drawBloomSprite(cx, cy, -dz, 2.15f)
            } else {
                val stCol = if (((elapsedSec * 8f).toInt() % 2) == 0) 1f else 0f
                GLES30.glUniform4f(uSpriteColor, 0.45f + stCol * 0.55f, 0.42f + stCol * 0.45f, 1.0f - stCol * 0.68f, 0.85f)
                drawBloomSprite(cx, cy, -dz, 2.35f)
            }
        }

        drawCarLightBlooms(
            px, playerSquat + state.playerY, 0f,
            isBraking = state.isBraking,
            signalLeft = state.signalTrap.activeSignal == SignalDirection.LEFT && pBlink,
            signalRight = state.signalTrap.activeSignal == SignalDirection.RIGHT && pBlink
        )
        if (state.isNitroActive && !state.wreckSlowMo) {
            val fSize = 1.65f + 0.38f * sin(elapsedSec * 44f)
            GLES30.glUniform4f(uSpriteColor, 0.18f, 0.88f, 1.0f, 0.98f)
            drawBloomSprite(px - 0.56f, playerSquat + state.playerY + 0.30f, 2.38f, fSize)
            drawBloomSprite(px + 0.56f, playerSquat + state.playerY + 0.30f, 2.38f, fSize)
            GLES30.glUniform4f(uSpriteColor, 0.90f, 0.98f, 1.0f, 0.92f)
            drawBloomSprite(px - 0.56f, playerSquat + state.playerY + 0.30f, 2.30f, fSize * 0.52f)
            drawBloomSprite(px + 0.56f, playerSquat + state.playerY + 0.30f, 2.30f, fSize * 0.52f)
        }
        // Aerodynamic slipstream wind streaks at high speeds or under Nitro
        if ((state.playerSpeed > 82f || state.isNitroActive) && !state.wreckSlowMo) {
            GLES30.glBindVertexArray(unitQuadVao)
            val ribbonLen = if (state.isNitroActive) 11.4f else 6.8f
            val sAlpha = if (state.isNitroActive) 0.62f else ((state.playerSpeed - 82f) / 72f * 0.42f).coerceIn(0f, 0.44f)
            val rC = if (state.isNitroActive) 0.24f else 0.88f
            val gC = if (state.isNitroActive) 0.88f else 0.94f
            val bC = 1.0f
            drawAsphaltGlowOval(px - 0.72f, playerSquat + state.playerY + 0.95f, 1.9f + ribbonLen * 0.5f, 0.14f, ribbonLen, rC, gC, bC, sAlpha)
            drawAsphaltGlowOval(px + 0.72f, playerSquat + state.playerY + 0.95f, 1.9f + ribbonLen * 0.5f, 0.14f, ribbonLen, rC, gC, bC, sAlpha)
            GLES30.glBindVertexArray(billboardVao)
        }
        // Lateral tire drift skid marks
        if ((state.isDrifting || (state.isBraking && state.playerSpeed > 45f)) && !state.wreckSlowMo) {
            GLES30.glBindVertexArray(unitQuadVao)
            val skidCol = if (state.isNitroActive) 0.88f else 0.28f
            drawAsphaltGlowOval(px - 0.65f, 0.03f, 1.4f, 0.26f, 3.2f, skidCol, skidCol, skidCol, 0.40f)
            drawAsphaltGlowOval(px + 0.65f, 0.03f, 1.4f, 0.26f, 3.2f, skidCol, skidCol, skidCol, 0.40f)
            GLES30.glBindVertexArray(billboardVao)
        }
        // Metallic spark burst & contact streak when scraping guardrail or colliding
        if (state.isScrapingRail && !state.wreckSlowMo) {
            val sparkSide = if (state.playerX < 0f) -1.16f else 1.16f
            val sparkY = 0.54f + playerSquat + state.playerY
            val spkPulse = 0.78f + 0.22f * sin(elapsedSec * 56f)
            GLES30.glUniform4f(uSpriteColor, 1.0f, 0.92f * spkPulse, 0.52f, 0.98f)
            drawBloomSprite(px + sparkSide, sparkY, 0.18f, 1.65f)
            GLES30.glUniform4f(uSpriteColor, 1.0f, 0.66f * spkPulse, 0.14f, 0.92f)
            drawBloomSprite(px + sparkSide * 1.06f, sparkY + 0.12f, 0.85f, 1.15f)
            drawBloomSprite(px + sparkSide * 1.12f, sparkY + 0.20f, 1.65f, 0.75f)
        }
        if (state.damageFlashAlpha > 0.18f && !state.wreckSlowMo) {
            val flashSide = if (state.hitSideFlash < 0) -1.05f else 1.05f
            val fAlpha = ((state.damageFlashAlpha - 0.18f) * 1.9f).coerceIn(0f, 0.95f)
            GLES30.glUniform4f(uSpriteColor, 1.0f, 0.76f, 0.26f, fAlpha)
            drawBloomSprite(px + flashSide, 0.65f + playerSquat + state.playerY, -0.4f, 2.25f)
        }
        for (i in state.policeUnits.indices) {
            val cop = state.policeUnits[i]
            if (cop.state == PolicePursuitState.WRECKED) continue
            val dz = cop.z - state.playerZ
            if (dz < -14f || dz > 160f) continue
            val cx = sampleRoadX(dz) + cop.x * GameConstants.ROAD_HALF_WIDTH
            val cy = sampleRoadY(dz)
            if (lightbarRed) {
                GLES30.glUniform4f(uSpriteColor, 1.0f, 0.14f, 0.18f, 0.98f)
                drawBloomSprite(cx - 0.36f, cy + 1.68f, -dz - 0.05f, 1.95f)
            } else {
                GLES30.glUniform4f(uSpriteColor, 0.14f, 0.56f, 1.0f, 0.98f)
                drawBloomSprite(cx + 0.36f, cy + 1.68f, -dz - 0.05f, 1.95f)
            }
        }
        for (i in state.traffic.indices) {
            val car = state.traffic[i]
            val dz = car.z - state.playerZ
            if (dz < -10f || dz > 130f || car.oncoming) continue
            val anim = getCarAnim(car.id, car.x, car.speed)
            val isPetty = car.aiState == PettyAiState.SPEED_MATCH_BLOCK
            val engFlashOn = anim.engagementFlashTimer > 0f && ((anim.engagementFlashTimer * 24f).toInt() % 2 == 0)
            val isBraking = anim.brakeFlashTimer > 0f || engFlashOn || (isPetty && ((elapsedSec * 7f).toInt() % 2 == 0))
            val sigL = (car.blinkerDir == SignalDirection.LEFT || isPetty) && pBlink
            val sigR = (car.blinkerDir == SignalDirection.RIGHT || isPetty) && pBlink
            val mesh = meshForKind(car.kind)
            drawCarLightBlooms(
                sampleRoadX(dz) + car.x * GameConstants.ROAD_HALF_WIDTH + anim.spinOffsetX,
                sampleRoadY(dz),
                -dz,
                isBraking = isBraking,
                signalLeft = sigL,
                signalRight = sigR,
                lightZ = mesh.rearLightZ,
                lightY = mesh.rearLightY,
                brakeX = mesh.rearLightX,
                signalX = mesh.signalLightX
            )
        }

        // 4) Active 3D Atmospheric Weather Particles (zero allocations — pure recycled math!)
        if (biomeWeather == RashWeather.RAIN || biomeWeather == RashWeather.SNOW || biomeWeather == RashWeather.DUST) {
            GLES30.glBindVertexArray(billboardVao)
            GLES30.glUniform1f(uSpriteUseTex, 0f)
            when (biomeWeather) {
                RashWeather.RAIN -> {
                    GLES30.glUniform4f(uSpriteColor, 0.72f, 0.88f, 1.00f, 0.48f)
                    for (i in 0 until 44) {
                        val seed = i * 1.618034f
                        val cycle = ((elapsedSec * 2.9f + seed * 3.7f) % 1.0f)
                        val wx = camX + ((((seed * 17.3f) % 1.0f) - 0.5f) * 26f)
                        val wy = camY + 8.5f - cycle * 13.5f
                        val wz = camZ - 3.5f - ((seed * 29.1f) % 24f)
                        GlMath.identity(modelMat)
                        GlMath.translate(modelMat, wx, wy, wz)
                        GlMath.rotateZ(modelMat, 0.14f)
                        GlMath.scale(modelMat, 0.036f, 1.55f, 0.04f)
                        GlMath.multiply(mvpMat, viewProjMat, modelMat)
                        GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
                        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
                    }
                }
                RashWeather.SNOW -> {
                    GLES30.glUniform4f(uSpriteColor, 0.94f, 0.98f, 1.00f, 0.72f)
                    for (i in 0 until 46) {
                        val seed = i * 2.236068f
                        val cycle = ((elapsedSec * 0.42f + seed * 1.9f) % 1.0f)
                        val wx = camX + ((((seed * 13.7f) % 1.0f) - 0.5f) * 28f) + sin(elapsedSec * 1.8f + seed * 6f) * 1.6f
                        val wy = camY + 7.5f - cycle * 12.0f
                        val wz = camZ - 4.0f - ((seed * 23.3f) % 26f)
                        val sz = 0.11f + (i % 4) * 0.035f
                        drawBloomSprite(wx, wy, wz, sz)
                    }
                }
                RashWeather.DUST -> {
                    GLES30.glUniform4f(uSpriteColor, 0.96f, 0.72f, 0.42f, 0.24f)
                    for (i in 0 until 30) {
                        val seed = i * 1.414214f
                        val cycle = ((elapsedSec * 1.55f + seed * 2.7f) % 1.0f)
                        val wx = camX - 18f + cycle * 36f
                        val wy = camY - 1.8f + ((seed * 9.3f) % 6.2f)
                        val wz = camZ - 5.0f - ((seed * 19.7f) % 22f)
                        GlMath.identity(modelMat)
                        GlMath.translate(modelMat, wx, wy, wz)
                        GlMath.scale(modelMat, 3.6f + (i % 3) * 1.2f, 0.38f + (i % 2) * 0.18f, 0.1f)
                        GlMath.multiply(mvpMat, viewProjMat, modelMat)
                        GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
                        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
                    }
                }
                else -> Unit
            }
            GLES30.glUniform1f(uSpriteUseTex, 1f)
        }

        // 5) Layered Soft Billowing Smoke, Radiator Steam & Additive Fire / Ricocheting Sparks!
        if (activePuffCount > 0) {
            GLES30.glBindVertexArray(billboardVao)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glUniform1f(uSpriteUseTex, 1f)

            // Pass A: Soft alpha-blended cumulus smoke & radiator steam plumes
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, smokePuffTex)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            for (p in puffPool) {
                if (!p.active || (p.kind != KIND_SMOKE && p.kind != KIND_STEAM)) continue
                val t = (p.age / p.life).coerceIn(0f, 1f)
                val fadeIn = (t / 0.16f).coerceAtMost(1f)
                val fadeOut = (1f - t) * (1f - t)
                val alpha = (fadeIn * fadeOut * p.maxAlpha).coerceIn(0f, 0.92f)
                if (alpha <= 0.01f) continue
                // Darken smoke gradually as oil vapor cools into soot
                val cool = if (p.kind == KIND_SMOKE) (1f - t * 0.36f) else 1f
                GLES30.glUniform4f(uSpriteColor, p.r * cool, p.g * cool, p.b * cool, alpha)
                setBillboardModelMat(p.x, p.y, p.z, p.rot, p.size, p.size * 0.94f)
                GlMath.multiply(mvpMat, viewProjMat, modelMat)
                GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
            }

            // Pass B: Additive glowing flickering engine fire & hot bouncing metallic sparks
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex)
            for (p in puffPool) {
                if (!p.active || (p.kind != KIND_FIRE && p.kind != KIND_SPARK)) continue
                val t = (p.age / p.life).coerceIn(0f, 1f)
                val alpha = ((1f - t) * p.maxAlpha).coerceIn(0f, 1f)
                if (alpha <= 0.01f) continue
                if (p.kind == KIND_FIRE) {
                    // White-yellow hot core cooling into fiery orange -> crimson tip
                    val fg = (0.90f - t * 0.72f).coerceIn(0.14f, 0.96f)
                    val fb = (0.36f - t * 0.34f).coerceIn(0.02f, 0.42f)
                    GLES30.glUniform4f(uSpriteColor, 1.0f, fg, fb, alpha)
                } else {
                    GLES30.glUniform4f(uSpriteColor, 1.0f, (0.92f - t * 0.42f).coerceAtLeast(0.35f), 0.24f, alpha)
                }
                val sy = if (p.kind == KIND_FIRE) p.size * 1.28f else p.size
                setBillboardModelMat(p.x, p.y, p.z, p.rot, p.size, sy)
                GlMath.multiply(mvpMat, viewProjMat, modelMat)
                GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
            }
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawAsphaltGlow(x: Float, y: Float, z: Float, diameter: Float, r: Float, g: Float, b: Float, a: Float) {
        drawAsphaltGlowOval(x, y, z, diameter, diameter * 1.45f, r, g, b, a)
    }

    private fun drawAsphaltGlowOval(x: Float, y: Float, z: Float, w: Float, l: Float, r: Float, g: Float, b: Float, a: Float) {
        GLES30.glUniform4f(uSpriteColor, r, g, b, a)
        GlMath.identity(modelMat)
        GlMath.translate(modelMat, x, y, z)
        GlMath.scale(modelMat, w, 1f, l)
        GlMath.multiply(mvpMat, viewProjMat, modelMat)
        GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
    }

    private fun drawContactShadow(x: Float, y: Float, z: Float, yaw: Float, w: Float = 2.75f, l: Float = 5.15f) {
        GlMath.identity(modelMat)
        GlMath.translate(modelMat, x, y, z)
        GlMath.rotateY(modelMat, yaw)
        GlMath.scale(modelMat, w, 1f, l)
        GlMath.multiply(mvpMat, viewProjMat, modelMat)
        GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
    }

    private fun drawTreeShadow(x: Float, y: Float, z: Float, diameter: Float) {
        GlMath.identity(modelMat)
        GlMath.translate(modelMat, x, y, z)
        GlMath.scale(modelMat, diameter, 1f, diameter)
        GlMath.multiply(mvpMat, viewProjMat, modelMat)
        GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
    }

    private fun drawCarLightBlooms(
        x: Float, y: Float, z: Float,
        isBraking: Boolean, signalLeft: Boolean, signalRight: Boolean,
        lightZ: Float = 2.14f, lightY: Float = 0.78f, brakeX: Float = 0.54f, signalX: Float = 0.79f
    ) {
        val bz = z + lightZ
        if (isBraking) {
            GLES30.glUniform4f(uSpriteColor, 1.0f, 0.16f, 0.14f, 0.98f)
            drawBloomSprite(x - brakeX, y + lightY, bz, 1.54f)
            drawBloomSprite(x + brakeX, y + lightY, bz, 1.54f)
        }
        val haloSize = 1.46f + 0.16f * sin(elapsedSec * 18f)
        if (signalLeft) {
            GLES30.glUniform4f(uSpriteColor, 1.0f, 0.66f, 0.10f, 1.0f)
            drawBloomSprite(x - signalX, y + lightY, bz, haloSize)
            drawBloomSprite(x - (signalX + 0.22f), y + lightY - 0.06f, bz - 0.18f, haloSize * 0.70f)
        }
        if (signalRight) {
            GLES30.glUniform4f(uSpriteColor, 1.0f, 0.66f, 0.10f, 1.0f)
            drawBloomSprite(x + signalX, y + lightY, bz, haloSize)
            drawBloomSprite(x + (signalX + 0.22f), y + lightY - 0.06f, bz - 0.18f, haloSize * 0.70f)
        }
    }

    private fun setBillboardModelMat(x: Float, y: Float, z: Float, rotZ: Float, sx: Float, sy: Float) {
        // Transpose of viewMat upper-left 3x3 gives exact camera-facing axes (zero allocations)
        modelMat[0] = viewMat[0]; modelMat[1] = viewMat[4]; modelMat[2] = viewMat[8];  modelMat[3] = 0f
        modelMat[4] = viewMat[1]; modelMat[5] = viewMat[5]; modelMat[6] = viewMat[9];  modelMat[7] = 0f
        modelMat[8] = viewMat[2]; modelMat[9] = viewMat[6]; modelMat[10] = viewMat[10]; modelMat[11] = 0f
        modelMat[12] = x;         modelMat[13] = y;         modelMat[14] = z;          modelMat[15] = 1f
        if (rotZ != 0f) {
            GlMath.rotateZ(modelMat, rotZ)
        }
        GlMath.scale(modelMat, sx, sy, 1f)
    }

    private fun drawBloomSprite(x: Float, y: Float, z: Float, size: Float) {
        setBillboardModelMat(x, y, z, 0f, size, size)
        GlMath.multiply(mvpMat, viewProjMat, modelMat)
        GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
    }

    private fun renderLensDebrisOverlay(state: RashUiState) {
        if (activeLensCount == 0 && wreckFlashAlpha <= 0.01f) return
        val calmScale = if (state.calmMode) 0.35f else 1.0f

        // 1) Camera-space 3D Hero Spares (bent hood, tire, door) tumbling right across the viewport!
        if (activeLensCount > 0) {
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glUseProgram(pbrProg)
            GLES30.glUniformMatrix4fv(uPbrViewProj, 1, false, projMat, 0)
            GLES30.glUniform3f(uPbrCamPos, 0f, 0f, 0f)
            // Isolate camera-space spares from world-space fog & shadow projection
            GLES30.glUniform1f(uPbrFogDensity, 0f)
            GLES30.glUniform1f(uPbrShadowsEnabled, 0f)
            GLES30.glUniform1f(uPbrDamage, 0.58f)
            GLES30.glUniform3f(uPbrEmissive, 0.09f, 0.055f, 0.025f)
            for (l in lensPool) {
                if (!l.active || !l.is3dHero) continue
                val t = (l.age / l.life).coerceIn(0f, 1f)
                // l.z is already smoothly integrated by updateLensShatters(dt)
                val heroZ = l.z
                if (heroZ > -0.35f) continue
                GlMath.identity(modelMat)
                GlMath.translate(modelMat, l.x, l.y, heroZ)
                GlMath.rotateX(modelMat, l.rx)
                GlMath.rotateY(modelMat, l.ry)
                GlMath.rotateZ(modelMat, l.rz)
                val s = l.scale * (1f - t * 0.16f) * (if (state.calmMode) 0.65f else 1f)
                GlMath.scale(modelMat, s, s, s)
                GLES30.glUniformMatrix4fv(uPbrModel, 1, false, modelMat, 0)
                when (l.partKind) {
                    PART_TIRE -> {
                        setMaterial(useTint = false, metalness = 0.25f, roughness = 0.58f, clearcoat = 0.20f, ccRough = 0.35f, env = 0.32f, useTex = false, ambientBoost = 1.25f)
                        spareTire.draw()
                    }
                    PART_HOOD -> {
                        setMaterial(useTint = true, metalness = 0.42f, roughness = 0.30f, clearcoat = 0.85f, ccRough = 0.18f, env = 0.55f, useTex = false, ambientBoost = 1.25f)
                        GLES30.glUniform3f(uPbrTint, l.r, l.g, l.b)
                        spareHood.draw()
                    }
                    else -> {
                        setMaterial(useTint = true, metalness = 0.40f, roughness = 0.32f, clearcoat = 0.80f, ccRough = 0.20f, env = 0.52f, useTex = false, ambientBoost = 1.25f)
                        GLES30.glUniform3f(uPbrTint, l.r, l.g, l.b)
                        spareDoor.draw()
                    }
                }
            }
            GLES30.glUniform1f(uPbrDamage, 0f)
            GLES30.glUniform3f(uPbrEmissive, 0f, 0f, 0f)
            GLES30.glUniform1f(uPbrFogDensity, biomeFogDensity)
            GLES30.glEnable(GLES30.GL_CULL_FACE)
        }

        // 2) Windshield Glass Shards, Soot Smears & Warm Shockwave Flash in aspect-corrected clip space
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glUseProgram(spriteProg)
        GLES30.glBindVertexArray(billboardVao)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        if (activeLensCount > 0) {
            val invAspect = (height.toFloat() / width.toFloat().coerceAtLeast(1f)).coerceIn(0.45f, 2.2f)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glUniform1f(uSpriteUseTex, 1f)
            for (l in lensPool) {
                if (!l.active || l.is3dHero) continue
                val t = (l.age / l.life).coerceIn(0f, 1f)
                val alpha = (1f - t * t) * l.maxAlpha * calmScale
                if (alpha <= 0.01f) continue
                if (l.partKind == PART_GLASS) {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex)
                    GLES30.glUniform4f(uSpriteColor, l.r, l.g, l.b, alpha)
                    GlMath.identity(mvpMat)
                    GlMath.translate(mvpMat, l.x, l.y, 0f)
                    GlMath.scale(mvpMat, invAspect, 1f, 1f)
                    GlMath.rotateZ(mvpMat, l.rz)
                    // Sharp elongated diagonal crystal streak mimicking flying windshield shard!
                    GlMath.scale(mvpMat, l.scale * 1.45f, l.scale * 0.34f, 1f)
                } else {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, smokePuffTex)
                    GLES30.glUniform4f(uSpriteColor, l.r, l.g, l.b, alpha)
                    GlMath.identity(mvpMat)
                    GlMath.translate(mvpMat, l.x, l.y, 0f)
                    GlMath.scale(mvpMat, invAspect, 1f, 1f)
                    GlMath.rotateZ(mvpMat, l.rz)
                    GlMath.scale(mvpMat, l.scale, l.scale * 0.85f, 1f)
                }
                GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
            }
        }

        if (wreckFlashAlpha > 0.01f) {
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glUniform1f(uSpriteUseTex, 0f)
            GLES30.glUniform4f(uSpriteColor, 1.0f, 0.68f, 0.24f, wreckFlashAlpha * 0.26f * calmScale)
            GlMath.identity(mvpMat)
            GlMath.scale(mvpMat, 2.5f, 2.5f, 1f)
            GLES30.glUniformMatrix4fv(uSpriteMVP, 1, false, mvpMat, 0)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
            GLES30.glUniform1f(uSpriteUseTex, 1f)
        }

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    companion object {
        private const val KIND_SMOKE = 0
        private const val KIND_STEAM = 1
        private const val KIND_FIRE = 2
        private const val KIND_SPARK = 3
        private const val PART_SCRAP = 0
        private const val PART_TIRE = 1
        private const val PART_HOOD = 2
        private const val PART_DOOR = 3
        private const val PART_BUMPER = 4
        private const val PART_GLASS = 5
        private const val DEG_TO_RAD = (PI / 180.0).toFloat()
        // Max +/-16 degrees lane-change steering yaw in radians
        internal const val MAX_LANE_STEER_RAD = 0.27925268f
        internal const val MAX_ROAD_TANGENT_YAW_RAD = 0.42f

        /**
         * Guarantees non-wrecked AI sedans always face forward down the highway tangent
         * plus a clamped +/-12 degree lane-change steering angle; only WRECKED cars spin freely.
         */
        internal fun computeTrafficCarYawRad(
            roadYawRad: Float,
            laneSteerRad: Float,
            isOncoming: Boolean,
            isWrecked: Boolean,
            spinAngleRad: Float
        ): Float {
            val baseRoadYaw = roadYawRad.coerceIn(-MAX_ROAD_TANGENT_YAW_RAD, MAX_ROAD_TANGENT_YAW_RAD) +
                if (isOncoming) PI.toFloat() else 0f
            if (isWrecked) {
                return baseRoadYaw + spinAngleRad
            }
            val clampedSteer = laneSteerRad.coerceIn(-MAX_LANE_STEER_RAD, MAX_LANE_STEER_RAD)
            return baseRoadYaw + clampedSteer
        }
    }
}
