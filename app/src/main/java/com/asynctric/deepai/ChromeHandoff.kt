// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.browser.customtabs.CustomTabsIntent
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object ChromeHandoff {

    private val executor = Executors.newSingleThreadExecutor()

    fun open(
        activity: Activity,
        port: Int,
        webView: WebView?,
        onResult: (Boolean, String) -> Unit
    ) {
        val base = "http://127.0.0.1:$port/"
        val cookie = runCatching {
            CookieManager.getInstance().getCookie(base)
        }.getOrNull()

        executor.execute {
            val credential = mintCredential(port, cookie)
            activity.runOnUiThread {
                if (credential != null) {
                    val url = "http://127.0.0.1:$port/pair#token=$credential"
                    val opened = launchInChrome(activity, Uri.parse(url))
                    onResult(opened, if (opened) "" else "no-browser")
                } else if (webView != null) {
                    mintViaWebView(activity, webView, port, onResult)
                } else {
                    val opened = launchInChrome(activity, Uri.parse(base))
                    onResult(opened, if (opened) "fallback" else "no-browser")
                }
            }
        }
    }

    fun openUrl(activity: Activity, uri: Uri): Boolean = launchInChrome(activity, uri)

    private fun mintCredential(port: Int, cookie: String?): String? {
        if (cookie.isNullOrBlank()) return null
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL("http://127.0.0.1:$port/api/auth/pairing-token")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Origin", "http://127.0.0.1:$port")
                setRequestProperty("Referer", "http://127.0.0.1:$port/")
                setRequestProperty("Cookie", cookie)
            }
            val body = """{"label":"Chrome on Android"}""".toByteArray()
            connection!!.outputStream.use { it.write(body) }
            val code = connection!!.responseCode
            val stream = if (code in 200..299) connection!!.inputStream else connection!!.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                JSONObject(text).optString("credential").takeIf { it.isNotBlank() }
            } else {
                Logs.add("[chrome] pairing-token HTTP $code")
                null
            }
        } catch (t: Throwable) {
            Logs.add("[chrome] pairing-token failed: ${t.message}")
            null
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun mintViaWebView(
        activity: Activity,
        webView: WebView,
        port: Int,
        onResult: (Boolean, String) -> Unit
    ) {
        val script = """
            (function() {
              return fetch('/api/auth/pairing-token', {
                method: 'POST',
                credentials: 'same-origin',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({label: 'Chrome on Android'})
              }).then(function(r) {
                return r.ok ? r.json() : null;
              }).then(function(j) {
                return j && j.credential ? j.credential : '';
              }).catch(function() { return ''; });
            })()
        """.trimIndent()
        webView.evaluateJavascript(script) { result ->
            val credential = parseCredential(result)
            if (credential != null) {
                val url = "http://127.0.0.1:$port/pair#token=$credential"
                val opened = launchInChrome(activity, Uri.parse(url))
                onResult(opened, if (opened) "webview" else "no-browser")
            } else {
                val opened = launchInChrome(activity, Uri.parse("http://127.0.0.1:$port/"))
                onResult(opened, if (opened) "fallback" else "no-browser")
            }
        }
    }

    private fun parseCredential(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null") return null
        val value = runCatching { JSONTokener(raw).nextValue() }.getOrNull()
        val candidate = when (value) {
            is String -> {
                runCatching { JSONObject(value).optString("credential") }
                    .getOrDefault(value)
            }
            is JSONObject -> value.optString("credential")
            else -> null
        }
        return candidate?.takeIf { it.isNotBlank() }
    }

    private fun launchInChrome(activity: Activity, uri: Uri): Boolean {
        val chrome = chromePackage(activity)
        val builder = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setUrlBarHidingEnabled(true)
            .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
        val customTabs = builder.build()
        if (chrome != null) customTabs.intent.setPackage(chrome)
        return try {
            customTabs.launchUrl(activity, uri)
            true
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_VIEW, uri)
            if (chrome != null) fallback.setPackage(chrome)
            try {
                activity.startActivity(fallback)
                true
            } catch (_: Throwable) {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun chromePackage(context: Context): String? {
        val candidates = listOf(
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.chrome.canary"
        )
        return candidates.firstOrNull { pkg ->
            runCatching {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, 0)
            }.isSuccess
        }
    }
}
// Mad By Jamal • Asynctric
