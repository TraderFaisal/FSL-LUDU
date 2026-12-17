package com.example.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

private const val TAG = "FirestoreError"

fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?
): FirestoreErrorInfo {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerInfos = JSONArray()
    user?.providerData?.forEach { info ->
        providerInfos.put(
            JSONObject().apply {
                put("providerId", info.providerId)
                put("displayName", info.displayName ?: "")
                put("email", info.email ?: "")
                put("photoUrl", info.photoUrl?.toString() ?: "")
            }
        )
    }

    val firestoreCode = (error as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"
    val json = JSONObject().apply {
        put("error", error.message ?: error.javaClass.simpleName)
        put("code", firestoreCode)
        put("operationType", operationType.value)
        put("path", path ?: "")
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: "")
                put("email", user?.email ?: "")
                put("emailVerified", user?.isEmailVerified ?: false)
                put("providerInfo", providerInfos)
            }
        )
    }
    Log.e(TAG, "Firestore Error [${operationType.value}] at $path: $json", error)
    return FirestoreErrorInfo(
        message = error.localizedMessage ?: "Firestore operation failed ($firestoreCode)",
        code = firestoreCode,
        operationType = operationType,
        path = path
    )
}

data class FirestoreErrorInfo(
    val message: String,
    val code: String,
    val operationType: OperationType,
    val path: String?
)
