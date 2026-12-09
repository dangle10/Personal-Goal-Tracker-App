package com.example.personalgoaltracker

import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

open class PgtUiActivity : AppCompatActivity() {
    protected fun setupUi(layout: Int) {
        supportActionBar?.hide()
        window.statusBarColor = Color.rgb(242, 245, 250)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContentView(layout)
        findViewById<View>(R.id.pgtUiBack).setOnClickListener { finish() }
        val section = when(layout) {
            R.layout.activity_day, R.layout.activity_week_data, R.layout.activity_month -> "calendar"
            R.layout.activity_stats -> "stats"
            R.layout.activity_settings -> "settings"
            else -> null
        }
        if(section != null) PgtNavigation.bind(this,section)
    }

    protected fun comingSoon(id: Int) {
        findViewById<View>(id).setOnClickListener {
            Toast.makeText(this, "Chức năng sẽ được bổ sung sau", Toast.LENGTH_SHORT).show()
        }
    }

    protected fun navigate(id: Int, destination: Class<*>) {
        findViewById<View>(id).setOnClickListener {
            startActivity(Intent(this, destination).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
    }
}
