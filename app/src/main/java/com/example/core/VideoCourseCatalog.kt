package com.example.core

import com.example.model.VideoWorkoutCourse

object VideoCourseCatalog {

    val courses: List<VideoWorkoutCourse> = listOf(
        // Weight Loss (3D / Fat Burn)
        VideoWorkoutCourse(
            id = "wl_1",
            title = "3D Full-Body Fat Burn Circuit (25 min)",
            goalCategory = "Weight Loss",
            targetMuscle = "Full Body",
            durationLabel = "25 min • High Burn",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=Lscqihirc3c",
            description = "Intense bodyweight HIIT & metabolic intervals designed to torch calories without equipment.",
            motionType = "cardio"
        ),
        VideoWorkoutCourse(
            id = "wl_2",
            title = "No-Jumping Joint-Safe Fat Burn",
            goalCategory = "Weight Loss",
            targetMuscle = "Full Body",
            durationLabel = "20 min • Low Impact",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=2MoY6_n01gY",
            description = "Apartment-friendly standing cardio & toning routine with zero jumping stress on knees.",
            motionType = "cardio"
        ),
        VideoWorkoutCourse(
            id = "wl_3",
            title = "12-Min Express Belly & Fat Shred",
            goalCategory = "Weight Loss",
            targetMuscle = "Abs",
            durationLabel = "12 min • Express",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=4EYp7VPa__8",
            description = "Fast conditioning burst combining core engagement and fat-loss intervals.",
            motionType = "crunch"
        ),

        // Muscle Gain - Targeted by Muscle (Abs, Biceps, Arm, Leg, Chest, Back, Shoulders, Full Body)
        VideoWorkoutCourse(
            id = "mg_abs",
            title = "3D Core & Six-Pack Abs Sculpt",
            goalCategory = "Muscle Gain",
            targetMuscle = "Abs",
            durationLabel = "10 min • Core Focus",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=3d+anatomy+abs+core+workout+hypertrophy",
            description = "Targets upper abs, lower abs, and obliques with controlled spinal flexion & plank tension.",
            motionType = "crunch"
        ),
        VideoWorkoutCourse(
            id = "mg_biceps",
            title = "3D Dumbbell Biceps Peak & Curl Guide",
            goalCategory = "Muscle Gain",
            targetMuscle = "Biceps",
            durationLabel = "14 min • Hypertrophy",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=3d+muscle+animation+dumbbell+bicep+curls+workout",
            description = "Incline dumbbell curls, hammer curls, and strict tempo reps for maximum bicep peak growth.",
            motionType = "curl"
        ),
        VideoWorkoutCourse(
            id = "mg_arm",
            title = "Complete Arm Builder (Biceps + Triceps)",
            goalCategory = "Muscle Gain",
            targetMuscle = "Arm",
            durationLabel = "18 min • Arms",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=3d+arm+workout+biceps+triceps+dumbbell+exercises",
            description = "Balanced superset routine pairing bicep curls with overhead triceps extensions and dips.",
            motionType = "curl"
        ),
        VideoWorkoutCourse(
            id = "mg_leg",
            title = "3D Leg Strength: Squats & Lunges",
            goalCategory = "Muscle Gain",
            targetMuscle = "Leg",
            durationLabel = "22 min • Lower Body",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=3d+leg+workout+squats+bulgarian+split+squat+form",
            description = "Deep quad, hamstring, and glute builder using squats, split squats, and calf raises.",
            motionType = "squat"
        ),
        VideoWorkoutCourse(
            id = "mg_chest",
            title = "Chest & Push Hypertrophy Course",
            goalCategory = "Muscle Gain",
            targetMuscle = "Chest",
            durationLabel = "20 min • Push",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=3d+chest+workout+bench+press+pushups+muscle+animation",
            description = "Upper and mid-chest activation with incline dumbbell press, flyes, and controlled push-ups.",
            motionType = "pushup"
        ),
        VideoWorkoutCourse(
            id = "mg_back",
            title = "Back Width & Pull Posture Course",
            goalCategory = "Muscle Gain",
            targetMuscle = "Back",
            durationLabel = "20 min • Pull",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=3d+back+workout+lats+rows+pullups+animation",
            description = "Rows, lat pulldowns, and scapular pulls to build a strong V-taper back.",
            motionType = "pushup"
        ),
        VideoWorkoutCourse(
            id = "mg_shoulders",
            title = "3D Shoulder Cap & Deltoid Course",
            goalCategory = "Muscle Gain",
            targetMuscle = "Shoulders",
            durationLabel = "16 min • Delts",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=3d+shoulder+workout+overhead+press+lateral+raises+animation",
            description = "Overhead presses and lateral raises targeting front, side, and rear deltoids.",
            motionType = "curl"
        ),
        VideoWorkoutCourse(
            id = "mg_full",
            title = "Full-Body Lean Mass Compound Program",
            goalCategory = "Muscle Gain",
            targetMuscle = "Full Body",
            durationLabel = "28 min • Compound",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=3d+full+body+muscle+gain+gym+workout+guide",
            description = "Compound squats, presses, and rows for balanced whole-body hypertrophy.",
            motionType = "squat"
        ),

        // Gain Height (Spinal Decompression, Hanging, Posture Mobility)
        VideoWorkoutCourse(
            id = "gh_1",
            title = "Spinal Decompression & Grow Taller Mobility",
            goalCategory = "Gain Height",
            targetMuscle = "Full Body",
            durationLabel = "15 min • Posture Flow",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=grow+taller+spinal+decompression+stretching+exercises+workout",
            description = "Passive bar hangs, cobra stretch, cat-cow, and hip-flexor lengthening to decompress the spine and stand taller.",
            motionType = "stretch"
        ),
        VideoWorkoutCourse(
            id = "gh_2",
            title = "Posture Alignment & Upright Spine Course",
            goalCategory = "Gain Height",
            targetMuscle = "Back",
            durationLabel = "12 min • Thoracic Stretch",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=fix+posture+lengthen+spine+upper+back+stretching+3d",
            description = "Thoracic extensions, Y-W raises, and chest openers to reverse slouching and unlock full standing height.",
            motionType = "stretch"
        ),

        // Maintain Weight & Endurance
        VideoWorkoutCourse(
            id = "mw_1",
            title = "Balanced Tone & Daily Maintenance Flow",
            goalCategory = "Maintain Weight",
            targetMuscle = "Full Body",
            durationLabel = "20 min • Balanced",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/watch?v=2MoY6_n01gY",
            description = "Sustainable daily movement combining mobility, core control, and steady cardio.",
            motionType = "cardio"
        ),
        VideoWorkoutCourse(
            id = "end_1",
            title = "Ethiopian Runner Stamina & VO2 Conditioning",
            goalCategory = "Endurance",
            targetMuscle = "Leg",
            durationLabel = "22 min • Stamina",
            is3DGuided = true,
            youtubeUrl = "https://www.youtube.com/results?search_query=running+endurance+stamina+plyometric+leg+conditioning+workout",
            description = "Interval stamina drills, single-leg balance, and calf/ankle resilience built for endurance athletes.",
            motionType = "cardio"
        )
    )

    fun filterFor(goal: String, selectedMuscle: String?): List<VideoWorkoutCourse> {
        val byGoal = courses.filter { it.goalCategory.equals(goal, ignoreCase = true) }
        if (goal.equals("Muscle Gain", ignoreCase = true) && !selectedMuscle.isNullOrBlank()) {
            val exactMuscle = byGoal.filter { it.targetMuscle.equals(selectedMuscle, ignoreCase = true) }
            val others = byGoal.filterNot { it.targetMuscle.equals(selectedMuscle, ignoreCase = true) }
            return exactMuscle + others
        }
        return if (byGoal.isNotEmpty()) byGoal else courses
    }
}
