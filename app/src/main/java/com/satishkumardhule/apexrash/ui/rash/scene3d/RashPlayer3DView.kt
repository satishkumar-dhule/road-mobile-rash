package com.satishkumardhule.apexrash.ui.rash.scene3d

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOperatorSpec
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.ui.rash.RashPillIconButton
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import java.nio.FloatBuffer
import java.util.Locale
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class CameraPreset3D(
    val id: String,
    val label: String,
    val yawDeg: Float,
    val pitchDeg: Float,
    val dist: Float,
    val autoOrbit: Boolean = false
)

private val CAMERA_PRESETS = listOf(
    CameraPreset3D("orbit", "360°", 0f, 18f, 4.9f, autoOrbit = true),
    CameraPreset3D("front", "FRONT", 0f, 12f, 3.6f),
    CameraPreset3D("side", "SIDE", 90f, 12f, 3.7f),
    CameraPreset3D("back", "BACK", 180f, 14f, 3.7f),
    CameraPreset3D("top", "TOP", 0f, 76f, 6.4f),
    CameraPreset3D("low", "LOW", 24f, -4f, 3.2f)
)

/**
 * Full-screen interactive 3D Arena & All-Angles Player Inspector.
 * Features a live rigged CC0-1.0 cyberpunk character with crossfaded skeletal animations,
 * real rigid-body physics, OBB cop-car collisions, explosive fuel drums, concrete barriers,
 * spherical 360-degree drag + pinch-to-zoom camera, and playable combat actions.
 */
@Composable
fun RashStudio3DScreen(
    state: RashUiState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isPreview = LocalInspectionMode.current
    val operator = remember(state.selectedOperatorId) { RashCatalog.operatorById(state.selectedOperatorId) }
    val bike = remember(state.playerBikeId) { RashCatalog.bikeById(state.playerBikeId) }
    val weapon = state.equippedWeapon

    var targetYaw by remember { mutableFloatStateOf(16f) }
    var targetPitch by remember { mutableFloatStateOf(16f) }
    var targetDist by remember { mutableFloatStateOf(4.6f) }
    var autoOrbit by remember { mutableStateOf(false) }
    var activePreset by remember { mutableStateOf("orbit") }
    var telemetry by remember { mutableStateOf(Arena3DTelemetry()) }
    var moveX by remember { mutableFloatStateOf(0f) }
    var moveY by remember { mutableFloatStateOf(0f) }

    val rendererHolder = remember { arrayOfNulls<RashArena3DRenderer>(1) }
    val glViewHolder = remember { arrayOfNulls<GLSurfaceView>(1) }

    fun sendAction(action: String) {
        rendererHolder[0]?.queueAction(action)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RashVoid)
            .testTag("studio_3d_screen")
    ) {
        // 1. Live Hardware-Accelerated OpenGL ES 2.0 Full-Bleed Arena
        if (isPreview) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF1A2029), RashVoid))
                    )
            )
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            autoOrbit = false
                            activePreset = "free"
                            targetYaw -= pan.x * 0.34f
                            targetPitch = (targetPitch + pan.y * 0.24f).coerceIn(-6f, 82f)
                            if (zoom != 1f) {
                                targetDist = (targetDist / zoom).coerceIn(1.85f, 9.6f)
                            }
                        }
                    },
                factory = { ctx: Context ->
                    val renderer = RashArena3DRenderer(
                        appContext = ctx.applicationContext,
                        operator = operator,
                        bike = bike,
                        weapon = weapon,
                        calmMode = state.calmMode,
                        onTelemetry = { snap -> telemetry = snap }
                    )
                    rendererHolder[0] = renderer
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(2)
                        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                        preserveEGLContextOnPause = true
                        setRenderer(renderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        glViewHolder[0] = this
                    }
                },
                update = {
                    rendererHolder[0]?.let { r ->
                        r.targetYawDeg = targetYaw
                        r.targetPitchDeg = targetPitch
                        r.targetDist = targetDist
                        r.autoOrbit = autoOrbit
                        r.calmMode = state.calmMode
                        r.world.moveInputX = moveX
                        r.world.moveInputY = moveY
                    }
                }
            )
            DisposableEffect(Unit) {
                onDispose {
                    runCatching { glViewHolder[0]?.onPause() }
                    glViewHolder[0] = null
                    rendererHolder[0] = null
                }
            }
        }

        // 2. Slim Cyberpunk Telemetry & Action Chrome (Safe-Area Aware)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isShort = maxHeight < 660.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // TOP BAR: Back | Operator & Live Telemetry | Hit Test | Reset
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RashPillIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            bgColor = RashSurfaceGlass,
                            borderColor = RashCyan.copy(alpha = 0.65f),
                            tag = "studio_3d_back_button"
                        )

                        Surface(
                            shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 3.dp, bottomStart = 3.dp),
                            color = RashSurfaceGlass,
                            border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.55f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "${operator.callsign} • 3D ARENA",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = RashCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${telemetry.actionLabel} • ${String.format(Locale.US, "%.1f", telemetry.speedMs)} m/s • ${telemetry.yawDeg}°/${telemetry.pitchDeg}°",
                                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                            fontSize = 11.sp
                                        ),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TelemetryChip("COL", "${telemetry.collisions}", RashGold)
                                    TelemetryChip("HIT", "${telemetry.hitsLanded}", RashMagenta)
                                }
                            }
                        }

                        RashPillIconButton(
                            icon = Icons.Rounded.Warning,
                            contentDescription = "Test Collision Hit",
                            onClick = { sendAction("HIT_TEST") },
                            tint = Color(0xFFFF1E42),
                            bgColor = RashSurfaceGlass,
                            borderColor = Color(0xFFFF1E42).copy(alpha = 0.78f),
                            tag = "studio_3d_hit_test"
                        )
                        RashPillIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Reset Arena",
                            onClick = { sendAction("RESET") },
                            tint = RashGreen,
                            bgColor = RashSurfaceGlass,
                            borderColor = RashGreen.copy(alpha = 0.70f),
                            tag = "studio_3d_reset"
                        )
                    }

                    // ALL-ANGLES CAMERA PRESET STRIP
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CAMERA_PRESETS.forEach { preset ->
                            val selected = activePreset == preset.id
                            Surface(
                                onClick = {
                                    activePreset = preset.id
                                    autoOrbit = preset.autoOrbit
                                    if (!preset.autoOrbit) targetYaw = preset.yawDeg
                                    targetPitch = preset.pitchDeg
                                    targetDist = preset.dist
                                },
                                shape = CutCornerShape(topStart = 7.dp, bottomEnd = 7.dp, topEnd = 2.dp, bottomStart = 2.dp),
                                color = if (selected) RashCyan.copy(alpha = 0.25f) else RashSurfaceGlass,
                                border = BorderStroke(
                                    if (selected) 1.4.dp else 0.8.dp,
                                    if (selected) RashCyan else Color.White.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("studio_cam_${preset.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp)) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.4.sp
                                        ),
                                        color = if (selected) RashCyan else TextPrimary.copy(alpha = 0.8f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // BOTTOM CONTROLS: Camera-Relative Virtual Move Stick + 6 Action Pads + Emote
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left Thumb Virtual 3D Joystick
                    ArenaJoystick(
                        sizeDp = if (isShort) 110f else 124f,
                        onMove = { x, y -> moveX = x; moveY = y },
                        onRelease = { moveX = 0f; moveY = 0f }
                    )

                    // Right Thumb Action Deck (all >= 48dp touch targets!)
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ArenaActionButton("WAVE", Icons.Rounded.WavingHand, RashGreen, "studio_act_wave") { sendAction("WAVE") }
                            ArenaActionButton("SHOOT", Icons.Rounded.GpsFixed, RashCyan, "studio_act_shoot") { sendAction("SHOOT") }
                            ArenaActionButton("SLASH", Icons.Rounded.FlashOn, RashMagenta, "studio_act_slash") { sendAction("SLASH") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ArenaActionButton("ROLL", Icons.Rounded.Bolt, Color(0xFF9FB0C4), "studio_act_roll") { sendAction("ROLL") }
                            ArenaActionButton("KICK", Icons.Rounded.SportsMartialArts, Color(0xFFE8741E), "studio_act_kick") { sendAction("KICK") }
                            ArenaActionButton("PUNCH", Icons.Rounded.FrontHand, RashGold, "studio_act_punch") { sendAction("PUNCH") }
                            ArenaActionButton("JUMP", Icons.Rounded.KeyboardDoubleArrowUp, RashCyan, "studio_act_jump") { sendAction("JUMP") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
            color = accent.copy(alpha = 0.85f),
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                fontFamily = DisplayFontFamily,
                fontSize = 12.sp
            ),
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun ArenaActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CutCornerShape(topStart = 9.dp, bottomEnd = 9.dp, topEnd = 3.dp, bottomStart = 3.dp),
        color = Color(0xD80A0F20),
        border = BorderStroke(1.3.dp, accent.copy(alpha = 0.85f)),
        modifier = Modifier
            .size(width = 56.dp, height = 56.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                ),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ArenaJoystick(
    sizeDp: Float,
    onMove: (Float, Float) -> Unit,
    onRelease: () -> Unit
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Color(0x99060918))
            .pointerInput(Unit) {
                val maxR = size.width * 0.36f
                detectDragGestures(
                    onDragStart = { },
                    onDragEnd = {
                        knobX = 0f; knobY = 0f
                        onRelease()
                    },
                    onDragCancel = {
                        knobX = 0f; knobY = 0f
                        onRelease()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        var nx = knobX + dragAmount.x
                        var ny = knobY + dragAmount.y
                        val len = sqrt(nx * nx + ny * ny)
                        if (len > maxR) {
                            nx = nx / len * maxR
                            ny = ny / len * maxR
                        }
                        knobX = nx; knobY = ny
                        // Screen up (-ny) => +1 forward away from camera
                        onMove((nx / maxR).coerceIn(-1f, 1f), (-ny / maxR).coerceIn(-1f, 1f))
                    }
                )
            }
            .testTag("studio_3d_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val r = size.minDimension * 0.46f
            drawCircle(color = RashCyan.copy(alpha = 0.42f), radius = r, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(2.2f))
            drawCircle(color = Color.White.copy(alpha = 0.14f), radius = r * 0.42f, center = c)
            val knobCenter = Offset(c.x + knobX, c.y + knobY)
            drawCircle(color = RashCyan.copy(alpha = 0.88f), radius = r * 0.30f, center = knobCenter)
            drawCircle(color = Color.White, radius = r * 0.10f, center = knobCenter)
        }
    }
}

private class RashArena3DRenderer(
    private val appContext: Context,
    private val operator: RashOperatorSpec,
    private val bike: RashBikeSpec,
    private val weapon: RashWeapon,
    @Volatile var calmMode: Boolean,
    private val onTelemetry: (Arena3DTelemetry) -> Unit
) : GLSurfaceView.Renderer {

    val world = RashPlayer3DWorld()
    private val actionQueue = ArrayDeque<String>()

    @Volatile var targetYawDeg: Float = 16f
    @Volatile var targetPitchDeg: Float = 16f
    @Volatile var targetDist: Float = 4.6f
    @Volatile var autoOrbit: Boolean = false

    private var smoothYaw = 16f
    private var smoothPitch = 16f
    private var smoothDist = 4.6f

    private var program = 0
    private var uMvp = -1
    private var uEyePos = -1
    private var uLight1Pos = -1; private var uLight1Col = -1
    private var uLight2Pos = -1; private var uLight2Col = -1
    private var uFogCol = -1
    private var aPos = -1; private var aNorm = -1; private var aCol = -1

    private var staticBuf: FloatBuffer? = null
    private var staticVertCount = 0
    private var dynamicBuf: FloatBuffer? = null
    private val dynamicBuilder = RashMeshBuilder(65536)

    private var riderAsset: RashGlbLoader.SkinnedGlbAsset? = null
    private var riderScratch: RashGlbLoader.SkinnedGlbAsset.Scratch? = null

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tmpMat = FloatArray(16)

    private var lastFrameNs = System.nanoTime()
    private var lastTelemetryMs = 0L
    private val startMs = System.currentTimeMillis()

    private val riderOverrides: Map<String, Color>
    private val copOverrides = mapOf(
        "White" to Color(0xFFDCE6F2),
        "Windows" to Color(0xFF0A1D33),
        "Grey" to Color(0xFF5D6B7E),
        "Headlights" to Color(0xFFE8F7FF),
        "TailLights" to Color(0xFFFF1E42),
        "BlueLights" to Color(0xFF00A8FF),
        "WhiteLights" to Color(0xFFFFFFFF),
        "Black" to Color(0xFF101521)
    )

    init {
        val bladeAccent = weapon.accent
        val darkAccent = operator.accentColor.copy(
            red = operator.accentColor.red * 0.45f,
            green = operator.accentColor.green * 0.45f,
            blue = operator.accentColor.blue * 0.45f
        )
        riderOverrides = mapOf(
            "Main" to operator.suitColor,
            "Accent" to operator.accentColor,
            "Accent_Dark" to darkAccent,
            "Material" to Color(0xFF6BA6CC),
            "Black" to Color(0xFF181D29),
            "Blade" to bladeAccent,
            "Blade_Edge" to Color(
                red = (bladeAccent.red * 0.6f + 0.4f).coerceIn(0f, 1f),
                green = (bladeAccent.green * 0.6f + 0.4f).coerceIn(0f, 1f),
                blue = (bladeAccent.blue * 0.6f + 0.4f).coerceIn(0f, 1f),
                alpha = 1f
            )
        )
    }

    fun queueAction(action: String) {
        synchronized(actionQueue) { actionQueue.addLast(action) }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glClearColor(0.055f, 0.062f, 0.072f, 1f)

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, vs)
            GLES20.glAttachShader(p, fs)
            GLES20.glLinkProgram(p)
        }
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uEyePos = GLES20.glGetUniformLocation(program, "uEyePos")
        uLight1Pos = GLES20.glGetUniformLocation(program, "uLight1Pos")
        uLight1Col = GLES20.glGetUniformLocation(program, "uLight1Col")
        uLight2Pos = GLES20.glGetUniformLocation(program, "uLight2Pos")
        uLight2Col = GLES20.glGetUniformLocation(program, "uLight2Col")
        uFogCol = GLES20.glGetUniformLocation(program, "uFogCol")
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNorm = GLES20.glGetAttribLocation(program, "aNorm")
        aCol = GLES20.glGetAttribLocation(program, "aCol")

        // Load static arena geometry once (wet synth-grid floor, barriers, 2 real patrol cruisers, parked bike!)
        val staticMb = RashMeshBuilder(65536)
        buildStaticArena(staticMb)
        staticBuf = staticMb.toFloatBuffer()
        staticVertCount = staticMb.vertexCount

        // Load pre-parsed rigged CC0-1.0 character for 60 FPS live skeletal animation
        riderAsset = RashGlbLoader.loadSkinnedAsset(appContext, "models/cyber_rider.glb")?.also {
            riderScratch = RashGlbLoader.SkinnedGlbAsset.Scratch(it)
        }
        lastFrameNs = System.nanoTime()
    }

    private fun buildStaticArena(mb: RashMeshBuilder) {
        val lim = world.arenaHalf
        // Weathered damp asphalt tactical courtyard deck
        mb.addBox(0f, -0.05f, 0f, lim * 2.35f, 0.10f, lim * 2.35f, Color(0xFF1C2026))
        // Concrete expansion joints
        for (i in -5..5) {
            val pos = i * 1.18f
            val jointCol = if (i == 0) Color(0xFFD8DFE8).copy(alpha = 0.32f) else Color(0xFF12151A)
            mb.addBox(pos, 0.003f, 0f, 0.026f, 0.006f, lim * 2f, jointCol)
            mb.addBox(0f, 0.003f, pos, lim * 2f, 0.006f, 0.026f, if (i == 0) Color(0xFFE5B23A).copy(alpha = 0.42f) else jointCol)
        }
        // Painted road bay perimeter lines
        val stripeY = Color(0xFFE5B23A).copy(alpha = 0.65f)
        mb.addBox(0f, 0.005f, 2.35f, 3.6f, 0.005f, 0.09f, stripeY)
        mb.addBox(0f, 0.005f, -0.65f, 3.6f, 0.005f, 0.09f, stripeY)
        mb.addBox(-1.8f, 0.005f, 0.85f, 0.09f, 0.005f, 3.0f, stripeY)
        mb.addBox(1.8f, 0.005f, 0.85f, 0.09f, 0.005f, 3.0f, stripeY)

        // Concrete jersey perimeter barriers + black/amber hazard caps & steel bollards
        val concrete = Color(0xFF5A626D)
        val concreteDark = Color(0xFF3E454E)
        val hazardAmber = Color(0xFFE5A82E)
        mb.addBox(0f, 0.32f, -lim, lim * 2f, 0.64f, 0.36f, concrete)
        mb.addBox(0f, 0.32f, lim, lim * 2f, 0.64f, 0.36f, concrete)
        mb.addBox(-lim, 0.32f, 0f, 0.36f, 0.64f, lim * 2f, concrete)
        mb.addBox(lim, 0.32f, 0f, 0.36f, 0.64f, lim * 2f, concrete)
        // Top bevel hazard rail
        mb.addBox(0f, 0.66f, -lim, lim * 2f, 0.06f, 0.28f, concreteDark)
        mb.addBox(0f, 0.66f, lim, lim * 2f, 0.06f, 0.28f, concreteDark)
        mb.addBox(-lim, 0.66f, 0f, 0.28f, 0.06f, lim * 2f, concreteDark)
        mb.addBox(lim, 0.66f, 0f, 0.28f, 0.06f, lim * 2f, concreteDark)
        val corners = arrayOf(-lim to -lim, lim to -lim, -lim to lim, lim to lim)
        for (pt in corners) {
            mb.addBox(pt.first, 1.35f, pt.second, 0.24f, 2.7f, 0.24f, Color(0xFF2B313A))
            mb.addBox(pt.first, 2.65f, pt.second, 0.42f, 0.14f, 0.42f, Color(0xFFFFE5B8))
            mb.addBox(pt.first, 0.72f, pt.second, 0.34f, 0.12f, 0.34f, hazardAmber)
        }

        // Two real CC0-1.0 patrol cruisers (matching world.copCars OBB colliders!)
        for (car in world.copCars) {
            val m = FloatArray(16)
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, car.x, 0f, car.z)
            Matrix.rotateM(m, 0, car.yawDeg, 0f, 1f, 0f)
            val ok = RashGlbLoader.appendGlb(
                context = appContext,
                assetPath = "models/patrol_cop.glb",
                target = mb,
                options = RashGlbLoader.LoadOptions(
                    uniformScale = 0.98f,
                    groundToZeroY = true,
                    materialOverrides = copOverrides,
                    rootTransform = m,
                    brightnessBoost = 1.12f
                )
            )
            if (!ok) {
                mb.addBox(0f, 0.45f, 0f, 1.72f, 0.65f, 3.6f, Color(0xFF1E293B), parent = m)
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 44f, aspect, 0.15f, 45f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) * 1e-9f).coerceIn(0f, 0.05f)
        lastFrameNs = nowNs

        // Process queued actions from UI thread
        while (true) {
            val act = synchronized(actionQueue) { if (actionQueue.isEmpty()) null else actionQueue.removeFirst() } ?: break
            if (act == "RESET") world.resetArena() else world.triggerAction(act)
        }

        // Smooth camera orbit / preset blending
        if (autoOrbit) {
            targetYawDeg = (targetYawDeg + dt * (if (calmMode) 12f else 26f)) % 360f
        }
        val camLerp = (dt * 9.5f).coerceIn(0f, 1f)
        smoothYaw += (targetYawDeg - smoothYaw) * camLerp
        smoothPitch += (targetPitchDeg - smoothPitch) * camLerp
        smoothDist += (targetDist - smoothDist) * camLerp
        world.cameraYawDeg = smoothYaw

        // Step real-world physics & collision simulation
        world.step(dt)

        // Compute spherical orbit camera locked onto the live player center!
        val yawRad = Math.toRadians(smoothYaw.toDouble()).toFloat()
        val pitchRad = Math.toRadians(smoothPitch.toDouble()).toFloat()
        val shakeMag = world.cameraShake * (if (calmMode) 0.08f else 0.18f)
        val tSec = (System.currentTimeMillis() - startMs) * 0.001f
        val shakeX = sin(tSec * 61f) * shakeMag
        val shakeY = cos(tSec * 73f) * shakeMag

        val targetX = world.px + shakeX
        val targetY = world.py + 0.92f + shakeY
        val targetZ = world.pz

        val horizD = cos(pitchRad) * smoothDist
        val eyeX = targetX + sin(yawRad) * horizD
        val eyeY = (targetY + sin(pitchRad) * smoothDist).coerceAtLeast(0.28f)
        val eyeZ = targetZ + cos(yawRad) * horizD

        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, targetX, targetY, targetZ, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Rebuild dynamic vertex buffer: live skinned player + tumbling props + tracers + sparks
        dynamicBuilder.reset()
        buildDynamicEntities(dynamicBuilder)
        dynamicBuf = dynamicBuilder.writeToDirectBuffer(dynamicBuf)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (program == 0) return
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uEyePos, eyeX, eyeY, eyeZ)

        // Grounded lighting: warm overhead floodlights + authentic police cruiser strobe + muzzle/blast flash
        val strobe = if (calmMode) 0.50f else if (sin(tSec * 8.5f) > 0f) 0.92f else 0.22f
        val blueStrobe = if (calmMode) 0.50f else if (sin(tSec * 8.5f) <= 0f) 0.88f else 0.24f
        if (world.flashIntensity > 0.08f) {
            val fi = world.flashIntensity.coerceIn(0f, 3.0f)
            GLES20.glUniform3f(uLight1Pos, world.flashX, world.flashY, world.flashZ)
            GLES20.glUniform3f(uLight1Col, world.flashR * fi, world.flashG * fi, world.flashB * fi)
        } else {
            GLES20.glUniform3f(uLight1Pos, -2.6f, 2.9f, -1.5f)
            GLES20.glUniform3f(uLight1Col, 0.95f * strobe, 0.42f * strobe + 0.32f, 0.24f * strobe + 0.16f)
        }
        GLES20.glUniform3f(uLight2Pos, 3.0f, 2.8f, -1.8f)
        GLES20.glUniform3f(uLight2Col, 0.30f + 0.14f * blueStrobe, 0.46f + 0.24f * blueStrobe, 0.62f + 0.36f * blueStrobe)
        GLES20.glUniform3f(uFogCol, 0.062f, 0.068f, 0.078f)

        staticBuf?.let { drawBuffer(it, staticVertCount) }
        dynamicBuf?.let { drawBuffer(it, dynamicBuilder.vertexCount) }

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastTelemetryMs > 85L) {
            lastTelemetryMs = nowMs
            onTelemetry(world.snapshotTelemetry(smoothYaw, smoothPitch))
        }
    }

    private fun buildDynamicEntities(mb: RashMeshBuilder) {
        // Ground contact shadow under player
        val shadowScale = (1f - world.py * 0.18f).coerceIn(0.45f, 1.0f)
        mb.addCylinder(world.px, 0.008f, world.pz, 0.44f * shadowScale, 0.44f * shadowScale, 0.006f, 14, Color(0xFF02030A))

        // Live animated CC0-1.0 cyberpunk player character
        val asset = riderAsset
        val scratch = riderScratch
        Matrix.setIdentityM(tmpMat, 0)
        Matrix.translateM(tmpMat, 0, world.px, world.py, world.pz)
        Matrix.rotateM(tmpMat, 0, Math.toDegrees(world.playerYawRad.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.rotateM(tmpMat, 0, world.playerLeanPitch, 1f, 0f, 0f)
        Matrix.rotateM(tmpMat, 0, world.playerLeanRoll, 0f, 0f, 1f)
        Matrix.scaleM(tmpMat, 0, 1f, world.squashY, 1f)

        if (asset != null && scratch != null) {
            RashGlbLoader.appendSkinnedPose(
                asset = asset,
                scratch = scratch,
                target = mb,
                curClip = world.action.clipName,
                curTimeSec = world.clipTimeSec,
                curLoop = world.action.loop,
                prevClip = world.prevClipName,
                prevTimeSec = world.prevClipTimeSec,
                prevLoop = world.prevClipLoop,
                blendAlpha = world.blendAlpha,
                uniformScale = 1.24f,
                materialOverrides = riderOverrides,
                rootTransform = tmpMat,
                brightnessBoost = 1.15f,
                hitFlashWhite = world.playerHitFlash,
                groundToZeroY = false
            )
        } else {
            mb.addBox(0f, 0.9f, 0f, 0.45f, 1.6f, 0.35f, operator.suitColor, parent = tmpMat)
        }

        // Dynamic physics props (steel crates, explosive nitro barrels, road barricades)
        for (p in world.props) {
            if (p.destroyed) continue
            val m = FloatArray(16)
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, p.x, p.y, p.z)
            Matrix.rotateM(m, 0, p.ry, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, p.rx, 1f, 0f, 0f)
            Matrix.rotateM(m, 0, p.rz, 0f, 0f, 1f)
            val flashMix = p.hitFlash.coerceIn(0f, 1f)
            when (p.kind) {
                Prop3DKind.CRATE -> {
                    // Military olive-drab & steel cargo crates
                    val bodyCol = lerpColor(Color(0xFF474E42), Color(0xFFFFFFFF), flashMix)
                    mb.addBox(0f, 0f, 0f, p.radius * 1.85f, p.halfH * 2f, p.radius * 1.85f, bodyCol, parent = m)
                    mb.addBox(0f, 0f, 0f, p.radius * 1.92f, 0.08f, p.radius * 1.92f, Color(0xFF2B313A), parent = m)
                }
                Prop3DKind.NITRO_DRUM -> {
                    // Industrial crimson steel hazard fuel drums
                    val drumCol = lerpColor(Color(0xFFB3262B), Color(0xFFFFB84D), flashMix)
                    mb.addCylinder(0f, 0f, 0f, p.radius, p.radius, p.halfH * 2f, 12, drumCol, parent = m)
                    mb.addCylinder(0f, 0f, 0f, p.radius * 1.04f, p.radius * 1.04f, 0.12f, 12, Color(0xFFDDE3EB), parent = m)
                }
                Prop3DKind.BARRICADE -> {
                    // Road work steel barricade with high-vis amber stripe
                    val bCol = lerpColor(Color(0xFF3E454E), Color(0xFFE8741E), flashMix)
                    mb.addBox(0f, 0f, 0f, 0.96f, 0.56f, 0.24f, bCol, parent = m)
                    mb.addBox(0f, 0.14f, 0f, 1.0f, 0.10f, 0.26f, Color(0xFFE5B23A), parent = m)
                }
            }
        }

        // Ballistic 3D bullet tracers
        for (tr in world.tracers) {
            if (!tr.active) continue
            val dx = tr.x1 - tr.x0; val dy = tr.y1 - tr.y0; val dz = tr.z1 - tr.z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
            val mx = (tr.x0 + tr.x1) * 0.5f; val my = (tr.y0 + tr.y1) * 0.5f; val mz = (tr.z0 + tr.z1) * 0.5f
            val yaw = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val alpha = (tr.life / tr.maxLife).coerceIn(0f, 1f)
            mb.addBox(mx, my, mz, 0.035f, 0.035f, len, Color(tr.r, tr.g, tr.b, alpha), ry = yaw)
        }

        // Pooled 3D impact sparks
        for (sp in world.sparks) {
            if (!sp.active) continue
            val a = (sp.life / sp.maxLife).coerceIn(0f, 1f)
            val sz = sp.size * (0.5f + a * 0.8f)
            mb.addBox(sp.x, sp.y, sp.z, sz, sz, sz, Color(sp.r, sp.g, sp.b, a))
        }
    }

    private fun drawBuffer(buf: FloatBuffer, vertCount: Int) {
        if (vertCount == 0) return
        val stride = RashMeshBuilder.STRIDE_BYTES
        buf.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buf)
        GLES20.glEnableVertexAttribArray(aPos)

        buf.position(3)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, buf)
        GLES20.glEnableVertexAttribArray(aNorm)

        buf.position(6)
        GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, stride, buf)
        GLES20.glEnableVertexAttribArray(aCol)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertCount)
    }

    private fun lerpColor(a: Color, b: Color, t: Float): Color {
        val f = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * f,
            green = a.green + (b.green - a.green) * f,
            blue = a.blue + (b.blue - a.blue) * f,
            alpha = 1f
        )
    }

    private fun compileShader(type: Int, src: String): Int =
        GLES20.glCreateShader(type).also { sh ->
            GLES20.glShaderSource(sh, src)
            GLES20.glCompileShader(sh)
        }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec4 aCol;
            varying vec3 vWorldPos;
            varying vec3 vNorm;
            varying vec4 vCol;
            void main() {
                vWorldPos = aPos;
                vNorm = aNorm;
                vCol = aCol;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uEyePos;
            uniform vec3 uLight1Pos;
            uniform vec3 uLight1Col;
            uniform vec3 uLight2Pos;
            uniform vec3 uLight2Col;
            uniform vec3 uFogCol;
            varying vec3 vWorldPos;
            varying vec3 vNorm;
            varying vec4 vCol;
            void main() {
                vec3 N = normalize(vNorm);
                vec3 V = normalize(uEyePos - vWorldPos);

                vec3 ambient = vCol.rgb * (0.34 + 0.16 * max(N.y, 0.0));
                vec3 keyDir = normalize(vec3(0.4, 0.9, 0.65));
                float keyDiff = max(dot(N, keyDir), 0.0);
                vec3 lit = ambient + vCol.rgb * keyDiff * 0.68;

                vec3 L1 = uLight1Pos - vWorldPos;
                float d1 = length(L1);
                L1 = normalize(L1);
                float att1 = 1.0 / (1.0 + 0.09 * d1 * d1);
                vec3 H1 = normalize(L1 + V);
                float diff1 = max(dot(N, L1), 0.0);
                float spec1 = pow(max(dot(N, H1), 0.0), 32.0);
                lit += (vCol.rgb * diff1 * 1.15 + spec1 * 0.55) * uLight1Col * att1;

                vec3 L2 = uLight2Pos - vWorldPos;
                float d2 = length(L2);
                L2 = normalize(L2);
                float att2 = 1.0 / (1.0 + 0.09 * d2 * d2);
                vec3 H2 = normalize(L2 + V);
                float diff2 = max(dot(N, L2), 0.0);
                float spec2 = pow(max(dot(N, H2), 0.0), 32.0);
                lit += (vCol.rgb * diff2 * 1.0 + spec2 * 0.45) * uLight2Col * att2;

                float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                lit += (uLight1Col * 0.25 + uLight2Col * 0.25) * rim;

                float dist = length(uEyePos - vWorldPos);
                float fog = clamp((dist - 9.5) / 14.0, 0.0, 0.85);
                vec3 finalCol = mix(lit, uFogCol, fog);
                gl_FragColor = vec4(clamp(finalCol, 0.0, 1.0), vCol.a);
            }
        """
    }
}
