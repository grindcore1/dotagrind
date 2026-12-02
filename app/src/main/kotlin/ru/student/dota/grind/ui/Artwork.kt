package ru.student.dota.grind.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal class Artwork(context: Context) : AutoCloseable {
    private val main = Handler(Looper.getMainLooper())
    private val workers = Executors.newFixedThreadPool(4)
    private val http = OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "image-cache"), 24L * 1024 * 1024))
        .callTimeout(10, TimeUnit.SECONDS).followRedirects(false).build()
    private val memory = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val waiting = mutableMapOf<String, MutableList<WeakReference<ImageView>>>()
    private var closed = false

    fun show(view: ImageView, raw: String, fallback: String = "") {
        if (closed) return
        val url = validated(raw) ?: validated(fallback) ?: return
        memory.get(url)?.let { image -> view.setImageBitmap(image); return }
        waiting[url]?.let { pending -> pending.add(WeakReference(view)); return }
        waiting[url] = mutableListOf(WeakReference(view))
        workers.execute {
            val bitmap = try { fetch(url) } catch (_: IOException) { null }
            main.post {
                if (closed) return@post
                val views = waiting.remove(url).orEmpty()
                if (bitmap != null) {
                    memory.put(url, bitmap)
                    views.forEach { it.get()?.setImageBitmap(bitmap) }
                } else if (fallback.isNotBlank() && validated(fallback) != url) {
                    views.forEach { reference -> reference.get()?.let { show(it, fallback) } }
                }
            }
        }
    }

    private fun validated(raw: String): String? {
        val reference = if (raw.startsWith("/apps/dota2/images/")) {
            "https://cdn.cloudflare.steamstatic.com" + raw.trimEnd('?')
        } else raw
        val url = reference.toHttpUrlOrNull() ?: return null
        if (!url.isHttps) return null
        return if (url.host.endsWith(".steamstatic.com") || url.host == "steamcdn-a.akamaihd.net")
            url.toString() else null
    }

    private fun fetch(url: String): Bitmap? {
        return http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val stream = response.body?.byteStream() ?: return@use null
            val output = ByteArrayOutputStream()
            val block = ByteArray(4096)
            while (true) {
                val count = stream.read(block)
                if (count < 0) break
                if (output.size() + count > 512 * 1024) return@use null
                output.write(block, 0, count)
            }
            val bytes = output.toByteArray()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth !in 1..1024 || bounds.outHeight !in 1..1024) return@use null
            val options = BitmapFactory.Options().apply {
                while (bounds.outWidth / inSampleSize.coerceAtLeast(1) > 176) {
                    inSampleSize = inSampleSize.coerceAtLeast(1) * 2
                }
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        }
    }

    override fun close() {
        closed = true
        waiting.clear()
        workers.shutdownNow()
        http.dispatcher.cancelAll()
        try { http.cache?.close() } catch (_: IOException) { }
    }
}
