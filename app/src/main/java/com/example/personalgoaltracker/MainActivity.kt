package com.example.personalgoaltracker

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (PgtSession.account(this) != null) { PgtSession.openRoot(this,HomeActivity::class.java);return }
        PgtSession.signOut(this)
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.btnGetStarted).setOnClickListener { startActivity(Intent(this,GmailAuthActivity::class.java)) }
    }
}
