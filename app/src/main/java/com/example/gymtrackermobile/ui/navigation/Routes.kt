package com.example.gymtrackermobile.ui.navigation


object Routes {
    const val LOGIN = "login"
    const val HOME = "home"

    const val CATALOG = "catalog"

    const val PROFILE = "profile"
    const val SETTINGS = "settings"

    const val WORKOUTS = "workouts"
    const val WORKOUT_EDITOR = "workout_editor/{workoutId}?exerciseIds={exerciseIds}"

    fun workoutEditor(workoutId: String, exerciseIds: List<String> = emptyList()): String {
        return if (exerciseIds.isEmpty()) {
            "workout_editor/$workoutId"
        } else {
            "workout_editor/$workoutId?exerciseIds=${exerciseIds.joinToString(",")}"
        }
    }
}