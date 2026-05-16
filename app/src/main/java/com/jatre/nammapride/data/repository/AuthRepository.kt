package com.jatre.nammapride.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.jatre.nammapride.data.model.UserProfile
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val currentUid: String?
        get() = auth.currentUser?.uid

    val isLoggedIn: Boolean
        get() = auth.currentUser != null

    suspend fun login(email: String, password: String): UserProfile {
        require(email.isNotBlank()) { "Email is required" }
        require(password.length >= 6) { "Password must be at least 6 characters" }
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        return ensureUserDocument(
            uid = result.user?.uid.orEmpty(),
            name = result.user?.displayName.orEmpty(),
            email = result.user?.email ?: email.trim()
        )
    }

    suspend fun signup(name: String, email: String, password: String): UserProfile {
        require(name.isNotBlank()) { "Name is required" }
        require(email.isNotBlank()) { "Email is required" }
        require(password.length >= 6) { "Password must be at least 6 characters" }
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        return ensureUserDocument(result.user?.uid.orEmpty(), name.trim(), email.trim())
    }

    suspend fun loginWithGoogle(idToken: String): UserProfile {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result = auth.signInWithCredential(credential).await()
        val firebaseUser = result.user ?: error("Google authentication failed")
        return ensureUserDocument(
            uid = firebaseUser.uid,
            name = firebaseUser.displayName.orEmpty(),
            email = firebaseUser.email.orEmpty()
        )
    }

    suspend fun loadProfile(): UserProfile? {
        val uid = currentUid ?: return null
        return firestore.collection("Users").document(uid).get().await().toObject(UserProfile::class.java)
    }

    suspend fun savePreferences(language: String) {
        val uid = currentUid ?: error("Login required")
        firestore.collection("Users").document(uid).update("preferredLanguage", language).await()
    }

    suspend fun saveStory(storyId: String) {
        val uid = currentUid ?: error("Login required")
        firestore.collection("Users").document(uid)
            .update("savedStories", com.google.firebase.firestore.FieldValue.arrayUnion(storyId))
            .await()
    }

    suspend fun saveEvent(eventId: String) {
        val uid = currentUid ?: error("Login required")
        firestore.collection("Users").document(uid)
            .update("savedEvents", com.google.firebase.firestore.FieldValue.arrayUnion(eventId))
            .await()
    }

    fun logout() {
        auth.signOut()
    }

    private suspend fun ensureUserDocument(uid: String, name: String, email: String): UserProfile {
        require(uid.isNotBlank()) { "Missing user id" }
        val ref = firestore.collection("Users").document(uid)
        val existing = ref.get().await()
        if (existing.exists()) {
            return existing.toObject(UserProfile::class.java) ?: UserProfile(uid = uid, name = name, email = email)
        }
        val profile = UserProfile(uid = uid, name = name.ifBlank { "Jatre Guest" }, email = email)
        ref.set(profile).await()
        return profile
    }
}
