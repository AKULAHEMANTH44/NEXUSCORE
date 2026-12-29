package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import com.example.data.HudStage
import com.example.ui.theme.OrbitronFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Exact color palette from the laptop screen in the video
private val PureBlack = Color(0xFF000000)
private val ElectricCyan = Color(0xFF00E5FF)
private val BrightCyan = Color(0xFF9DF7FF)
private val DeepBlue = Color(0xFF006BFF)
private val MidBlue = Color(0xFF00A8FF)
private val AmberGold = Color(0xFFFFB020)
private val BrightGold = Color(0xFFFFE596)
private val DeepAmber = Color(0xFFD97200)

private const val TOTAL_DURATION_SEC = 24f

private data class StarSeed(val x: Float, val y: Float, val sizeDp: Float, val baseAlpha: Float, val phase: Float)
private data class StreakSeed(val angleRad: Float, val speed: Float, val offset: Float, val widthDp: Float, val lenFrac: Float)
private data class VortexParticle(val angleOffset: Float, val radiusFrac: Float, val speed: Float, val sizeDp: Float, val alpha: Float, val radialDrift: Float)

/**
 * High-precision 60fps Jetpack Compose Canvas recreation of the exact 24-second JARVIS
 * holographic laptop animation sequence:
 *  00:00 - 00:06  Reticle targeting brackets + pulsing cyan core
 *  00:06 - 00:08  Explosive radial blue energy rings & multi-layered concentric HUD gears
 *  00:08 - 00:10  Outward hyperspace warp streaks collapsing into blue seed
 *  00:10 - 00:13  Glowing blue planet/globe with sweeping cyan rim arc & orbital rings
 *  00:13 - 00:14  Bright concentric iris ring morphing to clean "JARVIS" emblem
 *  00:14 - 00:16  Angled 3D perspective tunnel/cylinder of glowing blue rings & laser axis
 *  00:16 - 00:17  Blazing concentric cyan & white rotating reactor core
 *  00:17 - 00:19  Panoramic flanking command HUD panels + "JARVIS" centered in core
 *  00:19 - 00:22  Sleek dark eclipse ring with luminous sweeping white-cyan crescent arc
 *  00:22 - 00:24  Color shift from electric cyan-blue to warm gold/amber vortex with floating particles
 */
@Composable
fun JarvisVideoSequence(
    progressSec: Float,
    modifier: Modifier = Modifier,
    showCenterLabel: Boolean = true,
    labelOverride: String? = null
) {
    val stars = remember {
        List(110) { i ->
            val fx = ((i * 73 + 19) % 1000) / 1000f
            val fy = ((i * 137 + 43) % 1000) / 1000f
            val sz = 0.6f + (i % 4) * 0.48f
            val al = 0.22f + (i % 5) * 0.16f
            val ph = (i * 0.77f) % (2f * PI.toFloat())
            StarSeed(fx, fy, sz, al, ph)
        }
    }

    val streaks = remember {
        List(64) { i ->
            val a = ((i * (360f / 64f)) + ((i % 3) - 1) * 1.6f) * (PI.toFloat() / 180f)
            val spd = 0.7f + (i % 5) * 0.24f
            val off = (i * 0.19f) % 1f
            val w = 0.8f + (i % 3) * 0.65f
            val len = 0.12f + (i % 4) * 0.06f
            StreakSeed(a, spd, off, w, len)
        }
    }

    val vortexParticles = remember {
        List(140) { i ->
            val ang = (i * 137.508f) * (PI.toFloat() / 180f)
            val r = 0.62f + ((i * 29) % 100) / 100f * 0.92f
            val spd = 0.18f + (i % 7) * 0.045f
            val sz = 0.7f + (i % 5) * 0.55f
            val al = 0.30f + (i % 4) * 0.18f
            val drift = (i % 9) / 9f
            VortexParticle(ang, r, spd, sz, al, drift)
        }
    }

    val t = progressSec.coerceIn(0f, TOTAL_DURATION_SEC)

    // Smoothly compute JARVIS text visibility & placement matching video frames 00:13-00:14 and 00:18-00:19
    val irisLabelAlpha = smoothBand(t, 12.6f, 13.0f, 13.9f, 14.3f)
    val panoramaLabelAlpha = smoothBand(t, 17.5f, 17.9f, 19.3f, 19.8f)
    val vortexShift = smoothStep(21.4f, 23.0f, t)
    val labelText = labelOverride ?: "JARVIS"

    Box(
        modifier = modifier
            .background(PureBlack)
            .semantics {
                contentDescription = "JARVIS holographic sequence animation"
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val center = Offset(cx, cy)
            val minDim = minOf(w, h)
            val baseR = minDim * 0.28f

            // Pure black base
            drawRect(PureBlack)

            // Global ambient glow that tracks the active stage & shifts cyan -> gold
            val ambientColor = lerp(ElectricCyan, AmberGold, vortexShift)
            val ambientAlpha = when {
                t < 5.6f -> 0.14f
                t < 8.4f -> 0.26f
                t < 10.2f -> 0.18f
                t < 12.6f -> 0.24f
                t < 14.3f -> 0.26f
                t < 16.0f -> 0.20f
                t < 19.6f -> 0.28f
                else -> 0.22f
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ambientColor.copy(alpha = ambientAlpha),
                        lerp(DeepBlue, DeepAmber, vortexShift).copy(alpha = ambientAlpha * 0.28f),
                        PureBlack
                    ),
                    center = center,
                    radius = minDim * 0.78f
                )
            )

            // Subtle starfield particles visible from activation onward (and very faint during lock)
            val starOpacity = smoothStep(4.5f, 10.5f, t).coerceAtLeast(0.16f)
            val starTint = lerp(BrightCyan, BrightGold, vortexShift)
            stars.forEach { s ->
                val tw = 0.5f + 0.5f * sin(t * 2.4f + s.phase)
                drawCircle(
                    color = starTint.copy(alpha = s.baseAlpha * starOpacity * tw),
                    radius = s.sizeDp.dp.toPx() * 0.72f,
                    center = Offset(s.x * w, s.y * h)
                )
            }

            // Stage 1: 00:00 - 00:06.1  Reticle brackets + pulsing cyan core
            val s1Alpha = (1f - smoothStep(5.8f, 6.45f, t))
            if (s1Alpha > 0.01f) {
                drawStage1Reticle(center, baseR * 0.92f, t, s1Alpha)
            }

            // Stage 2a: 00:05.9 - 00:08.6  Multi-layered concentric HUD gears + radial burst
            val s2BurstAlpha = smoothBand(t, 5.9f, 6.35f, 8.2f, 8.9f)
            if (s2BurstAlpha > 0.01f) {
                val expand = smoothStep(5.9f, 6.7f, t)
                drawStage2ConcentricBurst(center, minDim, baseR * (0.72f + expand * 0.56f), t, s2BurstAlpha)
            }

            // Stage 2b: 00:08.2 - 00:10.6  Outward hyperspace speed/warp streaks
            val s2WarpAlpha = smoothBand(t, 8.1f, 8.65f, 9.9f, 10.6f)
            if (s2WarpAlpha > 0.01f) {
                val collapse = smoothStep(8.4f, 10.4f, t)
                drawStage2WarpTunnel(center, minDim, baseR, t, collapse, streaks, s2WarpAlpha)
            }

            // Stage 3a: 00:10.3 - 00:13.0  Glowing blue planet/globe with sweeping cyan rim arc
            val s3GlobeAlpha = smoothBand(t, 10.25f, 10.75f, 12.35f, 12.95f)
            if (s3GlobeAlpha > 0.01f) {
                val grow = smoothStep(10.25f, 11.1f, t)
                drawStage3PlanetGlobe(center, baseR * (0.52f + grow * 0.58f), t, s3GlobeAlpha)
            }

            // Stage 3b: 00:12.6 - 00:14.4  Blazing cyan circular iris ring + "JARVIS" below
            val s3IrisAlpha = smoothBand(t, 12.5f, 12.9f, 13.95f, 14.45f)
            if (s3IrisAlpha > 0.01f) {
                drawStage3JarvisIris(center, baseR * 0.96f, t, s3IrisAlpha)
            }

            // Stage 4a: 00:14.2 - 00:16.1  Angled 3D perspective cylinder/tunnel + laser axis beam
            val s4TunnelAlpha = smoothBand(t, 14.15f, 14.55f, 15.65f, 16.15f)
            if (s4TunnelAlpha > 0.01f) {
                drawStage4CylinderTunnel(center, w, h, baseR, t, s4TunnelAlpha)
            }

            // Stage 4b: 00:15.9 - 00:17.8  Rotating concentric cyan & white reactor HUD rings
            val s4ReactorAlpha = smoothBand(t, 15.85f, 16.25f, 17.35f, 17.85f)
            if (s4ReactorAlpha > 0.01f) {
                drawStage4ReactorRings(center, baseR * 1.15f, t, s4ReactorAlpha)
            }

            // Stage 4c: 00:17.5 - 00:19.8  Panoramic command HUD with flanking curved panels + central JARVIS core
            val s4PanoramaAlpha = smoothBand(t, 17.4f, 17.85f, 19.3f, 19.85f)
            if (s4PanoramaAlpha > 0.01f) {
                drawStage4PanoramaHud(center, w, h, baseR * 0.98f, t, s4PanoramaAlpha)
            }

            // Stage 5: 00:19.5 - 00:24.0  Orbital eclipse shifting into warm gold/amber particle vortex
            val s5Alpha = smoothStep(19.45f, 20.0f, t)
            if (s5Alpha > 0.01f) {
                drawStage5EclipseToGoldVortex(
                    center = center,
                    radius = baseR * 1.06f,
                    t = t,
                    goldMix = vortexShift,
                    particles = vortexParticles,
                    alpha = s5Alpha
                )
            }

            // Brief energetic flash pulse right at the transition from Reticle -> Radial Burst (00:06.1)
            val flashPeak = smoothBand(t, 5.95f, 6.18f, 6.22f, 6.7f)
            if (flashPeak > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = flashPeak * 0.9f), ElectricCyan.copy(alpha = flashPeak * 0.45f), Color.Transparent),
                        center = center,
                        radius = minDim * 0.65f
                    ),
                    radius = minDim * 0.65f,
                    center = center
                )
            }
        }

        // Crisp "JARVIS" typography overlay matching frames 00:13-00:14 and 00:18-00:19
        if (showCenterLabel) {
            if (irisLabelAlpha > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 132.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelText,
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 5.sp,
                        color = BrightCyan,
                        modifier = Modifier.alpha(irisLabelAlpha)
                    )
                }
            }
            if (panoramaLabelAlpha > 0.02f) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelText,
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 4.sp,
                        color = Color.White,
                        modifier = Modifier.alpha(panoramaLabelAlpha)
                    )
                }
            }
        }
    }
}

/**
 * Pure uninterrupted full-screen launch sequence matching the laptop video exactly.
 * Zero chrome, zero overlays, zero text mentions — pure black edge-to-edge playback
 * from 00:00 -> 00:24, then smoothly fades into the app. Tapping anywhere enters immediately.
 */
@Composable
fun StartupJarvisSplash(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var progressSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastFrameNanos = 0L
        while (progressSec < TOTAL_DURATION_SEC) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaSec = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    progressSec = (progressSec + deltaSec).coerceAtMost(TOTAL_DURATION_SEC)
                }
                lastFrameNanos = frameNanos
            }
        }
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onFinished() }
            .testTag("startup_jarvis_splash")
    ) {
        JarvisVideoSequence(
            progressSec = progressSec,
            modifier = Modifier.fillMaxSize(),
            showCenterLabel = true
        )
    }
}

/**
 * Full-screen uninterrupted black playback overlay matching the laptop video exactly.
 * Auto-hides minimal floating controls after 3s; tap anywhere to toggle controls.
 */
@Composable
fun FullscreenJarvisPlayer(
    onDismiss: () -> Unit,
    initialProgressSec: Float = 0f,
    modifier: Modifier = Modifier
) {
    BackHandler { onDismiss() }

    var isPlaying by remember { mutableStateOf(true) }
    var progressSec by remember { mutableFloatStateOf(initialProgressSec) }
    var controlsVisible by remember { mutableStateOf(true) }
    var lastTouchToken by remember { mutableStateOf(0) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (isPlaying) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaSec = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    val next = progressSec + deltaSec
                    progressSec = if (next >= TOTAL_DURATION_SEC) 0f else next
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    LaunchedEffect(controlsVisible, lastTouchToken, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(3200L)
            controlsVisible = false
        }
    }

    val stageCaption = remember(progressSec) { stageNameForTime(progressSec) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
                lastTouchToken++
            }
            .testTag("fullscreen_jarvis_player")
    ) {
        JarvisVideoSequence(
            progressSec = progressSec,
            modifier = Modifier.fillMaxSize(),
            showCenterLabel = true
        )

        // Minimal auto-fading HUD controls
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "JARVIS • ${stageCaption.uppercase()}",
                            fontFamily = OrbitronFontFamily,
                            fontSize = 11.sp,
                            letterSpacing = 1.6.sp,
                            color = if (progressSec >= 21.5f) BrightGold else BrightCyan
                        )
                        Text(
                            text = formatSec(progressSec) + " / " + formatSec(TOTAL_DURATION_SEC),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .testTag("exit_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Exit full screen",
                            tint = Color.White
                        )
                    }
                }

                // Bottom playback scrubber
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            isPlaying = !isPlaying
                            lastTouchToken++
                        },
                        modifier = Modifier.testTag("fullscreen_play_pause")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = ElectricCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Slider(
                        value = progressSec,
                        onValueChange = {
                            progressSec = it
                            lastTouchToken++
                        },
                        valueRange = 0f..TOTAL_DURATION_SEC,
                        colors = SliderDefaults.colors(
                            thumbColor = if (progressSec >= 21.5f) AmberGold else ElectricCyan,
                            activeTrackColor = if (progressSec >= 21.5f) AmberGold else ElectricCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            progressSec = 0f
                            isPlaying = true
                            lastTouchToken++
                        },
                        modifier = Modifier.testTag("fullscreen_replay")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = "Replay sequence",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun stageNameForTime(t: Float): String = when {
    t < 6.0f -> "Targeting Lock"
    t < 8.4f -> "Energy Burst"
    t < 10.4f -> "Warp Tunnel"
    t < 12.7f -> "Global Mesh"
    t < 14.3f -> "JARVIS Iris"
    t < 16.0f -> "Neural Cylinder"
    t < 17.6f -> "Reactor Rings"
    t < 19.6f -> "Command Deck"
    t < 21.5f -> "Orbital Eclipse"
    else -> "Gold Vortex"
}

private fun formatSec(sec: Float): String {
    val s = sec.toInt().coerceAtLeast(0)
    return "00:${s.toString().padStart(2, '0')}"
}

/**
 * Maps a discrete HudStage enum to its matching timestamp inside the 24s video sequence
 * so dashboard stage chips jump cleanly to the exact matching visual scene!
 */
fun HudStage.toVideoTimeSec(): Float = when (this) {
    HudStage.RETICLE -> 2.8f
    HudStage.BOOT -> 0f
    HudStage.GLOBE -> 11.4f
    HudStage.HELIX -> 15.1f
    HudStage.PANORAMA -> 18.5f
    HudStage.ECLIPSE -> 20.6f
    HudStage.VORTEX -> 23.4f
}

// =========================================================================
// Stage Drawing Primitives (multi-pass bloom glow, crisp vector geometry)
// =========================================================================

private fun DrawScope.glowCircle(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float,
    alpha: Float
) {
    drawCircle(color.copy(alpha = alpha * 0.20f), radius, center, style = Stroke(strokeWidth * 3.8f))
    drawCircle(color.copy(alpha = alpha * 0.45f), radius, center, style = Stroke(strokeWidth * 2.0f))
    drawCircle(color.copy(alpha = alpha), radius, center, style = Stroke(strokeWidth))
}

private fun DrawScope.glowSegmentedRing(
    center: Offset,
    radius: Float,
    segments: Int,
    sweepDeg: Float,
    color: Color,
    strokeWidth: Float,
    alpha: Float
) {
    val step = 360f / segments
    val tl = Offset(center.x - radius, center.y - radius)
    val sz = Size(radius * 2f, radius * 2f)
    for (i in 0 until segments) {
        val start = i * step
        drawArc(color.copy(alpha = alpha * 0.22f), start, sweepDeg, false, tl, sz, style = Stroke(strokeWidth * 3.4f, cap = StrokeCap.Round))
        drawArc(color.copy(alpha = alpha * 0.92f), start, sweepDeg, false, tl, sz, style = Stroke(strokeWidth, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawTickRing(
    center: Offset,
    radius: Float,
    ticks: Int,
    tickLen: Float,
    color: Color,
    strokeWidth: Float,
    alpha: Float
) {
    val step = (2.0 * PI) / ticks
    for (i in 0 until ticks) {
        val rad = i * step
        val len = if (i % 4 == 0) tickLen else tickLen * 0.52f
        val r0 = radius - len / 2f
        val r1 = radius + len / 2f
        drawLine(
            color = color.copy(alpha = alpha * (if (i % 4 == 0) 0.95f else 0.6f)),
            start = Offset(center.x + cos(rad).toFloat() * r0, center.y + sin(rad).toFloat() * r0),
            end = Offset(center.x + cos(rad).toFloat() * r1, center.y + sin(rad).toFloat() * r1),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawStage1Reticle(center: Offset, r: Float, t: Float, alpha: Float) {
    val pulse = 1f + 0.055f * sin(t * 3.2f)
    val boxHalf = r * 1.38f
    val arm = boxHalf * 0.26f
    val strokeW = 2.4.dp.toPx()

    // Four sharp cyan targeting brackets matching video 00:00-00:05
    val corners = listOf(
        Triple(Offset(center.x - boxHalf, center.y - boxHalf), arm, arm),
        Triple(Offset(center.x + boxHalf, center.y - boxHalf), -arm, arm),
        Triple(Offset(center.x - boxHalf, center.y + boxHalf), arm, -arm),
        Triple(Offset(center.x + boxHalf, center.y + boxHalf), -arm, -arm)
    )
    corners.forEach { (pt, dx, dy) ->
        drawLine(BrightCyan.copy(alpha = alpha * 0.3f), pt, Offset(pt.x + dx, pt.y), strokeW * 2.8f)
        drawLine(BrightCyan.copy(alpha = alpha * 0.3f), pt, Offset(pt.x, pt.y + dy), strokeW * 2.8f)
        drawLine(ElectricCyan.copy(alpha = alpha * 0.95f), pt, Offset(pt.x + dx, pt.y), strokeW, StrokeCap.Square)
        drawLine(ElectricCyan.copy(alpha = alpha * 0.95f), pt, Offset(pt.x, pt.y + dy), strokeW, StrokeCap.Square)
    }

    // Subtle tiny center reticle crosshairs outside the ring
    listOf(0.0, PI / 2, PI, 3 * PI / 2).forEach { rad ->
        val s = Offset(center.x + cos(rad).toFloat() * r * 1.15f, center.y + sin(rad).toFloat() * r * 1.15f)
        val e = Offset(center.x + cos(rad).toFloat() * r * 1.30f, center.y + sin(rad).toFloat() * r * 1.30f)
        drawLine(ElectricCyan.copy(alpha = alpha * 0.6f), s, e, 1.4.dp.toPx())
    }

    // Counter-rotating soft segmented cyan rings
    rotate(t * 28f, center) {
        glowSegmentedRing(center, r * 0.72f * pulse, 5, 42f, ElectricCyan, 2.8.dp.toPx(), alpha * 0.9f)
    }
    rotate(-t * 42f, center) {
        glowSegmentedRing(center, r * 0.50f * pulse, 3, 72f, BrightCyan, 2.2.dp.toPx(), alpha)
    }
    glowCircle(center, r * 0.88f * pulse, DeepBlue, 1.4.dp.toPx(), alpha * 0.65f)

    // Pulsing glowing central lens orb
    drawCircle(
        brush = Brush.radialGradient(
            listOf(
                Color.White.copy(alpha = alpha * 0.85f),
                ElectricCyan.copy(alpha = alpha * 0.75f),
                DeepBlue.copy(alpha = alpha * 0.35f),
                Color.Transparent
            ),
            center = center,
            radius = r * 0.52f * pulse
        ),
        radius = r * 0.52f * pulse,
        center = center
    )
}

private fun DrawScope.drawStage2ConcentricBurst(
    center: Offset,
    minDim: Float,
    r: Float,
    t: Float,
    alpha: Float
) {
    // Outward radial energy wedges & beams (video 00:07-00:08)
    val rays = 32
    for (i in 0 until rays) {
        val a = (i * (360f / rays) + t * 14f) * (PI / 180.0)
        val inner = r * (0.45f + (i % 3) * 0.14f)
        val outer = minDim * (0.52f + (i % 4) * 0.08f)
        drawLine(
            color = (if (i % 2 == 0) BrightCyan else MidBlue).copy(alpha = alpha * (0.25f + (i % 3) * 0.18f)),
            start = Offset(center.x + cos(a).toFloat() * inner, center.y + sin(a).toFloat() * inner),
            end = Offset(center.x + cos(a).toFloat() * outer, center.y + sin(a).toFloat() * outer),
            strokeWidth = (if (i % 4 == 0) 2.2f else 1.1f).dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // 7+ concentric layered mechanical HUD rings
    rotate(-t * 22f, center) {
        drawTickRing(center, r * 1.18f, 72, 11.dp.toPx(), ElectricCyan, 1.4.dp.toPx(), alpha * 0.85f)
        glowSegmentedRing(center, r * 1.06f, 10, 22f, DeepBlue, 4.dp.toPx(), alpha * 0.85f)
    }
    rotate(t * 48f, center) {
        glowSegmentedRing(center, r * 0.90f, 6, 40f, ElectricCyan, 3.6.dp.toPx(), alpha)
        glowSegmentedRing(center, r * 0.78f, 3, 76f, BrightCyan, 2.dp.toPx(), alpha * 0.9f)
    }
    rotate(-t * 74f, center) {
        drawTickRing(center, r * 0.64f, 40, 7.dp.toPx(), BrightCyan, 1.3.dp.toPx(), alpha)
        glowSegmentedRing(center, r * 0.50f, 8, 28f, ElectricCyan, 3.2.dp.toPx(), alpha)
    }
    rotate(t * 96f, center) {
        glowSegmentedRing(center, r * 0.34f, 4, 62f, Color.White, 2.4.dp.toPx(), alpha)
    }

    // Central plasma energy iris
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = alpha), ElectricCyan.copy(alpha = alpha * 0.7f), Color.Transparent),
            center = center,
            radius = r * 0.28f
        ),
        radius = r * 0.28f,
        center = center
    )
}

private fun DrawScope.drawStage2WarpTunnel(
    center: Offset,
    minDim: Float,
    baseR: Float,
    t: Float,
    collapse: Float,
    streaks: List<StreakSeed>,
    alpha: Float
) {
    // Aggressive hyperspace speed/warp streaks radiating from center (video 00:09)
    streaks.forEach { st ->
        val phase = ((t * st.speed * 1.35f + st.offset) % 1f)
        val rStart = baseR * (0.14f + phase * 1.45f)
        val rEnd = rStart + minDim * st.lenFrac * (0.45f + phase * 0.95f)
        val streakAlpha = alpha * (1f - phase * 0.45f) * smoothStep(0f, 0.15f, phase)
        drawLine(
            color = lerp(ElectricCyan, Color.White, phase).copy(alpha = streakAlpha),
            start = Offset(center.x + cos(st.angleRad) * rStart, center.y + sin(st.angleRad) * rStart),
            end = Offset(center.x + cos(st.angleRad) * rEnd, center.y + sin(st.angleRad) * rEnd),
            strokeWidth = st.widthDp.dp.toPx() * (0.6f + phase * 1.1f),
            cap = StrokeCap.Round
        )
    }

    // Collapsing central core orb shrinking down into planet seed
    val coreR = baseR * (0.85f - collapse * 0.56f).coerceAtLeast(0.24f)
    rotate(t * 110f, center) {
        glowSegmentedRing(center, coreR * 1.1f, 6, 38f, ElectricCyan, 2.4.dp.toPx(), alpha)
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = alpha), BrightCyan.copy(alpha = alpha * 0.8f), DeepBlue.copy(alpha = alpha * 0.3f), Color.Transparent),
            center = center,
            radius = coreR * 0.92f
        ),
        radius = coreR * 0.92f,
        center = center
    )
}

private fun DrawScope.drawStage3PlanetGlobe(center: Offset, r: Float, t: Float, alpha: Float) {
    // Huge atmospheric glow halo matching video 00:11-00:12
    drawCircle(
        brush = Brush.radialGradient(
            listOf(ElectricCyan.copy(alpha = alpha * 0.42f), DeepBlue.copy(alpha = alpha * 0.22f), Color.Transparent),
            center = center,
            radius = r * 1.65f
        ),
        radius = r * 1.65f,
        center = center
    )

    // Solid deep-space ocean sphere interior
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF064A88).copy(alpha = alpha), Color(0xFF021A3B).copy(alpha = alpha), Color(0xFF010A1C).copy(alpha = alpha)),
            center = Offset(center.x - r * 0.25f, center.y - r * 0.25f),
            radius = r * 1.25f
        ),
        radius = r,
        center = center
    )

    // Rotating longitude/latitude holographic mesh
    for (i in 0 until 6) {
        val phase = ((t * 0.48f + i * (PI.toFloat() / 6f)) % PI.toFloat())
        val halfW = r * abs(cos(phase))
        drawOval(
            color = ElectricCyan.copy(alpha = alpha * 0.32f),
            topLeft = Offset(center.x - halfW, center.y - r),
            size = Size(halfW * 2f, r * 2f),
            style = Stroke(1.dp.toPx())
        )
    }
    listOf(-0.6f, -0.3f, 0f, 0.3f, 0.6f).forEach { lat ->
        val y = center.y + r * lat
        val hw = r * sqrt((1f - lat * lat).coerceAtLeast(0f))
        val bh = r * 0.14f
        drawOval(
            color = ElectricCyan.copy(alpha = alpha * if (lat == 0f) 0.55f else 0.28f),
            topLeft = Offset(center.x - hw, y - bh / 2f),
            size = Size(hw * 2f, bh),
            style = Stroke(1.dp.toPx())
        )
    }

    // Stylized glowing continent arcs drifting across the rotating sphere
    val drift = ((t - 10.2f) * 0.42f)
    listOf(
        Triple(-0.28f, -0.22f, 0.32f),
        Triple(0.18f, -0.05f, 0.28f),
        Triple(-0.08f, 0.32f, 0.24f),
        Triple(0.32f, 0.28f, 0.18f)
    ).forEach { (ox, oy, radF) ->
        val shiftedX = sin(ox * PI.toFloat() + drift) * 0.72f
        val pos = Offset(center.x + r * shiftedX, center.y + r * oy)
        val vis = cos(ox * PI.toFloat() + drift).coerceIn(0f, 1f)
        if (vis > 0.12f) {
            drawOval(
                color = BrightCyan.copy(alpha = alpha * vis * 0.58f),
                topLeft = Offset(pos.x - r * radF * 0.7f, pos.y - r * radF * 0.45f),
                size = Size(r * radF * 1.4f * vis, r * radF * 0.85f)
            )
            drawOval(
                color = Color.White.copy(alpha = alpha * vis * 0.35f),
                topLeft = Offset(pos.x - r * radF * 0.55f, pos.y - r * radF * 0.32f),
                size = Size(r * radF * 1.05f * vis, r * radF * 0.6f),
                style = Stroke(1.1.dp.toPx())
            )
        }
    }

    // Outer sphere rim + blazing cyan crescent flare sweeping across the top-left (video 00:11)
    glowCircle(center, r, ElectricCyan, 2.2.dp.toPx(), alpha)
    rotate(t * 28f - 180f, center) {
        val rimR = r * 1.08f
        val tl = Offset(center.x - rimR, center.y - rimR)
        val sz = Size(rimR * 2f, rimR * 2f)
        drawArc(ElectricCyan.copy(alpha = alpha * 0.32f), 175f, 118f, false, tl, sz, style = Stroke(18.dp.toPx(), cap = StrokeCap.Round))
        drawArc(BrightCyan.copy(alpha = alpha * 0.85f), 192f, 88f, false, tl, sz, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
        drawArc(Color.White.copy(alpha = alpha * 0.98f), 210f, 52f, false, tl, sz, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }

    // Subtle secondary tilted orbital ring
    rotate(-18f, center) {
        drawOval(
            color = BrightCyan.copy(alpha = alpha * 0.38f),
            topLeft = Offset(center.x - r * 1.42f, center.y - r * 0.34f),
            size = Size(r * 2.84f, r * 0.68f),
            style = Stroke(1.2.dp.toPx())
        )
    }
}

private fun DrawScope.drawStage3JarvisIris(center: Offset, r: Float, t: Float, alpha: Float) {
    // Blazing cyan circular HUD iris ring right above "JARVIS" (video 00:13-00:14)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(ElectricCyan.copy(alpha = alpha * 0.36f), DeepBlue.copy(alpha = alpha * 0.14f), Color.Transparent),
            center = center,
            radius = r * 1.5f
        ),
        radius = r * 1.5f,
        center = center
    )
    rotate(-t * 25f, center) {
        glowSegmentedRing(center, r * 1.05f, 8, 28f, ElectricCyan, 5.dp.toPx(), alpha)
    }
    rotate(t * 58f, center) {
        glowSegmentedRing(center, r * 0.82f, 4, 62f, BrightCyan, 4.dp.toPx(), alpha)
        glowSegmentedRing(center, r * 0.62f, 6, 36f, Color.White, 2.2.dp.toPx(), alpha * 0.95f)
    }
    glowCircle(center, r * 0.44f, ElectricCyan, 2.dp.toPx(), alpha)
    // Bright orbital node spark
    rotate(t * 90f, center) {
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = 4.dp.toPx(),
            center = Offset(center.x + r * 0.82f, center.y)
        )
    }
}

private fun DrawScope.drawStage4CylinderTunnel(
    center: Offset,
    w: Float,
    h: Float,
    baseR: Float,
    t: Float,
    alpha: Float
) {
    // Exact diagonal 3D receding cylinder of glowing blue rings + laser beam axis (video 00:15)
    val startPt = Offset(center.x - w * 0.24f, center.y + h * 0.08f)
    val endPt = Offset(center.x + w * 0.16f, center.y - h * 0.06f)

    val ringCount = 9
    for (i in 0 until ringCount) {
        val frac = (i.toFloat() / (ringCount - 1))
        val anim = ((t * 0.8f + frac) % 1f)
        val cx = startPt.x + (endPt.x - startPt.x) * frac
        val cy = startPt.y + (endPt.y - startPt.y) * frac
        val rw = baseR * (0.34f + (1f - frac) * 0.30f)
        val rh = baseR * (0.64f + (1f - frac) * 0.42f)
        val tl = Offset(cx - rw, cy - rh)
        val sz = Size(rw * 2f, rh * 2f)

        // Outer soft glow cylinder ring
        drawOval(ElectricCyan.copy(alpha = alpha * 0.24f), tl, sz, style = Stroke(8.dp.toPx()))
        drawOval(MidBlue.copy(alpha = alpha * 0.85f), tl, sz, style = Stroke(2.6.dp.toPx()))

        // Bright orbiting arc slice running down the cylinder
        val sweepStart = (anim * 360f + i * 32f)
        drawArc(
            color = BrightCyan.copy(alpha = alpha * 0.95f),
            startAngle = sweepStart,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = tl,
            size = sz,
            style = Stroke(3.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Piercing cyan-white axis beam shooting through the cylinder right side
    val beamEnd = Offset(endPt.x + w * 0.28f, endPt.y - h * 0.09f)
    drawLine(ElectricCyan.copy(alpha = alpha * 0.28f), startPt, beamEnd, 11.dp.toPx(), StrokeCap.Round)
    drawLine(BrightCyan.copy(alpha = alpha * 0.9f), startPt, beamEnd, 2.8.dp.toPx(), StrokeCap.Round)
    drawLine(Color.White.copy(alpha = alpha), endPt, beamEnd, 1.5.dp.toPx(), StrokeCap.Round)
}

private fun DrawScope.drawStage4ReactorRings(center: Offset, r: Float, t: Float, alpha: Float) {
    // Blazing concentric cyan & pure white rotating reactor core (video 00:16-00:17)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = alpha * 0.55f), ElectricCyan.copy(alpha = alpha * 0.42f), Color.Transparent),
            center = center,
            radius = r * 1.4f
        ),
        radius = r * 1.4f,
        center = center
    )
    rotate(-t * 32f, center) {
        drawTickRing(center, r * 1.12f, 64, 9.dp.toPx(), BrightCyan, 1.3.dp.toPx(), alpha * 0.85f)
        glowCircle(center, r * 0.96f, ElectricCyan, 2.dp.toPx(), alpha)
    }
    rotate(t * 60f, center) {
        glowSegmentedRing(center, r * 0.78f, 8, 30f, Color.White, 4.5.dp.toPx(), alpha)
    }
    rotate(-t * 82f, center) {
        glowSegmentedRing(center, r * 0.58f, 4, 64f, ElectricCyan, 3.2.dp.toPx(), alpha)
    }
    glowCircle(center, r * 0.36f, BrightCyan, 2.5.dp.toPx(), alpha)
}

private fun DrawScope.drawStage4PanoramaHud(
    center: Offset,
    w: Float,
    h: Float,
    r: Float,
    t: Float,
    alpha: Float
) {
    // Perspective floor & ceiling radiating grid rays (video 00:18-00:19)
    val rays = 12
    for (i in -rays / 2..rays / 2) {
        val xEdge = center.x + i * (w / rays) * 1.6f
        drawLine(ElectricCyan.copy(alpha = alpha * 0.22f), center, Offset(xEdge, h), 1.dp.toPx())
        drawLine(ElectricCyan.copy(alpha = alpha * 0.16f), center, Offset(xEdge, 0f), 1.dp.toPx())
    }

    // Symmetrical flanking holographic perspective display panels arcing outward
    listOf(-1f, 1f).forEach { side ->
        val innerX = center.x + side * r * 1.02f
        val outerX = center.x + side * (w * 0.48f)
        val innerTop = center.y - r * 0.54f
        val innerBot = center.y + r * 0.54f
        val outerTop = center.y - r * 0.92f
        val outerBot = center.y + r * 0.92f

        val panel = Path().apply {
            moveTo(innerX, innerTop)
            lineTo(outerX, outerTop)
            lineTo(outerX, outerBot)
            lineTo(innerX, innerBot)
            close()
        }
        drawPath(panel, ElectricCyan.copy(alpha = alpha * 0.10f))
        drawPath(panel, BrightCyan.copy(alpha = alpha * 0.65f), style = Stroke(1.6.dp.toPx()))

        // Animated telemetry readout bars inside each curved panel
        for (row in 0..4) {
            val f = (row + 1) / 6f
            val y1 = innerTop + (innerBot - innerTop) * f
            val y2 = outerTop + (outerBot - outerTop) * f
            val lenFrac = 0.28f + 0.56f * (0.5f + 0.5f * sin(t * 2.8f + row * 1.1f + side))
            val startP = Offset(innerX + (outerX - innerX) * 0.10f, y1 + (y2 - y1) * 0.10f)
            val endP = Offset(innerX + (outerX - innerX) * lenFrac, y1 + (y2 - y1) * lenFrac)
            drawLine(ElectricCyan.copy(alpha = alpha * 0.35f), startP, endP, 5.dp.toPx(), StrokeCap.Round)
            drawLine(BrightCyan.copy(alpha = alpha * 0.9f), startP, endP, 1.8.dp.toPx(), StrokeCap.Round)
        }
    }

    // Central circular HUD reactor displaying "JARVIS" cleanly in the center
    drawCircle(PureBlack.copy(alpha = alpha * 0.9f), r * 0.58f, center)
    rotate(-t * 28f, center) {
        drawTickRing(center, r * 0.94f, 48, 7.dp.toPx(), ElectricCyan, 1.3.dp.toPx(), alpha * 0.9f)
    }
    rotate(t * 48f, center) {
        glowSegmentedRing(center, r * 0.78f, 6, 40f, BrightCyan, 3.2.dp.toPx(), alpha)
    }
    glowCircle(center, r * 0.60f, ElectricCyan, 2.6.dp.toPx(), alpha)
}

private fun DrawScope.drawStage5EclipseToGoldVortex(
    center: Offset,
    radius: Float,
    t: Float,
    goldMix: Float,
    particles: List<VortexParticle>,
    alpha: Float
) {
    val primary = lerp(ElectricCyan, AmberGold, goldMix)
    val bright = lerp(BrightCyan, BrightGold, goldMix)

    // Radiant halo expanding outward during warm gold vortex shift (video 00:22-00:24)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(
                Color.Transparent,
                primary.copy(alpha = alpha * (0.24f + goldMix * 0.18f)),
                Color.Transparent
            ),
            center = center,
            radius = radius * (1.42f + goldMix * 0.38f)
        ),
        radius = radius * (1.42f + goldMix * 0.38f),
        center = center
    )

    // Floating swirling particle cloud (intensifies & warms into golden dust in finale!)
    val pAlphaScale = 0.25f + goldMix * 0.75f
    particles.forEach { p ->
        val ang = p.angleOffset + t * p.speed
        val radPulse = radius * (p.radiusFrac + 0.08f * sin(t * 1.4f + p.radialDrift * 6f))
        val pt = Offset(center.x + cos(ang) * radPulse, center.y + sin(ang) * radPulse)
        val dotColor = lerp(primary, bright, p.radialDrift)
        drawCircle(
            color = dotColor.copy(alpha = alpha * p.alpha * pAlphaScale),
            radius = p.sizeDp.dp.toPx(),
            center = pt
        )
    }

    // Sleek eclipse inner void
    drawCircle(PureBlack.copy(alpha = alpha * 0.92f), radius * 0.72f, center)

    // Concentric crisp white & amber/cyan HUD rings
    glowCircle(center, radius * 0.86f, primary, 1.8.dp.toPx(), alpha * 0.9f)
    rotate(-t * 36f, center) {
        drawTickRing(center, radius * 0.74f, 44, 6.dp.toPx(), bright, 1.2.dp.toPx(), alpha * (0.45f + goldMix * 0.5f))
    }
    rotate(t * 28f, center) {
        glowSegmentedRing(center, radius * 0.62f, 5, 48f, primary, 2.2.dp.toPx(), alpha * (0.35f + goldMix * 0.6f))
    }

    // Luminous sweeping eclipse crescent flare (prominent in 00:20-00:22, melts into golden ring)
    rotate(t * 34f, center) {
        val er = radius * 0.86f
        val tl = Offset(center.x - er, center.y - er)
        val sz = Size(er * 2f, er * 2f)
        drawArc(bright.copy(alpha = alpha * 0.85f), 118f, 112f, false, tl, sz, style = Stroke(5.5.dp.toPx(), cap = StrokeCap.Round))
        drawArc(Color.White.copy(alpha = alpha), 148f, 50f, false, tl, sz, style = Stroke(2.8.dp.toPx(), cap = StrokeCap.Round))
    }

    // Subtle crisp horizontal indicator bar inside center ring matching final video frame
    drawRoundRect(
        color = bright.copy(alpha = alpha * goldMix * 0.48f),
        topLeft = Offset(center.x - radius * 0.14f, center.y - radius * 0.025f),
        size = Size(radius * 0.28f, radius * 0.05f),
        cornerRadius = CornerRadius(4f, 4f)
    )
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun smoothBand(x: Float, fadeInStart: Float, fadeInEnd: Float, fadeOutStart: Float, fadeOutEnd: Float): Float {
    val fi = smoothStep(fadeInStart, fadeInEnd, x)
    val fo = 1f - smoothStep(fadeOutStart, fadeOutEnd, x)
    return (fi * fo).coerceIn(0f, 1f)
}
