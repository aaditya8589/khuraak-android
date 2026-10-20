package com.example.khuraak.data

/**
 * Fill these in from your dashboards. Both are safe to ship inside the app:
 * the publishable key only allows what row-level security permits, and the
 * Google web client ID is public. NEVER put the Supabase secret / service_role
 * key or the Google client secret here.
 */
object SupabaseConfig {
    /** Supabase → Project Settings → Data API → Project URL */
    const val URL = "https://qnxmiwmwaeezryjlegcw.supabase.co"

    /** Supabase → Project Settings → API Keys → Publishable key (starts with sb_publishable_) */
    const val PUBLISHABLE_KEY = "sb_publishable_NmdPnp0PeAlrEUjlxwL-zQ_EPGHs9P0"

    /** Google Cloud → APIs & Services → Credentials → the WEB application client ID */
    const val GOOGLE_WEB_CLIENT_ID = "457196365477-o9n0hp7vkb16l34mlgjf5nqdp04co8on.apps.googleusercontent.com"

    val isConfigured: Boolean
        get() = !PUBLISHABLE_KEY.startsWith("PASTE") && !GOOGLE_WEB_CLIENT_ID.startsWith("PASTE")
}
