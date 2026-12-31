package com.example.presentation.navigation

import android.graphics.Matrix
import android.graphics.PathMeasure as AndroidPathMeasure
import android.graphics.RectF
import androidx.core.graphics.PathParser
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BrandedLaunchScreen(
    isAppReady: Boolean,
    onAnimationFinished: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val darkTheme = isSystemInDarkTheme()
    val animatorDurationScale = remember {
        try {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
    }

    val totalDuration = 6000f
    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (animatorDurationScale == 0f) {
            animationProgress.snapTo(1f)
            onAnimationFinished()
        } else {
            animationProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = totalDuration.toInt(), easing = LinearEasing)
            )
            onAnimationFinished()
        }
    }

    val timeMs = animationProgress.value * totalDuration

    fun getProgress(start: Float, end: Float): Float {
        if (timeMs <= start) return 0f
        if (timeMs >= end) return 1f
        return (timeMs - start) / (end - start)
    }

    // UNIFORM CENTER ZOOM: Single shared scale value for the entire brand lockup group.
    // scaleX == scaleY, anchored strictly at TransformOrigin.Center.
    val zoomProgress = getProgress(0f, 5000f)
    val easedZoom = FastOutSlowInEasing.transform(zoomProgress)
    val logoScale = 0.35f + (1.45f * easedZoom)
    val logoAlpha = getProgress(0f, 600f)

    val hangerOutlineProg = getProgress(200f, 2000f)
    val ribbonOutlineProg = getProgress(800f, 2600f)
    val hangerFillProg = getProgress(1500f, 3000f)
    val ribbonFillProg = getProgress(1800f, 3200f)
    val textFillProg = getProgress(3000f, 4000f)
    val taglineProg = getProgress(4000f, 5000f)
    val loadingProg = getProgress(0f, 5500f)

    // SVG Paths (ViewBox 300x300) with automatic geometric centering
    val hangerPathStr = "M150 45 C150 35 158 27 168 27 C178 27 186 35 186 45 C186 55 150 65 150 72 L70 145 C65 150 68 158 75 158 L225 158 C232 158 235 150 230 145 Z"
    val ribbonPathStr = "M90 95 L120 165 L150 120 L180 165 L210 95"

    val hangerAndroidPath = remember {
        PathParser.createPathFromPathData(hangerPathStr).apply {
            val bounds = RectF()
            computeBounds(bounds, true)
            val matrix = Matrix()
            matrix.postTranslate(-bounds.centerX(), -bounds.centerY())
            matrix.postTranslate(150f, 150f)
            transform(matrix)
        }
    }

    val ribbonAndroidPath = remember {
        PathParser.createPathFromPathData(ribbonPathStr).apply {
            val bounds = RectF()
            computeBounds(bounds, true)
            val matrix = Matrix()
            matrix.postTranslate(-bounds.centerX(), -bounds.centerY())
            matrix.postTranslate(150f, 150f)
            transform(matrix)
        }
    }

    val hangerMeasure = remember { AndroidPathMeasure(hangerAndroidPath, false) }
    val ribbonMeasure = remember { AndroidPathMeasure(ribbonAndroidPath, false) }

    val hangerLength = hangerMeasure.length
    val ribbonLength = ribbonMeasure.length

    val primaryPlum = Color(0xFF6D28D9)
    val lavender = Color(0xFFC4B5FD)
    val bgColor = if (darkTheme) Color(0xFF120F18) else Color(0xFFFAFAFF)
    val primaryTextColor = if (darkTheme) Color(0xFFF5F0FA) else Color(0xFF1E272E)
    val secondaryTextColor = if (darkTheme) Color(0xFFC4B5FD) else Color(0xFF636E72)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .graphicsLayer(
                    alpha = logoAlpha,
                    scaleX = logoScale,
                    scaleY = logoScale,
                    transformOrigin = TransformOrigin.Center
                )
        ) {
            // Unified Logo Lockup (Icon + Wordmark grouped vertically together as one centered unit)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. Hanger Symbol at the TOP (190.dp)
                Canvas(
                    modifier = Modifier.size(190.dp)
                ) {
                    val scale = size.width / 300f
                    scale(scale, scale, pivot = Offset(150f, 150f)) {
                        // Hanger Outline
                        if (hangerOutlineProg > 0f) {
                            val dashLen = hangerLength
                            drawPath(
                                path = hangerAndroidPath.asComposePath(),
                                color = primaryPlum,
                                style = Stroke(
                                    width = 5f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(dashLen, dashLen),
                                        dashLen * (1f - hangerOutlineProg)
                                    )
                                )
                            )
                        }

                        // Hanger Fill
                        if (hangerFillProg > 0f) {
                            drawPath(
                                path = hangerAndroidPath.asComposePath(),
                                brush = Brush.verticalGradient(
                                    colors = listOf(primaryPlum, Color(0xFF5B21B6))
                                ),
                                alpha = hangerFillProg
                            )
                        }

                        // W Ribbon Outline
                        if (ribbonOutlineProg > 0f) {
                            val dashLen = ribbonLength
                            drawPath(
                                path = ribbonAndroidPath.asComposePath(),
                                color = lavender,
                                style = Stroke(
                                    width = 6f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(dashLen, dashLen),
                                        dashLen * (1f - ribbonOutlineProg)
                                    )
                                )
                            )
                        }

                        // Ribbon Fill - Plum to Lavender gradient
                        if (ribbonFillProg > 0f) {
                            drawPath(
                                path = ribbonAndroidPath.asComposePath(),
                                brush = Brush.linearGradient(
                                    colors = listOf(lavender, primaryPlum),
                                    start = Offset(90f, 95f),
                                    end = Offset(210f, 165f)
                                ),
                                alpha = ribbonFillProg,
                                style = Stroke(
                                    width = 9f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                // 2. WearWise Wordmark directly BELOW the hanger (42.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.graphicsLayer(alpha = textFillProg)
                ) {
                    Text(
                        text = "Wear",
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryTextColor,
                        letterSpacing = 1.5.sp
                    )
                    val wiseColorBrush = Brush.linearGradient(
                        colors = listOf(primaryPlum, lavender)
                    )
                    Text(
                        text = "Wise",
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        style = androidx.compose.ui.text.TextStyle(
                            brush = wiseColorBrush
                        ),
                        letterSpacing = 1.5.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // 3. Tagline
            val taglineAlpha = taglineProg
            Text(
                text = "DRESS SMART. LIVE STYLISH.",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 3.sp,
                color = secondaryTextColor.copy(alpha = taglineAlpha),
                modifier = Modifier
                    .graphicsLayer(alpha = taglineAlpha)
            )

            Spacer(Modifier.height(36.dp))

            // 4. Loading indicator
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(3.dp)
                    .background(secondaryTextColor.copy(alpha = 0.2f), RoundedCornerShape(1.5.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(loadingProg)
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(primaryPlum, lavender)
                            ),
                            RoundedCornerShape(1.5.dp)
                        )
                )
            }
        }
    }
}
