package com.whalion.deep.ui

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.whalion.deep.ui.theme.Abyss
import com.whalion.deep.ui.theme.Coral
import com.whalion.deep.ui.theme.Cream
import com.whalion.deep.ui.theme.Cyan
import com.whalion.deep.ui.theme.DeepWater
import com.whalion.deep.ui.theme.Gold
import com.whalion.deep.ui.theme.Horizon
import com.whalion.deep.ui.theme.Sky
import com.whalion.deep.ui.theme.SkyDeep
import com.whalion.deep.ui.theme.WaterTop
import com.whalion.deep.ui.theme.Foam
import com.whalion.deep.ui.theme.KelpLine
import com.whalion.deep.ui.theme.Mist
import com.whalion.deep.ui.theme.PixelFamily
import com.whalion.deep.ui.theme.SeaGreen
import com.whalion.deep.ui.theme.SurfaceWater
import com.whalion.deep.ui.theme.Trench
import com.whalion.deep.ui.theme.Violet
import com.whalion.deep.ui.theme.WhaleBlue
import com.whalion.deep.audio.Sfx
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

val LocalSfx = staticCompositionLocalOf<(Sfx) -> Unit> { {} }
val LocalHaptics = staticCompositionLocalOf { true }

val TierNames = listOf("", "Plankton", "Too Clever", "Schooler", "Rare", "Deep Cut", "One in a Whalion")


fun tierColor(tier: Int): Color = when (tier) {
    1 -> Mist
    2 -> Coral
    3 -> SeaGreen
    4 -> WhaleBlue
    5 -> Violet
    6 -> Gold
    else -> Mist
}

private val PixelShape = CutCornerShape(topStart = 12.dp, topEnd = 3.dp, bottomEnd = 12.dp, bottomStart = 3.dp)

@Composable
fun PixelCard(
    modifier: Modifier = Modifier,
    accent: Color = KelpLine,
    fill: Color = SurfaceWater,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else if (hovered) 1.008f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "card-scale",
    )
    val border by androidx.compose.animation.animateColorAsState(
        targetValue = if (hovered || pressed) accent else accent.copy(alpha = 0.82f),
        animationSpec = tween(160),
        label = "card-border",
    )
    val feedback = LocalSfx.current
    val haptics = LocalHapticFeedback.current
    val hapticsOn = LocalHaptics.current
    val click = if (onClick == null) Modifier else Modifier.clickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
    ) {
        feedback(Sfx.CLICK)
        if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(
                elevation = if (pressed) 2.dp else if (hovered) 9.dp else 5.dp,
                shape = PixelShape,
                ambientColor = accent.copy(alpha = 0.28f),
                spotColor = accent.copy(alpha = 0.24f),
            )
            .clip(PixelShape)
            .background(if (hovered) lerp(fill, accent, 0.045f) else fill)
            .border(if (pressed) 2.dp else 1.5.dp, border, PixelShape)
            .then(click)
    ) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 10.dp)
                .size(if (pressed) 9.dp else 6.dp)
                .background(accent.copy(alpha = if (pressed) 1f else 0.7f))
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
                .size(6.dp)
                .background(accent.copy(alpha = if (hovered) 1f else 0.45f))
        )
        Box(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun ChunkyButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Cyan,
    enabled: Boolean = true,
    icon: PxIcon? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        if (!enabled) 1f else if (pressed) 0.972f else if (hovered) 1.012f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 620f),
        label = "button-scale",
    )
    val shadowOffset by animateDpAsState(
        if (!enabled) 4.dp else if (pressed) 1.dp else if (hovered) 6.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "button-shadow",
    )
    val face by androidx.compose.animation.animateColorAsState(
        if (!enabled) DeepWater else if (pressed) lerp(color, Abyss, 0.14f) else if (hovered) lerp(color, Cream, 0.10f) else color,
        animationSpec = tween(110),
        label = "button-face",
    )
    val feedback = LocalSfx.current
    val haptics = LocalHapticFeedback.current
    val hapticsOn = LocalHaptics.current
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .graphicsLayer { scaleX = buttonScale; scaleY = buttonScale }
    ) {
        Box(
            Modifier
                .matchParentSize()
                .offset(0.dp, shadowOffset)
                .clip(PixelShape)
                .background(if (enabled) color.copy(alpha = 0.30f) else KelpLine.copy(alpha = 0.22f))
        )
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .shadow(
                    if (pressed) 1.dp else 4.dp,
                    PixelShape,
                    ambientColor = color.copy(alpha = 0.2f),
                    spotColor = color.copy(alpha = 0.16f),
                )
                .clip(PixelShape)
                .background(face)
                .border(if (pressed) 2.dp else 1.dp, if (enabled) color else KelpLine, PixelShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                ) {
                    feedback(Sfx.CLICK)
                    if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (icon != null) {
                    PixelIcon(icon, if (enabled) Abyss else Mist, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) Abyss else Mist,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun PixelIconButton(
    icon: PxIcon,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Cyan,
    size: Int = 42,
    selected: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.86f else if (hovered) 1.10f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "icon-scale",
    )
    val feedback = LocalSfx.current
    val haptics = LocalHapticFeedback.current
    val hapticsOn = LocalHaptics.current
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .size(size.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (selected) tint.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.dp, if (selected || hovered) tint.copy(alpha = 0.65f) else KelpLine, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                feedback(Sfx.CLICK)
                if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        PixelIcon(icon, if (hovered || selected) tint else tint.copy(alpha = 0.82f), size = (size * 0.46f).dp)
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null, trailingClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineMedium,
            color = Cream,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = Gold,
                modifier = if (trailingClick != null) Modifier.clickable { trailingClick() } else Modifier,
            )
        }
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            PixelIconButton(PxIcon.BACK, "Back", onBack)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Cream)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Mist)
            }
        }
        action?.invoke()
    }
}

@Composable
fun StrikeHearts(
    strikes: Int,
    max: Int = 3,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    val shake = remember { Animatable(0f) }
    val pulse = rememberInfiniteTransition(label = "last-heart")
    val pulseScale by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(640, easing = LinearEasing), RepeatMode.Reverse),
        label = "heartbeat",
    )
    LaunchedEffect(strikes) {
        if (strikes > 0) {
            shake.animateTo(-7f, tween(45))
            shake.animateTo(6f, tween(55))
            shake.animateTo(-4f, tween(50))
            shake.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 400f))
        }
    }
    val remaining = (max - strikes).coerceAtLeast(0)
    Row(
        modifier = modifier
            .graphicsLayer { translationX = shake.value }
            .semantics {
                contentDescription = "$remaining of $max hearts remaining"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until max) {
            val lost = i < strikes
            val lastAlive = !lost && remaining == 1 && i == strikes
            val scale by animateFloatAsState(
                if (lost) 0.68f else 1f,
                animationSpec = spring(dampingRatio = 0.48f, stiffness = 480f),
                label = "heart-$i",
            )
            val alpha by animateFloatAsState(if (lost) 0.38f else 1f, tween(220), label = "heart-alpha-$i")
            PixelIcon(
                icon = if (lost) PxIcon.HEART_CRACKED else PxIcon.HEART,
                tint = if (lost) Coral.copy(alpha = alpha) else Coral,
                size = 17.dp,
                modifier = Modifier
                    .padding(horizontal = 1.dp)
                    .graphicsLayer {
                        scaleX = if (lastAlive) scale * pulseScale else scale
                        scaleY = if (lastAlive) scale * pulseScale else scale
                    },
            )
        }
        if (showLabel) {
            Spacer(Modifier.width(7.dp))
            Text(
                text = if (remaining == 0) "0 LEFT" else "$remaining LEFT",
                style = MaterialTheme.typography.labelSmall,
                color = if (remaining <= 1) Coral else Mist,
            )
        }
    }
}

@Composable
fun TierChip(tier: Int, points: Int, compact: Boolean = false) {
    val color = tierColor(tier)
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(tierIcon(tier), color, size = 14.dp)
        Spacer(Modifier.width(5.dp))
        Text(
            text = TierNames.getOrElse(tier) { "Tier" } + "  " + points + " pts",
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
fun DepthBar(points: Int, modifier: Modifier = Modifier) {
    val fraction = (points / 7000f).coerceIn(0f, 1f)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = (points * 10).toString() + " m",
                style = MaterialTheme.typography.displaySmall,
                color = Cyan,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "/ 7,000 m",
                style = MaterialTheme.typography.labelSmall,
                color = Mist,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Trench)
                .border(1.dp, KelpLine, RoundedCornerShape(3.dp))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(10.dp)
                    .background(Brush.horizontalGradient(listOf(Cyan, WhaleBlue, Violet)))
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SURFACE", style = MaterialTheme.typography.labelSmall, color = Mist.copy(alpha = 0.7f))
            Text("TRENCH", style = MaterialTheme.typography.labelSmall, color = Mist.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun OceanBackdrop(
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    depthFraction: Float = 0.15f,
    showSky: Boolean = false,
    content: @Composable () -> Unit = {},
) {
    val dots = remember {
        val rng = Random(7)
        List(26) { Triple(rng.nextFloat(), rng.nextFloat(), 1.4f + rng.nextFloat() * 4.4f) }
    }
    val fish = remember {
        val rng = Random(29)
        List(7) {
            Triple(rng.nextFloat(), 0.14f + rng.nextFloat() * 0.72f, 0.035f + rng.nextFloat() * 0.085f)
        }
    }
    val bubbles = remember {
        val rng = Random(43)
        List(12) { Triple(rng.nextFloat(), rng.nextFloat(), 1.3f + rng.nextFloat() * 3.6f) }
    }
    val drift = oceanDrift(animate)
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val horizon = if (showSky) size.height * 0.31f else 0f
            if (showSky) {
                drawRect(
                    Brush.verticalGradient(
                        0f to Sky,
                        0.68f to Horizon,
                        1f to SkyDeep,
                        startY = 0f,
                        endY = horizon,
                    )
                )
                val sunX = size.width * 0.82f
                val sunY = horizon * 0.32f
                val sunR = size.minDimension * 0.062f
                drawCircle(Color(0x33FFE08A), sunR * 1.9f, Offset(sunX, sunY))
                drawCircle(Color(0xFFFFDE7A), sunR, Offset(sunX, sunY))
                drawCircle(Color(0xFFFFF3C4), sunR * 0.72f, Offset(sunX, sunY))
                val cloudShift = drift * size.width * 0.035f
                drawPixelCloud(Offset(size.width * 0.07f + cloudShift, horizon * 0.20f), size.minDimension / 360f, Foam)
                drawPixelCloud(Offset(size.width * 0.53f - cloudShift, horizon * 0.10f), size.minDimension / 410f, Foam.copy(alpha = 0.88f))
                drawPixelCloud(Offset(size.width * 0.77f + cloudShift, horizon * 0.55f), size.minDimension / 470f, Foam.copy(alpha = 0.78f))
                drawPixelCloud(Offset(size.width * 0.28f - cloudShift, horizon * 0.66f), size.minDimension / 520f, Foam.copy(alpha = 0.68f))
                drawRect(
                    Color(0xFF063B4A),
                    Offset(0f, horizon - size.height * 0.004f),
                    Size(size.width, size.height * 0.004f)
                )
            }
            drawRect(
                brush = Brush.verticalGradient(
                    0f to if (showSky) WaterTop else Color(0xFF0A2B3F),
                    0.48f to lerp(Color(0xFF08202F), Abyss, depthFraction.coerceIn(0f, 1f) * 0.7f),
                    1f to Abyss,
                    startY = horizon,
                    endY = size.height,
                ),
                topLeft = Offset(0f, horizon),
                size = Size(size.width, size.height - horizon),
            )
            if (showSky) {
                drawRect(
                    Brush.verticalGradient(
                        listOf(Horizon.copy(alpha = 0.34f), Color.Transparent),
                        startY = horizon,
                        endY = horizon + size.height * 0.16f,
                    ),
                    Offset(0f, horizon),
                    Size(size.width, size.height - horizon),
                )
            }
            val span = size.height - horizon
            if (span > 0f) {
                // A breathing surface, not a flat gradient.
                for (band in 0..3) {
                    val baseY = horizon + band * 5.5f
                    val path = Path()
                    path.moveTo(0f, baseY)
                    var x = 0f
                    while (x <= size.width) {
                        val wave = sin((x / size.width) * PI * 2.4f + drift * PI * 2f + band * 0.9f).toFloat()
                        path.lineTo(x, baseY + wave * (2.2f + band * 0.9f))
                        x += 7f
                    }
                    drawPath(
                        path,
                        Cyan.copy(alpha = 0.10f - band * 0.018f),
                        style = Stroke(width = 1.1f + band * 0.25f),
                    )
                }
                // Slow god-rays that follow the same current.
                val raySway = sin(drift * PI * 2f).toFloat() * size.width * 0.025f
                for (i in 0..2) {
                    val x0 = size.width * (0.18f + i * 0.29f) + raySway
                    val path = Path().apply {
                        moveTo(x0, horizon)
                        lineTo(x0 + size.width * 0.10f, horizon)
                        lineTo(x0 + size.width * 0.22f, horizon + span * 0.86f)
                        lineTo(x0 + size.width * 0.08f, horizon + span * 0.86f)
                        close()
                    }
                    drawPath(path, Brush.verticalGradient(
                        listOf(Cyan.copy(alpha = 0.055f), Color.Transparent),
                        startY = horizon, endY = horizon + span * 0.86f,
                    ))
                }
                // Pixel fish crossing the open water.
                fish.forEachIndexed { index, (fx, fy, speed) ->
                    val travel = if (animate) (fx + drift * speed * 7f) % 1f else fx
                    val x = travel * size.width * 1.16f - size.width * 0.08f
                    val y = horizon + fy * span + sin(drift * PI * 2f + index).toFloat() * 5f
                    drawPixelFish(
                        Offset(x, y),
                        size.minDimension / 380f,
                        (if (index % 3 == 0) Gold else Cyan).copy(alpha = 0.16f + (index % 2) * 0.05f),
                        flip = index % 2 == 0,
                    )
                }
                // Bubbles rise against the drift.
                bubbles.forEach { (bx, by, radius) ->
                    val rise = if (animate) (by + drift * (0.35f + radius * 0.04f)) % 1f else by
                    drawCircle(
                        Cyan.copy(alpha = 0.12f),
                        radius = radius * (size.minDimension / 430f).coerceIn(0.7f, 1.6f),
                        center = Offset(bx * size.width, horizon + (1f - rise) * span),
                        style = Stroke(width = 1.1f),
                    )
                }
                drawPixelKelp(Offset(size.width * 0.055f, size.height), size.minDimension / 420f, drift, SeaGreen.copy(alpha = 0.22f))
                drawPixelKelp(Offset(size.width * 0.94f, size.height), size.minDimension / 390f, drift + 0.35f, SeaGreen.copy(alpha = 0.16f))
            }
            val rng = Random(11)
            dots.forEach { (bx, baseY, radius) ->
                val span = size.height - horizon
                if (span <= 0f) return@forEach
                val y = if (animate) ((baseY + drift * (0.4f + rng.nextFloat() * 0.6f)) % 1f) else baseY
                drawCircle(
                    color = Cyan.copy(alpha = 0.05f + rng.nextFloat() * 0.10f),
                    radius = radius * (size.minDimension / 420f).coerceIn(0.7f, 1.7f),
                    center = Offset(bx * size.width, horizon + (1f - y) * span),
                )
            }
            val ray = Path().apply {
                moveTo(size.width * 0.1f, horizon)
                lineTo(size.width * 0.32f, horizon)
                lineTo(size.width * 0.54f, size.height * 0.72f)
                lineTo(size.width * 0.18f, size.height * 0.72f)
                close()
            }
            drawPath(ray, Brush.verticalGradient(listOf(Cyan.copy(alpha = 0.10f), Color.Transparent)))
        }
        content()
    }
}

@Composable
private fun oceanDrift(animate: Boolean): Float {
    if (!animate) return 0f
    val transition = rememberInfiniteTransition(label = "ocean")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift",
    )
    return drift
}

private fun DrawScope.drawPixelFish(center: Offset, unit: Float, color: Color, flip: Boolean) {
    val u = unit.coerceIn(0.55f, 1.6f)
    val dir = if (flip) -1f else 1f
    // Chunky body, tail and one bright eye. No rounded vector fish.
    drawRect(color, Offset(center.x - 9f * u, center.y - 3f * u), Size(18f * u, 7f * u))
    drawRect(color, Offset(center.x + 7f * u * dir, center.y - 2f * u), Size(4f * u, 5f * u))
    drawRect(color, Offset(center.x - 14f * u * dir, center.y - 5f * u), Size(6f * u, 10f * u))
    drawRect(color.copy(alpha = 0.75f), Offset(center.x - 2f * u, center.y - 6f * u), Size(7f * u, 3f * u))
    drawRect(Abyss.copy(alpha = 0.75f), Offset(center.x - 5f * u * dir, center.y - 1f * u), Size(2f * u, 2f * u))
}

private fun DrawScope.drawPixelKelp(origin: Offset, unit: Float, sway: Float, color: Color) {
    val u = unit.coerceIn(0.5f, 1.5f)
    var x = origin.x
    for (i in 0..11) {
        val bend = sin(sway * PI * 2f + i * 0.55f).toFloat() * (3.8f * u)
        val y = origin.y - i * 9f * u
        drawRect(color, Offset(x + bend - 2f * u, y - 9f * u), Size(4f * u, 10f * u))
        if (i % 3 == 0) {
            drawRect(color.copy(alpha = color.alpha * 0.8f), Offset(x + bend + 2f * u, y - 5f * u), Size(5f * u, 2.5f * u))
        }
        x += bend * 0.08f
    }
}

private fun DrawScope.drawPixelCloud(origin: Offset, unit: Float, color: Color) {
    val u = unit.coerceIn(0.45f, 1.35f)
    drawRect(color.copy(alpha = 0.45f), Offset(origin.x - 14f * u, origin.y + 12f * u), Size(96f * u, 6f * u))
    drawRect(color, Offset(origin.x, origin.y + 3f * u), Size(62f * u, 11f * u))
    drawRect(color, Offset(origin.x + 9f * u, origin.y - 5f * u), Size(30f * u, 12f * u))
    drawRect(color, Offset(origin.x + 17f * u, origin.y - 11f * u), Size(16f * u, 10f * u))
    drawRect(color.copy(alpha = 0.9f), Offset(origin.x - 8f * u, origin.y + 8f * u), Size(22f * u, 7f * u))
}

@Composable
fun WhaleArt(
    stage: Int,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    tint: Color = Cyan,
    creature: Boolean = false,
) {
    val bob = whaleBob(animate)
    Canvas(
        modifier.semantics {
            contentDescription = if (creature) "A logged deep-sea resident" else "Your pixel whale, stage " + stage
        }
    ) {
        val u = size.minDimension / 24f
        val cx = size.width / 2f
        val cy = size.height / 2f + (if (animate) (bob - 0.5f) * u * 0.8f else 0f)
        val body = tint
        val shade = tint.copy(alpha = 0.55f)
        val dark = Abyss
        // tail
        this.drawRect(shade, Offset(cx + u * 6, cy - u * 2), Size(u * 3, u * 2))
        this.drawRect(shade, Offset(cx + u * 6, cy + u * 1, ), Size(u * 3, u * 2))
        this.drawRect(shade, Offset(cx + u * 7, cy - u * 3, ), Size(u * 2, u * 6))
        // body
        this.drawRect(body, Offset(cx - u * 6, cy - u * 3), Size(u * 12, u * 6))
        this.drawRect(body, Offset(cx - u * 8, cy - u * 2), Size(u * 2, u * 4))
        this.drawRect(body, Offset(cx - u * 4, cy - u * 4), Size(u * 8, u * 2))
        // belly
        this.drawRect(Cream.copy(alpha = 0.25f), Offset(cx - u * 4, cy + u * 1), Size(u * 9, u * 2))
        // fin
        this.drawRect(shade, Offset(cx - u, cy + u * 2), Size(u * 3, u * 2))
        // eye
        this.drawRect(dark, Offset(cx - u * 5, cy - u), Size(u, u))
        this.drawRect(Mist, Offset(cx - u * 5, cy - u), Size(u * 0.5f, u * 0.5f))
        // spout
        val spout = 0.6f + if (animate) bob * 0.5f else 0.7f
        this.drawRect(Cyan.copy(alpha = 0.7f), Offset(cx - u * 2, cy - u * 6 - u * spout), Size(u, u * 2))
        this.drawRect(Cyan.copy(alpha = 0.4f), Offset(cx - u * 3, cy - u * 7 - u * spout), Size(u, u))
        this.drawRect(Cyan.copy(alpha = 0.4f), Offset(cx - u, cy - u * 7 - u * spout), Size(u, u))
        if (stage >= 3) {
            this.drawRect(Gold, Offset(cx - u * 4, cy - u * 5), Size(u, u))
        }
        if (stage >= 5) {
            this.drawRect(Gold, Offset(cx + u * 1, cy + u * 3), Size(u * 2, u))
        }
    }
}

@Composable
private fun whaleBob(animate: Boolean): Float {
    if (!animate) return 0f
    val transition = rememberInfiniteTransition(label = "whale")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "bob",
    )
    return bob
}

@Composable
fun LoadingScreen(message: String = "Descending…") {
    OceanBackdrop(Modifier.fillMaxSize(), animate = false) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WhaleArt(3, Modifier.size(160.dp))
            Spacer(Modifier.height(20.dp))
            Text(message, style = MaterialTheme.typography.titleMedium, color = Cyan)
        }
    }
}

@Composable
fun EmptyState(icon: PxIcon, title: String, body: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PixelIcon(icon, Cyan.copy(alpha = 0.85f), size = 44.dp)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Cream, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Mist, textAlign = TextAlign.Center)
    }
}

fun Float.lerpTo(other: Float, t: Float): Float = this + (other - this) * t