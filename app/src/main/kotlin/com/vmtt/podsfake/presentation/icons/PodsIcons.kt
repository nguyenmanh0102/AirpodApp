package com.vmtt.podsfake.presentation.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Bộ biểu tượng riêng của Pods: nét mảnh 1.8, đầu nét tròn, lưới 24,
 * một phong cách thống nhất cho cả Miuix và Liquid Glass sáng/tối.
 * Mỗi hình vẽ đúng chức năng để nhìn là hiểu, không dùng hình trừu
 * tượng khó đoán (ví dụ tab Ghi âm là micro, không phải nút phát).
 */
object PodsIcons {

    private fun stroke(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) { block() }
        }.build()

    private fun fill(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) { block() }
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, false, true, cx + r, cy)
        arcTo(r, r, 0f, false, true, cx - r, cy)
        close()
    }

    private fun PathBuilder.line(x1: Float, y1: Float, x2: Float, y2: Float) {
        moveTo(x1, y1)
        lineTo(x2, y2)
    }

    /** Cặp tai nghe: hai củ tai kèm thân — Trang chủ. */
    val Earbuds: ImageVector = stroke("PodsEarbuds") {
        circle(6.8f, 7.6f, 3.4f)
        line(9.4f, 9.8f, 9.4f, 19.4f)
        circle(17.2f, 7.6f, 3.4f)
        line(14.6f, 9.8f, 14.6f, 19.4f)
    }

    /** Tai trái: một củ tai, thân ở phía phải. */
    val LeftBud: ImageVector = stroke("PodsLeftBud") {
        circle(9.5f, 8f, 4.2f)
        line(12.8f, 10.6f, 12.8f, 20f)
        circle(9.5f, 8f, 1.1f)
    }

    /** Tai phải: một củ tai, thân ở phía trái. */
    val RightBud: ImageVector = stroke("PodsRightBud") {
        circle(14.5f, 8f, 4.2f)
        line(11.2f, 10.6f, 11.2f, 20f)
        circle(14.5f, 8f, 1.1f)
    }

    /** Sóng âm các cột cao thấp — tab Âm thanh. */
    val SoundWave: ImageVector = stroke("PodsSoundWave") {
        line(4f, 10f, 4f, 14f)
        line(8f, 7f, 8f, 17f)
        line(12f, 4.5f, 12f, 19.5f)
        line(16f, 7f, 16f, 17f)
        line(20f, 10f, 20f, 14f)
    }

    /** Trái tim kèm đường điện tim — tab Nhịp tim. */
    val HeartPulse: ImageVector = stroke("PodsHeartPulse") {
        moveTo(12f, 20.2f)
        curveTo(5.4f, 15.6f, 3.2f, 12.4f, 3.2f, 9.2f)
        curveTo(3.2f, 6.2f, 5.4f, 4.2f, 8f, 4.2f)
        curveTo(9.8f, 4.2f, 11.3f, 5.2f, 12f, 6.6f)
        curveTo(12.7f, 5.2f, 14.2f, 4.2f, 16f, 4.2f)
        curveTo(18.6f, 4.2f, 20.8f, 6.2f, 20.8f, 9.2f)
        curveTo(20.8f, 12.4f, 18.6f, 15.6f, 12f, 20.2f)
        close()
        moveTo(6.4f, 12f)
        lineTo(9.6f, 12f)
        lineTo(11f, 9.4f)
        lineTo(12.8f, 14.2f)
        lineTo(14.2f, 12f)
        lineTo(17.6f, 12f)
    }

    /** Micro — tab Ghi âm và chọn micro. */
    val Mic: ImageVector = stroke("PodsMic") {
        moveTo(9.2f, 5.6f)
        arcTo(2.8f, 2.8f, 0f, false, true, 14.8f, 5.6f)
        lineTo(14.8f, 11.4f)
        arcTo(2.8f, 2.8f, 0f, false, true, 9.2f, 11.4f)
        close()
        moveTo(5.8f, 11f)
        arcTo(6.2f, 6.2f, 0f, false, false, 18.2f, 11f)
        line(12f, 17.2f, 12f, 20.4f)
        line(8.6f, 20.4f, 15.4f, 20.4f)
    }

    /** Micro gạch chéo — tắt tiếng cuộc gọi. */
    val MicOff: ImageVector = stroke("PodsMicOff") {
        moveTo(9.2f, 5.6f)
        arcTo(2.8f, 2.8f, 0f, false, true, 14.8f, 5.6f)
        lineTo(14.8f, 11.4f)
        arcTo(2.8f, 2.8f, 0f, false, true, 9.2f, 11.4f)
        close()
        moveTo(5.8f, 11f)
        arcTo(6.2f, 6.2f, 0f, false, false, 18.2f, 11f)
        line(12f, 17.2f, 12f, 20.4f)
        line(4.5f, 4.5f, 19.5f, 19.5f)
    }

    /** Ba thanh trượt ngang — tab Cài đặt. */
    val Sliders: ImageVector = stroke("PodsSliders") {
        line(4f, 7f, 20f, 7f)
        circle(15.5f, 7f, 2.1f)
        line(4f, 12f, 20f, 12f)
        circle(8.5f, 12f, 2.1f)
        line(4f, 17f, 20f, 17f)
        circle(16.5f, 17f, 2.1f)
    }

    /** Thanh trượt dọc — bộ chỉnh âm EQ. */
    val EqSliders: ImageVector = stroke("PodsEqSliders") {
        line(7f, 4f, 7f, 20f)
        circle(7f, 15f, 2.1f)
        line(12f, 4f, 12f, 20f)
        circle(12f, 8.5f, 2.1f)
        line(17f, 4f, 17f, 20f)
        circle(17f, 12.5f, 2.1f)
    }

    /** Tai người — xuyên âm, trợ thính. */
    val Ear: ImageVector = stroke("PodsEar") {
        moveTo(7f, 10.5f)
        curveTo(7f, 6.4f, 9.8f, 3.8f, 13.2f, 4.4f)
        curveTo(16.8f, 5f, 18.6f, 8f, 17.6f, 11.6f)
        curveTo(16.9f, 14.2f, 15f, 15.4f, 14.4f, 17.6f)
        curveTo(13.9f, 19.6f, 11.6f, 20.6f, 9.9f, 19.4f)
        moveTo(10.6f, 9.6f)
        curveTo(11.2f, 7.8f, 13.2f, 7.2f, 14.4f, 8.6f)
        curveTo(15.4f, 9.8f, 14.8f, 11.6f, 13.2f, 12.2f)
    }

    /** Tai kèm sóng vào — chế độ xuyên âm. */
    val EarWaves: ImageVector = stroke("PodsEarWaves") {
        moveTo(4.6f, 10.5f)
        curveTo(4.6f, 6.8f, 7.2f, 4.4f, 10.4f, 5f)
        curveTo(13.6f, 5.6f, 15.2f, 8.4f, 14.3f, 11.6f)
        curveTo(13.7f, 13.8f, 12.2f, 14.9f, 11.7f, 16.9f)
        curveTo(11.2f, 18.7f, 9.2f, 19.6f, 7.8f, 18.6f)
        moveTo(17.4f, 8.6f)
        arcTo(4.6f, 4.6f, 0f, false, true, 17.4f, 15.4f)
        moveTo(19.8f, 6.4f)
        arcTo(7.6f, 7.6f, 0f, false, true, 19.8f, 17.6f)
    }

    /** Tai trong khiên — chống ồn chủ động, bảo vệ thính giác. */
    val EarShield: ImageVector = stroke("PodsEarShield") {
        moveTo(12f, 3.4f)
        lineTo(19f, 5.6f)
        curveTo(19f, 12.4f, 16.4f, 17.6f, 12f, 20.6f)
        curveTo(7.6f, 17.6f, 5f, 12.4f, 5f, 5.6f)
        close()
        moveTo(9.6f, 11f)
        curveTo(9.6f, 8.8f, 11.2f, 7.4f, 13f, 7.8f)
        curveTo(14.8f, 8.2f, 15.6f, 10f, 15f, 11.8f)
        curveTo(14.6f, 13f, 13.6f, 13.6f, 13.3f, 14.8f)
    }

    /** Vòng tự động quanh sóng — chế độ thích ứng. */
    val Adaptive: ImageVector = stroke("PodsAdaptive") {
        line(8.5f, 10f, 8.5f, 14f)
        line(12f, 7.5f, 12f, 16.5f)
        line(15.5f, 10f, 15.5f, 14f)
        moveTo(18.6f, 6.2f)
        arcTo(8.2f, 8.2f, 0f, true, false, 5.4f, 6.2f)
        line(5.4f, 3.6f, 5.4f, 6.4f)
        line(5.4f, 6.4f, 8.2f, 6.4f)
        moveTo(5.4f, 17.8f)
        arcTo(8.2f, 8.2f, 0f, true, false, 18.6f, 17.8f)
        line(18.6f, 20.4f, 18.6f, 17.6f)
        line(18.6f, 17.6f, 15.8f, 17.6f)
    }

    /** Nút nguồn — chế độ tắt. */
    val Power: ImageVector = stroke("PodsPower") {
        moveTo(6.6f, 6.8f)
        arcTo(7.6f, 7.6f, 0f, true, false, 17.4f, 6.8f)
        line(12f, 3.6f, 12f, 11.4f)
    }

    /** Chạm giữ: vòng sóng quanh điểm chạm trên thân tai nghe. */
    val PressHold: ImageVector = stroke("PodsPressHold") {
        circle(12f, 9f, 1.6f)
        moveTo(8.2f, 5.4f)
        arcTo(5f, 5f, 0f, false, false, 8.2f, 12.6f)
        moveTo(15.8f, 5.4f)
        arcTo(5f, 5f, 0f, false, true, 15.8f, 12.6f)
        line(12f, 13.4f, 12f, 20.4f)
    }

    /** Ống nghe úp xuống kèm mũi tên — kết thúc cuộc gọi. */
    val PhoneDown: ImageVector = stroke("PodsPhoneDown") {
        moveTo(5.4f, 4.6f)
        curveTo(4.2f, 4.6f, 3.4f, 5.6f, 3.6f, 6.8f)
        curveTo(4.6f, 13.6f, 10.4f, 19.4f, 17.2f, 20.4f)
        curveTo(18.4f, 20.6f, 19.4f, 19.8f, 19.4f, 18.6f)
        lineTo(19.4f, 15.8f)
        curveTo(19.4f, 15f, 18.9f, 14.4f, 18.1f, 14.2f)
        lineTo(14.9f, 13.4f)
        curveTo(14.2f, 13.2f, 13.5f, 13.5f, 13.1f, 14.1f)
        lineTo(12.2f, 15.4f)
        curveTo(9.8f, 13.8f, 8.2f, 12.2f, 6.6f, 9.8f)
        lineTo(7.9f, 8.9f)
        curveTo(8.5f, 8.5f, 8.8f, 7.8f, 8.6f, 7.1f)
        lineTo(7.8f, 3.9f)
        curveTo(7.6f, 3.1f, 7f, 2.6f, 6.2f, 2.6f)
        close()
    }

    /** Bút chì — đổi tên. */
    val Pencil: ImageVector = stroke("PodsPencil") {
        moveTo(15.8f, 4.4f)
        lineTo(19.6f, 8.2f)
        lineTo(9.4f, 18.4f)
        lineTo(4.8f, 19.6f)
        lineTo(6f, 15f)
        close()
        line(13.8f, 6.4f, 17.6f, 10.2f)
    }

    /** Loa kèm sóng — âm lượng. */
    val Speaker: ImageVector = stroke("PodsSpeaker") {
        moveTo(4f, 9.6f)
        lineTo(8f, 9.6f)
        lineTo(13.4f, 5f)
        lineTo(13.4f, 19f)
        lineTo(8f, 14.4f)
        lineTo(4f, 14.4f)
        close()
        moveTo(16.4f, 9.2f)
        arcTo(4f, 4f, 0f, false, true, 16.4f, 14.8f)
        moveTo(18.8f, 6.8f)
        arcTo(7.4f, 7.4f, 0f, false, true, 18.8f, 17.2f)
    }

    /** Hai bong bóng thoại — nhận diện giọng nói, hội thoại. */
    val Conversation: ImageVector = stroke("PodsConversation") {
        moveTo(4.4f, 5.4f)
        lineTo(15.6f, 5.4f)
        curveTo(16.9f, 5.4f, 17.8f, 6.3f, 17.8f, 7.6f)
        lineTo(17.8f, 12.4f)
        curveTo(17.8f, 13.7f, 16.9f, 14.6f, 15.6f, 14.6f)
        lineTo(8.6f, 14.6f)
        lineTo(4.4f, 17.8f)
        close()
        moveTo(19.6f, 10.4f)
        curveTo(20.6f, 10.9f, 21.2f, 11.8f, 21.2f, 13f)
        lineTo(21.2f, 16.4f)
        curveTo(21.2f, 17.7f, 20.3f, 18.6f, 19f, 18.6f)
        lineTo(13.4f, 18.6f)
        lineTo(10.8f, 21f)
        lineTo(10.8f, 18.6f)
    }

    /** Đầu kèm mũi tên cong — cử chỉ đầu. */
    val HeadGesture: ImageVector = stroke("PodsHeadGesture") {
        circle(12f, 10.4f, 4.6f)
        moveTo(6.4f, 20.4f)
        curveTo(7.4f, 17.4f, 9.4f, 16f, 12f, 16f)
        curveTo(14.6f, 16f, 16.6f, 17.4f, 17.6f, 20.4f)
        moveTo(4.2f, 6.4f)
        arcTo(9f, 9f, 0f, false, true, 8f, 3.2f)
        line(8.2f, 1.8f, 8f, 4.6f)
        line(8f, 4.6f, 5.4f, 4.2f)
        moveTo(19.8f, 6.4f)
        arcTo(9f, 9f, 0f, false, false, 16f, 3.2f)
        line(15.8f, 1.8f, 16f, 4.6f)
        line(16f, 4.6f, 18.6f, 4.2f)
    }

    /** Bluetooth chuẩn. */
    val Bluetooth: ImageVector = stroke("PodsBluetooth") {
        moveTo(7f, 7.5f)
        lineTo(17f, 16.5f)
        lineTo(12f, 21f)
        lineTo(12f, 3f)
        lineTo(17f, 7.5f)
        lineTo(7f, 16.5f)
    }

    /** Tia sét — sạc, kết nối nhanh. */
    val Bolt: ImageVector = stroke("PodsBolt") {
        moveTo(13.2f, 3f)
        lineTo(5.4f, 13.4f)
        lineTo(11f, 13.4f)
        lineTo(10.2f, 21f)
        lineTo(18.6f, 10.2f)
        lineTo(12.8f, 10.2f)
        close()
    }

    /** Viên nang đảo nổi kèm chấm trạng thái. */
    val Island: ImageVector = stroke("PodsIsland") {
        moveTo(7.4f, 8.6f)
        lineTo(16.6f, 8.6f)
        arcTo(3.4f, 3.4f, 0f, false, true, 16.6f, 15.4f)
        lineTo(7.4f, 15.4f)
        arcTo(3.4f, 3.4f, 0f, false, true, 7.4f, 8.6f)
        close()
        circle(9.8f, 12f, 1.3f)
        line(13.4f, 12f, 16.8f, 12f)
    }

    /** Chuông — cảnh báo, thông báo. */
    val Bell: ImageVector = stroke("PodsBell") {
        moveTo(6f, 16.4f)
        curveTo(7.6f, 14.8f, 8.2f, 13.2f, 8.2f, 10.4f)
        curveTo(8.2f, 6.8f, 9.8f, 4.6f, 12f, 4.6f)
        curveTo(14.2f, 4.6f, 15.8f, 6.8f, 15.8f, 10.4f)
        curveTo(15.8f, 13.2f, 16.4f, 14.8f, 18f, 16.4f)
        close()
        moveTo(9.8f, 19.2f)
        arcTo(2.4f, 2.4f, 0f, false, false, 14.2f, 19.2f)
    }

    /** Người dang tay — trợ năng. */
    val Accessibility: ImageVector = stroke("PodsAccessibility") {
        circle(12f, 5f, 2f)
        line(4.6f, 9.6f, 19.4f, 9.6f)
        line(12f, 9.6f, 12f, 14.6f)
        line(12f, 14.6f, 8.8f, 20.6f)
        line(12f, 14.6f, 15.2f, 20.6f)
    }

    /** Bảng màu — màu ứng dụng, màu nhấn. */
    val Palette: ImageVector = stroke("PodsPalette") {
        moveTo(12f, 3.6f)
        curveTo(7.2f, 3.6f, 3.6f, 7.2f, 3.6f, 12f)
        curveTo(3.6f, 16.8f, 7.2f, 20.4f, 12f, 20.4f)
        curveTo(13.4f, 20.4f, 14.2f, 19.4f, 13.8f, 18.2f)
        curveTo(13.5f, 17.2f, 14.2f, 16.2f, 15.4f, 16.2f)
        lineTo(17f, 16.2f)
        curveTo(19.2f, 16.2f, 20.8f, 14.4f, 20.6f, 12.2f)
        curveTo(20.3f, 7.4f, 16.6f, 3.6f, 12f, 3.6f)
        close()
        circle(7.8f, 9.6f, 1.15f)
        circle(12f, 7.4f, 1.15f)
        circle(16.2f, 9.6f, 1.15f)
    }

    /** Giọt nước — kính Liquid Glass, độ trong suốt. */
    val Droplet: ImageVector = stroke("PodsDroplet") {
        moveTo(12f, 3.6f)
        curveTo(12f, 3.6f, 5.8f, 10.4f, 5.8f, 14.2f)
        curveTo(5.8f, 17.8f, 8.6f, 20.4f, 12f, 20.4f)
        curveTo(15.4f, 20.4f, 18.2f, 17.8f, 18.2f, 14.2f)
        curveTo(18.2f, 10.4f, 12f, 3.6f, 12f, 3.6f)
        close()
    }

    /** Mặt trời — chế độ sáng. */
    val Sun: ImageVector = stroke("PodsSun") {
        circle(12f, 12f, 3.8f)
        line(12f, 3f, 12f, 5.4f)
        line(12f, 18.6f, 12f, 21f)
        line(3f, 12f, 5.4f, 12f)
        line(18.6f, 12f, 21f, 12f)
        line(5.6f, 5.6f, 7.3f, 7.3f)
        line(16.7f, 16.7f, 18.4f, 18.4f)
        line(18.4f, 5.6f, 16.7f, 7.3f)
        line(7.3f, 16.7f, 5.6f, 18.4f)
    }

    /** Mặt trăng — chế độ tối. */
    val Moon: ImageVector = stroke("PodsMoon") {
        moveTo(19.4f, 15.4f)
        arcTo(8.2f, 8.2f, 0f, true, true, 8.6f, 4.6f)
        arcTo(6.6f, 6.6f, 0f, true, false, 19.4f, 15.4f)
        close()
    }

    /** Chữ A — phông chữ, cỡ chữ. */
    val TextSize: ImageVector = stroke("PodsTextSize") {
        moveTo(5f, 19f)
        lineTo(11f, 5f)
        lineTo(17f, 19f)
        line(7.4f, 14.4f, 14.6f, 14.4f)
        line(18.6f, 19f, 20.6f, 14.6f)
        line(19.2f, 17.4f, 20f, 17.4f)
    }

    /** Lớp xếp chồng — kiểu thẻ, làm mờ. */
    val Layers: ImageVector = stroke("PodsLayers") {
        moveTo(12f, 4f)
        lineTo(20.4f, 8.4f)
        lineTo(12f, 12.8f)
        lineTo(3.6f, 8.4f)
        close()
        moveTo(4.4f, 12.6f)
        lineTo(12f, 16.6f)
        lineTo(19.6f, 12.6f)
        moveTo(4.4f, 16.4f)
        lineTo(12f, 20.4f)
        lineTo(19.6f, 16.4f)
    }

    /** Vuốt tay — tương tác vuốt quay lại. */
    val Swipe: ImageVector = stroke("PodsSwipe") {
        moveTo(19.6f, 7f)
        lineTo(8.4f, 7f)
        moveTo(12.2f, 3.4f)
        lineTo(8.4f, 7f)
        lineTo(12.2f, 10.6f)
        circle(15.6f, 16.6f, 3.6f)
        line(15.6f, 15.4f, 15.6f, 17.8f)
    }

    /** Đồng hồ đo — tần số quét, độ trễ. */
    val Gauge: ImageVector = stroke("PodsGauge") {
        moveTo(4.4f, 16.8f)
        arcTo(8.4f, 8.4f, 0f, true, true, 19.6f, 16.8f)
        line(12f, 15.4f, 15.6f, 10.2f)
        circle(12f, 15.4f, 1.2f)
        line(6.2f, 19.6f, 17.8f, 19.6f)
    }

    /** Con mắt — trợ năng ứng dụng, dễ đọc. */
    val Eye: ImageVector = stroke("PodsEye") {
        moveTo(3f, 12f)
        curveTo(5.6f, 7.2f, 8.8f, 5.2f, 12f, 5.2f)
        curveTo(15.2f, 5.2f, 18.4f, 7.2f, 21f, 12f)
        curveTo(18.4f, 16.8f, 15.2f, 18.8f, 12f, 18.8f)
        curveTo(8.8f, 18.8f, 5.6f, 16.8f, 3f, 12f)
        close()
        circle(12f, 12f, 3f)
    }

    /** Điện thoại — hoạt động như thiết bị Apple. */
    val Phone: ImageVector = stroke("PodsPhone") {
        moveTo(8f, 3.4f)
        lineTo(16f, 3.4f)
        curveTo(17.1f, 3.4f, 18f, 4.3f, 18f, 5.4f)
        lineTo(18f, 18.6f)
        curveTo(18f, 19.7f, 17.1f, 20.6f, 16f, 20.6f)
        lineTo(8f, 20.6f)
        curveTo(6.9f, 20.6f, 6f, 19.7f, 6f, 18.6f)
        lineTo(6f, 5.4f)
        curveTo(6f, 4.3f, 6.9f, 3.4f, 8f, 3.4f)
        close()
        line(10.4f, 17.8f, 13.6f, 17.8f)
    }

    /** Con bọ — gỡ lỗi. */
    val Bug: ImageVector = stroke("PodsBug") {
        moveTo(8.4f, 8.6f)
        lineTo(15.6f, 8.6f)
        lineTo(15.6f, 15.4f)
        arcTo(3.6f, 3.6f, 0f, false, true, 8.4f, 15.4f)
        close()
        line(12f, 8.6f, 12f, 18.6f)
        moveTo(9.6f, 5.4f)
        curveTo(10.4f, 4f, 13.6f, 4f, 14.4f, 5.4f)
        line(8.4f, 11f, 4.8f, 9.4f)
        line(8.4f, 14.6f, 4.8f, 16.6f)
        line(15.6f, 11f, 19.2f, 9.4f)
        line(15.6f, 14.6f, 19.2f, 16.6f)
    }

    /** Mũi tên vòng — đặt lại. */
    val Reset: ImageVector = stroke("PodsReset") {
        moveTo(19.4f, 12f)
        arcTo(7.4f, 7.4f, 0f, true, true, 12f, 4.6f)
        line(12f, 1.8f, 12f, 5.4f)
        line(12f, 5.4f, 15.4f, 5.4f)
    }

    /** Hộp sạc tai nghe — mẫu máy, hộp pin. */
    val Case: ImageVector = stroke("PodsCase") {
        moveTo(7f, 5.4f)
        lineTo(17f, 5.4f)
        curveTo(18.9f, 5.4f, 20.4f, 6.9f, 20.4f, 8.8f)
        lineTo(20.4f, 15.2f)
        curveTo(20.4f, 18.1f, 18.1f, 20.4f, 15.2f, 20.4f)
        lineTo(8.8f, 20.4f)
        curveTo(5.9f, 20.4f, 3.6f, 18.1f, 3.6f, 15.2f)
        lineTo(3.6f, 8.8f)
        curveTo(3.6f, 6.9f, 5.1f, 5.4f, 7f, 5.4f)
        close()
        line(3.6f, 10.6f, 20.4f, 10.6f)
        circle(12f, 15.4f, 1.2f)
    }

    /** Vi mạch — phiên bản firmware. */
    val Chip: ImageVector = stroke("PodsChip") {
        moveTo(8f, 8f)
        lineTo(16f, 8f)
        lineTo(16f, 16f)
        lineTo(8f, 16f)
        close()
        line(10.4f, 8f, 10.4f, 4.6f)
        line(13.6f, 8f, 13.6f, 4.6f)
        line(10.4f, 16f, 10.4f, 19.4f)
        line(13.6f, 16f, 13.6f, 19.4f)
        line(8f, 10.4f, 4.6f, 10.4f)
        line(8f, 13.6f, 4.6f, 13.6f)
        line(16f, 10.4f, 19.4f, 10.4f)
        line(16f, 13.6f, 19.4f, 13.6f)
    }

    /** Thẻ nhãn — phiên bản Pods. */
    val Tag: ImageVector = stroke("PodsTag") {
        moveTo(4.4f, 4.4f)
        lineTo(12.6f, 4.4f)
        lineTo(20f, 11.8f)
        lineTo(12.2f, 19.6f)
        lineTo(4.4f, 11.8f)
        close()
        circle(8.2f, 8.2f, 1.4f)
    }

    /** Pin — mức pin, sạc. */
    val Battery: ImageVector = stroke("PodsBattery") {
        moveTo(4.4f, 8.4f)
        lineTo(17.4f, 8.4f)
        curveTo(18.5f, 8.4f, 19.4f, 9.3f, 19.4f, 10.4f)
        lineTo(19.4f, 13.6f)
        curveTo(19.4f, 14.7f, 18.5f, 15.6f, 17.4f, 15.6f)
        lineTo(4.4f, 15.6f)
        curveTo(3.3f, 15.6f, 2.4f, 14.7f, 2.4f, 13.6f)
        lineTo(2.4f, 10.4f)
        curveTo(2.4f, 9.3f, 3.3f, 8.4f, 4.4f, 8.4f)
        close()
        line(21.6f, 10.8f, 21.6f, 13.2f)
        line(6f, 12f, 13f, 12f)
    }

    /** Trái tim kèm dấu cộng — Health Connect. */
    val HeartPlus: ImageVector = stroke("PodsHeartPlus") {
        moveTo(12f, 20.2f)
        curveTo(5.4f, 15.6f, 3.2f, 12.4f, 3.2f, 9.2f)
        curveTo(3.2f, 6.2f, 5.4f, 4.2f, 8f, 4.2f)
        curveTo(9.8f, 4.2f, 11.3f, 5.2f, 12f, 6.6f)
        curveTo(12.7f, 5.2f, 14.2f, 4.2f, 16f, 4.2f)
        curveTo(18.6f, 4.2f, 20.8f, 6.2f, 20.8f, 9.2f)
        curveTo(20.8f, 12.4f, 18.6f, 15.6f, 12f, 20.2f)
        close()
        line(12f, 9.4f, 12f, 14.6f)
        line(9.4f, 12f, 14.6f, 12f)
    }

    /** Phát — tam giác đặc. */
    val Play: ImageVector = fill("PodsPlay") {
        moveTo(8f, 5.4f)
        lineTo(18.6f, 12f)
        lineTo(8f, 18.6f)
        close()
    }

    /** Tạm dừng — hai cột đặc. */
    val Pause: ImageVector = fill("PodsPause") {
        moveTo(7.4f, 5.4f)
        lineTo(10.6f, 5.4f)
        lineTo(10.6f, 18.6f)
        lineTo(7.4f, 18.6f)
        close()
        moveTo(13.4f, 5.4f)
        lineTo(16.6f, 5.4f)
        lineTo(16.6f, 18.6f)
        lineTo(13.4f, 18.6f)
        close()
    }

    /** Bài tiếp theo — tam giác kèm vạch cuối. */
    val NextTrack: ImageVector = fill("PodsNextTrack") {
        moveTo(5.6f, 5.8f)
        lineTo(15.4f, 12f)
        lineTo(5.6f, 18.2f)
        close()
        moveTo(16.6f, 5.8f)
        lineTo(19f, 5.8f)
        lineTo(19f, 18.2f)
        lineTo(16.6f, 18.2f)
        close()
    }

    /** Bài trước — vạch đầu kèm tam giác ngược. */
    val PreviousTrack: ImageVector = fill("PodsPreviousTrack") {
        moveTo(18.4f, 5.8f)
        lineTo(8.6f, 12f)
        lineTo(18.4f, 18.2f)
        close()
        moveTo(5f, 5.8f)
        lineTo(7.4f, 5.8f)
        lineTo(7.4f, 18.2f)
        lineTo(5f, 18.2f)
        close()
    }

    /** Tai nghe chụp tai — tai nghe Bluetooth hãng khác. */
    val Headphones: ImageVector = stroke("PodsHeadphones") {
        moveTo(4.6f, 17.4f)
        lineTo(4.6f, 13.6f)
        curveTo(4.6f, 8.4f, 7.8f, 4.6f, 12f, 4.6f)
        curveTo(16.2f, 4.6f, 19.4f, 8.4f, 19.4f, 13.6f)
        lineTo(19.4f, 17.4f)
        moveTo(4.6f, 13.8f)
        lineTo(7.2f, 13.8f)
        curveTo(8f, 13.8f, 8.6f, 14.4f, 8.6f, 15.2f)
        lineTo(8.6f, 18.2f)
        curveTo(8.6f, 19f, 8f, 19.6f, 7.2f, 19.6f)
        lineTo(6f, 19.6f)
        curveTo(5.2f, 19.6f, 4.6f, 19f, 4.6f, 18.2f)
        close()
        moveTo(19.4f, 13.8f)
        lineTo(16.8f, 13.8f)
        curveTo(16f, 13.8f, 15.4f, 14.4f, 15.4f, 15.2f)
        lineTo(15.4f, 18.2f)
        curveTo(15.4f, 19f, 16f, 19.6f, 16.8f, 19.6f)
        lineTo(18f, 19.6f)
        curveTo(18.8f, 19.6f, 19.4f, 19f, 19.4f, 18.2f)
        close()
    }

    /** Loa di động: thùng loa, củ loa trầm và loa treble — loa Bluetooth. */
    val SpeakerBox: ImageVector = stroke("PodsSpeakerBox") {
        moveTo(7f, 3.4f)
        lineTo(17f, 3.4f)
        curveTo(18.4f, 3.4f, 19.6f, 4.6f, 19.6f, 6f)
        lineTo(19.6f, 18f)
        curveTo(19.6f, 19.4f, 18.4f, 20.6f, 17f, 20.6f)
        lineTo(7f, 20.6f)
        curveTo(5.6f, 20.6f, 4.4f, 19.4f, 4.4f, 18f)
        lineTo(4.4f, 6f)
        curveTo(4.4f, 4.6f, 5.6f, 3.4f, 7f, 3.4f)
        close()
        circle(12f, 14.6f, 3.6f)
        circle(12f, 14.6f, 1.1f)
        circle(12f, 7.4f, 1.4f)
    }

    /** Thanh loa: thân dài, hai củ loa hai đầu. */
    val Soundbar: ImageVector = stroke("PodsSoundbar") {
        moveTo(5f, 9f)
        lineTo(19f, 9f)
        curveTo(20.4f, 9f, 21.4f, 10f, 21.4f, 11.4f)
        lineTo(21.4f, 12.6f)
        curveTo(21.4f, 14f, 20.4f, 15f, 19f, 15f)
        lineTo(5f, 15f)
        curveTo(3.6f, 15f, 2.6f, 14f, 2.6f, 12.6f)
        lineTo(2.6f, 11.4f)
        curveTo(2.6f, 10f, 3.6f, 9f, 5f, 9f)
        close()
        circle(6.4f, 12f, 1.5f)
        circle(17.6f, 12f, 1.5f)
        line(10.4f, 12f, 13.6f, 12f)
    }

    /** Dừng — hình vuông bo góc đặc. */
    val Stop: ImageVector = fill("PodsStop") {
        moveTo(7.6f, 5.6f)
        lineTo(16.4f, 5.6f)
        curveTo(17.5f, 5.6f, 18.4f, 6.5f, 18.4f, 7.6f)
        lineTo(18.4f, 16.4f)
        curveTo(18.4f, 17.5f, 17.5f, 18.4f, 16.4f, 18.4f)
        lineTo(7.6f, 18.4f)
        curveTo(6.5f, 18.4f, 5.6f, 17.5f, 5.6f, 16.4f)
        lineTo(5.6f, 7.6f)
        curveTo(5.6f, 6.5f, 6.5f, 5.6f, 7.6f, 5.6f)
        close()
    }

    /** Thùng rác — xoá bản ghi. */
    val Trash: ImageVector = stroke("PodsTrash") {
        line(4.6f, 6.6f, 19.4f, 6.6f)
        moveTo(6.4f, 6.6f)
        lineTo(7.4f, 19f)
        curveTo(7.5f, 20f, 8.3f, 20.6f, 9.3f, 20.6f)
        lineTo(14.7f, 20.6f)
        curveTo(15.7f, 20.6f, 16.5f, 20f, 16.6f, 19f)
        lineTo(17.6f, 6.6f)
        moveTo(9.6f, 6.6f)
        lineTo(9.6f, 4.8f)
        curveTo(9.6f, 4.1f, 10.1f, 3.6f, 10.8f, 3.6f)
        lineTo(13.2f, 3.6f)
        curveTo(13.9f, 3.6f, 14.4f, 4.1f, 14.4f, 4.8f)
        lineTo(14.4f, 6.6f)
        line(10.2f, 10.4f, 10.6f, 16.8f)
        line(13.8f, 10.4f, 13.4f, 16.8f)
    }

    /** Kính lúp — tìm kiếm bản ghi. */
    val Search: ImageVector = stroke("PodsSearch") {
        circle(10.8f, 10.8f, 6.4f)
        line(15.6f, 15.6f, 20.4f, 20.4f)
    }

    /** Sóng ghi âm trong khung — bản ghi. */
    val Waveform: ImageVector = stroke("PodsWaveform") {
        line(4.5f, 10.5f, 4.5f, 13.5f)
        line(8f, 8f, 8f, 16f)
        line(11.5f, 5.5f, 11.5f, 18.5f)
        line(15f, 8f, 15f, 16f)
        line(18.5f, 10.5f, 18.5f, 13.5f)
    }

    /** Dấu tích — đã chọn, hoàn tất. */
    val Check: ImageVector = stroke("PodsCheck") {
        moveTo(4.6f, 12.8f)
        lineTo(9.6f, 17.8f)
        lineTo(19.4f, 6.4f)
    }

    /** Tam giác cảnh báo — codec SBC, mục cần chú ý. */
    val Warning: ImageVector = stroke("PodsWarning") {
        moveTo(12f, 4.2f)
        lineTo(21f, 19.4f)
        lineTo(3f, 19.4f)
        close()
        line(12f, 10f, 12f, 14.6f)
        circle(12f, 17.2f, 0.4f)
    }

    /** Nốt nhạc — nguồn nhạc, chất lượng phát nhạc. */
    val MusicNote: ImageVector = stroke("PodsMusicNote") {
        circle(7f, 17.6f, 3.2f)
        circle(17.4f, 15.6f, 3.2f)
        line(10.2f, 17.6f, 10.2f, 5.4f)
        line(20.6f, 15.6f, 20.6f, 3.4f)
        line(10.2f, 5.4f, 20.6f, 3.4f)
    }

    /** Chìa khoá — cấp quyền root/Shizuku. */
    val Key: ImageVector = stroke("PodsKey") {
        circle(8f, 15f, 4.6f)
        line(11.4f, 11.6f, 20f, 3f)
        line(16.8f, 6.2f, 19.6f, 9f)
        line(14.2f, 8.8f, 16.4f, 11f)
    }

    /** Khiên có dấu tích — quyền đã cấp, trạng thái an toàn. */
    val ShieldCheck: ImageVector = stroke("PodsShieldCheck") {
        moveTo(12f, 3.4f)
        lineTo(18.6f, 5.8f)
        lineTo(18.6f, 11.4f)
        curveTo(18.6f, 16.2f, 15.8f, 19.2f, 12f, 20.8f)
        curveTo(8.2f, 19.2f, 5.4f, 16.2f, 5.4f, 11.4f)
        lineTo(5.4f, 5.8f)
        close()
        moveTo(9.2f, 11.8f)
        lineTo(11.2f, 13.8f)
        lineTo(15f, 9.6f)
    }

    /** Dấu X — đóng. */
    val Close: ImageVector = stroke("PodsClose") {
        line(6f, 6f, 18f, 18f)
        line(18f, 6f, 6f, 18f)
    }

    /** Mũi tên quay lại. */
    val ArrowBack: ImageVector = stroke("PodsArrowBack") {
        line(19.4f, 12f, 5.4f, 12f)
        moveTo(11f, 6f)
        lineTo(5f, 12f)
        lineTo(11f, 18f)
    }

    /** Mũi tên sang phải — mở mục con. */
    val ChevronRight: ImageVector = stroke("PodsChevronRight") {
        moveTo(9.4f, 5.4f)
        lineTo(16f, 12f)
        lineTo(9.4f, 18.6f)
    }

    /** Không gian: vòng quỹ đạo quanh điểm — âm thanh không gian. */

    /** Thanh tab dưới — kiểu thanh tab Miuix. */
    val TabBar: ImageVector = stroke("PodsTabBar") {
        moveTo(6f, 5f)
        lineTo(18f, 5f)
        curveTo(19.7f, 5f, 21f, 6.3f, 21f, 8f)
        lineTo(21f, 16f)
        curveTo(21f, 17.7f, 19.7f, 19f, 18f, 19f)
        lineTo(6f, 19f)
        curveTo(4.3f, 19f, 3f, 17.7f, 3f, 16f)
        lineTo(3f, 8f)
        curveTo(3f, 6.3f, 4.3f, 5f, 6f, 5f)
        close()
        line(3f, 15.4f, 21f, 15.4f)
        circle(7.4f, 17.2f, 0.9f)
        circle(12f, 17.2f, 0.9f)
        circle(16.6f, 17.2f, 0.9f)
    }

    /** Khoảng cách hàng — mật độ Miuix. */
    val Density: ImageVector = stroke("PodsDensity") {
        line(4f, 6f, 20f, 6f)
        line(4f, 12f, 20f, 12f)
        line(4f, 18f, 20f, 18f)
        moveTo(20.4f, 9.4f)
        lineTo(20.4f, 14.6f)
    }

    /** Bo góc — độ bo góc thẻ. */
    val Corner: ImageVector = stroke("PodsCorner") {
        moveTo(4.6f, 19.4f)
        lineTo(4.6f, 11f)
        curveTo(4.6f, 7.5f, 7.5f, 4.6f, 11f, 4.6f)
        lineTo(19.4f, 4.6f)
        moveTo(9.4f, 19.4f)
        lineTo(9.4f, 13.4f)
        curveTo(9.4f, 11.2f, 11.2f, 9.4f, 13.4f, 9.4f)
        lineTo(19.4f, 9.4f)
    }

    /** Khúc xạ: tia sáng bẻ cong qua kính. */
    val Refraction: ImageVector = stroke("PodsRefraction") {
        moveTo(3.6f, 5f)
        lineTo(11f, 11.4f)
        lineTo(20.4f, 8.6f)
        moveTo(11f, 11.4f)
        lineTo(15.4f, 19.4f)
        line(12f, 3.6f, 12f, 20.4f)
    }

    /** Viền sáng: khung kèm tia sáng góc. */
    val EdgeGlow: ImageVector = stroke("PodsEdgeGlow") {
        moveTo(8f, 6.4f)
        lineTo(16f, 6.4f)
        curveTo(17.7f, 6.4f, 19f, 7.7f, 19f, 9.4f)
        lineTo(19f, 17.6f)
        lineTo(8f, 17.6f)
        curveTo(6.3f, 17.6f, 5f, 16.3f, 5f, 14.6f)
        lineTo(5f, 9.4f)
        curveTo(5f, 7.7f, 6.3f, 6.4f, 8f, 6.4f)
        close()
        line(18.8f, 3.4f, 19.6f, 5f)
        line(21f, 5.6f, 19.4f, 6.2f)
    }
}
