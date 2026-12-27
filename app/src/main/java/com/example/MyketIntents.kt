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

    fun details(context: Context) {
        val id = context.packageName
        if (supports(context, 10_004_003) && launch(context, "myket://modal?id=$id", true)) return
        if (!launch(context, "https://myket.ir/app/$id", false)) {
            Toast.makeText(context, "برای دیدن صفحهٔ بازی، مایکت یا مرورگر نصب کنید.", Toast.LENGTH_SHORT).show()
        }
    }
}
