package com.vmtt.podsfake.core.devices

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice

/** Hãng thiết bị âm thanh đoán từ tên máy. UNKNOWN khi không nhận ra. */
enum class HeadphoneBrand(val displayName: String) {
    JBL("JBL"),
    SONY("Sony"),
    BOSE("Bose"),
    SAMSUNG("Samsung"),
    XIAOMI("Xiaomi"),
    REALME("realme"),
    OPPO("OPPO"),
    ONEPLUS("OnePlus"),
    NOTHING("Nothing"),
    SOUNDCORE("soundcore"),
    BEATS("Beats"),
    SENNHEISER("Sennheiser"),
    JABRA("Jabra"),
    GOOGLE("Google"),
    HUAWEI("Huawei"),
    HONOR("HONOR"),
    VIVO("vivo"),
    EDIFIER("Edifier"),
    SKULLCANDY("Skullcandy"),
    MARSHALL("Marshall"),
    LG("LG"),
    TECHNICS("Technics"),
    AUDIO_TECHNICA("Audio-Technica"),
    QCY("QCY"),
    BASEUS("Baseus"),
    HARMAN_KARDON("Harman Kardon"),
    ULTIMATE_EARS("Ultimate Ears"),
    TRONSMART("Tronsmart"),
    TRIBIT("Tribit"),
    EARFUN("EarFun"),
    BANG_OLUFSEN("Bang & Olufsen"),
    SONOS("Sonos"),
    DENON("Denon"),
    YAMAHA("Yamaha"),
    KLIPSCH("Klipsch"),
    DEVIALET("Devialet"),
    AMAZON("Amazon"),
    UNKNOWN("Bluetooth"),
}

object HeadphoneBrandDetector {
    // Thứ tự quan trọng: tên dòng sản phẩm đặc trưng xét trước từ khoá
    // hãng chung chung, tránh đoán nhầm (ví dụ "Galaxy Buds" là Samsung
    // dù không chứa chữ Samsung).
    private val rules: List<Pair<HeadphoneBrand, List<String>>> = listOf(
        HeadphoneBrand.JBL to listOf("jbl"),
        HeadphoneBrand.SONY to listOf("sony", "linkbuds", "wf-", "wh-", "wf ", "wh ", "srs-"),
        HeadphoneBrand.BOSE to listOf("bose", "quietcomfort", "qc ultra", "qc45", "qc35", "soundlink"),
        HeadphoneBrand.SAMSUNG to listOf("samsung", "galaxy buds"),
        HeadphoneBrand.XIAOMI to listOf("xiaomi", "redmi buds", "redmi", "mi buds", "mi true", "mi speaker", "xiaomi sound"),
        HeadphoneBrand.REALME to listOf("realme"),
        HeadphoneBrand.OPPO to listOf("oppo", "enco"),
        HeadphoneBrand.ONEPLUS to listOf("oneplus", "nord buds"),
        HeadphoneBrand.NOTHING to listOf("nothing ear", "nothing"),
        HeadphoneBrand.SOUNDCORE to listOf("soundcore", "anker"),
        HeadphoneBrand.BEATS to listOf("beats", "powerbeats", "studio buds", "solo buds", "fit pro"),
        HeadphoneBrand.SENNHEISER to listOf("sennheiser", "momentum true", "momentum 4", "accentum"),
        HeadphoneBrand.JABRA to listOf("jabra", "elite "),
        HeadphoneBrand.GOOGLE to listOf("pixel buds", "nest mini", "nest audio", "google home", "google"),
        HeadphoneBrand.HUAWEI to listOf("huawei", "freebuds"),
        HeadphoneBrand.HONOR to listOf("honor", "earbuds x"),
        HeadphoneBrand.VIVO to listOf("vivo", "iqoo"),
        HeadphoneBrand.EDIFIER to listOf("edifier", "neobuds"),
        HeadphoneBrand.SKULLCANDY to listOf("skullcandy"),
        HeadphoneBrand.MARSHALL to listOf("marshall"),
        HeadphoneBrand.LG to listOf("lg tone", "tone free", "tone fp", "tone t"),
        HeadphoneBrand.TECHNICS to listOf("technics", "az80", "az60", "az40"),
        HeadphoneBrand.AUDIO_TECHNICA to listOf("audio-technica", "ath-"),
        HeadphoneBrand.QCY to listOf("qcy"),
        HeadphoneBrand.BASEUS to listOf("baseus", "bowie"),
        HeadphoneBrand.HARMAN_KARDON to listOf("harman kardon", "harman", "onyx studio", "aura studio", "go + play", "go play"),
        HeadphoneBrand.ULTIMATE_EARS to listOf("ultimate ears", "megaboom", "wonderboom", "hyperboom", "everboom"),
        HeadphoneBrand.TRONSMART to listOf("tronsmart"),
        HeadphoneBrand.TRIBIT to listOf("tribit"),
        HeadphoneBrand.EARFUN to listOf("earfun"),
        HeadphoneBrand.BANG_OLUFSEN to listOf("bang & olufsen", "beoplay", "beosound"),
        HeadphoneBrand.SONOS to listOf("sonos"),
        HeadphoneBrand.DENON to listOf("denon"),
        HeadphoneBrand.YAMAHA to listOf("yamaha"),
        HeadphoneBrand.KLIPSCH to listOf("klipsch"),
        HeadphoneBrand.DEVIALET to listOf("devialet"),
        HeadphoneBrand.AMAZON to listOf("echo dot", "echo show", "echo studio", "amazon echo"),
    )

    fun detect(name: String?): HeadphoneBrand {
        val normalized = name?.lowercase()?.trim().orEmpty()
        if (normalized.isEmpty()) return HeadphoneBrand.UNKNOWN
        for ((brand, keywords) in rules) {
            if (keywords.any { normalized.contains(it) }) return brand
        }
        return HeadphoneBrand.UNKNOWN
    }
}

/** Loại thiết bị âm thanh Bluetooth chung, để giao diện thích ứng. */
enum class GenericDeviceKind(val label: String) {
    HEADPHONES("Tai nghe"),
    SPEAKER("Loa"),
    SOUNDBAR("Thanh loa"),
}

/*
    Nhận diện thiết bị âm thanh Bluetooth chung (tai nghe, loa, thanh
    loa) từ thiết bị đã ghép nối: lớp thiết bị (Bluetooth class), dịch
    vụ SDP và tên máy. Điện thoại/máy tính/đồng hồ/bàn phím/xe hơi/TV
    bị loại. AirPods (có UUID AACP) đi đường Apple riêng, không qua đây.

    Trước đây bộ lọc chỉ nhận tai nghe: lớp LOUDSPEAKER nằm trong danh
    sách loại trừ, tên chứa gợi ý loa bị loại, và đường dịch vụ đòi cả
    A2DP lẫn HFP/HSP — loa như soundcore Boom 2 (lớp loa, chỉ A2DP)
    vì thế không bao giờ hiện trong Pods dù đang phát nhạc.
*/
object AudioDeviceClassifier {
    const val AACP_UUID = "74ec2172-0bad-4d01-8f77-997b2be0722a"
    private const val A2DP_SINK_UUID = "0000110b-0000-1000-8000-00805f9b34fb"
    private const val HFP_UUID = "0000111e-0000-1000-8000-00805f9b34fb"
    private const val HSP_UUID = "00001108-0000-1000-8000-00805f9b34fb"

    private val headphoneClasses = setOf(
        BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES,
        BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET,
        BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE,
    )

    private val speakerClasses = setOf(
        BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
        BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
        BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO,
    )

    // Lớp thiết bị nghe nhìn nhưng không phải thiết bị phát nhạc cầm
    // tay: âm thanh xe hơi, đầu thu, máy quay, màn hình/TV, micro rời.
    private val excludedClasses = setOf(
        BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO,
        BluetoothClass.Device.AUDIO_VIDEO_SET_TOP_BOX,
        BluetoothClass.Device.AUDIO_VIDEO_VCR,
        BluetoothClass.Device.AUDIO_VIDEO_VIDEO_CAMERA,
        BluetoothClass.Device.AUDIO_VIDEO_CAMCORDER,
        BluetoothClass.Device.AUDIO_VIDEO_VIDEO_MONITOR,
        BluetoothClass.Device.AUDIO_VIDEO_VIDEO_DISPLAY_AND_LOUDSPEAKER,
        BluetoothClass.Device.AUDIO_VIDEO_VIDEO_CONFERENCING,
        BluetoothClass.Device.AUDIO_VIDEO_MICROPHONE,
    )

    // Nhóm lớp lớn không bao giờ là tai nghe/loa: điện thoại, máy tính,
    // đồng hồ, bàn phím/chuột, máy in, thiết bị y tế...
    private val excludedMajorClasses = setOf(
        BluetoothClass.Device.Major.COMPUTER,
        BluetoothClass.Device.Major.PHONE,
        BluetoothClass.Device.Major.NETWORKING,
        BluetoothClass.Device.Major.PERIPHERAL,
        BluetoothClass.Device.Major.IMAGING,
        BluetoothClass.Device.Major.WEARABLE,
        BluetoothClass.Device.Major.TOY,
        BluetoothClass.Device.Major.HEALTH,
    )

    private val headphoneNameHints = listOf(
        "buds", "earbuds", "earphone", "headphone", "headset", "tai nghe",
        "airpods", "freebuds", "linkbuds", "enco", "quietcomfort",
        "momentum", "elite", "pixel buds", "galaxy buds", "redmi buds",
        "nord buds", "studio buds", "tone free", "neobuds", "bowie",
        "wf-", "wh-", "tune", "live pro", "live free", "endurance",
        "reflect", "vibe", "wave", "tour pro",
    )

    private val soundbarNameHints = listOf(
        "soundbar", "thanh loa", "sound bar",
    )

    private val speakerNameHints = listOf(
        "speaker", "loa", "boom", "flip", "charge", "xtreme", "boombox",
        "partybox", "emberton", "stanmore", "woburn", "acton", "kilburn",
        "stockwell", "willen", "rave", "flare", "motion", "srs-x",
        "srs-ra", "soundlink", "revolve", "onyx", "aura", "citation",
        "megaboom", "wonderboom", "hyperboom", "everboom", "nest mini",
        "nest audio", "echo dot", "echo show", "echo studio", "sonos",
        "mi speaker", "portable speaker",
    )

    // Tên gợi ý thiết bị không phải audio: chỉ chặn đường nhận diện
    // theo tên/dịch vụ, lớp tai nghe/loa rõ ràng vẫn được nhận.
    private val excludedNameHints = listOf(
        "watch", "band", "keyboard", "mouse", "car", "ô tô", "oto",
        "television", "android tv", "google tv", " tv", "macbook",
        "laptop", "iphone", "galaxy watch",
        "smartwatch",
    )

    /**
     * Phân loại thiết bị âm thanh chung; null khi không phải tai
     * nghe/loa/thanh loa được hỗ trợ. [uuidStrings] là danh sách UUID
     * SDP dạng chuỗi thường; null khi hệ thống chưa lấy được UUID
     * (chưa fetch SDP xong).
     */
    fun classify(
        name: String?,
        deviceClass: Int,
        majorClass: Int,
        uuidStrings: Collection<String>?,
    ): GenericDeviceKind? {
        val uuids = uuidStrings?.map { it.lowercase() }?.toSet().orEmpty()
        // AirPods có AACP: đường Apple riêng, tuyệt đối không tạo bản
        // generic trùng cho cùng một máy.
        if (AACP_UUID in uuids) return null

        val normalizedName = name?.lowercase()?.trim().orEmpty()
        // Tên AirPods mà chưa thấy AACP (UUID chưa tải xong): chờ đường
        // Apple, không đoán thành thiết bị chung.
        if (normalizedName.contains("airpods")) return null
        if (majorClass in excludedMajorClasses) return null
        if (deviceClass in excludedClasses) return null

        val nameKind = when {
            soundbarNameHints.any { normalizedName.contains(it) } ->
                GenericDeviceKind.SOUNDBAR
            speakerNameHints.any { normalizedName.contains(it) } ->
                GenericDeviceKind.SPEAKER
            headphoneNameHints.any { normalizedName.contains(it) } ->
                GenericDeviceKind.HEADPHONES
            else -> null
        }

        // Lớp thiết bị rõ ràng là tín hiệu mạnh nhất; tên chỉ tinh
        // chỉnh loa thành thanh loa khi tên nói rõ.
        if (deviceClass in headphoneClasses) return GenericDeviceKind.HEADPHONES
        if (deviceClass in speakerClasses) {
            return if (nameKind == GenericDeviceKind.SOUNDBAR) {
                GenericDeviceKind.SOUNDBAR
            } else {
                GenericDeviceKind.SPEAKER
            }
        }

        if (excludedNameHints.any { normalizedName.contains(it) }) return null

        val hasA2dpSink = A2DP_SINK_UUID in uuids
        val hasCallProfile = HFP_UUID in uuids || HSP_UUID in uuids
        val isAudioVideo = majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO
        val knownBrand = HeadphoneBrandDetector.detect(normalizedName) !=
            HeadphoneBrand.UNKNOWN

        if (hasA2dpSink) {
            // Tai nghe thật thường có cả A2DP (nghe nhạc) lẫn HFP/HSP
            // (đàm thoại); loa Bluetooth thường chỉ có A2DP. Tên nói rõ
            // loại nào thì theo tên, còn lại suy từ hồ sơ đàm thoại.
            return nameKind ?: when {
                hasCallProfile -> GenericDeviceKind.HEADPHONES
                isAudioVideo || knownBrand -> GenericDeviceKind.SPEAKER
                else -> null
            }
        }

        // Chưa có UUID (uuidStrings null) nhưng tên rõ là tai nghe/loa
        // hoặc hãng âm thanh quen thuộc kèm gợi ý loại: nhận tạm, khi
        // SDP về mà có AACP sẽ nâng cấp sang Apple.
        if (uuidStrings == null && nameKind != null &&
            (isAudioVideo || knownBrand || majorClass == 0)
        ) {
            return nameKind
        }
        if (nameKind != null && isAudioVideo) return nameKind

        return null
    }

    @SuppressLint("MissingPermission")
    fun classify(device: BluetoothDevice): GenericDeviceKind? {
        val bluetoothClass = runCatching { device.bluetoothClass }.getOrNull()
        return classify(
            name = runCatching { device.alias ?: device.name }.getOrNull(),
            deviceClass = bluetoothClass?.deviceClass ?: 0,
            majorClass = bluetoothClass?.majorDeviceClass ?: 0,
            uuidStrings = runCatching {
                device.uuids?.map { it.uuid.toString() }
            }.getOrNull(),
        )
    }

    @SuppressLint("MissingPermission")
    fun hasAacp(device: BluetoothDevice): Boolean =
        runCatching {
            device.uuids?.any { it.uuid.toString().equals(AACP_UUID, ignoreCase = true) }
        }.getOrNull() == true
}
