package com.amber.studycompanion.data.entity

enum class AssignmentType(val displayName: String) {
    ESSAY("Essay"),
    QUIZ("Quiz"),
    PROJECT("Project"),
    HOMEWORK("Homework"),
    LAB("Lab"),
    READING("Reading"),
    PRESENTATION("Presentation"),
    EXAM("Exam"),
    OTHER("Other");

    companion object {
        fun displayNames(): List<String> = entries.map { it.displayName }
        fun fromDisplay(name: String): AssignmentType =
            entries.firstOrNull { it.displayName == name } ?: OTHER
    }
}
