package com.example.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.EthioFitnessRules
import com.example.core.EthioHaptics
import com.example.core.EthioStrings
import com.example.core.LocalizedStrings
import com.example.core.VideoCourseCatalog
import com.example.model.UiState
import com.example.model.VideoWorkoutCourse
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoTrainingCoursesSection(
    strings: LocalizedStrings,
    currentGoal: String,
    selectedMuscle: String?,
    sportClipGuideState: UiState<Pair<String, String>>?,
    onSelectGoalAndMuscle: (goal: String, muscle: String?) -> Unit,
    onGenerateSportClip: (VideoWorkoutCourse) -> Unit
) {
    val view = LocalView.current
    var selectedSectionFilter by remember { mutableStateOf<String?>(null) }
    var activeVideoCourse by remember { mutableStateOf<VideoWorkoutCourse?>(null) }

    val courses = remember(currentGoal, selectedMuscle, selectedSectionFilter) {
        if (selectedSectionFilter != null) {
            VideoCourseCatalog.bySection(selectedSectionFilter)
        } else {
            VideoCourseCatalog.filterFor(currentGoal, selectedMuscle)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Text(
            text = strings.videoCourseTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        // Goal Switcher including Gain Height
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EthioFitnessRules.GOAL_OPTIONS.forEach { goalOption ->
                FilterChip(
                    selected = currentGoal.equals(goalOption, ignoreCase = true),
                    onClick = {
                        EthioHaptics.tap(view)
                        val defaultMuscle = if (goalOption == "Muscle Gain") {
                            selectedMuscle ?: "Abs"
                        } else {
                            null
                        }
                        onSelectGoalAndMuscle(goalOption, defaultMuscle)
                    },
                    label = { Text(EthioStrings.goalDisplay(goalOption, strings)) },
                    modifier = Modifier.testTag("workout_goal_chip_${goalOption.lowercase().replace(" ", "_")}")
                )
            }
        }

        // Expand Target Muscle Picker when Muscle Gain is selected
        AnimatedVisibility(
            visible = currentGoal.equals("Muscle Gain", ignoreCase = true),
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(220)),
            exit = shrinkVertically() + fadeOut(tween(160))
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.targetMuscleLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EthioFitnessRules.TARGET_MUSCLE_OPTIONS.forEach { muscle ->
                            FilterChip(
                                selected = selectedMuscle.equals(muscle, ignoreCase = true),
                                onClick = {
                                    EthioHaptics.tap(view)
                                    onSelectGoalAndMuscle("Muscle Gain", muscle)
                                },
                                label = { Text(muscle) },
                                modifier = Modifier.testTag("muscle_chip_${muscle.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }
        }

        // Curated Section Filter Chips (all 4 organized categories)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedSectionFilter == null,
                onClick = {
                    EthioHaptics.tap(view)
                    selectedSectionFilter = null
                },
                label = { Text("Recommended (${VideoCourseCatalog.courses.size})") },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("workout_section_recommended")
            )
            VideoCourseCatalog.orderedSections.forEach { section ->
                FilterChip(
                    selected = selectedSectionFilter == section,
                    onClick = {
                        EthioHaptics.tap(view)
                        selectedSectionFilter = section
                    },
                    label = { Text(VideoCourseCatalog.shortLabelForSection(section)) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("workout_section_${section.lowercase().take(10).replace(" ", "_")}")
                )
            }
        }

        courses.forEach { course ->
            VideoCourseCard(
                strings = strings,
                course = course,
                sportClipGuideState = sportClipGuideState,
                onGenerateSportClip = { onGenerateSportClip(course) },
                onWatchYoutube = { activeVideoCourse = course }
            )
        }
    }

    activeVideoCourse?.let { course ->
        InAppWorkoutVideoPlayerModal(
            course = course,
            onDismiss = { activeVideoCourse = null }
        )
    }
}

@Composable
private fun VideoCourseCard(
    strings: LocalizedStrings,
    course: VideoWorkoutCourse,
    sportClipGuideState: UiState<Pair<String, String>>?,
    onGenerateSportClip: () -> Unit,
    onWatchYoutube: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            if (course.channelName.isNotBlank()) append("${course.channelName} • ")
                            append(VideoCourseCatalog.shortLabelForSection(course.sectionCategory))
                            append(" • ${course.durationLabel}")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (course.is3DGuided) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewInAr,
                                contentDescription = "3D Demo",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "3D",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Real YouTube Thumbnail Preview — taps play right inside the app
            Surface(
                onClick = onWatchYoutube,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    YouTubeThumbnailImage(
                        videoId = course.videoId,
                        contentDescription = course.title,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x22000000), Color(0x99000000))
                                )
                            )
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.94f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play ${course.title}",
                                tint = Color(0xFF1F1300),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color(0xCC0D1B15),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = if (course.isShort) "YouTube Short • Tap to play" else "Tap to play in app",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = course.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Generated AI Sport Form Clip for this course
            if (sportClipGuideState is UiState.Success && sportClipGuideState.data.first == course.id) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = sportClipGuideState.data.second,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }

            val cardView = LocalView.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        EthioHaptics.tap(cardView)
                        onGenerateSportClip()
                    },
                    enabled = sportClipGuideState !is UiState.Loading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sport_clip_btn_${course.id}")
                ) {
                    if (sportClipGuideState is UiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.generateSportClip, maxLines = 1)
                    }
                }
                Button(
                    onClick = onWatchYoutube,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color(0xFF1F1300)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("watch_youtube_btn_${course.id}")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play Video", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun AnimatedExerciseDemoCanvas(
    motionType: String,
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "exercise_motion")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "phase"
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val groundY = size.height * 0.85f
        val stroke = 5.dp.toPx()

        // 3D Floor Shadow Ellipse
        drawOval(
            color = accentColor.copy(alpha = 0.25f),
            topLeft = Offset(cx - 42.dp.toPx(), groundY - 6.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(84.dp.toPx(), 12.dp.toPx())
        )

        when (motionType) {
            "curl" -> {
                val head = Offset(cx, size.height * 0.24f)
                val shoulder = Offset(cx, size.height * 0.38f)
                val hip = Offset(cx, size.height * 0.60f)
                val elbow = Offset(cx + 14.dp.toPx(), size.height * 0.50f)
                val angle = (0.3f + phase * 1.4f)
                val hand = Offset(
                    elbow.x + cos(angle) * 26.dp.toPx(),
                    elbow.y - sin(angle) * 26.dp.toPx()
                )
                drawLine(Color.White, shoulder, hip, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.White, hip, Offset(cx - 14.dp.toPx(), groundY), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.White, hip, Offset(cx + 14.dp.toPx(), groundY), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(accentColor, shoulder, elbow, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(accentColor, elbow, hand, strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(secondaryColor, radius = 9.dp.toPx(), center = head)
                drawCircle(secondaryColor, radius = 6.dp.toPx(), center = hand)
            }
            "stretch" -> {
                val stretchLift = phase * 14.dp.toPx()
                val head = Offset(cx, size.height * 0.22f - stretchLift)
                val shoulder = Offset(cx, size.height * 0.36f - stretchLift * 0.7f)
                val hip = Offset(cx, size.height * 0.60f - stretchLift * 0.2f)
                val leftHand = Offset(cx - 18.dp.toPx(), size.height * 0.14f - stretchLift)
                val rightHand = Offset(cx + 18.dp.toPx(), size.height * 0.14f - stretchLift)
                drawLine(accentColor, shoulder, leftHand, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(accentColor, shoulder, rightHand, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.White, shoulder, hip, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.White, hip, Offset(cx - 12.dp.toPx(), groundY), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.White, hip, Offset(cx + 12.dp.toPx(), groundY), strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(secondaryColor, radius = 9.dp.toPx(), center = head)
            }
            "crunch", "pushup" -> {
                val lift = phase * 16.dp.toPx()
                val hip = Offset(cx, groundY - 8.dp.toPx())
                val shoulder = Offset(cx - 28.dp.toPx(), groundY - 12.dp.toPx() - lift)
                val head = Offset(cx - 38.dp.toPx(), groundY - 18.dp.toPx() - lift * 1.2f)
                val knees = Offset(cx + 24.dp.toPx(), groundY - 22.dp.toPx())
                val feet = Offset(cx + 42.dp.toPx(), groundY - 4.dp.toPx())
                drawLine(Color.White, shoulder, hip, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(accentColor, hip, knees, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(accentColor, knees, feet, strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(secondaryColor, radius = 8.dp.toPx(), center = head)
            }
            else -> {
                // Squat / Cardio dynamic figure
                val squatDrop = phase * 22.dp.toPx()
                val head = Offset(cx, size.height * 0.22f + squatDrop)
                val shoulder = Offset(cx - squatDrop * 0.2f, size.height * 0.36f + squatDrop)
                val hip = Offset(cx + squatDrop * 0.3f, size.height * 0.58f + squatDrop)
                val knee = Offset(cx - 14.dp.toPx() - squatDrop * 0.2f, size.height * 0.72f + squatDrop * 0.3f)
                val foot = Offset(cx - 6.dp.toPx(), groundY)
                val armForward = Offset(shoulder.x - 24.dp.toPx(), shoulder.y + 4.dp.toPx())
                drawLine(accentColor, shoulder, armForward, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.White, shoulder, hip, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.White, hip, knee, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.White, knee, foot, strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(secondaryColor, radius = 9.dp.toPx(), center = head)
            }
        }
    }
}
