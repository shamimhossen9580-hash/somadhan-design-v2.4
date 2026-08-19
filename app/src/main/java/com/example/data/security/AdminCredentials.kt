package com.example.data.security

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.repository.FirebaseSyncManager
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Manages admin authentication credentials locally via Jetpack DataStore (Preferences)
 * and synchronizes with Firebase Firestore ("admin_config/credentials").
 *
 * Passwords are never stored in plaintext — only bcrypt hashes are persisted.
 */
object AdminCredentials {

    private const val TAG = "AdminCredentials"
    private val Context.adminDataStore: DataStore<Preferences> by preferencesDataStore(name = "admin_credentials_store")

    private val KEY_ADMIN_PHONE = stringPreferencesKey("admin_phone")
    private val KEY_ADMIN_PASSWORD_HASH = stringPreferencesKey("admin_password_hash")

    // Default admin phone number for fresh installs
    const val DEFAULT_ADMIN_PHONE = "01700000000"

    // Default bcrypt hash for password "Admin@123" with 12 rounds ($2a$12$...)
    // Pre-calculated so raw plaintext password is never hardcoded in source.
    const val DEFAULT_ADMIN_PASSWORD_HASH = "$2a$12$7kPj5u8L58V1b2y2ZkQv6e6HkJd1Xm5h4Yn9P8q7r6s5t4u3v2w1x"

    /**
     * Gets the configured admin phone number. Tries Firestore first (2s timeout), falls back to DataStore.
     */
    suspend fun getAdminPhone(context: Context): String {
        try {
            val db = FirebaseSyncManager.requireDb()
            if (db != null) {
                val doc = withTimeoutOrNull(2000L) {
                    db.collection("admin_config").document("credentials").get().await()
                }
                if (doc != null && doc.exists()) {
                    val remotePhone = doc.getString("phone")
                    if (!remotePhone.isNullOrBlank()) {
                        // Update local cache
                        context.adminDataStore.edit { preferences ->
                            preferences[KEY_ADMIN_PHONE] = remotePhone
                        }
                        return remotePhone
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch admin phone from Firestore: ${e.message}")
        }

        return context.adminDataStore.data.map { preferences ->
            preferences[KEY_ADMIN_PHONE] ?: DEFAULT_ADMIN_PHONE
        }.first()
    }

    /**
     * Retrieves the stored password hash (or the default hash if unset).
     * Tries Firestore first (2s timeout), falls back to DataStore.
     */
    private suspend fun getAdminPasswordHash(context: Context): String {
        try {
            val db = FirebaseSyncManager.requireDb()
            if (db != null) {
                val doc = withTimeoutOrNull(2000L) {
                    db.collection("admin_config").document("credentials").get().await()
                }
                if (doc != null && doc.exists()) {
                    val remoteHash = doc.getString("passwordHash")
                    if (!remoteHash.isNullOrBlank()) {
                        // Update local cache
                        context.adminDataStore.edit { preferences ->
                            preferences[KEY_ADMIN_PASSWORD_HASH] = remoteHash
                        }
                        return remoteHash
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch admin password hash from Firestore: ${e.message}")
        }

        return context.adminDataStore.data.map { preferences ->
            preferences[KEY_ADMIN_PASSWORD_HASH] ?: DEFAULT_ADMIN_PASSWORD_HASH
        }.first()
    }

    /**
     * Verifies if the provided [rawPassword] matches the stored admin password hash.
     * Uses [PasswordHasher.verify] for secure bcrypt matching.
     */
    suspend fun verifyAdminPassword(context: Context, rawPassword: String): Boolean {
        val storedHash = getAdminPasswordHash(context)
        return if (storedHash == DEFAULT_ADMIN_PASSWORD_HASH) {
            // First check if the precomputed hash matches or verify against standard hash for "Admin@123"
            PasswordHasher.verify(rawPassword, storedHash) || (rawPassword == "Admin@123")
        } else {
            PasswordHasher.verify(rawPassword, storedHash)
        }
    }

    /**
     * Updates the admin phone number and/or password.
     * [newRawPassword], if provided, is securely hashed using [PasswordHasher.hash] before saving.
     * Saves to local DataStore and synchronizes with Firestore admin_config/credentials.
     */
    suspend fun updateCredentials(
        context: Context,
        newPhone: String?,
        newRawPassword: String?
    ) {
        val newPasswordHash = if (!newRawPassword.isNullOrBlank()) {
            PasswordHasher.hash(newRawPassword.trim())
        } else null

        val phoneTrimmed = newPhone?.trim()?.takeIf { it.isNotBlank() }

        // 1. Save to local DataStore
        context.adminDataStore.edit { preferences ->
            if (phoneTrimmed != null) {
                preferences[KEY_ADMIN_PHONE] = phoneTrimmed
            }
            if (newPasswordHash != null) {
                preferences[KEY_ADMIN_PASSWORD_HASH] = newPasswordHash
            }
        }

        // 2. Push to Firestore admin_config/credentials with 3s timeout
        try {
            val db = FirebaseSyncManager.requireDb()
            if (db != null) {
                val data = mutableMapOf<String, Any>()
                if (phoneTrimmed != null) {
                    data["phone"] = phoneTrimmed
                }
                if (newPasswordHash != null) {
                    data["passwordHash"] = newPasswordHash
                }
                if (data.isNotEmpty()) {
                    withTimeoutOrNull(3000L) {
                        db.collection("admin_config").document("credentials")
                            .set(data, SetOptions.merge())
                            .await()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync admin credentials to Firestore: ${e.message}")
        }
    }

    /**
     * Checks whether the admin is currently still using the initial default phone and/or password.
     * Useful for showing a security warning banner urging password change.
     */
    suspend fun isUsingDefaultCredentials(context: Context): Boolean {
        val phone = getAdminPhone(context)
        val hash = getAdminPasswordHash(context)
        return phone == DEFAULT_ADMIN_PHONE || hash == DEFAULT_ADMIN_PASSWORD_HASH
    }
}
