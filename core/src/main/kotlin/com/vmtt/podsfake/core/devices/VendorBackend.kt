package com.vmtt.podsfake.core.devices

/*
    Khung tách sẵn cho backend điều khiển sâu theo hãng (JBL, Sony,
    Bose...) sau này. Ở bản này CHƯA có backend hãng nào: mọi tai nghe
    ngoài Apple đi đường chung (GenericDevice) chỉ dùng cơ chế hệ
    thống, không mở kênh điều khiển riêng của hãng nên không tranh
    kết nối với app hãng.

    Khi làm backend hãng: tạo lớp cài đặt VendorBackend, đăng ký vào
    VendorBackends.backends, và chỉ bật DeviceCapabilities tương ứng
    (vendorControl, listeningMode...) khi đã điều khiển thật được.
    Giao diện đọc khả năng từ thiết bị nên không cần sửa lại.
*/
interface VendorBackend {
    val brand: HeadphoneBrand

    fun supports(device: GenericDevice): Boolean =
        device.metadata.value.brand == brand

    /** Gọi khi tai nghe kết nối (A2DP/HFP). Không chặn luồng chính. */
    fun onConnected(device: GenericDevice) {}

    /** Gọi khi tai nghe ngắt kết nối. */
    fun onDisconnected(device: GenericDevice) {}
}

object VendorBackends {
    // Chưa đăng ký backend hãng nào. Thêm JBL/Sony... tại đây sau này.
    private val backends: List<VendorBackend> = emptyList()

    fun forDevice(device: GenericDevice): VendorBackend? =
        backends.firstOrNull { it.supports(device) }
}
