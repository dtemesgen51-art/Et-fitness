package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

data class EthiopianDishHint(
    val id: String,
    val label: String,
    val promptHint: String
)

val ETHIOPIAN_DISH_HINTS = listOf(
    EthiopianDishHint("auto", "Auto-Detect", ""),
    EthiopianDishHint("beyaynetu", "Beyaynetu", "Ethiopian Beyaynetu mixed fasting platter on teff injera"),
    EthiopianDishHint("shiro", "Shiro / Misir", "Ethiopian Shiro Wat or Misir Wat lentil stew with injera"),
    EthiopianDishHint("tibs", "Tibs", "Ethiopian Beef or Lamb Tibs sauteed with onions and rosemary"),
    EthiopianDishHint("doro_wat", "Doro Wat", "Ethiopian Doro Wat spicy chicken stew with boiled egg and injera"),
    EthiopianDishHint("kitfo", "Kitfo", "Ethiopian Kitfo minced beef with niter kibbeh, ayib, and gomen"),
    EthiopianDishHint("firfir", "Firfir", "Ethiopian Firfir shredded injera tossed in berbere sauce"),
    EthiopianDishHint("genfo", "Genfo / Chechebsa", "Ethiopian Genfo porridge or Chechebsa flatbread with kibbeh and honey")
)

@Composable
fun CameraFramingOverlay(
    hintLabel: String,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val infiniteTransition = rememberInfiniteTransition(label = "reticle_pulse")
    val lineProgress by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.84f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line_progress"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val insetX = w * 0.10f
            val insetY = h * 0.14f
            val cornerLen = minOf(w, h) * 0.10f
            val stroke = 4.dp.toPx()

            // Top-left corner
            drawLine(accent, Offset(insetX, insetY), Offset(insetX + cornerLen, insetY), stroke, StrokeCap.Round)
            drawLine(accent, Offset(insetX, insetY), Offset(insetX, insetY + cornerLen), stroke, StrokeCap.Round)

            // Top-right corner
            drawLine(accent, Offset(w - insetX, insetY), Offset(w - insetX - cornerLen, insetY), stroke, StrokeCap.Round)
            drawLine(accent, Offset(w - insetX, insetY), Offset(w - insetX, insetY + cornerLen), stroke, StrokeCap.Round)

            // Bottom-left corner
            drawLine(accent, Offset(insetX, h - insetY), Offset(insetX + cornerLen, h - insetY), stroke, StrokeCap.Round)
            drawLine(accent, Offset(insetX, h - insetY), Offset(insetX, h - insetY - cornerLen), stroke, StrokeCap.Round)

            // Bottom-right corner
            drawLine(accent, Offset(w - insetX, h - insetY), Offset(w - insetX - cornerLen, h - insetY), stroke, StrokeCap.Round)
            drawLine(accent, Offset(w - insetX, h - insetY), Offset(w - insetX, h - insetY - cornerLen), stroke, StrokeCap.Round)

            // Subtle sweeping scan line
            val yPos = insetY + (h - 2f * insetY) * lineProgress
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, accent.copy(alpha = 0.72f), Color.Transparent),
                    startX = insetX,
                    endX = w - insetX
                ),
                start = Offset(insetX + 6f, yPos),
                end = Offset(w - insetX - 6f, yPos),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Surface(
            color = Color(0xAA101417),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = hintLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
fun ScanningMealPreviewBox(
    bitmap: Bitmap,
    statusLabel: String,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "analyzing_beam")
    val beamY by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_y"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(18.dp))
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Captured Ethiopian meal being analyzed",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55000000))
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val y = size.height * beamY
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            accent.copy(alpha = 0.55f),
                            accent.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        startY = (y - 50f).coerceAtLeast(0f),
                        endY = (y + 50f).coerceAtMost(size.height)
                    )
                )
                drawLine(
                    color = accent,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 3.dp.toPx()
                )
            }
        }
        CircularProgressIndicator(color = accent)
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Estimating injera, wat, macros, minerals & vitamins…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MacroSplitProgressBar(
    proteinGrams: Double,
    carbsGrams: Double,
    fatsGrams: Double,
    modifier: Modifier = Modifier
) {
    val pCal = (proteinGrams * 4.0).coerceAtLeast(0.0)
    val cCal = (carbsGrams * 4.0).coerceAtLeast(0.0)
    val fCal = (fatsGrams * 9.0).coerceAtLeast(0.0)
    val total = max(pCal + cCal + fCal, 1.0)

    val pFrac by animateFloatAsState(
        targetValue = (pCal / total).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "p_frac"
    )
    val cFrac by animateFloatAsState(
        targetValue = (cCal / total).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "c_frac"
    )
    val fFrac by animateFloatAsState(
        targetValue = (fCal / total).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "f_frac"
    )

    val proteinColor = MaterialTheme.colorScheme.primary
    val carbsColor = Color(0xFF38BDF8)
    val fatsColor = MaterialTheme.colorScheme.secondary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (pFrac > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(pFrac)
                        .fillMaxHeight()
                        .background(proteinColor)
                )
            }
            if (cFrac > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(cFrac)
                        .fillMaxHeight()
                        .background(carbsColor)
                )
            }
            if (fFrac > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(fFrac)
                        .fillMaxHeight()
                        .background(fatsColor)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Protein ${(pFrac * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = proteinColor,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Carbs ${(cFrac * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = carbsColor,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Fats ${(fFrac * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = fatsColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
