package com.amber.studycompanion.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sub_tasks",
    foreignKeys = [ForeignKey(
        entity = Assignment::class,
        parentColumns = ["assignment_id"],
        childColumns = ["assignment_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("assignment_id")]
)
data class SubTask(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "sub_task_id") val subTaskId: Long = 0,
    @ColumnInfo(name = "assignment_id") val assignmentId: Long,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
