package com.example.personalgoaltracker

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck

class PgtApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Without google-services.json, keep offline functionality available.
        if (FirebaseApp.getApps(this).any { it.name == FirebaseApp.DEFAULT_APP_NAME }) {
            val check=FirebaseAppCheck.getInstance();check.installAppCheckProviderFactory(PgtAppCheckFactory.provider())
            if((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0)check.getAppCheckToken(false).addOnFailureListener{android.util.Log.w("PgtAppCheck","App Check chưa sẵn sàng: ${it.javaClass.simpleName}")}
        }
    }
}
