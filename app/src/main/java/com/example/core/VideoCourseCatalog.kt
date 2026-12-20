package com.example.core

import com.example.model.VideoWorkoutCourse

object VideoCourseCatalog {

    const val SECTION_FULL_BODY_3D = "Full Body 3D"
    const val SECTION_UPPER_ARMS_3D = "Chest, Arms & Shoulders"
    const val SECTION_ABS_LEGS_3D = "Abs & Lower Body 3D"
    const val SECTION_CARDIO_STRETCH = "Fat Burn & No-Talk Mobility"

    val orderedSections: List<String> = listOf(
        SECTION_FULL_BODY_3D,
        SECTION_UPPER_ARMS_3D,
        SECTION_ABS_LEGS_3D,
        SECTION_CARDIO_STRETCH
    )

    /**
     * Verified YouTube catalog featuring 3D muscle-model demonstrations and quiet,
     * no-talking follow-along sessions with concise form cues.
     */
    val courses: List<VideoWorkoutCourse> = listOf(
        // 1. Full Body 3D
        VideoWorkoutCourse(
            id = "3d_full_body_10",
            title = "10 Min Full Body Gym Workout (3D Guided)",
            goalCategory = "Muscle Gain",
            targetMuscle = "Full Body",
            durationLabel = "10 min • 3D Model",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=03nJi56EhDI",
            description = "Visual 3D demonstration covering chest, back, shoulders, arms, abs, and legs. Form cue: keep your core braced and control every eccentric lowering phase for 2–3 seconds.",
            motionType = "squat",
            channelName = "3D Guided Fitness",
            sectionCategory = SECTION_FULL_BODY_3D,
            videoId = "03nJi56EhDI"
        ),
        VideoWorkoutCourse(
            id = "3d_squat_form",
            title = "Squat Biomechanics & Muscles in 3D",
            goalCategory = "Muscle Gain",
            targetMuscle = "Legs",
            durationLabel = "Form Guide • 3D Anatomy",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=H5VYU6t_w9o",
            description = "3D anatomical breakdown of proper squat stance, hip hinge, and knee tracking. Form cue: keep heels planted, chest tall, and push knees outward in line with your toes.",
            motionType = "squat",
            channelName = "Muscle & Motion",
            sectionCategory = SECTION_FULL_BODY_3D,
            videoId = "H5VYU6t_w9o"
        ),

        // 2. Chest, Arms & Shoulders (3D)
        VideoWorkoutCourse(
            id = "3d_biceps_10",
            title = "10 Min Biceps Workout (3D Animation)",
            goalCategory = "Muscle Gain",
            targetMuscle = "Biceps",
            durationLabel = "10 min • 3D Model",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=ZtL7dMZnU-w",
            description = "Targeted bicep curls and peak-contraction angles shown on a 3D figure. Form cue: pin elbows gently at your sides and avoid swinging your lower back.",
            motionType = "curl",
            channelName = "3D Workout Animation",
            sectionCategory = SECTION_UPPER_ARMS_3D,
            videoId = "ZtL7dMZnU-w"
        ),
        VideoWorkoutCourse(
            id = "3d_shoulder_full",
            title = "Full 3D Shoulder Workout",
            goalCategory = "Muscle Gain",
            targetMuscle = "Shoulders",
            durationLabel = "Shoulders • 3D Visual",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=XwSJy-S6oXI",
            description = "Visual guide targeting anterior, lateral, and rear deltoids for balanced shoulder stability. Form cue: raise with soft elbows to shoulder height and pause 1 second at the top.",
            motionType = "press",
            channelName = "3D Muscle Guide",
            sectionCategory = SECTION_UPPER_ARMS_3D,
            videoId = "XwSJy-S6oXI"
        ),
        VideoWorkoutCourse(
            id = "3d_chest_blueprint",
            title = "6-Exercise Chest Blueprint (Upper/Mid/Lower)",
            goalCategory = "Muscle Gain",
            targetMuscle = "Chest",
            durationLabel = "Chest • 3D Angles",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=3gKg7cydq_Q",
            description = "Structured upper, middle, and lower pectoral training blueprint. Form cue: retract your shoulder blades onto the bench and lower slowly for a deep chest stretch.",
            motionType = "press",
            channelName = "Hypertrophy Guide",
            sectionCategory = SECTION_UPPER_ARMS_3D,
            videoId = "3gKg7cydq_Q"
        ),
        VideoWorkoutCourse(
            id = "3d_triceps_focus",
            title = "Essential 3D Triceps Movements",
            goalCategory = "Muscle Gain",
            targetMuscle = "Arm",
            durationLabel = "Triceps • Visual Guide",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=GlTEyw-l3cI",
            description = "High-efficiency movements isolating the long, lateral, and medial triceps heads. Form cue: lock upper arms steady and squeeze cleanly through full elbow extension.",
            motionType = "curl",
            channelName = "Strength Lab",
            sectionCategory = SECTION_UPPER_ARMS_3D,
            videoId = "GlTEyw-l3cI"
        ),

        // 3. Abs & Lower Body 3D
        VideoWorkoutCourse(
            id = "3d_abs_10",
            title = "10 Min Abs Workout at Home (3D Animation)",
            goalCategory = "Muscle Gain",
            targetMuscle = "Abs",
            durationLabel = "10 min • No Equipment",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=QhCJRbT83Bs",
            description = "No-equipment 3D animated core circuit targeting upper abs, lower abs, and obliques. Form cue: press your lower back firmly toward the mat and exhale on every crunch.",
            motionType = "crunch",
            channelName = "3D Workout Animation",
            sectionCategory = SECTION_ABS_LEGS_3D,
            videoId = "QhCJRbT83Bs"
        ),
        VideoWorkoutCourse(
            id = "upper_sculpt_30",
            title = "30 Min Upper Body Dumbbell Sculpt",
            goalCategory = "Muscle Gain",
            targetMuscle = "Full Body",
            durationLabel = "30 min • Strength",
            is3DGuided = false,
            youtubeUrl = "https://www.youtube.com/watch?v=59SBfeADnPA",
            description = "Controlled full upper-body session covering presses, rows, and curls with clean tempos. Form cue: choose a weight where the last 2 reps stay slow and controlled.",
            motionType = "press",
            channelName = "Sydney Cummings",
            sectionCategory = SECTION_ABS_LEGS_3D,
            videoId = "59SBfeADnPA"
        ),

        // 4. Fat Burn & No-Talk Mobility
        VideoWorkoutCourse(
            id = "hiit_standing_15",
            title = "15 Min Standing Cardio HIIT (No Repeat)",
            goalCategory = "Weight Loss",
            targetMuscle = "Full Body",
            durationLabel = "15 min • Fat Burn",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=GW01hwwmn3E",
            description = "High-energy standing cardio circuit with zero repeated intervals for rapid calorie burn. Form cue: land softly on the balls of your feet and breathe rhythmically.",
            motionType = "cardio",
            channelName = "Cardio HIIT Studio",
            sectionCategory = SECTION_CARDIO_STRETCH,
            videoId = "GW01hwwmn3E"
        ),
        VideoWorkoutCourse(
            id = "stretch_notalk_15",
            title = "15 Min Relax & Recover Stretch (No Talking)",
            goalCategory = "Gain Height",
            targetMuscle = "Back",
            durationLabel = "15 min • No Talking",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=DGjRXQ7FO4s",
            description = "Quiet post-workout mobility session easing tight shoulders, spine, and hamstrings with on-screen pacing only. Form cue: never bounce—hold each stretch smoothly for steady breathing.",
            motionType = "stretch",
            channelName = "MadFit",
            sectionCategory = SECTION_CARDIO_STRETCH,
            videoId = "DGjRXQ7FO4s"
        ),
        VideoWorkoutCourse(
            id = "stretch_notalk_20",
            title = "20 Min Full Body Mobility (No Talking)",
            goalCategory = "Gain Height",
            targetMuscle = "Back",
            durationLabel = "20 min • No Talking",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=99ZBq-dZ3nc",
            description = "Silent full-body posture and spinal decompression flow designed for daily recovery. Form cue: lengthen through the crown of your head and relax your jaw and shoulders.",
            motionType = "stretch",
            channelName = "MadFit",
            sectionCategory = SECTION_CARDIO_STRETCH,
            videoId = "99ZBq-dZ3nc"
        ),
        VideoWorkoutCourse(
            id = "stretch_notalk_25",
            title = "25 Min Full Body Flexibility (No Talking)",
            goalCategory = "Maintain Weight",
            targetMuscle = "Full Body",
            durationLabel = "25 min • No Talking",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=8XNpAg5mDS8",
            description = "Calm, music-led flexibility flow with zero voiceover for deep joint recovery and posture alignment. Form cue: ease slightly deeper into each position on every slow exhale.",
            motionType = "stretch",
            channelName = "MadFit",
            sectionCategory = SECTION_CARDIO_STRETCH,
            videoId = "8XNpAg5mDS8"
        )
    )

    fun bySection(section: String?): List<VideoWorkoutCourse> {
        if (section.isNullOrBlank()) return courses
        return courses.filter { it.sectionCategory == section }
    }

    fun filterFor(goal: String, selectedMuscle: String?): List<VideoWorkoutCourse> {
        return when {
            goal.equals("All", ignoreCase = true) -> courses
            goal.equals("Weight Loss", ignoreCase = true) -> {
                courses.filter { it.sectionCategory == SECTION_CARDIO_STRETCH } +
                    courses.filter { it.sectionCategory != SECTION_CARDIO_STRETCH }
            }
            goal.equals("Gain Height", ignoreCase = true) -> {
                courses.filter { it.id.startsWith("stretch_") } +
                    courses.filterNot { it.id.startsWith("stretch_") }
            }
            goal.equals("Muscle Gain", ignoreCase = true) -> {
                val muscleMatches = if (!selectedMuscle.isNullOrBlank()) {
                    courses.filter { it.targetMuscle.equals(selectedMuscle, ignoreCase = true) }
                } else emptyList()
                val prioritized = courses.filter {
                    it.sectionCategory == SECTION_FULL_BODY_3D ||
                        it.sectionCategory == SECTION_UPPER_ARMS_3D ||
                        it.sectionCategory == SECTION_ABS_LEGS_3D
                }
                (muscleMatches + prioritized + courses).distinctBy { it.id }
            }
            goal.equals("Maintain Weight", ignoreCase = true) -> {
                val preferred = courses.filter {
                    it.id in setOf("3d_full_body_10", "stretch_notalk_20", "hiit_standing_15", "3d_abs_10")
                }
                (preferred + courses).distinctBy { it.id }
            }
            goal.equals("Endurance", ignoreCase = true) -> {
                val preferred = courses.filter {
                    it.id in setOf("hiit_standing_15", "3d_full_body_10", "stretch_notalk_15", "upper_sculpt_30")
                }
                (preferred + courses).distinctBy { it.id }
            }
            else -> courses
        }
    }

    fun shortLabelForSection(section: String): String = when (section) {
        SECTION_FULL_BODY_3D -> "Full Body 3D"
        SECTION_UPPER_ARMS_3D -> "Chest & Arms"
        SECTION_ABS_LEGS_3D -> "Abs & Upper"
        SECTION_CARDIO_STRETCH -> "HIIT & Stretch"
        else -> section
    }
}
