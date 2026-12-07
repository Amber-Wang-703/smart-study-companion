package com.amber.studycompanion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.amber.studycompanion.data.entity.Course

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY course_name ASC")
    fun getAllCourses(): LiveData<List<Course>>

    @Query("SELECT * FROM courses WHERE course_id = :id")
    suspend fun getCourseById(id: Long): Course?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(course: Course): Long

    @Update
    suspend fun update(course: Course)

    @Delete
    suspend fun delete(course: Course)

    @Query("SELECT COUNT(*) FROM courses")
    suspend fun getCourseCount(): Int

    @Query("SELECT * FROM courses ORDER BY course_name ASC")
    suspend fun getAllCoursesSync(): List<com.amber.studycompanion.data.entity.Course>
}
