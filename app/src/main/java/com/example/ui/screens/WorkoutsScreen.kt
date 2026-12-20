package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.EthioHaptics
import com.example.core.EthioStrings
import com.example.core.LocalizedStrings
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.ExerciseItem
import com.example.model.MealLog
import com.example.model.PlanTier
import com.example.model.SubscriptionStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VideoWorkoutCourse
import com.example.model.WorkoutLog
import com.example.ui.WorkoutGenerationState
import com.example.ui.components.VideoTrainingCoursesSection
import com.example.ui.components.WeeklyReportCard
import kotlinx.coroutines.delay

@Composable
fun WorkoutsScreen(
    strings: LocalizedStrings,
    profile: UserProfile,
    subscriptionInfo: EffectiveSubscriptionInfo,
    workoutState: UiState<WorkoutLog?>,
    recentMealsState: UiState<List<MealLog>>,
    recentWorkoutsState: UiState<List<WorkoutLog>>,
    workoutGenState: WorkoutGenerationState,
    sportClipGuideState: UiState<Pair<String, String>>?,
    onSelectGoalAndMuscle: (String, String?) -> Unit,
    onGenerateSportClip: (VideoWorkoutCourse) -> Unit,
    onGenerateWorkout: () -> Unit,
    onToggleExercise: (String, WorkoutLog) -> Unit,
    onOpenUpgradeModal: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    isVideosUnlocked: Boolean = subscriptionInfo.canUseGymWorkouts
) {
    val view = LocalView.current
    val recentMeals = (recentMealsState as? UiState.Success)?.data ?: emptyList()
    val recentWorkouts = (recentWorkoutsState as? UiState.Success)?.data ?: emptyList()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.workoutsTitle,
                            style = MaterialTheme.typography.headlineLarge
                        )
                        val muscleNote = if (profile.fitnessGoal == "Muscle Gain" && !profile.targetMuscleGroup.isNullOrBlank()) {
                            " (${profile.targetMuscleGroup})"
                        } else ""
                        Text(
                            text = "${EthioStrings.goalDisplay(profile.fitnessGoal, strings)}$muscleNote • ${profile.weightKg.toInt()}kg / ${profile.heightCm.toInt()}cm",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = strings.dayWorkoutStreak,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            AnimatedContent(
                                targetState = profile.workoutStreak,
                                transitionSpec = {
                                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.85f)) togetherWith
                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.9f))
                                },
                                label = "workout_streak_anim"
                            ) { streakCount ->
                                Text(
                                    text = "$streakCount ${strings.dayWorkoutStreak}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (!isVideosUnlocked) {
                item {
                    val lockedDesc = when {
                        subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION ->
                            strings.pendingBannerDesc
                        subscriptionInfo.planTier == PlanTier.ECONOMY ->
                            strings.premiumOnlyWorkoutsEconomyDesc
                        else ->
                            strings.premiumOnlyWorkoutsFreeDesc
                    }
                    PremiumFeatureLockedCard(
                        title = strings.premiumOnlyWorkoutsTitle,
                        description = lockedDesc,
                        imageResId = R.drawable.img_workout_hero,
                        isPending = subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION,
                        ctaLabel = if (subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION) {
                            strings.viewPlans
                        } else {
                            strings.choosePremium
                        },
                        onUpgradeClick = onOpenUpgradeModal
                    )
                }
            } else {
                // Hero banner + generator trigger (Premium Only)
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_workout_hero),
                                    contentDescription = "EthioFitness Gym Workout Banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color(0xCC121212))
                                            )
                                        )
                                )
                                Text(
                                    text = EthioStrings.goalDisplay(profile.fitnessGoal, strings),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(16.dp)
                                )
                            }

                            val isGenerating = workoutGenState is WorkoutGenerationState.Generating
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val currentWorkout = (workoutState as? UiState.Success)?.data
                                Button(
                                    onClick = {
                                        EthioHaptics.tap(view)
                                        onGenerateWorkout()
                                    },
                                    enabled = !isGenerating,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("generate_workout_button")
                                ) {
                                    if (isGenerating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.generatingWorkout)
                                    } else {
                                        Icon(
                                            imageVector = if (currentWorkout == null) Icons.Rounded.AutoAwesome else Icons.Rounded.Refresh,
                                            contentDescription = null
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (currentWorkout == null) strings.generateWorkoutBtn
                                            else strings.regenerateWorkoutBtn
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3D & Approved YouTube Video Training Courses + Goal/Muscle Picker + AI Sport Clip
                item {
                    VideoTrainingCoursesSection(
                        strings = strings,
                        currentGoal = profile.fitnessGoal,
                        selectedMuscle = profile.targetMuscleGroup,
                        sportClipGuideState = sportClipGuideState,
                        onSelectGoalAndMuscle = onSelectGoalAndMuscle,
                        onGenerateSportClip = onGenerateSportClip,
                        isUnlocked = isVideosUnlocked,
                        onLockedClick = onOpenUpgradeModal
                    )
                }

                if (workoutGenState is WorkoutGenerationState.Error) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = workoutGenState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            )
                        }
                    }
                }

                when (workoutState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = workoutState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        val workout = workoutState.data
                        if (workout == null) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FitnessCenter,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = strings.generateWorkoutBtn,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }
                            }
                        } else {
                            item {
                                // Fire celebratory haptic only when transitioning from incomplete -> completed
                                var previouslyCompleted by remember(workout.id) { mutableStateOf(workout.completed) }
                                LaunchedEffect(workout.completed) {
                                    if (workout.completed && !previouslyCompleted) {
                                        EthioHaptics.success(view)
                                    }
                                    previouslyCompleted = workout.completed
                                }

                                val totalCount = workout.totalExercises.coerceAtLeast(1)
                                val rawFraction = (workout.completedExerciseIds.size.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
                                val animatedProgress by animateFloatAsState(
                                    targetValue = rawFraction,
                                    animationSpec = spring(
                                        dampingRatio = 0.78f,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "workout_progress"
                                )
                                val headerColor by animateColorAsState(
                                    targetValue = if (workout.completed) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    animationSpec = tween(260),
                                    label = "workout_header_color"
                                )
                                val badgeScale by animateFloatAsState(
                                    targetValue = if (workout.completed) 1.08f else 0.9f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "workout_done_badge_scale"
                                )

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = headerColor,
                                    modifier = Modifier.animateContentSize(
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = workout.routineTitle,
                                                    style = MaterialTheme.typography.titleLarge
                                                )
                                                Text(
                                                    text = "${workout.focusArea} • ${workout.completedExerciseIds.size}/${workout.totalExercises}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            AnimatedVisibility(
                                                visible = workout.completed,
                                                enter = scaleIn(
                                                    spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                ) + fadeIn(tween(200)),
                                                exit = scaleOut() + fadeOut(tween(150))
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Workout Completed",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .graphicsLayer {
                                                            scaleX = badgeScale
                                                            scaleY = badgeScale
                                                        }
                                                )
                                            }
                                        }

                                        LinearProgressIndicator(
                                            progress = { animatedProgress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                            strokeCap = StrokeCap.Round
                                        )

                                        AnimatedVisibility(
                                            visible = workout.completed,
                                            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(220)),
                                            exit = shrinkVertically() + fadeOut(tween(160))
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = "Workout Complete • ${profile.workoutStreak} ${strings.dayWorkoutStreak}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val exercises = workout.parsedExercises()
                            items(exercises, key = { it.id }) { exercise ->
                                val isDone = exercise.id in workout.completedExerciseIds
                                ExerciseCard(
                                    strings = strings,
                                    exercise = exercise,
                                    isDone = isDone,
                                    onToggleDone = { onToggleExercise(exercise.id, workout) },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        fadeOutSpec = tween(180),
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item {
                WeeklyReportCard(
                    strings = strings,
                    profile = profile,
                    recentMeals = recentMeals,
                    recentWorkouts = recentWorkouts,
                    onNotifyMessage = onNotifyMessage
                )
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun ExerciseCard(
    strings: LocalizedStrings,
    exercise: ExerciseItem,
    isDone: Boolean,
    onToggleDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var timerRunning by remember(exercise.id) { mutableStateOf(false) }
    var remainingSeconds by remember(exercise.id) { mutableIntStateOf(exercise.restSeconds) }

    val cardScale = remember(exercise.id) { Animatable(1f) }
    var prevDone by remember(exercise.id) { mutableStateOf(isDone) }
    LaunchedEffect(isDone) {
        if (isDone && !prevDone) {
            cardScale.snapTo(1f)
            cardScale.animateTo(
                1.025f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh)
            )
            cardScale.animateTo(
                1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
            )
        }
        prevDone = isDone
    }

    LaunchedEffect(timerRunning, remainingSeconds) {
        if (timerRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
        } else if (timerRunning && remainingSeconds == 0) {
            EthioHaptics.success(view)
            timerRunning = false
            remainingSeconds = exercise.restSeconds
        }
    }

    val containerColor by animateColorAsState(
        targetValue = if (isDone) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(240),
        label = "exercise_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isDone) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        },
        animationSpec = tween(240),
        label = "exercise_card_border"
    )
    val checkboxScale by animateFloatAsState(
        targetValue = if (isDone) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "exercise_checkbox_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (isDone) 0.72f else 1f,
        animationSpec = tween(220),
        label = "exercise_alpha"
    )
    val restFraction = if (timerRunning && exercise.restSeconds > 0) {
        (remainingSeconds.toFloat() / exercise.restSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedRestFraction by animateFloatAsState(
        targetValue = restFraction,
        animationSpec = tween(260),
        label = "rest_timer_fraction"
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale.value
                scaleY = cardScale.value
            }
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = contentAlpha },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = exercise.targetMuscle,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "${exercise.sets} sets × ${exercise.reps}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Checkbox(
                    checked = isDone,
                    onCheckedChange = { checked ->
                        if (checked) {
                            EthioHaptics.success(view)
                        } else {
                            EthioHaptics.tap(view)
                        }
                        onToggleDone()
                    },
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = checkboxScale
                            scaleY = checkboxScale
                        }
                        .testTag("exercise_checkbox_${exercise.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        EthioHaptics.tap(view)
                        if (timerRunning) {
                            timerRunning = false
                            remainingSeconds = exercise.restSeconds
                        } else {
                            remainingSeconds = exercise.restSeconds
                            timerRunning = true
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = strings.restTimerStart,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    AnimatedContent(
                        targetState = if (timerRunning) {
                            "${strings.restingSeconds}: ${remainingSeconds}s"
                        } else {
                            "${strings.restTimerStart} (${exercise.restSeconds}s)"
                        },
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "rest_timer_label"
                    ) { labelText ->
                        Text(text = labelText)
                    }
                }

                AnimatedVisibility(
                    visible = timerRunning,
                    enter = fadeIn(tween(200)) + expandVertically(),
                    exit = fadeOut(tween(160)) + shrinkVertically(),
                    modifier = Modifier.weight(1f)
                ) {
                    LinearProgressIndicator(
                        progress = { animatedRestFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
