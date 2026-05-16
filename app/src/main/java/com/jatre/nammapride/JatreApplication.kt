package com.jatre.nammapride

import android.app.Application
import com.google.firebase.FirebaseApp

class JatreApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
    }
}
