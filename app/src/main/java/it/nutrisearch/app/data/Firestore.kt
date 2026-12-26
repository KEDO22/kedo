package it.nutrisearch.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Valore timestamp di Firestore (stringa ISO-8601, es. 2025-11-13T18:20:00.123Z). */
data class Timestamp(val iso: String)

data class Doc(val id: String, val fields: Map<String, Any?>)

class FirestoreException(val code: Int, message: String) : IOException(message)

/**
 * Client minimale per l'API REST di Cloud Firestore.
 * Usa lo stesso progetto della webapp, quindi i dati restano condivisi.
 */
class Firestore(
    projectId: String,
    private val apiKey: String,
    private val baseUrl: String = "https://firestore.googleapis.com/v1",
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val docsRoot = "projects/$projectId/databases/(default)/documents"

    suspend fun list(collection: String): List<Doc> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Doc>()
        var token: String? = null
        do {
            val q = buildString {
                append("pageSize=300")
                if (token != null) append("&pageToken=").append(enc(token!!))
            }
            val json = request("GET", "$docsRoot/$collection", q, null)
            val arr = json?.optJSONArray("documents")
            if (arr != null) for (i in 0 until arr.length()) out += decodeDoc(arr.getJSONObject(i))
            token = json?.optString("nextPageToken")?.takeIf { it.isNotEmpty() }
        } while (token != null)
        out
    }

    suspend fun get(path: String): Doc? = withContext(Dispatchers.IO) {
        try {
            request("GET", "$docsRoot/$path", null, null)?.let(::decodeDoc)
        } catch (e: FirestoreException) {
            if (e.code == 404) null else throw e
        }
    }

    suspend fun create(collection: String, fields: Map<String, Any?>): Doc = withContext(Dispatchers.IO) {
        val body = JSONObject().put("fields", encodeFields(fields))
        decodeDoc(request("POST", "$docsRoot/$collection", null, body)!!)
    }

    /**
     * Aggiorna un documento. Con [mask] aggiorna solo quei campi (merge),
     * senza, sostituisce l'intero documento. In entrambi i casi lo crea se non esiste.
     */
    suspend fun patch(path: String, fields: Map<String, Any?>, mask: Collection<String>? = null) =
        withContext(Dispatchers.IO) {
            val q = mask?.joinToString("&") { "updateMask.fieldPaths=" + enc(it) }
            request("PATCH", "$docsRoot/$path", q, JSONObject().put("fields", encodeFields(fields)))
            Unit
        }

    suspend fun delete(path: String) = withContext(Dispatchers.IO) {
        request("DELETE", "$docsRoot/$path", null, null)
        Unit
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun request(method: String, path: String, query: String?, body: JSONObject?): JSONObject? {
        val url = buildString {
            append(baseUrl).append('/').append(path)
            append("?key=").append(enc(apiKey))
            if (!query.isNullOrEmpty()) append('&').append(query)
        }
        val reqBody = body?.toString()?.toRequestBody(JSON)
        val req = Request.Builder().url(url).header("Accept", "application/json")
            .method(method, reqBody).build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw FirestoreException(resp.code, "Firestore $method ${resp.code}: ${text.take(300)}")
            return if (text.isBlank()) null else JSONObject(text)
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun decodeDoc(o: JSONObject): Doc {
            val name = o.optString("name")
            val fields = o.optJSONObject("fields")?.let(::decodeFields) ?: emptyMap()
            return Doc(name.substringAfterLast('/'), fields)
        }

        fun decodeFields(o: JSONObject): Map<String, Any?> =
            o.keys().asSequence().associateWith { decodeValue(o.getJSONObject(it)) }

        fun decodeValue(v: JSONObject): Any? = when {
            v.has("stringValue") -> v.getString("stringValue")
            v.has("integerValue") -> v.get("integerValue").toString().toLong()
            v.has("doubleValue") -> v.get("doubleValue").toString().toDouble()
            v.has("booleanValue") -> v.getBoolean("booleanValue")
            v.has("timestampValue") -> Timestamp(v.getString("timestampValue"))
            v.has("nullValue") -> null
            v.has("mapValue") -> v.getJSONObject("mapValue").optJSONObject("fields")?.let(::decodeFields) ?: emptyMap<String, Any?>()
            v.has("arrayValue") -> {
                val arr = v.getJSONObject("arrayValue").optJSONArray("values") ?: JSONArray()
                (0 until arr.length()).map { decodeValue(arr.getJSONObject(it)) }
            }
            else -> null
        }

        fun encodeFields(m: Map<String, Any?>): JSONObject =
            JSONObject().also { o -> m.forEach { (k, v) -> o.put(k, encodeValue(v)) } }

        fun encodeValue(v: Any?): JSONObject = when (v) {
            null -> JSONObject().put("nullValue", JSONObject.NULL)
            is String -> JSONObject().put("stringValue", v)
            is Boolean -> JSONObject().put("booleanValue", v)
            is Int, is Long -> JSONObject().put("integerValue", v.toString())
            is Number -> JSONObject().put("doubleValue", v.toDouble())
            is Timestamp -> JSONObject().put("timestampValue", v.iso)
            is Map<*, *> -> JSONObject().put(
                "mapValue",
                JSONObject().put("fields", encodeFields(v.entries.associate { it.key.toString() to it.value })),
            )
            is List<*> -> JSONObject().put(
                "arrayValue",
                JSONObject().put("values", JSONArray().also { a -> v.forEach { a.put(encodeValue(it)) } }),
            )
            else -> JSONObject().put("stringValue", v.toString())
        }
    }
}
