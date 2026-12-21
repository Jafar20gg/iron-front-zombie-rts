package com.example.game.data

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseSafety {
    private const val TAG = "FirebaseSafety"

    fun isAvailable(context: Context): Boolean {
        val appContext = context.applicationContext
        return try {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                true
            } else {
                val initialized = FirebaseApp.initializeApp(appContext)
                initialized != null && FirebaseApp.getApps(appContext).isNotEmpty()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Firebase unavailable; continuing in local offline mode: ${t.message}")
            false
        }
    }

    fun safeAuth(context: Context): FirebaseAuth? {
        if (!isAvailable(context)) return null
        return try {
            Firebase.auth
        } catch (t: Throwable) {
            Log.w(TAG, "Firebase Auth unavailable: ${t.message}")
            null
        }
    }

    fun safeFirestore(context: Context): FirebaseFirestore? {
        val appContext = context.applicationContext
        if (!isAvailable(appContext)) return null
        return try {
            val resId = appContext.resources.getIdentifier(
                "firestore_database_id",
                "string",
                appContext.packageName
            )
            if (resId == 0) {
                Log.w(TAG, "firestore_database_id resource missing; skipping Firestore")
                return null
            }
            val dbId = appContext.getString(resId)
            if (dbId.isBlank()) {
                Log.w(TAG, "firestore_database_id is blank; skipping Firestore")
                return null
            }
            FirebaseFirestore.getInstance(dbId)
        } catch (t: Throwable) {
            Log.w(TAG, "Firestore unavailable: ${t.message}")
            null
        }
    }

    fun safeCredentialManager(context: Context): CredentialManager? {
        return try {
            CredentialManager.create(context)
        } catch (t: Throwable) {
            Log.w(TAG, "CredentialManager unavailable: ${t.message}")
            null
        }
    }
}
