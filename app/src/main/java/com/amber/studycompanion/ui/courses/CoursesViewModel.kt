package com.amber.studycompanion.ui.courses

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.data.entity.Course
import com.amber.studycompanion.data.repository.CourseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class CourseInfo(val name: String, val creditHours: String?, val professor: String)

data class CourseEntry(val code: String, val name: String, val professor: String) {
    // Shown in the dropdown list
    override fun toString() = "$code — $name"
}

class CoursesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CourseRepository(AppDatabase.getDatabase(application).courseDao())
    val allCourses = repository.allCourses

    // Autofill — consumed (reset to null) by the dialog after each use
    val autofillResult = MutableLiveData<CourseInfo?>()

    // Full sorted entry list for the autocomplete adapter
    val courseEntries = MutableLiveData<List<CourseEntry>>()

    fun loadCourseEntries() = viewModelScope.launch {
        if (courseEntries.value != null) {
            Log.d("CourseAC", "loadCourseEntries: already loaded (${courseEntries.value!!.size} entries), skipping")
            return@launch
        }
        Log.d("CourseAC", "loadCourseEntries: starting JSON parse")
        val dir = getCourseDirectory()
        val entries = dir.entries
            .map { (code, info) -> CourseEntry(code, info.name, info.professor) }
            .sortedBy { it.code }
        Log.d("CourseAC", "loadCourseEntries: parsed ${entries.size} entries, posting to LiveData")
        courseEntries.postValue(entries)
    }

    private var courseDirectory: Map<String, CourseInfo>? = null

    fun lookupCourseCode(rawCode: String) = viewModelScope.launch {
        val key = rawCode.trim()
            .replace(Regex("([A-Za-z]+)(\\d+)"), "$1 $2")
            .uppercase()  // "cs225" or "CS225" → "CS 225"
        val dir = getCourseDirectory()
        autofillResult.postValue(dir[key])
    }

    private suspend fun getCourseDirectory(): Map<String, CourseInfo> {
        courseDirectory?.let { return it }
        return withContext(Dispatchers.IO) {
            val json = getApplication<Application>()
                .assets.open("courses.json")
                .bufferedReader().readText()
            val root = JSONObject(json)
            val map = mutableMapOf<String, CourseInfo>()
            for (key in root.keys()) {
                val obj = root.getJSONObject(key)
                map[key] = CourseInfo(
                    name = obj.optString("name"),
                    creditHours = obj.opt("creditHours")?.toString(),
                    professor = obj.optString("professor"),
                )
            }
            courseDirectory = map
            map
        }
    }

    fun insert(course: Course) = viewModelScope.launch { repository.insert(course) }
    fun update(course: Course) = viewModelScope.launch { repository.update(course) }
    fun delete(course: Course) = viewModelScope.launch { repository.delete(course) }
}
