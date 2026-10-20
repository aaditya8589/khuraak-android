package com.example.khuraak.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.khuraak.domain.Activity
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.KatoriSize
import com.example.khuraak.domain.MealSource
import com.example.khuraak.domain.Sex
import com.example.khuraak.domain.TargetCalculator
import com.example.khuraak.domain.Training
import com.example.khuraak.domain.UserProfile
import kotlin.math.roundToInt

enum class Step { WELCOME, BASICS, ACTIVITY, TRAINING, GOAL, FOOD, KATORI }

/** Answers being filled in. Text fields stay as strings until the user continues. */
class OnboardingState(initial: UserProfile?) {
    var step by mutableStateOf(if (initial == null) Step.WELCOME else Step.BASICS)

    var sex by mutableStateOf(initial?.sex)
    var age by mutableStateOf(initial?.age?.toString() ?: "")
    var useFeet by mutableStateOf(false)
    var heightCm by mutableStateOf(initial?.heightCm?.roundToInt()?.toString() ?: "")
    var feet by mutableStateOf("")
    var inches by mutableStateOf("")
    var weight by mutableStateOf(initial?.weightKg?.let { formatKg(it) } ?: "")

    var activity by mutableStateOf(initial?.activity)
    var training by mutableStateOf(initial?.training)
    var goal by mutableStateOf(initial?.goal)
    var diet by mutableStateOf(initial?.diet)
    var mealSource by mutableStateOf(initial?.mealSource)
    var katori by mutableStateOf(initial?.katori)

    /** Bumped when Continue is pressed with invalid input, so errors show only then. */
    var showErrors by mutableIntStateOf(0)

    val steps: List<Step>
        get() = buildList {
            add(Step.WELCOME); add(Step.BASICS); add(Step.ACTIVITY); add(Step.TRAINING); add(Step.GOAL); add(Step.FOOD)
            if (mealSource == MealSource.HOME) add(Step.KATORI)
        }

    /** 0..1 progress, not counting the welcome screen. */
    val progress: Float
        get() {
            val questions = steps.drop(1)
            val index = questions.indexOf(step)
            return if (index < 0) 0f else (index + 1f) / questions.size
        }

    // ---------- validation ----------

    val ageValue get() = age.toIntOrNull()
    val ageError: String?
        get() {
            val a = ageValue ?: return "Enter your age"
            return when {
                a in 13 until TargetCalculator.MIN_AGE ->
                    "Khuraak gives calorie targets to adults (18+) only. For now, balanced home meals " +
                        "and advice from a doctor or dietitian are the best start."
                a < 13 || a > 100 -> "Enter an age between 18 and 100"
                else -> null
            }
        }

    val heightValueCm: Double?
        get() = if (useFeet) {
            val f = feet.toIntOrNull()
            val i = inches.toIntOrNull() ?: 0
            if (f == null || i > 11) null else TargetCalculator.feetInchesToCm(f, i)
        } else heightCm.toDoubleOrNull()

    val heightError: String?
        get() {
            val h = heightValueCm ?: return "Enter your height"
            return if (h < 120 || h > 230) "Check your height" else null
        }

    val weightValue get() = weight.toDoubleOrNull()
    val weightError: String?
        get() {
            val w = weightValue ?: return "Enter your weight"
            return if (w < 30 || w > 250) "Enter a weight between 30 and 250 kg" else null
        }

    val basicsValid get() = sex != null && ageError == null && heightError == null && weightError == null

    fun toProfile(): UserProfile = UserProfile(
        sex = sex!!,
        age = ageValue!!,
        heightCm = heightValueCm!!,
        weightKg = weightValue!!,
        activity = activity!!,
        goal = goal!!,
        diet = diet!!,
        mealSource = mealSource!!,
        katori = if (mealSource == MealSource.HOME) katori else null,
        training = training!!,
    )

    fun next() {
        val i = steps.indexOf(step)
        if (i in 0 until steps.lastIndex) step = steps[i + 1]
    }

    fun back(): Boolean {
        val i = steps.indexOf(step)
        if (i <= 0) return false
        step = steps[i - 1]
        return true
    }

    private companion object {
        fun formatKg(kg: Double): String =
            if (kg % 1.0 == 0.0) kg.toInt().toString() else "%.1f".format(kg)
    }
}
