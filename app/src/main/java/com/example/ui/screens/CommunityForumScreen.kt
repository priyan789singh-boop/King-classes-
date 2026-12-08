package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Course
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.data.model.KingClassesCatalog
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState

enum class ForumFilter {
    ALL, PEER, MENTOR_QA
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityForumScreen(
    courses: List<Course> = KingClassesCatalog.courses,
    currentUserId: String,
    currentUserName: String,
    isGuest: Boolean,
    postsState: UiState<List<ForumPost>>,
    selectedPostId: String?,
    repliesState: UiState<List<ForumReply>>,
    onOpenPost: (String?) -> Unit,
    onCreatePost: (category: String, courseTag: String, title: String, body: String) -> Unit,
    onSendReply: (postId: String, mentorReply: Boolean, body: String) -> Unit,
    onToggleUpvote: (ForumPost) -> Unit,
    onSignInToSync: () -> Unit
) {
    var activeFilter by remember { mutableStateOf(ForumFilter.ALL) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val filteredPosts = remember(posts, activeFilter) {
        when (activeFilter) {
            ForumFilter.ALL -> posts
            ForumFilter.PEER -> posts.filter { it.category == "PEER" }
            ForumFilter.MENTOR_QA -> posts.filter { it.category == "MENTOR_QA" }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("forum_new_post_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.forum_new_post))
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
                    Text(
                        text = stringResource(R.string.forum_title),
                        style = MaterialTheme.typography.headlineMedium
                    )
                }

                if (isGuest) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.guest_forum_notice),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Button(
                                    onClick = onSignInToSync,
                                    modifier = Modifier.testTag("forum_guest_sign_in_button")
                                ) {
                                    Text(stringResource(R.string.guest_sync_cta))
                                }
                            }
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = activeFilter == ForumFilter.ALL,
                                onClick = { activeFilter = ForumFilter.ALL },
                                label = { Text(stringResource(R.string.forum_filter_all)) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = activeFilter == ForumFilter.PEER,
                                onClick = { activeFilter = ForumFilter.PEER },
                                label = { Text(stringResource(R.string.forum_filter_peer)) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = activeFilter == ForumFilter.MENTOR_QA,
                                onClick = { activeFilter = ForumFilter.MENTOR_QA },
                                label = { Text(stringResource(R.string.forum_filter_mentor)) }
                            )
                        }
                    }
                }

                if (filteredPosts.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.forum_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(filteredPosts, key = { it.id }) { post ->
                        ForumPostCard(
                            post = post,
                            isUpvoted = post.upvotedBy.contains(currentUserId),
                            onClick = { onOpenPost(post.id) },
                            onUpvote = { onToggleUpvote(post) }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateForumPostDialog(
            courses = courses,
            onDismiss = { showCreateDialog = false },
            onSubmit = { category, tag, title, body ->
                onCreatePost(category, tag, title, body)
                showCreateDialog = false
            }
        )
    }

    val activePost = posts.firstOrNull { it.id == selectedPostId }
    if (activePost != null) {
        val replies = (repliesState as? UiState.Success)?.data.orEmpty()
        ModalBottomSheet(
            onDismissRequest = { onOpenPost(null) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ForumThreadSheetContent(
                post = activePost,
                replies = replies,
                onClose = { onOpenPost(null) },
                onSendReply = { mentorBadge, body ->
                    onSendReply(activePost.id, mentorBadge, body)
                }
            )
        }
    }
}

@Composable
private fun ForumPostCard(
    post: ForumPost,
    isUpvoted: Boolean,
    onClick: () -> Unit,
    onUpvote: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (post.category == "MENTOR_QA") {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = if (post.category == "MENTOR_QA") stringResource(R.string.forum_filter_mentor) else stringResource(R.string.forum_filter_peer),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = post.courseTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = post.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = post.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = post.authorName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clickable(onClick = onUpvote)
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ThumbUp,
                            contentDescription = "Upvote",
                            tint = if (isUpvoted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${post.upvoteCount}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubbleOutline,
                            contentDescription = "Replies",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${post.replyCount}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateForumPostDialog(
    courses: List<Course>,
    onDismiss: () -> Unit,
    onSubmit: (category: String, courseTag: String, title: String, body: String) -> Unit
) {
    var category by remember { mutableStateOf("MENTOR_QA") }
    var courseTag by remember(courses) { mutableStateOf(courses.firstOrNull()?.category ?: "Android") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.forum_new_post)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = category == "MENTOR_QA",
                        onClick = { category = "MENTOR_QA" },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text(stringResource(R.string.forum_filter_mentor), maxLines = 1)
                    }
                    SegmentedButton(
                        selected = category == "PEER",
                        onClick = { category = "PEER" },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text(stringResource(R.string.forum_filter_peer), maxLines = 1)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(courses, key = { it.id }) { course ->
                        FilterChip(
                            selected = courseTag == course.category,
                            onClick = { courseTag = course.category },
                            label = { Text(course.category) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.forum_post_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(stringResource(R.string.forum_post_body)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length >= 3 && body.trim().length >= 5) {
                        onSubmit(category, courseTag, title.trim(), body.trim())
                    }
                },
                modifier = Modifier.testTag("submit_forum_post_button")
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

@Composable
private fun ForumThreadSheetContent(
    post: ForumPost,
    replies: List<ForumReply>,
    onClose: () -> Unit,
    onSendReply: (mentorReply: Boolean, body: String) -> Unit
) {
    var replyText by remember { mutableStateOf("") }
    var asMentor by remember { mutableStateOf(false) }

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
            Text(post.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
            }
        }
        Text(
            text = "${post.authorName} • ${post.courseTag}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(post.body, style = MaterialTheme.typography.bodyLarge)

        HorizontalDivider()

        replies.forEach { reply ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (reply.mentorReply) {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = reply.authorName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (reply.mentorReply) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = stringResource(R.string.forum_mentor_badge),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.forum_mentor_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(reply.body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.forum_mentor_badge), style = MaterialTheme.typography.labelMedium)
            Switch(checked = asMentor, onCheckedChange = { asMentor = it })
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = replyText,
                onValueChange = { replyText = it },
                placeholder = { Text(stringResource(R.string.forum_reply_hint)) },
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (replyText.isNotBlank()) {
                        onSendReply(asMentor, replyText)
                        replyText = ""
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.forum_send_reply))
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
