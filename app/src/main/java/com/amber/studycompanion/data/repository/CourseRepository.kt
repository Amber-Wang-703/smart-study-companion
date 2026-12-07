package com.amber.studycompanion.data.repository

import com.amber.studycompanion.data.dao.CourseDao
import com.amber.studycompanion.data.entity.Course

class CourseRepository(private val courseDao: CourseDao) {
    val allCourses = courseDao.getAllCourses()

    suspend fun insert(course: Course) = courseDao.insert(course)
    suspend fun update(course: Course) = courseDao.update(course)
    suspend fun delete(course: Course) = courseDao.delete(course)
    suspend fun getCourseById(id: Long) = courseDao.getCourseById(id)
    suspend fun getCourseCount() = courseDao.getCourseCount()
}
