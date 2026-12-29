package com.vmtt.podsfake.presentation.activities

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log

/**
 * Activity trung gian trong suốt cho nhấn giữ gọi trợ lý khi máy
 * không root. Thông báo toàn màn hình/PendingIntent đưa activity
 * này lên tiền cảnh hợp lệ, rồi nó mở trợ lý mặc định của hệ thống
 * và đóng ngay. Không hiển thị giao diện Pods.
 */
class AssistantLaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        for (action in listOf(Intent.ACTION_VOICE_COMMAND, Intent.ACTION_ASSIST)) {
            try {
                startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Log.i("PodsAssistant", "assistant launched from trampoline via $action")
                break
            } catch (e: Exception) {
                Log.w("PodsAssistant", "trampoline launch failed via $action", e)
            }
        }
        finish()
    }
}
