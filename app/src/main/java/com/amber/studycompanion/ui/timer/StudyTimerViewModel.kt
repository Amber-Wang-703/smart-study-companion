package com.amber.studycompanion.ui.timer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.data.entity.StudySession
import com.amber.studycompanion.data.repository.CourseRepository
import com.amber.studycompanion.data.repository.StudySessionRepository
import com.amber.studycompanion.reward.RewardManager
import com.amber.studycompanion.reward.RewardResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class TimerPhase { WORK, SHORT_BREAK, LONG_BREAK }
enum class TimerState { IDLE, RUNNING, PAUSED, DISTRACTED }

data class DistractionEvent(val reason: String, val timestampMs: Long, var durationSeconds: Int = 0)

class StudyTimerViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val DEFAULT_WORK_MINUTES = 25
        const val DEFAULT_SHORT_BREAK_MINUTES = 5
        const val DEFAULT_LONG_BREAK_MINUTES = 15
        private const val PREFS = "timer_prefs"
        private const val KEY_WORK = "work_minutes"
        private const val KEY_SHORT = "short_break_minutes"
        private const val KEY_LONG = "long_break_minutes"
        // Persisted timer session state
        private const val KEY_SAVED_PHASE = "saved_phase"
        private const val KEY_SAVED_STATE = "saved_state"
        private const val KEY_SAVED_TIME = "saved_time_remaining"
        private const val KEY_SAVED_CYCLES = "saved_cycles"
        private const val KEY_SAVED_ENERGY = "saved_energy"
        private const val KEY_SAVED_DISTRACTIONS = "saved_distractions"
        private const val KEY_SAVED_SESSION_START = "saved_session_start"
        private const val KEY_SAVED_FOCUSED_SECS = "saved_focused_secs"
        private const val KEY_SAVED_DISTRACTED_SECS = "saved_distracted_secs"
        private const val KEY_SAVED_DISTRACTION_REASONS = "saved_distraction_reasons"

        val BRAIN_DUMP_TAGS = listOf("Focused", "Struggling", "Breakthrough", "Need Review", "Questions", "Notes")

        val DISTRACTION_REASONS = listOf(
            "📱 Got a notification",
            "📞 Phone call",
            "😴 Tired / need a break",
            "📺 Wanted to watch something",
            "💬 Someone interrupted me",
            "Other"
        )
    }

    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // Custom duration settings (in seconds)
    private val _workSeconds get() = prefs.getInt(KEY_WORK, DEFAULT_WORK_MINUTES) * 60
    private val _shortBreakSeconds get() = prefs.getInt(KEY_SHORT, DEFAULT_SHORT_BREAK_MINUTES) * 60
    private val _longBreakSeconds get() = prefs.getInt(KEY_LONG, DEFAULT_LONG_BREAK_MINUTES) * 60

    private val db = AppDatabase.getDatabase(application)
    val allCourses = CourseRepository(db.courseDao()).allCourses
    private val sessionRepo = StudySessionRepository(db.studySessionDao())

    private val _timeRemaining = MutableLiveData(_workSeconds)
    val timeRemaining: LiveData<Int> = _timeRemaining

    private val _phase = MutableLiveData(TimerPhase.WORK)
    val phase: LiveData<TimerPhase> = _phase

    private val _state = MutableLiveData(TimerState.IDLE)
    val state: LiveData<TimerState> = _state

    private val _cyclesCompleted = MutableLiveData(0)
    val cyclesCompleted: LiveData<Int> = _cyclesCompleted

    private val _energyRating = MutableLiveData(3)
    val energyRating: LiveData<Int> = _energyRating

    private val _distractionCount = MutableLiveData(0)
    val distractionCount: LiveData<Int> = _distractionCount

    private val _workPhaseCompleted = MutableLiveData<Boolean>(false)
    val workPhaseCompleted: LiveData<Boolean> = _workPhaseCompleted

    private val _rewardEvent = MutableLiveData<RewardResult?>(null)
    val rewardEvent: LiveData<RewardResult?> = _rewardEvent
    fun consumeReward() { _rewardEvent.value = null }

    private val _settingsChanged = MutableLiveData<Unit>()
    val settingsChanged: LiveData<Unit> = _settingsChanged

    // One-shot event: tells the fragment to show the distraction reason dialog.
    // Fragment must call consumeDistractionDialogEvent() after handling it.
    private val _showDistractionDialog = MutableLiveData<Unit?>()
    val showDistractionDialog: LiveData<Unit?> = _showDistractionDialog

    // Accumulated focused/distracted time for this session
    private val _focusedSeconds = MutableLiveData(0)
    val focusedSeconds: LiveData<Int> = _focusedSeconds

    private val _distractedSeconds = MutableLiveData(0)
    val distractedSeconds: LiveData<Int> = _distractedSeconds

    // Wall-clock instant when the distraction button was tapped
    private var distractionStartMs: Long = 0L
    // Log of distraction events for this session
    private val distractionEvents = mutableListOf<DistractionEvent>()

    init {
        restoreTimerState()
    }

    fun getWorkMinutes() = prefs.getInt(KEY_WORK, DEFAULT_WORK_MINUTES)
    fun getShortBreakMinutes() = prefs.getInt(KEY_SHORT, DEFAULT_SHORT_BREAK_MINUTES)
    fun getLongBreakMinutes() = prefs.getInt(KEY_LONG, DEFAULT_LONG_BREAK_MINUTES)

    fun saveDurations(workMin: Int, shortMin: Int, longMin: Int) {
        prefs.edit()
            .putInt(KEY_WORK, workMin.coerceIn(1, 120))
            .putInt(KEY_SHORT, shortMin.coerceIn(1, 60))
            .putInt(KEY_LONG, longMin.coerceIn(1, 60))
            .apply()
        if (_state.value == TimerState.IDLE) {
            _timeRemaining.value = _workSeconds
        }
        _settingsChanged.value = Unit
    }

    var selectedCourseIndex: Int = -1

    private var timerJob: Job? = null
    private var sessionStartSeconds: Int = 0

    fun setEnergyRating(rating: Int) { _energyRating.value = rating }

    // ── Distraction flow ────────────────────────────────────────────────────

    /** Step 1: user taps the distraction button while timer is running. */
    fun onDistractionTapped() {
        if (_state.value != TimerState.RUNNING) return
        timerJob?.cancel()
        distractionStartMs = System.currentTimeMillis()
        _state.value = TimerState.DISTRACTED
        _showDistractionDialog.value = Unit
        saveTimerState()
    }

    /** Called by the fragment once it has consumed the one-shot dialog event. */
    fun consumeDistractionDialogEvent() {
        _showDistractionDialog.value = null
    }

    /** Step 2: called with whatever reason the user selected (or typed). */
    fun logDistractionReason(reason: String) {
        distractionEvents.add(DistractionEvent(reason = reason, timestampMs = System.currentTimeMillis()))
        _distractionCount.value = (_distractionCount.value ?: 0) + 1
    }

    /** Step 3: user taps "Back to studying" — compute distracted duration and resume. */
    fun resumeFromDistraction() {
        if (_state.value != TimerState.DISTRACTED) return
        if (distractionStartMs > 0L) {
            val durationSecs = ((System.currentTimeMillis() - distractionStartMs) / 1000).toInt()
            _distractedSeconds.value = (_distractedSeconds.value ?: 0) + durationSecs
            distractionEvents.lastOrNull()?.durationSeconds = durationSecs
            distractionStartMs = 0L
        }
        start()
    }

    // ── Timer controls ──────────────────────────────────────────────────────

    fun start() {
        if (_state.value == TimerState.RUNNING) return
        if (_state.value == TimerState.IDLE) sessionStartSeconds = _timeRemaining.value ?: _workSeconds
        _state.value = TimerState.RUNNING
        saveTimerState()
        timerJob = viewModelScope.launch {
            while ((_timeRemaining.value ?: 0) > 0) {
                delay(1000)
                _timeRemaining.value = (_timeRemaining.value ?: 0) - 1
                _focusedSeconds.value = (_focusedSeconds.value ?: 0) + 1
            }
            onPhaseComplete()
        }
    }

    fun pause() {
        timerJob?.cancel()
        _state.value = TimerState.PAUSED
        saveTimerState()
    }

    fun reset() {
        timerJob?.cancel()
        _state.value = TimerState.IDLE
        _phase.value = TimerPhase.WORK
        _timeRemaining.value = _workSeconds
        _distractionCount.value = 0
        _focusedSeconds.value = 0
        _distractedSeconds.value = 0
        distractionEvents.clear()
        distractionStartMs = 0L
        clearSavedTimerState()
    }

    fun skipPhase() {
        timerJob?.cancel()
        _state.value = TimerState.IDLE
        onPhaseComplete()
    }

    /** Called by Fragment after user submits the brain dump dialog. tags = comma-separated */
    fun saveSession(brainDump: String, tags: String) {
        _workPhaseCompleted.value = false
        val courses = allCourses.value ?: emptyList()
        val courseId = if (selectedCourseIndex in courses.indices) courses[selectedCourseIndex].courseId else 0L
        val energy = _energyRating.value ?: 3
        val distractions = _distractionCount.value ?: 0
        val focusScore = maxOf(0, minOf(100, energy * 20 - distractions * 8))
        val elapsed = sessionStartSeconds - (_timeRemaining.value ?: 0)
        val durationMinutes = (elapsed / 60).coerceAtLeast(1)
        val focusedMins = (_focusedSeconds.value ?: 0) / 60
        val distractedMins = (_distractedSeconds.value ?: 0) / 60
        val reasons = distractionEvents.joinToString(", ") { it.reason }

        viewModelScope.launch {
            sessionRepo.insert(
                StudySession(
                    courseId = courseId,
                    date = LocalDate.now().toString(),
                    durationMinutes = durationMinutes,
                    energyRating = energy,
                    distractionCount = distractions,
                    focusScore = focusScore,
                    brainDump = brainDump,
                    tags = tags,
                    focusedMinutes = focusedMins,
                    distractedMinutes = distractedMins,
                    distractionReasons = reasons
                )
            )
            _rewardEvent.value = RewardManager.onPomodoroCompleted(getApplication())
        }
        _distractionCount.value = 0
        _focusedSeconds.value = 0
        _distractedSeconds.value = 0
        distractionEvents.clear()
    }

    // ── Internal ────────────────────────────────────────────────────────────

    private fun onPhaseComplete() {
        when (_phase.value) {
            TimerPhase.WORK -> {
                val cycles = (_cyclesCompleted.value ?: 0) + 1
                _cyclesCompleted.value = cycles
                _workPhaseCompleted.value = true
                if (cycles % 4 == 0) {
                    _phase.value = TimerPhase.LONG_BREAK
                    _timeRemaining.value = _longBreakSeconds
                } else {
                    _phase.value = TimerPhase.SHORT_BREAK
                    _timeRemaining.value = _shortBreakSeconds
                }
            }
            else -> {
                // Break finished — reset to a fresh work session and clear saved state
                _phase.value = TimerPhase.WORK
                _timeRemaining.value = _workSeconds
                clearSavedTimerState()
            }
        }
        _state.value = TimerState.IDLE
    }

    override fun onCleared() {
        super.onCleared()
        val s = _state.value
        if (s == TimerState.RUNNING || s == TimerState.PAUSED || s == TimerState.DISTRACTED) {
            saveTimerState()
        }
    }

    private fun saveTimerState() {
        prefs.edit()
            .putString(KEY_SAVED_PHASE, _phase.value?.name)
            .putString(KEY_SAVED_STATE, _state.value?.name)
            .putInt(KEY_SAVED_TIME, _timeRemaining.value ?: 0)
            .putInt(KEY_SAVED_CYCLES, _cyclesCompleted.value ?: 0)
            .putInt(KEY_SAVED_ENERGY, _energyRating.value ?: 3)
            .putInt(KEY_SAVED_DISTRACTIONS, _distractionCount.value ?: 0)
            .putInt(KEY_SAVED_SESSION_START, sessionStartSeconds)
            .putInt(KEY_SAVED_FOCUSED_SECS, _focusedSeconds.value ?: 0)
            .putInt(KEY_SAVED_DISTRACTED_SECS, _distractedSeconds.value ?: 0)
            .putString(KEY_SAVED_DISTRACTION_REASONS, distractionEvents.joinToString("|") { it.reason })
            .apply()
    }

    private fun clearSavedTimerState() {
        prefs.edit()
            .remove(KEY_SAVED_PHASE)
            .remove(KEY_SAVED_STATE)
            .remove(KEY_SAVED_TIME)
            .remove(KEY_SAVED_CYCLES)
            .remove(KEY_SAVED_ENERGY)
            .remove(KEY_SAVED_DISTRACTIONS)
            .remove(KEY_SAVED_SESSION_START)
            .remove(KEY_SAVED_FOCUSED_SECS)
            .remove(KEY_SAVED_DISTRACTED_SECS)
            .remove(KEY_SAVED_DISTRACTION_REASONS)
            .apply()
    }

    private fun restoreTimerState() {
        val savedTime = prefs.getInt(KEY_SAVED_TIME, -1)
        if (savedTime < 0) return
        val phaseName = prefs.getString(KEY_SAVED_PHASE, null) ?: return
        val stateName = prefs.getString(KEY_SAVED_STATE, null) ?: return
        val savedState = try { TimerState.valueOf(stateName) } catch (_: Exception) { return }
        if (savedState == TimerState.IDLE) return
        val phase = try { TimerPhase.valueOf(phaseName) } catch (_: Exception) { return }

        _phase.value = phase
        _timeRemaining.value = savedTime
        // Restore DISTRACTED as PAUSED — distractionStartMs is stale after process death
        _state.value = if (savedState == TimerState.DISTRACTED) TimerState.PAUSED else savedState
        _cyclesCompleted.value = prefs.getInt(KEY_SAVED_CYCLES, 0)
        _energyRating.value = prefs.getInt(KEY_SAVED_ENERGY, 3)
        _distractionCount.value = prefs.getInt(KEY_SAVED_DISTRACTIONS, 0)
        sessionStartSeconds = prefs.getInt(KEY_SAVED_SESSION_START, savedTime)
        _focusedSeconds.value = prefs.getInt(KEY_SAVED_FOCUSED_SECS, 0)
        _distractedSeconds.value = prefs.getInt(KEY_SAVED_DISTRACTED_SECS, 0)
        val savedReasons = prefs.getString(KEY_SAVED_DISTRACTION_REASONS, "") ?: ""
        if (savedReasons.isNotBlank()) {
            savedReasons.split("|").filter { it.isNotBlank() }.forEach { reason ->
                distractionEvents.add(DistractionEvent(reason = reason, timestampMs = 0L))
            }
        }
    }
}
