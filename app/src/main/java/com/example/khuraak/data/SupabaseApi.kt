package com.example.khuraak.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(val status: Int, message: String) : IOException(message)

/** Signed-in user session. Tokens are kept in the app's private storage. */
data class Session(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val userId: String,
    val email: String?,
)

/**
 * Minimal Supabase client: Auth (Google ID token, email code, refresh) and the
 * REST Data API. Blocking calls; always call from a background thread.
 */
class SupabaseApi(context: Context) {
    private val prefs = context.getSharedPreferences("khuraak_auth", Context.MODE_PRIVATE)

    var session: Session? = loadSession()
        private set

    // ---------- auth ----------

    /** Exchange a Google ID token for a Supabase session. [rawNonce] is the unhashed nonce. */
    fun signInWithGoogle(idToken: String, rawNonce: String): Session =
        saveSession(
            request("POST", "/auth/v1/token?grant_type=id_token",
                JSONObject().put("provider", "google").put("id_token", idToken).put("nonce", rawNonce),
                auth = false) as JSONObject,
        )

    /** Email a 6-digit sign-in code (creates the account if new). */
    fun sendEmailCode(email: String) {
        request("POST", "/auth/v1/otp", JSONObject().put("email", email).put("create_user", true), auth = false)
    }

    fun verifyEmailCode(email: String, code: String): Session =
        saveSession(
            request("POST", "/auth/v1/verify",
                JSONObject().put("type", "email").put("email", email).put("token", code),
                auth = false) as JSONObject,
        )

    fun signOut() {
        try {
            request("POST", "/auth/v1/logout", null)
        } catch (_: IOException) {
            // Signing out locally still works offline.
        }
        session = null
        prefs.edit().clear().apply()
    }

    private fun refreshIfNeeded() {
        val s = session ?: throw ApiException(401, "Not signed in")
        if (System.currentTimeMillis() < s.expiresAtMs - 60_000) return
        try {
            saveSession(
                request("POST", "/auth/v1/token?grant_type=refresh_token",
                    JSONObject().put("refresh_token", s.refreshToken), auth = false) as JSONObject,
            )
        } catch (e: ApiException) {
            if (e.status in 400..401) {           // refresh token revoked or expired
                session = null
                prefs.edit().clear().apply()
            }
            throw e
        }
    }

    // ---------- data ----------

    /** Insert or update rows; [onConflict] names the unique column(s). */
    fun upsert(table: String, rows: JSONArray, onConflict: String) {
        request("POST", "/rest/v1/$table?on_conflict=${enc(onConflict)}", rows,
            prefer = "resolution=merge-duplicates,return=minimal")
    }

    /** Delete rows matching a PostgREST filter like "date=eq.2026-10-20". RLS limits it to the user's rows. */
    fun delete(table: String, filter: String) {
        request("DELETE", "/rest/v1/$table?$filter", null, prefer = "return=minimal")
    }

    /** Calls a Supabase Edge Function as the signed-in user. */
    fun invokeFunction(name: String, body: JSONObject): JSONObject =
        request("POST", "/functions/v1/$name", body) as? JSONObject ?: JSONObject()

    fun select(table: String, query: String): JSONArray =
        request("GET", "/rest/v1/$table?$query", null) as JSONArray

    // ---------- plumbing ----------

    private fun request(
        method: String, path: String, body: Any?, auth: Boolean = true, prefer: String? = null,
    ): Any? {
        if (auth) refreshIfNeeded()
        val conn = URL(SupabaseConfig.URL + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            conn.setRequestProperty("Accept", "application/json")
            session?.takeIf { auth }?.let { conn.setRequestProperty("Authorization", "Bearer ${it.accessToken}") }
            prefer?.let { conn.setRequestProperty("Prefer", it) }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = conn.responseCode
            val stream = if (status < 400) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status >= 400) throw ApiException(status, errorMessage(text, status))
            return when {
                text.isBlank() -> null
                text.trimStart().startsWith("[") -> JSONArray(text)
                else -> JSONObject(text)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun errorMessage(text: String, status: Int): String = try {
        val o = JSONObject(text)
        o.optString("msg").ifBlank { o.optString("error_description") }
            .ifBlank { o.optString("message") }.ifBlank { "Error $status" }
    } catch (_: Exception) {
        "Error $status"
    }

    private fun saveSession(o: JSONObject): Session {
        val user = o.getJSONObject("user")
        val s = Session(
            accessToken = o.getString("access_token"),
            refreshToken = o.getString("refresh_token"),
            expiresAtMs = System.currentTimeMillis() + o.getLong("expires_in") * 1000,
            userId = user.getString("id"),
            email = user.optString("email").ifBlank { null },
        )
        prefs.edit()
            .putString("access", s.accessToken).putString("refresh", s.refreshToken)
            .putLong("expires", s.expiresAtMs).putString("user", s.userId).putString("email", s.email)
            .apply()
        session = s
        return s
    }

    private fun loadSession(): Session? {
        val access = prefs.getString("access", null) ?: return null
        return Session(
            accessToken = access,
            refreshToken = prefs.getString("refresh", null) ?: return null,
            expiresAtMs = prefs.getLong("expires", 0),
            userId = prefs.getString("user", null) ?: return null,
            email = prefs.getString("email", null),
        )
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
