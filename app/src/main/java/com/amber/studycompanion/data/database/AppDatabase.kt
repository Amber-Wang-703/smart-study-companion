package com.amber.studycompanion.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.amber.studycompanion.data.dao.AssignmentDao
import com.amber.studycompanion.data.dao.CourseDao
import com.amber.studycompanion.data.dao.HabitDao
import com.amber.studycompanion.data.dao.StudySessionDao
import com.amber.studycompanion.data.dao.ReviewSessionDao
import com.amber.studycompanion.data.dao.SubTaskDao
import com.amber.studycompanion.data.entity.Assignment
import com.amber.studycompanion.data.entity.Course
import com.amber.studycompanion.data.entity.Habit
import com.amber.studycompanion.data.entity.HabitCompletion
import com.amber.studycompanion.data.entity.ReviewSession
import com.amber.studycompanion.data.entity.StudySession
import com.amber.studycompanion.data.entity.SubTask

@Database(
    entities = [Course::class, Assignment::class, Habit::class, HabitCompletion::class,
        StudySession::class, SubTask::class, ReviewSession::class],
    version = 9,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun assignmentDao(): AssignmentDao
    abstract fun habitDao(): HabitDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun subTaskDao(): SubTaskDao
    abstract fun reviewSessionDao(): ReviewSessionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE assignments ADD COLUMN grade REAL")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE courses ADD COLUMN weekly_goal_minutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE courses ADD COLUMN grade_weight_earned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS study_sessions (
                        session_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        course_id INTEGER NOT NULL DEFAULT 0,
                        date TEXT NOT NULL,
                        duration_minutes INTEGER NOT NULL,
                        energy_rating INTEGER NOT NULL,
                        distraction_count INTEGER NOT NULL,
                        focus_score INTEGER NOT NULL,
                        brain_dump TEXT NOT NULL DEFAULT ''
                    )
                """.trimIndent())
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS review_sessions (
                        review_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        assignment_id INTEGER NOT NULL,
                        interval_days INTEGER NOT NULL,
                        scheduled_at INTEGER NOT NULL,
                        is_completed INTEGER NOT NULL DEFAULT 0,
                        completed_at INTEGER,
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(assignment_id) REFERENCES assignments(assignment_id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_review_sessions_assignment_id ON review_sessions(assignment_id)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add tags column to study_sessions
                db.execSQL("ALTER TABLE study_sessions ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                // Add estimated/actual time to assignments
                db.execSQL("ALTER TABLE assignments ADD COLUMN estimated_minutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE assignments ADD COLUMN actual_minutes INTEGER NOT NULL DEFAULT 0")
                // Create sub_tasks table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS sub_tasks (
                        sub_task_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        assignment_id INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        is_completed INTEGER NOT NULL DEFAULT 0,
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(assignment_id) REFERENCES assignments(assignment_id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sub_tasks_assignment_id ON sub_tasks(assignment_id)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE study_sessions ADD COLUMN focused_minutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE study_sessions ADD COLUMN distracted_minutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE study_sessions ADD COLUMN distraction_reasons TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE assignments ADD COLUMN assignment_type TEXT NOT NULL DEFAULT 'OTHER'")
            }
        }

        // Removes the grade_weight_earned column from courses (Grade Predictor feature removed).
        // SQLite doesn't support DROP COLUMN on older APIs, so we recreate the table.
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS courses_new (
                        course_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        course_name TEXT NOT NULL,
                        course_code TEXT NOT NULL DEFAULT '',
                        color TEXT NOT NULL DEFAULT '#4CAF50',
                        created_at INTEGER NOT NULL,
                        professor TEXT NOT NULL DEFAULT '',
                        weekly_goal_minutes INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO courses_new
                    SELECT course_id, course_name, course_code, color, created_at, professor, weekly_goal_minutes
                    FROM courses
                """.trimIndent())
                db.execSQL("DROP TABLE courses")
                db.execSQL("ALTER TABLE courses_new RENAME TO courses")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "study_companion_db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
