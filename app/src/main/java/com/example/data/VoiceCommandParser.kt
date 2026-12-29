package com.example.data

import java.util.Locale

sealed interface VoiceAction {
    data class OpenNavigation(val destinationQuery: String? = null) : VoiceAction
    data object OpenDialer : VoiceAction
    data object OpenRadio : VoiceAction
    data object OpenBluetooth : VoiceAction
    data object OpenWifi : VoiceAction
    data object OpenAndroidAutoBridge : VoiceAction
    data object OpenPassengerYouTube : VoiceAction
    data object CalibrateInclinometer : VoiceAction
    data object PlayMedia : VoiceAction
    data object PauseMedia : VoiceAction
    data object NextTrack : VoiceAction
    data object PreviousTrack : VoiceAction
    data object ToggleShuffle : VoiceAction
    data object ToggleRepeat : VoiceAction
    data object VolumeUp : VoiceAction
    data object VolumeDown : VoiceAction
    data object MuteAudio : VoiceAction
    data object UnmuteAudio : VoiceAction
    data class SwitchTab(val tab: CockpitTab) : VoiceAction
    data class SwitchRightStage(val stage: CockpitRightStageTab) : VoiceAction
    data class OpenDriveSection(val section: DriveHubSection) : VoiceAction
    data class SetNightMode(val enabled: Boolean?) : VoiceAction
    data object ResetTrip : VoiceAction
    data object AskTime : VoiceAction
    data object AskDate : VoiceAction
    data object AskSpeed : VoiceAction
    data class LaunchAppByName(val packageName: String, val label: String) : VoiceAction
    data class Unknown(val rawText: String) : VoiceAction
}

object VoiceCommandParser {
    private val turkishLocale = Locale.forLanguageTag("tr-TR")
    private val callWordRegex = Regex("(?<![a-zçğıöşü])(ara|arıyorum|çağrı|telefon|rehber)(?![a-zçğıöşü])")

    fun parse(
        spokenText: String,
        installedApps: List<InstalledAppInfo> = emptyList()
    ): VoiceAction {
        val raw = spokenText.trim()
        val text = raw.lowercase(turkishLocale)
        if (text.contains("yolcu youtube") || text.contains("yolcu video")) return VoiceAction.OpenPassengerYouTube
        if (text.isBlank()) return VoiceAction.Unknown(raw)

        // 1. Live Status Queries (time, date, speed)
        if (text.containsAny("saat kaç", "saati söyle", "saat ne")) {
            return VoiceAction.AskTime
        }
        if (text.containsAny("bugün günlerden ne", "tarih kaç", "bugünün tarihi", "tarihi söyle")) {
            return VoiceAction.AskDate
        }
        if (text.containsAny("hızım kaç", "kaçla gidiyorum", "hız kaç", "süratim kaç")) {
            return VoiceAction.AskSpeed
        }

        // 2. Volume / Audio Level Commands (check before generic "aç" / "kapat")
        if (text.containsAny("sessize al", "sesi kapat", "sustur", "sessiz mod", "ses kapat")) {
            return VoiceAction.MuteAudio
        }
        if (text.containsAny("sesi geri aç", "sessizden çık", "sesi aç")) {
            return VoiceAction.UnmuteAudio
        }
        if (text.containsAny("sesi artır", "sesi arttır", "sesi yükselt", "ses aç", "daha sesli", "sesi çoğalt")) {
            return VoiceAction.VolumeUp
        }
        if (text.containsAny("sesi kıs", "sesi azalt", "ses kıs", "daha kısık", "alçalt")) {
            return VoiceAction.VolumeDown
        }

        // 3. Night / Day / Dimmer Mode
        if (text.containsAny("gündüz modu", "gündüz ekranı", "aydınlık mod")) {
            return VoiceAction.SetNightMode(false)
        }
        if (text.containsAny("gece modu", "gece sürüş", "karartma", "ekranı karart")) {
            return when {
                text.containsAny("kapat", "devre dışı", "iptal", "açık olsun") -> VoiceAction.SetNightMode(false)
                text.containsAny("aç", "aktif", "etkin") -> VoiceAction.SetNightMode(true)
                else -> VoiceAction.SetNightMode(null)
            }
        }

        // 4. Radio & Connectivity
        if (text.containsAny("radyo", "fm aç", "fm çal", "radyoyu", "canlı yayın")) {
            return VoiceAction.OpenRadio
        }
        if (text.containsAny("bluetooth", "blutut", "bt ayar", "telefonu bağla")) {
            return VoiceAction.OpenBluetooth
        }
        if (text.containsAny("wifi", "wi-fi", "kablosuz ağ", "internet ayar", "vayfay")) {
            return VoiceAction.OpenWifi
        }

        // 5. Trip Odometer Reset
        if (text.containsAny("sayacı sıfırla", "yolculuğu sıfırla", "kilometreyi sıfırla", "sıfırla")) {
            return VoiceAction.ResetTrip
        }

        // 6. DriveHub (Spor, Park, Günlük / Yakıt)
        if (text.containsAny("spor gösterge", "spor mod", "g kuvveti", "eğim", "sıfır yüz", "0 100", "performans")) {
            return VoiceAction.OpenDriveSection(DriveHubSection.SPORT)
        }
        if (text.containsAny("arabamı bul", "arabam nerede", "park yeri", "park ettim", "parkı kaydet", "aracı bul")) {
            return VoiceAction.OpenDriveSection(DriveHubSection.PARK)
        }
        if (text.containsAny("sürüş günlüğü", "yakıt", "benzin masraf", "harcama", "masraf")) {
            return VoiceAction.OpenDriveSection(DriveHubSection.JOURNAL)
        }

        // 7. Media Transport & Modes
        if (text.containsAny("karışık çal", "karıştır", "rastgele çal")) {
            return VoiceAction.ToggleShuffle
        }
        if (text.containsAny("tekrarla", "tekrar çal", "bu şarkıyı tekrarla")) {
            return VoiceAction.ToggleRepeat
        }
        if (text.containsAny("sonraki", "atla", "sıradaki", "ileri geç", "şarkıyı değiştir", "parça değiştir", "diğer şarkı")) {
            return VoiceAction.NextTrack
        }
        if (text.containsAny("önceki", "geri dön", "başa sar", "başa al", "önceki parça")) {
            return VoiceAction.PreviousTrack
        }
        if (text.containsAny("duraklat", "durdur", "müziği kapat", "müziği durdur", "oynatmayı durdur", "müziği kes")) {
            return VoiceAction.PauseMedia
        }
        if (text.containsAny("müziği başlat", "müzik başlat", "müzik çal", "müziği çal", "şarkı çal", "şarkı aç", "oynat", "devam et", "müzik aç", "müziği aç")) {
            return VoiceAction.PlayMedia
        }

        // 8. Navigation with optional destination extraction
        if (text.containsAny("navigasyon", "yol tarifi", "harita", "götür", "rota", "benzinlik", "eczane", "hastane", "otopark", "restoran", "market")) {
            val destination = extractDestination(raw, text)
            return VoiceAction.OpenNavigation(destination)
        }

        // 9. Phone / Dialer (word-boundary safe so "araba", "karart", "ayarlar" never match)
        if (text.containsAny("numara çevir", "arama yap", "telefonu aç", "son aramalar") ||
            callWordRegex.containsMatchIn(text)
        ) {
            return VoiceAction.OpenDialer
        }

        // 10. Dynamic Installed App Launch (e.g. "Spotify aç", "Waze başlat", "YouTube aç")
        val cleanedAppTarget = text
            .replace("uygulamasını", "")
            .replace("uygulamayı", "")
            .replace("başlat", "")
            .replace("çalıştır", "")
            .replace("aç", "")
            .trim()

        if (cleanedAppTarget.length >= 2) {
            val matchedApp = findBestAppMatch(cleanedAppTarget, installedApps)
            if (matchedApp != null) {
                return VoiceAction.LaunchAppByName(matchedApp.packageName, matchedApp.label)
            }
        }

        // 11. Tab Navigation
        if (text.containsAny("ayarlar", "ayarları")) {
            return VoiceAction.SwitchTab(CockpitTab.SETTINGS)
        }
        if (text.containsAny("uygulamalar", "uygulamaları", "menü")) {
            return VoiceAction.SwitchTab(CockpitTab.APPS)
        }
        if (text.containsAny("medya", "çalma listesi", "müzik listesi")) {
            return VoiceAction.SwitchTab(CockpitTab.MEDIA)
        }
        if (text.containsAny("kokpit", "ana ekran", "hız göstergesi", "başlangıç")) {
            return VoiceAction.SwitchTab(CockpitTab.COCKPIT)
        }

        return VoiceAction.Unknown(raw)
    }

    private fun extractDestination(raw: String, lower: String): String? {
        val stopWords = listOf(
            "navigasyonu aç", "navigasyon aç", "navigasyonu başlat", "navigasyon",
            "yol tarifi aç", "yol tarifi başlat", "yol tarifi",
            "haritayı aç", "haritaları aç", "harita",
            "rota çiz", "rota oluştur", "rota",
            "götür", "beni", "aç"
        )
        var cleaned = lower
        stopWords.forEach { sw -> cleaned = cleaned.replace(sw, " ") }
        cleaned = cleaned
            .replace(Regex("\\b(adresine|yerine|merkezine|ilçesine|şehrine)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .removeSuffix("'a")
            .removeSuffix("'e")
            .removeSuffix("'ya")
            .removeSuffix("'ye")
            .trim()

        return if (cleaned.length >= 2) cleaned else null
    }

    private fun findBestAppMatch(query: String, apps: List<InstalledAppInfo>): InstalledAppInfo? {
        val normQuery = normalizeForMatch(query)
        if (normQuery.length < 2) return null

        return apps.firstOrNull { app ->
            val normLabel = normalizeForMatch(app.label)
            normLabel == normQuery
        } ?: apps.firstOrNull { app ->
            val normLabel = normalizeForMatch(app.label)
            normLabel.contains(normQuery) || normQuery.contains(normLabel)
        }
    }

    private fun normalizeForMatch(input: String): String {
        return input.lowercase(turkishLocale)
            .replace('ç', 'c')
            .replace('ğ', 'g')
            .replace('ı', 'i')
            .replace('ö', 'o')
            .replace('ş', 's')
            .replace('ü', 'u')
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun String.containsAny(vararg keywords: String): Boolean {
        return keywords.any { this.contains(it) }
    }
}
