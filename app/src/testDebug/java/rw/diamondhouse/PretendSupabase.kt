package rw.diamondhouse

import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.Instant
import kotlin.concurrent.thread

/** Answers like Supabase does, on this laptop. The real save_backup is tested against Postgres in supabase/tests. */
class PretendSupabase : AutoCloseable {
    class Saved(val revision: Long, val device: String, val keep: Boolean, val tenants: Int, val payments: Int, val data: String)

    private val socket = ServerSocket(0, 20, InetAddress.getLoopbackAddress())
    val url = "http://127.0.0.1:${socket.localPort}"
    val saved = mutableListOf<Saved>()
    /** No answer at all, like a phone with no internet. */
    @Volatile var offline = false
    @Volatile var loginEnded = false
    /** What went wrong on this side, to tell a broken test from a broken app. */
    val faults = java.util.concurrent.CopyOnWriteArrayList<String>()
    private var tokens = 1

    init { thread(isDaemon = true) { while (!socket.isClosed) try { answer(socket.accept()) } catch (e: Exception) { if (!socket.isClosed) faults += e.toString() } } }

    @Synchronized fun save(device: String, data: String, tenants: Int = 1, keep: Boolean = false) {
        saved += Saved((saved.lastOrNull()?.revision ?: 0) + 1, device, keep, tenants, 0, data)
    }

    private fun answer(s: Socket) = s.use {
        if (offline) return@use
        val input = DataInputStream(s.getInputStream())
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.readByte().toInt().toChar())
        val path = head.split(" ")[1]
        val size = Regex("content-length: (\\d+)", RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)?.toInt() ?: 0
        val body = ByteArray(size).also(input::readFully).decodeToString()
        val (status, text) = reply(path, body, head.contains("Bearer access-$tokens\r\n"))
        val bytes = text.toByteArray()
        s.getOutputStream().apply {
            write("HTTP/1.1 $status X\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(bytes); flush()
        }
    }

    @Synchronized private fun reply(path: String, body: String, allowed: Boolean): Pair<Int, String> {
        if (path.startsWith("/auth/v1/token")) {
            val b = JSONObject(body)
            val ok = if ("refresh" in path) !loginEnded && b.getString("refresh_token") == "refresh-$tokens" else b.getString("password") in setOf("right", "RIGHT1")
            if (!ok) return 400 to """{"code":400,"error_code":"invalid_credentials","msg":"Invalid"}"""
            tokens++
            return 200 to """{"access_token":"access-$tokens","refresh_token":"refresh-$tokens","expires_in":3600,"user":{"email":"manager@diamondhouse.example"}}"""
        }
        if (!allowed) return 401 to """{"message":"JWT expired"}"""
        return when {
            "logout" in path -> 204 to ""
            "select=data" in path -> 200 to JSONArray(saved.filter { path.endsWith("eq.${it.revision}") }.map { JSONObject().put("data", JSONObject(it.data)) }).toString()
            "/backups" in path -> 200 to JSONArray(
                saved.reversed().map {
                    JSONObject().put("revision", it.revision).put("saved_at", Instant.parse("2026-12-15T10:00:00.123456Z").toString().replace("Z", "+00:00"))
                        .put("tenants", it.tenants).put("payments", it.payments).put("device", it.device)
                },
            ).toString()
            else -> {
                val b = JSONObject(body)
                val newest = saved.lastOrNull()?.revision ?: 0
                if (b.getLong("expected") != newest) return 400 to """{"code":"P0001","message":"CHANGED_ELSEWHERE"}"""
                saved.removeAll { it.device == b.getString("phone") && !it.keep }
                saved += Saved(newest + 1, b.getString("phone"), b.getBoolean("keep_copy"), b.getInt("tenant_count"), b.getInt("payment_count"), b.getJSONObject("contents").toString())
                200 to "${newest + 1}"
            }
        }
    }

    override fun close() = socket.close()
}
