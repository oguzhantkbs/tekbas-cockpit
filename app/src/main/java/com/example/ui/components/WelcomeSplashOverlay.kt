package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HeroImageFitMode
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.LocalCockpitPalette
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun WelcomeSplashOverlay(
    visible: Boolean,
    replayToken: Int,
    heroImagePath: String?,
    heroImageFitMode: HeroImageFitMode,
    heroImageVersion: Long,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current

    var showContent by remember(replayToken) { mutableStateOf(false) }

    LaunchedEffect(visible, replayToken) {
        if (visible) {
            showContent = false
            delay(60L)
            showContent = true
            delay(2700L)
            onDismiss()
        }
    }

    val heroBitmap = remember(heroImagePath, heroImageVersion) {
        if (heroImagePath.isNullOrBlank()) null
        else runCatching {
            val file = File(heroImagePath)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
        }.getOrNull()
    }

    val scaleAnim by animateFloatAsState(
        targetValue = if (showContent) 1f else 0.88f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "splashScale"
    )
    val alphaAnim by animateFloatAsState(
        targetValue = if (showContent) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "splashAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splashSweep")
    val sweepFraction by infiniteTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing)
        ),
        label = "lightSweep"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(420)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            palette.elevated,
                            palette.background,
                            palette.rail
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
                .testTag("welcome_splash_overlay"),
            contentAlignment = Alignment.Center
        ) {
            // Sweeping golden / theme metallic light streak across the cockpit
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = size.width * sweepFraction
                val streakWidth = size.width * 0.28f
                val path = Path().apply {
                    moveTo(x - streakWidth, 0f)
                    lineTo(x, 0f)
                    lineTo(x - size.width * 0.14f, size.height)
                    lineTo(x - streakWidth - size.width * 0.14f, size.height)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.accentSecondary.copy(alpha = 0.1f),
                            palette.accent.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        startX = x - streakWidth - size.width * 0.14f,
                        endX = x
                    )
                )

                // Top & bottom subtle horizon accent lines
                val lineYTop = size.height * 0.16f
                val lineYBottom = size.height * 0.84f
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, palette.accentSecondary.copy(alpha = 0.5f), Color.Transparent)
                    ),
                    start = Offset(size.width * 0.12f, lineYTop),
                    end = Offset(size.width * 0.88f, lineYTop),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, palette.accent.copy(alpha = 0.55f), Color.Transparent)
                    ),
                    start = Offset(size.width * 0.12f, lineYBottom),
                    end = Offset(size.width * 0.88f, lineYBottom),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }

            Column(
                modifier = Modifier
                    .scale(scaleAnim)
                    .alpha(alphaAnim)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Emblem / Custom Photo Medallion
                Surface(
                    shape = CircleShape,
                    color = palette.surface,
                    border = BorderStroke(
                        width = 2.dp,
                        brush = Brush.linearGradient(
                            listOf(palette.accent, palette.accentSecondary, palette.accent)
                        )
                    ),
                    shadowElevation = 18.dp,
                    modifier = Modifier.size(128.dp)
                ) {
                    if (heroBitmap != null) {
                        Image(
                            bitmap = heroBitmap,
                            contentDescription = "Cengiz Tekbaş Araç Amblemi",
                            contentScale = if (heroImageFitMode == HeroImageFitMode.COVER) {
                                ContentScale.Crop
                            } else {
                                ContentScale.Fit
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(if (heroImageFitMode == HeroImageFitMode.EMBLEM) 14.dp else 0.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Canvas(modifier = Modifier.size(width = 64.dp, height = 38.dp)) {
                                val w = size.width
                                val h = size.height
                                val wing = Path().apply {
                                    moveTo(w * 0.06f, h * 0.74f)
                                    lineTo(w * 0.42f, h * 0.14f)
                                    lineTo(w * 0.94f, h * 0.14f)
                                    lineTo(w * 0.75f, h * 0.46f)
                                    lineTo(w * 0.45f, h * 0.46f)
                                    lineTo(w * 0.27f, h * 0.88f)
                                    close()
                                }
                                drawPath(
                                    path = wing,
                                    brush = Brush.linearGradient(
                                        listOf(palette.accent, palette.accentSecondary)
                                    )
                                )
                                drawLine(
                                    color = palette.textPrimary,
                                    start = Offset(w * 0.52f, h * 0.76f),
                                    end = Offset(w * 0.90f, h * 0.76f),
                                    strokeWidth = 5f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "HOŞ GELDİNİZ",
                    style = TextStyle(
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        letterSpacing = 6.sp,
                        color = palette.accent.copy(alpha = 0.9f)
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(2.5.dp)
                            .background(
                                Brush.horizontalGradient(listOf(Color.Transparent, palette.accent))
                            )
                    )
                    Text(
                        text = "CENGİZ TEKBAŞ",
                        style = TextStyle(
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 34.sp,
                            letterSpacing = 3.5.sp,
                            brush = Brush.linearGradient(
                                listOf(palette.textPrimary, palette.accent, palette.accentSecondary)
                            ),
                            shadow = Shadow(
                                color = palette.accent.copy(alpha = 0.42f),
                                offset = Offset.Zero,
                                blurRadius = 18f
                            )
                        ),
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(2.5.dp)
                            .background(
                                Brush.horizontalGradient(listOf(palette.accentSecondary, Color.Transparent))
                            )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Güvenli ve Keyifli Sürüşler  •  Geçmek için dokunun",
                        style = TextStyle(
                            fontFamily = ChakraPetchFontFamily,
                            fontSize = 13.sp,
                            color = palette.textSecondary
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
