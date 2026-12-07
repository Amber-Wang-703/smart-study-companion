package com.amber.studycompanion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.amber.studycompanion.data.entity.Assignment

@Dao
interface AssignmentDao {
    @Query("SELECT * FROM assignments ORDER BY deadline ASC")
    fun getAllAssignments(): LiveData<List<Assignment>>

    @Query("SELECT * FROM assignments WHERE is_completed = 0 ORDER BY deadline ASC")
    fun getPendingAssignments(): LiveData<List<Assignment>>

    @Query("SELECT * FROM assignments WHERE is_completed = 0 ORDER BY deadline ASC LIMIT :limit")
    fun getUpcomingAssignments(limit: Int = 3): LiveData<List<Assignment>>

    @Query("SELECT * FROM assignments WHERE course_id = :courseId ORDER BY deadline ASC")
    fun getAssignmentsByCourse(courseId: Long): LiveData<List<Assignment>>

    @Query("SELECT COUNT(*) FROM assignments")
    suspend fun getTotalCount(): Int

    @Query("SELECT COUNT(*) FROM assignments WHERE is_completed = 1")
    suspend fun getCompletedCount(): Int

    @Query("SELECT COUNT(*) FROM assignments WHERE is_completed = 0")
    suspend fun getPendingCount(): Int

    @Query("SELECT AVG(grade) FROM assignments WHERE grade IS NOT NULL")
    suspend fun getAverageGrade(): Float?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(assignment: Assignment): Long

    @Update
    suspend fun update(assignment: Assignment)

    @Delete
    suspend fun delete(assignment: Assignment)

    @Query("SELECT * FROM assignments ORDER BY deadline ASC")
    suspend fun getAllAssignmentsSync(): List<Assignment>
}
