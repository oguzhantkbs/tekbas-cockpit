package com.example.integrations

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import java.io.File

object McuHeadUnitBridge {
    private const val PREFS_NAME = "tekbas_mcu_bridge"
    private const val KEY_BT_PKG = "bt_dialer_pkg"

    private val knownBtPackages = listOf(
        "com.syu.bt",
        "com.ts.bt",
        "com.autochips.bluetooth",
        "com.xyauto.bt",
        "com.microntek.bluetooth",
        "com.fyt.bt",
        "com.tw.bt",
        "com.ankai.bt",
        "com.anker.bluetooth",
        "com.android.car.dialer"
    )

    private val knownFileManagers = listOf(
        "com.syu.filemanager",
        "com.ts.filemanager",
        "com.xyauto.filemanager",
        "com.estrongs.android.pop",
        "com.alphainventor.filemanager",
        "com.mi.android.globalFileexplorer",
        "com.sec.android.app.myfiles",
        "com.google.android.documentsui",
        "com.android.documentsui"
    )

    fun getSavedBluetoothPackage(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_BT_PKG, null)

    fun saveBluetoothPackage(context: Context, pkg: String?) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (pkg.isNullOrBlank()) editor.remove(KEY_BT_PKG) else editor.putString(KEY_BT_PKG, pkg)
        editor.apply()
    }

    fun findBluetoothCandidates(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return list.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val lowPkg = pkg.lowercase()
            val lowLbl = label.lowercase()
            val isBtOrPhone = "bt" in lowPkg || "bluetooth" in lowPkg || "bluetooth" in lowLbl ||
                "telefon" in lowLbl || "handsfree" in lowPkg || "dialer" in lowPkg
            val isMusicOnly = "music" in lowPkg || "müzik" in lowLbl || "a2dp" in lowPkg || "a2dp" in lowLbl
            val isSearch = "googlequicksearchbox" in lowPkg || "browser" in lowPkg || "chrome" in lowPkg
            if (isBtOrPhone && !isMusicOnly && !isSearch) pkg to label else null
        }.distinctBy { it.first }
    }

    fun launchBluetoothPhone(context: Context, preferredPkg: String? = null): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = preferredPkg ?: prefs.getString(KEY_BT_PKG, null)
        if (!saved.isNullOrBlank()) {
            if (launchPkg(context, saved)) {
                prefs.edit().putString(KEY_BT_PKG, saved).apply()
                return true
            }
        }

        for (pkg in knownBtPackages) {
            if (launchPkg(context, pkg)) {
                prefs.edit().putString(KEY_BT_PKG, pkg).apply()
                return true
            }
        }

        val candidates = findBluetoothCandidates(context)
        val mcuCandidate = candidates.firstOrNull { (pkg, _) ->
            val low = pkg.lowercase()
            "bt" in low || "bluetooth" in low || "syu" in low || "ts." in low || "xyauto" in low
        } ?: candidates.firstOrNull()

        if (mcuCandidate != null && launchPkg(context, mcuCandidate.first)) {
            prefs.edit().putString(KEY_BT_PKG, mcuCandidate.first).apply()
            return true
        }
        return false
    }

    fun openSystemFileManager(context: Context): Boolean {
        for (pkg in knownFileManagers) {
            if (launchPkg(context, pkg)) return true
        }
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        val fmPkg = list.firstOrNull { info ->
            val combined = "${info.activityInfo?.packageName} ${runCatching { info.loadLabel(pm) }.getOrDefault("")}".lowercase()
            ("file" in combined || "dosya" in combined || "explorer" in combined) &&
                info.activityInfo?.packageName != context.packageName
        }?.activityInfo?.packageName

        if (fmPkg != null && launchPkg(context, fmPkg)) return true

        return runCatching {
            context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun usbMountRoots(context: Context? = null): List<File> {
        val roots = linkedSetOf<File>()
        context?.getExternalFilesDirs(null)?.filterNotNull()?.forEach { appDir ->
            var root: File? = appDir
            repeat(4) { root = root?.parentFile }
            root?.let { if (it.exists() && it.canRead()) roots.add(it) }
        }
        listOf("/storage", "/mnt/media_rw").forEach { parent ->
            runCatching {
                File(parent).listFiles()?.forEach { child ->
                    if (child.isDirectory && child.canRead() && child.name != "self") {
                        roots.add(child)
                    }
                }
            }
        }
        return roots.toList()
    }

    private fun launchPkg(context: Context, pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }
}