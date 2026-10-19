package com.example.khuraak

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.khuraak.ui.onboarding.OnboardingScreen
import com.example.khuraak.ui.targets.TargetsScreen
import com.example.khuraak.ui.theme.KhuraakTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KhuraakTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val content = Modifier.padding(innerPadding)
                    when (val s = vm.screen) {
                        is Screen.Onboarding -> OnboardingScreen(
                            state = s.state,
                            onFinished = vm::finishOnboarding,
                            onExit = if (s.editing) vm::cancelEdit else null,
                            modifier = content,
                        )
                        is Screen.Targets -> TargetsScreen(
                            profile = s.profile,
                            onEdit = { vm.editProfile(s.profile) },
                            modifier = content,
                        )
                    }
                }
            }
        }
    }
}
