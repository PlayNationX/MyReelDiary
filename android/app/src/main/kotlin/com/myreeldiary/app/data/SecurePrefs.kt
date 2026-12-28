package com.myreeldiary.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.myreeldiary.app.BuildConfig
import java.security.MessageDigest

class SecurePrefs(context: Context) {
    private val prefs: SharedPreferences = createPrefs(context)

    private fun createPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "reeldiary_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.getSharedPreferences("reeldiary_prefs_fallback", Context.MODE_PRIVATE)
        }
    }

    var githubRepo: String
        get() = prefs.getString("gh_repo", BuildConfig.DEFAULT_GITHUB_REPO)
            ?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_GITHUB_REPO
        set(value) = prefs.edit().putString("gh_repo", value.trim()).apply()

    var githubBranch: String
        get() = prefs.getString("gh_branch", BuildConfig.DEFAULT_GITHUB_BRANCH)
            ?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_GITHUB_BRANCH
        set(value) = prefs.edit().putString("gh_branch", value.trim()).apply()

    var githubToken: String
        get() = prefs.getString("gh_token", "") ?: ""
        set(value) = prefs.edit().putString("gh_token", value.trim()).apply()

    var autoSyncEnabled: Boolean
        get() = prefs.getBoolean("gh_auto_sync", true)
        set(value) = prefs.edit().putBoolean("gh_auto_sync", value).apply()

    var autoCheckUpdates: Boolean
        get() = prefs.getBoolean("gh_auto_update", true)
        set(value) = prefs.edit().putBoolean("gh_auto_update", value).apply()

    var lastSyncTs: Long
        get() = prefs.getLong("last_sync_ts", 0L)
        set(value) = prefs.edit().putLong("last_sync_ts", value).apply()

    var themeMode: AppThemeMode
        get() {
            val key = prefs.getString("theme_mode", AppThemeMode.DARK.key)
            return AppThemeMode.entries.find { it.key == key } ?: AppThemeMode.DARK
        }
        set(value) = prefs.edit().putString("theme_mode", value.key).apply()

    var viewMode: ViewMode
        get() = runCatching {
            ViewMode.valueOf(prefs.getString("view_mode", ViewMode.LIST.name) ?: ViewMode.LIST.name)
        }.getOrDefault(ViewMode.LIST)
        set(value) = prefs.edit().putString("view_mode", value.name).apply()

    var ratingDisplayMode: RatingDisplayMode
        get() {
            val key = prefs.getString("rating_display", RatingDisplayMode.NUMBER.key)
            return RatingDisplayMode.entries.find { it.key == key } ?: RatingDisplayMode.NUMBER
        }
        set(value) = prefs.edit().putString("rating_display", value.key).apply()

    var lockEnabled: Boolean
        get() = prefs.getBoolean("lock_enabled", false)
        set(value) = prefs.edit().putBoolean("lock_enabled", value).apply()

    var biometricEnabled: Boolean
        get() = prefs.getBoolean("bio_enabled", false)
        set(value) = prefs.edit().putBoolean("bio_enabled", value).apply()

    var pinHash: String
        get() = prefs.getString("pin_hash", "") ?: ""
        private set(value) = prefs.edit().putString("pin_hash", value).apply()

    fun setPin(pin: String) {
        pinHash = sha256(pin)
        lockEnabled = true
    }

    fun verifyPin(pin: String): Boolean = pinHash.isNotEmpty() && pinHash == sha256(pin)

    var moviesSha: String?
        get() = prefs.getString("gh_movies_sha", null)
        set(value) = prefs.edit().putString("gh_movies_sha", value).apply()

    var challengesSha: String?
        get() = prefs.getString("gh_challenges_sha", null)
        set(value) = prefs.edit().putString("gh_challenges_sha", value).apply()

    var pendingPush: Boolean
        get() = prefs.getBoolean("pending_push", false)
        set(value) = prefs.edit().putBoolean("pending_push", value).apply()

    var csvExports: Int
        get() = prefs.getInt("csv_exports", 0)
        set(value) = prefs.edit().putInt("csv_exports", value).apply()

    var dataImports: Int
        get() = prefs.getInt("data_imports", 0)
        set(value) = prefs.edit().putInt("data_imports", value).apply()

    var unlockedAchievements: Set<String>
        get() = prefs.getStringSet("unlocked_achievements_ever", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("unlocked_achievements_ever", value).apply()

    var seenAchievements: Set<String>
        get() = prefs.getStringSet("seen_achievements", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("seen_achievements", value).apply()

    fun getAnnualWatchGoal(year: Int): Int =
        prefs.getInt("annual_goal_$year", 100).coerceIn(1, 2000)

    fun setAnnualWatchGoal(year: Int, goal: Int) {
        prefs.edit().putInt("annual_goal_$year", goal.coerceIn(1, 2000)).apply()
    }

    companion object {
        fun sha256(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
