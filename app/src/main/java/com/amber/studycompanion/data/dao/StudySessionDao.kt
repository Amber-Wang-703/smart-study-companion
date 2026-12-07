package com.amber.studycompanion.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.amber.studycompanion.data.entity.StudySession

@Dao
interface StudySessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: StudySession)

    @Query("DELETE FROM study_sessions")
    suspend fun deleteAll()

    @Query("SELECT * FROM study_sessions WHERE date >= :since ORDER BY date DESC")
    suspend fun getSessionsSince(since: String): List<StudySession>

    @Query("SELECT AVG(focus_score) FROM study_sessions")
    suspend fun getAverageFocusScore(): Float?

    @Query("SELECT SUM(duration_minutes) FROM study_sessions WHERE course_id = :courseId AND date >= :since")
    suspend fun getWeeklyMinutesForCourse(courseId: Long, since: String): Int?

    @Query("SELECT SUM(duration_minutes) FROM study_sessions WHERE date >= :since")
    suspend fun getTotalMinutesSince(since: String): Int?

    /** For pie chart: total minutes grouped by course */
    @Query("SELECT course_id, SUM(duration_minutes) AS totalMinutes FROM study_sessions GROUP BY course_id")
    suspend fun getMinutesPerCourse(): List<CourseMinutes>

    /** For line chart: avg focus score per day over last N days */
    @Query("""
        SELECT date, AVG(focus_score) AS avgFocus
        FROM study_sessions
        WHERE date >= :since
        GROUP BY date
        ORDER BY date ASC
    """)
    suspend fun getFocusTrend(since: String): List<DailyFocusScore>
}

data class CourseMinutes(
    val course_id: Long,
    val totalMinutes: Int
)

data class DailyFocusScore(
    val date: String,
    val avgFocus: Float
)
