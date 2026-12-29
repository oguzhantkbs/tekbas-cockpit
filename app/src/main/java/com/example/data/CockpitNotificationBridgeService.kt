package com.example.data

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

enum class TurnManeuverType { STRAIGHT, TURN_RIGHT, TURN_LEFT, SLIGHT_RIGHT, SLIGHT_LEFT, UTURN, ARRIVE }

data class NavigationHudState(
    val isActive: Boolean = false,
    val distanceText: String = "",
    val instructionText: String = "Google Maps Rota Hazır",
    val etaText: String = "",
    val progressFraction: Float = 0.35f,
    val maneuver: TurnManeuverType = TurnManeuverType.TURN_RIGHT,
    val isNotificationAccessGranted: Boolean = false
)

data class IncomingCallHudState(
    val isRinging: Boolean = false,
    val isOngoing: Boolean = false,
    val callerName: String = "",
    val callerSubtitle: String = "Gelen Arama",
    val canAnswerFromHud: Boolean = false,
    val canDeclineFromHud: Boolean = false
)

data class ExternalMediaSnapshot(
    val packageName: String = "",
    val appLabel: String = "",
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val albumArt: Bitmap? = null
)

object CockpitLiveBridgeBus {
    private val _navigationHud = MutableStateFlow(NavigationHudState())
    val navigationHud: StateFlow<NavigationHudState> = _navigationHud.asStateFlow()

    private val _incomingCallHud = MutableStateFlow(IncomingCallHudState())
    val incomingCallHud: StateFlow<IncomingCallHudState> = _incomingCallHud.asStateFlow()

    private val _externalMedia = MutableStateFlow<ExternalMediaSnapshot?>(null)
    val externalMedia: StateFlow<ExternalMediaSnapshot?> = _externalMedia.asStateFlow()

    @Volatile private var answerIntent: PendingIntent? = null
    @Volatile private var declineIntent: PendingIntent? = null

    fun isNotificationAccessEnabled(context: Context): Boolean = runCatching {
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            .orEmpty().contains(context.packageName)
    }.getOrDefault(false)

    fun refreshPermissionFlag(context: Context) {
        val granted = isNotificationAccessEnabled(context)
        _navigationHud.update { it.copy(isNotificationAccessGranted = granted) }
    }

    fun updateNavigationHud(state: NavigationHudState) { _navigationHud.value = state }
    fun clearNavigationHud(granted: Boolean) { _navigationHud.value = NavigationHudState(isNotificationAccessGranted = granted) }

    fun updateIncomingCall(state: IncomingCallHudState, answer: PendingIntent?, decline: PendingIntent?) {
        answerIntent = answer
        declineIntent = decline
        _incomingCallHud.value = state
    }

    fun clearIncomingCall() {
        answerIntent = null
        declineIntent = null
        _incomingCallHud.value = IncomingCallHudState()
    }

    fun answerIncomingCall(): Boolean = answerIntent?.let { runCatching { it.send(); true }.getOrDefault(false) } ?: false
    fun declineIncomingCall(): Boolean = declineIntent?.let { runCatching { it.send(); clearIncomingCall(); true }.getOrDefault(false) } ?: false
    fun updateExternalMedia(snapshot: ExternalMediaSnapshot?) { _externalMedia.value = snapshot }
}

class CockpitNotificationBridgeService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { inspectControllers(it) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        CockpitLiveBridgeBus.refreshPermissionFlag(applicationContext)
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return@runCatching
            mediaSessionManager = msm
            val comp = ComponentName(this, CockpitNotificationBridgeService::class.java)
            msm.addOnActiveSessionsChangedListener(sessionsListener, comp)
            inspectControllers(msm.getActiveSessions(comp))
        }
        scanActiveNotifications()
    }

    override fun onListenerDisconnected() {
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = scanActiveNotifications()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = scanActiveNotifications()

    private fun inspectControllers(controllers: List<MediaController>?) {
        val ext = controllers?.filter { it.packageName != packageName }
            ?.sortedByDescending { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?.firstOrNull()
        if (ext == null) {
            CockpitLiveBridgeBus.updateExternalMedia(null)
            return
        }
        val meta = ext.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        val art = (meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART))?.let { downsampleBitmapSafe(it, 256) }
        val playing = ext.playbackState?.state == PlaybackState.STATE_PLAYING
        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(ext.packageName, 0)).toString()
        }.getOrDefault(ext.packageName)

        CockpitLiveBridgeBus.updateExternalMedia(
            if (title.isBlank() && !playing) null
            else ExternalMediaSnapshot(ext.packageName, label, title.ifBlank { label }, artist.ifBlank { label }, playing, art)
        )
    }

    private fun scanActiveNotifications() {
        val list = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val granted = CockpitLiveBridgeBus.isNotificationAccessEnabled(applicationContext)

        val mapsSbn = list.firstOrNull { it.packageName == GOOGLE_MAPS_PKG && it.isOngoing }
            ?: list.firstOrNull { it.packageName == GOOGLE_MAPS_PKG }
        val parsedNav = mapsSbn?.notification?.let { parseGoogleMaps(it, granted) }
        if (parsedNav != null) CockpitLiveBridgeBus.updateNavigationHud(parsedNav)
        else CockpitLiveBridgeBus.clearNavigationHud(granted)

        val callSbn = list.firstOrNull { sbn ->
            sbn.notification.category == Notification.CATEGORY_CALL ||
                listOf("dialer", "incallui", "telecom", "btphone", "syu.bt", "ts.bt", "fyt.bt")
                    .any { sbn.packageName.lowercase(Locale.ROOT).contains(it) && sbn.isOngoing }
        }
        if (callSbn != null) parseCall(callSbn.notification) else CockpitLiveBridgeBus.clearIncomingCall()
    }

    private fun parseGoogleMaps(n: Notification, granted: Boolean): NavigationHudState? {
        val ex = n.extras ?: return null
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return null

        val distRegex = Regex("^(\\d+[.,]?\\d*\\s*(m|km|mil|ft))\\b", RegexOption.IGNORE_CASE)
        val tm = distRegex.find(title)
        val dist = tm?.value?.trim() ?: distRegex.find(text)?.value?.trim() ?: sub.substringBefore("•").trim().take(12)
        val instr = if (tm != null) {
            title.removePrefix(tm.value).trim(' ', '-', '•', ':').ifBlank { text }
        } else title.ifBlank { text }

        val lower = "$title $text".lowercase(Locale.forLanguageTag("tr-TR"))
        val maneuver = when {
            lower.contains("u dönüş") -> TurnManeuverType.UTURN
            lower.contains("sağ çıkış") || lower.contains("hafif sağ") -> TurnManeuverType.SLIGHT_RIGHT
            lower.contains("sol çıkış") || lower.contains("hafif sol") -> TurnManeuverType.SLIGHT_LEFT
            lower.contains("sağ") -> TurnManeuverType.TURN_RIGHT
            lower.contains("sol") -> TurnManeuverType.TURN_LEFT
            lower.contains("hedef") || lower.contains("vardınız") -> TurnManeuverType.ARRIVE
            else -> TurnManeuverType.STRAIGHT
        }
        return NavigationHudState(true, dist, instr.ifBlank { "Google Maps Aktif" }, sub, 0.45f, maneuver, granted)
    }

    private fun parseCall(n: Notification) {
        val ex = n.extras
        val caller = ex?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val sub = ex?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        var ans: PendingIntent? = null
        var dec: PendingIntent? = null
        n.actions?.forEach { a ->
            val t = a.title?.toString()?.lowercase(Locale.forLanguageTag("tr-TR")).orEmpty()
            if (t.contains("yanıt") || t.contains("cevap") || t.contains("answer")) ans = a.actionIntent
            else if (t.contains("red") || t.contains("kapat") || t.contains("decline")) dec = a.actionIntent
        }
        val ringing = ans != null || sub.lowercase(Locale.forLanguageTag("tr-TR")).let { it.contains("gelen") || it.contains("arıyor") }
        CockpitLiveBridgeBus.updateIncomingCall(
            IncomingCallHudState(ringing, !ringing, caller.ifBlank { "Telefon Çağrısı" }, sub.ifBlank { "Gelen Arama" }, ans != null, dec != null),
            ans, dec
        )
    }

    companion object {
        const val GOOGLE_MAPS_PKG = "com.google.android.apps.maps"

        fun downsampleBitmapSafe(src: Bitmap, maxSide: Int): Bitmap {
            val w = src.width.coerceAtLeast(1)
            val h = src.height.coerceAtLeast(1)
            val ratio = minOf(maxSide.toFloat() / w, maxSide.toFloat() / h).coerceAtMost(1f)
            val scaled = Bitmap.createScaledBitmap(src, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
            return scaled.copy(Bitmap.Config.RGB_565, false) ?: scaled
        }
    }
}