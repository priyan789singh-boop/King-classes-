package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AcademySettings
import com.example.data.model.KingClassesCatalog
import com.example.data.model.PaymentTransaction
import com.example.data.model.TeacherApplication
import com.example.data.model.UserProfile
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppUserSettings
import com.example.data.preferences.ThemeMode
import com.example.notifications.StudyReminderScheduler
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profileState: UiState<UserProfile?>,
    transactionsState: UiState<List<PaymentTransaction>>,
    myTeacherApplicationState: UiState<TeacherApplication?> = UiState.Success(null),
    academySettings: AcademySettings = AcademySettings(),
    settings: AppUserSettings,
    isGuest: Boolean,
    canEditOwnerStudio: Boolean = false,
    isCloudOwner: Boolean = false,
    onUpdateReminderAndGoal: (goalMinutes: Long, hour: Int, minute: Int, enabled: Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onUpgradeWithGoogle: () -> Unit,
    onOpenTeacherJoin: () -> Unit = {},
    onOpenOwnerAddCourse: () -> Unit = {},
    onOpenOwnerStudio: (Int) -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val teacherApp = (myTeacherApplicationState as? UiState.Success)?.data

    var reminderEnabled by remember(profile?.reminderEnabled) {
        mutableStateOf(profile?.reminderEnabled ?: true)
    }
    var reminderHour by remember(profile?.reminderHour) {
        mutableIntStateOf((profile?.reminderHour ?: 20L).toInt())
    }
    var reminderMinute by remember(profile?.reminderMinute) {
        mutableIntStateOf((profile?.reminderMinute ?: 0L).toInt())
    }
    var dailyGoalFloat by remember(profile?.dailyGoalMinutes) {
        mutableFloatStateOf((profile?.dailyGoalMinutes ?: 60L).toFloat())
    }
    var showTimePicker by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            StudyReminderScheduler.sendImmediateTestReminder(
                context,
                (profile?.currentStreakDays ?: 1L).toInt(),
                dailyGoalFloat.roundToInt()
            )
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            // Profile Header Card
            item {
                val displayName = profile?.displayName?.ifBlank { "King Scholar" } ?: "King Scholar"
                val initials = displayName.split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                    .ifBlank { "KC" }

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(displayName, style = MaterialTheme.typography.titleLarge)
                                if (profile?.premiumMember == true) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.Filled.WorkspacePremium,
                                        contentDescription = "Premium Member",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (!profile?.email.isNullOrBlank()) {
                                Text(
                                    text = profile?.email ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${stringResource(R.string.dashboard_streak_days, profile?.currentStreakDays ?: 0L)} • ${stringResource(R.string.dashboard_tests_done, profile?.completedTestsCount ?: 0L)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (isGuest) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.guest_mode_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }
            }

            if (isGuest) {
                item {
                    Button(
                        onClick = onUpgradeWithGoogle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("profile_guest_google_sync_button")
                    ) {
                        Text(stringResource(R.string.guest_sync_cta))
                    }
                }
            }

            // Teacher Join Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.teacher_join_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            if (teacherApp != null) {
                                Text(
                                    text = when (teacherApp.status) {
                                        "APPROVED" -> stringResource(R.string.teacher_status_approved)
                                        "REJECTED" -> stringResource(R.string.teacher_status_rejected)
                                        else -> stringResource(R.string.teacher_status_pending)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (teacherApp.status == "APPROVED") EmeraldSuccess else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.teacher_join_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onOpenTeacherJoin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_teacher_join_button")
                        ) {
                            Text(
                                if (teacherApp == null) stringResource(R.string.teacher_apply_cta)
                                else stringResource(R.string.teacher_edit_cta)
                            )
                        }
                    }
                }
            }

            // Owner Course & Address Studio Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.owner_studio_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            if (isCloudOwner) {
                                Text(
                                    text = stringResource(R.string.owner_verified_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSuccess,
                                    fontWeight = FontWeight.Bold
                                )
                            } else if (canEditOwnerStudio) {
                                Text(
                                    text = stringResource(R.string.owner_preview_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${academySettings.instituteName}: ${academySettings.primaryAddress}, ${academySettings.city}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = stringResource(R.string.owner_studio_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (canEditOwnerStudio) {
                            Button(
                                onClick = onOpenOwnerAddCourse,
                                modifier = Modifier.fillMaxWidth().testTag("profile_add_course_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.add_course_action))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenOwnerStudio(0) },
                                modifier = Modifier.weight(1f).testTag("owner_edit_address_quick_button")
                            ) {
                                Text(stringResource(R.string.owner_tab_address), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenOwnerStudio(1) },
                                modifier = Modifier.weight(1f).testTag("owner_edit_courses_quick_button")
                            ) {
                                Text(stringResource(R.string.owner_tab_courses), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenOwnerStudio(2) },
                                modifier = Modifier.weight(1f).testTag("open_owner_studio_button")
                            ) {
                                Text(stringResource(R.string.owner_tab_teachers), maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Achievement Badges
            item {
                Text(
                    text = stringResource(R.string.profile_badges_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            item {
                val unlocked = profile?.unlockedBadges.orEmpty().toSet()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KingClassesCatalog.badges.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { badge ->
                                val isUnlocked = unlocked.contains(badge.id)
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (isUnlocked) {
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.EmojiEvents,
                                                contentDescription = null,
                                                tint = if (isUnlocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = badge.targetLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = badge.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = badge.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Personalized Study Reminders & Daily Target
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.profile_reminders_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.profile_reminder_enable), style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = reminderEnabled,
                                onCheckedChange = { reminderEnabled = it }
                            )
                        }

                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            enabled = reminderEnabled,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.profile_reminder_time, reminderHour, reminderMinute))
                        }

                        Text(
                            text = stringResource(R.string.profile_daily_goal, dailyGoalFloat.roundToInt()),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = dailyGoalFloat,
                            onValueChange = { dailyGoalFloat = it },
                            valueRange = 15f..240f,
                            steps = 14
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val goal = dailyGoalFloat.roundToInt().toLong()
                                    onUpdateReminderAndGoal(goal, reminderHour, reminderMinute, reminderEnabled)
                                    StudyReminderScheduler.scheduleDailyReminder(
                                        context = context,
                                        hour = reminderHour,
                                        minute = reminderMinute,
                                        enabled = reminderEnabled,
                                        streakDays = (profile?.currentStreakDays ?: 1L).toInt(),
                                        goalMinutes = goal.toInt()
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("save_reminder_button")
                            ) {
                                Text(stringResource(R.string.action_save))
                            }

                            FilledTonalButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        StudyReminderScheduler.sendImmediateTestReminder(
                                            context,
                                            (profile?.currentStreakDays ?: 1L).toInt(),
                                            dailyGoalFloat.roundToInt()
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("test_reminder_button")
                            ) {
                                Text(stringResource(R.string.profile_test_reminder))
                            }
                        }
                    }
                }
            }

            // Dark Mode & Multi-Language Localization
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.profile_appearance_title),
                            style = MaterialTheme.typography.titleMedium
                        )

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = settings.themeMode == ThemeMode.SYSTEM,
                                onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                                modifier = Modifier.testTag("theme_system_button")
                            ) {
                                Text(stringResource(R.string.theme_system), maxLines = 1)
                            }
                            SegmentedButton(
                                selected = settings.themeMode == ThemeMode.LIGHT,
                                onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                                modifier = Modifier.testTag("theme_light_button")
                            ) {
                                Text(stringResource(R.string.theme_light), maxLines = 1)
                            }
                            SegmentedButton(
                                selected = settings.themeMode == ThemeMode.DARK,
                                onClick = { onSetThemeMode(ThemeMode.DARK) },
                                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                                modifier = Modifier.testTag("theme_dark_button")
                            ) {
                                Text(stringResource(R.string.theme_dark), maxLines = 1)
                            }
                        }

                        Text(
                            text = stringResource(R.string.language_label),
                            style = MaterialTheme.typography.labelLarge
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = settings.language == lang,
                                    onClick = { onSetLanguage(lang) },
                                    label = { Text(lang.nativeLabel) },
                                    modifier = Modifier.testTag("lang_chip_${lang.code}")
                                )
                            }
                        }
                    }
                }
            }

            // Payment Receipts
            if (transactions.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.profile_transactions_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                items(transactions, key = { it.id }) { tx ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = EmeraldSuccess)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(tx.courseTitle, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${tx.method} • ${tx.maskedInstrument} • ${tx.referenceCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "₹${tx.amountInr}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess
                            )
                        }
                    }
                }
            }

            // Sign Out
            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.profile_sign_out))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.profile_reminders_title)) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                Button(onClick = {
                    reminderHour = pickerState.hour
                    reminderMinute = pickerState.minute
                    showTimePicker = false
                }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
