package com.example.khuraak

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.example.khuraak.data.ProfileStore
import com.example.khuraak.domain.UserProfile
import com.example.khuraak.ui.onboarding.OnboardingState

/** Which screen is showing. Kept in a ViewModel so it survives screen rotation. */
sealed interface Screen {
    data class Onboarding(val state: OnboardingState, val editing: Boolean) : Screen
    data class Targets(val profile: UserProfile) : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = ProfileStore(app)

    var screen: Screen by mutableStateOf(
        store.load()?.let { Screen.Targets(it) } ?: Screen.Onboarding(OnboardingState(null), editing = false)
    )
        private set

    fun finishOnboarding(profile: UserProfile) {
        store.save(profile)
        screen = Screen.Targets(profile)
    }

    fun editProfile(current: UserProfile) {
        screen = Screen.Onboarding(OnboardingState(current), editing = true)
    }

    fun cancelEdit() {
        store.load()?.let { screen = Screen.Targets(it) }
    }
}
