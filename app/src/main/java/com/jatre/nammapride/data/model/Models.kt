package com.jatre.nammapride.data.model

import com.google.firebase.Timestamp

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val preferredLanguage: String = "English",
    val savedStories: List<String> = emptyList(),
    val savedEvents: List<String> = emptyList()
)

data class Event(
    val id: String = "",
    val title: String = "",
    val time: String = "",
    val location: String = "",
    val category: String = "",
    val description: String = "",
    val liveStatus: String = "upcoming",
    val startTimestamp: Timestamp? = null,
    val endTimestamp: Timestamp? = null
)

data class Story(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val audioUrl: String = "",
    val imageUrl: String = "",
    val category: String = ""
)

data class LostFoundItem(
    val id: String = "",
    val itemName: String = "",
    val imageUrl: String = "",
    val description: String = "",
    val status: String = "lost",
    val reportedBy: String = "",
    val timestamp: Timestamp = Timestamp.now()
)

data class Alert(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = "normal",
    val timestamp: Timestamp = Timestamp.now()
)
