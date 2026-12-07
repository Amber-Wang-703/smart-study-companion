package com.amber.studycompanion.reward

data class BadgeInfo(
    val id: String,
    val name: String,
    val description: String,
    val icon: String
) {
    companion object {
        val ALL = listOf(
            BadgeInfo("first_assignment", "First Step",      "Complete your first assignment",          "📝"),
            BadgeInfo("assignment_10",    "On a Roll!",      "Complete 10 assignments",                 "🎯"),
            BadgeInfo("habit_streak_7",   "Week Warrior",    "Keep a habit streak for 7 days",          "🔥"),
            BadgeInfo("habit_streak_30",  "Monthly Master",  "Keep a habit streak for 30 days",         "💎"),
            BadgeInfo("pomodoro_10",      "Focus Machine",   "Complete 10 Pomodoro sessions",           "⏱️"),
            BadgeInfo("early_bird",       "Early Bird",      "Log in before 8am",                       "🌅"),
            BadgeInfo("water_goal_7",     "Hydration Hero",  "Hit your water goal 7 days in a row",     "💧")
        )

        fun fromId(id: String): BadgeInfo? = ALL.find { it.id == id }
    }
}
