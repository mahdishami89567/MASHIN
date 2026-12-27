package com.example

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast

internal object MyketIntents {
    private const val MARKET = "ir.mservices.market"

    @Suppress("DEPRECATION")
    private fun supports(context: Context, minimum: Int): Boolean {
        val version = try {
            context.packageManager.getPackageInfo(MARKET, 0).versionName
        } catch (_: PackageManager.NameNotFoundException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        val fields = version?.split('.') ?: return false
        fun part(index: Int) = fields.getOrNull(index)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
        return part(0)*1000000 + part(1)*1000 + part(2) >= minimum
    }

    private fun launch(context: Context, uri: String, marketOnly: Boolean): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        if (marketOnly) intent.setPackage(MARKET)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun checkUpdate(context: Context) {
        if (supports(context, 9_008_009)) {
            launch(context, "myket://check-update?id=${context.packageName}", true)
        }
    }

    private val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(?:[.][A-Za-z][A-Za-z0-9_]*)+")
    private val http by lazy {
        okhttp3.OkHttpClient.Builder().callTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(false).build()
    }

    suspend fun promotions(): List<Pair<String, String>> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val request = okhttp3.Request.Builder()
                .url("https://nabzekhiaban-rooms.sititehran73.workers.dev/promotions").build()
            try {
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList<Pair<String,String>>()
                    val data = org.json.JSONObject(response.body!!.string()).getJSONArray("links")
                    (0 until minOf(data.length(), 5)).mapNotNull { index ->
                        val entry = data.optJSONObject(index) ?: return@mapNotNull null
                        val title = entry.optString("title").trim()
                        val id = entry.optString("id")
                        if (title.length in 1..48 && id.length <= 150 && packagePattern.matches(id))
                            title to id else null
                    }
                }
            } catch (_: java.io.IOException) { emptyList() }
              catch (_: org.json.JSONException) { emptyList() }
        }

    fun details(context: Context, id: String) {
        if (!packagePattern.matches(id)) return
        if (supports(context, 10_004_003) && launch(context, "myket://modal?id=$id", true)) return
        if (!launch(context, "https://myket.ir/app/$id", false)) {
            Toast.makeText(context, "برای دیدن صفحهٔ بازی، مایکت یا مرورگر نصب کنید.", Toast.LENGTH_SHORT).show()
        }
    }
}
