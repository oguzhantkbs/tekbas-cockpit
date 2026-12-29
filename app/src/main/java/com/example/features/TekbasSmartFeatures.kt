package com.example.features

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.core.CrashGuard
import com.example.integrations.McuHeadUnitBridge
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.hypot

data class OtaUiState(
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val updateSource: String = "",
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    val statusMessage: String = "Güncelleme kontrolüne hazır.",
    val remoteVersionLabel: String? = null,
    val releaseNotes: String? = null,
    val remoteApkUrl: String? = null,
    val remoteSha256: String? = null,
    val readyLocalApkPath: String? = null,
    val needsInstallPermission: Boolean = false,
    val updateAvailable: Boolean = false
)

class OtaUpdateAndDiagnosticsManager(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("tekbas_ota_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        OtaUiState(
            updateSource = prefs.getString(KEY_OTA_SOURCE, "oguzhantkbs/tekbas-cockpit").orEmpty()
        )
    )
    val state: StateFlow<OtaUiState> = _state.asStateFlow()

    fun saveUpdateSource(rawSource: String) {
        val trimmed = rawSource.trim()
        prefs.edit().putString(KEY_OTA_SOURCE, trimmed).apply()
        _state.update {
            it.copy(
                updateSource = trimmed,
                statusMessage = if (trimmed.isBlank()) "USB güncelleme modu aktif." else "Güncelleme adresi kaydedildi."
            )
        }
    }

    fun checkForUpdates() {
        if (_state.value.isChecking || _state.value.isDownloading) return
        scope.launch {
            _state.update {
                it.copy(
                    isChecking = true,
                    statusMessage = "USB bellek ve sunucu kontrol ediliyor...",
                    needsInstallPermission = false
                )
            }

            // 1) Önce takılı USB belleklerde hazır APK var mı kontrol et (İnternetsiz hızlı yedek)
            val usbApk = withContext(Dispatchers.IO) { findUsbUpdateApk() }
            val source = _state.value.updateSource.trim()

            if (source.isBlank()) {
                if (usbApk != null) {
                    val (apkFile, pkgVersionLabel, pkgCode) = usbApk
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = true,
                            remoteVersionLabel = "$pkgVersionLabel (USB • Kod $pkgCode)",
                            releaseNotes = "Takılı USB bellekte kurulum paketi bulundu: ${apkFile.name}",
                            readyLocalApkPath = apkFile.absolutePath,
                            statusMessage = "USB bellekte yeni sürüm hazır. 'Şimdi Kur' ile yükleyin."
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = false,
                            statusMessage = "USB'de TekbasUpdate.apk bulunamadı. Uzaktan indirme için Sunucu Ayarı'na GitHub deponuzu veya linkinizi girin."
                        )
                    }
                }
                return@launch
            }

            // 2) Uzaktan OTA Kontrolü (GitHub Repo / version.json / Doğrudan APK)
            val remoteResult = withContext(Dispatchers.IO) { fetchRemoteReleaseInfo(source) }
            remoteResult.fold(
                onSuccess = { info ->
                    val isNewer = info.versionCode > BuildConfig.VERSION_CODE ||
                        (info.versionCode == 0 && info.versionName != BuildConfig.VERSION_NAME)
                    if (isNewer) {
                        _state.update {
                            it.copy(
                                isChecking = false,
                                updateAvailable = true,
                                remoteVersionLabel = info.versionName.ifBlank { "Sürüm #${info.versionCode}" },
                                releaseNotes = info.notes,
                                remoteApkUrl = info.apkUrl,
                                remoteSha256 = info.sha256,
                                readyLocalApkPath = null,
                                statusMessage = "Yeni sürüm bulundu (${info.versionName}). İndirip kurabilirsiniz."
                            )
                        }
                    } else if (usbApk != null) {
                        val (apkFile, pkgVersionLabel, _) = usbApk
                        _state.update {
                            it.copy(
                                isChecking = false,
                                updateAvailable = true,
                                remoteVersionLabel = "$pkgVersionLabel (USB)",
                                readyLocalApkPath = apkFile.absolutePath,
                                statusMessage = "Sunucu güncel; USB bellekte kurulum paketi bulundu."
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                isChecking = false,
                                updateAvailable = false,
                                remoteVersionLabel = info.versionName,
                                remoteApkUrl = info.apkUrl,
                                statusMessage = "Uygulama güncel (${BuildConfig.VERSION_NAME})."
                            )
                        }
                    }
                },
                onFailure = { err ->
                    if (usbApk != null) {
                        val (apkFile, pkgVersionLabel, _) = usbApk
                        _state.update {
                            it.copy(
                                isChecking = false,
                                updateAvailable = true,
                                remoteVersionLabel = "$pkgVersionLabel (USB Yedek)",
                                readyLocalApkPath = apkFile.absolutePath,
                                statusMessage = "İnternet yok ama USB bellekte güncelleme paketi bulundu!"
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                isChecking = false,
                                statusMessage = "Sunucuya ulaşılamadı: ${err.localizedMessage ?: "Bağlantı kontrol edin"}"
                            )
                        }
                    }
                }
            )
        }
    }

    fun downloadAndInstall() {
        val current = _state.value
        if (current.isDownloading) return

        val readyPath = current.readyLocalApkPath
        if (!readyPath.isNullOrBlank() && File(readyPath).exists()) {
            scope.launch { stageAndLaunchInstaller(File(readyPath)) }
            return
        }

        val apkUrl = current.remoteApkUrl
        if (apkUrl.isNullOrBlank()) {
            _state.update { it.copy(statusMessage = "İndirilecek APK bağlantısı bulunamadı.") }
            return
        }

        scope.launch {
            _state.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = 2,
                    statusMessage = "Güncelleme paketi indiriliyor (%2)..."
                )
            }

            val dlResult = withContext(Dispatchers.IO) {
                downloadValidatedApk(apkUrl, current.remoteSha256) { pct ->
                    _state.update { s ->
                        s.copy(
                            downloadProgress = pct,
                            statusMessage = "Güncelleme indiriliyor (%$pct)..."
                        )
                    }
                }
            }

            dlResult.fold(
                onSuccess = { file ->
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            downloadProgress = 100,
                            readyLocalApkPath = file.absolutePath,
                            statusMessage = "Paket doğrulandı. Kurulum açılıyor..."
                        )
                    }
                    stageAndLaunchInstaller(file)
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            downloadProgress = 0,
                            statusMessage = "İndirme başarısız: ${err.localizedMessage ?: "Dosya doğrulanamadı"}"
                        )
                    }
                }
            )
        }
    }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
            }
        }
    }

    private suspend fun stageAndLaunchInstaller(sourceApk: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !appContext.packageManager.canRequestPackageInstalls()
        ) {
            _state.update {
                it.copy(
                    needsInstallPermission = true,
                    readyLocalApkPath = sourceApk.absolutePath,
                    statusMessage = "İlk kurulum için 'Bilinmeyen Uygulama İzni'ni açıp tekrar 'Şimdi Kur'a dokunun."
                )
            }
            openInstallPermissionSettings()
            return
        }

        val stagedFile = withContext(Dispatchers.IO) {
            val targetDir = appContext.externalCacheDir ?: appContext.cacheDir
            val dest = File(targetDir, "tekbas_staged_update.apk")
            if (sourceApk.absolutePath != dest.absolutePath) {
                sourceApk.inputStream().use { inp -> dest.outputStream().use { out -> inp.copyTo(out) } }
            }
            dest
        }

        runCatching {
            val apkUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.provider",
                stagedFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(installIntent)
            _state.update {
                it.copy(
                    needsInstallPermission = false,
                    statusMessage = "Kurulum ekranı açıldı. 'Yükle / Güncelle'ye dokunun."
                )
            }
        }.onFailure { err ->
            _state.update {
                it.copy(statusMessage = "Kurulum başlatılamadı: ${err.localizedMessage}")
            }
        }
    }

    private fun findUsbUpdateApk(): Triple<File, String, Int>? {
        val candidates = mutableListOf<File>()
        val fileNames = listOf("TekbasUpdate.apk", "TekbasCockpitPro_v2_Universal.apk")
        McuHeadUnitBridge.usbMountRoots(appContext).forEach { root ->
            fileNames.forEach { name ->
                val direct = File(root, name)
                if (direct.isFile && direct.length() > 500_000L) candidates.add(direct)
                val inDownload = File(File(root, "Download"), name)
                if (inDownload.isFile && inDownload.length() > 500_000L) candidates.add(inDownload)
            }
        }
        val pm = appContext.packageManager
        for (apk in candidates.sortedByDescending { it.lastModified() }) {
            val pkgInfo = getArchiveInfoCompat(pm, apk.absolutePath) ?: continue
            val code = pkgInfo.compatVersionCode()
            if (pkgInfo.packageName == appContext.packageName && code >= BuildConfig.VERSION_CODE) {
                return Triple(apk, pkgInfo.versionName ?: "v$code", code)
            }
        }
        return null
    }

    private fun downloadValidatedApk(
        apkUrl: String,
        expectedSha256: String?,
        onProgress: (Int) -> Unit
    ): Result<File> = runCatching {
        val targetDir = appContext.externalCacheDir ?: appContext.cacheDir
        val tempFile = File(targetDir, "tekbas_download_tmp.apk")
        val finalFile = File(targetDir, "tekbas_staged_update.apk")

        var currentUrl = apkUrl
        var redirects = 0
        var conn: HttpURLConnection
        while (true) {
            conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "TekbasCockpitPro/${BuildConfig.VERSION_NAME}")
                connect()
            }
            val code = conn.responseCode
            if (code in 301..308 && redirects < 5) {
                val loc = conn.getHeaderField("Location") ?: break
                conn.disconnect()
                currentUrl = loc
                redirects++
            } else {
                break
            }
        }

        if (conn.responseCode !in 200..299) {
            throw IllegalStateException("Sunucu yanıtı: HTTP ${conn.responseCode}")
        }

        val totalBytes = conn.contentLengthLong
        val digest = MessageDigest.getInstance("SHA-256")
        conn.inputStream.use { input ->
            tempFile.outputStream().use { output ->
                val buf = ByteArray(16 * 1024)
                var downloaded = 0L
                var lastPct = 2
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                    digest.update(buf, 0, read)
                    downloaded += read
                    if (totalBytes > 0) {
                        val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(3, 99)
                        if (pct >= lastPct + 3) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                }
            }
        }

        if (tempFile.length() < 500_000L) {
            tempFile.delete()
            throw IllegalStateException("İndirilen dosya çok küçük (Wi-Fi giriş sayfası olabilir).")
        }

        // ZIP / APK sihirli bayt kontrolü: PK\x03\x04
        val header = ByteArray(4)
        tempFile.inputStream().use { it.read(header) }
        if (header[0] != 0x50.toByte() || header[1] != 0x4B.toByte()) {
            tempFile.delete()
            throw IllegalStateException("Geçersiz APK paketi (HTML sayfası döndü).")
        }

        if (!expectedSha256.isNullOrBlank()) {
            val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHex.equals(expectedSha256.trim(), ignoreCase = true)) {
                tempFile.delete()
                throw IllegalStateException("SHA-256 bütünlük doğrulaması eşleşmedi.")
            }
        }

        val archiveInfo = getArchiveInfoCompat(appContext.packageManager, tempFile.absolutePath)
        if (archiveInfo != null && archiveInfo.packageName != appContext.packageName) {
            tempFile.delete()
            throw IllegalStateException("Farklı paket kimliği: ${archiveInfo.packageName}")
        }

        if (finalFile.exists()) finalFile.delete()
        tempFile.renameTo(finalFile)
        finalFile
    }

    fun buildDiagnosticPayload(): String {
        val pm = appContext.packageManager
        val speechSvcs = runCatching {
            val intent = Intent(RecognitionService.SERVICE_INTERFACE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(intent, 0)
            }
        }.getOrDefault(emptyList()).joinToString(",") { it.serviceInfo.packageName }.ifBlank { "YOK" }

        val ttsInstalled = runCatching {
            pm.getApplicationInfo("com.google.android.tts", 0).enabled
        }.getOrDefault(false)

        val stdRec = runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)
        val savedBt = McuHeadUnitBridge.getSavedBluetoothPackage(appContext) ?: "Otomatik"

        return buildString {
            appendLine("TEKBAŞ COCKPIT ${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})")
            appendLine("Gerçek SDK: API ${Build.VERSION.SDK_INT} (ROM Etiketi: Android ${Build.VERSION.RELEASE})")
            appendLine("Cihaz: ${Build.MANUFACTURER} ${Build.MODEL} | Anakart: ${Build.BOARD}/${Build.HARDWARE}")
            appendLine("Ses Tanıma: GizliServis=[$speechSvcs] Standart=$stdRec GoogleTTS=$ttsInstalled")
            appendLine("MCU BT Paketi: $savedBt | GüvenliAçılış: ${CrashGuard.isSafeRecoveryBoot}")
            appendLine("Son Hata: ${CrashGuard.getLastCrash(appContext).take(520)}")
        }
    }

    companion object {
        private const val KEY_OTA_SOURCE = "ota_update_source"

        data class RemoteReleaseInfo(
            val versionCode: Int,
            val versionName: String,
            val apkUrl: String,
            val notes: String,
            val sha256: String? = null
        )

        fun normalizeSourceToEndpoint(rawSource: String): String {
            val s = rawSource.trim()
            if (s.isBlank()) return ""
            // "kullanici/repo" veya "https://github.com/kullanici/repo" -> GitHub Releases API
            val ghRepoRegex = Regex("^(?:https?://github\\.com/)?([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)/?$")
            val match = ghRepoRegex.matchEntire(s)
            if (match != null) {
                return "https://api.github.com/repos/${match.groupValues[1]}/${match.groupValues[2]}/releases/latest"
            }
            return s
        }

        fun parseReleaseJson(jsonText: String): RemoteReleaseInfo {
            val obj = JSONObject(jsonText)
            // 1) GitHub Releases API formatı
            if (obj.has("assets") && obj.has("tag_name")) {
                val tag = obj.optString("tag_name", "")
                val notes = obj.optString("body", "GitHub üzerinden yeni sürüm yayınlandı.").take(300)
                val assets = obj.optJSONArray("assets") ?: JSONArray()
                var apkUrl = ""
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val dl = asset.optString("browser_download_url", "")
                    if (dl.lowercase().endsWith(".apk")) {
                        apkUrl = dl
                        break
                    }
                }
                if (apkUrl.isBlank()) throw IllegalStateException("GitHub yayını içinde .apk dosyası bulunamadı.")
                val extractedCode = Regex("(\\d+)").findAll(tag).lastOrNull()?.value?.toIntOrNull() ?: 0
                val code = if (extractedCode >= 20) extractedCode else 0
                return RemoteReleaseInfo(
                    versionCode = code,
                    versionName = tag,
                    apkUrl = apkUrl,
                    notes = notes
                )
            }

            // 2) Özel version.json formatı
            val code = obj.optInt("versionCode", 0)
            val name = obj.optString("versionName", if (code > 0) "v$code" else "Yeni Sürüm")
            val apkUrl = obj.getString("apkUrl")
            val notes = obj.optString("notes", "Performans ve kararlılık güncellemesi.")
            val sha = obj.optString("sha256", "").ifBlank { null }
            return RemoteReleaseInfo(code, name, apkUrl, notes, sha)
        }

        private fun fetchRemoteReleaseInfo(rawSource: String): Result<RemoteReleaseInfo> = runCatching {
            val endpoint = normalizeSourceToEndpoint(rawSource)
            if (endpoint.lowercase().substringBefore("?").endsWith(".apk")) {
                return@runCatching RemoteReleaseInfo(
                    versionCode = BuildConfig.VERSION_CODE + 1,
                    versionName = "Doğrudan APK Paketi",
                    apkUrl = endpoint,
                    notes = "Doğrudan APK bağlantısı üzerinden kurulum."
                )
            }
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "TekbasCockpitPro/${BuildConfig.VERSION_NAME}")
                connect()
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseReleaseJson(body)
        }

        fun generateQrBitmap(content: String, sizePx: Int = 420): Bitmap? = runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(content.take(950), BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()

        private fun getArchiveInfoCompat(pm: PackageManager, path: String): PackageInfo? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(path, 0)
            }
        }.getOrNull()

        private fun PackageInfo.compatVersionCode(): Int {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                versionCode
            }
        }
    }
}

/**
 * Harita yakınlaştırma (pinch-to-zoom) hareketini bozmayan iki parmak kör jest kontrolcüsü.
 */
class BlindGestureController(
    context: Context,
    private val onFeedback: (String) -> Unit
) {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var twoFingerTracking = false
    private var startMidX = 0f
    private var startMidY = 0f
    private var startSpan = 0f
    private var maxSpanDelta = 0f
    private var lastMidX = 0f
    private var lastMidY = 0f
    private var pointerDownElapsed = 0L

    fun onDispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (ev.pointerCount == 2) {
                    twoFingerTracking = true
                    pointerDownElapsed = SystemClock.uptimeMillis()
                    startMidX = (ev.getX(0) + ev.getX(1)) * 0.5f
                    startMidY = (ev.getY(0) + ev.getY(1)) * 0.5f
                    lastMidX = startMidX
                    lastMidY = startMidY
                    startSpan = hypot(ev.getX(1) - ev.getX(0), ev.getY(1) - ev.getY(0))
                    maxSpanDelta = 0f
                } else if (ev.pointerCount > 2) {
                    twoFingerTracking = false
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (twoFingerTracking && ev.pointerCount == 2) {
                    lastMidX = (ev.getX(0) + ev.getX(1)) * 0.5f
                    lastMidY = (ev.getY(0) + ev.getY(1)) * 0.5f
                    val span = hypot(ev.getX(1) - ev.getX(0), ev.getY(1) - ev.getY(0))
                    val spanDelta = abs(span - startSpan)
                    if (spanDelta > maxSpanDelta) maxSpanDelta = spanDelta
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (twoFingerTracking && ev.pointerCount == 2) {
                    twoFingerTracking = false
                    val dx = lastMidX - startMidX
                    val dy = lastMidY - startMidY
                    val moveDist = hypot(dx, dy)
                    val elapsed = SystemClock.uptimeMillis() - pointerDownElapsed

                    // Pinch-to-zoom filtresi: Parmaklar birbirinden açıldı/kapandıysa haritaya bırak
                    if (maxSpanDelta > 75f && maxSpanDelta * 1.8f > moveDist) {
                        return false
                    }

                    if (moveDist < 38f && maxSpanDelta < 40f && elapsed < 300L) {
                        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        onFeedback("İki Parmak: Oynat / Duraklat")
                        return false
                    }

                    if (abs(dx) > abs(dy) * 1.35f && abs(dx) > 125f) {
                        if (dx > 0) {
                            sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                            onFeedback("İki Parmak: Sonraki Parça")
                        } else {
                            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                            onFeedback("İki Parmak: Önceki Parça")
                        }
                    } else if (abs(dy) > abs(dx) * 1.35f && abs(dy) > 115f) {
                        val dir = if (dy < 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
                        onFeedback(if (dy < 0) "İki Parmak: Ses Artırıldı" else "İki Parmak: Ses Kısıldı")
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> twoFingerTracking = false
        }
        return false
    }

    private fun sendMediaKey(keyCode: Int) {
        runCatching {
            val now = SystemClock.uptimeMillis()
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }
}

class QuickDestinationAndParkingHelper(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("tekbas_quick_nav", Context.MODE_PRIVATE)
    private var droveAboveThreshold = false
    private var stoppedSinceMs = 0L
    private var autoSavedThisStop = false

    fun hasSavedDestination(slotKey: String): Boolean =
        !prefs.getString("dest_$slotKey", null).isNullOrBlank()

    fun getDestinationSummary(slotKey: String): String {
        val raw = prefs.getString("dest_$slotKey", null) ?: return "Henüz kaydedilmedi"
        return raw.split(",").takeIf { it.size == 2 }?.let {
            val lat = it[0].toDoubleOrNull() ?: return@let raw
            val lon = it[1].toDoubleOrNull() ?: return@let raw
            String.format(Locale.US, "%.4f, %.4f", lat, lon)
        } ?: raw
    }

    fun saveCurrentGpsAsDestination(slotKey: String): Boolean {
        val loc = readBestLastLocation() ?: return false
        prefs.edit().putString("dest_$slotKey", "${loc.latitude},${loc.longitude}").apply()
        return true
    }

    fun startQuickNavigation(slotKey: String): Boolean {
        val coords = prefs.getString("dest_$slotKey", null) ?: return false
        return launchNavigationToCoords(coords)
    }

    fun onSpeedTick(speedKmh: Float) {
        val now = System.currentTimeMillis()
        if (speedKmh > 18f) {
            droveAboveThreshold = true
            stoppedSinceMs = 0L
            autoSavedThisStop = false
        } else if (droveAboveThreshold && speedKmh < 1.5f) {
            if (stoppedSinceMs == 0L) {
                stoppedSinceMs = now
            } else if (!autoSavedThisStop && (now - stoppedSinceMs) >= 8_000L) {
                autoSavedThisStop = true
                readBestLastLocation()?.let { loc ->
                    saveAutoParkedSpot(loc.latitude, loc.longitude)
                }
            }
        }
    }

    fun saveAutoParkedSpot(lat: Double, lon: Double) {
        prefs.edit()
            .putString(KEY_LAST_PARK_COORDS, "$lat,$lon")
            .putLong(KEY_LAST_PARK_TIME, System.currentTimeMillis())
            .apply()
    }

    fun saveCurrentAsParkedNow(): Boolean {
        val loc = readBestLastLocation() ?: return false
        saveAutoParkedSpot(loc.latitude, loc.longitude)
        return true
    }

    fun getLastParkedSummary(): String {
        val coords = prefs.getString(KEY_LAST_PARK_COORDS, null) ?: return "Henüz otomatik park kaydı yok"
        val ts = prefs.getLong(KEY_LAST_PARK_TIME, 0L)
        val timeText = if (ts > 0L) SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(ts)) else ""
        return "$coords ($timeText)"
    }

    fun getLastParkedShareUrl(): String? {
        val coords = prefs.getString(KEY_LAST_PARK_COORDS, null)
            ?: readBestLastLocation()?.let { "${it.latitude},${it.longitude}" }
            ?: return null
        return "https://maps.google.com/?q=$coords"
    }

    private fun launchNavigationToCoords(coords: String): Boolean {
        val parts = coords.split(",")
        if (parts.size != 2) return false
        val lat = parts[0].trim()
        val lon = parts[1].trim()

        val gMaps = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lon&mode=d")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { appContext.startActivity(gMaps); true }.getOrDefault(false)) return true

        val yandex = Intent(Intent.ACTION_VIEW, Uri.parse("yandexnavi://build_route_on_map?lat_to=$lat&lon_to=$lon")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { appContext.startActivity(yandex); true }.getOrDefault(false)) return true

        val generic = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { appContext.startActivity(generic); true }.getOrDefault(false)
    }

    private fun readBestLastLocation(): Location? {
        val fineOk = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseOk = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fineOk && !coarseOk) return null

        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        return providers.mapNotNull { p ->
            runCatching { if (lm.isProviderEnabled(p)) lm.getLastKnownLocation(p) else null }.getOrNull()
        }.maxByOrNull { it.time }
    }

    companion object {
        const val SLOT_HOME = "HOME"
        const val SLOT_SECOND = "SECOND"
        private const val KEY_LAST_PARK_COORDS = "auto_last_park_coords"
        private const val KEY_LAST_PARK_TIME = "auto_last_park_time"
    }
}

class VehicleMaintenanceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("tekbas_maintenance", Context.MODE_PRIVATE)
    private var lastTickMs = 0L

    var totalOdometerKm: Float
        get() = prefs.getFloat("total_odo_km", 0f)
        set(value) = prefs.edit().putFloat("total_odo_km", value.coerceAtLeast(0f)).apply()

    var nextOilChangeKm: Float
        get() = prefs.getFloat("next_oil_km", 0f)
        set(value) = prefs.edit().putFloat("next_oil_km", value.coerceAtLeast(0f)).apply()

    var inspectionDateMillis: Long
        get() = prefs.getLong("inspection_millis", 0L)
        set(value) = prefs.edit().putLong("inspection_millis", value.coerceAtLeast(0L)).apply()

    var insuranceDateMillis: Long
        get() = prefs.getLong("insurance_millis", 0L)
        set(value) = prefs.edit().putLong("insurance_millis", value.coerceAtLeast(0L)).apply()

    fun onSpeedTick(speedKmh: Float) {
        val now = System.currentTimeMillis()
        val prev = lastTickMs
        lastTickMs = now
        if (prev > 0L && speedKmh >= 2f && speedKmh <= 240f) {
            val dtHours = (now - prev) / 3_600_000f
            if (dtHours in 0f..0.02f) {
                val deltaKm = speedKmh * dtHours
                if (deltaKm > 0f && deltaKm < 1.5f) {
                    totalOdometerKm += deltaKm
                }
            }
        }
    }

    fun getDueAlerts(): List<String> {
        val alerts = mutableListOf<String>()
        val now = System.currentTimeMillis()
        if (nextOilChangeKm > 0f) {
            val remKm = (nextOilChangeKm - totalOdometerKm).toInt()
            if (remKm <= 500) {
                alerts.add(if (remKm > 0) "Yağ bakımına $remKm km kaldı." else "Yağ bakımı ${-remKm} km geçti.")
            }
        }
        if (inspectionDateMillis > 0L) {
            val days = TimeUnit.MILLISECONDS.toDays(inspectionDateMillis - now)
            if (days <= 15) {
                alerts.add(if (days >= 0) "Araç muayenesine $days gün kaldı." else "Araç muayene tarihi geçti.")
            }
        }
        if (insuranceDateMillis > 0L) {
            val days = TimeUnit.MILLISECONDS.toDays(insuranceDateMillis - now)
            if (days <= 15) {
                alerts.add(if (days >= 0) "Trafik sigortasına $days gün kaldı." else "Trafik sigortası süresi doldu.")
            }
        }
        return alerts
    }

    fun getStartupVoiceNote(): String? = getDueAlerts().firstOrNull()
}

data class ExternalUsbTrack(val title: String, val path: String, val folderName: String)
data class ExternalUsbFolder(val name: String, val path: String, val tracks: List<ExternalUsbTrack>)

class UsbAudioFolderManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("tekbas_usb_playlist", Context.MODE_PRIVATE)
    private val audioExtensions = setOf("mp3", "flac", "m4a", "wav", "ogg", "aac")

    fun scanAllAudioFolders(): List<ExternalUsbFolder> {
        val roots = McuHeadUnitBridge.usbMountRoots(appContext)
        val map = linkedMapOf<String, MutableList<ExternalUsbTrack>>()
        roots.forEach { root -> walk(root, 0, 4, map) }
        return map.map { (folderPath, list) ->
            ExternalUsbFolder(
                name = File(folderPath).name.ifBlank { folderPath },
                path = folderPath,
                tracks = list.sortedBy { it.title.lowercase() }
            )
        }.sortedByDescending { it.tracks.size }
    }

    private fun walk(dir: File, depth: Int, maxDepth: Int, out: MutableMap<String, MutableList<ExternalUsbTrack>>) {
        if (depth > maxDepth) return
        val name = dir.name
        if (name.startsWith(".") || name.equals("Android", ignoreCase = true)) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (f in children) {
            if (f.isDirectory && f.canRead()) {
                walk(f, depth + 1, maxDepth, out)
            } else if (f.isFile && f.extension.lowercase() in audioExtensions) {
                val parentPath = dir.absolutePath
                out.getOrPut(parentPath) { mutableListOf() }.add(
                    ExternalUsbTrack(
                        title = f.nameWithoutExtension,
                        path = f.absolutePath,
                        folderName = dir.name
                    )
                )
            }
        }
    }

    fun pinFolderAndIndexMediaStore(folder: ExternalUsbFolder, onIndexed: () -> Unit) {
        val saved = getPinnedFolderPaths().toMutableSet()
        saved.add(folder.path)
        prefs.edit().putStringSet("pinned_folders", saved).apply()

        val paths = folder.tracks.map { it.path }.toTypedArray()
        if (paths.isEmpty()) {
            onIndexed()
            return
        }
        var completed = 0
        runCatching {
            MediaScannerConnection.scanFile(appContext, paths, null) { _, _ ->
                completed++
                if (completed >= paths.size) {
                    onIndexed()
                }
            }
        }.onFailure { onIndexed() }
    }

    fun getPinnedFolderPaths(): Set<String> =
        prefs.getStringSet("pinned_folders", emptySet()).orEmpty()
}