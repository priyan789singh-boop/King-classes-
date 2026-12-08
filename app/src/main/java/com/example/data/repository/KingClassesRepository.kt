package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AcademySettings
import com.example.data.model.Course
import com.example.data.model.CourseConfig
import com.example.data.model.CourseEnrollment
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.data.model.LectureNote
import com.example.data.model.PaymentTransaction
import com.example.data.model.StudySession
import com.example.data.model.TeacherApplication
import com.example.data.model.TestAttempt
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class KingClassesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun currentDateKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun <T> Flow<T>.handleStreamErrors(operation: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, operation, path)
            }
            throw error
        }

    // --- User Profile & Reminders ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleStreamErrors(OperationType.GET, path, userId)
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName ?: "King Scholar").trim().ifBlank { "King Scholar" }.take(60)
                val safeEmail = (user.email ?: "").trim().take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "dailyGoalMinutes" to 60L,
                    "reminderHour" to 20L,
                    "reminderMinute" to 0L,
                    "reminderEnabled" to true,
                    "totalStudyMinutes" to 0L,
                    "currentStreakDays" to 0L,
                    "completedTestsCount" to 0L,
                    "unlockedBadges" to emptyList<String>(),
                    "premiumMember" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReminderAndGoal(
        dailyGoalMinutes: Long,
        reminderHour: Int,
        reminderMinute: Int,
        reminderEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val safeGoal = dailyGoalMinutes.coerceIn(10L, 720L)
            val safeHour = reminderHour.coerceIn(0, 23).toLong()
            val safeMinute = reminderMinute.coerceIn(0, 59).toLong()
            db.collection("users").document(uid).update(
                mapOf(
                    "dailyGoalMinutes" to safeGoal,
                    "reminderHour" to safeHour,
                    "reminderMinute" to safeMinute,
                    "reminderEnabled" to reminderEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun awardBadgesIfNeeded(uid: String, candidateBadges: List<String>) {
        if (candidateBadges.isEmpty()) return
        val userRef = db.collection("users").document(uid)
        val snap = userRef.get().await()
        if (!snap.exists()) return
        val existingProfile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return
        val merged = (existingProfile.unlockedBadges + candidateBadges).distinct().take(20)
        if (merged.size > existingProfile.unlockedBadges.size) {
            userRef.update(
                mapOf(
                    "unlockedBadges" to merged,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- Study Sessions ---

    fun observeStudySessions(userId: String): Flow<List<StudySession>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/study_sessions"
        emitAll(
            db.collection("users").document(userId).collection("study_sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(StudySession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun logStudySession(
        courseId: String,
        courseTitle: String,
        topic: String,
        durationMinutes: Long,
        sessionType: String
    ): Result<Unit> {
        var path = "users/unauthenticated/study_sessions"
        return try {
            val uid = requireUserId()
            val validType = if (sessionType in listOf("FOCUS", "VIDEO_LESSON", "LIVE_TEST", "MANUAL")) sessionType else "MANUAL"
            val safeCourseId = courseId.trim().ifBlank { "general" }.take(128)
            val safeCourseTitle = courseTitle.trim().ifBlank { "General Study" }.take(100)
            val safeTopic = topic.trim().ifBlank { "Focused Revision" }.take(120)
            val safeDuration = durationMinutes.coerceIn(1L, 720L)

            val docRef = db.collection("users").document(uid).collection("study_sessions").document()
            path = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "courseId" to safeCourseId,
                "courseTitle" to safeCourseTitle,
                "topic" to safeTopic,
                "durationMinutes" to safeDuration,
                "dateKey" to currentDateKey(),
                "sessionType" to validType,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val profile = userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (profile != null) {
                val newTotal = (profile.totalStudyMinutes + safeDuration).coerceAtMost(1_000_000L)
                val newStreak = if (profile.currentStreakDays == 0L) 1L else profile.currentStreakDays
                val badges = profile.unlockedBadges.toMutableList()
                if (!badges.contains("first_spark")) badges.add("first_spark")
                if (newTotal >= 300L && !badges.contains("hours_5")) badges.add("hours_5")
                if (newStreak >= 3L && !badges.contains("streak_3")) badges.add("streak_3")
                userRef.update(
                    mapOf(
                        "totalStudyMinutes" to newTotal,
                        "currentStreakDays" to newStreak,
                        "unlockedBadges" to badges.distinct().take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Lecture Notes ---

    fun observeLectureNotes(userId: String): Flow<List<LectureNote>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/lecture_notes"
        emitAll(
            db.collection("users").document(userId).collection("lecture_notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(LectureNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun saveLectureNote(
        courseId: String,
        courseTitle: String,
        title: String,
        content: String,
        offlineSaved: Boolean,
        bookmarked: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated/lecture_notes"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().ifBlank { "Study Note" }.take(120)
            val safeContent = content.trim().ifBlank { "Key points" }.take(5000)
            val safeCourseId = courseId.trim().ifBlank { "general" }.take(128)
            val safeCourseTitle = courseTitle.trim().ifBlank { "King Classes" }.take(100)

            val docRef = db.collection("users").document(uid).collection("lecture_notes").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "courseId" to safeCourseId,
                    "courseTitle" to safeCourseTitle,
                    "title" to safeTitle,
                    "content" to safeContent,
                    "offlineSaved" to offlineSaved,
                    "bookmarked" to bookmarked,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val notesCount = db.collection("users").document(uid).collection("lecture_notes").get().await().size()
            if (notesCount >= 2) {
                awardBadgesIfNeeded(uid, listOf("note_taker"))
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLectureNote(
        noteId: String,
        title: String,
        content: String,
        offlineSaved: Boolean,
        bookmarked: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated/lecture_notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("lecture_notes").document(noteId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to title.trim().ifBlank { "Study Note" }.take(120),
                    "content" to content.trim().ifBlank { "Key points" }.take(5000),
                    "offlineSaved" to offlineSaved,
                    "bookmarked" to bookmarked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLectureNote(noteId: String): Result<Unit> {
        var path = "users/unauthenticated/lecture_notes/$noteId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("lecture_notes").document(noteId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Course Enrollments & Payments (UPI & Card) ---

    fun observeEnrollments(userId: String): Flow<List<CourseEnrollment>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/enrollments"
        emitAll(
            db.collection("users").document(userId).collection("enrollments")
                .snapshots()
                .map { it.toObjects(CourseEnrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeTransactions(userId: String): Flow<List<PaymentTransaction>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/payment_transactions"
        emitAll(
            db.collection("users").document(userId).collection("payment_transactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun enrollFreeCourse(course: Course): Result<Unit> {
        var path = "users/unauthenticated/enrollments/${course.id}"
        return try {
            val uid = requireUserId()
            val enrollRef = db.collection("users").document(uid).collection("enrollments").document(course.id)
            path = enrollRef.path
            val existingSnap = enrollRef.get().await()
            if (!existingSnap.exists()) {
                enrollRef.set(
                    mapOf(
                        "userId" to uid,
                        "courseId" to course.id,
                        "courseTitle" to course.title.take(100),
                        "accessTier" to "FREE",
                        "paymentMethod" to "FREE",
                        "transactionRef" to "FREE_${UUID.randomUUID().toString().take(8).uppercase()}",
                        "amountPaidInr" to 0L,
                        "progressPercent" to 0L,
                        "completedLessonIds" to emptyList<String>(),
                        "offlineDownloaded" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                // Seed starter lecture note for immediate offline study value
                saveLectureNote(
                    courseId = course.id,
                    courseTitle = course.title,
                    title = course.starterNoteTitle,
                    content = course.starterNoteBody,
                    offlineSaved = true,
                    bookmarked = true
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun processPaidEnrollment(
        course: Course,
        paymentMethod: String,
        maskedInstrument: String
    ): Result<String> {
        var path = "users/unauthenticated/enrollments/${course.id}"
        return try {
            val uid = requireUserId()
            val validMethod = if (paymentMethod == "UPI") "UPI" else "CARD"
            val txRefCode = "KC-${validMethod}-${UUID.randomUUID().toString().take(8).uppercase()}"
            val safeInstrument = maskedInstrument.trim().ifBlank { if (validMethod == "UPI") "student@upi" else "•••• 4242" }.take(64)
            val amount = course.priceInr.toLong().coerceIn(1L, 100_000L)

            val enrollRef = db.collection("users").document(uid).collection("enrollments").document(course.id)
            val txDocRef = db.collection("users").document(uid).collection("payment_transactions").document()
            val userRef = db.collection("users").document(uid)
            path = enrollRef.path

            val batch = db.batch()
            batch.set(
                txDocRef,
                mapOf(
                    "userId" to uid,
                    "courseId" to course.id,
                    "courseTitle" to course.title.take(100),
                    "amountInr" to amount,
                    "method" to validMethod,
                    "maskedInstrument" to safeInstrument,
                    "status" to "SUCCESS",
                    "referenceCode" to txRefCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val existingEnroll = enrollRef.get().await()
            if (!existingEnroll.exists()) {
                batch.set(
                    enrollRef,
                    mapOf(
                        "userId" to uid,
                        "courseId" to course.id,
                        "courseTitle" to course.title.take(100),
                        "accessTier" to "PAID",
                        "paymentMethod" to validMethod,
                        "transactionRef" to txRefCode,
                        "amountPaidInr" to amount,
                        "progressPercent" to 0L,
                        "completedLessonIds" to emptyList<String>(),
                        "offlineDownloaded" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.update(
                userRef,
                mapOf(
                    "premiumMember" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            awardBadgesIfNeeded(uid, listOf("premium_scholar"))
            saveLectureNote(
                courseId = course.id,
                courseTitle = course.title,
                title = course.starterNoteTitle,
                content = course.starterNoteBody,
                offlineSaved = true,
                bookmarked = true
            )

            Result.success(txRefCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCourseOffline(courseId: String, downloaded: Boolean): Result<Unit> {
        var path = "users/unauthenticated/enrollments/$courseId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("enrollments").document(courseId)
            path = ref.path
            ref.update(
                mapOf(
                    "offlineDownloaded" to downloaded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLessonCompletion(course: Course, lessonId: String): Result<Unit> {
        var path = "users/unauthenticated/enrollments/${course.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("enrollments").document(course.id)
            path = ref.path
            val snap = ref.get().await()
            val enrollment = snap.toObject(CourseEnrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Enroll in course first"))

            val updatedLessons = enrollment.completedLessonIds.toMutableList()
            val adding = if (updatedLessons.contains(lessonId)) {
                updatedLessons.remove(lessonId)
                false
            } else {
                updatedLessons.add(lessonId)
                true
            }
            val totalLessons = course.lessons.size.coerceAtLeast(1)
            val progress = ((updatedLessons.size * 100L) / totalLessons).coerceIn(0L, 100L)
            ref.update(
                mapOf(
                    "completedLessonIds" to updatedLessons.take(50),
                    "progressPercent" to progress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (adding) {
                val lesson = course.lessons.firstOrNull { it.id == lessonId }
                if (lesson != null) {
                    logStudySession(
                        courseId = course.id,
                        courseTitle = course.title,
                        topic = lesson.title,
                        durationMinutes = lesson.durationMin.toLong(),
                        sessionType = "VIDEO_LESSON"
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Live Video & Quiz Test Attempts ---

    fun observeTestAttempts(userId: String): Flow<List<TestAttempt>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/test_attempts"
        emitAll(
            db.collection("users").document(userId).collection("test_attempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(TestAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun submitTestAttempt(
        courseId: String,
        courseTitle: String,
        testTitle: String,
        scorePercent: Long,
        durationSeconds: Long,
        videoRecorded: Boolean,
        localVideoPath: String
    ): Result<Unit> {
        var path = "users/unauthenticated/test_attempts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("test_attempts").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "courseId" to courseId.take(128),
                    "courseTitle" to courseTitle.take(100),
                    "testTitle" to testTitle.take(120),
                    "scorePercent" to scorePercent.coerceIn(0L, 100L),
                    "durationSeconds" to durationSeconds.coerceIn(0L, 7200L),
                    "videoRecorded" to videoRecorded,
                    "localVideoPath" to localVideoPath.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (profile != null) {
                val badges = profile.unlockedBadges.toMutableList()
                if (videoRecorded && !badges.contains("video_ace")) badges.add("video_ace")
                userRef.update(
                    mapOf(
                        "completedTestsCount" to (profile.completedTestsCount + 1L),
                        "unlockedBadges" to badges.distinct().take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val mins = (durationSeconds / 60L).coerceAtLeast(5L)
            logStudySession(
                courseId = courseId,
                courseTitle = courseTitle,
                topic = testTitle,
                durationMinutes = mins,
                sessionType = "LIVE_TEST"
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Community Forum (Peer Discussion & Mentor Q&A) ---

    fun observeForumPosts(userId: String): Flow<List<ForumPost>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "forum_posts"
        emitAll(
            db.collection("forum_posts")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ForumPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeForumReplies(userId: String, postId: String): Flow<List<ForumReply>> = flow {
        if (userId.isBlank() || postId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "forum_posts/$postId/replies"
        emitAll(
            db.collection("forum_posts").document(postId).collection("replies")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ForumReply::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun createForumPost(
        authorName: String,
        category: String,
        courseTag: String,
        title: String,
        body: String
    ): Result<Unit> {
        var path = "forum_posts"
        return try {
            val uid = requireUserId()
            val safeCategory = if (category == "MENTOR_QA") "MENTOR_QA" else "PEER"
            val safeTitle = title.trim()
            val safeBody = body.trim()
            require(safeTitle.length >= 3) { "Title must be at least 3 characters" }
            require(safeBody.length >= 5) { "Body must be at least 5 characters" }

            val docRef = db.collection("forum_posts").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "King Scholar" }.take(60),
                    "category" to safeCategory,
                    "courseTag" to courseTag.trim().ifBlank { "General" }.take(60),
                    "title" to safeTitle.take(140),
                    "body" to safeBody.take(3000),
                    "replyCount" to 0L,
                    "upvoteCount" to 0L,
                    "upvotedBy" to emptyList<String>(),
                    "resolved" to false,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addForumReply(
        postId: String,
        authorName: String,
        mentorReply: Boolean,
        body: String
    ): Result<Unit> {
        var path = "forum_posts/$postId/replies"
        return try {
            val uid = requireUserId()
            val safeBody = body.trim()
            require(safeBody.isNotEmpty()) { "Reply cannot be empty" }

            val postRef = db.collection("forum_posts").document(postId)
            val replyRef = postRef.collection("replies").document()
            path = replyRef.path

            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "King Scholar" }.take(60),
                    "mentorReply" to mentorReply,
                    "body" to safeBody.take(2000),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "replyCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePostUpvote(post: ForumPost): Result<Unit> {
        val path = "forum_posts/${post.id}"
        return try {
            val uid = requireUserId()
            val upvoted = post.upvotedBy.toMutableList()
            if (upvoted.contains(uid)) {
                upvoted.remove(uid)
            } else {
                upvoted.add(uid)
            }
            val boundedList = upvoted.take(200)
            db.collection("forum_posts").document(post.id).update(
                mapOf(
                    "upvotedBy" to boundedList,
                    "upvoteCount" to boundedList.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Owner Course Catalog, Center Address & Teacher Onboarding ---

    fun isCurrentUserOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(OWNER_EMAIL, ignoreCase = true)
    }

    fun observeCoursesCatalog(userId: String): Flow<List<CourseConfig>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "courses"
        emitAll(
            db.collection("courses")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { it.toObjects(CourseConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeAcademySettings(userId: String): Flow<AcademySettings> = flow {
        if (userId.isBlank()) {
            emit(AcademySettings())
            return@flow
        }
        val path = "academy_settings/main"
        emitAll(
            db.collection("academy_settings").document("main")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) AcademySettings()
                    else snap.toObject(AcademySettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: AcademySettings()
                }
                .handleStreamErrors(OperationType.GET, path, userId)
        )
    }

    fun observeMyTeacherApplication(userId: String): Flow<TeacherApplication?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "teacher_applications/$userId"
        emitAll(
            db.collection("teacher_applications").document(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(TeacherApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleStreamErrors(OperationType.GET, path, userId)
        )
    }

    fun observeAllTeacherApplicationsForOwner(userId: String): Flow<List<TeacherApplication>> = flow {
        if (userId.isBlank() || !isCurrentUserOwner()) {
            emit(emptyList())
            return@flow
        }
        val path = "teacher_applications"
        emitAll(
            db.collection("teacher_applications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeacherApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun saveAcademySettings(
        instituteName: String,
        primaryAddress: String,
        city: String,
        landmark: String,
        timings: String,
        supportPhone: String,
        supportEmail: String
    ): Result<Unit> {
        val path = "academy_settings/main"
        return try {
            val uid = requireUserId()
            if (!isCurrentUserOwner()) {
                return Result.failure(IllegalStateException("Only verified institute owner can publish center address updates."))
            }
            val safeInstitute = instituteName.trim().ifBlank { "King Classes" }.take(80)
            val safeAddress = primaryAddress.trim()
            val safeCity = city.trim()
            val safeTimings = timings.trim()
            require(safeInstitute.length >= 2) { "Institute name must be at least 2 characters" }
            require(safeAddress.length >= 3) { "Center address must be at least 3 characters" }
            require(safeCity.length >= 2) { "City must be at least 2 characters" }
            require(safeTimings.length >= 2) { "Timings must be at least 2 characters" }

            val docRef = db.collection("academy_settings").document("main")
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "instituteName" to safeInstitute,
                        "primaryAddress" to safeAddress.take(240),
                        "city" to safeCity.take(80),
                        "landmark" to landmark.trim().take(120),
                        "timings" to safeTimings.take(100),
                        "supportPhone" to supportPhone.trim().take(30),
                        "supportEmail" to supportEmail.trim().take(120),
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "instituteName" to safeInstitute,
                        "primaryAddress" to safeAddress.take(240),
                        "city" to safeCity.take(80),
                        "landmark" to landmark.trim().take(120),
                        "timings" to safeTimings.take(100),
                        "supportPhone" to supportPhone.trim().take(30),
                        "supportEmail" to supportEmail.trim().take(120),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCourseConfig(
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
    ): Result<Unit> {
        var path = "courses/$courseId"
        return try {
            val uid = requireUserId()
            if (!isCurrentUserOwner()) {
                return Result.failure(IllegalStateException("Only verified institute owner can modify courses."))
            }
            val sanitizedId = courseId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "course_${UUID.randomUUID().toString().take(8)}" }
                .take(128)
            val safeTitle = title.trim()
            val safeMentor = mentorName.trim()
            val safeCategory = category.trim()
            val safeAddress = courseAddress.trim()
            val safeSchedule = scheduleLabel.trim()
            val safeDesc = description.trim()
            val safeTestTitle = liveTestTitle.trim().ifBlank { "Live Oral Assessment" }
            val safeVideoPrompt = liveVideoPrompt.trim().ifBlank { "Explain key takeaways from $safeTitle on camera." }

            require(safeTitle.length >= 3) { "Course title must be at least 3 characters" }
            require(safeMentor.length >= 2) { "Teacher name must be at least 2 characters" }
            require(safeCategory.length >= 2) { "Category must be at least 2 characters" }
            require(safeAddress.length >= 3) { "Course address must be at least 3 characters" }
            require(safeSchedule.length >= 2) { "Schedule must be at least 2 characters" }
            require(safeDesc.length >= 5) { "Description must be at least 5 characters" }

            val docRef = db.collection("courses").document(sanitizedId)
            path = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "courseId" to sanitizedId,
                        "title" to safeTitle.take(120),
                        "mentorName" to safeMentor.take(80),
                        "category" to safeCategory.take(60),
                        "priceInr" to priceInr.coerceIn(0L, 100_000L),
                        "totalHours" to totalHours.coerceIn(1L, 500L),
                        "courseAddress" to safeAddress.take(240),
                        "scheduleLabel" to safeSchedule.take(100),
                        "description" to safeDesc.take(1000),
                        "liveTestTitle" to safeTestTitle.take(120),
                        "liveVideoPrompt" to safeVideoPrompt.take(500),
                        "updatedBy" to uid,
                        "visibility" to "PUBLIC",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to safeTitle.take(120),
                        "mentorName" to safeMentor.take(80),
                        "category" to safeCategory.take(60),
                        "priceInr" to priceInr.coerceIn(0L, 100_000L),
                        "totalHours" to totalHours.coerceIn(1L, 500L),
                        "courseAddress" to safeAddress.take(240),
                        "scheduleLabel" to safeSchedule.take(100),
                        "description" to safeDesc.take(1000),
                        "liveTestTitle" to safeTestTitle.take(120),
                        "liveVideoPrompt" to safeVideoPrompt.take(500),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitTeacherApplication(
        fullName: String,
        phone: String,
        subjectExpertise: String,
        qualification: String,
        experienceYears: Long,
        preferredCenterAddress: String,
        teachingMode: String,
        bio: String
    ): Result<Unit> {
        var path = "teacher_applications/unauthenticated"
        return try {
            val uid = requireUserId()
            val userEmail = (auth.currentUser?.email ?: "").trim().take(120)
            val safeName = fullName.trim()
            val safePhone = phone.trim()
            val safeSubject = subjectExpertise.trim()
            val safeQual = qualification.trim()
            val safeAddress = preferredCenterAddress.trim()
            val safeBio = bio.trim()
            val validMode = if (teachingMode in listOf("ONLINE", "OFFLINE", "HYBRID")) teachingMode else "HYBRID"

            require(safeName.length >= 2) { "Full name must be at least 2 characters" }
            require(safePhone.length >= 5) { "Enter a valid phone number" }
            require(safeSubject.length >= 2) { "Subject expertise is required" }
            require(safeQual.length >= 2) { "Qualification is required" }
            require(safeAddress.length >= 3) { "Preferred center address is required" }
            require(safeBio.length >= 5) { "Teaching bio must be at least 5 characters" }

            val docRef = db.collection("teacher_applications").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to safeName.take(80),
                        "email" to userEmail,
                        "phone" to safePhone.take(24),
                        "subjectExpertise" to safeSubject.take(80),
                        "qualification" to safeQual.take(120),
                        "experienceYears" to experienceYears.coerceIn(0L, 60L),
                        "preferredCenterAddress" to safeAddress.take(200),
                        "teachingMode" to validMode,
                        "bio" to safeBio.take(1000),
                        "status" to "PENDING",
                        "reviewerNote" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val existingStatus = existing.getString("status") ?: "PENDING"
                if (existingStatus != "PENDING") {
                    return Result.failure(IllegalStateException("Application already reviewed ($existingStatus)"))
                }
                docRef.update(
                    mapOf(
                        "fullName" to safeName.take(80),
                        "phone" to safePhone.take(24),
                        "subjectExpertise" to safeSubject.take(80),
                        "qualification" to safeQual.take(120),
                        "experienceYears" to experienceYears.coerceIn(0L, 60L),
                        "preferredCenterAddress" to safeAddress.take(200),
                        "teachingMode" to validMode,
                        "bio" to safeBio.take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewTeacherApplication(
        applicantId: String,
        approved: Boolean,
        reviewerNote: String
    ): Result<Unit> {
        val path = "teacher_applications/$applicantId"
        return try {
            requireUserId()
            if (!isCurrentUserOwner()) {
                return Result.failure(IllegalStateException("Only verified institute owner can review teacher requests."))
            }
            db.collection("teacher_applications").document(applicantId).update(
                mapOf(
                    "status" to if (approved) "APPROVED" else "REJECTED",
                    "reviewerNote" to reviewerNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val OWNER_EMAIL = "ps9854571@gmail.com"
    }
}
