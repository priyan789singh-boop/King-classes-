package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Course
import com.example.data.model.KingClassesCatalog
import com.example.data.model.LectureNote
import com.example.ui.viewmodel.UiState

@Composable
fun LectureNotesScreen(
    courses: List<Course> = KingClassesCatalog.courses,
    notesState: UiState<List<LectureNote>>,
    onBack: () -> Unit,
    onCreateNote: (Course, String, String, Boolean, Boolean) -> Unit,
    onUpdateNote: (String, String, String, Boolean, Boolean) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    BackHandler { onBack() }

    var offlineOnly by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<LectureNote?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val filteredNotes = remember(notes, offlineOnly) {
        if (offlineOnly) notes.filter { it.offlineSaved } else notes
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("add_note_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.notes_new_title))
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = stringResource(R.string.notes_title),
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !offlineOnly,
                            onClick = { offlineOnly = false },
                            label = { Text(stringResource(R.string.filter_all)) }
                        )
                        FilterChip(
                            selected = offlineOnly,
                            onClick = { offlineOnly = true },
                            label = { Text(stringResource(R.string.filter_offline)) }
                        )
                    }
                }

                if (filteredNotes.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.notes_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(filteredNotes, key = { it.id }) { note ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingNote = note }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.courseTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = note.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row {
                                        if (note.offlineSaved) {
                                            Icon(
                                                Icons.Filled.CloudDone,
                                                contentDescription = stringResource(R.string.badge_offline_ready),
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.padding(8.dp).size(20.dp)
                                            )
                                        }
                                        IconButton(onClick = {
                                            onUpdateNote(
                                                note.id,
                                                note.title,
                                                note.content,
                                                note.offlineSaved,
                                                !note.bookmarked
                                            )
                                        }) {
                                            Icon(
                                                imageVector = if (note.bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                                contentDescription = "Bookmark",
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        IconButton(onClick = { onDeleteNote(note.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete note")
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = note.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NoteEditorDialog(
            courses = courses,
            initialNote = null,
            onDismiss = { showCreateDialog = false },
            onSave = { course, title, content, offline, bookmarked ->
                onCreateNote(course, title, content, offline, bookmarked)
                showCreateDialog = false
            }
        )
    }

    val toEdit = editingNote
    if (toEdit != null) {
        NoteEditorDialog(
            courses = courses,
            initialNote = toEdit,
            onDismiss = { editingNote = null },
            onSave = { _, title, content, offline, bookmarked ->
                onUpdateNote(toEdit.id, title, content, offline, bookmarked)
                editingNote = null
            }
        )
    }
}

@Composable
private fun NoteEditorDialog(
    courses: List<Course>,
    initialNote: LectureNote?,
    onDismiss: () -> Unit,
    onSave: (Course, String, String, Boolean, Boolean) -> Unit
) {
    var selectedCourse by remember(courses, initialNote) {
        mutableStateOf(
            courses.firstOrNull { it.id == initialNote?.courseId }
                ?: courses.firstOrNull()
                ?: KingClassesCatalog.courses.first()
        )
    }
    var title by remember { mutableStateOf(initialNote?.title ?: "") }
    var content by remember { mutableStateOf(initialNote?.content ?: "") }
    var offlineSaved by remember { mutableStateOf(initialNote?.offlineSaved ?: true) }
    var bookmarked by remember { mutableStateOf(initialNote?.bookmarked ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notes_new_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initialNote == null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(courses, key = { it.id }) { course ->
                            FilterChip(
                                selected = selectedCourse.id == course.id,
                                onClick = { selectedCourse = course },
                                label = { Text(course.title.substringBefore(" ")) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.notes_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.notes_field_content)) },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.notes_offline_toggle), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = offlineSaved, onCheckedChange = { offlineSaved = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        onSave(selectedCourse, title, content, offlineSaved, bookmarked)
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
