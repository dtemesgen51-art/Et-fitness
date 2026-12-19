package com.example.core

import com.example.model.VideoWorkoutCourse

object VideoCourseCatalog {

    const val SECTION_WEIGHT_LOSS = "Weight Loss & Fat Burning"
    const val SECTION_POSTURE = "Posture & Spinal Decompression"
    const val SECTION_TARGETED_MUSCLE = "Targeted Muscle Building"
    const val SECTION_HEALTHY_GAIN = "Healthy Weight & Muscle Gain"

    val orderedSections: List<String> = listOf(
        SECTION_WEIGHT_LOSS,
        SECTION_POSTURE,
        SECTION_TARGETED_MUSCLE,
        SECTION_HEALTHY_GAIN
    )

    val courses: List<VideoWorkoutCourse> = listOf(
        // 1. Weight Loss & Fat Burning
        VideoWorkoutCourse(
            id = "wl_yale",
            title = "Lifestyle Interventions for Weight Loss",
            goalCategory = "Weight Loss",
            targetMuscle = "Full Body",
            durationLabel = "Guide • Science-Based",
            is3DGuided = false,
            youtubeUrl = "https://www.youtube.com/watch?v=Y43WnkpFnj0",
            description = "Evidence-based lifestyle, nutrition, and daily habit guidance from Yale Medicine for sustainable fat loss.",
            motionType = "cardio",
            channelName = "Yale Medicine",
            sectionCategory = SECTION_WEIGHT_LOSS,
            videoId = "Y43WnkpFnj0"
        ),
        VideoWorkoutCourse(
            id = "wl_nippard",
            title = "The Smartest Way To Get Lean",
            goalCategory = "Weight Loss",
            targetMuscle = "Full Body",
            durationLabel = "Guide • Fat Loss",
            is3DGuided = false,
            youtubeUrl = "https://www.youtube.com/watch?v=d8V9ZaSq9Oc",
            description = "Step-by-step science-backed plan to lose body fat while preserving lean muscle mass.",
            motionType = "cardio",
            channelName = "Jeff Nippard",
            sectionCategory = SECTION_WEIGHT_LOSS,
            videoId = "d8V9ZaSq9Oc"
        ),
        VideoWorkoutCourse(
            id = "wl_nhs_hiit",
            title = "Introduction to HIIT - Workout 1",
            goalCategory = "Weight Loss",
            targetMuscle = "Full Body",
            durationLabel = "HIIT • Beginner",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=wa0Jtlh3J2s",
            description = "Guided high-intensity interval training session from the NHS to boost cardio fitness and calorie burn.",
            motionType = "cardio",
            channelName = "NHS",
            sectionCategory = SECTION_WEIGHT_LOSS,
            videoId = "wa0Jtlh3J2s"
        ),
        VideoWorkoutCourse(
            id = "wl_walk",
            title = "30 Min FAST Walk for Fat Loss",
            goalCategory = "Weight Loss",
            targetMuscle = "Full Body",
            durationLabel = "30 min • Low Impact",
            is3DGuided = false,
            youtubeUrl = "https://www.youtube.com/watch?v=ZHB09YP2fMc",
            description = "High-energy indoor walking workout to hit daily step goals and burn calories without jumping.",
            motionType = "cardio",
            channelName = "growwithjo",
            sectionCategory = SECTION_WEIGHT_LOSS,
            videoId = "ZHB09YP2fMc"
        ),
        VideoWorkoutCourse(
            id = "wl_fb_cardio",
            title = "30 Minute Bodyweight Cardio",
            goalCategory = "Weight Loss",
            targetMuscle = "Full Body",
            durationLabel = "30 min • No Equipment",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=5mCcUndJMo8",
            description = "Full-body conditioning cardio workout requiring zero equipment for effective fat burning at home.",
            motionType = "cardio",
            channelName = "Fitness Blender",
            sectionCategory = SECTION_WEIGHT_LOSS,
            videoId = "5mCcUndJMo8"
        ),

        // 2. Posture & Spinal Decompression
        VideoWorkoutCourse(
            id = "gh_posture",
            title = "Science-Based Posture Routine",
            goalCategory = "Gain Height",
            targetMuscle = "Back",
            durationLabel = "Routine • Posture Flow",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=iH7aguEzZUs",
            description = "Corrective thoracic mobility and spinal decompression routine to fix slouching and stand taller.",
            motionType = "stretch",
            channelName = "Jeremy Ethier",
            sectionCategory = SECTION_POSTURE,
            videoId = "iH7aguEzZUs"
        ),

        // 3. Targeted Muscle Building (Abs, Biceps & Triceps)
        VideoWorkoutCourse(
            id = "mg_abs_nippard",
            title = "Science-Based Abs Workout",
            goalCategory = "Muscle Gain",
            targetMuscle = "Abs",
            durationLabel = "Abs • Hypertrophy",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=1fbU_MkV7NE",
            description = "Evidence-based core exercises targeting upper abs, lower abs, and obliques for visible strength.",
            motionType = "crunch",
            channelName = "Jeff Nippard",
            sectionCategory = SECTION_TARGETED_MUSCLE,
            videoId = "1fbU_MkV7NE"
        ),
        VideoWorkoutCourse(
            id = "mg_arm_nippard",
            title = "Science-Based Arm Workout",
            goalCategory = "Muscle Gain",
            targetMuscle = "Arm",
            durationLabel = "Biceps & Triceps",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=0AUGkch3tzc",
            description = "Targeted bicep and triceps training built on biomechanics and progressive overload.",
            motionType = "curl",
            channelName = "Jeff Nippard",
            sectionCategory = SECTION_TARGETED_MUSCLE,
            videoId = "0AUGkch3tzc"
        ),
        VideoWorkoutCourse(
            id = "mg_arm_thenx",
            title = "Complete Arm Workout at Home",
            goalCategory = "Muscle Gain",
            targetMuscle = "Biceps",
            durationLabel = "No Equipment • Home",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=WzFMnRUzYog",
            description = "Calisthenics arm workout focusing on biceps and triceps strength with zero gym equipment needed.",
            motionType = "curl",
            channelName = "THENX",
            sectionCategory = SECTION_TARGETED_MUSCLE,
            videoId = "WzFMnRUzYog"
        ),

        // 4. Healthy Weight & Muscle Gain
        VideoWorkoutCourse(
            id = "hg_bulk_short",
            title = "How To Bulk Up Fast",
            goalCategory = "Muscle Gain",
            targetMuscle = "Full Body",
            durationLabel = "Short • Lean Bulk",
            is3DGuided = false,
            youtubeUrl = "https://www.youtube.com/shorts/zCL4qlfsLUc",
            description = "Quick science-backed tips for eating in a healthy calorie surplus to gain muscle efficiently.",
            motionType = "squat",
            channelName = "Jeff Nippard",
            sectionCategory = SECTION_HEALTHY_GAIN,
            videoId = "zCL4qlfsLUc",
            isShort = true
        ),
        VideoWorkoutCourse(
            id = "hg_fb_strength",
            title = "Total Body Strength Workout",
            goalCategory = "Muscle Gain",
            targetMuscle = "Full Body",
            durationLabel = "Full Body • Strength",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=siIicrZ4gng",
            description = "Balanced full-body resistance workout building healthy muscle mass, strength, and stability.",
            motionType = "squat",
            channelName = "Fitness Blender",
            sectionCategory = SECTION_HEALTHY_GAIN,
            videoId = "siIicrZ4gng"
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
                courses.filter { it.sectionCategory == SECTION_WEIGHT_LOSS } +
                    courses.filter { it.sectionCategory != SECTION_WEIGHT_LOSS }
            }
            goal.equals("Gain Height", ignoreCase = true) -> {
                courses.filter { it.sectionCategory == SECTION_POSTURE } +
                    courses.filter { it.sectionCategory != SECTION_POSTURE }
            }
            goal.equals("Muscle Gain", ignoreCase = true) -> {
                val muscleMatches = if (!selectedMuscle.isNullOrBlank()) {
                    courses.filter { it.targetMuscle.equals(selectedMuscle, ignoreCase = true) }
                } else emptyList()
                val targetedAndGain = courses.filter {
                    it.sectionCategory == SECTION_TARGETED_MUSCLE || it.sectionCategory == SECTION_HEALTHY_GAIN
                }
                val rest = courses.filterNot { it in targetedAndGain }
                (muscleMatches + targetedAndGain + rest).distinctBy { it.id }
            }
            goal.equals("Maintain Weight", ignoreCase = true) -> {
                val preferred = courses.filter { it.id in setOf("wl_walk", "gh_posture", "hg_fb_strength", "wl_yale") }
                (preferred + courses).distinctBy { it.id }
            }
            goal.equals("Endurance", ignoreCase = true) -> {
                val preferred = courses.filter { it.id in setOf("wl_nhs_hiit", "wl_fb_cardio", "wl_walk", "hg_fb_strength") }
                (preferred + courses).distinctBy { it.id }
            }
            else -> courses
        }
    }

    fun shortLabelForSection(section: String): String = when (section) {
        SECTION_WEIGHT_LOSS -> "Weight Loss"
        SECTION_POSTURE -> "Posture & Spine"
        SECTION_TARGETED_MUSCLE -> "Abs & Arms"
        SECTION_HEALTHY_GAIN -> "Healthy Gain"
        else -> section
    }
}
