package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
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

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@IgnoreExtraProperties
data class AgentPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val selectedModel: String = "gemini-3.8-flash",
    val selectedTheme: String = "LIGHT",
    val providerMode: String = "GEMINI_FIREBASE",
    val customBaseUrl: String = "",
    val customModelId: String = "",
    val hideArrows: Boolean = false,
    val autoExecuteSensitive: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AgentRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val goal: String = "",
    val modelUsed: String = "gemini-3.8-flash",
    val status: String = "DONE",
    val stepsSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

class AgentRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun observePreferences(userId: String): Flow<AgentPreferences?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        AgentPreferences::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }

    suspend fun savePreferences(
        userId: String,
        selectedModel: String,
        hideArrows: Boolean,
        autoExecuteSensitive: Boolean,
        selectedTheme: String = "LIGHT",
        providerMode: String = "GEMINI_FIREBASE",
        customBaseUrl: String = "",
        customModelId: String = ""
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "selectedModel" to selectedModel,
                        "selectedTheme" to selectedTheme,
                        "providerMode" to providerMode,
                        "customBaseUrl" to customBaseUrl,
                        "customModelId" to customModelId,
                        "hideArrows" to hideArrows,
                        "autoExecuteSensitive" to autoExecuteSensitive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "selectedModel" to selectedModel,
                        "selectedTheme" to selectedTheme,
                        "providerMode" to providerMode,
                        "customBaseUrl" to customBaseUrl,
                        "customModelId" to customModelId,
                        "hideArrows" to hideArrows,
                        "autoExecuteSensitive" to autoExecuteSensitive,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeRuns(userId: String): Flow<List<AgentRun>> =
        db.collection("users").document(userId)
            .collection("runs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(25)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AgentRun::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    suspend fun recordRun(
        userId: String,
        goal: String,
        modelUsed: String,
        status: String,
        stepsSummary: String
    ): Result<String> {
        val docRef = db.collection("users").document(userId)
            .collection("runs")
            .document()
        val payload = mapOf(
            "userId" to userId,
            "goal" to goal.take(500),
            "modelUsed" to modelUsed,
            "status" to status,
            "stepsSummary" to stepsSummary.take(1000),
            "createdAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
