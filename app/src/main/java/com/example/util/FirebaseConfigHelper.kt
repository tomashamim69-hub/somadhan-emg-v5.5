package com.example.util

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

object FirebaseConfigHelper {
    private const val TAG = "FirebaseConfigHelper"
    private const val PREF_NAME = "somadhan_firebase_config"
    private const val KEY_PROJECT_ID = "firebase_project_id"
    private const val KEY_API_KEY = "firebase_api_key"
    private const val KEY_APP_ID = "firebase_app_id"
    private const val KEY_STORAGE_BUCKET = "firebase_storage_bucket"

    const val DEFAULT_PROJECT_ID = "shomadhan-d2a56"
    const val DEFAULT_API_KEY = "AIzaSyBSRyq1O0ez-GJVRyHDhdn6dojCU-Bsr1M"
    const val DEFAULT_APP_ID = "com.aistudio.somadhan.bdapp"
    const val DEFAULT_STORAGE_BUCKET = "shomadhan-d2a56.firebasestorage.app"

    fun getSavedProjectId(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_PROJECT_ID, "")?.takeIf { it.isNotBlank() }
        if (saved != null && saved != "somadhan-cloud-bd") return saved
        return DEFAULT_PROJECT_ID
    }

    fun getSavedApiKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_API_KEY, "")?.takeIf { it.isNotBlank() }
        if (saved != null && saved != "AIzaSyBvSomadhanRealtimeFirestoreKey2026") return saved
        return DEFAULT_API_KEY
    }

    fun getSavedAppId(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_APP_ID, "")?.takeIf { it.isNotBlank() }
            ?: (try { FirebaseApp.getInstance().options.applicationId } catch (_: Exception) { null })
            ?: context.packageName.ifBlank { DEFAULT_APP_ID }
    }

    fun getSavedStorageBucket(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_STORAGE_BUCKET, "")?.takeIf { it.isNotBlank() }
        if (saved != null && !saved.contains("somadhan-cloud-bd")) return saved
        return DEFAULT_STORAGE_BUCKET
    }

    /**
     * Parses a google-services.json string and extracts (projectId, apiKey, appId, storageBucket)
     */
    fun parseGoogleServicesJson(jsonString: String): FirebaseOptionsData? {
        return try {
            val root = JSONObject(jsonString)
            val projectInfo = root.getJSONObject("project_info")
            val projectId = projectInfo.getString("project_id")
            val storageBucket = projectInfo.optString("storage_bucket", "$projectId.appspot.com")
            val clientArray = root.getJSONArray("client")
            if (clientArray.length() == 0) return null

            val clientObj = clientArray.getJSONObject(0)
            val clientInfo = clientObj.getJSONObject("client_info")
            val appId = clientInfo.getString("mobilesdk_app_id")

            val apiKeyArray = clientObj.getJSONArray("api_key")
            val apiKey = if (apiKeyArray.length() > 0) {
                apiKeyArray.getJSONObject(0).getString("current_key")
            } else DEFAULT_API_KEY

            FirebaseOptionsData(
                projectId = projectId,
                apiKey = apiKey,
                appId = appId,
                storageBucket = storageBucket
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse google-services.json: ${e.message}")
            null
        }
    }

    data class FirebaseOptionsData(
        val projectId: String,
        val apiKey: String,
        val appId: String,
        val storageBucket: String
    )

    fun saveAndReconfigure(
        context: Context,
        projectId: String,
        apiKey: String,
        appId: String = "",
        storageBucket: String = ""
    ): Boolean {
        val cleanProjectId = projectId.trim()
        val cleanApiKey = apiKey.trim().ifBlank { DEFAULT_API_KEY }
        val cleanAppId = appId.trim().ifBlank { context.packageName.ifBlank { DEFAULT_APP_ID } }
        val cleanBucket = storageBucket.trim().ifBlank { "$cleanProjectId.appspot.com" }

        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PROJECT_ID, cleanProjectId)
            .putString(KEY_API_KEY, cleanApiKey)
            .putString(KEY_APP_ID, cleanAppId)
            .putString(KEY_STORAGE_BUCKET, cleanBucket)
            .apply()

        return reinitFirebaseApp(context, cleanProjectId, cleanApiKey, cleanAppId, cleanBucket)
    }

    fun reinitFirebaseApp(
        context: Context,
        projectId: String,
        apiKey: String,
        appId: String,
        storageBucket: String
    ): Boolean {
        return try {
            val apps = FirebaseApp.getApps(context)
            for (app in apps) {
                try {
                    app.delete()
                } catch (_: Exception) {}
            }
            val options = FirebaseOptions.Builder()
                .setApplicationId(appId)
                .setApiKey(apiKey)
                .setProjectId(projectId)
                .setStorageBucket(storageBucket)
                .build()
            FirebaseApp.initializeApp(context, options)
            Log.d(TAG, "FirebaseApp successfully initialized for project: $projectId")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Reinit FirebaseApp failed: ${e.message}")
            false
        }
    }

    suspend fun testConnection(context: Context): Pair<Boolean, String> {
        return try {
            val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
            if (app == null) {
                return Pair(false, "FirebaseApp ইনিশিয়ালাইজ করা যায়নি")
            }
            val db = FirebaseFirestore.getInstance(app)
            val usersSnap = db.collection("users").limit(10).get().await()
            val problemsSnap = db.collection("problems").limit(10).get().await()
            val totalUsers = usersSnap.size()
            val totalProblems = problemsSnap.size()
            Pair(
                true,
                "সফলভাবে সংযুক্ত! প্রজেক্ট: ${app.options.projectId}\nFirestore ব্যবহারকারী পাওয়া গেছে: $totalUsers টি, সমস্যা/পোস্ট: $totalProblems টি"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Test connection failed: ${e.message}")
            val msg = e.localizedMessage ?: e.message ?: "সংযোগ ব্যর্থ হয়েছে"
            val help = if (msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
                "\n\nটিপস: Firebase Console -> Firestore Database -> Rules-এ গিয়ে rules allow read, write: if true; করা আছে কিনা নিশ্চিত করুন।"
            } else if (msg.contains("NOT_FOUND", ignoreCase = true) || msg.contains("database", ignoreCase = true)) {
                "\n\nটিপস: আপনার Firebase Console-এ Firestore Database তৈরি করা আছে কিনা নিশ্চিত করুন।"
            } else ""
            Pair(false, "$msg$help")
        }
    }
}
