package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * feed-service DTO'ları. Tek akış: type ∈ {announcement, poll, event}.
 * Ankette poll_options + my_vote_option_id dolu; etkinlikte event_* dolu.
 * Liste alanları nullable + orEmpty() ([[android]] Gson tuzağı).
 */
data class FeedItemDto(
    val id: String,
    val type: String,
    @SerializedName("author_id") val authorId: String,
    val title: String,
    val body: String? = null,
    @SerializedName("target_roles") val targetRoles: List<String>? = null,
    @SerializedName("target_classes") val targetClasses: List<Int>? = null,
    @SerializedName("faculty_id") val facultyId: String? = null,
    @SerializedName("department_id") val departmentId: String? = null,
    @SerializedName("event_location") val eventLocation: String? = null,
    @SerializedName("event_start") val eventStart: String? = null,
    @SerializedName("event_end") val eventEnd: String? = null,
    @SerializedName("media_id") val mediaId: String? = null,
    @SerializedName("poll_options") val pollOptions: List<PollOptionDto>? = null,
    @SerializedName("my_vote_option_id") val myVoteOptionId: String? = null,
    @SerializedName("created_at") val createdAt: String,
)

data class PollOptionDto(
    val id: String,
    val text: String,
    val votes: Int = 0,
)

// POST /feed/items — tür-özgü alanlar (backend schema doğrular).
data class CreateFeedItemRequest(
    val type: String,
    val title: String,
    val body: String? = null,
    @SerializedName("target_roles") val targetRoles: List<String> = emptyList(),
    @SerializedName("target_classes") val targetClasses: List<Int> = emptyList(),
    @SerializedName("faculty_id") val facultyId: String? = null,
    @SerializedName("department_id") val departmentId: String? = null,
    @SerializedName("poll_options") val pollOptions: List<String> = emptyList(),
    @SerializedName("event_location") val eventLocation: String? = null,
    @SerializedName("event_start") val eventStart: String? = null,
    @SerializedName("event_end") val eventEnd: String? = null,
    @SerializedName("media_id") val mediaId: String? = null,
)

// POST /feed/items/{id}/vote
data class VoteRequest(@SerializedName("option_id") val optionId: String)
