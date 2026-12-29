package com.vmtt.podsfake.core.devices

/*
    Khả năng của từng loại thiết bị. Giao diện chỉ hiện tính năng khi
    khả năng tương ứng bật, nên tai nghe hãng khác không thấy chế độ
    nghe/nhấn giữ/trợ thính/cử chỉ đầu/nhịp tim của Apple, và backend
    hãng sau này (JBL, Sony...) chỉ cần khai thêm khả năng khi thật sự
    điều khiển được, không phải sửa lại giao diện.
*/
data class DeviceCapabilities(
    /** Chế độ nghe chống ồn/xuyên âm điều khiển từ Pods. */
    val listeningMode: Boolean = false,
    /** Cấu hình nhấn giữ trên thân tai nghe. */
    val longPressConfig: Boolean = false,
    /** Trợ thính/bảo vệ thính giác kiểu Apple. */
    val hearingAid: Boolean = false,
    /** Cử chỉ đầu gật/lắc. */
    val headGestures: Boolean = false,
    /** Đo nhịp tim từ tai nghe. */
    val heartRate: Boolean = false,
    /** Nhận diện đeo/tháo tai. */
    val earDetection: Boolean = false,
    /** Đổi tên thiết bị từ Pods. */
    val rename: Boolean = false,
    /** Phát/tạm dừng/chuyển bài qua phím media hệ thống. */
    val mediaControl: Boolean = true,
    /** Âm lượng nhạc hệ thống. */
    val volumeControl: Boolean = true,
    /** Một mức pin tổng (tai nghe hãng khác). */
    val totalBattery: Boolean = false,
    /** Pin riêng trái/phải/hộp (AirPods). */
    val perComponentBattery: Boolean = false,
    /** Ghi âm bằng micro điện thoại. */
    val phoneMicRecording: Boolean = true,
    /** Điều khiển sâu riêng của hãng (ANC/EQ...). Chưa bật ở bản này. */
    val vendorControl: Boolean = false,
) {
    companion object {
        val APPLE = DeviceCapabilities(
            listeningMode = true,
            longPressConfig = true,
            hearingAid = true,
            headGestures = true,
            heartRate = true,
            earDetection = true,
            rename = true,
            mediaControl = true,
            volumeControl = true,
            totalBattery = false,
            perComponentBattery = true,
            phoneMicRecording = false,
            vendorControl = false,
        )

        /** Tai nghe Bluetooth chung: chỉ những gì hệ thống cung cấp. */
        val GENERIC = DeviceCapabilities(
            mediaControl = true,
            volumeControl = true,
            totalBattery = true,
            phoneMicRecording = true,
        )
    }
}
