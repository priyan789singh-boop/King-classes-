package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AcademySettings
import com.example.data.model.Course
import com.example.data.model.TeacherApplication
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherJoinSheet(
    existingApplication: TeacherApplication?,
    defaultName: String,
    defaultAddress: String,
    onDismiss: () -> Unit,
    onSubmit: (
        fullName: String,
        phone: String,
        subjectExpertise: String,
        qualification: String,
        experienceYears: Long,
        preferredCenterAddress: String,
        teachingMode: String,
        bio: String
    ) -> Unit
) {
    var fullName by remember(existingApplication, defaultName) {
        mutableStateOf(existingApplication?.fullName?.ifBlank { defaultName } ?: defaultName)
    }
    var phone by remember(existingApplication) {
        mutableStateOf(existingApplication?.phone ?: "")
    }
    var subject by remember(existingApplication) {
        mutableStateOf(existingApplication?.subjectExpertise ?: "")
    }
    var qualification by remember(existingApplication) {
        mutableStateOf(existingApplication?.qualification ?: "")
    }
    var experienceYearsText by remember(existingApplication) {
        mutableStateOf((existingApplication?.experienceYears ?: 2L).toString())
    }
    var preferredAddress by remember(existingApplication, defaultAddress) {
        mutableStateOf(
            existingApplication?.preferredCenterAddress?.ifBlank { defaultAddress } ?: defaultAddress
        )
    }
    var teachingMode by remember(existingApplication) {
        mutableStateOf(existingApplication?.teachingMode ?: "HYBRID")
    }
    var bio by remember(existingApplication) {
        mutableStateOf(existingApplication?.bio ?: "")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.teacher_join_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
                }
            }

            Text(
                text = stringResource(R.string.teacher_join_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (existingApplication != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = when (existingApplication.status) {
                        "APPROVED" -> EmeraldSuccess.copy(alpha = 0.14f)
                        "REJECTED" -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = when (existingApplication.status) {
                                "APPROVED" -> stringResource(R.string.teacher_status_approved)
                                "REJECTED" -> stringResource(R.string.teacher_status_rejected)
                                else -> stringResource(R.string.teacher_status_pending)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (existingApplication.reviewerNote.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = existingApplication.reviewerNote,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(stringResource(R.string.teacher_field_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("teacher_name_input")
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(stringResource(R.string.teacher_field_phone)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("teacher_phone_input")
            )

            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text(stringResource(R.string.teacher_field_subject)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("teacher_subject_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = qualification,
                    onValueChange = { qualification = it },
                    label = { Text(stringResource(R.string.teacher_field_qualification)) },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f).testTag("teacher_qualification_input")
                )
                OutlinedTextField(
                    value = experienceYearsText,
                    onValueChange = { experienceYearsText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text(stringResource(R.string.teacher_field_experience)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("teacher_experience_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ONLINE" to stringResource(R.string.teacher_mode_online),
                    "OFFLINE" to stringResource(R.string.teacher_mode_offline),
                    "HYBRID" to stringResource(R.string.teacher_mode_hybrid)
                ).forEach { (modeKey, modeLabel) ->
                    FilterChip(
                        selected = teachingMode == modeKey,
                        onClick = { teachingMode = modeKey },
                        label = { Text(modeLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = preferredAddress,
                onValueChange = { preferredAddress = it },
                label = { Text(stringResource(R.string.teacher_field_address)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("teacher_address_input")
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text(stringResource(R.string.teacher_field_bio)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("teacher_bio_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            val canEditOrSubmit = existingApplication == null || existingApplication.status == "PENDING"
            Button(
                onClick = {
                    val exp = experienceYearsText.toLongOrNull() ?: 0L
                    when {
                        fullName.trim().length < 2 -> validationError = "Enter your full name"
                        phone.trim().length < 5 -> validationError = "Enter a valid phone number"
                        subject.trim().length < 2 -> validationError = "Enter your subject expertise"
                        qualification.trim().length < 2 -> validationError = "Enter your qualification"
                        preferredAddress.trim().length < 3 -> validationError = "Enter preferred center or city address"
                        bio.trim().length < 5 -> validationError = "Write a brief teaching bio (at least 5 characters)"
                        else -> {
                            validationError = null
                            onSubmit(
                                fullName,
                                phone,
                                subject,
                                qualification,
                                exp,
                                preferredAddress,
                                teachingMode,
                                bio
                            )
                            onDismiss()
                        }
                    }
                },
                enabled = canEditOrSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_teacher_application_button")
            ) {
                Text(stringResource(R.string.teacher_submit_btn))
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerStudioSheet(
    initialTab: Int = 0,
    initialStartNewCourse: Boolean = false,
    initialCourseForEdit: Course? = null,
    academySettings: AcademySettings,
    courses: List<Course>,
    teacherApplicationsState: UiState<List<TeacherApplication>>,
    canEditOwnerStudio: Boolean,
    isCloudOwner: Boolean,
    onDismiss: () -> Unit,
    onSaveAcademySettings: (
        instituteName: String,
        primaryAddress: String,
        city: String,
        landmark: String,
        timings: String,
        supportPhone: String,
        supportEmail: String
    ) -> Unit,
    onSaveCourseConfig: (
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
    ) -> Unit,
    onReviewTeacherApplication: (applicantId: String, approved: Boolean, reviewerNote: String) -> Unit
) {
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    // Address form state
    var instituteName by remember(academySettings) { mutableStateOf(academySettings.instituteName) }
    var primaryAddress by remember(academySettings) { mutableStateOf(academySettings.primaryAddress) }
    var city by remember(academySettings) { mutableStateOf(academySettings.city) }
    var landmark by remember(academySettings) { mutableStateOf(academySettings.landmark) }
    var timings by remember(academySettings) { mutableStateOf(academySettings.timings) }
    var supportPhone by remember(academySettings) { mutableStateOf(academySettings.supportPhone) }
    var supportEmail by remember(academySettings) { mutableStateOf(academySettings.supportEmail) }

    // Course editor form state
    var isCreatingNewCourse by remember(initialStartNewCourse, initialCourseForEdit) {
        mutableStateOf(initialStartNewCourse && initialCourseForEdit == null)
    }
    var editingCourseId by remember(initialStartNewCourse, initialCourseForEdit, courses) {
        mutableStateOf(
            if (initialStartNewCourse && initialCourseForEdit == null) {
                "course_${System.currentTimeMillis()}"
            } else {
                initialCourseForEdit?.id ?: courses.firstOrNull()?.id ?: "course_custom_1"
            }
        )
    }

    val selectedCourseObj = if (isCreatingNewCourse) null else courses.firstOrNull { it.id == editingCourseId }
    var courseTitle by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "" else selectedCourseObj?.title ?: "")
    }
    var mentorName by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "" else selectedCourseObj?.mentorName ?: "")
    }
    var category by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "General" else selectedCourseObj?.category ?: "")
    }
    var priceInrText by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "0" else (selectedCourseObj?.priceInr ?: 0).toString())
    }
    var totalHoursText by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "12" else (selectedCourseObj?.totalHours ?: 12).toString())
    }
    var courseAddress by remember(editingCourseId, isCreatingNewCourse, academySettings) {
        mutableStateOf(
            if (isCreatingNewCourse) "${academySettings.primaryAddress}, ${academySettings.city}"
            else selectedCourseObj?.courseAddress ?: academySettings.primaryAddress
        )
    }
    var scheduleLabel by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "Mon–Fri • 6:30 PM IST" else selectedCourseObj?.scheduleLabel ?: "")
    }
    var description by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "" else selectedCourseObj?.description ?: "")
    }
    var liveTestTitle by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "Live Video Assessment" else selectedCourseObj?.liveTestTitle ?: "")
    }
    var liveVideoPrompt by remember(editingCourseId, isCreatingNewCourse) {
        mutableStateOf(if (isCreatingNewCourse) "Record a 60-second explanation of key concepts." else selectedCourseObj?.liveVideoPrompt ?: "")
    }

    var formError by remember { mutableStateOf<String?>(null) }
    val applications = (teacherApplicationsState as? UiState.Success)?.data.orEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.owner_studio_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = if (isCloudOwner) stringResource(R.string.owner_verified_badge)
                        else if (canEditOwnerStudio) stringResource(R.string.owner_preview_badge)
                        else stringResource(R.string.academy_address_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCloudOwner) EmeraldSuccess else MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
                }
            }

            if (!canEditOwnerStudio) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.owner_readonly_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0; formError = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    modifier = Modifier.testTag("owner_tab_address")
                ) {
                    Text(stringResource(R.string.owner_tab_address), maxLines = 1)
                }
                SegmentedButton(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1; formError = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    modifier = Modifier.testTag("owner_tab_courses")
                ) {
                    Text(stringResource(R.string.owner_tab_courses), maxLines = 1)
                }
                SegmentedButton(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2; formError = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    modifier = Modifier.testTag("owner_tab_teachers")
                ) {
                    Text(stringResource(R.string.owner_tab_teachers), maxLines = 1)
                }
            }

            when (activeTab) {
                0 -> {
                    OutlinedTextField(
                        value = instituteName,
                        onValueChange = { instituteName = it },
                        label = { Text(stringResource(R.string.owner_institute_name)) },
                        enabled = canEditOwnerStudio,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_institute_input")
                    )
                    OutlinedTextField(
                        value = primaryAddress,
                        onValueChange = { primaryAddress = it },
                        label = { Text(stringResource(R.string.owner_primary_address)) },
                        enabled = canEditOwnerStudio,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("owner_primary_address_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text(stringResource(R.string.owner_city)) },
                            enabled = canEditOwnerStudio,
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_city_input")
                        )
                        OutlinedTextField(
                            value = landmark,
                            onValueChange = { landmark = it },
                            label = { Text(stringResource(R.string.owner_landmark)) },
                            enabled = canEditOwnerStudio,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = timings,
                        onValueChange = { timings = it },
                        label = { Text(stringResource(R.string.owner_timings)) },
                        enabled = canEditOwnerStudio,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = supportPhone,
                            onValueChange = { supportPhone = it },
                            label = { Text(stringResource(R.string.owner_phone)) },
                            enabled = canEditOwnerStudio,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = supportEmail,
                            onValueChange = { supportEmail = it },
                            label = { Text(stringResource(R.string.owner_email)) },
                            enabled = canEditOwnerStudio,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (formError != null) {
                        Text(formError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            if (primaryAddress.trim().length < 3 || city.trim().length < 2) {
                                formError = "Enter a valid address and city"
                            } else {
                                formError = null
                                onSaveAcademySettings(
                                    instituteName, primaryAddress, city, landmark, timings, supportPhone, supportEmail
                                )
                                onDismiss()
                            }
                        },
                        enabled = canEditOwnerStudio,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_academy_address_button")
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_save))
                    }
                }

                1 -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = isCreatingNewCourse,
                                onClick = {
                                    isCreatingNewCourse = true
                                    editingCourseId = "course_${System.currentTimeMillis()}"
                                },
                                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.owner_add_course)) }
                            )
                        }
                        items(courses, key = { it.id }) { course ->
                            FilterChip(
                                selected = !isCreatingNewCourse && editingCourseId == course.id,
                                onClick = {
                                    isCreatingNewCourse = false
                                    editingCourseId = course.id
                                },
                                label = { Text(course.title.take(18)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = courseTitle,
                        onValueChange = { courseTitle = it },
                        label = { Text(stringResource(R.string.owner_course_title)) },
                        enabled = canEditOwnerStudio,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_course_title_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = mentorName,
                            onValueChange = { mentorName = it },
                            label = { Text(stringResource(R.string.owner_course_mentor)) },
                            enabled = canEditOwnerStudio,
                            singleLine = true,
                            modifier = Modifier.weight(1.3f).testTag("owner_course_mentor_input")
                        )
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text(stringResource(R.string.owner_course_category)) },
                            enabled = canEditOwnerStudio,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val isFreeSelected = (priceInrText.toLongOrNull() ?: 0L) == 0L
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = isFreeSelected,
                            onClick = { if (canEditOwnerStudio) priceInrText = "0" },
                            label = { Text(stringResource(R.string.course_tier_free)) },
                            modifier = Modifier.testTag("owner_course_free_chip")
                        )
                        FilterChip(
                            selected = !isFreeSelected,
                            onClick = {
                                if (canEditOwnerStudio && (priceInrText.toLongOrNull() ?: 0L) == 0L) {
                                    priceInrText = "499"
                                }
                            },
                            label = { Text(stringResource(R.string.course_tier_paid)) },
                            modifier = Modifier.testTag("owner_course_paid_chip")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = priceInrText,
                            onValueChange = { priceInrText = it.filter { c -> c.isDigit() }.take(6) },
                            label = { Text(stringResource(R.string.owner_course_price)) },
                            enabled = canEditOwnerStudio,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_course_price_input")
                        )
                        OutlinedTextField(
                            value = totalHoursText,
                            onValueChange = { totalHoursText = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text(stringResource(R.string.owner_course_hours)) },
                            enabled = canEditOwnerStudio,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = courseAddress,
                        onValueChange = { courseAddress = it },
                        label = { Text(stringResource(R.string.owner_course_address)) },
                        enabled = canEditOwnerStudio,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("owner_course_address_input")
                    )

                    OutlinedTextField(
                        value = scheduleLabel,
                        onValueChange = { scheduleLabel = it },
                        label = { Text(stringResource(R.string.owner_course_schedule)) },
                        enabled = canEditOwnerStudio,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.owner_course_desc)) },
                        enabled = canEditOwnerStudio,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("owner_course_desc_input")
                    )

                    OutlinedTextField(
                        value = liveTestTitle,
                        onValueChange = { liveTestTitle = it },
                        label = { Text(stringResource(R.string.owner_course_live_test_title)) },
                        enabled = canEditOwnerStudio,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = liveVideoPrompt,
                        onValueChange = { liveVideoPrompt = it },
                        label = { Text(stringResource(R.string.owner_course_live_prompt)) },
                        enabled = canEditOwnerStudio,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (formError != null) {
                        Text(formError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            val price = priceInrText.toLongOrNull() ?: 0L
                            val hours = (totalHoursText.toLongOrNull() ?: 10L).coerceAtLeast(1L)
                            when {
                                courseTitle.trim().length < 3 -> formError = "Course title must be at least 3 characters"
                                mentorName.trim().length < 2 -> formError = "Teacher name is required"
                                courseAddress.trim().length < 3 -> formError = "Course address must be at least 3 characters"
                                description.trim().length < 5 -> formError = "Course description must be at least 5 characters"
                                else -> {
                                    formError = null
                                    onSaveCourseConfig(
                                        editingCourseId,
                                        courseTitle,
                                        mentorName,
                                        category.ifBlank { "General" },
                                        price,
                                        hours,
                                        courseAddress,
                                        scheduleLabel.ifBlank { "Mon–Fri • 6:30 PM IST" },
                                        description,
                                        liveTestTitle,
                                        liveVideoPrompt
                                    )
                                    onDismiss()
                                }
                            }
                        },
                        enabled = canEditOwnerStudio,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_owner_course_button")
                    ) {
                        Text(
                            if (isCreatingNewCourse) stringResource(R.string.create_course_action)
                            else stringResource(R.string.action_save)
                        )
                    }
                }

                2 -> {
                    if (applications.isEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.owner_no_teacher_apps),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        applications.forEach { app ->
                            var note by remember(app.id) { mutableStateOf(app.reviewerNote) }
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Filled.VerifiedUser,
                                                contentDescription = null,
                                                tint = if (app.status == "APPROVED") EmeraldSuccess else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(app.fullName, style = MaterialTheme.typography.titleMedium)
                                        }
                                        Text(
                                            text = app.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (app.status == "APPROVED") EmeraldSuccess else MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Text(
                                        text = "${app.subjectExpertise} • ${app.qualification} • ${app.experienceYears} yrs • ${app.teachingMode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${stringResource(R.string.course_address_label)}: ${app.preferredCenterAddress}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(app.bio, style = MaterialTheme.typography.bodySmall)

                                    if (canEditOwnerStudio) {
                                        HorizontalDivider()
                                        OutlinedTextField(
                                            value = note,
                                            onValueChange = { note = it },
                                            label = { Text(stringResource(R.string.owner_reviewer_note)) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onReviewTeacherApplication(app.userId, false, note) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(stringResource(R.string.owner_reject_btn))
                                            }
                                            Button(
                                                onClick = { onReviewTeacherApplication(app.userId, true, note) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(stringResource(R.string.owner_approve_btn))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
