package com.memexpand.full.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** MIUI style rounded card. */
@Composable
fun MiCard(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 20.dp,
    verticalPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MiTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.card)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        content = content
    )
}

/** Circular usage ring with a smooth sweep gradient. */
@Composable
fun UsageRing(
    fraction: Float,
    gradient: List<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp,
    strokeWidth: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    val c = MiTheme.colors
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "usageRing"
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f + 2.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = c.track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (animated > 0.002f) {
                val brush = Brush.sweepGradient(
                    colors = gradient + gradient.first(),
                    center = Offset(this.size.width / 2f, this.size.height / 2f)
                )
                rotate(degrees = -90f, pivot = Offset(this.size.width / 2f, this.size.height / 2f)) {
                    drawArc(
                        brush = brush,
                        startAngle = 0f,
                        sweepAngle = 360f * animated,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
        content()
    }
}

/** Big MIUI pill button with accent gradient. */
@Composable
fun MiPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val c = MiTheme.colors
    val shape = RoundedCornerShape(28.dp)
    val brush = Brush.horizontalGradient(listOf(c.accentBright, c.accent))
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContentColor = Color.White
        ),
        elevation = null,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .background(brush, shape)
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.4.dp,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
        } else if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)
    }
}

/** Outlined / tinted pill button. */
@Composable
fun MiGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color? = null,
    container: Color? = null,
    borderColor: Color? = null,
    height: Dp = 52.dp,
    fontSize: Int = 16,
    enabled: Boolean = true
) {
    val c = MiTheme.colors
    val fg = contentColor ?: c.accent
    val bg = container ?: c.card
    val bd = borderColor ?: c.accent.copy(alpha = 0.18f)
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(bg)
            .border(1.dp, bd, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg.copy(alpha = if (enabled) 1f else 0.4f),
            fontSize = fontSize.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** Small dialog action buttons. */
@Composable
fun MiSmallGhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MiTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(c.cardAlt)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
    }
}

@Composable
fun MiSmallPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: List<Color>? = null
) {
    val c = MiTheme.colors
    val shape = RoundedCornerShape(24.dp)
    val brushColors = colors ?: listOf(c.accentBright, c.accent)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(brushColors))
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

/** Colored round icon badge. */
@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    size: Dp = 40.dp,
    iconSize: Dp = 21.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Centered stat inside the hero card. */
@Composable
fun StatCell(modifier: Modifier, label: String, value: String, valueColor: Color) {
    val c = MiTheme.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(text = label, fontSize = 12.sp, color = c.textSecondary, maxLines = 1)
    }
}

/** Thin vertical divider between stats. */
@Composable
fun StatDivider() {
    val c = MiTheme.colors
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(c.divider)
    )
}

/** Hairline horizontal divider. */
@Composable
fun ThinDivider() {
    val c = MiTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(c.divider)
    )
}