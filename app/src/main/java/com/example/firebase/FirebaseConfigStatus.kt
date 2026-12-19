package com.example.firebase

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

private const val TAG = "FirebaseConfigStatus"

/**
 * Represents the real runtime health of Firebase configuration in the APK.
 * Never invents fake credentials or masks invalid configuration.
 */
sealed interface FirebaseConfigState {
    val isAvailable: Boolean
    val isGoogleSignInReady: Boolean
    val userMessage: String

    data class Available(
        val projectId: String,
        val applicationId: String,
        val hasGoogleClientId: Boolean
    ) : FirebaseConfigState {
        override val isAvailable: Boolean = true
        override val isGoogleSignInReady: Boolean = hasGoogleClientId
        override val userMessage: String = if (hasGoogleClientId) {
            "Cloud sync and Google Sign-In are ready."
        } else {
            "Firebase is initialized, but Google Sign-In client ID (default_web_client_id) is missing."
        }
    }

    data class MissingConfig(
        val detail: String = "Google Sign-In and cloud sync are unavailable in this build because Firebase configuration is not included. You can still play immediately in Guest Mode."
    ) : FirebaseConfigState {
        override val isAvailable: Boolean = false
        override val isGoogleSignInReady: Boolean = false
        override val userMessage: String = detail
    }

    data class InvalidConfig(
        val reason: String
    ) : FirebaseConfigState {
        override val isAvailable: Boolean = false
        override val isGoogleSignInReady: Boolean = false
        override val userMessage: String =
            "Firebase configuration in this build appears invalid ($reason). You can continue playing in Guest Mode."
    }
}

object FirebaseConfigStatus {
    const val EXPECTED_PACKAGE_NAME = "com.aistudio.fslludo.kgzpx"

    @Volatile
    private var cachedState: FirebaseConfigState? = null

    fun current(context: Context): FirebaseConfigState {
        val cached = cachedState
        if (cached != null && cached.isAvailable && cached.isGoogleSignInReady) {
            return cached
        }
        return initializeSafely(context)
    }

    /**
     * Evaluates Firebase string resources and safely attempts [FirebaseApp.initializeApp]
     * without ever throwing or crashing when `app/google-services.json` is absent or corrupt.
     */
    fun initializeSafely(context: Context): FirebaseConfigState {
        val appContext = context.applicationContext
        val evaluated = evaluate(
            readStringRes = { name -> readStringResource(appContext, name) },
            isAppAlreadyInitialized = {
                runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)
            },
            initializeDefaultApp = {
                runCatching {
                    val existing = FirebaseApp.getApps(appContext)
                    if (existing.isNotEmpty()) {
                        existing.first()
                    } else {
                        FirebaseApp.initializeApp(appContext)
                    }
                }.getOrElse { err ->
                    Log.w(TAG, "FirebaseApp.initializeApp failed safely: ${err.message}")
                    throw err
                }
            },
            readActiveOptions = {
                runCatching {
                    val apps = FirebaseApp.getApps(appContext)
                    apps.firstOrNull()?.options
                }.getOrNull()
            }
        )
        cachedState = evaluated
        return evaluated
    }

    /**
     * Pure testable evaluator separating resource inspection from Android/Firebase globals.
     */
    internal fun evaluate(
        readStringRes: (String) -> String?,
        isAppAlreadyInitialized: () -> Boolean,
        initializeDefaultApp: () -> FirebaseApp?,
        readActiveOptions: () -> FirebaseOptions?
    ): FirebaseConfigState {
        val appIdRes = readStringRes("google_app_id")?.trim().orEmpty()
        val apiKeyRes = readStringRes("google_api_key")?.trim().orEmpty()
        val projectIdRes = readStringRes("project_id")?.trim().orEmpty()
        val webClientIdRes = readStringRes("default_web_client_id")?.trim().orEmpty()

        val activeOptions = if (isAppAlreadyInitialized()) readActiveOptions() else null

        val effectiveAppId = activeOptions?.applicationId?.trim().orEmpty().ifBlank { appIdRes }
        val effectiveApiKey = activeOptions?.apiKey?.trim().orEmpty().ifBlank { apiKeyRes }
        val effectiveProjectId = activeOptions?.projectId?.trim().orEmpty().ifBlank { projectIdRes }

        // If no config exists at all, report MissingConfig cleanly
        if (effectiveAppId.isBlank() && effectiveApiKey.isBlank() && effectiveProjectId.isBlank()) {
            return FirebaseConfigState.MissingConfig()
        }

        // Validate partial / placeholder / malformed values
        val invalidReason = validateOptionsValues(
            appId = effectiveAppId,
            apiKey = effectiveApiKey,
            projectId = effectiveProjectId
        )
        if (invalidReason != null) {
            return FirebaseConfigState.InvalidConfig(invalidReason)
        }

        // Ensure default FirebaseApp is initialized
        val app = try {
            if (isAppAlreadyInitialized()) {
                initializeDefaultApp()
            } else {
                initializeDefaultApp()
            }
        } catch (e: Exception) {
            return FirebaseConfigState.InvalidConfig(e.localizedMessage ?: e.javaClass.simpleName)
        }

        if (app == null && !isAppAlreadyInitialized()) {
            return FirebaseConfigState.MissingConfig()
        }

        val options = app?.options ?: readActiveOptions()
        val finalProjectId = options?.projectId?.trim().orEmpty().ifBlank { effectiveProjectId }
        val finalAppId = options?.applicationId?.trim().orEmpty().ifBlank { effectiveAppId }
        val hasValidClientId = webClientIdRes.isNotBlank() &&
            !isPlaceholderValue(webClientIdRes) &&
            webClientIdRes.contains(".apps.googleusercontent.com", ignoreCase = true)

        return FirebaseConfigState.Available(
            projectId = finalProjectId,
            applicationId = finalAppId,
            hasGoogleClientId = hasValidClientId
        )
    }

    internal fun validateOptionsValues(
        appId: String,
        apiKey: String,
        projectId: String
    ): String? {
        if (appId.isBlank()) return "missing google_app_id"
        if (apiKey.isBlank()) return "missing google_api_key"
        if (projectId.isBlank()) return "missing project_id"
        if (isPlaceholderValue(appId) || isPlaceholderValue(apiKey) || isPlaceholderValue(projectId)) {
            return "placeholder Firebase credentials detected"
        }
        if (!appId.contains(":android:")) {
            return "malformed google_app_id"
        }
        return null
    }

    internal fun isPlaceholderValue(value: String): Boolean {
        val lower = value.lowercase()
        return lower.contains("remixed-project") ||
            lower.contains("your_api_key") ||
            lower.contains("your-project") ||
            lower.contains("placeholder") ||
            lower.contains("example") ||
            lower == "null" ||
            lower == "todo"
    }

    fun isInitialized(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context.applicationContext).isNotEmpty() }.getOrDefault(false)

    fun resetCacheForTests() {
        cachedState = null
    }

    @SuppressLint("DiscouragedApi")
    fun readStringResource(context: Context, name: String): String? {
        val resId = context.resources.getIdentifier(name, "string", context.packageName)
        if (resId == 0) return null
        return runCatching { context.getString(resId) }.getOrNull()
    }
}
