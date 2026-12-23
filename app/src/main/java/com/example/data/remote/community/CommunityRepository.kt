package com.example.data.remote.community

import android.net.Uri
import com.example.domain.model.CommunityComment
import com.example.domain.model.CommunityPost
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

class CommunityRepository(
    private val auth: FirebaseAuth? = null,
    private val firestore: FirebaseFirestore? = null,
    private val photoStore: SupabaseCommunityPhotoStore? = null
) {
    private val posts get() = firestore?.collection(POSTS)
    val currentUserUid: String get() = auth?.currentUser?.uid.orEmpty()

    fun observeFeed(): Flow<List<CommunityPost>> = callbackFlow {
        val currentPosts = posts ?: run {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = currentPosts
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(FEED_PAGE_SIZE)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().mapNotNull { document ->
                    val createdAt = document.getTimestamp("createdAt")?.toDate()?.time ?: return@mapNotNull null
                    CommunityPost(
                        id = document.id,
                        authorUid = document.getString("authorUid").orEmpty(),
                        authorName = document.getString("authorName").orEmpty(),
                        caption = document.getString("caption").orEmpty(),
                        imageUrl = document.getString("imageUrl").orEmpty(),
                        imagePath = document.getString("imagePath").orEmpty(),
                        createdAtMillis = createdAt
                    )
                })
            }
        awaitClose { registration.remove() }
    }

    suspend fun publish(uri: Uri, caption: String): String {
        val user = auth?.currentUser ?: error("Sign in to share an outfit.")
        val currentPosts = posts ?: error("Firestore is not configured.")
        val currentPhotoStore = photoStore ?: error("Photo storage is not configured.")
        val cleanedCaption = caption.trim()
        require(cleanedCaption.isNotEmpty()) { "Write a caption before sharing." }
        require(cleanedCaption.length <= MAX_CAPTION_LENGTH) {
            "Caption must be $MAX_CAPTION_LENGTH characters or less."
        }

        val uploaded = currentPhotoStore.upload(uri)
        val name = user.displayName?.trim()?.take(MAX_AUTHOR_NAME_LENGTH)
            ?.takeIf(String::isNotBlank) ?: "WearWise member"
        val post = currentPosts.document()
        try {
            post.set(
                mapOf(
                    "authorUid" to user.uid,
                    "authorName" to name,
                    "caption" to cleanedCaption,
                    "imageUrl" to uploaded.publicUrl,
                    "imagePath" to uploaded.path,
                    "visibility" to VISIBILITY_PUBLIC,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (cancelled: CancellationException) {
            val cleanupError = withContext(NonCancellable) {
                runCatching { currentPhotoStore.delete(uploaded.path) }.exceptionOrNull()
            }
            cleanupError?.let(cancelled::addSuppressed)
            throw cancelled
        } catch (writeError: Exception) {
            val cleanupError = runCatching { currentPhotoStore.delete(uploaded.path) }.exceptionOrNull()
            if (cleanupError != null) {
                writeError.addSuppressed(cleanupError)
                throw IOException(
                    "The post was not saved, and the uploaded photo could not be removed.",
                    writeError
                )
            }
            throw writeError
        }
        return post.id
    }

    /** Removes the post's engagement data before deleting the parent and its public photo. */
    suspend fun deletePost(postId: String): Boolean {
        val user = auth?.currentUser ?: error("Sign in to delete a post.")
        val currentPosts = posts ?: return false
        val postRef = currentPosts.document(postId)
        val snapshot = postRef.get().await()
        require(snapshot.exists() && snapshot.getString("authorUid") == user.uid) {
            "You can only delete your own post."
        }

        val visibility = snapshot.getString("visibility")
        require(visibility == VISIBILITY_PUBLIC || visibility == VISIBILITY_DELETING) {
            "This post cannot be deleted in its current state."
        }
        val imagePath = snapshot.getString("imagePath").orEmpty()
        var deletionStarted = visibility == VISIBILITY_DELETING

        try {
            if (visibility == VISIBILITY_PUBLIC) {
                deletionStarted = true
                postRef.update(
                    mapOf(
                        "visibility" to VISIBILITY_DELETING,
                        "deletingAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            deleteSubcollectionInBatches(postRef.collection(LIKES))
            deleteSubcollectionInBatches(postRef.collection(COMMENTS))
            postRef.delete().await()
        } catch (cancelled: CancellationException) {
            val rollbackError = withContext(NonCancellable) {
                if (deletionStarted) runCatching { restorePublicPost(postRef) }.exceptionOrNull() else null
            }
            rollbackError?.let(cancelled::addSuppressed)
            throw cancelled
        } catch (error: Exception) {
            val rollbackError = withContext(NonCancellable) {
                if (deletionStarted) runCatching { restorePublicPost(postRef) }.exceptionOrNull() else null
            }
            if (rollbackError != null) {
                error.addSuppressed(rollbackError)
                throw IOException(
                    "Post cleanup failed and the post could not be restored to the feed.",
                    error
                )
            }
            throw error
        }

        return try {
            photoStore?.delete(imagePath)
            true
        } catch (cancelled: CancellationException) {
            val cleanupError = withContext(NonCancellable) {
                runCatching { photoStore?.delete(imagePath) }.exceptionOrNull()
            }
            cleanupError?.let(cancelled::addSuppressed)
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun deleteSubcollectionInBatches(collection: CollectionReference) {
        val currentFirestore = firestore ?: return
        while (true) {
            val documents = collection.limit(DELETE_BATCH_SIZE).get().await().documents
            if (documents.isEmpty()) return

            val batch = currentFirestore.batch()
            documents.forEach { document -> batch.delete(document.reference) }
            batch.commit().await()
        }
    }

    private suspend fun restorePublicPost(postRef: com.google.firebase.firestore.DocumentReference) {
        postRef.update(
            mapOf(
                "visibility" to VISIBILITY_PUBLIC,
                "deletingAt" to FieldValue.delete()
            )
        ).await()
    }

    suspend fun getLikedPostIds(postIds: List<String>): Set<String> {
        val uid = auth?.currentUser?.uid ?: return emptySet()
        val currentPosts = posts ?: return emptySet()
        return coroutineScope {
            postIds.distinct().take(FEED_PAGE_SIZE.toInt()).map { postId ->
                async {
                    postId to (currentPosts.document(postId).collection(LIKES).document(uid).get().await().exists())
                }
            }.awaitAll().filter { (_, liked) -> liked }.mapTo(mutableSetOf()) { (postId, _) -> postId }
        }
    }

    suspend fun toggleLike(postId: String): Boolean {
        val uid = auth?.currentUser?.uid ?: error("Sign in to like a post.")
        val currentPosts = posts ?: return false
        val currentFirestore = firestore ?: return false
        val postRef = currentPosts.document(postId)
        val likeRef = postRef.collection(LIKES).document(uid)
        return currentFirestore.runTransaction { transaction ->
            val postSnapshot = transaction.get(postRef)
            check(postSnapshot.exists() && postSnapshot.getString("visibility") == VISIBILITY_PUBLIC) {
                "This post is no longer available."
            }
            val existing = transaction.get(likeRef)
            if (existing.exists()) {
                transaction.delete(likeRef)
                false
            } else {
                transaction.set(
                    likeRef,
                    mapOf("uid" to uid, "createdAt" to FieldValue.serverTimestamp())
                )
                true
            }
        }.await()
    }

    suspend fun getComments(postId: String): List<CommunityComment> {
        val currentPosts = posts ?: return emptyList()
        require(auth?.currentUser != null) { "Sign in to view comments." }
        return currentPosts.document(postId).collection(COMMENTS)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(COMMENT_PAGE_SIZE)
            .get().await().documents.mapNotNull { document ->
                val createdAt = document.getTimestamp("createdAt")?.toDate()?.time ?: return@mapNotNull null
                CommunityComment(
                    id = document.id,
                    authorUid = document.getString("authorUid").orEmpty(),
                    authorName = document.getString("authorName").orEmpty(),
                    text = document.getString("text").orEmpty(),
                    createdAtMillis = createdAt
                )
            }
    }

    suspend fun addComment(postId: String, text: String) {
        val user = auth?.currentUser ?: error("Sign in to comment.")
        val currentPosts = posts ?: error("Firestore is not available.")
        val cleanedText = text.trim()
        require(cleanedText.isNotEmpty()) { "Write a comment first." }
        require(cleanedText.length <= MAX_COMMENT_LENGTH) {
            "Comment must be $MAX_COMMENT_LENGTH characters or less."
        }
        val name = user.displayName?.trim()?.take(MAX_AUTHOR_NAME_LENGTH)
            ?.takeIf(String::isNotBlank) ?: "WearWise member"
        currentPosts.document(postId).collection(COMMENTS).add(
            mapOf(
                "authorUid" to user.uid,
                "authorName" to name,
                "text" to cleanedText,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteComment(postId: String, commentId: String) {
        val uid = auth?.currentUser?.uid ?: error("Sign in to delete a comment.")
        val currentPosts = posts ?: return
        val commentRef = currentPosts.document(postId).collection(COMMENTS).document(commentId)
        val comment = commentRef.get().await()
        require(comment.getString("authorUid") == uid) { "You can only delete your own comment." }
        commentRef.delete().await()
    }

    companion object {
        const val POSTS = "community_posts"
        const val LIKES = "likes"
        const val COMMENTS = "comments"
        const val VISIBILITY_PUBLIC = "PUBLIC"
        const val VISIBILITY_DELETING = "DELETING"
        const val DELETE_BATCH_SIZE = 400L
        const val MAX_CAPTION_LENGTH = 500
        const val MAX_COMMENT_LENGTH = 300
        const val MAX_AUTHOR_NAME_LENGTH = 60
        const val FEED_PAGE_SIZE = 30L
        const val COMMENT_PAGE_SIZE = 50L
    }
}
