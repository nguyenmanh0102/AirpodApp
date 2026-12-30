/*
    Pods - AirPods companion app for Android
    Khúc xạ quang học thật cho phong cách Liquid Glass bằng AGSL
    RuntimeShader (Android 13+, minSdk của app là 33): bẻ cong hình
    ảnh ở viền thẻ theo pháp tuyến cạnh bo góc (lensing), tán sắc
    nhẹ tách kênh màu ở mép và highlight specular cạnh trên, kết
    hợp blur nền Haze sẵn có. Nếu shader không tạo được, tự quay về
    kính mờ Haze, không crash. Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.design

import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Animatable
import android.app.ActivityManager
import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shader khúc xạ: với mỗi điểm ảnh, tính khoảng cách tới cạnh bo
 * góc (SDF hộp bo góc) và pháp tuyến cạnh. Gần viền, tọa độ lấy
 * mẫu bị kéo lệch theo pháp tuyến như ánh sáng qua mép kính dày,
 * ba kênh màu lệch nhau một chút tạo tán sắc, cộng highlight
 * specular ở cạnh trên/trái. Lòng thẻ giữ nguyên.
 */
private const val REFRACTION_AGSL = """
uniform shader content;
uniform float2 size;
uniform float cornerRadius;
uniform float strength;
uniform float dispersion;
uniform float band;
uniform float press;
uniform float edgeBrightness;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    half4 orig = content.eval(coord);
    float2 center = size * 0.5;
    float2 p = coord - center;
    float r = min(cornerRadius, min(center.x, center.y));
    float d = sdRoundBox(p, center, r);

    // Ngoài hình bo góc: trả nguyên điểm ảnh gốc. Bản cũ để lens
    // đạt cực đại ở vùng này rồi lấy mẫu kẹp vào trong thẻ, tạo
    // quầng trắng/vệt màu tràn ra ngoài viền kính.
    if (d >= 0.0 || orig.a <= 0.001) {
        return orig;
    }

    // Dải viền chỉ nằm bên trong thẻ và không bao giờ vượt quá
    // một phần tư chiều nhỏ nhất của bề mặt, nên viên nang/thanh
    // tab nhỏ không bị khúc xạ toàn bộ như thẻ lớn.
    float minDim = min(size.x, size.y);
    float bandEff = clamp(band, 1.0, max(minDim * 0.25, 1.0));
    float t = clamp(-d / bandEff, 0.0, 1.0);
    float s = 1.0 - t;
    float lens = s * s * (3.0 - 2.0 * s);
    if (lens <= 0.001) {
        return orig;
    }

    // Pháp tuyến cạnh từ gradient của SDF.
    float e = 1.5;
    float dx = sdRoundBox(p + float2(e, 0.0), center, r)
        - sdRoundBox(p - float2(e, 0.0), center, r);
    float dy = sdRoundBox(p + float2(0.0, e), center, r)
        - sdRoundBox(p - float2(0.0, e), center, r);
    float2 n = normalize(float2(dx, dy) + float2(0.00001));

    // Bẻ cong vào trong theo pháp tuyến. Độ lệch bị kẹp cứng theo
    // kích thước bề mặt để không kéo giãn chữ/icon ở mép.
    float strengthEff = clamp(strength, 0.0, max(minDim * 0.07, 1.0));
    float2 base = coord - n * lens * strengthEff;
    base = clamp(base, float2(1.0), size - 1.0);

    // Tán sắc nhẹ, tự tắt dần sát mép để kênh màu không lấy mẫu
    // ra ngoài thẻ gây vệt đỏ/xanh kéo dài.
    float dispersionEff = clamp(dispersion, 0.0, 3.5);
    float edgeFade = clamp((-d + 1.0) / max(dispersionEff, 1.0), 0.0, 1.0);
    float2 spread = n * lens * dispersionEff * edgeFade;
    half4 col;
    col.r = content.eval(clamp(base - spread, float2(1.0), size - 1.0)).r;
    col.g = content.eval(base).g;
    col.b = content.eval(clamp(base + spread, float2(1.0), size - 1.0)).b;
    // Giữ nguyên alpha gốc: shader không bao giờ tạo điểm ảnh đặc
    // ở nơi vốn trong suốt.
    col.a = orig.a;

    // Highlight specular cạnh trên/trái + viền sáng mảnh, cộng có
    // trần và kẹp theo alpha (premultiplied) nên không cháy trắng.
    float topLight = pow(clamp(-n.y, 0.0, 1.0), 3.0);
    float leftLight = pow(clamp(-n.x, 0.0, 1.0), 4.0);
    float spec = (topLight * 0.20 + leftLight * 0.08) * lens
        * (1.0 + press * 0.5);
    float rim = lens * lens * (0.05 + press * 0.04);
    float add = min(spec + rim, 0.24) * clamp(edgeBrightness, 0.0, 1.5);
    col.rgb = clamp(col.rgb + half3(add) * col.a, half3(0.0), half3(col.a));
    return col;
}
"""

/**
 * Áp khúc xạ Liquid Glass lên một bề mặt bo góc. Chỉ gọi khi đang
 * ở phong cách Liquid Glass; Miuix không dùng. Máy RAM thấp tự
 * giảm cường độ và tắt tán sắc để giữ hiệu năng; shader lỗi thì
 * trả về Modifier rỗng (giữ kính mờ Haze như cũ).
 */
/**
 * Trạng thái ấn cho bề mặt kính: interactionSource để gắn vào
 * clickable/Switch, và press chạy 0 -> 1 khi ấn (nảy đàn hồi khi
 * thả nhờ spring ít giảm chấn) để tăng khúc xạ + co scale nhẹ.
 */
@Composable
fun rememberLiquidGlassPress(): Pair<MutableInteractionSource, Float> {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed && PodsUiStyleStore.glassPressBend) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.32f, stiffness = 420f),
        label = "liquidGlassPress"
    )
    return interactionSource to press
}

/** Co nhẹ kiểu kính mềm khi ấn, nảy lại khi thả. */
fun Modifier.liquidGlassPressScale(press: Float): Modifier =
    if (!PodsUiStyleStore.glassPressBend) this else this.graphicsLayer {
        // Lún dọc nhiều hơn ngang như giọt nước bị ấn; lò xo giảm
        // chấn thấp làm bề mặt rung nhẹ rồi mới đứng yên.
        val p = press.coerceIn(-0.35f, 1.15f)
        scaleX = 1f - p * 0.025f
        scaleY = 1f - p * 0.065f
    }

@Composable
fun Modifier.liquidGlassRefraction(
    cornerRadius: Dp = 28.dp,
    strength: Float = 14f,
    dispersion: Float = 2.5f,
    press: Float = 0f
): Modifier {
    val context = LocalContext.current
    val density = LocalDensity.current
    val lowRam = remember(context) {
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE)
                as? ActivityManager
            am?.isLowRamDevice == true
        }.getOrDefault(false)
    }
    val shader = remember {
        runCatching { RuntimeShader(REFRACTION_AGSL) }.getOrNull()
    } ?: return this

    val radiusPx = with(density) { cornerRadius.toPx() }
    // Khúc xạ mạnh nhưng có trần cứng: mức tối đa cũ (strength
    // 26-32, dispersion 6.5-7, dải viền 72-116px) làm vỡ hình
    // trên máy thật. Ấn vào vẫn bẻ cong thêm rõ rệt trong trần.
    val p = if (PodsUiStyleStore.glassPressBend) {
        press.coerceIn(-0.35f, 1.15f)
    } else 0f
    // Cường độ người dùng chọn chỉ nhân trong trần an toàn cũ:
    // 110% vẫn không vượt độ lệch 16px/tán sắc 3px khi không ấn.
    val intensity = PodsUiStyleStore.glassRefraction.coerceIn(0f, 1.10f)
    val boost = (if (lowRam) 0.5f else 1f) * intensity
    val finalStrength = (strength * boost * (1f + p * 0.7f))
        .coerceIn(0f, 16f + p.coerceAtLeast(0f) * 6f)
    val finalDispersion = if (lowRam) 0f else
        (dispersion * intensity * (1f + p * 0.6f))
            .coerceIn(0f, 3f + p.coerceAtLeast(0f) * 1.5f)
    val finalBand = ((44f + p * 18f) * if (lowRam) 0.7f else 1f)
        .coerceIn(8f, 64f)

    return this.graphicsLayer {
        if (size.width > 0 && size.height > 0) {
            runCatching {
                shader.setFloatUniform(
                    "size",
                    size.width.toFloat(),
                    size.height.toFloat()
                )
                shader.setFloatUniform("cornerRadius", radiusPx)
                shader.setFloatUniform("strength", finalStrength)
                shader.setFloatUniform("dispersion", finalDispersion)
                shader.setFloatUniform("band", finalBand)
                shader.setFloatUniform("press", p)
                shader.setFloatUniform(
                    "edgeBrightness",
                    PodsUiStyleStore.glassEdgeBrightness.coerceIn(0f, 1.5f)
                )
                renderEffect = RenderEffect
                    .createRuntimeShaderEffect(shader, "content")
                    .asComposeRenderEffect()
            }.onFailure {
                renderEffect = null
            }
        }
    }
}

/**
 * Gợn nước lan từ đúng điểm chạm: vệt nền mờ dần và một vòng viền
 * sáng như sóng trên mặt giọt. Đặt sau clip để không tràn khỏi bề mặt.
 */
@Composable
fun Modifier.liquidRipple(
    source: MutableInteractionSource,
    color: Color,
): Modifier {
    val progress = remember { Animatable(1f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(source) {
        source.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press) {
                origin = interaction.pressPosition
                launch {
                    progress.snapTo(0f)
                    progress.animateTo(1f, tween(560, easing = LinearOutSlowInEasing))
                }
            }
        }
    }
    return drawWithContent {
        drawContent()
        val p = progress.value
        if (p < 1f && PodsUiStyleStore.glassPressBend) {
            val radius = 12.dp.toPx() + size.maxDimension * p
            val fade = 1f - p
            drawCircle(color.copy(alpha = 0.10f * fade), radius, origin)
            drawCircle(
                Color.White.copy(alpha = 0.75f * fade),
                radius,
                origin,
                style = Stroke(width = 1.5.dp.toPx() + 3.dp.toPx() * fade),
            )
        }
    }
}
