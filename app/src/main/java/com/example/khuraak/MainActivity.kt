package com.example.khuraak

import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.khuraak.ui.intro.IntroScreen
import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import com.example.khuraak.domain.WeeklyReports
import com.example.khuraak.ui.nav.AppDrawer
import com.example.khuraak.ui.nav.Dest
import kotlinx.coroutines.launch
import java.time.LocalDate
import android.os.Bundle
import com.example.khuraak.reminders.ReminderScheduler
import com.example.khuraak.ui.reminders.RemindersScreen
import com.example.khuraak.ui.chat.ChatScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.khuraak.ui.account.AccountScreen
import com.example.khuraak.ui.log.AddFoodScreen
import com.example.khuraak.ui.onboarding.OnboardingScreen
import com.example.khuraak.ui.progress.ProgressScreen
import com.example.khuraak.ui.cart.CartScreen
import com.example.khuraak.ui.progress.WeekReportScreen
import com.example.khuraak.ui.scan.ProductScanScreen
import com.example.khuraak.ui.targets.TargetsScreen
import com.example.khuraak.ui.theme.KhuraakTheme
import com.example.khuraak.ui.today.TodayScreen

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderScheduler.reschedule(this)     // make sure the next reminder alarm is set
        // Opening animation on a fresh start; skipped when a reminder was tapped (go straight to the meal).
        val playIntro = savedInstanceState == null && intent?.getStringExtra(EXTRA_OPEN) == null
        // Also when Android had closed the app in the background (then the activity is being restored).
        openFromReminder(intent)
        setContent {
            KhuraakTheme {
                var intro by rememberSaveable { mutableStateOf(playIntro) }
                Crossfade(targetState = intro, animationSpec = tween(300), label = "intro") { showIntro ->
                if (showIntro) {
                    IntroScreen(onDone = { intro = false })
                } else {
                val drawer = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                // The ☰ menu is opened from Today; other screens have their own back button.
                BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
                ModalNavigationDrawer(
                    drawerState = drawer,
                    gesturesEnabled = vm.screen == Screen.Today || drawer.isOpen,
                    drawerContent = {
                        ModalDrawerSheet {
                            AppDrawer(vm.signedInEmail, current = if (vm.screen == Screen.Today) Dest.TODAY else null) { d ->
                                scope.launch { drawer.close() }
                                go(d)
                            }
                        }
                    },
                ) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val content = Modifier.padding(innerPadding)
                    val profile = vm.profile
                    val targets = vm.targets
                    when (val s = vm.screen) {
                        is Screen.Onboarding -> OnboardingScreen(
                            state = s.state,
                            onFinished = vm::finishOnboarding,
                            onExit = if (s.editing) vm::cancelEdit else null,
                            onSignIn = vm::openAccount,
                            modifier = content,
                        )

                        Screen.Today -> if (targets != null) {
                            TodayScreen(
                                date = vm.date,
                                targets = targets,
                                eaten = vm.eaten,
                                entries = vm.entries,
                                proteinIdeas = vm.proteinSuggestions(),
                                onAdd = vm::openAddFood,
                                onRemove = vm::removeEntry,
                                onMenu = { scope.launch { drawer.open() } },
                                onCart = vm::showCart,
                                signedIn = vm.signedIn,
                                onAccount = vm::openAccount,
                                trend = vm.trend,
                                onLogWeight = { vm.logWeight(it) },
                                onProgress = vm::showProgress,
                                yesterday = vm.yesterday,
                                onCopyYesterday = vm::copyYesterday,
                                onSaveMeal = vm::saveMeal,
                                weekCard = vm.lastWeekCard(),
                                onOpenWeek = { vm.openWeekReport(it.weekStart, fromToday = true) },
                                dishFor = vm::dishFor,
                                gramsFor = vm::gramsFor,
                                onUpdate = vm::updateEntry,
                                reminderCard = vm.reminderCard,
                                onReminders = vm::showReminders,
                                onDismissReminders = vm::dismissReminderCard,
                                askWeight = vm.askWeight,
                                onChat = vm::showChat,
                                waterMl = vm.waterMl,
                                waterGoalMl = vm.waterGoalMl ?: 2500,
                                waterSuggestedMl = vm.waterSuggestedMl ?: 2500,
                                waterCustom = vm.waterCustomGoal != null,
                                onWater = vm::addWater,
                                onWaterGoal = vm::setWaterGoal,
                                stack = vm.stack,
                                supplementsTaken = vm.supplementsTaken,
                                supplementServings = vm::servingsToday,
                                supplementStreak = vm::supplementStreak,
                                onAddServing = vm::addServing,
                                onRemoveServing = vm::removeServing,
                                onToggleSupplement = vm::toggleSupplement,
                                onSupplements = vm::showSupplements,
                                supplementPrompt = vm.supplementPrompt,
                                onDismissSupplementPrompt = vm::dismissSupplementPrompt,
                                onWeightAsked = vm::weightAsked,
                                modifier = content,
                            )
                        }

                        Screen.Cart -> CartScreen(
                            items = vm.cart,
                            score = vm.cartScore,
                            todayTips = vm.cartToday,
                            note = vm.cartNote,
                            busy = vm.cartBusy,
                            onScreenshot = vm::addScreenshotToCart,
                            onBarcode = vm::addBarcodeToCart,
                            onTyped = vm::addTypedToCart,
                            onError = vm::cartError,
                            onCount = vm::changeCartCount,
                            onRemove = vm::removeFromCart,
                            onCorrect = vm::correctCartItem,
                            overlayAvailable = vm.overlayAvailable,
                            overlayConsent = vm.overlayConsent,
                            overlayEnabled = vm.overlayEnabled,
                            onAgreeOverlay = vm::agreeToOverlay,
                            onOverlaySettings = vm::openOverlaySettings,
                            bubbleReport = vm::bubbleReport,
                            onClear = vm::clearCart,
                            onBack = vm::closeCart,
                            modifier = content,
                        )

                        Screen.Progress -> ProgressScreen(
                            trend = vm.trend,
                            week = vm.lastDaysIntake(6),
                            suggestion = vm.checkIn(),
                            losingTooFast = vm.losingTooFast,
                            maintenanceOverride = vm.maintenanceOverride,
                            formulaMaintenance = vm.formulaMaintenance,
                            onLogWeight = { vm.logWeight(it) },
                            onRemoveWeighIn = vm::removeWeighIn,
                            onApply = { vm.applyMaintenance(it) },
                            onReset = { vm.applyMaintenance(null) },
                            onWeekReport = { vm.openWeekReport(com.example.khuraak.domain.WeeklyReports.weekStart(java.time.LocalDate.now())) },
                            onBack = vm::showToday,
                            modifier = content,
                        )

                        is Screen.WeekReport -> {
                            val r = vm.weekReport(s.weekStart)
                            if (r != null && targets != null) {
                                WeekReportScreen(
                                    report = r,
                                    calorieTarget = targets.calorieTarget,
                                    proteinTarget = targets.proteinG,
                                    onWeek = { vm.openWeekReport(it, s.fromToday) },
                                    onBack = if (s.fromToday) vm::showToday else vm::showProgress,
                                    modifier = content,
                                )
                            }
                        }

                        is Screen.AddFood -> AddFoodScreen(
                            slot = s.slot,
                            search = vm::dishesFor,
                            recentIds = vm.recentIds(),
                            gramsFor = vm::gramsFor,
                            onAdd = { dish, qty, unit, grams, oil -> vm.addEntry(s.slot, dish, qty, unit, grams, oil) },
                            onBack = vm::showToday,
                            onScanned = { code -> vm.openProductScan(s.slot, code) },
                            savedMeals = vm.savedMeals,
                            onAddMeal = { meal -> vm.addSavedMeal(s.slot, meal) },
                            onDeleteMeal = vm::deleteMeal,
                            parseVoice = vm::parseVoice,
                            onAddVoice = { items -> vm.addVoiceItems(s.slot, items) },
                            modifier = content,
                        )

                        is Screen.ProductScan -> ProductScanScreen(
                            slot = s.slot,
                            barcode = s.barcode,
                            lookup = vm.lookup,
                            verdictFor = vm::productVerdict,
                            onRetry = { vm.retryLookup(s.barcode) },
                            onSaveLabel = vm::saveLabelProduct,
                            onAdd = { product, qty, unit, grams -> vm.addProduct(s.slot, product, qty, unit, grams) },
                            onBack = { vm.openAddFood(s.slot) },
                            modifier = content,
                        )

                        Screen.Chat -> ChatScreen(
                            messages = vm.chat,
                            logSlot = com.example.khuraak.domain.ChatSlots.forHour(java.time.LocalTime.now().hour),
                            onSend = vm::sendChat,
                            onAskAi = { vm.askAi(it) },
                            onLog = vm::logRecipe,
                            onClear = vm::clearChat,
                            onBack = vm::showToday,
                            modifier = content,
                        )

                        Screen.Supplements -> com.example.khuraak.ui.supplements.SupplementsScreen(
                            stack = vm.stack,
                            onChange = vm::saveStack,
                            onReminders = vm::showReminders,
                            onBack = vm::showToday,
                            modifier = content,
                        )

                        Screen.Reminders -> RemindersScreen(
                            settings = vm.reminders,
                            onChange = vm::saveReminders,
                            onBack = vm::showToday,
                            modifier = content,
                        )

                        Screen.Targets -> if (profile != null && targets != null) {
                            TargetsScreen(
                                profile = profile,
                                targets = targets,
                                adaptive = vm.maintenanceOverride != null,
                                onEdit = vm::editProfile,
                                onReminders = vm::showReminders,
                                onSupplements = vm::showSupplements,
                                onBack = vm::showToday,
                                modifier = content,
                            )
                        }

                        Screen.Account -> AccountScreen(
                            configured = vm.syncConfigured,
                            signedInEmail = vm.signedInEmail,
                            busy = vm.authBusy,
                            error = vm.authError,
                            syncError = vm.syncError,
                            codeSentTo = vm.codeSentTo,
                            onGoogleToken = vm::signInWithGoogle,
                            onGoogleError = vm::googleSignInFailed,
                            onSendCode = vm::sendEmailCode,
                            onVerifyCode = vm::verifyEmailCode,
                            onChangeEmail = vm::changeEmail,
                            onSyncNow = vm::syncNow,
                            onSignOut = vm::signOut,
                            onBack = vm::closeAccount,
                            modifier = content,
                        )
                    }
                }
                }
                }
                }
            }
        }
    }

    /** Menu destinations. */
    private fun go(d: Dest) {
        when (d) {
            Dest.TODAY -> vm.showToday()
            Dest.PROGRESS -> vm.showProgress()
            Dest.WEEK -> vm.openWeekReport(WeeklyReports.weekStart(LocalDate.now()), fromToday = true)
            Dest.CHAT -> vm.showChat()
            Dest.CART -> vm.showCart()
            Dest.SUPPLEMENTS -> vm.showSupplements()
            Dest.TARGETS -> vm.showTargets()
            Dest.REMINDERS -> vm.showReminders()
            Dest.DETAILS -> vm.editProfile()
            Dest.ACCOUNT -> vm.openAccount()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromReminder(intent)
    }

    private fun openFromReminder(intent: Intent?) {
        val kind = intent?.getStringExtra(EXTRA_OPEN) ?: return
        intent.removeExtra(EXTRA_OPEN)   // handle once, not again on rotation
        setIntent(intent)
        vm.openFromReminder(kind)
    }

    companion object {
        /** Set on a reminder notification's tap: which reminder it was. */
        const val EXTRA_OPEN = "open_reminder"
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDay()   // opening the app on a new day shows a fresh log
        vm.syncNow()
        vm.refreshOverlay()    // the user may have just turned the cart bubble on or off in Settings
    }
}
