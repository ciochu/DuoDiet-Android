package com.duodiet.app

import android.app.Application
import com.google.firebase.FirebaseApp

class DuoDietApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize Firebase
        FirebaseApp.initializeApp(this)
    }

    companion object {
        const val FIRESTORE_DATABASE_ID = "ai-studio-8bd21886-7ab2-4227-a213-d4bd4d8d2032"
    }
}
