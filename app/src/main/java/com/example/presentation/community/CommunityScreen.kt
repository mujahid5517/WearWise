package com.example.presentation.community

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.CommunityComment
import com.example.domain.model.CommunityPost
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardElevated
import com.example.ui.theme.CoutureAmber
import com.example.ui.theme.DarkNavyBg
import com.example.ui.theme.RoyalElectricViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    viewModel: CommunityViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedPhoto by remember { mutableStateOf<Uri?>(null) }
    var caption by remember { mutableStateOf("") }
    var shareComposerExpanded by rememberSaveable { mutableStateOf(false) }
    var privacyDetailsExpanded by rememberSaveable { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedPhoto = uri
    }

    LaunchedEffect(viewModel) { viewModel.startFeed() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        if (message == "Your look was shared.") {
            selectedPhoto = null
            caption = ""
            shareComposerExpanded = false
            privacyDetailsExpanded = false
        }
        snackbarHostState.showSnackbar(message)
        viewModel.dismissMessage()
    }

    Scaffold(
        containerColor = DarkNavyBg,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkNavyBg)
                .padding(insets)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("STYLE COMMUNITY", color = CoutureAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Looks from the WearWise community", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    if (!shareComposerExpanded) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CardElevated),
                            border = BorderStroke(1.dp, CardBorder),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { shareComposerExpanded = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(RoyalElectricViolet),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                                }
                                Column(
                                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text("Share a look", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                    Text(
                                        if (selectedPhoto != null || caption.isNotBlank()) "Continue your draft"
                                        else "Choose a photo and add a caption",
                                        color = TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    } else {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CardElevated),
                            border = BorderStroke(1.dp, CardBorder),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Share a look",
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        enabled = !state.isPublishing,
                                        onClick = { shareComposerExpanded = false }
                                    ) { Text("Cancel") }
                                }
                                Text(
                                    "Choose a photo first. Then add a caption for the community.",
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )

                                val photo = selectedPhoto
                                if (photo == null) {
                                    Button(
                                        onClick = {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Image, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Choose photo")
                                    }
                                } else {
                                    AsyncImage(
                                        model = photo,
                                        contentDescription = "Selected community photo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 280.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CardBorder)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            enabled = !state.isPublishing,
                                            onClick = {
                                                photoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        ) { Text("Change photo") }
                                        TextButton(
                                            enabled = !state.isPublishing,
                                            onClick = {
                                                selectedPhoto = null
                                                caption = ""
                                                privacyDetailsExpanded = false
                                            }
                                        ) { Text("Remove photo") }
                                    }
                                    OutlinedTextField(
                                        value = caption,
                                        onValueChange = { if (it.length <= 500) caption = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Caption") },
                                        supportingText = { Text("${caption.length}/500") },
                                        minLines = 2,
                                        maxLines = 4,
                                        enabled = !state.isPublishing
                                    )
                                    TextButton(
                                        onClick = { privacyDetailsExpanded = !privacyDetailsExpanded },
                                        enabled = !state.isPublishing
                                    ) {
                                        Text("Who can see this?")
                                    }
                                    if (privacyDetailsExpanded) {
                                        Text(
                                            "Only signed-in members can access the feed. Photo URLs are public, so share only photos you are comfortable making public.",
                                            color = TextMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Button(
                                        enabled = caption.isNotBlank() && !state.isPublishing,
                                        onClick = { viewModel.publish(photo, caption.trim()) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        if (state.isPublishing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(if (state.isPublishing) "Posting…" else "Post")
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isLoading && state.posts.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = RoyalElectricViolet)
                        }
                    }
                } else if (state.feedError && state.posts.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CardElevated),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Could not load the community feed", color = TextPrimary, fontWeight = FontWeight.Bold)
                                Text("Check your connection and access settings, then retry.", color = TextSecondary)
                                Button(onClick = viewModel::retryFeed) { Text("Retry") }
                            }
                        }
                    }
                } else if (state.posts.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CardElevated),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("No looks shared yet", color = TextPrimary, fontWeight = FontWeight.Bold)
                                Text("Be the first to share an outfit with the community.", color = TextSecondary)
                            }
                        }
                    }
                } else {
                    items(state.posts, key = CommunityPost::id) { post ->
                        CommunityPostCard(
                            post = post,
                            comments = state.commentsByPost[post.id].orEmpty(),
                            liked = post.id in state.likedPostIds,
                            commentsExpanded = post.id in state.expandedCommentPostIds,
                            canDelete = post.authorUid == viewModel.currentUserUid,
                            onDelete = { viewModel.deletePost(post.id) },
                            onLike = { viewModel.toggleLike(post.id) },
                            onToggleComments = { viewModel.toggleComments(post.id) },
                            onAddComment = { text -> viewModel.addComment(post.id, text) },
                            onShare = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "${post.caption}\n${post.imageUrl}")
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share this look"))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityPostCard(
    post: CommunityPost,
    comments: List<CommunityComment>,
    liked: Boolean,
    commentsExpanded: Boolean,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onLike: () -> Unit,
    onToggleComments: () -> Unit,
    onAddComment: (String) -> Unit,
    onShare: () -> Unit
) {
    var commentText by remember(post.id) { mutableStateOf("") }
    var postMenuExpanded by remember(post.id) { mutableStateOf(false) }
    var showDeleteConfirmation by remember(post.id) { mutableStateOf(false) }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete this look?") },
            text = { Text("The post will be removed from the community feed. Its photo will also be deleted when cleanup succeeds.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel") }
            }
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardElevated),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(RoyalElectricViolet),
                    contentAlignment = Alignment.Center
                ) {
                    Text(post.authorName.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(post.authorName, color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(post.createdAtMillis)),
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
                if (canDelete) {
                    Box {
                        IconButton(onClick = { postMenuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Post options", tint = TextSecondary)
                        }
                        DropdownMenu(
                            expanded = postMenuExpanded,
                            onDismissRequest = { postMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Delete post") },
                                onClick = {
                                    postMenuExpanded = false
                                    showDeleteConfirmation = true
                                }
                            )
                        }
                    }
                }
            }
            AsyncImage(
                model = post.imageUrl,
                contentDescription = "Look shared by ${post.authorName}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).background(CardBorder)
            )
            Text(post.caption, color = TextPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onLike) {
                    Icon(
                        if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (liked) Color(0xFFE65370) else TextSecondary
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(if (liked) "Liked" else "Like")
                }
                TextButton(onClick = onToggleComments) { Text(if (commentsExpanded) "Hide comments" else "Comments") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = "Share post", tint = TextSecondary)
                }
            }
            if (commentsExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (comments.isEmpty()) {
                        Text("No comments yet.", color = TextMuted, fontSize = 12.sp)
                    } else {
                        comments.forEach { comment -> CommunityCommentRow(comment) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { if (it.length <= 300) commentText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Add a comment") },
                            maxLines = 2
                        )
                        IconButton(
                            enabled = commentText.isNotBlank(),
                            onClick = {
                                onAddComment(commentText)
                                commentText = ""
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment", tint = RoyalElectricViolet)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityCommentRow(comment: CommunityComment) {
    Column {
        Text(comment.authorName, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Text(comment.text, color = TextSecondary, fontSize = 13.sp)
    }
}
