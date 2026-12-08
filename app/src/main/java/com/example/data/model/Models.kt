package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val dailyGoalMinutes: Long = 60L,
    val reminderHour: Long = 20L,
    val reminderMinute: Long = 0L,
    val reminderEnabled: Boolean = true,
    val totalStudyMinutes: Long = 0L,
    val currentStreakDays: Long = 0L,
    val completedTestsCount: Long = 0L,
    val unlockedBadges: List<String> = emptyList(),
    val premiumMember: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "general",
    val courseTitle: String = "",
    val topic: String = "",
    val durationMinutes: Long = 0L,
    val dateKey: String = "",
    val sessionType: String = "FOCUS",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LectureNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val title: String = "",
    val content: String = "",
    val offlineSaved: Boolean = false,
    val bookmarked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CourseEnrollment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val accessTier: String = "FREE",
    val paymentMethod: String = "FREE",
    val transactionRef: String = "",
    val amountPaidInr: Long = 0L,
    val progressPercent: Long = 0L,
    val completedLessonIds: List<String> = emptyList(),
    val offlineDownloaded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val amountInr: Long = 0L,
    val method: String = "UPI",
    val maskedInstrument: String = "",
    val status: String = "SUCCESS",
    val referenceCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val testTitle: String = "",
    val scorePercent: Long = 0L,
    val durationSeconds: Long = 0L,
    val videoRecorded: Boolean = false,
    val localVideoPath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ForumPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val category: String = "PEER",
    val courseTag: String = "",
    val title: String = "",
    val body: String = "",
    val replyCount: Long = 0L,
    val upvoteCount: Long = 0L,
    val upvotedBy: List<String> = emptyList(),
    val resolved: Boolean = false,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ForumReply(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val mentorReply: Boolean = false,
    val body: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CourseConfig(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val title: String = "",
    val mentorName: String = "",
    val category: String = "",
    val priceInr: Long = 0L,
    val totalHours: Long = 10L,
    val courseAddress: String = "",
    val scheduleLabel: String = "",
    val description: String = "",
    val liveTestTitle: String = "",
    val liveVideoPrompt: String = "",
    val updatedBy: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AcademySettings(
    @DocumentId val id: String = "",
    val instituteName: String = "King Classes",
    val primaryAddress: String = "2nd Floor, Vidya Bhawan, Sector 18",
    val city: String = "Noida, Uttar Pradesh",
    val landmark: String = "Near Metro Gate 2 • Hybrid Study Center",
    val timings: String = "Mon–Sat • 7:00 AM – 9:00 PM",
    val supportPhone: String = "+91 98100 12345",
    val supportEmail: String = "ps9854571@gmail.com",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeacherApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val subjectExpertise: String = "",
    val qualification: String = "",
    val experienceYears: Long = 1L,
    val preferredCenterAddress: String = "",
    val teachingMode: String = "HYBRID",
    val bio: String = "",
    val status: String = "PENDING",
    val reviewerNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- Course Curriculum & Achievement Catalog ---

data class CourseLesson(
    val id: String,
    val title: String,
    val durationMin: Int,
    val keySummary: String,
    val offlineModuleSizeMb: Int
)

data class QuizQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int
)

data class Course(
    val id: String,
    val title: String,
    val mentorName: String,
    val category: String,
    val priceInr: Int,
    val totalHours: Int,
    val rating: Double,
    @DrawableRes val coverRes: Int,
    val description: String,
    val starterNoteTitle: String,
    val starterNoteBody: String,
    val lessons: List<CourseLesson>,
    val liveTestTitle: String,
    val liveVideoPrompt: String,
    val quizQuestions: List<QuizQuestion>,
    val courseAddress: String = "2nd Floor, Vidya Bhawan, Sector 18, Noida • Hybrid",
    val scheduleLabel: String = "Mon–Fri • 7:00 PM IST"
) {
    val isFree: Boolean get() = priceInr == 0
}

data class BadgeDefinition(
    val id: String,
    val title: String,
    val subtitle: String,
    val targetLabel: String
)

object KingClassesCatalog {
    fun mergeCatalogCourses(overrides: List<CourseConfig>): List<Course> {
        if (overrides.isEmpty()) return courses
        val overrideMap = overrides.associateBy { it.courseId.ifBlank { it.id } }
        val updatedBuiltIns = courses.map { base ->
            val ov = overrideMap[base.id]
            if (ov == null) base
            else base.copy(
                title = ov.title.ifBlank { base.title },
                mentorName = ov.mentorName.ifBlank { base.mentorName },
                category = ov.category.ifBlank { base.category },
                priceInr = ov.priceInr.toInt().coerceAtLeast(0),
                totalHours = ov.totalHours.toInt().coerceAtLeast(1),
                courseAddress = ov.courseAddress.ifBlank { base.courseAddress },
                scheduleLabel = ov.scheduleLabel.ifBlank { base.scheduleLabel },
                description = ov.description.ifBlank { base.description },
                liveTestTitle = ov.liveTestTitle.ifBlank { base.liveTestTitle },
                liveVideoPrompt = ov.liveVideoPrompt.ifBlank { base.liveVideoPrompt }
            )
        }
        val builtInIds = courses.map { it.id }.toSet()
        val customCourses = overrides
            .filter { (it.courseId.ifBlank { it.id }) !in builtInIds }
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            .map { ov ->
                val cid = ov.courseId.ifBlank { ov.id }
                Course(
                    id = cid,
                    title = ov.title,
                    mentorName = ov.mentorName,
                    category = ov.category,
                    priceInr = ov.priceInr.toInt().coerceAtLeast(0),
                    totalHours = ov.totalHours.toInt().coerceAtLeast(1),
                    rating = 4.9,
                    coverRes = R.drawable.img_hero_study_1796633473029,
                    description = ov.description,
                    starterNoteTitle = "${ov.title} — Overview",
                    starterNoteBody = "• Batch Center: ${ov.courseAddress}\n• Schedule: ${ov.scheduleLabel}\n• Mentor: ${ov.mentorName}",
                    lessons = listOf(
                        CourseLesson("${cid}_1", "Core Foundations & Syllabus Walkthrough", 30, ov.description.take(80), 20),
                        CourseLesson("${cid}_2", "Guided Practice & Problem Solving", 35, "Hands-on mentor exercises and live doubt clearing.", 24),
                        CourseLesson("${cid}_3", "Mock Revision & Live Video Assessment", 25, "Complete timed oral pitch and quiz.", 18)
                    ),
                    liveTestTitle = ov.liveTestTitle.ifBlank { "Live Oral Evaluation" },
                    liveVideoPrompt = ov.liveVideoPrompt.ifBlank { "Record a 60-second summary explaining the core concepts of ${ov.title}." },
                    quizQuestions = listOf(
                        QuizQuestion(
                            "${cid}_q1",
                            "What is the best study strategy for ${ov.title}?",
                            listOf("Passive reading only", "Active recall with live video explanation", "Skipping notes", "Cramming once"),
                            1
                        ),
                        QuizQuestion(
                            "${cid}_q2",
                            "Where is this King Classes batch hosted?",
                            listOf(ov.courseAddress.ifBlank { "King Classes Center" }, "Unverified mirror", "None", "Random"),
                            0
                        )
                    ),
                    courseAddress = ov.courseAddress.ifBlank { "2nd Floor, Vidya Bhawan, Sector 18, Noida" },
                    scheduleLabel = ov.scheduleLabel.ifBlank { "Mon–Fri • 6:30 PM IST" }
                )
            }
        return customCourses + updatedBuiltIns
    }

    val courses: List<Course> = listOf(
        Course(
            id = "course_kotlin_compose",
            title = "Kotlin & Jetpack Compose Mastery",
            mentorName = "Aarav Sharma",
            category = "Android",
            priceInr = 0,
            totalHours = 18,
            rating = 4.9,
            coverRes = R.drawable.img_course_kotlin_1796633473214,
            description = "Build production Android apps with StateFlow, Material 3, and unidirectional data flow.",
            starterNoteTitle = "Compose State Hoisting Essentials",
            starterNoteBody = "• Keep UI composables stateless by hoisting state to ViewModels.\n• Collect flows with collectAsStateWithLifecycle().\n• Use remember and derivedStateOf to minimize recompositions.",
            lessons = listOf(
                CourseLesson("kc_1", "Thinking in Compose & Recomposition", 24, "Slot table, stability annotations, and immutable state models.", 18),
                CourseLesson("kc_2", "StateFlow & Lifecycle Collection", 32, "SharingStarted.WhileSubscribed(5000) and error-safe streams.", 26),
                CourseLesson("kc_3", "Adaptive Material 3 Layouts", 28, "Edge-to-edge WindowInsets, NavigationBar vs NavigationRail.", 22),
                CourseLesson("kc_4", "Coroutines & Structured Concurrency", 35, "Dispatchers, supervisorScope, and CancellationException handling.", 30)
            ),
            liveTestTitle = "Live Oral + Quiz: Compose & StateFlow",
            liveVideoPrompt = "Record a 60-second explanation on how StateFlow and collectAsStateWithLifecycle prevent background leaks.",
            quizQuestions = listOf(
                QuizQuestion(
                    "q1",
                    "Which lifecycle-aware API collects StateFlow safely in Jetpack Compose?",
                    listOf("collectAsStateWithLifecycle()", "runBlocking()", "GlobalScope.launch()", "observeForever()"),
                    0
                ),
                QuizQuestion(
                    "q2",
                    "What should happen when a ViewModel catches CancellationException during coroutine flow collection?",
                    listOf("Ignore it silently", "Rethrow pure CancellationException", "Return null", "Restart Activity"),
                    1
                ),
                QuizQuestion(
                    "q3",
                    "Which SharingStarted policy retains upstream flow for 5 seconds across rotation?",
                    listOf("Eagerly", "Lazily", "WhileSubscribed(5000L)", "WhileActive"),
                    2
                )
            )
        ),
        Course(
            id = "course_system_design",
            title = "Distributed System Design Pro",
            mentorName = "Dr. Meera Iyer",
            category = "Architecture",
            priceInr = 1499,
            totalHours = 32,
            rating = 4.9,
            coverRes = R.drawable.img_course_system_1796633474222,
            description = "Master sharding, consistent hashing, event-driven queues, caching layers, and high-availability patterns.",
            starterNoteTitle = "CAP Theorem & Read/Write Trade-offs",
            starterNoteBody = "• Partition tolerance (P) is non-negotiable in distributed networks.\n• Choose CP for payment ledgers; choose AP with eventual consistency for social feeds.\n• Use write-through caching + TTL invalidation to protect origin databases.",
            lessons = listOf(
                CourseLesson("sd_1", "Load Balancing & Consistent Hashing", 40, "Virtual nodes, sticky sessions, and L4 vs L7 routing.", 42),
                CourseLesson("sd_2", "Caching Strategies & Redis Clusters", 36, "Cache-aside, write-behind, and thundering herd protection.", 38),
                CourseLesson("sd_3", "Message Queues & Backpressure", 44, "Kafka partitions, consumer groups, and idempotent retries.", 48),
                CourseLesson("sd_4", "Designing a Live Video Streaming Gateway", 52, "HLS chunking, CDN edge caching, and adaptive bitrate.", 64)
            ),
            liveTestTitle = "Live Architecture Defense",
            liveVideoPrompt = "Record your live verbal walkthrough: how would you design an idempotent UPI payment ledger?",
            quizQuestions = listOf(
                QuizQuestion(
                    "sd_q1",
                    "Which technique minimizes key remapping when cache nodes scale up or down?",
                    listOf("Modulo hashing", "Consistent hashing with virtual nodes", "Round-robin DNS", "Random assignment"),
                    1
                ),
                QuizQuestion(
                    "sd_q2",
                    "Why are idempotency keys essential in payment gateways?",
                    listOf("To compress JSON payloads", "To prevent duplicate charges on network retries", "To bypass TLS", "To reduce font size"),
                    1
                ),
                QuizQuestion(
                    "sd_q3",
                    "What prevents cache stampedes when a hot key expires?",
                    listOf("Disabling indexes", "Request coalescing / mutex lock", "Dropping TLS", "Increasing DNS TTL"),
                    1
                )
            )
        ),
        Course(
            id = "course_dsa_analytics",
            title = "Data Structures & Quant Analytics",
            mentorName = "Rohan Verma",
            category = "Algorithms",
            priceInr = 999,
            totalHours = 26,
            rating = 4.8,
            coverRes = R.drawable.img_course_analytics_1796633525953,
            description = "Crack technical interviews with graph algorithms, dynamic programming, sliding windows, and probability modeling.",
            starterNoteTitle = "Dynamic Programming State Transitions",
            starterNoteBody = "• Define subproblem state clearly before writing recurrence.\n• Identify base cases and topological evaluation order.\n• Optimize 2D DP tables down to 1D rolling arrays whenever possible.",
            lessons = listOf(
                CourseLesson("da_1", "Sliding Window & Two Pointers", 30, "O(n) subarray optimization and monotonic deque patterns.", 24),
                CourseLesson("da_2", "Trees, Tries & Segment Trees", 38, "Range queries, lazy propagation, and prefix autocomplete.", 35),
                CourseLesson("da_3", "Graphs: Dijkstra & Topological Sort", 42, "Shortest weighted paths, cycle detection, and DAG scheduling.", 40),
                CourseLesson("da_4", "1D & 2D Dynamic Programming", 45, "Knapsack, LCS, and state compression.", 44)
            ),
            liveTestTitle = "Live Coding Oral Check",
            liveVideoPrompt = "Explain aloud on camera the time & space complexity difference between BFS and Dijkstra's algorithm.",
            quizQuestions = listOf(
                QuizQuestion(
                    "da_q1",
                    "What is the time complexity of Dijkstra's algorithm with a binary min-heap?",
                    listOf("O(V^3)", "O((V + E) log V)", "O(1)", "O(2^V)"),
                    1
                ),
                QuizQuestion(
                    "da_q2",
                    "Which data structure powers efficient prefix search in autocomplete?",
                    listOf("Trie", "Stack", "Bloom Filter", "Circular Queue"),
                    0
                ),
                QuizQuestion(
                    "da_q3",
                    "Which property must hold for greedy algorithms to produce global optima?",
                    listOf("Exponential branching", "Greedy choice property & optimal substructure", "Random hashing", "Quadratic memory"),
                    1
                )
            )
        ),
        Course(
            id = "course_study_productivity",
            title = "Active Recall & Exam Focus Blueprint",
            mentorName = "Ananya Nair",
            category = "Productivity",
            priceInr = 0,
            totalHours = 8,
            rating = 4.8,
            coverRes = R.drawable.img_hero_study_1796633473029,
            description = "Evidence-based spaced repetition, Feynman oral video practice, and daily deep-work routines.",
            starterNoteTitle = "Feynman Technique Checklist",
            starterNoteBody = "• Choose a concept and explain it aloud as if teaching a beginner.\n• Record a 60-second live video test to catch gaps in your reasoning.\n• Refine your lecture notes and schedule a spaced-repetition review.",
            lessons = listOf(
                CourseLesson("sp_1", "Spaced Repetition Intervals", 18, "1-3-7-21 day review scheduling for long-term retention.", 12),
                CourseLesson("sp_2", "The Feynman Oral Method", 22, "Using live video self-testing to detect blind spots.", 16),
                CourseLesson("sp_3", "Deep Work Pomodoro Cycles", 20, "Eliminating context switching during 25/50 min blocks.", 14)
            ),
            liveTestTitle = "Feynman Live Pitch Test",
            liveVideoPrompt = "Record a 45-second summary teaching a topic you studied today without looking at your notes.",
            quizQuestions = listOf(
                QuizQuestion(
                    "sp_q1",
                    "What is the core benefit of Active Recall over passive re-reading?",
                    listOf("Uses more paper", "Strengthens neural retrieval pathways", "Skips testing", "Reduces sleep"),
                    1
                ),
                QuizQuestion(
                    "sp_q2",
                    "In the Feynman Technique, what should you do when you get stuck explaining a step?",
                    listOf("Move on permanently", "Return to source notes and simplify", "Memorize jargon", "Skip practice"),
                    1
                )
            )
        )
    )

    val badges: List<BadgeDefinition> = listOf(
        BadgeDefinition("first_spark", "First Spark", "Log your first study session", "1+ session"),
        BadgeDefinition("streak_3", "Momentum Builder", "Maintain a 3-day study streak", "3d streak"),
        BadgeDefinition("hours_5", "Deep Scholar", "Accumulate 300+ total study minutes", "5+ hours"),
        BadgeDefinition("video_ace", "Live Video Ace", "Complete a live video test", "1+ video test"),
        BadgeDefinition("note_taker", "Note Architect", "Save offline-ready lecture notes", "2+ notes"),
        BadgeDefinition("premium_scholar", "King Pro Scholar", "Unlock a premium course", "Premium course")
    )
}
