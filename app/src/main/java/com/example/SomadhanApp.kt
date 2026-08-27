package com.example

import android.app.Application
import android.util.Log
import com.example.data.database.AppDatabase
import com.example.data.repository.FirebaseSyncManager
import com.example.util.FirebaseConfigHelper
import com.example.util.OtpService
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class SomadhanApp : Application() {
    companion object {
        lateinit var instance: SomadhanApp
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        OtpService.init(this)
        initializeFirebase()

        // Attach local database immediately to start real-time Firestore synchronization
        try {
            val db = AppDatabase.getDatabase(this)
            FirebaseSyncManager.attachDatabase(db)
        } catch (e: Exception) {
            Log.w("SomadhanApp", "Error attaching database to FirebaseSyncManager: ${e.message}")
        }

        // Schedule background worker for instant job auto-expiry & soft-deletion
        try {
            com.example.worker.InstantJobExpiryWorker.schedulePeriodic(this)
            com.example.worker.InstantJobExpiryWorker.triggerImmediate(this)
        } catch (e: Exception) {
            Log.w("SomadhanApp", "Error scheduling InstantJobExpiryWorker: ${e.message}")
        }
    }

    private fun initializeFirebase() {
        try {
            val savedProjectId = FirebaseConfigHelper.getSavedProjectId(this)
            val savedApiKey = FirebaseConfigHelper.getSavedApiKey(this)
            val savedAppId = FirebaseConfigHelper.getSavedAppId(this)
            val savedBucket = FirebaseConfigHelper.getSavedStorageBucket(this)

            val existingApps = FirebaseApp.getApps(this)
            var needsInit = existingApps.isEmpty()

            if (!needsInit) {
                val currentProjectId = existingApps.firstOrNull()?.options?.projectId
                if (currentProjectId != savedProjectId) {
                    for (app in existingApps) {
                        try { app.delete() } catch (_: Exception) {}
                    }
                    needsInit = true
                }
            }

            if (needsInit) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId(savedAppId)
                    .setApiKey(savedApiKey)
                    .setProjectId(savedProjectId)
                    .setStorageBucket(savedBucket)
                    .build()
                FirebaseApp.initializeApp(this, options)
            }

            val projectId = try { FirebaseApp.getInstance().options.projectId } catch (_: Exception) { savedProjectId }
            Log.d("SomadhanApp", "FirebaseApp ready (project: $projectId)")
        } catch (e: Throwable) {
            Log.w("SomadhanApp", "FirebaseApp initialization: ${e.message}")
        }
    }
}

