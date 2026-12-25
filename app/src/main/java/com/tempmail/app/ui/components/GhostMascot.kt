package com.tempmail.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tempmail.app.ui.theme.LocalGhostGlass
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class GhostMood {
    IDLE,
    HAPPY,
    SCANNING,
    SAD,
}

@Composable
fun GhostMascot(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    mood: GhostMood = GhostMood.IDLE,
    moodTrigger: Int = 0,
    wanderPlayfully: Boolean = false,
) {
    val glass = LocalGhostGlass.current
    val infinite = rememberInfiniteTransition(label = "ghost_infinite")

    val floatPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "float_phase",
    )

    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    val scanSweep by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_sweep",
    )

    val wanderX by infinite.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wander_x",
    )

    // Natural eye blinking
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2800L)
            isBlinking = true
            delay(150L)
            isBlinking = false
            delay(400L)
        }
    }

    // Reactive jump & tilt animations
    val jumpOffset = remember { Animatable(0f) }
    val tiltAngle = remember { Animatable(0f) }
    val sparkleAlpha = remember { Animatable(0f) }

    LaunchedEffect(mood, moodTrigger) {
        when (mood) {
            GhostMood.HAPPY -> {
                sparkleAlpha.snapTo(1f)
                tiltAngle.animateTo(-8f, tween(120))
                jumpOffset.animateTo(-0.28f, spring(dampingRatio = 0.4f, stiffness = 420f))
                tiltAngle.animateTo(8f, tween(160))
                jumpOffset.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 260f))
                tiltAngle.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 260f))
                sparkleAlpha.animateTo(0f, tween(600))
            }

            GhostMood.SAD -> {
                sparkleAlpha.snapTo(0f)
                jumpOffset.animateTo(0.06f, tween(140))
                tiltAngle.animateTo(-14f, spring(dampingRatio = 0.45f, stiffness = 240f))
                delay(420)
                jumpOffset.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 220f))
                tiltAngle.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 220f))
            }

            GhostMood.SCANNING -> {
                sparkleAlpha.snapTo(0f)
                jumpOffset.animateTo(-0.06f, spring(stiffness = 220f))
                tiltAngle.animateTo(0f, spring(stiffness = 220f))
            }

            GhostMood.IDLE -> {
                sparkleAlpha.animateTo(0f, tween(250))
                jumpOffset.animateTo(0f, spring(stiffness = 200f))
                tiltAngle.animateTo(0f, spring(stiffness = 200f))
            }
        }
    }

    val bobbing = sin(floatPhase) * 0.055f
    val bodyTintTop = if (glass.isDark) Color(0xECFFF0F8) else Color(0xF5FFFFFF)
    val bodyTintBottom = if (glass.isDark) Color(0xCCFFB8DC) else Color(0xDDFFD7EB)
    val outlineColor = if (glass.isDark) Color(0xAAFF8EC6) else Color(0x99E57DB2)
    val eyeColor = if (glass.isDark) Color(0xFF331129) else Color(0xFF421633)
    val blushColor = if (glass.isDark) Color(0xAAFF69B4) else Color(0x88FF7EB6)
    val starColor = glass.accentPink
    val glowColor = glass.orbPink

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                translationX = if (wanderPlayfully) wanderX else 0f
                translationY = (bobbing + jumpOffset.value) * size.toPx()
                rotationZ = if (mood == GhostMood.SCANNING) scanSweep * 9f else tiltAngle.value
            },
    ) {
        val w = this.size.width
        val h = this.size.height

        // Soft glowing aura behind mascot
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor, Color.Transparent),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = w * 0.58f,
            ),
            radius = w * 0.58f,
            center = Offset(w * 0.5f, h * 0.48f),
        )

        // Ghost body silhouette with animated wavy bottom hem
        val left = w * 0.16f
        val right = w * 0.84f
        val top = h * 0.10f
        val bodyBottom = h * 0.82f
        val waveAmp = h * 0.055f
        val midY = h * 0.45f

        val bodyPath = Path().apply {
            moveTo(left, midY)
            cubicTo(
                left, top - h * 0.02f,
                right, top - h * 0.02f,
                right, midY,
            )
            lineTo(right, bodyBottom)
            val segments = 3
            val segWidth = (right - left) / segments
            for (i in 0 until segments) {
                val startX = right - i * segWidth
                val endX = startX - segWidth
                val ctrlX = (startX + endX) / 2f
                val direction = if (i % 2 == 0) 1f else -1f
                val animShift = sin(wavePhase + i * 1.4f) * waveAmp * 0.55f
                val ctrlY = bodyBottom + direction * waveAmp + animShift
                quadraticTo(ctrlX, ctrlY, endX, bodyBottom)
            }
            close()
        }

        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = listOf(bodyTintTop, bodyTintBottom),
                startY = top,
                endY = h * 0.90f,
            ),
        )

        drawPath(
            path = bodyPath,
            color = outlineColor,
            style = Stroke(width = w * 0.032f, cap = StrokeCap.Round),
        )

        // Glossy top-left specular glass highlight
        drawRoundRect(
            color = Color.White.copy(alpha = 0.65f),
            topLeft = Offset(w * 0.27f, h * 0.22f),
            size = Size(w * 0.13f, h * 0.065f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
        )

        // Rosy blush cheeks
        val cheekY = h * 0.52f
        drawCircle(
            color = blushColor,
            radius = w * 0.068f,
            center = Offset(w * 0.30f, cheekY),
        )
        drawCircle(
            color = blushColor,
            radius = w * 0.068f,
            center = Offset(w * 0.70f, cheekY),
        )

        // Eyes position (sweeps gently when SCANNING)
        val eyeShiftX = if (mood == GhostMood.SCANNING) scanSweep * w * 0.055f else 0f
        val leftEye = Offset(w * 0.38f + eyeShiftX, h * 0.43f)
        val rightEye = Offset(w * 0.62f + eyeShiftX, h * 0.43f)

        when {
            mood == GhostMood.HAPPY -> {
                drawSparkleStar(center = leftEye, outerRadius = w * 0.088f, color = starColor)
                drawSparkleStar(center = rightEye, outerRadius = w * 0.088f, color = starColor)
                // Happy smile arc
                val smilePath = Path().apply {
                    moveTo(w * 0.42f, h * 0.55f)
                    quadraticTo(w * 0.50f, h * 0.64f, w * 0.58f, h * 0.55f)
                }
                drawPath(
                    path = smilePath,
                    color = eyeColor,
                    style = Stroke(width = w * 0.036f, cap = StrokeCap.Round),
                )
            }

            mood == GhostMood.SAD -> {
                // Worried slanted eyes
                drawLine(
                    color = eyeColor,
                    start = Offset(leftEye.x - w * 0.05f, leftEye.y - h * 0.02f),
                    end = Offset(leftEye.x + w * 0.045f, leftEye.y + h * 0.03f),
                    strokeWidth = w * 0.042f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = eyeColor,
                    start = Offset(rightEye.x + w * 0.05f, rightEye.y - h * 0.02f),
                    end = Offset(rightEye.x - w * 0.045f, rightEye.y + h * 0.03f),
                    strokeWidth = w * 0.042f,
                    cap = StrokeCap.Round,
                )
                // Shocked/sad O mouth
                drawCircle(
                    color = eyeColor,
                    radius = w * 0.052f,
                    center = Offset(w * 0.50f, h * 0.59f),
                    style = Stroke(width = w * 0.034f),
                )
            }

            isBlinking -> {
                drawLine(
                    color = eyeColor,
                    start = Offset(leftEye.x - w * 0.055f, leftEye.y),
                    end = Offset(leftEye.x + w * 0.055f, leftEye.y),
                    strokeWidth = w * 0.04f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = eyeColor,
                    start = Offset(rightEye.x - w * 0.055f, rightEye.y),
                    end = Offset(rightEye.x + w * 0.055f, rightEye.y),
                    strokeWidth = w * 0.04f,
                    cap = StrokeCap.Round,
                )
            }

            else -> {
                // Cute rounded eyes with tiny catchlights
                drawOval(
                    color = eyeColor,
                    topLeft = Offset(leftEye.x - w * 0.05f, leftEye.y - h * 0.068f),
                    size = Size(w * 0.10f, h * 0.136f),
                )
                drawOval(
                    color = eyeColor,
                    topLeft = Offset(rightEye.x - w * 0.05f, rightEye.y - h * 0.068f),
                    size = Size(w * 0.10f, h * 0.136f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = w * 0.022f,
                    center = Offset(leftEye.x - w * 0.015f, leftEye.y - h * 0.028f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = w * 0.022f,
                    center = Offset(rightEye.x - w * 0.015f, rightEye.y - h * 0.028f),
                )

                if (mood == GhostMood.SCANNING) {
                    // Curious tiny offset mouth
                    drawCircle(
                        color = eyeColor,
                        radius = w * 0.028f,
                        center = Offset(w * 0.50f + eyeShiftX * 0.6f, h * 0.58f),
                    )
                } else {
                    // Gentle tiny smile
                    val smilePath = Path().apply {
                        moveTo(w * 0.445f, h * 0.56f)
                        quadraticTo(w * 0.50f, h * 0.61f, w * 0.555f, h * 0.56f)
                    }
                    drawPath(
                        path = smilePath,
                        color = eyeColor,
                        style = Stroke(width = w * 0.028f, cap = StrokeCap.Round),
                    )
                }
            }
        }

        // Joyful floating sparkles on HAPPY mood
        if (sparkleAlpha.value > 0.02f) {
            val alpha = sparkleAlpha.value
            rotate(degrees = sin(wavePhase) * 14f, pivot = Offset(w * 0.12f, h * 0.22f)) {
                drawSparkleStar(
                    center = Offset(w * 0.12f, h * 0.22f),
                    outerRadius = w * 0.075f,
                    color = glass.accentLavender.copy(alpha = alpha),
                )
            }
            rotate(degrees = -sin(wavePhase) * 14f, pivot = Offset(w * 0.88f, h * 0.18f)) {
                drawSparkleStar(
                    center = Offset(w * 0.88f, h * 0.18f),
                    outerRadius = w * 0.085f,
                    color = glass.accentPink.copy(alpha = alpha),
                )
            }
        }
    }
}

private fun DrawScope.drawSparkleStar(
    center: Offset,
    outerRadius: Float,
    color: Color,
) {
    val innerRadius = outerRadius * 0.36f
    val path = Path()
    for (i in 0 until 8) {
        val radius = if (i % 2 == 0) outerRadius else innerRadius
        val angle = (i * PI / 4.0) - (PI / 2.0)
        val x = center.x + (cos(angle) * radius).toFloat()
        val y = center.y + (sin(angle) * radius).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

@Composable
fun GhostNamasteMascot(
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
) {
    val glass = LocalGhostGlass.current
    val infinite = rememberInfiniteTransition(label = "ghost_namaste")

    val bowPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "namaste_bow",
    )

    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "namaste_wave",
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2500L)
            isBlinking = true
            delay(160L)
            isBlinking = false
            delay(350L)
        }
    }

    val bowTilt = sin(bowPhase) * 6.5f
    val bobY = (sin(bowPhase) * 0.04f)
    val bodyTintTop = if (glass.isDark) Color(0xF0FFF0F8) else Color(0xFAFFFFFF)
    val bodyTintBottom = if (glass.isDark) Color(0xD8FFB8DC) else Color(0xEEFFD7EB)
    val outlineColor = if (glass.isDark) Color(0xAAFF8EC6) else Color(0xAAE57DB2)
    val eyeColor = if (glass.isDark) Color(0xFF331129) else Color(0xFF421633)
    val blushColor = if (glass.isDark) Color(0xBBFF69B4) else Color(0x99FF7EB6)
    val glowColor = glass.orbPink

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                translationY = bobY * size.toPx()
                rotationZ = bowTilt
            },
    ) {
        val w = this.size.width
        val h = this.size.height

        // Soft warm aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor, Color.Transparent),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = w * 0.56f,
            ),
            radius = w * 0.56f,
            center = Offset(w * 0.5f, h * 0.48f),
        )

        // Ghost body with gently waving hem
        val left = w * 0.16f
        val right = w * 0.84f
        val top = h * 0.10f
        val bodyBottom = h * 0.84f
        val waveAmp = h * 0.05f
        val midY = h * 0.45f

        val bodyPath = Path().apply {
            moveTo(left, midY)
            cubicTo(left, top - h * 0.02f, right, top - h * 0.02f, right, midY)
            lineTo(right, bodyBottom)
            val segments = 3
            val segWidth = (right - left) / segments
            for (i in 0 until segments) {
                val startX = right - i * segWidth
                val endX = startX - segWidth
                val ctrlX = (startX + endX) / 2f
                val direction = if (i % 2 == 0) 1f else -1f
                val shift = sin(wavePhase + i * 1.3f) * waveAmp * 0.5f
                quadraticTo(ctrlX, bodyBottom + direction * waveAmp + shift, endX, bodyBottom)
            }
            close()
        }

        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = listOf(bodyTintTop, bodyTintBottom),
                startY = top,
                endY = h * 0.90f,
            ),
        )
        drawPath(
            path = bodyPath,
            color = outlineColor,
            style = Stroke(width = w * 0.03f, cap = StrokeCap.Round),
        )

        // Specular glass highlight
        drawRoundRect(
            color = Color.White.copy(alpha = 0.7f),
            topLeft = Offset(w * 0.27f, h * 0.21f),
            size = Size(w * 0.13f, h * 0.06f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
        )

        // Rosy blush cheeks
        drawCircle(color = blushColor, radius = w * 0.065f, center = Offset(w * 0.30f, h * 0.48f))
        drawCircle(color = blushColor, radius = w * 0.065f, center = Offset(w * 0.70f, h * 0.48f))

        // Eyes (happy squint / blink loop)
        val leftEye = Offset(w * 0.38f, h * 0.40f)
        val rightEye = Offset(w * 0.62f, h * 0.40f)
        if (isBlinking) {
            drawLine(
                color = eyeColor,
                start = Offset(leftEye.x - w * 0.05f, leftEye.y),
                end = Offset(leftEye.x + w * 0.05f, leftEye.y),
                strokeWidth = w * 0.038f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = eyeColor,
                start = Offset(rightEye.x - w * 0.05f, rightEye.y),
                end = Offset(rightEye.x + w * 0.05f, rightEye.y),
                strokeWidth = w * 0.038f,
                cap = StrokeCap.Round,
            )
        } else {
            drawOval(
                color = eyeColor,
                topLeft = Offset(leftEye.x - w * 0.045f, leftEye.y - h * 0.062f),
                size = Size(w * 0.09f, h * 0.124f),
            )
            drawOval(
                color = eyeColor,
                topLeft = Offset(rightEye.x - w * 0.045f, rightEye.y - h * 0.062f),
                size = Size(w * 0.09f, h * 0.124f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = w * 0.02f,
                center = Offset(leftEye.x - w * 0.012f, leftEye.y - h * 0.024f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = w * 0.02f,
                center = Offset(rightEye.x - w * 0.012f, rightEye.y - h * 0.024f),
            )
        }

        // Serene smile
        val smilePath = Path().apply {
            moveTo(w * 0.44f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.56f, w * 0.56f, h * 0.50f)
        }
        drawPath(
            path = smilePath,
            color = eyeColor,
            style = Stroke(width = w * 0.028f, cap = StrokeCap.Round),
        )

        // Folded hands (Namaste gesture) gently rising with the bow
        val handsLift = sin(bowPhase) * h * 0.018f
        val leftHand = Path().apply {
            moveTo(w * 0.495f, h * 0.57f - handsLift)
            quadraticTo(w * 0.39f, h * 0.64f - handsLift, w * 0.42f, h * 0.74f - handsLift)
            lineTo(w * 0.495f, h * 0.73f - handsLift)
            close()
        }
        val rightHand = Path().apply {
            moveTo(w * 0.505f, h * 0.57f - handsLift)
            quadraticTo(w * 0.61f, h * 0.64f - handsLift, w * 0.58f, h * 0.74f - handsLift)
            lineTo(w * 0.505f, h * 0.73f - handsLift)
            close()
        }
        val handFill = if (glass.isDark) Color(0xFFFFD8EC) else Color(0xFFFFE4F2)
        val handStroke = glass.accentPink.copy(alpha = 0.78f)
        drawPath(path = leftHand, color = handFill)
        drawPath(path = leftHand, color = handStroke, style = Stroke(width = w * 0.024f, cap = StrokeCap.Round))
        drawPath(path = rightHand, color = handFill)
        drawPath(path = rightHand, color = handStroke, style = Stroke(width = w * 0.024f, cap = StrokeCap.Round))

        // Tiny welcoming sparkle beside Ghost
        rotate(degrees = sin(wavePhase) * 18f, pivot = Offset(w * 0.85f, h * 0.22f)) {
            drawSparkleStar(
                center = Offset(w * 0.85f, h * 0.22f),
                outerRadius = w * 0.072f,
                color = glass.accentLavender.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
fun GhostThinkingMascot(
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
) {
    val glass = LocalGhostGlass.current
    val infinite = rememberInfiniteTransition(label = "ghost_thinking")

    val gazePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "thinking_gaze",
    )

    val bobPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "thinking_bob",
    )

    // Look thoughtfully left, up, right, down
    val lookX = sin(gazePhase) * 0.065f
    val lookY = cos(gazePhase * 2f) * 0.042f
    val tilt = sin(gazePhase) * 7f
    val bobY = sin(bobPhase) * 0.04f

    val bodyTintTop = if (glass.isDark) Color(0xF2FFF2F9) else Color(0xFAFFFFFF)
    val bodyTintBottom = if (glass.isDark) Color(0xD8FFB8DC) else Color(0xEEFFD7EB)
    val outlineColor = if (glass.isDark) Color(0xAAFF8EC6) else Color(0xAAE57DB2)
    val eyeColor = if (glass.isDark) Color(0xFF331129) else Color(0xFF421633)
    val blushColor = if (glass.isDark) Color(0xAAFF69B4) else Color(0x88FF7EB6)

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                translationY = bobY * size.toPx()
                rotationZ = tilt
            },
    ) {
        val w = this.size.width
        val h = this.size.height

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glass.orbLavender, Color.Transparent),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = w * 0.55f,
            ),
            radius = w * 0.55f,
            center = Offset(w * 0.5f, h * 0.48f),
        )

        val left = w * 0.16f
        val right = w * 0.80f
        val top = h * 0.14f
        val bodyBottom = h * 0.84f
        val waveAmp = h * 0.05f
        val midY = h * 0.48f

        val bodyPath = Path().apply {
            moveTo(left, midY)
            cubicTo(left, top - h * 0.02f, right, top - h * 0.02f, right, midY)
            lineTo(right, bodyBottom)
            val segments = 3
            val segWidth = (right - left) / segments
            for (i in 0 until segments) {
                val startX = right - i * segWidth
                val endX = startX - segWidth
                val ctrlX = (startX + endX) / 2f
                val direction = if (i % 2 == 0) 1f else -1f
                val shift = sin(bobPhase + i * 1.3f) * waveAmp * 0.4f
                quadraticTo(ctrlX, bodyBottom + direction * waveAmp + shift, endX, bodyBottom)
            }
            close()
        }

        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = listOf(bodyTintTop, bodyTintBottom),
                startY = top,
                endY = h * 0.90f,
            ),
        )
        drawPath(
            path = bodyPath,
            color = outlineColor,
            style = Stroke(width = w * 0.032f, cap = StrokeCap.Round),
        )

        // Blush cheeks
        drawCircle(color = blushColor, radius = w * 0.058f, center = Offset(w * 0.28f, h * 0.52f))
        drawCircle(color = blushColor, radius = w * 0.058f, center = Offset(w * 0.68f, h * 0.52f))

        // Thoughtful moving eyes
        val lx = w * (0.37f + lookX)
        val rx = w * (0.59f + lookX)
        val ey = h * (0.43f + lookY)

        drawOval(
            color = eyeColor,
            topLeft = Offset(lx - w * 0.044f, ey - h * 0.06f),
            size = Size(w * 0.088f, h * 0.12f),
        )
        drawOval(
            color = eyeColor,
            topLeft = Offset(rx - w * 0.044f, ey - h * 0.06f),
            size = Size(w * 0.088f, h * 0.12f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = w * 0.018f,
            center = Offset(lx - w * 0.01f, ey - h * 0.022f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = w * 0.018f,
            center = Offset(rx - w * 0.01f, ey - h * 0.022f),
        )

        // Slight slanted "thinking" eyebrow line
        drawLine(
            color = eyeColor.copy(alpha = 0.72f),
            start = Offset(rx - w * 0.05f, ey - h * 0.105f),
            end = Offset(rx + w * 0.055f, ey - h * 0.125f),
            strokeWidth = w * 0.028f,
            cap = StrokeCap.Round,
        )

        // Small thoughtful wavy/offset mouth + thinking hand dot
        drawLine(
            color = eyeColor,
            start = Offset(w * 0.43f, h * 0.585f),
            end = Offset(w * 0.53f, h * 0.575f),
            strokeWidth = w * 0.03f,
            cap = StrokeCap.Round,
        )

        // Little chin-resting hand puff
        drawCircle(
            color = if (glass.isDark) Color(0xFFFFD8EC) else Color(0xFFFFE4F2),
            radius = w * 0.062f,
            center = Offset(w * 0.39f, h * 0.65f),
        )
        drawCircle(
            color = outlineColor,
            radius = w * 0.062f,
            center = Offset(w * 0.39f, h * 0.65f),
            style = Stroke(width = w * 0.022f),
        )

        // Floating thought bubble dots at top-right
        val dotPulse = (sin(bobPhase * 1.4f) + 1f) * 0.5f
        drawCircle(
            color = glass.accentLavender.copy(alpha = 0.55f + 0.3f * dotPulse),
            radius = w * 0.036f,
            center = Offset(w * 0.80f, h * 0.28f),
        )
        drawCircle(
            color = glass.accentPink.copy(alpha = 0.65f + 0.3f * (1f - dotPulse)),
            radius = w * 0.052f,
            center = Offset(w * 0.89f, h * 0.16f),
        )
    }
}
