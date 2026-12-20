package com.example.presentation.community

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.community.CommunityRepository
import com.example.domain.model.CommunityComment
import com.example.domain.model.CommunityPost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CommunityUiState(
    val posts: List<CommunityPost> = emptyList(),
    val commentsByPost: Map<String, List<CommunityComment>> = emptyMap(),
    val likedPostIds: Set<String> = emptySet(),
    val expandedCommentPostIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val feedError: Boolean = false,
    val isPublishing: Boolean = false,
    val message: String? = null
)

class CommunityViewModel(private val repository: CommunityRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(CommunityUiState())
    val uiState = _uiState.asStateFlow()
    val currentUserUid: String get() = repository.currentUserUid
    private var feedJob: Job? = null

    fun startFeed() {
        if (feedJob?.isActive == true) return
        feedJob = viewModelScope.launch {
            repository.observeFeed()
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            feedError = true,
                            message = error.message ?: "Could not load the community feed."
                        )
                    }
                }
                .collect { posts ->
                    _uiState.update { it.copy(posts = posts, isLoading = false, feedError = false) }
                    try {
                        val likedIds = repository.getLikedPostIds(posts.map(CommunityPost::id))
                        _uiState.update { it.copy(likedPostIds = likedIds) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        _uiState.update {
                            it.copy(message = error.message ?: "Could not load your likes.")
                        }
                    }
                }
        }
    }

    fun retryFeed() {
        _uiState.update { it.copy(isLoading = true, feedError = false, message = null) }
        startFeed()
    }

    fun publish(uri: Uri, caption: String) {
        if (_uiState.value.isPublishing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPublishing = true, message = null) }
            try {
                repository.publish(uri, caption)
                _uiState.update { it.copy(isPublishing = false, message = "Your look was shared.") }
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(isPublishing = false) }
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(isPublishing = false, message = error.message ?: "Could not share this photo.")
                }
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            try {
                val photoRemoved = repository.deletePost(postId)
                _uiState.update {
                    it.copy(
                        message = if (photoRemoved) {
                            "Post deleted."
                        } else {
                            "Post deleted, but its photo could not be removed."
                        }
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(message = error.message ?: "Could not delete this post.")
                }
            }
        }
    }

    fun toggleLike(postId: String) {
        viewModelScope.launch {
            try {
                val liked = repository.toggleLike(postId)
                _uiState.update { state ->
                    state.copy(likedPostIds = if (liked) state.likedPostIds + postId else state.likedPostIds - postId)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(message = error.message ?: "Could not update like.") }
            }
        }
    }

    fun toggleComments(postId: String) {
        val expanded = postId in _uiState.value.expandedCommentPostIds
        _uiState.update { state ->
            state.copy(
                expandedCommentPostIds = if (expanded) state.expandedCommentPostIds - postId
                else state.expandedCommentPostIds + postId
            )
        }
        if (!expanded) loadComments(postId)
    }

    fun loadComments(postId: String) {
        viewModelScope.launch {
            try {
                val comments = repository.getComments(postId)
                _uiState.update { it.copy(commentsByPost = it.commentsByPost + (postId to comments)) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(message = error.message ?: "Could not load comments.") }
            }
        }
    }

    fun addComment(postId: String, text: String) {
        viewModelScope.launch {
            try {
                repository.addComment(postId, text)
                loadComments(postId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(message = error.message ?: "Could not add comment.") }
            }
        }
    }

    fun dismissMessage() = _uiState.update { it.copy(message = null) }
}
