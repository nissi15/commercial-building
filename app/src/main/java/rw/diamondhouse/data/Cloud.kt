package rw.diamondhouse.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.OffsetDateTime

/** Signed in to Supabase. [access] lasts about an hour; [refresh] gets the next one and works once. */
class Session(val access: String, val refresh: String, val until: Instant, val email: String)

/** One copy of the building kept online. */
data class CloudCopy(val revision: Long, val savedAt: Instant, val tenants: Int, val payments: Int, val device: String)

/** Supabase answered, but said no. No answer at all is a plain IOException. */
class CloudRefused(val status: Int, message: String) : IOException(message)

/** The few Supabase calls the backup needs. Every call waits for the network, so use Dispatchers.IO. */
class Cloud(private val url: String, private val key: String) {
    val isSetUp get() = url.isNotEmpty() && key.isNotEmpty()

    fun signIn(email: String, password: String): Session =
        session(call("POST", "/auth/v1/token?grant_type=password", JSONObject().put("email", email).put("password", password)))

    fun renew(refresh: String): Session =
        session(call("POST", "/auth/v1/token?grant_type=refresh_token", JSONObject().put("refresh_token", refresh)))

    fun signOut(access: String) { call("POST", "/auth/v1/logout?scope=local", JSONObject(), access) }

    /** Newest first. */
    fun copies(access: String): List<CloudCopy> {
        val rows = JSONArray(call("GET", "/rest/v1/backups?select=revision,saved_at,tenants,payments,device&order=revision.desc", null, access))
        return List(rows.length()) {
            val r = rows.getJSONObject(it)
            CloudCopy(r.getLong("revision"), OffsetDateTime.parse(r.getString("saved_at")).toInstant(), r.getInt("tenants"), r.getInt("payments"), r.getString("device"))
        }
    }

    fun contents(access: String, revision: Long): String {
        val rows = JSONArray(call("GET", "/rest/v1/backups?select=data&revision=eq.$revision", null, access))
        if (rows.length() == 0) throw CloudRefused(404, "This copy is no longer kept")
        return rows.getJSONObject(0).getJSONObject("data").toString()
    }

    /** Returns the new revision. */
    fun save(access: String, expected: Long, copy: BuildingCopy, device: String, keep: Boolean): Long = call(
        "POST", "/rest/v1/rpc/save_backup",
        JSONObject().put("expected", expected).put("contents", JSONObject(copy.json)).put("tenant_count", copy.tenants)
            .put("payment_count", copy.payments).put("phone", device).put("keep_copy", keep),
        access,
    ).trim().toLong()

    private fun session(answer: String): Session = JSONObject(answer).let {
        Session(
            it.getString("access_token"), it.getString("refresh_token"),
            Instant.now().plusSeconds(it.getLong("expires_in")), it.getJSONObject("user").getString("email"),
        )
    }

    private fun call(method: String, path: String, body: JSONObject?, access: String? = null): String {
        val c = URL(url + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("apikey", key)
            if (access != null) c.setRequestProperty("Authorization", "Bearer $access")
            if (body != null) {
                c.setRequestProperty("Content-Type", "application/json")
                c.doOutput = true
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = c.responseCode
            val text = (if (status < 400) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
            if (status >= 400) throw CloudRefused(status, reason(text))
            return text
        } catch (e: JSONException) {
            throw IOException("Unreadable answer", e)
        } finally {
            c.disconnect()
        }
    }

    private fun reason(text: String): String = try {
        val o = JSONObject(text)
        listOf("error_code", "message", "msg", "error_description").firstNotNullOfOrNull { n -> o.optString(n).ifEmpty { null } } ?: text.take(200)
    } catch (_: JSONException) {
        text.take(200)
    }
}
