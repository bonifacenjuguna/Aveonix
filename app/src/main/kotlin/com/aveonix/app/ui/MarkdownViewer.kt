package com.aveonix.app.ui

import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.webkit.MimeTypeMap
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.core.FileKinds
import com.aveonix.core.Markdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val BASE = "https://aveonix.invalid/"

/** Puts pictures stored on the phone inside the page, so the WebView needs no file access. */
private fun inline(html: String, folder: File): String {
    var total = 0L
    return Regex("(<img\\b[^>]*?\\bsrc\\s*=\\s*[\"'])([^\"']+)", RegexOption.IGNORE_CASE).replace(html) { match ->
        val (start, source) = match.destructured
        if (':' in source) return@replace match.value // Online or already inline.
        val file = File(folder, Uri.decode(source.substringBefore('?').substringBefore('#'))).canonicalFile
        val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(FileKinds.extensionOf(file.name)).orEmpty()
        if (!file.path.startsWith("/storage/") || !type.startsWith("image/") || !file.isFile) return@replace match.value
        total += file.length()
        if (total > 20_000_000) match.value
        else "$start" + "data:$type;base64," + Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
    }
}

@Composable
internal fun MarkdownPage(model: AveonixViewModel, path: String, paper: String, ink: String, source: Boolean, onTap: () -> Unit) {
    val body by produceState<String?>(null, path, source) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                check(file.length() < 2_000_000)
                val text = file.readText()
                if (source) "<pre>${text.replace("&", "&amp;").replace("<", "&lt;")}</pre>"
                else inline(Markdown.html(text), file.parentFile!!)
            }.getOrDefault("<p>This file is too large or can\u2019t be read.</p>")
        }
    }
    val shown = body ?: return LinearProgressIndicator()
    val html = "<meta http-equiv=Content-Security-Policy content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:\">" +
        "<meta name=viewport content='width=device-width'><style>body{margin:16px;font:16px/1.6 sans-serif;background:$paper;color:$ink;overflow-wrap:anywhere}" +
        "h1,h2{border-bottom:1px solid #8884;padding-bottom:4px}a{color:#4c8dff}img{max-width:100%}" +
        "pre{overflow-x:auto;background:#8882;padding:12px;border-radius:8px}code{background:#8882;border-radius:4px}pre code{background:none}" +
        "blockquote{margin-left:0;padding-left:12px;border-left:4px solid #8886;opacity:.85}" +
        "table{display:block;overflow-x:auto;border-collapse:collapse}td,th{border:1px solid #8886;padding:4px 8px}</style>$shown"
    WebPage(
        onTap,
        {
            settings.javaScriptEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
        },
        update = { view ->
            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(web: WebView, request: WebResourceRequest): Boolean {
                    val url = request.url
                    if (!request.hasGesture()) return true // Nothing moves unless tapped.
                    if (url.toString().startsWith(BASE)) {
                        if (url.fragment != null && url.path == "/") return false
                        val target = File(File(path).parentFile, url.path.orEmpty().removePrefix("/")).canonicalFile
                        when {
                            !target.isFile || !target.path.startsWith("/storage/") -> model.show(R.string.no_app_for_file)
                            else -> model.openFile(model.entry(target))
                        }
                    } else if (url.scheme in setOf("http", "https", "mailto")) {
                        runCatching { web.context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                    }
                    return true
                }
            }
            view.settings.blockNetworkLoads = true
            if (view.tag != html) {
                view.tag = html
                view.loadDataWithBaseURL(BASE, html, "text/html", "utf-8", null)
            }
        },
    )
}
