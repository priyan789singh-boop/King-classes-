package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AcademySettings
import com.example.data.model.Course
import com.example.data.model.CourseEnrollment
import com.example.data.model.KingClassesCatalog
import com.example.data.model.LectureNote
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState

enum class CourseFilter {
    ALL, FREE, PREMIUM, ENROLLED, OFFLINE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoursesScreen(
    courses: List<Course> = KingClassesCatalog.courses,
    academySettings: AcademySettings = AcademySettings(),
    canEditOwnerStudio: Boolean = false,
    enrollmentsState: UiState<List<CourseEnrollment>>,
    notesState: UiState<List<LectureNote>>,
    offlineCourseIds: Set<String>,
    onEnrollFree: (Course) -> Unit,
    onOpenCheckout: (Course) -> Unit,
    onToggleOffline: (String, Boolean) -> Unit,
    onToggleLesson: (Course, String) -> Unit,
    onAddCourseNote: (Course, String, String) -> Unit,
    onStartLiveTestForCourse: (Course) -> Unit,
    onOpenOwnerAddressEdit: () -> Unit = {},
    onOpenOwnerAddCourse: () -> Unit = {},
    onOpenOwnerCourseEdit: (Course?) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(CourseFilter.ALL) }
    var selectedCourse by remember { mutableStateOf<Course?>(null) }

    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val enrollmentMap = remember(enrollments) { enrollments.associateBy { it.courseId } }
    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()

    val filteredCourses = remember(courses, searchQuery, activeFilter, enrollmentMap, offlineCourseIds) {
        courses.filter { course ->
            val enrolled = enrollmentMap.containsKey(course.id)
            val isOffline = offlineCourseIds.contains(course.id) || (enrollmentMap[course.id]?.offlineDownloaded == true)
            val matchesQuery = searchQuery.isBlank() ||
                course.title.contains(searchQuery, ignoreCase = true) ||
                course.mentorName.contains(searchQuery, ignoreCase = true) ||
                course.category.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (activeFilter) {
                CourseFilter.ALL -> true
                CourseFilter.FREE -> course.isFree
                CourseFilter.PREMIUM -> !course.isFree
                CourseFilter.ENROLLED -> enrolled
                CourseFilter.OFFLINE -> isOffline
            }
            matchesQuery && matchesFilter
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = if (canEditOwnerStudio) 88.dp else 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.courses_title),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    if (canEditOwnerStudio) {
                        FilledTonalButton(
                            onClick = onOpenOwnerAddCourse,
                            modifier = Modifier.testTag("courses_owner_add_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.add_course_action))
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${academySettings.instituteName} • ${stringResource(R.string.academy_address_title)}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "${academySettings.primaryAddress}, ${academySettings.city}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = academySettings.timings,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (canEditOwnerStudio) {
                            IconButton(
                                onClick = onOpenOwnerAddressEdit,
                                modifier = Modifier.testTag("courses_edit_address_button")
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.edit_address_action),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.courses_search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = activeFilter == CourseFilter.ALL,
                            onClick = { activeFilter = CourseFilter.ALL },
                            label = { Text(stringResource(R.string.filter_all)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeFilter == CourseFilter.FREE,
                            onClick = { activeFilter = CourseFilter.FREE },
                            label = { Text(stringResource(R.string.filter_free)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeFilter == CourseFilter.PREMIUM,
                            onClick = { activeFilter = CourseFilter.PREMIUM },
                            label = { Text(stringResource(R.string.filter_premium)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeFilter == CourseFilter.ENROLLED,
                            onClick = { activeFilter = CourseFilter.ENROLLED },
                            label = { Text(stringResource(R.string.filter_enrolled)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeFilter == CourseFilter.OFFLINE,
                            onClick = { activeFilter = CourseFilter.OFFLINE },
                            label = { Text(stringResource(R.string.filter_offline)) }
                        )
                    }
                }
            }

            items(filteredCourses, key = { it.id }) { course ->
                val enrollment = enrollmentMap[course.id]
                val isOffline = offlineCourseIds.contains(course.id) || (enrollment?.offlineDownloaded == true)
                CourseCard(
                    course = course,
                    enrollment = enrollment,
                    isOffline = isOffline,
                    canEditOwnerStudio = canEditOwnerStudio,
                    onClick = { selectedCourse = course },
                    onEditCourse = { onOpenOwnerCourseEdit(course) },
                    onPrimaryAction = {
                        if (enrollment != null) {
                            selectedCourse = course
                        } else if (course.isFree) {
                            onEnrollFree(course)
                        } else {
                            onOpenCheckout(course)
                        }
                    }
                )
            }
        }

        if (canEditOwnerStudio) {
            ExtendedFloatingActionButton(
                onClick = onOpenOwnerAddCourse,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_course_action)) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("courses_add_course_fab")
            )
        }
    }

    val activeCourse = selectedCourse?.let { cur -> courses.firstOrNull { it.id == cur.id } ?: cur }
    if (activeCourse != null) {
        val enrollment = enrollmentMap[activeCourse.id]
        val isOffline = offlineCourseIds.contains(activeCourse.id) || (enrollment?.offlineDownloaded == true)
        val courseNotes = allNotes.filter { it.courseId == activeCourse.id }

        ModalBottomSheet(
            onDismissRequest = { selectedCourse = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            CourseDetailSheetContent(
                course = activeCourse,
                enrollment = enrollment,
                isOffline = isOffline,
                canEditOwnerStudio = canEditOwnerStudio,
                notes = courseNotes,
                onClose = { selectedCourse = null },
                onEditCourse = {
                    selectedCourse = null
                    onOpenOwnerCourseEdit(activeCourse)
                },
                onEnrollFree = { onEnrollFree(activeCourse) },
                onOpenCheckout = {
                    selectedCourse = null
                    onOpenCheckout(activeCourse)
                },
                onToggleOffline = { onToggleOffline(activeCourse.id, isOffline) },
                onToggleLesson = { lessonId -> onToggleLesson(activeCourse, lessonId) },
                onAddNote = { title, body -> onAddCourseNote(activeCourse, title, body) },
                onStartLiveTest = {
                    selectedCourse = null
                    onStartLiveTestForCourse(activeCourse)
                }
            )
        }
    }
}

@Composable
private fun CourseCard(
    course: Course,
    enrollment: CourseEnrollment?,
    isOffline: Boolean,
    canEditOwnerStudio: Boolean,
    onClick: () -> Unit,
    onEditCourse: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("course_card_${course.id}")
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(155.dp)) {
                Image(
                    painter = painterResource(id = course.coverRes),
                    contentDescription = course.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (course.isFree) EmeraldSuccess else MaterialTheme.colorScheme.tertiary
                    ) {
                        Text(
                            text = if (course.isFree) stringResource(R.string.badge_free) else "₹${course.priceInr}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    if (isOffline) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.CloudDone,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.badge_offline_ready),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "${course.category} • ${course.totalHours}h • ★ ${course.rating}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = course.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${course.courseAddress} • ${course.scheduleLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (enrollment != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.badge_enrolled),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                        Text(
                            text = "${enrollment.progressPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (enrollment.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = course.mentorName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )

                    if (canEditOwnerStudio) {
                        IconButton(onClick = onEditCourse) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.edit_course_action),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Button(
                        onClick = onPrimaryAction,
                        modifier = Modifier.testTag("course_action_${course.id}")
                    ) {
                        if (enrollment != null) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_open_course))
                        } else if (course.isFree) {
                            Text(stringResource(R.string.action_enroll_free))
                        } else {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_unlock_course, course.priceInr))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseDetailSheetContent(
    course: Course,
    enrollment: CourseEnrollment?,
    isOffline: Boolean,
    canEditOwnerStudio: Boolean,
    notes: List<LectureNote>,
    onClose: () -> Unit,
    onEditCourse: () -> Unit,
    onEnrollFree: () -> Unit,
    onOpenCheckout: () -> Unit,
    onToggleOffline: () -> Unit,
    onToggleLesson: (String) -> Unit,
    onAddNote: (String, String) -> Unit,
    onStartLiveTest: () -> Unit
) {
    val isUnlocked = enrollment != null
    var showQuickNoteForm by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(course.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${course.mentorName} • ${course.category} • ${course.totalHours}h",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
            }
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(course.courseAddress, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(course.scheduleLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (canEditOwnerStudio) {
                    OutlinedButton(onClick = onEditCourse) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.edit_course_action))
                    }
                }
            }
        }

        if (!isUnlocked) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (course.isFree) course.description else stringResource(R.string.course_locked_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Button(
                        onClick = if (course.isFree) onEnrollFree else onOpenCheckout,
                        modifier = Modifier.fillMaxWidth().testTag("sheet_unlock_course_button")
                    ) {
                        Text(
                            if (course.isFree) stringResource(R.string.action_enroll_free)
                            else stringResource(R.string.action_unlock_course, course.priceInr)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onToggleOffline,
                    modifier = Modifier.weight(1f).testTag("toggle_offline_course_button")
                ) {
                    Icon(
                        imageVector = if (isOffline) Icons.Filled.CloudDone else Icons.Filled.DownloadForOffline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isOffline) stringResource(R.string.action_saved_offline)
                        else stringResource(R.string.action_save_offline)
                    )
                }

                Button(
                    onClick = onStartLiveTest,
                    modifier = Modifier.weight(1f).testTag("course_live_test_button")
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.course_take_live_test), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Text(
            text = stringResource(R.string.course_lessons_header, course.lessons.size),
            style = MaterialTheme.typography.titleMedium
        )

        course.lessons.forEach { lesson ->
            val completed = enrollment?.completedLessonIds?.contains(lesson.id) == true
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = isUnlocked) { onToggleLesson(lesson.id) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isUnlocked) {
                        Checkbox(
                            checked = completed,
                            onCheckedChange = { onToggleLesson(lesson.id) }
                        )
                    } else {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.padding(10.dp).size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${lesson.durationMin}m • ${lesson.keySummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        HorizontalDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.course_notes_header),
                style = MaterialTheme.typography.titleMedium
            )
            if (isUnlocked) {
                OutlinedButton(onClick = { showQuickNoteForm = !showQuickNoteForm }) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.course_add_note))
                }
            }
        }

        if (showQuickNoteForm && isUnlocked) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    label = { Text(stringResource(R.string.notes_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteBody,
                    onValueChange = { noteBody = it },
                    label = { Text(stringResource(R.string.notes_field_content)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (noteTitle.isNotBlank() && noteBody.isNotBlank()) {
                            onAddNote(noteTitle, noteBody)
                            noteTitle = ""
                            noteBody = ""
                            showQuickNoteForm = false
                        }
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }

        // Built-in starter note + user notes
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(course.starterNoteTitle, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(course.starterNoteBody, style = MaterialTheme.typography.bodySmall)
            }
        }

        notes.forEach { note ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(note.title, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(note.content, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
