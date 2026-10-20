package com.example.khuraak.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.Activity
import com.example.khuraak.domain.Training
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.KatoriSize
import com.example.khuraak.domain.MealSource
import com.example.khuraak.domain.Sex
import com.example.khuraak.domain.UserProfile
import com.example.khuraak.ui.components.NumberField
import com.example.khuraak.ui.components.OptionCard
import com.example.khuraak.ui.components.StepScaffold

@Composable
fun OnboardingScreen(
    state: OnboardingState,
    onFinished: (UserProfile) -> Unit,
    onExit: (() -> Unit)?,          // non-null when editing an existing profile
    onSignIn: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = state.step != Step.WELCOME || onExit != null) {
        if (!state.back()) onExit?.invoke()
    }
    val goBack: () -> Unit = { if (!state.back()) onExit?.invoke() }
    val finishOrNext: () -> Unit = {
        if (state.step == state.steps.last()) onFinished(state.toProfile()) else state.next()
    }
    val isLast = state.step == state.steps.last()

    when (state.step) {
        Step.WELCOME -> WelcomeStep(onStart = { state.next() }, onSignIn = onSignIn, modifier = modifier)

        Step.BASICS -> StepScaffold(
            progress = state.progress,
            title = "About you",
            subtitle = "Used to work out how much energy your body uses.",
            onBack = goBack,
            primaryLabel = "Continue",
            primaryEnabled = true,
            onPrimary = { if (state.basicsValid) state.next() else state.showErrors++ },
            modifier = modifier,
        ) {
            val show = state.showErrors > 0
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Sex.entries.forEach { s ->
                    OptionCard(s.label, state.sex == s, { state.sex = s }, Modifier.weight(1f))
                }
            }
            if (show && state.sex == null) ErrorLine("Choose one")
            NumberField(state.age, { state.age = it }, "Age", "years", error = if (show) state.ageError else null)

            if (state.useFeet) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField(state.feet, { state.feet = it }, "Height", "ft", Modifier.weight(1f))
                    NumberField(state.inches, { state.inches = it }, "", "in", Modifier.weight(1f))
                }
                if (show) state.heightError?.let { ErrorLine(it) }
            } else {
                NumberField(state.heightCm, { state.heightCm = it }, "Height", "cm",
                    error = if (show) state.heightError else null)
            }
            TextButton(onClick = { state.useFeet = !state.useFeet }) {
                Text(if (state.useFeet) "Use centimetres instead" else "Use feet and inches instead")
            }
            NumberField(state.weight, { state.weight = it }, "Weight", "kg",
                error = if (show) state.weightError else null, decimal = true)
        }

        Step.ACTIVITY -> StepScaffold(
            progress = state.progress,
            title = "Outside workouts, how much do you move?",
            subtitle = "Think of a normal day: classes, work, travel. Workouts come next, so leave them out here.",
            onBack = goBack,
            primaryLabel = "Continue",
            primaryEnabled = state.activity != null,
            onPrimary = finishOrNext,
            modifier = modifier,
        ) {
            Activity.entries.forEach { a ->
                OptionCard(a.label, state.activity == a, { state.activity = a }, detail = a.detail)
            }
        }

        Step.TRAINING -> StepScaffold(
            progress = state.progress,
            title = "How often do you work out?",
            subtitle = "Counted on the low side on purpose. After a few weeks, your weight trend shows your real maintenance.",
            onBack = goBack,
            primaryLabel = "Continue",
            primaryEnabled = state.training != null,
            onPrimary = finishOrNext,
            modifier = modifier,
        ) {
            Training.entries.forEach { t ->
                OptionCard(t.label, state.training == t, { state.training = t }, detail = t.detail)
            }
        }

        Step.GOAL -> StepScaffold(
            progress = state.progress,
            title = "What's your goal?",
            subtitle = null,
            onBack = goBack,
            primaryLabel = "Continue",
            primaryEnabled = state.goal != null,
            onPrimary = finishOrNext,
            modifier = modifier,
        ) {
            Goal.entries.forEach { g ->
                OptionCard(g.label, state.goal == g, { state.goal = g }, detail = g.detail)
            }
        }

        Step.FOOD -> StepScaffold(
            progress = state.progress,
            title = "Your food",
            subtitle = "So suggestions fit what you actually eat.",
            onBack = goBack,
            primaryLabel = if (isLast) "See my targets" else "Continue",
            primaryEnabled = state.diet != null && state.mealSource != null,
            onPrimary = finishOrNext,
            modifier = modifier,
        ) {
            SectionLabel("I eat")
            DietType.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { d ->
                        OptionCard(d.label, state.diet == d, { state.diet = d }, Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SectionLabel("Most of my meals come from")
            MealSource.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { m ->
                        OptionCard(m.label, state.mealSource == m, { state.mealSource = m }, Modifier.weight(1f))
                    }
                }
            }
        }

        Step.KATORI -> StepScaffold(
            progress = state.progress,
            title = "How big is your katori?",
            subtitle = "Every home's katori is different. This keeps your dal and sabzi portions accurate.",
            onBack = goBack,
            primaryLabel = "See my targets",
            primaryEnabled = state.katori != null,
            onPrimary = finishOrNext,
            secondaryLabel = "Not sure, skip for now",
            onSecondary = { state.katori = null; onFinished(state.toProfile()) },
            modifier = modifier,
        ) {
            KatoriSize.entries.forEach { k ->
                OptionCard(
                    k.label, state.katori == k, { state.katori = k },
                    detail = "About ${k.volumeMl} ml when filled to the brim",
                )
            }
            Text(
                "Tip: fill your katori with water and pour it into a measuring cup for the exact size. " +
                    "You can set grams for any meal too.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun WelcomeStep(onStart: () -> Unit, onSignIn: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text("Khuraak", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("Ghar ka khana, gym ka goal.", style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(16.dp))
        Text(
            "No diet charts. Eat your own home food in the right amounts. " +
                "Set up takes about two minutes.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
        )
        Spacer(Modifier.height(36.dp))
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("Get started") }
        TextButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) { Text("I already have an account") }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground)
}

@Composable
private fun ErrorLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}
