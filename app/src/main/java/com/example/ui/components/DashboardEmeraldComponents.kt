package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.EthioHaptics
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.MealLog
import com.example.model.PlanTier
import com.example.model.SubscriptionStatus
import com.example.model.UserProfile
import com.example.model.WorkoutLog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Hero welcome card matching the emerald-obsidian & warm gold aesthetic.
 */
@Composable
fun HeroWelcomeActionCard(
    firstName: String,
    goalLabel: String,
    subscriptionInfo: EffectiveSubscriptionInfo,
    onOpenScanner: () -> Unit,
    onOpenWorkouts: () -> Unit
) {
    val view = LocalView.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVar = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = surface,
        border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            primary.copy(alpha = 0.22f),
                            surfaceVar.copy(alpha = 0.55f),
                            surface
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "READY TO TRAIN • ${goalLabel.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondary,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    HeroTierChip(subscriptionInfo = subscriptionInfo)
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Selam, $firstName!",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Stay consistent with guided workouts & balanced Ethiopian nutrition.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            EthioHaptics.tap(view)
                            onOpenScanner()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = secondary,
                            contentColor = Color(0xFF1F1300)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("hero_ai_scan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("AI Food Scan", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            EthioHaptics.tap(view)
                            onOpenWorkouts()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("hero_start_workout_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircleFilled,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Start Workout", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTierChip(subscriptionInfo: EffectiveSubscriptionInfo) {
    val label = when {
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.PREMIUM ->
            "PRO • ${subscriptionInfo.daysRemaining}d"
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.ECONOMY ->
            "ECO • ${subscriptionInfo.daysRemaining}d"
        subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION -> "PENDING"
        subscriptionInfo.status == SubscriptionStatus.EXPIRED -> "EXPIRED"
        else -> "FREE"
    }
    val accent = when {
        subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.PREMIUM -> MaterialTheme.colorScheme.secondary
        subscriptionInfo.isPaidActive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * 2x2 KPI stat grid displaying strictly real user metrics from Firestore.
 */
@Composable
fun DashboardKpiGrid(
    consumedCalories: Int,
    dailyCalorieGoal: Int,
    glassesToday: Int,
    currentWeightKg: Double,
    workoutStreak: Int
) {
    val remaining = (dailyCalorieGoal - consumedCalories).coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiStatCard(
                label = "Calories Logged",
                value = "$consumedCalories",
                unit = "kcal",
                subtitle = "$remaining kcal remaining",
                icon = Icons.Rounded.LocalFireDepartment,
                iconTint = MaterialTheme.colorScheme.secondary,
                unitColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                label = "Hydration Today",
                value = "$glassesToday",
                unit = "/ 8",
                subtitle = if (glassesToday >= 8) "Daily goal reached!" else "Daily goal: 8 glasses",
                icon = Icons.Rounded.WaterDrop,
                iconTint = MaterialTheme.colorScheme.primary,
                unitColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiStatCard(
                label = "Current Weight",
                value = "%.1f".format(currentWeightKg),
                unit = "kg",
                subtitle = "Goal: $dailyCalorieGoal kcal/day",
                icon = Icons.Rounded.MonitorWeight,
                iconTint = MaterialTheme.colorScheme.primary,
                unitColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                label = "Workout Streak",
                value = "$workoutStreak",
                unit = "days",
                subtitle = if (workoutStreak > 0) "Keep it going!" else "Log today's session",
                icon = Icons.Rounded.EmojiEvents,
                iconTint = MaterialTheme.colorScheme.secondary,
                unitColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiStatCard(
    label: String,
    value: String,
    unit: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    unitColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelLarge,
                    color = unitColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 7-day calorie & workout activity tracker built with Compose Canvas from real Firestore records.
 */
@Composable
fun WeeklyProgressTrackerCard(
    dailyCalorieGoal: Int,
    recentMeals: List<MealLog>,
    recentWorkouts: List<WorkoutLog>
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val daySlots = remember(recentMeals, recentWorkouts) {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        (0..6).map {
            val key = keyFmt.format(cal.time)
            val label = dayFmt.format(cal.time)
            val kcal = recentMeals.filter { m -> m.dateKey == key }.sumOf { m -> m.calories }
            val completedExercises = recentWorkouts
                .filter { w -> w.dateKey == key }
                .sumOf { w -> w.completedExerciseIds.size }
            cal.add(Calendar.DAY_OF_YEAR, 1)
            Triple(label, kcal, completedExercises)
        }
    }

    val maxKcal = remember(daySlots, dailyCalorieGoal) {
        maxOf(dailyCalorieGoal, daySlots.maxOfOrNull { it.second } ?: 0, 1200).toFloat()
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weekly Progress Tracker",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Calories logged & daily target (last 7 days)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = primary, label = "kcal")
                    LegendDot(color = secondary, label = "goal")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val slotCount = daySlots.size
                    val slotWidth = size.width / slotCount
                    val barWidth = (slotWidth * 0.48f).coerceAtMost(36.dp.toPx())
                    val topPad = 14.dp.toPx()
                    val chartHeight = size.height - topPad - 6.dp.toPx()
                    val targetY = topPad + chartHeight * (1f - (dailyCalorieGoal.toFloat() / maxKcal).coerceIn(0f, 1f))

                    // Subtle goal target line in warm gold
                    val goalPath = Path().apply {
                        moveTo(0f, targetY)
                        lineTo(size.width, targetY)
                    }
                    drawPath(
                        path = goalPath,
                        color = secondary.copy(alpha = 0.7f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Calorie bars with gradient
                    daySlots.forEachIndexed { idx, (_, kcal, workoutsDone) ->
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        // Background track bar
                        drawRoundRect(
                            color = trackColor.copy(alpha = 0.45f),
                            topLeft = Offset(left, topPad),
                            size = Size(barWidth, chartHeight),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )

                        val fraction = (kcal.toFloat() / maxKcal).coerceIn(0f, 1f)
                        val barHeight = (chartHeight * fraction).coerceAtLeast(if (kcal > 0) 8.dp.toPx() else 0f)
                        if (barHeight > 0f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(primary, primary.copy(alpha = 0.45f))
                                ),
                                topLeft = Offset(left, topPad + chartHeight - barHeight),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                        }
                        // Gold marker dot for days with completed workout exercises
                        if (workoutsDone > 0) {
                            drawCircle(
                                color = secondary,
                                radius = 4.dp.toPx(),
                                center = Offset(left + barWidth / 2f, targetY)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                daySlots.forEach { (dayLabel, _, _) ->
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Interactive quick-log card for updating user weight (Firestore-backed) plus instant water/workout actions.
 */
@Composable
fun LogTodaysProgressCard(
    currentWeightKg: Double,
    onSaveWeight: (Double) -> Unit,
    onAddWaterGlass: () -> Unit,
    onOpenWorkouts: () -> Unit
) {
    val view = LocalView.current
    var weightInput by remember(currentWeightKg) {
        mutableStateOf("%.1f".format(currentWeightKg))
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Log Today's Progress",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Update your weight or jump straight into activity logging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "New Weight (kg)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_weight_input")
                    )
                    Button(
                        onClick = {
                            val parsed = weightInput.trim().toDoubleOrNull()
                            if (parsed != null && parsed in 25.0..350.0) {
                                EthioHaptics.success(view)
                                onSaveWeight(parsed)
                            }
                        },
                        enabled = (weightInput.trim().toDoubleOrNull() ?: 0.0) in 25.0..350.0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("quick_save_weight_button")
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        EthioHaptics.tap(view)
                        onAddWaterGlass()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_log_water_button")
                ) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("+1 Glass Water", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        EthioHaptics.tap(view)
                        onOpenWorkouts()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_log_workout_button")
                ) {
                    Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log Workout", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * Curated Ethiopian nutrition & portion control guidance card matching the reference screenshot.
 */
@Composable
fun EthiopianNutritionTipsCard(
    onOpenScanner: () -> Unit
) {
    val view = LocalView.current
    val tips = remember {
        listOf(
            "Injera Portioning" to "Aim for 1 to 1.5 rolls of 100% teff injera per meal to balance complex carbs and iron while avoiding excess calories.",
            "Shiro & Lentil Protein" to "Pair Shiro or Misir Wat with fresh salad (Salata) and lighter oil for a high-protein, fiber-rich recovery meal.",
            "Tibs & Lean Cuts" to "Choose lean beef or chicken tibs grilled with minimal butter (kibe), rosemary, and plenty of tomatoes and peppers."
        )
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Ethiopian Nutrition & Portion Tips",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = {
                        EthioHaptics.tap(view)
                        onOpenScanner()
                    },
                    modifier = Modifier.testTag("nutrition_tips_scan_cta")
                ) {
                    Text("Scan meal", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            tips.forEach { (title, body) ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            EthioHaptics.tap(view)
                            onOpenScanner()
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
