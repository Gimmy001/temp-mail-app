package com.tempmail.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tempmail.app.util.QrCodeGenerator
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tempmail.app.ui.theme.LocalGhostGlass
import com.tempmail.app.ui.theme.MoonLavender
import com.tempmail.app.ui.theme.SunYellow
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun GhostGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalGhostGlass.current
    val infinite = rememberInfiniteTransition(label = "bg_orbs")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_drift",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(glass.bgTop, glass.bgMid, glass.bgBottom),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbPink, Color.Transparent),
                    center = Offset(w * (0.18f + 0.08f * sin(drift)), h * 0.14f),
                    radius = w * 0.62f,
                ),
                radius = w * 0.62f,
                center = Offset(w * (0.18f + 0.08f * sin(drift)), h * 0.14f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbLavender, Color.Transparent),
                    center = Offset(w * (0.85f - 0.07f * sin(drift)), h * 0.36f),
                    radius = w * 0.68f,
                ),
                radius = w * 0.68f,
                center = Offset(w * (0.85f - 0.07f * sin(drift)), h * 0.36f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbGlow, Color.Transparent),
                    center = Offset(w * 0.50f, h * (0.84f + 0.04f * sin(drift))),
                    radius = w * 0.72f,
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.50f, h * (0.84f + 0.04f * sin(drift))),
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalGhostGlass.current
    val fill = if (strong) glass.glassSurfaceStrong else glass.glassSurface
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(fill, fill.copy(alpha = (fill.alpha * 0.86f).coerceIn(0f, 1f))),
                ),
            )
            .border(
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(glass.glassHighlight, glass.glassBorder, glass.accentLavender.copy(alpha = 0.25f)),
                    ),
                ),
                shape = shape,
            ),
        content = {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                content()
            }
        },
    )
}

@Composable
fun DayNightPillToggle(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGhostGlass.current
    val haptics = LocalHapticFeedback.current

    val trackColor by animateColorAsState(
        targetValue = if (isDark) Color(0xCC2C1334) else Color(0xCCFFD9EC),
        animationSpec = tween(380),
        label = "toggle_track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (isDark) 30.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
        label = "toggle_thumb",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (isDark) Color(0xFF4A2156) else Color(0xFFFFFFFF),
        animationSpec = tween(380),
        label = "thumb_color",
    )

    Box(
        modifier = modifier
            .width(62.dp)
            .height(32.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(glass.glassHighlight, glass.glassBorder),
                ),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Twinkling tiny stars visible in dark mode
        if (isDark) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(color = MoonLavender.copy(alpha = 0.85f), radius = 1.6.dp.toPx(), center = Offset(12.dp.toPx(), 10.dp.toPx()))
                drawCircle(color = Color.White.copy(alpha = 0.7f), radius = 1.1.dp.toPx(), center = Offset(20.dp.toPx(), 20.dp.toPx()))
                drawCircle(color = glass.accentPink.copy(alpha = 0.8f), radius = 1.3.dp.toPx(), center = Offset(24.dp.toPx(), 9.dp.toPx()))
            }
        }

        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(28.dp)
                .clip(CircleShape)
                .background(thumbColor)
                .border(
                    width = 0.8.dp,
                    color = if (isDark) glass.accentLavender.copy(alpha = 0.5f) else SunYellow.copy(alpha = 0.65f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                tint = if (isDark) MoonLavender else Color(0xFFF59E0B),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

enum class GhostTab(val label: String) {
    HOME("Home"),
    INBOX("Inbox"),
    HISTORY("History"),
    SETTINGS("Settings & Pro"),
}

@Composable
fun GlassBottomNavBar(
    selectedTab: GhostTab,
    unreadCount: Int,
    historyCount: Int = 0,
    onSelectTab: (GhostTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGhostGlass.current
    val haptics = LocalHapticFeedback.current
    val tabs = GhostTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(
                if (glass.isDark) Color(0x661C0D22) else Color(0x70FFFFFF),
            ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            val slotWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                label = "nav_indicator",
            )

            // Smooth sliding translucent glass indicator pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                glass.navIndicator,
                                glass.accentPink.copy(alpha = if (glass.isDark) 0.28f else 0.18f),
                            ),
                        ),
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) glass.accentPink else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(220),
                        label = "tab_tint_${tab.name}",
                    )
                    val icon = when (tab) {
                        GhostTab.HOME -> if (isSelected) Icons.Rounded.Home else Icons.Outlined.Home
                        GhostTab.INBOX -> if (isSelected) Icons.Rounded.Inbox else Icons.Outlined.Inbox
                        GhostTab.HISTORY -> if (isSelected) Icons.Rounded.History else Icons.Outlined.History
                        GhostTab.SETTINGS -> if (isSelected) Icons.Rounded.Settings else Icons.Outlined.Settings
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (!isSelected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (tab == GhostTab.INBOX && unreadCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 8.dp, y = (-4).dp)
                                            .clip(CircleShape)
                                            .background(glass.accentPink)
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                } else if (tab == GhostTab.HISTORY && historyCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 6.dp, y = (-2).dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(glass.accentLavender),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = if (tab == GhostTab.SETTINGS) "Pro & Set" else tab.label,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingBrandBadge(
    mood: GhostMood,
    moodTrigger: Int,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGhostGlass.current
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = glass.glassPill,
        border = BorderStroke(
            width = 0.8.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(glass.glassHighlight, glass.accentLavender.copy(alpha = 0.45f)),
            ),
        ),
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GhostMascot(
                size = 18.dp,
                mood = mood,
                moodTrigger = moodTrigger,
            )
            Text(
                text = "Powered by Ghost Mail",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                letterSpacing = 0.2.sp,
            )
        }
    }
}

@Composable
fun ToastDropBanner(
    visible: Boolean,
    senderName: String,
    subject: String,
    otpCode: String?,
    onOpen: () -> Unit,
    onCopyOtp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGhostGlass.current
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { -it - 40 },
            animationSpec = spring(dampingRatio = 0.65f, stiffness = 320f),
        ) + fadeIn(tween(220)),
        exit = slideOutVertically(
            targetOffsetY = { -it - 40 },
            animationSpec = tween(260),
        ) + fadeOut(tween(200)),
        modifier = modifier,
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clickable { onOpen() },
            shape = RoundedCornerShape(22.dp),
            strong = true,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(glass.accentPink.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MarkEmailUnread,
                        contentDescription = null,
                        tint = glass.accentPink,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "New mail from $senderName",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!otpCode.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = glass.otpContainer,
                        border = BorderStroke(0.8.dp, glass.accentPink.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onCopyOtp(otpCode) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy OTP",
                                tint = glass.otpContent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = otpCode,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = glass.otpContent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GhostSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val envelopePopY = remember { Animatable(240f) }
    val envelopeTilt = remember { Animatable(-14f) }
    val flapOpenProgress = remember { Animatable(0f) }
    val ghostPeekY = remember { Animatable(48f) }
    val ghostAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleScale = remember { Animatable(0.86f) }
    val overlayAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // 1. Tilted pink envelope pops up from the bottom
        envelopePopY.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 260f),
        )
        envelopeTilt.animateTo(
            targetValue = -4f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 220f),
        )
        // 2. Flap opens & Ghost peeks out happily
        flapOpenProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        )
        ghostAlpha.snapTo(1f)
        ghostPeekY.animateTo(
            targetValue = -18f,
            animationSpec = spring(dampingRatio = 0.52f, stiffness = 300f),
        )
        // 3. "GHOST MAIL" fades/scales in beneath it
        titleAlpha.animateTo(1f, tween(durationMillis = 240))
        titleScale.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 320f))
        // 4. Smoothly reveal Home screen (~1.3s total)
        delay(260L)
        overlayAlpha.animateTo(0f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(overlayAlpha.value)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF241029),
                        Color(0xFF331338),
                        Color(0xFF1D0B22),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 210.dp, height = 190.dp)
                    .graphicsLayer {
                        translationY = envelopePopY.value
                        rotationZ = envelopeTilt.value
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                // Soft pink radial glow behind envelope
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x55FF79B9), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.52f),
                            radius = size.width * 0.58f,
                        ),
                        radius = size.width * 0.58f,
                        center = Offset(size.width * 0.5f, size.height * 0.52f),
                    )
                }

                // Back flap + envelope interior
                Canvas(
                    modifier = Modifier
                        .size(width = 168.dp, height = 132.dp)
                        .align(Alignment.BottomCenter)
                        .offset(y = (-8).dp),
                ) {
                    val w = size.width
                    val h = size.height
                    val openShift = flapOpenProgress.value * h * 0.42f
                    val backFlap = Path().apply {
                        moveTo(0f, h * 0.34f)
                        lineTo(w * 0.5f, h * 0.34f - openShift)
                        lineTo(w, h * 0.34f)
                        lineTo(w, h * 0.90f)
                        lineTo(0f, h * 0.90f)
                        close()
                    }
                    drawPath(
                        path = backFlap,
                        color = Color(0x88C4A7FF),
                    )
                }

                // Cute Ghost mascot peeking happily out from inside the envelope
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .alpha(ghostAlpha.value)
                        .graphicsLayer { translationY = ghostPeekY.value },
                ) {
                    GhostMascot(
                        size = 96.dp,
                        mood = GhostMood.HAPPY,
                        moodTrigger = if (flapOpenProgress.value > 0.6f) 1 else 0,
                    )
                }

                // Front translucent rose-pink envelope body
                Canvas(
                    modifier = Modifier
                        .size(width = 168.dp, height = 98.dp)
                        .align(Alignment.BottomCenter),
                ) {
                    val w = size.width
                    val h = size.height
                    val frontBody = Path().apply {
                        moveTo(0f, h * 0.14f)
                        lineTo(w * 0.5f, h * 0.54f)
                        lineTo(w, h * 0.14f)
                        lineTo(w, h * 0.88f)
                        cubicTo(w, h * 0.96f, w * 0.94f, h, w * 0.86f, h)
                        lineTo(w * 0.14f, h)
                        cubicTo(w * 0.06f, h, 0f, h * 0.96f, 0f, h * 0.88f)
                        close()
                    }
                    drawPath(
                        path = frontBody,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xF0F472B6), Color(0xE0C02677)),
                        ),
                    )
                    drawPath(
                        path = frontBody,
                        color = Color(0xCCFFD9EC),
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    // Closed top flap preview before opening
                    if (flapOpenProgress.value < 0.98f) {
                        val closedFlap = Path().apply {
                            moveTo(0f, h * 0.14f)
                            lineTo(w * 0.5f, h * (0.56f - flapOpenProgress.value * 0.72f))
                            lineTo(w, h * 0.14f)
                            close()
                        }
                        drawPath(
                            path = closedFlap,
                            color = Color(0xD8FF9DCE).copy(alpha = 1f - flapOpenProgress.value * 0.85f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .alpha(titleAlpha.value)
                    .scale(titleScale.value),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "GHOST ",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                    color = Color(0xFFFF79B9),
                )
                Text(
                    text = "MAIL",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                    color = Color(0xFFC4A7FF),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Zero-Trace Glass Inbox",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFEBCDE0),
                letterSpacing = 0.8.sp,
                modifier = Modifier.alpha(titleAlpha.value * 0.9f),
            )
        }
    }
}

@Composable
fun EmailQrDialog(
    address: String,
    onDismiss: () -> Unit,
) {
    val glass = LocalGhostGlass.current
    val matrix = remember(address) { QrCodeGenerator.encode(address) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC20E0512))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(28.dp),
                color = if (glass.isDark) Color(0xF52A1430) else Color(0xFAFFF6FB),
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(glass.glassHighlight, glass.accentPink.copy(alpha = 0.6f), glass.accentLavender.copy(alpha = 0.5f)),
                    ),
                ),
                shadowElevation = 18.dp,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GhostMascot(size = 28.dp, mood = GhostMood.HAPPY)
                        Text(
                            text = "Share Email QR",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(216.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val count = matrix.size
                            val cell = size.width / count.toFloat()
                            val dotColor = Color(0xFF241029)
                            for (y in 0 until count) {
                                for (x in 0 until count) {
                                    if (matrix[y][x]) {
                                        drawRect(
                                            color = dotColor,
                                            topLeft = Offset(x * cell, y * cell),
                                            size = Size(cell + 0.5f, cell + 0.5f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = address,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    TextButton(onClick = onDismiss) {
                        Text("Close", color = glass.accentPink, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

fun Modifier.errorShake(trigger: Int): Modifier = composed {
    val offsetX = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            offsetX.snapTo(0f)
            val pattern = listOf(-14f, 14f, -11f, 11f, -6f, 6f, 0f)
            pattern.forEach { target ->
                offsetX.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 48, easing = FastOutSlowInEasing),
                )
            }
        }
    }
    this.graphicsLayer {
        translationX = offsetX.value
    }
}

@Composable
fun GlassSnackbarHost(
    hostState: androidx.compose.material3.SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGhostGlass.current
    androidx.compose.material3.SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        Surface(
            shape = CircleShape,
            color = if (glass.isDark) Color(0xE036163C) else Color(0xEAFFE4F2),
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(glass.glassHighlight, glass.accentPink.copy(alpha = 0.6f), glass.accentLavender.copy(alpha = 0.55f)),
                ),
            ),
            shadowElevation = 8.dp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GhostMascot(
                    size = 20.dp,
                    mood = GhostMood.HAPPY,
                )
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
