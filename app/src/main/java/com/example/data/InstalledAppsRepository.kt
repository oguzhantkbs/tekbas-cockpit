package com.example.data

import com.example.integrations.McuHeadUnitBridge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstalledAppsRepository(private val context: Context) {

    @Volatile
    private var cachedApps: List<InstalledAppInfo>? = null

    suspend fun loadInstalledApps(forceRefresh: Boolean = false): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cachedApps?.let { return@withContext it }
        }

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val ownPackage = context.packageName

        val result = resolveInfos
            .asSequence()
            .filter { it.activityInfo != null && it.activityInfo.packageName != ownPackage }
            .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
            .map { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo
                val pkg = activityInfo.packageName
                val label = runCatching { resolveInfo.loadLabel(pm).toString() }.getOrDefault(pkg)
                val iconBitmap: ImageBitmap? = runCatching {
                    resolveInfo.loadIcon(pm).toBitmap(width = 64, height = 64).asImageBitmap()
                }.getOrNull()

                val category = classifyApp(pkg, label, activityInfo.applicationInfo)
                InstalledAppInfo(
                    packageName = pkg,
                    activityName = activityInfo.name,
                    label = label,
                    category = category,
                    icon = iconBitmap
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
        var btMediaSeen = false
        val deduplicated = result.filter { app ->
            if (app.category != AppCategory.MEDIA) return@filter true
            val low = "{app.packageName} {app.label}".lowercase()
            val isBtMedia = "bluetooth" in low || "a2dp" in low || "btmusic" in low || "bt music" in low || "bt müzik" in low
            if (!isBtMedia) return@filter true
            if (!btMediaSeen) {
                btMediaSeen = true
                true
            } else {
                false
            }
        }
        cachedApps = deduplicated
        deduplicated
    }

    private fun isAudioOrMediaApp(pkgOrLabel: String): Boolean {
        val lower = pkgOrLabel.lowercase()
        return listOf(
            "music", "müzik", "a2dp", "audio", "media", "medya", "player", "radio", "radyo", "video", "spotify", "youtube"
        ).any { it in lower }
    }

    private fun isSearchOrBrowserApp(pkgOrLabel: String): Boolean {
        val lower = pkgOrLabel.lowercase()
        return listOf(
            "googlequicksearchbox", "velvet", "search", "tarayıcı", "browser", "chrome",
            "assistant", "asistan", "bard", "gemini", "lens", "microphone", "mikrofon",
            "headphone", "kulaklık", "megaphone"
        ).any { it in lower }
    }

    private val phoneWordRegex = Regex("(?<![a-z])phone(?![a-z])")

    private fun classifyApp(
        packageName: String,
        label: String,
        appInfo: ApplicationInfo?
    ): AppCategory {
        val combined = "$packageName $label".lowercase()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_MAPS -> return AppCategory.NAVIGATION
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.MEDIA
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.COMMUNICATION
            }
        }
        return when {
            listOf("maps", "waze", "navi", "yandex", "osmand", "sygic", "here", "harita").any { it in combined } ->
                AppCategory.NAVIGATION
            isAudioOrMediaApp(combined) || listOf("vlc", "tunein", "podcast", "deezer", "tidal", "sound", "aux", "dsp").any { it in combined } ->
                AppCategory.MEDIA
            !isSearchOrBrowserApp(combined) && (
                phoneWordRegex.containsMatchIn(combined) ||
                    listOf(
                        "dialer", "telecom", "incallui", "btphone", "bt_phone", "bt.phone", "btcall",
                        "handsfree", "contacts", "messaging", "whatsapp", "telegram", "telefon",
                        "mesaj", "rehber", "bt arama", "syu.bt", "ts.bt", "tw.bt", "fyt.bt", "xyauto.bt"
                    ).any { it in combined }
                ) ->
                AppCategory.COMMUNICATION
            else -> AppCategory.ALL
        }
    }

    fun launchApp(app: InstalledAppInfo): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(fallback); true }.getOrDefault(false)
            } else {
                false
            }
        }
    }

    fun findAndroidAutoReceiverApp(installedApps: List<InstalledAppInfo> = emptyList()): InstalledAppInfo? {
        val apps = installedApps.ifEmpty { cachedApps.orEmpty() }
        val receiverKeywords = listOf("com.zjinnova.zlink", "com.carletter.car", "gb.xxy.hr", "com.syu.carlink", "tlink", "zlink", "headunit reloaded", "carlink")
        return receiverKeywords.firstNotNullOfOrNull { kw ->
            apps.firstOrNull { "${it.packageName} ${it.label}".lowercase().contains(kw) }
        }
    }

    fun launchPassengerYouTube(query: String? = null, splitAdjacent: Boolean = true): Boolean {
        val flags = if (splitAdjacent) Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK else Intent.FLAG_ACTIVITY_NEW_TASK
        val ytIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
        if (query.isNullOrBlank() && ytIntent != null) {
            ytIntent.addFlags(flags)
            if (runCatching { context.startActivity(ytIntent); true }.getOrDefault(false)) return true
        }
        val url = if (query.isNullOrBlank()) "https://m.youtube.com" else "https://m.youtube.com/results?search_query=${Uri.encode(query)}"
        return runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { addFlags(flags) }); true }.getOrDefault(false)
    }

    fun launchNavigation(query: String? = null, splitAdjacent: Boolean = false): Boolean {
        val flags = if (splitAdjacent) Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK else Intent.FLAG_ACTIVITY_NEW_TASK
        val gmapsUri = if (query.isNullOrBlank()) Uri.parse("geo:0,0?q=") else Uri.parse("google.navigation:q=${Uri.encode(query)}&mode=d")
        val gmapsIntent = Intent(Intent.ACTION_VIEW, gmapsUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(flags)
        }
        if (runCatching { context.startActivity(gmapsIntent); true }.getOrDefault(false)) return true
        val uri = if (query.isNullOrBlank()) {
            Uri.parse("geo:0,0?q=")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchDialer(installedApps: List<InstalledAppInfo> = emptyList()): Boolean {
        if (McuHeadUnitBridge.launchBluetoothPhone(context)) return true
        val pm = context.packageManager
        val ownPackage = context.packageName
        val apps = installedApps.ifEmpty { cachedApps.orEmpty() }

        // 1) Try standard ACTION_DIAL first, excluding ourselves, audio/media apps, and search/browser apps.
        val dialIntents = listOf(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
            Intent(Intent.ACTION_DIAL)
        )
        for (intent in dialIntents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = intent.resolveActivity(pm) ?: continue
            val pkgLabel = "${resolved.packageName} ${resolved.className}".lowercase()
            if (resolved.packageName != ownPackage &&
                !isAudioOrMediaApp(pkgLabel) &&
                !isSearchOrBrowserApp(pkgLabel)
            ) {
                val started = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                if (started) return true
            }
        }

        // 2) Aftermarket car head units use dedicated BT Phone / Dialer apps instead of ACTION_DIAL.
        //    Strictly exclude Bluetooth Music / A2DP / Audio apps and Search/Browser apps (like Google Arama).
        val btPhoneKeywords = listOf(
            "com.google.android.dialer", "com.android.phone", "com.samsung.android.dialer",
            "btphone", "bt_phone", "bt.phone", "btcall", "syu.bt", "ts.bt", "tw.bt", "fyt.bt", "xyauto.bt",
            "bluetooth phone", "bt arama", "telefon arama", "handsfree", "incallui", "telecom", "dialer", "telefon"
        )
        val nonMediaNonSearchApps = apps.filter { app ->
            val combined = "${app.packageName} ${app.label}".lowercase()
            !isAudioOrMediaApp(combined) && !isSearchOrBrowserApp(combined)
        }
        val btApp = btPhoneKeywords.firstNotNullOfOrNull { kw ->
            nonMediaNonSearchApps.firstOrNull { app ->
                val text = "${app.packageName} ${app.label}".lowercase()
                kw in text
            }
        } ?: nonMediaNonSearchApps.firstOrNull { app ->
            val text = "${app.packageName} ${app.label}".lowercase()
            phoneWordRegex.containsMatchIn(text)
        } ?: nonMediaNonSearchApps.firstOrNull { app ->
            val text = "${app.packageName} ${app.label}".lowercase()
            "rehber" in text || "contacts" in text
        }

        if (btApp != null && launchApp(btApp)) {
            return true
        }

        // NOTE: Intentionally do NOT fire Intent.ACTION_CALL_BUTTON — on many aftermarket
        // Android head units it triggers Bluetooth/Music broadcast loops and screen flicker.
        return false
    }

    fun launchRadio(installedApps: List<InstalledAppInfo> = emptyList()): Boolean {
        val apps = installedApps.ifEmpty { cachedApps.orEmpty() }
        val radioKeywords = listOf(
            "navradio", "fmradio", "fm_radio", "fm.radio", "com.android.fmradio",
            "syu.radio", "ts.radio", "tw.radio", "fyt.radio", "xyauto.radio",
            "spiritfm", "radyo", "radio", "tunein", "karnaval", "powerfm", "kralfm"
        )
        val radioApp = radioKeywords.firstNotNullOfOrNull { kw ->
            apps.firstOrNull { app ->
                val text = "${app.packageName} ${app.label}".lowercase()
                !isSearchOrBrowserApp(text) && kw in text
            }
        }
        return if (radioApp != null) launchApp(radioApp) else false
    }

    fun openSystemSetting(action: String): Boolean {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                )
                true
            }.getOrDefault(false)
        }
    }
}
