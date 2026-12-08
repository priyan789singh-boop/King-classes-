package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AcademySettings
import com.example.data.model.Course
import com.example.data.model.CourseConfig
import com.example.data.model.CourseEnrollment
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.data.model.KingClassesCatalog
import com.example.data.model.LectureNote
import com.example.data.model.PaymentTransaction
import com.example.data.model.StudySession
import com.example.data.model.TeacherApplication
import com.example.data.model.TestAttempt
import com.example.data.model.UserProfile
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppPreferencesManager
import com.example.data.preferences.AppUserSettings
import com.example.data.preferences.ThemeMode
import com.example.data.repository.KingClassesRepository
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: KingClassesRepository?,
    private val prefsManager: AppPreferencesManager,
    val currentUserId: String,
    val isGuest: Boolean = false
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val userSettings: StateFlow<AppUserSettings> = prefsManager.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppUserSettings())

    // --- Local Guest State (used ONLY when isGuest == true; zero Firestore calls) ---
    private val guestProfile = MutableStateFlow(
        UserProfile(
            id = "guest_local",
            userId = "guest_local",
            displayName = "Guest Scholar",
            email = "",
            dailyGoalMinutes = 60L,
            reminderHour = 20L,
            reminderMinute = 0L,
            reminderEnabled = true,
            totalStudyMinutes = 0L,
            currentStreakDays = 0L,
            completedTestsCount = 0L,
            unlockedBadges = emptyList(),
            premiumMember = false
        )
    )
    private val guestSessions = MutableStateFlow<List<StudySession>>(emptyList())
    private val guestNotes = MutableStateFlow<List<LectureNote>>(emptyList())
    private val guestEnrollments = MutableStateFlow<List<CourseEnrollment>>(emptyList())
    private val guestTransactions = MutableStateFlow<List<PaymentTransaction>>(emptyList())
    private val guestTestAttempts = MutableStateFlow<List<TestAttempt>>(emptyList())
    val isCloudOwner: Boolean = !isGuest && repository?.isCurrentUserOwner() == true
    val canEditOwnerStudio: Boolean = isGuest || isCloudOwner

    private val guestAcademySettings = MutableStateFlow(AcademySettings())
    private val guestCourseOverrides = MutableStateFlow<List<CourseConfig>>(emptyList())
    private val guestTeacherApplication = MutableStateFlow<TeacherApplication?>(null)
    private val guestAllTeacherApplications = MutableStateFlow<List<TeacherApplication>>(emptyList())

    private val guestForumPosts = MutableStateFlow(
        listOf(
            ForumPost(
                id = "sample_mentor_1",
                authorId = "mentor_aarav",
                authorName = "Aarav Sharma",
                category = "MENTOR_QA",
                courseTag = "Android",
                title = "Best way to structure StateFlow with Compose?",
                body = "Use SharingStarted.WhileSubscribed(5000L) in your ViewModel and collectAsStateWithLifecycle() in your screens.",
                replyCount = 1L,
                upvoteCount = 4L,
                upvotedBy = emptyList(),
                resolved = true,
                visibility = "PUBLIC",
                createdAt = Timestamp.now()
            )
        )
    )
    private val guestForumReplies = MutableStateFlow(
        mapOf(
            "sample_mentor_1" to listOf(
                ForumReply(
                    id = "sample_reply_1",
                    postId = "sample_mentor_1",
                    authorId = "mentor_aarav",
                    authorName = "Aarav Sharma",
                    mentorReply = true,
                    body = "Tip: Always rethrow pure CancellationException inside .catch {} before emitting UiState.Error.",
                    visibility = "PUBLIC",
                    createdAt = Timestamp.now()
                )
            )
        )
    )

    private fun <T> Flow<T>.toUiStateFlow(tagLabel: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error ($tagLabel)", root)
                emit(UiState.Error(root.message ?: "Failed to load $tagLabel"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val profileState: StateFlow<UiState<UserProfile?>> =
        if (isGuest || repository == null) {
            guestProfile.map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(guestProfile.value))
        } else {
            repository.observeProfile(currentUserId).toUiStateFlow("profile")
        }

    val sessionsState: StateFlow<UiState<List<StudySession>>> =
        if (isGuest || repository == null) {
            guestSessions.map<List<StudySession>, UiState<List<StudySession>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))
        } else {
            repository.observeStudySessions(currentUserId).toUiStateFlow("study sessions")
        }

    val notesState: StateFlow<UiState<List<LectureNote>>> =
        if (isGuest || repository == null) {
            guestNotes.map<List<LectureNote>, UiState<List<LectureNote>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))
        } else {
            repository.observeLectureNotes(currentUserId).toUiStateFlow("lecture notes")
        }

    val enrollmentsState: StateFlow<UiState<List<CourseEnrollment>>> =
        if (isGuest || repository == null) {
            guestEnrollments.map<List<CourseEnrollment>, UiState<List<CourseEnrollment>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))
        } else {
            repository.observeEnrollments(currentUserId).toUiStateFlow("enrollments")
        }

    val transactionsState: StateFlow<UiState<List<PaymentTransaction>>> =
        if (isGuest || repository == null) {
            guestTransactions.map<List<PaymentTransaction>, UiState<List<PaymentTransaction>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))
        } else {
            repository.observeTransactions(currentUserId).toUiStateFlow("transactions")
        }

    val testAttemptsState: StateFlow<UiState<List<TestAttempt>>> =
        if (isGuest || repository == null) {
            guestTestAttempts.map<List<TestAttempt>, UiState<List<TestAttempt>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))
        } else {
            repository.observeTestAttempts(currentUserId).toUiStateFlow("test attempts")
        }

    val forumPostsState: StateFlow<UiState<List<ForumPost>>> =
        if (isGuest || repository == null) {
            guestForumPosts.map<List<ForumPost>, UiState<List<ForumPost>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(guestForumPosts.value))
        } else {
            repository.observeForumPosts(currentUserId).toUiStateFlow("forum posts")
        }

    private val _selectedPostId = MutableStateFlow<String?>(null)
    val selectedPostId: StateFlow<String?> = _selectedPostId.asStateFlow()

    val selectedPostRepliesState: StateFlow<UiState<List<ForumReply>>> =
        _selectedPostId.flatMapLatest { postId ->
            if (postId.isNullOrBlank()) {
                flowOf(emptyList())
            } else if (isGuest || repository == null) {
                guestForumReplies.map { it[postId].orEmpty() }
            } else {
                repository.observeForumReplies(currentUserId, postId)
            }
        }.toUiStateFlow("forum replies")

    val academySettingsState: StateFlow<AcademySettings> =
        if (isGuest || repository == null) {
            guestAcademySettings.asStateFlow()
        } else {
            repository.observeAcademySettings(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Academy settings stream error", error)
                    emit(AcademySettings())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AcademySettings())
        }

    val coursesState: StateFlow<List<Course>> =
        if (isGuest || repository == null) {
            guestCourseOverrides
                .map { KingClassesCatalog.mergeCatalogCourses(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), KingClassesCatalog.courses)
        } else {
            repository.observeCoursesCatalog(currentUserId)
                .map { KingClassesCatalog.mergeCatalogCourses(it) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Courses catalog stream error", error)
                    emit(KingClassesCatalog.courses)
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), KingClassesCatalog.courses)
        }

    val myTeacherApplicationState: StateFlow<UiState<TeacherApplication?>> =
        if (isGuest || repository == null) {
            guestTeacherApplication.map<TeacherApplication?, UiState<TeacherApplication?>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(null))
        } else {
            repository.observeMyTeacherApplication(currentUserId).toUiStateFlow("teacher application")
        }

    val allTeacherApplicationsState: StateFlow<UiState<List<TeacherApplication>>> =
        if (isGuest || repository == null) {
            guestAllTeacherApplications.map<List<TeacherApplication>, UiState<List<TeacherApplication>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))
        } else {
            repository.observeAllTeacherApplicationsForOwner(currentUserId).toUiStateFlow("teacher requests")
        }

    // Focus Study Timer state
    private val _timerSeconds = MutableStateFlow(0L)
    val timerSeconds: StateFlow<Long> = _timerSeconds.asStateFlow()

    private val _isTimerRunning = MutableStateFlow(false)
    val isTimerRunning: StateFlow<Boolean> = _isTimerRunning.asStateFlow()

    private val _timerCourse = MutableStateFlow(KingClassesCatalog.courses.first())
    val timerCourse: StateFlow<Course> = _timerCourse.asStateFlow()

    private var timerJob: Job? = null

    init {
        if (!isGuest && repository != null) {
            viewModelScope.launch {
                val user = Firebase.auth.currentUser
                if (user != null && user.uid == currentUserId) {
                    repository.ensureUserProfile(user)
                }
            }
        }
    }

    private fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun selectTimerCourse(course: Course) {
        _timerCourse.value = course
    }

    fun toggleTimer() {
        if (_isTimerRunning.value) {
            pauseTimer()
        } else {
            _isTimerRunning.value = true
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _timerSeconds.value += 1L
                }
            }
        }
    }

    fun pauseTimer() {
        _isTimerRunning.value = false
        timerJob?.cancel()
        timerJob = null
    }

    fun resetTimer() {
        pauseTimer()
        _timerSeconds.value = 0L
    }

    fun saveTimerSession(topic: String) {
        val elapsedMins = (_timerSeconds.value / 60L).coerceAtLeast(1L)
        val course = _timerCourse.value
        resetTimer()
        logStudySession(
            courseId = course.id,
            courseTitle = course.title,
            topic = topic.ifBlank { "Focus Session" },
            durationMinutes = elapsedMins,
            sessionType = "FOCUS"
        )
    }

    fun logStudySession(
        courseId: String,
        courseTitle: String,
        topic: String,
        durationMinutes: Long,
        sessionType: String = "MANUAL"
    ) {
        if (isGuest || repository == null) {
            val safeDuration = durationMinutes.coerceIn(1L, 720L)
            val newSession = StudySession(
                id = "gs_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                courseId = courseId,
                courseTitle = courseTitle,
                topic = topic.ifBlank { "Focused Revision" },
                durationMinutes = safeDuration,
                dateKey = todayDateKey(),
                sessionType = sessionType,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            guestSessions.value = listOf(newSession) + guestSessions.value
            val p = guestProfile.value
            val newTotal = p.totalStudyMinutes + safeDuration
            val newStreak = if (p.currentStreakDays == 0L) 1L else p.currentStreakDays
            val badges = p.unlockedBadges.toMutableList()
            if (!badges.contains("first_spark")) badges.add("first_spark")
            if (newTotal >= 300L && !badges.contains("hours_5")) badges.add("hours_5")
            guestProfile.value = p.copy(
                totalStudyMinutes = newTotal,
                currentStreakDays = newStreak,
                unlockedBadges = badges.distinct()
            )
            _messages.tryEmit("Logged $safeDuration min study session (Guest)")
            return
        }

        viewModelScope.launch {
            repository.logStudySession(courseId, courseTitle, topic, durationMinutes, sessionType)
                .onSuccess { _messages.tryEmit("Logged $durationMinutes min study session") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Could not log session") }
        }
    }

    fun enrollFreeCourse(course: Course) {
        if (isGuest || repository == null) {
            if (guestEnrollments.value.none { it.courseId == course.id }) {
                val enroll = CourseEnrollment(
                    id = course.id,
                    userId = currentUserId,
                    courseId = course.id,
                    courseTitle = course.title,
                    accessTier = "FREE",
                    paymentMethod = "FREE",
                    transactionRef = "FREE_${UUID.randomUUID().toString().take(8).uppercase()}",
                    amountPaidInr = 0L,
                    progressPercent = 0L,
                    completedLessonIds = emptyList(),
                    offlineDownloaded = false,
                    createdAt = Timestamp.now()
                )
                guestEnrollments.value = guestEnrollments.value + enroll
                saveNote(course.id, course.title, course.starterNoteTitle, course.starterNoteBody, true, true)
            }
            _messages.tryEmit("Enrolled in ${course.title}")
            return
        }

        viewModelScope.launch {
            repository.enrollFreeCourse(course)
                .onSuccess { _messages.tryEmit("Enrolled in ${course.title}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Enrollment failed") }
        }
    }

    suspend fun processPaidEnrollment(
        course: Course,
        method: String,
        maskedInstrument: String
    ): Result<String> {
        if (isGuest || repository == null) {
            val txRef = "KC-${method}-${UUID.randomUUID().toString().take(8).uppercase()}"
            val tx = PaymentTransaction(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                courseId = course.id,
                courseTitle = course.title,
                amountInr = course.priceInr.toLong(),
                method = method,
                maskedInstrument = maskedInstrument,
                status = "SUCCESS",
                referenceCode = txRef,
                createdAt = Timestamp.now()
            )
            guestTransactions.value = listOf(tx) + guestTransactions.value
            if (guestEnrollments.value.none { it.courseId == course.id }) {
                val enroll = CourseEnrollment(
                    id = course.id,
                    userId = currentUserId,
                    courseId = course.id,
                    courseTitle = course.title,
                    accessTier = "PAID",
                    paymentMethod = method,
                    transactionRef = txRef,
                    amountPaidInr = course.priceInr.toLong(),
                    progressPercent = 0L,
                    completedLessonIds = emptyList(),
                    offlineDownloaded = true,
                    createdAt = Timestamp.now()
                )
                guestEnrollments.value = guestEnrollments.value + enroll
                saveNote(course.id, course.title, course.starterNoteTitle, course.starterNoteBody, true, true)
            }
            val p = guestProfile.value
            val badges = (p.unlockedBadges + "premium_scholar").distinct()
            guestProfile.value = p.copy(premiumMember = true, unlockedBadges = badges)
            prefsManager.setCourseOffline(course.id, true)
            _messages.tryEmit("Unlocked ${course.title} ($txRef)")
            return Result.success(txRef)
        }

        val result = repository.processPaidEnrollment(course, method, maskedInstrument)
        result.onSuccess { ref ->
            prefsManager.setCourseOffline(course.id, true)
            _messages.tryEmit("Unlocked ${course.title} ($ref)")
        }.onFailure {
            _messages.tryEmit(it.localizedMessage ?: "Payment failed")
        }
        return result
    }

    fun toggleCourseOffline(courseId: String, currentDownloaded: Boolean) {
        val next = !currentDownloaded
        if (isGuest || repository == null) {
            viewModelScope.launch { prefsManager.setCourseOffline(courseId, next) }
            guestEnrollments.value = guestEnrollments.value.map {
                if (it.courseId == courseId) it.copy(offlineDownloaded = next) else it
            }
            _messages.tryEmit(if (next) "Saved for offline access" else "Removed from offline cache")
            return
        }

        viewModelScope.launch {
            prefsManager.setCourseOffline(courseId, next)
            repository.toggleCourseOffline(courseId, next)
                .onSuccess {
                    _messages.tryEmit(if (next) "Saved for offline access" else "Removed from offline cache")
                }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Offline toggle failed") }
        }
    }

    fun toggleLessonCompletion(course: Course, lessonId: String) {
        if (isGuest || repository == null) {
            var added = false
            guestEnrollments.value = guestEnrollments.value.map { enroll ->
                if (enroll.courseId == course.id) {
                    val list = enroll.completedLessonIds.toMutableList()
                    if (list.contains(lessonId)) {
                        list.remove(lessonId)
                    } else {
                        list.add(lessonId)
                        added = true
                    }
                    val progress = ((list.size * 100L) / course.lessons.size.coerceAtLeast(1)).coerceIn(0L, 100L)
                    enroll.copy(completedLessonIds = list, progressPercent = progress)
                } else enroll
            }
            if (added) {
                val lesson = course.lessons.firstOrNull { it.id == lessonId }
                if (lesson != null) {
                    logStudySession(course.id, course.title, lesson.title, lesson.durationMin.toLong(), "VIDEO_LESSON")
                }
            }
            return
        }

        viewModelScope.launch {
            repository.toggleLessonCompletion(course, lessonId)
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Could not update lesson") }
        }
    }

    fun saveNote(
        courseId: String,
        courseTitle: String,
        title: String,
        content: String,
        offlineSaved: Boolean,
        bookmarked: Boolean
    ) {
        if (isGuest || repository == null) {
            val note = LectureNote(
                id = "gn_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                courseId = courseId,
                courseTitle = courseTitle,
                title = title,
                content = content,
                offlineSaved = offlineSaved,
                bookmarked = bookmarked,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            guestNotes.value = listOf(note) + guestNotes.value
            if (guestNotes.value.size >= 2) {
                val p = guestProfile.value
                guestProfile.value = p.copy(unlockedBadges = (p.unlockedBadges + "note_taker").distinct())
            }
            _messages.tryEmit("Lecture note saved (Guest)")
            return
        }

        viewModelScope.launch {
            repository.saveLectureNote(courseId, courseTitle, title, content, offlineSaved, bookmarked)
                .onSuccess { _messages.tryEmit("Lecture note saved") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save note") }
        }
    }

    fun updateNote(
        noteId: String,
        title: String,
        content: String,
        offlineSaved: Boolean,
        bookmarked: Boolean
    ) {
        if (isGuest || repository == null) {
            guestNotes.value = guestNotes.value.map {
                if (it.id == noteId) it.copy(title = title, content = content, offlineSaved = offlineSaved, bookmarked = bookmarked) else it
            }
            _messages.tryEmit("Note updated")
            return
        }

        viewModelScope.launch {
            repository.updateLectureNote(noteId, title, content, offlineSaved, bookmarked)
                .onSuccess { _messages.tryEmit("Note updated") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update note") }
        }
    }

    fun deleteNote(noteId: String) {
        if (isGuest || repository == null) {
            guestNotes.value = guestNotes.value.filterNot { it.id == noteId }
            _messages.tryEmit("Note deleted")
            return
        }

        viewModelScope.launch {
            repository.deleteLectureNote(noteId)
                .onSuccess { _messages.tryEmit("Note deleted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete note") }
        }
    }

    fun submitTestAttempt(
        course: Course,
        scorePercent: Long,
        durationSeconds: Long,
        videoRecorded: Boolean,
        localVideoPath: String
    ) {
        if (isGuest || repository == null) {
            val attempt = TestAttempt(
                id = "gt_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                courseId = course.id,
                courseTitle = course.title,
                testTitle = course.liveTestTitle,
                scorePercent = scorePercent,
                durationSeconds = durationSeconds,
                videoRecorded = videoRecorded,
                localVideoPath = localVideoPath,
                createdAt = Timestamp.now()
            )
            guestTestAttempts.value = listOf(attempt) + guestTestAttempts.value
            val p = guestProfile.value
            val badges = if (videoRecorded) (p.unlockedBadges + "video_ace").distinct() else p.unlockedBadges
            guestProfile.value = p.copy(completedTestsCount = p.completedTestsCount + 1L, unlockedBadges = badges)
            logStudySession(course.id, course.title, course.liveTestTitle, (durationSeconds / 60L).coerceAtLeast(5L), "LIVE_TEST")
            _messages.tryEmit("Live test saved ($scorePercent%)")
            return
        }

        viewModelScope.launch {
            repository.submitTestAttempt(
                courseId = course.id,
                courseTitle = course.title,
                testTitle = course.liveTestTitle,
                scorePercent = scorePercent,
                durationSeconds = durationSeconds,
                videoRecorded = videoRecorded,
                localVideoPath = localVideoPath
            ).onSuccess {
                _messages.tryEmit("Live test saved ($scorePercent%)")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to save test attempt")
            }
        }
    }

    fun openForumPost(postId: String?) {
        _selectedPostId.value = postId
    }

    fun createForumPost(
        authorName: String,
        category: String,
        courseTag: String,
        title: String,
        body: String
    ) {
        if (isGuest || repository == null) {
            _messages.tryEmit("Sign in with Google to publish posts to the community forum")
            return
        }

        viewModelScope.launch {
            repository.createForumPost(authorName, category, courseTag, title, body)
                .onSuccess { _messages.tryEmit("Discussion posted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to post discussion") }
        }
    }

    fun addForumReply(
        postId: String,
        authorName: String,
        mentorReply: Boolean,
        body: String
    ) {
        if (isGuest || repository == null) {
            _messages.tryEmit("Sign in with Google to post replies in the community forum")
            return
        }

        viewModelScope.launch {
            repository.addForumReply(postId, authorName, mentorReply, body)
                .onSuccess { _messages.tryEmit("Reply posted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to post reply") }
        }
    }

    fun togglePostUpvote(post: ForumPost) {
        if (isGuest || repository == null) {
            _messages.tryEmit("Sign in with Google to upvote discussions")
            return
        }

        viewModelScope.launch {
            repository.togglePostUpvote(post)
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Upvote failed") }
        }
    }

    fun updateReminderAndGoal(
        goalMinutes: Long,
        hour: Int,
        minute: Int,
        enabled: Boolean
    ) {
        if (isGuest || repository == null) {
            guestProfile.value = guestProfile.value.copy(
                dailyGoalMinutes = goalMinutes,
                reminderHour = hour.toLong(),
                reminderMinute = minute.toLong(),
                reminderEnabled = enabled
            )
            _messages.tryEmit("Study goal & reminder saved (Guest)")
            return
        }

        viewModelScope.launch {
            repository.updateReminderAndGoal(goalMinutes, hour, minute, enabled)
                .onSuccess { _messages.tryEmit("Study goal & reminder saved") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Update failed") }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsManager.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsManager.setLanguage(language) }
    }

    fun saveAcademySettings(
        instituteName: String,
        primaryAddress: String,
        city: String,
        landmark: String,
        timings: String,
        supportPhone: String,
        supportEmail: String
    ) {
        if (isGuest || repository == null) {
            guestAcademySettings.value = AcademySettings(
                id = "main",
                instituteName = instituteName.trim().ifBlank { "King Classes" },
                primaryAddress = primaryAddress.trim(),
                city = city.trim(),
                landmark = landmark.trim(),
                timings = timings.trim(),
                supportPhone = supportPhone.trim(),
                supportEmail = supportEmail.trim(),
                updatedBy = currentUserId,
                updatedAt = Timestamp.now()
            )
            _messages.tryEmit("Center & course address updated (Local)")
            return
        }

        viewModelScope.launch {
            repository.saveAcademySettings(
                instituteName, primaryAddress, city, landmark, timings, supportPhone, supportEmail
            ).onSuccess {
                _messages.tryEmit("Institute & center address updated")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to update address")
            }
        }
    }

    fun saveCourseConfig(
        courseId: String,
        title: String,
        mentorName: String,
        category: String,
        priceInr: Long,
        totalHours: Long,
        courseAddress: String,
        scheduleLabel: String,
        description: String,
        liveTestTitle: String,
        liveVideoPrompt: String
    ) {
        if (isGuest || repository == null) {
            val sanitizedId = courseId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "course_${UUID.randomUUID().toString().take(8)}" }
            val newCfg = CourseConfig(
                id = sanitizedId,
                courseId = sanitizedId,
                title = title.trim(),
                mentorName = mentorName.trim(),
                category = category.trim(),
                priceInr = priceInr.coerceAtLeast(0L),
                totalHours = totalHours.coerceAtLeast(1L),
                courseAddress = courseAddress.trim(),
                scheduleLabel = scheduleLabel.trim(),
                description = description.trim(),
                liveTestTitle = liveTestTitle.trim().ifBlank { "Live Oral Assessment" },
                liveVideoPrompt = liveVideoPrompt.trim().ifBlank { "Record a 60-second explanation." },
                updatedBy = currentUserId,
                visibility = "PUBLIC",
                updatedAt = Timestamp.now()
            )
            guestCourseOverrides.value = guestCourseOverrides.value
                .filterNot { it.courseId == sanitizedId } + newCfg
            _messages.tryEmit("Course & address saved (Local)")
            return
        }

        viewModelScope.launch {
            repository.saveCourseConfig(
                courseId, title, mentorName, category, priceInr, totalHours,
                courseAddress, scheduleLabel, description, liveTestTitle, liveVideoPrompt
            ).onSuccess {
                _messages.tryEmit("Course & address updated")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to save course")
            }
        }
    }

    fun submitTeacherApplication(
        fullName: String,
        phone: String,
        subjectExpertise: String,
        qualification: String,
        experienceYears: Long,
        preferredCenterAddress: String,
        teachingMode: String,
        bio: String
    ) {
        if (isGuest || repository == null) {
            val app = TeacherApplication(
                id = currentUserId,
                userId = currentUserId,
                fullName = fullName.trim(),
                email = "",
                phone = phone.trim(),
                subjectExpertise = subjectExpertise.trim(),
                qualification = qualification.trim(),
                experienceYears = experienceYears.coerceIn(0L, 60L),
                preferredCenterAddress = preferredCenterAddress.trim(),
                teachingMode = teachingMode,
                bio = bio.trim(),
                status = "PENDING",
                reviewerNote = "",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            guestTeacherApplication.value = app
            guestAllTeacherApplications.value = listOf(app) + guestAllTeacherApplications.value.filterNot { it.userId == currentUserId }
            _messages.tryEmit("Teacher application saved locally (Sign in with Google to submit to cloud)")
            return
        }

        viewModelScope.launch {
            repository.submitTeacherApplication(
                fullName, phone, subjectExpertise, qualification,
                experienceYears, preferredCenterAddress, teachingMode, bio
            ).onSuccess {
                _messages.tryEmit("Teacher application submitted to King Classes")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Could not submit application")
            }
        }
    }

    fun reviewTeacherApplication(applicantId: String, approved: Boolean, reviewerNote: String) {
        if (isGuest || repository == null) {
            val nextStatus = if (approved) "APPROVED" else "REJECTED"
            guestAllTeacherApplications.value = guestAllTeacherApplications.value.map {
                if (it.userId == applicantId || it.id == applicantId) {
                    it.copy(status = nextStatus, reviewerNote = reviewerNote)
                } else it
            }
            if (guestTeacherApplication.value?.userId == applicantId) {
                guestTeacherApplication.value = guestTeacherApplication.value?.copy(
                    status = nextStatus,
                    reviewerNote = reviewerNote
                )
            }
            _messages.tryEmit("Application $nextStatus (Local)")
            return
        }

        viewModelScope.launch {
            repository.reviewTeacherApplication(applicantId, approved, reviewerNote)
                .onSuccess { _messages.tryEmit(if (approved) "Teacher approved" else "Application updated") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Review failed") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
