package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.EthioFitnessRules
import com.example.core.EthioStrings
import com.example.core.LocalizedStrings
import com.example.model.MealBudgetTier
import com.example.ui.components.AppTopBrandBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialFullName: String,
    email: String,
    currentLanguage: AppLanguage,
    strings: LocalizedStrings,
    isSaving: Boolean,
    onLanguageSelected: (AppLanguage) -> Unit,
    onSubmitProfile: (
        fullName: String,
        username: String,
        phoneNumber: String,
        age: Int,
        gender: String,
        weightKg: Double,
        heightCm: Double,
        fitnessGoal: String,
        targetMuscleGroup: String?,
        activityLevel: String,
        medicalCondition: String?,
        medications: String?,
        mealBudgetTier: MealBudgetTier,
        preferredLanguage: AppLanguage
    ) -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by remember { mutableStateOf(initialFullName) }
    var username by remember(email, initialFullName) {
        mutableStateOf(EthioFitnessRules.suggestUsername(email, initialFullName))
    }
    var phoneNumber by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("26") }
    var weightText by remember { mutableStateOf("70") }
    var heightText by remember { mutableStateOf("175") }
    var gender by remember { mutableStateOf("Male") }
    var fitnessGoal by remember { mutableStateOf("Weight Loss") }
    var targetMuscleGroup by remember { mutableStateOf("Abs") }
    var activityLevel by remember { mutableStateOf("Moderately Active") }
    var medicalCondition by remember { mutableStateOf("") }
    var medications by remember { mutableStateOf("") }
    var budgetTier by remember { mutableStateOf(MealBudgetTier.BUDGET) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val genderOptions = listOf("Male", "Female")
    val goalOptions = EthioFitnessRules.GOAL_OPTIONS
    val activityOptions = listOf("Sedentary", "Lightly Active", "Moderately Active", "Very Active")

    val previewCalories = remember(ageText, gender, weightText, heightText, activityLevel, fitnessGoal) {
        val age = ageText.toIntOrNull()?.coerceIn(13, 100) ?: 26
        val weight = weightText.toDoubleOrNull()?.coerceIn(25.0, 350.0) ?: 70.0
        val height = heightText.toDoubleOrNull()?.coerceIn(100.0, 250.0) ?: 175.0
        EthioFitnessRules.calculateDailyCalorieGoal(age, gender, weight, height, activityLevel, fitnessGoal)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        AppTopBrandBar(
            currentLanguage = currentLanguage,
            onLanguageSelected = onLanguageSelected,
            trailingContent = {
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("onboarding_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = strings.signOut,
                        tint = Color.White
                    )
                }
            }
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
                    .widthIn(max = 600.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = strings.onboardingTitle,
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = strings.onboardingSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Live Calorie Goal Preview
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = strings.estimatedDailyTarget,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${EthioStrings.goalDisplay(fitnessGoal, strings)} • ${EthioStrings.activityDisplay(activityLevel, strings)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Text(
                            text = "$previewCalories kcal",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Preferred Language Selection
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = currentLanguage == lang,
                                onClick = { onLanguageSelected(lang) },
                                label = { Text(lang.nativeLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(strings.fullNameLabel) },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_full_name_input")
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { raw ->
                        username = raw.lowercase().replace(" ", "_").take(24)
                    },
                    label = { Text(strings.usernameLabel) },
                    placeholder = { Text("abebe_fit") },
                    prefix = { Text("@") },
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                    supportingText = { Text("3-24 chars: letters, numbers, or _ (unique)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_username_input")
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text(strings.phoneLabel) },
                    placeholder = { Text("0912345678 or +251912345678") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_phone_input")
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text(strings.emailLabel) },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_email_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(strings.ageLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_age_input")
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text(strings.weightLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_weight_input")
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it },
                        label = { Text(strings.heightLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_height_input")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.genderLabel, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        genderOptions.forEach { option ->
                            val display = if (option == "Male") strings.genderMale else strings.genderFemale
                            FilterChip(
                                selected = gender == option,
                                onClick = { gender = option },
                                label = { Text(display) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.goalLabel, style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        goalOptions.forEach { option ->
                            FilterChip(
                                selected = fitnessGoal == option,
                                onClick = { fitnessGoal = option },
                                label = { Text(EthioStrings.goalDisplay(option, strings)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }

                if (fitnessGoal == "Muscle Gain") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.targetMuscleLabel, style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EthioFitnessRules.TARGET_MUSCLE_OPTIONS.forEach { muscle ->
                                FilterChip(
                                    selected = targetMuscleGroup == muscle,
                                    onClick = { targetMuscleGroup = muscle },
                                    label = { Text(muscle) }
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.activityLabel, style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activityOptions.forEach { option ->
                            FilterChip(
                                selected = activityLevel == option,
                                onClick = { activityLevel = option },
                                label = { Text(EthioStrings.activityDisplay(option, strings)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }

                // Medical & Budget Preferences (Encrypted)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.medicalTitle, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = medicalCondition,
                        onValueChange = { medicalCondition = it },
                        label = { Text(strings.medicalConditionLabel) },
                        leadingIcon = { Icon(Icons.Rounded.LocalHospital, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = medications,
                        onValueChange = { medications = it },
                        label = { Text(strings.medicationsLabel) },
                        leadingIcon = { Icon(Icons.Rounded.Medication, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(strings.budgetTierLabel, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            MealBudgetTier.BUDGET to strings.budgetLow,
                            MealBudgetTier.STANDARD to strings.budgetStandard,
                            MealBudgetTier.HIGH_PROTEIN to strings.budgetHighProtein
                        ).forEach { (tier, label) ->
                            FilterChip(
                                selected = budgetTier == tier,
                                onClick = { budgetTier = tier },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                if (validationError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val trimmedName = fullName.trim()
                        val cleanUsername = EthioFitnessRules.normalizeUsername(username)
                        val normalizedPhone = EthioFitnessRules.normalizePhoneNumber(phoneNumber)
                        val age = ageText.toIntOrNull()
                        val weight = weightText.toDoubleOrNull()
                        val height = heightText.toDoubleOrNull()

                        validationError = when {
                            trimmedName.length < 2 -> "Please enter your full name (at least 2 characters)."
                            !EthioFitnessRules.isValidUsername(cleanUsername) ->
                                "Username must be 3 to 24 characters using letters, numbers, or underscore (_)."
                            !EthioFitnessRules.isValidEthiopianPhone(normalizedPhone) ->
                                "Please enter a valid Ethiopian phone number (09XXXXXXXX or +2519XXXXXXXX)."
                            age == null || age !in 13..100 -> "Age must be between 13 and 100."
                            weight == null || weight !in 25.0..350.0 -> "Weight must be between 25 and 350 kg."
                            height == null || height !in 100.0..250.0 -> "Height must be between 100 and 250 cm."
                            else -> null
                        }

                        if (validationError == null && age != null && weight != null && height != null) {
                            onSubmitProfile(
                                trimmedName,
                                cleanUsername,
                                normalizedPhone,
                                age,
                                gender,
                                weight,
                                height,
                                fitnessGoal,
                                if (fitnessGoal == "Muscle Gain") targetMuscleGroup else null,
                                activityLevel,
                                medicalCondition.trim().takeIf { it.isNotEmpty() },
                                medications.trim().takeIf { it.isNotEmpty() },
                                budgetTier,
                                currentLanguage
                            )
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("complete_onboarding_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(strings.creatingProfile)
                    } else {
                        Text(strings.saveAndEnter, style = MaterialTheme.typography.titleMedium)
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
