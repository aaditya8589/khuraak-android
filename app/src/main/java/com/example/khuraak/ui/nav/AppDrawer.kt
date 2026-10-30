package com.example.khuraak.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Where the menu can take you. */
enum class Dest(val emoji: String, val label: String, val detail: String? = null) {
    TODAY("🍽", "Today"),
    PROGRESS("📈", "Progress", "Weight trend and maintenance check-in"),
    WEEK("🗓", "Weekly report"),
    CHAT("💬", "Ask Khuraak", "Healthy recipes for your cravings"),
    CART("🛒", "Cart check", "Score a cart, and the bubble in Zepto"),
    SUPPLEMENTS("💊", "My supplements"),
    TARGETS("🎯", "Targets and goals"),
    REMINDERS("⏰", "Reminders"),
    DETAILS("✏️", "Edit my details", "Weight, activity, goal, diet"),
    ACCOUNT("👤", "Account and sync"),
}

@Composable
fun AppDrawer(signedInEmail: String?, current: Dest?, onGo: (Dest) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        // Header: the app and who's signed in
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                Text("🍲", style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text("Khuraak", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                Text(signedInEmail ?: "Not signed in · your data is only on this phone",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurface.copy(alpha = 0.65f))
            }
        }
        if (signedInEmail == null) {
            DrawerItem(Dest.ACCOUNT, current, onGo, labelOverride = "Sign in to back up")
        }
        Spacer(Modifier.height(4.dp))
        listOf(Dest.TODAY, Dest.PROGRESS, Dest.WEEK, Dest.CHAT, Dest.CART).forEach { DrawerItem(it, current, onGo) }
        HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        Text("Your setup", style = MaterialTheme.typography.labelLarge, color = colors.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp))
        listOf(Dest.SUPPLEMENTS, Dest.TARGETS, Dest.REMINDERS, Dest.DETAILS).forEach { DrawerItem(it, current, onGo) }
        if (signedInEmail != null) DrawerItem(Dest.ACCOUNT, current, onGo)
        Spacer(Modifier.height(12.dp))
        Text("General guidance, not medical advice.", style = MaterialTheme.typography.bodySmall,
            color = colors.onSurface.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 28.dp))
    }
}

@Composable
private fun DrawerItem(d: Dest, current: Dest?, onGo: (Dest) -> Unit, labelOverride: String? = null) {
    NavigationDrawerItem(
        icon = { Text(d.emoji, style = MaterialTheme.typography.titleMedium) },
        label = {
            Column {
                Text(labelOverride ?: d.label, style = MaterialTheme.typography.titleSmall)
                d.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        selected = d == current,
        onClick = { onGo(d) },
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).fillMaxWidth(),
    )
}
