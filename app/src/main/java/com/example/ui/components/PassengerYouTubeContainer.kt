package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale

private class YoutubeAudioBridge(
    private val mainHandler: Handler,
    private val onStateChanged: (Boolean) -> Unit
) {
    @JavascriptInterface
    fun onPlaybackState(playing: Boolean) {
        mainHandler.post { onStateChanged(playing) }
    }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun PassengerYouTubeContainer(
    isStageVisible: Boolean = true,
    pauseSignalToken: Int = 0,
    onYoutubePlaybackChanged: (Boolean) -> Unit = {},
    onLaunchExternalSplit: () -> Unit,
    onBackToMap: () -> Unit = {},
    onCloseContainer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    var audioOnlyMode by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(100) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val latestPlaybackCallback by rememberUpdatedState(onYoutubePlaybackChanged)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    LaunchedEffect(pauseSignalToken) {
        if (pauseSignalToken > 0) {
            webViewRef?.evaluateJavascript(
                "(function(){ document.querySelectorAll('video,audio').forEach(function(m){ try{ m.pause(); }catch(e){} }); })();",
                null
            )
            latestPlaybackCallback(false)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            latestPlaybackCallback(false)
            runCatching { customViewCallback?.onCustomViewHidden() }
            customVideoView = null
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    val containerModifier = if (isStageVisible) {
        modifier.fillMaxSize()
    } else {
        Modifier.size(1.dp).alpha(0f)
    }

    Surface(
        modifier = containerModifier,
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = {
                            val wv = webViewRef
                            if (customVideoView != null) {
                                customViewCallback?.onCustomViewHidden()
                                customVideoView = null
                            } else if (wv != null && wv.canGoBack()) {
                                wv.goBack()
                            } else {
                                onBackToMap()
                            }
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { webViewRef?.loadUrl("https://m.youtube.com") },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = "Ana Sayfa", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Yenile", tint = palette.textSecondary, modifier = Modifier.size(19.dp))
                    }
                    OutlinedButton(
                        onClick = onBackToMap,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.height(34.dp).padding(start = 4.dp)
                    ) {
                        Icon(Icons.Filled.Map, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Harita (Ses Süzer)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(start = 5.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { audioOnlyMode = !audioOnlyMode },
                        border = BorderStroke(1.dp, if (audioOnlyMode) palette.accent else palette.border),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Filled.Brightness2, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                        Text(
                            text = if (audioOnlyMode) "Ekranı Aç" else "Gece Perdesi",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(start = 5.dp)
                        )
                    }
                    IconButton(
                        onClick = onLaunchExternalSplit,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(palette.elevated)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Harici Uygulama", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = onCloseContainer,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(palette.elevated)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "YouTube Kapat", tint = palette.textPrimary, modifier = Modifier.size(17.dp))
                    }
                }
            }

            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = palette.accent,
                    trackColor = Color.Transparent
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setLayerType(View.LAYER_TYPE_HARDWARE, null)
                            setBackgroundColor(android.graphics.Color.BLACK)

                            addJavascriptInterface(
                                YoutubeAudioBridge(mainHandler) { playing ->
                                    latestPlaybackCallback(playing)
                                },
                                "TekbasYtBridge"
                            )

                            runCatching {
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(true)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                    cm.setAcceptThirdPartyCookies(this, true)
                                }
                            }

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                loadsImagesAutomatically = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                }
                                userAgentString = settings.userAgentString.replace("; wv", "").trim()
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    return interceptExternalEscape(view, request?.url?.toString())
                                }

                                @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                    return interceptExternalEscape(view, url)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    view?.evaluateJavascript(
                                        """
                                        (function() {
                                            if (!document.getElementById('tekbas-yt-clean')) {
                                                var st = document.createElement('style');
                                                st.id = 'tekbas-yt-clean';
                                                st.innerHTML = 'ytm-app-banner, ytm-mealbar-promo-renderer, .open-in-app, .smartbanner { display: none !important; }';
                                                document.head.appendChild(st);
                                            }
                                            if (!window.__tekbasMediaHooked) {
                                                window.__tekbasMediaHooked = true;
                                                document.addEventListener('play', function() {
                                                    if (window.TekbasYtBridge) window.TekbasYtBridge.onPlaybackState(true);
                                                }, true);
                                                document.addEventListener('pause', function() {
                                                    if (window.TekbasYtBridge) window.TekbasYtBridge.onPlaybackState(false);
                                                }, true);
                                                document.addEventListener('ended', function() {
                                                    if (window.TekbasYtBridge) window.TekbasYtBridge.onPlaybackState(false);
                                                }, true);
                                            }
                                        })();
                                        """.trimIndent(),
                                        null
                                    )
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    if (view == null) return
                                    customVideoView = view
                                    customViewCallback = callback
                                }

                                override fun onHideCustomView() {
                                    customVideoView = null
                                    customViewCallback?.onCustomViewHidden()
                                    customViewCallback = null
                                }
                            }

                            loadUrl("https://m.youtube.com")
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        wv.visibility = if (isStageVisible) View.VISIBLE else View.INVISIBLE
                        wv.isEnabled = isStageVisible
                    },
                    modifier = Modifier.fillMaxSize()
                )

                val fullView = customVideoView
                if (fullView != null && isStageVisible) {
                    AndroidView(
                        factory = { ctx -> FrameLayout(ctx).apply { setBackgroundColor(android.graphics.Color.BLACK) } },
                        update = { container ->
                            if (fullView.parent !== container) {
                                (fullView.parent as? ViewGroup)?.removeView(fullView)
                                container.removeAllViews()
                                container.addView(
                                    fullView,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (audioOnlyMode && isStageVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF080B10))
                            .clickable { audioOnlyMode = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Brightness2, contentDescription = null, tint = palette.accent, modifier = Modifier.size(32.dp))
                            Text(
                                text = "Gece Sürüş Perdesi • Yalnızca Ses Aktif",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFE2E8F0)
                            )
                            Text(
                                text = "Görüntüyü açmak için dokunun",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun interceptExternalEscape(view: WebView?, rawUrl: String?): Boolean {
    val url = rawUrl?.trim().orEmpty()
    if (url.isEmpty()) return false
    val lower = url.lowercase(Locale.US)

    if (lower.startsWith("https://") || lower.startsWith("http://")) {
        return false
    }

    if (lower.startsWith("intent://")) {
        val fallback = Regex("S\\.browser_fallback_url=([^;]+)")
            .find(url)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { Uri.decode(it) }
        if (!fallback.isNullOrBlank() && (fallback.startsWith("https://") || fallback.startsWith("http://"))) {
            view?.loadUrl(fallback)
            return true
        }
        val candidate = "https://" + url.removePrefix("intent://").substringBefore("#Intent")
        if (candidate.contains("youtube.com") || candidate.contains("youtu.be")) {
            view?.loadUrl(candidate)
        }
        return true
    }

    if (lower.startsWith("vnd.youtube:") || lower.startsWith("youtube:")) {
        val tail = url.substringAfter("://", url.substringAfter(":"))
        val videoId = tail.substringBefore("?").substringBefore("&").substringAfterLast("/").trim()
        if (videoId.isNotBlank()) {
            view?.loadUrl("https://m.youtube.com/watch?v=$videoId")
        }
        return true
    }

    return true
}