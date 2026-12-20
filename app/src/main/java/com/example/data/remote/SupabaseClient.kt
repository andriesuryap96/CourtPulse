package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.CloudSession
import com.example.model.LiveRoomSnapshot
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.random.Random

sealed class CloudResult<out T> {
    data class Success<T>(val value: T) : CloudResult<T>()
    data class Error(val message: String) : CloudResult<Nothing>()
}

class SupabaseClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val snapshotAdapter = moshi.adapter(LiveRoomSnapshot::class.java)

    val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val anonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val spectatorWebUrl: String
        get() = BuildConfig.SPECTATOR_WEB_URL.trim().trimEnd('/')

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") &&
            !baseUrl.contains("YOUR_PROJECT_REF") &&
            anonKey.isNotBlank() &&
            !anonKey.contains("YOUR_SUPABASE_ANON_KEY")

    val hasWebViewerUrl: Boolean
        get() = spectatorWebUrl.startsWith("https://") && !spectatorWebUrl.contains("YOUR_WEB_VIEWER_URL")

    fun buildWebWatchUrl(roomCode: String): String? {
        if (!hasWebViewerUrl) return null
        val safeCode = sanitizeRoomCode(roomCode)
        return "$spectatorWebUrl/?room=$safeCode"
    }

    fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val body = (1..4).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
        return "CP$body"
    }

    fun sanitizeRoomCode(raw: String): String =
        raw.uppercase().filter { it.isLetterOrDigit() }.take(8)

    suspend fun signUp(email: String, password: String): CloudResult<CloudSession> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext CloudResult.Error("Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets first.")
        runCatching {
            val payload = JSONObject()
                .put("email", email.trim())
                .put("password", password)
                .toString()
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/signup")
                .addHeader("apikey", anonKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val msg = runCatching { JSONObject(body).optString("msg", JSONObject(body).optString("error_description", "Sign up failed")) }
                        .getOrDefault("Sign up failed")
                    return@withContext CloudResult.Error(msg)
                }
                val json = JSONObject(body)
                val access = json.optString("access_token")
                val userObj = json.optJSONObject("user")
                val userId = userObj?.optString("id").orEmpty()
                if (access.isBlank()) {
                    return@withContext CloudResult.Error("Account created! Check your email to confirm, then sign in.")
                }
                CloudResult.Success(
                    CloudSession(
                        accessToken = access,
                        refreshToken = json.optString("refresh_token"),
                        userId = userId,
                        email = userObj?.optString("email") ?: email.trim()
                    )
                )
            }
        }.getOrElse { CloudResult.Error(it.localizedMessage ?: "Network error") }
    }

    suspend fun signIn(email: String, password: String): CloudResult<CloudSession> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext CloudResult.Error("Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets first.")
        runCatching {
            val payload = JSONObject()
                .put("email", email.trim())
                .put("password", password)
                .toString()
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=password")
                .addHeader("apikey", anonKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val msg = runCatching { JSONObject(body).optString("error_description", JSONObject(body).optString("msg", "Invalid email or password")) }
                        .getOrDefault("Sign in failed")
                    return@withContext CloudResult.Error(msg)
                }
                val json = JSONObject(body)
                val userObj = json.optJSONObject("user")
                CloudResult.Success(
                    CloudSession(
                        accessToken = json.optString("access_token"),
                        refreshToken = json.optString("refresh_token"),
                        userId = userObj?.optString("id").orEmpty(),
                        email = userObj?.optString("email") ?: email.trim()
                    )
                )
            }
        }.getOrElse { CloudResult.Error(it.localizedMessage ?: "Network error") }
    }

    suspend fun publishLiveRoom(
        session: CloudSession,
        snapshot: LiveRoomSnapshot
    ): CloudResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext CloudResult.Error("Supabase is not configured yet.")
        if (!session.isSignedIn) return@withContext CloudResult.Error("Sign in under Rules → Cloud Sync to host live rooms.")
        runCatching {
            val safeCode = sanitizeRoomCode(snapshot.roomCode)
            val snapJson = JSONObject(snapshotAdapter.toJson(snapshot.copy(roomCode = safeCode)))
            val bodyJson = JSONObject()
                .put("room_code", safeCode)
                .put("owner_user_id", session.userId)
                .put("room_type", snapshot.roomType)
                .put("title", snapshot.title)
                .put("sport", snapshot.sport)
                .put("status", snapshot.status)
                .put("snapshot_json", snapJson)
                .put("updated_at", java.time.Instant.now().toString())
                .toString()

            val req = Request.Builder()
                .url("$baseUrl/rest/v1/live_rooms?on_conflict=room_code")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext CloudResult.Error("Could not publish live room (HTTP ${res.code}).")
                }
                CloudResult.Success(safeCode)
            }
        }.getOrElse { CloudResult.Error(it.localizedMessage ?: "Network error") }
    }

    suspend fun fetchLiveRoom(rawRoomCode: String): CloudResult<LiveRoomSnapshot> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext CloudResult.Error("Supabase is not configured yet.")
        val code = sanitizeRoomCode(rawRoomCode)
        if (code.length < 4) return@withContext CloudResult.Error("Enter a valid room code.")
        runCatching {
            val encoded = URLEncoder.encode(code, "UTF-8")
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/live_rooms?room_code=eq.$encoded&select=snapshot_json&limit=1")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $anonKey")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext CloudResult.Error("Could not reach room (HTTP ${res.code}).")
                }
                val arr = JSONArray(body)
                if (arr.length() == 0) {
                    return@withContext CloudResult.Error("Room $code not found.")
                }
                val snapObj = arr.getJSONObject(0).getJSONObject("snapshot_json")
                val parsed = snapshotAdapter.fromJson(snapObj.toString())
                    ?: return@withContext CloudResult.Error("Invalid room data.")
                CloudResult.Success(parsed)
            }
        }.getOrElse { CloudResult.Error(it.localizedMessage ?: "Network error") }
    }

    suspend fun syncPlayerProfile(
        session: CloudSession,
        localId: Long,
        displayName: String,
        gender: String,
        eloTennis: Int,
        eloPadel: Int,
        matchesPlayed: Int,
        wins: Int,
        losses: Int,
        draws: Int
    ): CloudResult<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || !session.isSignedIn) return@withContext CloudResult.Error("Not signed in")
        runCatching {
            val payload = JSONObject()
                .put("owner_user_id", session.userId)
                .put("local_id", localId)
                .put("display_name", displayName)
                .put("gender", gender)
                .put("elo_tennis", eloTennis)
                .put("elo_padel", eloPadel)
                .put("matches_played", matchesPlayed)
                .put("wins", wins)
                .put("losses", losses)
                .put("draws", draws)
                .put("updated_at", java.time.Instant.now().toString())
                .toString()
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/players?on_conflict=owner_user_id,local_id")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) CloudResult.Error("Sync failed (HTTP ${res.code})")
                else CloudResult.Success(Unit)
            }
        }.getOrElse { CloudResult.Error(it.localizedMessage ?: "Network error") }
    }

    suspend fun syncMatchRecord(
        session: CloudSession,
        localId: Long,
        sport: String,
        teamAName: String,
        teamBName: String,
        winnerTeam: String?,
        isDraw: Boolean,
        finalScoreSummary: String,
        formatBadge: String,
        durationSeconds: Long
    ): CloudResult<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || !session.isSignedIn) return@withContext CloudResult.Error("Not signed in")
        runCatching {
            val payload = JSONObject()
                .put("owner_user_id", session.userId)
                .put("local_id", localId)
                .put("sport", sport)
                .put("team_a_name", teamAName)
                .put("team_b_name", teamBName)
                .put("winner_team", winnerTeam ?: JSONObject.NULL)
                .put("is_draw", isDraw)
                .put("final_score_summary", finalScoreSummary)
                .put("format_badge", formatBadge)
                .put("duration_seconds", durationSeconds)
                .put("updated_at", java.time.Instant.now().toString())
                .toString()
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/matches?on_conflict=owner_user_id,local_id")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) CloudResult.Error("Sync failed (HTTP ${res.code})")
                else CloudResult.Success(Unit)
            }
        }.getOrElse { CloudResult.Error(it.localizedMessage ?: "Network error") }
    }
}
