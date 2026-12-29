package com.vmtt.podsfake.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.vmtt.podsfake.core.data.recording.Recording

private const val TAG = "PhoneMicRecorder"
private const val SAMPLE_RATE = 16_000

/*
    Ghi âm bằng micro điện thoại cho tai nghe hãng khác (AirPods ghi
    bằng micro trên tai nghe qua AACP). Ghi WAV PCM 16kHz mono vào
    cùng thư mục/định dạng với bản ghi AirPods nên danh sách, phát
    lại và xoá dùng chung được. Quyền RECORD_AUDIO chỉ được xin khi
    người dùng bấm ghi, kiểm tra ở tầng giao diện trước khi gọi start.
*/
class PhoneMicRecorder {
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    /** Mức âm 0f-1f để vẽ sóng, cập nhật trong lúc ghi. */
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    private var job: Job? = null
    private var currentRecording: Recording? = null

    @SuppressLint("MissingPermission")
    fun start(recording: Recording): Boolean {
        if (_isRecording.value) return false
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) {
            Log.w(TAG, "getMinBufferSize failed: $minBuffer")
            return false
        }
        val audioRecord = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer * 2,
            )
        }.getOrNull()
        if (audioRecord == null ||
            audioRecord.state != AudioRecord.STATE_INITIALIZED
        ) {
            Log.w(TAG, "AudioRecord not initialized")
            audioRecord?.release()
            return false
        }
        val writer = runCatching {
            recording.file.parentFile?.mkdirs()
            WavWriter(recording.file, sampleRate = SAMPLE_RATE)
        }.getOrNull()
        if (writer == null) {
            audioRecord.release()
            return false
        }
        currentRecording = recording
        _isRecording.value = true
        job = CoroutineScope(Dispatchers.IO).launch {
            val buffer = ByteArray(minBuffer)
            try {
                audioRecord.startRecording()
                while (isActive && _isRecording.value) {
                    val read = audioRecord.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        writer.write(buffer.copyOf(read))
                        _level.value = peakLevel(buffer, read)
                    } else if (read < 0) {
                        Log.w(TAG, "AudioRecord.read error: $read")
                        break
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Recording failed", e)
            } finally {
                runCatching { audioRecord.stop() }
                audioRecord.release()
                runCatching { writer.close() }
                _level.value = 0f
                _isRecording.value = false
            }
        }
        return true
    }

    fun stop() {
        _isRecording.value = false
        job = null
        currentRecording = null
    }

    private fun peakLevel(buffer: ByteArray, length: Int): Float {
        var peak = 0
        var i = 0
        while (i + 1 < length) {
            val sample = (buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)
            val magnitude = kotlin.math.abs(sample.toShort().toInt())
            if (magnitude > peak) peak = magnitude
            i += 2
        }
        return (peak / 32768f).coerceIn(0f, 1f)
    }
}
