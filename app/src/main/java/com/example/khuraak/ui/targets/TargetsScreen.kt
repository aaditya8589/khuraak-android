package com.example.khuraak.ui.targets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.activity.compose.BackHandler
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.UserProfile
import kotlin.math.abs

@Composable
fun TargetsScreen(
    profile: UserProfile,
    targets: com.example.khuraak.domain.Targets,
    adaptive: Boolean,
    onEdit: () -> Unit,
    onReminders: () -> Unit,
    onSupplements: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val t = targets
    val colors = MaterialTheme.colorScheme
    val weekly = "%.1f".format(abs(t.weeklyChangeKg))

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Today") }
        Text("Your daily targets", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)

        // Hero: calories
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.primary).padding(22.dp),
        ) {
            Text("Eat about", style = MaterialTheme.typography.bodyLarge, color = colors.onPrimary.copy(alpha = 0.85f))
            Text("%,d".format(t.calorieTarget), style = MaterialTheme.typography.displayLarge, color = colors.onPrimary)
            Text("kcal a day", style = MaterialTheme.typography.titleMedium, color = colors.onPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                when (profile.goal) {
                    Goal.CUT -> "to lose about $weekly kg a week"
                    Goal.BULK -> "to gain about $weekly kg a week"
                    Goal.MAINTAIN -> "to keep your weight steady"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onPrimary.copy(alpha = 0.9f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Protein", "${t.proteinG} g", "a day", colors.secondary, Modifier.weight(1f))
            StatCard("Maintenance", "%,d".format(t.maintenanceKcal), "kcal a day", colors.onSurfaceVariant, Modifier.weight(1f))
        }

        t.warnings.forEach { w ->
            Text(
                w,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.error,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(colors.error.copy(alpha = 0.10f)).padding(14.dp),
            )
        }

        SectionTitle("What these mean")
        Explainer(
            "Maintenance",
            "The calories your body uses in a day at your activity level. Eat this much and your weight stays about the same." +
                when {
                    adaptive -> " Yours is learned from your weight trend and food log."
                    t.trainingKcal > 0 -> " It includes about ${t.trainingKcal} kcal a day for your workouts, " +
                        "averaged over the week. Workouts burn less than most people think, so this is kept modest."
                    else -> ""
                },
        )
        Explainer(
            "Your target",
            when (profile.goal) {
                Goal.CUT -> "${t.maintenanceKcal - t.calorieTarget} kcal below maintenance. A small, steady deficit loses fat without losing strength."
                Goal.BULK -> "${t.calorieTarget - t.maintenanceKcal} kcal above maintenance. A small surplus with training builds muscle while limiting fat gain."
                Goal.MAINTAIN -> "Equal to maintenance, so your weight stays steady while you train."
            },
        )
        Explainer(
            "Protein",
            "1.6 g per kg of body weight helps you build and keep muscle. Easy sources: ${proteinSources(profile.diet)}.",
        )
        Explainer(
            "Water",
            "About ${com.example.khuraak.domain.Water.format(com.example.khuraak.domain.Water.goalMl(profile))} a day: " +
                "35 ml per kg of body weight, plus more for workouts. Tea, milk, dal and fruit count too; drink more in summer. " +
                "General guidance, not medical advice.",
        )
        profile.katori?.let {
            Explainer("Your katori", "${it.label}, about ${it.volumeMl} ml. Portions you log in katoris will use this size.")
        }

        Text(
            (if (adaptive) "Maintenance was adjusted from your weight trend. "
            else "These are starting estimates from the Mifflin-St Jeor formula. Weigh yourself a few times a week; " +
                "after two to three weeks Khuraak checks your trend and offers to adjust them. ") +
                "General guidance, not medical advice.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onBackground.copy(alpha = 0.6f),
        )

        OutlinedButton(onClick = onReminders, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("Meal and weigh-in reminders")
        }
        OutlinedButton(onClick = onSupplements, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("My supplements")
        }
        OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("Edit my details")
        }
    }
}

private fun proteinSources(diet: DietType): String = when (diet) {
    DietType.VEG -> "dal, paneer, curd, soya chunks, roasted chana"
    DietType.JAIN -> "moong dal, paneer, curd, soya chunks, roasted chana"
    DietType.EGG -> "eggs, dal, paneer, curd, soya chunks"
    DietType.NON_VEG -> "chicken, eggs, fish, dal, paneer, curd"
}

@Composable
private fun StatCard(label: String, value: String, unit: String, accent: Color, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).padding(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
        Text(value, style = MaterialTheme.typography.headlineSmall, color = accent)
        Text(unit, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun Explainer(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(body, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f))
    }
}
