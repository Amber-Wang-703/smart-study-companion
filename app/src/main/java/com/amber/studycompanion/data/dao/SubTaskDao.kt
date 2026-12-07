package com.amber.studycompanion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.amber.studycompanion.data.entity.SubTask

@Dao
interface SubTaskDao {
    @Query("SELECT * FROM sub_tasks WHERE assignment_id = :assignmentId ORDER BY created_at ASC")
    fun getSubTasksForAssignment(assignmentId: Long): LiveData<List<SubTask>>

    @Query("SELECT * FROM sub_tasks WHERE assignment_id = :assignmentId ORDER BY created_at ASC")
    suspend fun getSubTasksSync(assignmentId: Long): List<SubTask>

    @Query("""
        SELECT assignment_id,
               COUNT(*) AS total,
               SUM(CASE WHEN is_completed = 1 THEN 1 ELSE 0 END) AS completed
        FROM sub_tasks GROUP BY assignment_id
    """)
    suspend fun getSubTaskCountsForAll(): List<SubTaskCount>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subTask: SubTask): Long

    @Update
    suspend fun update(subTask: SubTask)

    @Delete
    suspend fun delete(subTask: SubTask)

    @Query("DELETE FROM sub_tasks WHERE assignment_id = :assignmentId")
    suspend fun deleteAllForAssignment(assignmentId: Long)
}

data class SubTaskCount(
    val assignment_id: Long,
    val total: Int,
    val completed: Int
)
