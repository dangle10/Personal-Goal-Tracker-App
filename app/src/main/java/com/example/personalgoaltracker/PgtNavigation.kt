package com.example.personalgoaltracker

import android.app.Activity
import android.content.Intent
import com.google.android.material.bottomnavigation.BottomNavigationView

/** Shared main navigation. Preserve the signed-in activity stack and data. */
object PgtNavigation {
    fun bind(activity: Activity, selected: String) {
        val tabs = listOf(
            Triple("home", R.id.pgtNavHome, HomeActivity::class.java),
            Triple("calendar", R.id.pgtNavCalendar, WeekDataActivity::class.java),
            Triple("goals", R.id.pgtNavGoals, GoalsActivity::class.java),
            Triple("stats", R.id.pgtNavStats, StatsActivity::class.java),
            Triple("settings", R.id.pgtNavSettings, SettingsActivity::class.java)
        )
        val nav = activity.findViewById<BottomNavigationView>(R.id.pgtNav) ?: return
        // Highlight the current section before attaching the listener so no navigation fires.
        tabs.firstOrNull { it.first == selected }?.let { nav.selectedItemId = it.second }
        nav.setOnItemSelectedListener { item ->
            val tab = tabs.firstOrNull { it.second == item.itemId }
            if (tab != null && tab.first != selected) {
                activity.startActivity(Intent(activity, tab.third).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
            false // keep this screen's tab highlighted; the destination highlights its own
        }
        nav.setOnItemReselectedListener { }
    }
}
