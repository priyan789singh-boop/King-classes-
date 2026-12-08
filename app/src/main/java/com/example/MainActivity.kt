package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.Course
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppPreferencesManager
import com.example.data.preferences.AppUserSettings
import com.example.data.repository.KingClassesRepository
import com.example.payment.PaymentCheckoutSheet
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.CommunityForumScreen
import com.example.ui.screens.CoursesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LectureNotesScreen
import com.example.ui.screens.LiveVideoStudioScreen
import com.example.ui.screens.OwnerStudioSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TeacherJoinSheet
import com.example.ui.theme.KingClassesTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.Locale

private enum class AppTab(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Filled.Insights, Icons.Outlined.Insights, "nav_tab_dashboard"),
    COURSES(R.string.nav_courses, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_tab_courses"),
    STUDIO(R.string.nav_studio, Icons.Filled.Videocam, Icons.Outlined.Videocam, "nav_tab_studio"),
    COMMUNITY(R.string.nav_community, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_tab_community"),
    PROFILE(R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_tab_profile")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefsManager = AppPreferencesManager(applicationContext)
        setContent {
            val settings by prefsManager.settingsFlow.collectAsState(initial = AppUserSettings())
            LocalizedWrapper(
                activity = this@MainActivity,
                language = settings.language
            ) {
                KingClassesTheme(themeMode = settings.themeMode) {
                    KingClassesRootApp(
                        prefsManager = prefsManager,
                        settings = settings
                    )
                }
            }
        }
    }
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

@Composable
private fun LocalizedWrapper(
    activity: ComponentActivity,
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val baseConfig = LocalConfiguration.current
    val locale = remember(language) { Locale.forLanguageTag(language.code) }
    val localizedConfig = remember(baseConfig, locale) {
        Locale.setDefault(locale)
        Configuration(baseConfig).apply { setLocale(locale) }
    }
    val wrappedContext = remember(activity, localizedConfig) {
        val configContext = activity.createConfigurationContext(localizedConfig)
        LocalizedContextWrapper(activity, configContext.resources)
    }
    CompositionLocalProvider(
        LocalContext provides wrappedContext,
        LocalConfiguration provides localizedConfig,
        LocalActivity provides activity,
        LocalActivityResultRegistryOwner provides activity,
        LocalOnBackPressedDispatcherOwner provides activity
    ) {
        content()
    }
}

@Composable
private fun KingClassesRootApp(
    prefsManager: AppPreferencesManager,
    settings: AppUserSettings
) {
    val scope = rememberCoroutineScope()
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var openTeacherSheetAfterEntry by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && !settings.guestMode) {
        AuthScreen(
            selectedLanguage = settings.language,
            onSelectLanguage = { lang -> scope.launch { prefsManager.setLanguage(lang) } },
            onAuthSuccess = {
                scope.launch { prefsManager.setGuestMode(false) }
                currentUser = Firebase.auth.currentUser
            },
            onContinueAsGuest = {
                openTeacherSheetAfterEntry = false
                scope.launch { prefsManager.setGuestMode(true) }
            },
            onJoinAsTeacher = {
                openTeacherSheetAfterEntry = true
                scope.launch { prefsManager.setGuestMode(true) }
            }
        )
    } else if (user != null) {
        val uid = user.uid
        LaunchedEffect(uid) {
            if (settings.guestMode) {
                prefsManager.setGuestMode(false)
            }
        }
        key(uid) {
            val viewModel: MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        MainViewModel(
                            repository = KingClassesRepository(db),
                            prefsManager = AppPreferencesManager(app),
                            currentUserId = uid,
                            isGuest = false
                        )
                    }
                }
            )
            KingClassesMainShell(
                viewModel = viewModel,
                settings = settings,
                openTeacherOnLaunch = openTeacherSheetAfterEntry,
                onConsumeTeacherLaunch = { openTeacherSheetAfterEntry = false },
                onExitGuestToAuth = {
                    scope.launch { prefsManager.setGuestMode(false) }
                }
            )
        }
    } else {
        key("guest_local") {
            val viewModel: MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                key = "guest_local",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        MainViewModel(
                            repository = null,
                            prefsManager = AppPreferencesManager(app),
                            currentUserId = "guest_local",
                            isGuest = true
                        )
                    }
                }
            )
            KingClassesMainShell(
                viewModel = viewModel,
                settings = settings,
                openTeacherOnLaunch = openTeacherSheetAfterEntry,
                onConsumeTeacherLaunch = { openTeacherSheetAfterEntry = false },
                onExitGuestToAuth = {
                    scope.launch { prefsManager.setGuestMode(false) }
                }
            )
        }
    }
}

@Composable
private fun KingClassesMainShell(
    viewModel: MainViewModel,
    settings: AppUserSettings,
    openTeacherOnLaunch: Boolean,
    onConsumeTeacherLaunch: () -> Unit,
    onExitGuestToAuth: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val enrollmentsState by viewModel.enrollmentsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val testAttemptsState by viewModel.testAttemptsState.collectAsStateWithLifecycle()
    val forumPostsState by viewModel.forumPostsState.collectAsStateWithLifecycle()
    val selectedPostId by viewModel.selectedPostId.collectAsStateWithLifecycle()
    val repliesState by viewModel.selectedPostRepliesState.collectAsStateWithLifecycle()
    val academySettings by viewModel.academySettingsState.collectAsStateWithLifecycle()
    val courses by viewModel.coursesState.collectAsStateWithLifecycle()
    val myTeacherAppState by viewModel.myTeacherApplicationState.collectAsStateWithLifecycle()
    val allTeacherAppsState by viewModel.allTeacherApplicationsState.collectAsStateWithLifecycle()

    val timerSeconds by viewModel.timerSeconds.collectAsStateWithLifecycle()
    val isTimerRunning by viewModel.isTimerRunning.collectAsStateWithLifecycle()
    val timerCourse by viewModel.timerCourse.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showNotesSubscreen by remember { mutableStateOf(false) }
    var checkoutCourse by remember { mutableStateOf<Course?>(null) }
    var liveTestTargetCourse by remember { mutableStateOf<Course?>(null) }
    var showTeacherJoinSheet by remember { mutableStateOf(false) }
    var ownerStudioTab by remember { mutableStateOf<Int?>(null) }
    var ownerEditCourse by remember { mutableStateOf<Course?>(null) }
    var ownerStartNewCourse by remember { mutableStateOf(false) }

    LaunchedEffect(openTeacherOnLaunch) {
        if (openTeacherOnLaunch) {
            showTeacherJoinSheet = true
            onConsumeTeacherLaunch()
        }
    }

    val isOnline = rememberConnectivityState(context)

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val currentProfile = (profileState as? UiState.Success)?.data
    val currentUserName = currentProfile?.displayName?.ifBlank { "King Scholar" } ?: "King Scholar"

    if (showNotesSubscreen) {
        LectureNotesScreen(
            courses = courses,
            notesState = notesState,
            onBack = { showNotesSubscreen = false },
            onCreateNote = { course, title, content, offline, bookmarked ->
                viewModel.saveNote(course.id, course.title, title, content, offline, bookmarked)
            },
            onUpdateNote = { id, title, content, offline, bookmarked ->
                viewModel.updateNote(id, title, content, offline, bookmarked)
            },
            onDeleteNote = { id -> viewModel.deleteNote(id) }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            AppTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            AppTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (activeTab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                courses = courses,
                                profileState = profileState,
                                sessionsState = sessionsState,
                                isOnline = isOnline,
                                timerSeconds = timerSeconds,
                                isTimerRunning = isTimerRunning,
                                timerCourse = timerCourse,
                                onSelectTimerCourse = viewModel::selectTimerCourse,
                                onToggleTimer = viewModel::toggleTimer,
                                onResetTimer = viewModel::resetTimer,
                                onSaveTimerSession = viewModel::saveTimerSession,
                                onLogManualSession = { course, topic, mins ->
                                    viewModel.logStudySession(course.id, course.title, topic, mins, "MANUAL")
                                },
                                onOpenNotes = { showNotesSubscreen = true },
                                onOpenLiveStudio = { activeTab = AppTab.STUDIO }
                            )

                            AppTab.COURSES -> CoursesScreen(
                                courses = courses,
                                academySettings = academySettings,
                                canEditOwnerStudio = viewModel.canEditOwnerStudio,
                                enrollmentsState = enrollmentsState,
                                notesState = notesState,
                                offlineCourseIds = settings.offlineCourseIds,
                                onEnrollFree = viewModel::enrollFreeCourse,
                                onOpenCheckout = { course -> checkoutCourse = course },
                                onToggleOffline = viewModel::toggleCourseOffline,
                                onToggleLesson = viewModel::toggleLessonCompletion,
                                onAddCourseNote = { course, title, body ->
                                    viewModel.saveNote(course.id, course.title, title, body, offlineSaved = true, bookmarked = false)
                                },
                                onStartLiveTestForCourse = { course ->
                                    liveTestTargetCourse = course
                                    activeTab = AppTab.STUDIO
                                },
                                onOpenOwnerAddressEdit = {
                                    ownerEditCourse = null
                                    ownerStartNewCourse = false
                                    ownerStudioTab = 0
                                },
                                onOpenOwnerAddCourse = {
                                    ownerEditCourse = null
                                    ownerStartNewCourse = true
                                    ownerStudioTab = 1
                                },
                                onOpenOwnerCourseEdit = { courseToEdit ->
                                    ownerEditCourse = courseToEdit
                                    ownerStartNewCourse = (courseToEdit == null)
                                    ownerStudioTab = 1
                                }
                            )

                            AppTab.STUDIO -> LiveVideoStudioScreen(
                                courses = courses,
                                initialCourse = liveTestTargetCourse,
                                testAttemptsState = testAttemptsState,
                                onSubmitTestAttempt = { course, score, durationSec, recorded, path ->
                                    viewModel.submitTestAttempt(course, score, durationSec, recorded, path)
                                }
                            )

                            AppTab.COMMUNITY -> CommunityForumScreen(
                                courses = courses,
                                currentUserId = viewModel.currentUserId,
                                currentUserName = currentUserName,
                                isGuest = viewModel.isGuest,
                                postsState = forumPostsState,
                                selectedPostId = selectedPostId,
                                repliesState = repliesState,
                                onOpenPost = viewModel::openForumPost,
                                onCreatePost = { category, tag, title, body ->
                                    viewModel.createForumPost(currentUserName, category, tag, title, body)
                                },
                                onSendReply = { postId, mentorReply, body ->
                                    viewModel.addForumReply(postId, currentUserName, mentorReply, body)
                                },
                                onToggleUpvote = viewModel::togglePostUpvote,
                                onSignInToSync = onExitGuestToAuth
                            )

                            AppTab.PROFILE -> ProfileScreen(
                                profileState = profileState,
                                transactionsState = transactionsState,
                                myTeacherApplicationState = myTeacherAppState,
                                academySettings = academySettings,
                                settings = settings,
                                isGuest = viewModel.isGuest,
                                canEditOwnerStudio = viewModel.canEditOwnerStudio,
                                isCloudOwner = viewModel.isCloudOwner,
                                onUpdateReminderAndGoal = viewModel::updateReminderAndGoal,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetLanguage = viewModel::setLanguage,
                                onUpgradeWithGoogle = onExitGuestToAuth,
                                onOpenTeacherJoin = { showTeacherJoinSheet = true },
                                onOpenOwnerAddCourse = {
                                    ownerEditCourse = null
                                    ownerStartNewCourse = true
                                    ownerStudioTab = 1
                                },
                                onOpenOwnerStudio = { tab ->
                                    ownerEditCourse = null
                                    ownerStartNewCourse = false
                                    ownerStudioTab = tab
                                },
                                onSignOut = {
                                    if (viewModel.isGuest) {
                                        onExitGuestToAuth()
                                    } else {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val pendingCheckout = checkoutCourse
    if (pendingCheckout != null) {
        PaymentCheckoutSheet(
            course = pendingCheckout,
            onDismiss = { checkoutCourse = null },
            onVerifyAndUnlock = { course, method, masked ->
                viewModel.processPaidEnrollment(course, method, masked)
            }
        )
    }

    if (showTeacherJoinSheet) {
        val existingApp = (myTeacherAppState as? UiState.Success)?.data
        val defaultAddress = listOf(academySettings.primaryAddress, academySettings.city)
            .filter { it.isNotBlank() }
            .joinToString(", ")
        TeacherJoinSheet(
            existingApplication = existingApp,
            defaultName = currentProfile?.displayName.orEmpty(),
            defaultAddress = defaultAddress,
            onDismiss = { showTeacherJoinSheet = false },
            onSubmit = viewModel::submitTeacherApplication
        )
    }

    val activeOwnerTab = ownerStudioTab
    if (activeOwnerTab != null) {
        OwnerStudioSheet(
            initialTab = activeOwnerTab,
            initialStartNewCourse = ownerStartNewCourse,
            initialCourseForEdit = ownerEditCourse,
            academySettings = academySettings,
            courses = courses,
            teacherApplicationsState = allTeacherAppsState,
            canEditOwnerStudio = viewModel.canEditOwnerStudio,
            isCloudOwner = viewModel.isCloudOwner,
            onDismiss = {
                ownerStudioTab = null
                ownerEditCourse = null
                ownerStartNewCourse = false
            },
            onSaveAcademySettings = viewModel::saveAcademySettings,
            onSaveCourseConfig = viewModel::saveCourseConfig,
            onReviewTeacherApplication = viewModel::reviewTeacherApplication
        )
    }
}

@Composable
private fun rememberConnectivityState(context: Context): Boolean {
    val cm = remember(context) {
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    var isOnline by remember {
        mutableStateOf(
            cm.getNetworkCapabilities(cm.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        )
    }

    DisposableEffect(cm) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }

            override fun onLost(network: Network) {
                isOnline = cm.getNetworkCapabilities(cm.activeNetwork)
                    ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
        }
        onDispose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }
    return isOnline
}
