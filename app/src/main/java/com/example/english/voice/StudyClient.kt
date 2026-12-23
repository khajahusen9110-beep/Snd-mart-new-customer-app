package com.example.english.voice

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.remote.SupabaseConfig
import com.example.english.data.Study
import com.example.english.data.StudyKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed class StudyStart {
    data class Started(val id: String) : StudyStart()
    /** Not logged in, feature not switched on yet, or offline. */
    data class NotReady(val reason: String) : StudyStart()
    data class Error(val message: String) : StudyStart()
}

/** A file the learner picked, checked on the phone before upload. */
data class PickedFile(val uri: Uri, val name: String, val mime: String, val size: Long)

/**
 * "Learn from anything" client. Files go to the learner's own folder in the private "en-study" bucket,
 * then the english-study function reads them (and deletes them). Results are read back from en_studies,
 * which only the owner can see.
 */
object StudyClient {
    const val MAX_BYTES = 50L * 1024 * 1024
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).writeTimeout(120, TimeUnit.SECONDS).build()
    private val allowed = mapOf(
        StudyKind.Pdf to listOf("application/pdf"),
        StudyKind.Photo to listOf("image/jpeg", "image/png", "image/webp"),
        StudyKind.Video to listOf("video/mp4", "video/3gpp", "video/webm", "video/quicktime")
    )

    fun describe(context: Context, uri: Uri): PickedFile {
        var name = "file"; var size = -1L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) { name = c.getString(0) ?: name; if (!c.isNull(1)) size = c.getLong(1) }
        }
        return PickedFile(uri, name, context.contentResolver.getType(uri) ?: "", size)
    }

    /** Null when the file is fine, otherwise what to tell the learner. */
    fun problem(kind: StudyKind, f: PickedFile): String? = when {
        f.mime !in allowed[kind].orEmpty() -> "This file type isn't supported here. Try a PDF, JPG/PNG photo or MP4 video."
        f.size > MAX_BYTES -> "This file is bigger than 50 MB. Try a shorter video or a smaller file."
        else -> null
    }

    fun userId(accessToken: String): String? = runCatching {
        val payload = accessToken.split(".")[1]
        JSONObject(String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))).optString("sub").takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun Request.Builder.auth(token: String) = header("Authorization", "Bearer $token").header("apikey", SupabaseConfig.DEFAULT_ANON_KEY)

    /** YouTube links become a video lesson; any other web page (news, article) becomes an article lesson. */
    fun linkKind(link: String): StudyKind {
        val host = runCatching { java.net.URI(link.trim()).host.orEmpty().lowercase() }.getOrDefault("")
        return if (host == "youtu.be" || host.endsWith("youtube.com")) StudyKind.YouTube else StudyKind.Article
    }

    suspend fun startFromLink(context: Context, accessToken: String?, link: String, helpLanguage: String, level: Int): StudyStart =
        if (linkKind(link) == StudyKind.YouTube) start(accessToken, JSONObject().put("kind", "youtube").put("youtube_url", link.trim()), helpLanguage, level)
        else start(accessToken, JSONObject().put("kind", "article").put("article_url", link.trim()), helpLanguage, level)

    suspend fun startFromFile(context: Context, accessToken: String?, kind: StudyKind, file: PickedFile, helpLanguage: String, level: Int): StudyStart =
        withContext(Dispatchers.IO) {
            if (accessToken.isNullOrBlank()) return@withContext StudyStart.NotReady("login")
            val uid = userId(accessToken) ?: return@withContext StudyStart.NotReady("login")
            problem(kind, file)?.let { return@withContext StudyStart.Error(it) }
            val ext = when (file.mime) {
                "application/pdf" -> "pdf"; "image/png" -> "png"; "image/webp" -> "webp"; "image/jpeg" -> "jpg"
                "video/3gpp" -> "3gp"; "video/webm" -> "webm"; "video/quicktime" -> "mov"; else -> "mp4"
            }
            val path = "$uid/${UUID.randomUUID()}.$ext"
            val body = object : RequestBody() {
                override fun contentType(): MediaType = file.mime.toMediaType()
                override fun contentLength(): Long = file.size
                override fun writeTo(sink: BufferedSink) {
                    context.contentResolver.openInputStream(file.uri)!!.source().use { sink.writeAll(it) }
                }
            }
            val up = Request.Builder().url("${SupabaseConfig.BASE_URL}/storage/v1/object/en-study/$path").auth(accessToken)
                .header("x-upsert", "false").post(body).build()
            val ok = runCatching { http.newCall(up).execute().use { it.isSuccessful } }.getOrElse { return@withContext StudyStart.NotReady("offline") }
            if (!ok) return@withContext StudyStart.Error("Couldn't upload this file. Please try again.")
            val title = file.name.substringBeforeLast('.').replace('_', ' ').take(60)
            start(accessToken, JSONObject().put("kind", kind.key).put("path", path).put("mime", file.mime).put("title", title), helpLanguage, level)
        }

    private suspend fun start(accessToken: String?, body: JSONObject, helpLanguage: String, level: Int): StudyStart = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank()) return@withContext StudyStart.NotReady("login")
        body.put("help_language", helpLanguage).put("level", level)
        val request = Request.Builder().url("${SupabaseConfig.BASE_URL}/functions/v1/english-study").auth(accessToken)
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        runCatching {
            http.newCall(request).execute().use { r ->
                val o = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrDefault(JSONObject())
                when {
                    r.isSuccessful && o.optString("id").isNotBlank() -> StudyStart.Started(o.getString("id"))
                    r.code == 503 || r.code == 404 -> StudyStart.NotReady("not_configured")
                    r.code == 401 -> StudyStart.NotReady("login")
                    else -> StudyStart.Error(o.optString("error").ifBlank { "Couldn't start. Please try again." })
                }
            }
        }.getOrElse { StudyStart.NotReady("offline") }
    }

    suspend fun get(accessToken: String?, id: String): Study? = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank()) return@withContext null
        val r = Request.Builder().url("${SupabaseConfig.BASE_URL}/rest/v1/en_studies?id=eq.$id&select=*").auth(accessToken).get().build()
        runCatching { http.newCall(r).execute().use { res -> JSONArray(res.body?.string().orEmpty()).optJSONObject(0)?.let(Study::fromRow) } }.getOrNull()
    }

    suspend fun recent(accessToken: String?): List<Study>? = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank()) return@withContext null
        val r = Request.Builder()
            .url("${SupabaseConfig.BASE_URL}/rest/v1/en_studies?select=id,kind,title,status,error,created_at&order=created_at.desc&limit=12")
            .auth(accessToken).get().build()
        runCatching {
            http.newCall(r).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val a = JSONArray(res.body?.string().orEmpty())
                (0 until a.length()).map { Study.fromRow(a.getJSONObject(it)) }
            }
        }.getOrNull()
    }

    suspend fun delete(accessToken: String?, id: String): Boolean = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank()) return@withContext false
        val r = Request.Builder().url("${SupabaseConfig.BASE_URL}/rest/v1/en_studies?id=eq.$id").auth(accessToken).delete().build()
        runCatching { http.newCall(r).execute().use { it.isSuccessful } }.getOrDefault(false)
    }
}
