package com.example

import android.app.Application
import android.util.Log
import com.example.util.OtpService
import com.google.firebase.FirebaseApp

class SomadhanApp : Application() {
    override fun onCreate() {
        super.onCreate()
        OtpService.init(this)
        initializeFirebase()
    }

    private fun initializeFirebase() {
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            val projectId = FirebaseApp.getInstance().options.projectId
            Log.d("SomadhanApp", "FirebaseApp ready (project: $projectId)")
        } catch (e: Throwable) {
            Log.w("SomadhanApp", "FirebaseApp initialization failed, running offline-first: ${e.message}")
        }
    }
}
