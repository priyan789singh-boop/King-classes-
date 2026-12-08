package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.Course
import com.example.data.model.KingClassesCatalog
import com.example.data.model.TestAttempt
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun LiveVideoStudioScreen(
    courses: List<Course> = KingClassesCatalog.courses,
    initialCourse: Course?,
    testAttemptsState: UiState<List<TestAttempt>>,
    onSubmitTestAttempt: (Course, Long, Long, Boolean, String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var studioMode by remember { mutableIntStateOf(if (initialCourse != null) 1 else 0) }
    var selectedCourse by remember(initialCourse, courses) {
        mutableStateOf(
            initialCourse?.let { cur -> courses.firstOrNull { it.id == cur.id } ?: cur }
                ?: courses.firstOrNull()
                ?: KingClassesCatalog.courses.first()
        )
    }

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermissions = results[Manifest.permission.CAMERA] == true &&
            results[Manifest.permission.RECORD_AUDIO] == true
    }

    var useFrontCamera by remember { mutableStateOf(true) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var lastRecordedPath by remember { mutableStateOf("") }
    var playbackVideoFile by remember { mutableStateOf<File?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val recordingsDir = remember(context) {
        File(context.filesDir, "recordings").apply { mkdirs() }
    }
    var savedClips by remember(recordingsDir) {
        mutableStateOf(
            recordingsDir.listFiles()
                ?.filter { it.extension == "mp4" && it.length() > 0L }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
        )
    }

    // Live Test Quiz answers
    val selectedAnswers = remember(selectedCourse.id) { mutableStateMapOf<String, Int>() }
    var testSubmittedScore by remember(selectedCourse.id) { mutableStateOf<Long?>(null) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (true) {
                delay(1000L)
                recordingSeconds += 1L
            }
        } else {
            recordingSeconds = 0L
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
        }
    }

    fun startVideoRecording() {
        val videoCapture = videoCaptureRef ?: return
        val outFile = File(recordingsDir, "king_live_${System.currentTimeMillis()}.mp4")
        val outputOptions = FileOutputOptions.Builder(outFile).build()
        val hasAudioPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        var pending = videoCapture.output.prepareRecording(context, outputOptions)
        if (hasAudioPerm) {
            pending = pending.withAudioEnabled()
        }
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    isRecording = true
                    cameraError = null
                }
                is VideoRecordEvent.Finalize -> {
                    isRecording = false
                    activeRecording = null
                    if (!event.hasError()) {
                        lastRecordedPath = outFile.absolutePath
                        savedClips = recordingsDir.listFiles()
                            ?.filter { it.extension == "mp4" && it.length() > 0L }
                            ?.sortedByDescending { it.lastModified() }
                            .orEmpty()
                    } else {
                        cameraError = "Recording error (${event.error})"
                    }
                }
            }
        }
    }

    fun stopVideoRecording() {
        activeRecording?.stop()
        activeRecording = null
    }

    val attempts = (testAttemptsState as? UiState.Success)?.data.orEmpty()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.studio_title),
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = studioMode == 0,
                        onClick = { studioMode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("studio_mode_recorder_tab")
                    ) {
                        Text(stringResource(R.string.studio_mode_recorder))
                    }
                    SegmentedButton(
                        selected = studioMode == 1,
                        onClick = { studioMode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("studio_mode_test_tab")
                    ) {
                        Text(stringResource(R.string.studio_mode_live_test))
                    }
                }
            }

            // Camera Preview + Controls
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        if (!hasPermissions) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = stringResource(R.string.studio_permission_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = stringResource(R.string.studio_permission_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        permissionLauncher.launch(
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                        )
                                    },
                                    modifier = Modifier.testTag("grant_camera_permission_button")
                                ) {
                                    Text(stringResource(R.string.studio_grant_permission))
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(Color.Black)
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        PreviewView(ctx).apply {
                                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                        }
                                    },
                                    update = { previewView ->
                                        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                        cameraProviderFuture.addListener({
                                            try {
                                                val provider = cameraProviderFuture.get()
                                                val preview = Preview.Builder().build().also {
                                                    it.surfaceProvider = previewView.surfaceProvider
                                                }
                                                val recorder = Recorder.Builder()
                                                    .setQualitySelector(QualitySelector.from(Quality.SD))
                                                    .build()
                                                val videoCapture = VideoCapture.withOutput(recorder)
                                                videoCaptureRef = videoCapture
                                                val selector = if (useFrontCamera) {
                                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                                } else {
                                                    CameraSelector.DEFAULT_BACK_CAMERA
                                                }
                                                provider.unbindAll()
                                                provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                                            } catch (e: Exception) {
                                                cameraError = e.localizedMessage
                                            }
                                        }, ContextCompat.getMainExecutor(context))
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Live Recording Pill
                                if (isRecording) {
                                    Surface(
                                        color = LiveCrimson,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Filled.FiberManualRecord,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            val mm = recordingSeconds / 60L
                                            val ss = recordingSeconds % 60L
                                            Text(
                                                text = String.format(
                                                    Locale.US,
                                                    "%s %02d:%02d",
                                                    stringResource(R.string.studio_recording_live),
                                                    mm,
                                                    ss
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            if (cameraError != null) {
                                Text(
                                    text = cameraError ?: "",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }

                            Spacer(Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { useFrontCamera = !useFrontCamera },
                                    enabled = !isRecording
                                ) {
                                    Icon(Icons.Filled.Cameraswitch, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.studio_flip_camera))
                                }

                                Button(
                                    onClick = {
                                        if (isRecording) stopVideoRecording() else startVideoRecording()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRecording) LiveCrimson else MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("live_record_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (isRecording) stringResource(R.string.studio_stop_record)
                                        else stringResource(R.string.studio_start_record)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (studioMode == 1) {
                // Live Video Test Assessment Section
                item {
                    Text(
                        text = stringResource(R.string.studio_test_select_prompt),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(courses, key = { it.id }) { course ->
                            FilterChip(
                                selected = selectedCourse.id == course.id,
                                onClick = { selectedCourse = course },
                                label = { Text(course.title.substringBefore(" ")) }
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(selectedCourse.liveTestTitle, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(selectedCourse.liveVideoPrompt, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                items(selectedCourse.quizQuestions.size) { index ->
                    val question = selectedCourse.quizQuestions[index]
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.studio_test_question_progress,
                                    index + 1,
                                    selectedCourse.quizQuestions.size
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(question.prompt, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(8.dp))
                            question.options.forEachIndexed { optIdx, option ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedAnswers[question.id] = optIdx }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedAnswers[question.id] == optIdx,
                                        onClick = { selectedAnswers[question.id] = optIdx }
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(option, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                item {
                    if (testSubmittedScore != null) {
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.studio_test_score_result, testSubmittedScore ?: 0L),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (isRecording) stopVideoRecording()
                            val total = selectedCourse.quizQuestions.size.coerceAtLeast(1)
                            val correct = selectedCourse.quizQuestions.count { q ->
                                selectedAnswers[q.id] == q.correctIndex
                            }
                            val score = ((correct * 100L) / total).coerceIn(0L, 100L)
                            testSubmittedScore = score
                            onSubmitTestAttempt(
                                selectedCourse,
                                score,
                                recordingSeconds.coerceAtLeast(30L),
                                lastRecordedPath.isNotBlank(),
                                lastRecordedPath
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("submit_live_test_button")
                    ) {
                        Text(stringResource(R.string.studio_test_submit))
                    }
                }
            }

            // Saved Video Clips
            item {
                Text(
                    text = stringResource(R.string.studio_recordings_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (savedClips.isEmpty() && attempts.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.studio_no_recordings),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(savedClips, key = { it.absolutePath }) { clip ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { playbackVideoFile = clip }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(clip.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${(clip.length() / 1024L).coerceAtLeast(1L)} KB • MP4",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                items(attempts.take(5), key = { it.id }) { attempt ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(attempt.testTitle, style = MaterialTheme.typography.titleSmall)
                                Text(attempt.courseTitle, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "${attempt.scorePercent}%",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess
                            )
                        }
                    }
                }
            }
        }
    }

    val clipToPlay = playbackVideoFile
    if (clipToPlay != null) {
        AlertDialog(
            onDismissRequest = { playbackVideoFile = null },
            title = { Text(clipToPlay.name) },
            text = {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.fromFile(clipToPlay))
                            setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                            start()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = { playbackVideoFile = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
