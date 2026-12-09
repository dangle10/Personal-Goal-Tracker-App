package com.example.personalgoaltracker
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
internal object PgtAppCheckFactory {
    fun provider() = DebugAppCheckProviderFactory.getInstance()
}
