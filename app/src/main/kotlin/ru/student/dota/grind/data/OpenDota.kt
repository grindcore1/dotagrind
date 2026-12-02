package ru.student.dota.grind.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.student.dota.grind.model.Match
import ru.student.dota.grind.model.Player
import ru.student.dota.grind.model.Profile

interface DotaSource {
    fun search(query: String): List<Player>
    fun profile(id: Long): Profile
    fun match(id: Long): Match
    fun avatar(id: Long): String
}

class ApiFailure(message: String) : IOException(message)

class OpenDota : DotaSource {
    private val knownAvatars = ConcurrentHashMap<Long, String>()
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    override fun search(query: String): List<Player> = DotaJson.search(get("/search?q=" + URLEncoder.encode(query, "UTF-8")))
        .onEach { if (it.avatar.isNotBlank()) knownAvatars[it.id] = it.avatar }

    override fun profile(id: Long): Profile {
        val route = "/players/" + id
        val raw = get(route)
        val total = try { get(route + "/wl") } catch (_: IOException) { null }
        val recent = try { get(route + "/recentMatches") } catch (_: IOException) { "[]" }
        return DotaJson.profile(id, raw, recent, total)
            .also { if (it.player.avatar.isNotBlank()) knownAvatars[id] = it.player.avatar }
    }

    override fun match(id: Long): Match = DotaJson.match(get("/matches/" + id)).also {
        if (it.id != id) throw ApiFailure("OpenDota вернула другой матч.")
    }

    override fun avatar(id: Long): String = knownAvatars[id]
        ?: DotaJson.profileAvatar(get("/players/" + id)).also { knownAvatars[id] = it }

    private fun get(path: String): String {
        val request = Request.Builder().url("https://api.opendota.com/api" + path)
            .header("Accept", "application/json")
            .header("User-Agent", "DotaGrind-Android/1.2")
            .build()
        return http.newCall(request).execute().use { response ->
            when (response.code) {
                200 -> response.body?.byteStream()?.let(::readUtf8)
                    ?: throw ApiFailure("OpenDota вернула пустой ответ.")
                404 -> throw ApiFailure("OpenDota не нашла эти данные. Проверьте ID.")
                429 -> throw ApiFailure("Лимит запросов OpenDota. Повторите позже.")
                in 500..599 -> throw ApiFailure("OpenDota временно недоступна.")
                else -> throw ApiFailure("OpenDota не смогла выполнить запрос.")
            }
        }
    }

    companion object {
        internal fun readUtf8(source: InputStream): String {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = source.read(buffer)
                if (count < 0) break
                if (output.size() + count > 12 * 1024 * 1024) throw ApiFailure("Ответ OpenDota слишком большой.")
                output.write(buffer, 0, count)
            }
            return output.toString("UTF-8")
        }
    }
}
