package com.polat.gmapstopuremaps

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.TextView
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

class MainActivity : Activity() {

    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        statusView = TextView(this).apply {
            textSize = 16f
            setPadding(32, 32, 32, 32)
            text = "Waiting..."
        }
        setContentView(statusView)

        val sharedText =
            if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
                intent.getStringExtra(Intent.EXTRA_TEXT)
            } else {
                null
            }

        if (sharedText.isNullOrBlank()) {
            setStatus("No shared content received.")
            return
        }

        Thread {
            try {
                setStatus("Resolving link...")

                val rawUrl = extractFirstUrl(sharedText)
                if (rawUrl.isNullOrBlank()) {
                    setStatus("No link found.")
                    return@Thread
                }

                val finalUrl = resolveFinalUrl(rawUrl)

                val coords =
                    extractCoordinates(finalUrl)
                        ?: extractCoordinates(sharedText)
                        ?: geocodeFromPlaceText(extractPlaceText(finalUrl))

                if (coords == null) {
                    setStatus("Coordinates not found.\n\n$finalUrl")
                    return@Thread
                }

                writeCoordsToDownloads("${coords.first},${coords.second}")
                setStatus("Saved.\n\n${coords.first},${coords.second}")

                runOnUiThread {
                    statusView.postDelayed({ finish() }, 300)
                }
            } catch (e: Exception) {
                setStatus("Error: ${e.message}")
            }
        }.start()
    }

    private fun setStatus(text: String) {
        runOnUiThread {
            statusView.text = text
        }
    }

    private fun extractFirstUrl(text: String): String? {
        return Regex("""https?://\S+""").find(text)?.value?.trim()
    }

    private fun resolveFinalUrl(initialUrl: String): String {
        var currentUrl = initialUrl

        repeat(5) {
            try {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 10000
                    readTimeout = 10000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }

                conn.connect()
                val location = conn.getHeaderField("Location")
                conn.disconnect()

                if (location.isNullOrBlank()) return currentUrl
                currentUrl = URL(URL(currentUrl), location).toString()
            } catch (_: Exception) {
                return currentUrl
            }
        }

        return currentUrl
    }

    private fun extractCoordinates(input: String): Pair<String, String>? {
        val decoded = try {
            URLDecoder.decode(input, "UTF-8")
        } catch (_: Exception) {
            input
        }

        val patterns = listOf(
            Regex("""@(-?\d+\.\d+),(-?\d+\.\d+)"""),
            Regex("""!3d(-?\d+\.\d+)!4d(-?\d+\.\d+)"""),
            Regex("""[?&](?:q|query|destination)=(-?\d+\.\d+),(-?\d+\.\d+)""")
        )

        for (pattern in patterns) {
            val match = pattern.find(decoded)
            if (match != null) {
                return match.groupValues[1] to match.groupValues[2]
            }
        }

        return null
    }

    private fun extractPlaceText(url: String): String? {
        return try {
            val uri = Uri.parse(url)
            val segments = uri.pathSegments
            val placeIndex = segments.indexOf("place")
            if (placeIndex != -1 && placeIndex + 1 < segments.size) {
                URLDecoder.decode(segments[placeIndex + 1], "UTF-8").replace("+", " ")
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun geocodeFromPlaceText(placeText: String?): Pair<String, String>? {
        if (placeText.isNullOrBlank()) return null

        return try {
            val apiUrl =
                "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&q=" +
                        Uri.encode(placeText)

            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "GMapsToPureMaps/1.0")
            }

            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            conn.disconnect()

            val arr = JSONArray(body)
            if (arr.length() == 0) return null

            val obj = arr.getJSONObject(0)
            obj.getString("lat") to obj.getString("lon")
        } catch (_: Exception) {
            null
        }
    }

    private fun writeCoordsToDownloads(text: String) {
        val resolver = contentResolver
        val filename = "gmpm_coords_${System.currentTimeMillis()}.txt"

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/GMapsToPureMaps/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw Exception("File could not be created.")

        resolver.openOutputStream(uri, "w")?.use { out ->
            out.write(text.toByteArray())
        } ?: throw Exception("File could not be written.")

        val done = ContentValues().apply {
            put(MediaStore.MediaColumns.IS_PENDING, 0)
        }
        resolver.update(uri, done, null, null)
    }
}