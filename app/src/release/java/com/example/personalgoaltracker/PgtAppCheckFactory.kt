package com.example.personalgoaltracker
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
internal object PgtAppCheckFactory {
    fun provider() = PlayIntegrityAppCheckProviderFactory.getInstance()
}
