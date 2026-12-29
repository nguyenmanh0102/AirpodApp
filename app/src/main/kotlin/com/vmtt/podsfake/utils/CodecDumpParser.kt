/*
    Pods - phân tích cấu hình codec A2DP từ `dumpsys bluetooth_manager`.

    Đường dự phòng không cần module Vector: root/Shizuku chạy dumpsys,
    tệp này (thuần Kotlin, không phụ thuộc Android) trích codec đang
    đàm phán. Chỉ nhận cấu hình hiện tại (mCodecConfig/CodecStatus/
    current), loại các dòng khả năng (capabilities) và ưu tiên
    (preferences) để không báo codec thiết bị "có thể" dùng thay vì
    codec đang phát thật. Không suy diễn số nào không có trong dump.
*/

package com.vmtt.podsfake.utils

object CodecDumpParser {

    data class ParsedCodec(
        val codecType: Int,
        val sampleRateFlag: Int = 0,
        val bitsFlag: Int = 0,
        val channelFlag: Int = 0
    )

    private val MAC_REGEX = Regex("(?i)\\b([0-9a-f]{2}(?::[0-9a-f]{2}){5})\\b")

    private val CODEC_NAMES = mapOf(
        "SBC" to 0,
        "AAC" to 1,
        "APTX" to 2,
        "APTX_HD" to 3,
        "APTXHD" to 3,
        "LDAC" to 4,
        "LC3" to 5,
        "OPUS" to 6
    )

    private data class Candidate(
        val codec: ParsedCodec,
        val score: Int,
        val associatedMac: String?
    )

    /**
     * Trích codec đang đàm phán từ output dumpsys đã lọc dòng codec/MAC.
     * [mac] là địa chỉ thiết bị cần đọc; cấu hình gắn với MAC khác bị
     * loại để không gán nhầm codec của thiết bị khác.
     */
    fun parse(dump: String, mac: String?): ParsedCodec? {
        if (dump.isBlank()) return null
        val lines = dump.lines()
        val candidates = mutableListOf<Candidate>()
        var lastMac: String? = null
        var lastMacLine = -100

        for ((index, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            val macInLine = MAC_REGEX.find(line)?.groupValues?.get(1)?.uppercase()
            if (macInLine != null) {
                lastMac = macInLine
                lastMacLine = index
            }
            val lower = line.lowercase()
            if (!lower.contains("codec")) continue
            // Khả năng/ưu tiên không phải codec đang phát.
            if (lower.contains("capabilit") || lower.contains("preference") ||
                lower.contains("selectable") || lower.contains("localcodec") ||
                lower.contains("remotecodec") || lower.contains("supported")
            ) {
                continue
            }
            // Ghép thêm vài dòng sau: một số bản dump tách từng trường
            // (codecType/sampleRate/bits/channel) thành nhiều dòng.
            val segment = buildString {
                append(line)
                for (next in index + 1..minOf(index + 6, lines.lastIndex)) {
                    val nextLine = lines[next].trim()
                    val nextLower = nextLine.lowercase()
                    if (nextLower.contains("capabilit") ||
                        nextLower.contains("preference")
                    ) {
                        break
                    }
                    if (MAC_REGEX.containsMatchIn(nextLine) &&
                        !nextLower.contains("codec")
                    ) {
                        break
                    }
                    append('\n').append(nextLine)
                }
            }
            val codec = parseSegment(segment) ?: continue
            var score = 0
            if (lower.contains("mcodecconfig") || lower.contains("codecstatus") ||
                lower.contains("currentcodec") || lower.contains("negotiat")
            ) {
                score += 5
            }
            if (lower.contains("bluetoothcodecconfig")) score += 2
            val associated = when {
                macInLine != null -> macInLine
                index - lastMacLine <= 30 -> lastMac
                else -> null
            }
            if (mac != null && associated.equals(mac, ignoreCase = true)) {
                score += 10
            }
            candidates += Candidate(codec, score, associated)
        }

        if (candidates.isEmpty()) return null
        val usable = if (mac == null) {
            candidates
        } else {
            candidates.filter {
                it.associatedMac == null ||
                    it.associatedMac.equals(mac, ignoreCase = true)
            }
        }
        return usable.maxByOrNull { it.score }?.codec
    }

    private fun parseSegment(segment: String): ParsedCodec? {
        val codecType = extractCodecType(segment) ?: return null
        return ParsedCodec(
            codecType = codecType,
            sampleRateFlag = extractSampleRateFlag(segment),
            bitsFlag = extractBitsFlag(segment),
            channelFlag = extractChannelFlag(segment)
        )
    }

    private fun extractCodecType(segment: String): Int? {
        val patterns = listOf(
            Regex("(?i)(?:mCodecType|codecType|codec_type|SOURCE_CODEC_TYPE)[\\s:=]*([A-Za-z0-9_]+)"),
            Regex("(?i)BluetoothCodecConfig\\{\\s*([A-Za-z0-9_]+)"),
            Regex("(?i)\\bcodec\\b[^A-Za-z0-9]{0,3}(SBC|AAC|aptX[_ ]?HD|aptX|LDAC|LC3|Opus)\\b")
        )
        for (pattern in patterns) {
            val raw = pattern.find(segment)?.groupValues?.get(1) ?: continue
            val normalized = raw.uppercase().replace(' ', '_').replace("-", "_")
            CODEC_NAMES[normalized]?.let { return it }
            normalized.toIntOrNull()?.let { if (it in 0..6) return it }
        }
        return null
    }

    private fun extractSampleRateFlag(segment: String): Int {
        val hz = Regex("(?i)SAMPLE_RATE_(\\d+)").find(segment)
            ?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("(?i)(?:mSampleRate|sampleRate|sample_rate)[\\s:=]*(\\d{4,6})")
                .find(segment)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("(?i)\\b(44100|48000|88200|96000|176400|192000)\\s*Hz\\b")
                .find(segment)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("(?i)(44[.,]1|48|88[.,]2|96|176[.,]4|192)\\s*kHz")
                .find(segment)?.groupValues?.get(1)
                ?.replace(',', '.')?.toDoubleOrNull()
                ?.let { (it * 1000).toInt() }
            ?: return 0
        return when (hz) {
            44100 -> 0x1
            48000 -> 0x1 shl 1
            88200 -> 0x1 shl 2
            96000 -> 0x1 shl 3
            176400 -> 0x1 shl 4
            192000 -> 0x1 shl 5
            else -> 0
        }
    }

    private fun extractBitsFlag(segment: String): Int {
        val bits = Regex("(?i)BITS_PER_SAMPLE_(\\d+)").find(segment)
            ?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("(?i)(?:mBitsPerSample|bitsPerSample|bits_per_sample)[\\s:=]*(\\d+)")
                .find(segment)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("(?i)\\b(16|24|32)[- ]?bit\\b").find(segment)
                ?.groupValues?.get(1)?.toIntOrNull()
            ?: return 0
        return when (bits) {
            16 -> 0x1
            24 -> 0x1 shl 1
            32 -> 0x1 shl 2
            else -> 0
        }
    }

    private fun extractChannelFlag(segment: String): Int {
        val upper = segment.uppercase()
        return when {
            upper.contains("CHANNEL_MODE_STEREO") ||
                Regex("(?i)(?:mChannelMode|channelMode|channel_mode)[\\s:=]*STEREO")
                    .containsMatchIn(segment) ||
                Regex("(?i)\\bstereo\\b").containsMatchIn(segment) -> 0x1 shl 1
            upper.contains("CHANNEL_MODE_MONO") ||
                Regex("(?i)(?:mChannelMode|channelMode|channel_mode)[\\s:=]*MONO")
                    .containsMatchIn(segment) ||
                Regex("(?i)\\bmono\\b").containsMatchIn(segment) -> 0x1
            else -> 0
        }
    }
}
