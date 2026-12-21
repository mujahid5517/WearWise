package com.example.domain.model

data class CommunityPost(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val caption: String,
    val imageUrl: String,
    val imagePath: String,
    val createdAtMillis: Long
)

data class CommunityComment(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val text: String,
    val createdAtMillis: Long
)
