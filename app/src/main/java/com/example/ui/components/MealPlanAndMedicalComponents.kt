package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.EthioFitnessRules
import com.example.core.EthioNotificationHelper
import com.example.core.LocalizedStrings
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.EthioReminderAlarm
import com.example.model.GeneratedDailyMealPlan
import com.example.model.MealBudgetTier
import com.example.model.PlanTier
import com.example.model.PlannedMealItem
import com.example.model.ReminderCategory
import com.example.model.UiState
import com.example.model.UserProfile

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyMealPlanCard(
    strings: LocalizedStrings,
    profile: UserProfile,
    subscriptionInfo: EffectiveSubscriptionInfo,
    mealPlanState: UiState<GeneratedDailyMealPlan>?,
    onGenerateMealPlan: (MealBudgetTier) -> Unit,
    onOpenMedicalModal: () -> Unit,
    onOpenUpgradePremium: () -> Unit
) {
    var selectedBudget by remember(profile.mealBudgetTier) {
        mutableStateOf(MealBudgetTier.fromRaw(profile.mealBudgetTier))
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (subscriptionInfo.canUseDailyMealPlanPrep) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        imageVector = if (subscriptionInfo.canUseDailyMealPlanPrep) {
                            Icons.Rounded.Restaurant
                        } else {
                            Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.dailyMealPlanTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Budget Tier Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.budgetTierLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val budgetOptions = listOf(
                        MealBudgetTier.BUDGET to strings.budgetLow,
                        MealBudgetTier.STANDARD to strings.budgetStandard,
                        MealBudgetTier.HIGH_PROTEIN to strings.budgetHighProtein
                    )
                    budgetOptions.forEach { (tier, label) ->
                        FilterChip(
                            selected = selectedBudget == tier,
                            onClick = { selectedBudget = tier },
                            label = { Text(label) },
                            modifier = Modifier.testTag("budget_tier_chip_${tier.wireValue}")
                        )
                    }
                }
            }

            // Medical condition summary + quick edit trigger
            Surface(
                onClick = onOpenMedicalModal,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meal_plan_medical_button")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalHospital,
                        contentDescription = strings.medicalTitle,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.medicalTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val cond = profile.medicalCondition?.takeIf { it.isNotBlank() } ?: "None"
                        val meds = profile.medications?.takeIf { it.isNotBlank() } ?: "None"
                        Text(
                            text = "$cond • Meds: $meds",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!subscriptionInfo.canUseDailyMealPlanPrep) {
                Text(
                    text = "Unlock Gemini daily meal prep with exact grams for Shiro, Misir, Tibs & accessible Ethiopian budget meals on Premium.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenUpgradePremium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color(0xFF1F1300)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.choosePremium, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { onGenerateMealPlan(selectedBudget) },
                    enabled = mealPlanState !is UiState.Loading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_daily_meal_plan_button")
                ) {
                    if (mealPlanState is UiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(strings.generatingMealPlan)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.generateMealPlanBtn)
                    }
                }

                when (mealPlanState) {
                    is UiState.Error -> {
                        Text(
                            text = mealPlanState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    is UiState.Success -> {
                        val plan = mealPlanState.data
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${plan.planTitle} • ${plan.totalCalories} kcal",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${plan.budgetLabel} — ${plan.medicalGuidanceNote}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        plan.meals.forEach { mealItem ->
                            PlannedMealItemCard(strings = strings, item = mealItem)
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun PlannedMealItemCard(strings: LocalizedStrings, item: PlannedMealItem) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.mealType.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = item.dishName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${item.calories} kcal",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "${item.proteinGrams}g P • ${item.carbsGrams}g C • ${item.fatsGrams}g F",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (item.ingredientsByGram.isNotEmpty()) {
                Text(
                    text = strings.ingredientsByGramLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                item.ingredientsByGram.forEach { ing ->
                    Text(
                        text = "• $ing",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (item.preparationSteps.isNotEmpty()) {
                Text(
                    text = strings.prepStepsLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                item.preparationSteps.forEachIndexed { index, step ->
                    Text(
                        text = "${index + 1}. $step",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicalConditionModal(
    strings: LocalizedStrings,
    currentCondition: String?,
    currentMedications: String?,
    currentBudgetTier: MealBudgetTier,
    isSaving: Boolean,
    onSave: (condition: String, medications: String, budgetTier: MealBudgetTier) -> Unit,
    onDismiss: () -> Unit
) {
    var conditionText by remember(currentCondition) { mutableStateOf(currentCondition.orEmpty()) }
    var medicationsText by remember(currentMedications) { mutableStateOf(currentMedications.orEmpty()) }
    var selectedBudget by remember(currentBudgetTier) { mutableStateOf(currentBudgetTier) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.LocalHospital,
                contentDescription = strings.medicalTitle,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(strings.medicalTitle, style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.securityVaultSubtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EthioFitnessRules.MEDICAL_CONDITION_PRESETS.forEach { preset ->
                        val isSelected = if (preset == "None") {
                            conditionText.isBlank()
                        } else {
                            conditionText.contains(preset, ignoreCase = true)
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                conditionText = if (preset == "None") {
                                    ""
                                } else if (conditionText.isBlank()) {
                                    preset
                                } else if (!conditionText.contains(preset, ignoreCase = true)) {
                                    "$conditionText, $preset"
                                } else {
                                    conditionText
                                }
                            },
                            label = { Text(preset) }
                        )
                    }
                }

                OutlinedTextField(
                    value = conditionText,
                    onValueChange = { conditionText = it },
                    label = { Text(strings.medicalConditionLabel) },
                    leadingIcon = { Icon(Icons.Rounded.LocalHospital, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("medical_condition_input")
                )

                OutlinedTextField(
                    value = medicationsText,
                    onValueChange = { medicationsText = it },
                    label = { Text(strings.medicationsLabel) },
                    leadingIcon = { Icon(Icons.Rounded.Medication, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("medical_medications_input")
                )

                Text(strings.budgetTierLabel, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        MealBudgetTier.BUDGET to strings.budgetLow,
                        MealBudgetTier.STANDARD to strings.budgetStandard,
                        MealBudgetTier.HIGH_PROTEIN to strings.budgetHighProtein
                    ).forEach { (tier, label) ->
                        FilterChip(
                            selected = selectedBudget == tier,
                            onClick = { selectedBudget = tier },
                            label = { Text(label) }
                        )
                    }
                }

                Text(
                    text = strings.medicalDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(conditionText, medicationsText, selectedBudget) },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_medical_profile_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(strings.medicalSaveBtn)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(strings.close)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeMakerAlarmsSection(
    strings: LocalizedStrings,
    alarms: List<EthioReminderAlarm>,
    onToggleAlarm: (Int) -> Unit,
    onAddAlarm: (ReminderCategory, String, Int, Int) -> Unit,
    onDeleteAlarm: (Int) -> Unit,
    initiallyExpanded: Boolean = false
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(initiallyExpanded) }
    val activeCount = remember(alarms) { alarms.count { it.enabled } }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !EthioNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(vertical = 4.dp)
                    .testTag("alarms_toggle_expand_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = strings.alarmsTitle,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = strings.alarmsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "$activeCount ${strings.alarmsActiveCountSuffix} • " +
                                if (isExpanded) strings.alarmsTapToCollapse else strings.alarmsTapToExpand,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) strings.alarmsTapToCollapse else strings.alarmsTapToExpand,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isExpanded) {
                OutlinedButton(
                    onClick = {
                        ensureNotificationPermission()
                        showAddDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_add_alarm_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addAlarmBtn)
                }

                alarms.forEach { alarm ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = when (alarm.category) {
                                        ReminderCategory.WATER -> Icons.Rounded.WaterDrop
                                        ReminderCategory.EXERCISE -> Icons.Rounded.FitnessCenter
                                        ReminderCategory.MEAL_MEDS -> Icons.Rounded.Medication
                                        ReminderCategory.CUSTOM -> Icons.Rounded.Alarm
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "%02d:%02d".format(alarm.hour, alarm.minute),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = alarm.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = alarm.enabled,
                                    onCheckedChange = {
                                        ensureNotificationPermission()
                                        onToggleAlarm(alarm.id)
                                    },
                                    modifier = Modifier.testTag("alarm_switch_${alarm.id}")
                                )
                                IconButton(
                                    onClick = { onDeleteAlarm(alarm.id) },
                                    modifier = Modifier.testTag("delete_alarm_${alarm.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = strings.deleteBtn
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var category by remember { mutableStateOf(ReminderCategory.WATER) }
        var title by remember { mutableStateOf(strings.drinkWaterAlarm) }
        var hour by remember { mutableIntStateOf(9) }
        var minute by remember { mutableIntStateOf(0) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text(strings.addAlarmBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val catChoices = listOf(
                            ReminderCategory.WATER to strings.drinkWaterAlarm,
                            ReminderCategory.EXERCISE to strings.exerciseAlarm,
                            ReminderCategory.MEAL_MEDS to strings.mealMedsAlarm
                        )
                        catChoices.forEach { (cat, label) ->
                            FilterChip(
                                selected = category == cat,
                                onClick = {
                                    category = cat
                                    title = label
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reminder Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Hour", style = MaterialTheme.typography.labelMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { hour = (hour + 23) % 24 }) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease hour")
                                }
                                Text(
                                    text = "%02d".format(hour),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = { hour = (hour + 1) % 24 }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase hour")
                                }
                            }
                        }
                        Text(":", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Min", style = MaterialTheme.typography.labelMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { minute = (minute + 55) % 60 }) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease minute")
                                }
                                Text(
                                    text = "%02d".format(minute),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = { minute = (minute + 5) % 60 }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase minute")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddAlarm(category, title, hour, minute)
                        showAddDialog = false
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(strings.addAlarmBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(strings.close)
                }
            }
        )
    }
}
