package com.dsh.refreshswitch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 顶栏 / 底栏 / OS4 玻璃材质采样源（MIUIX 0.9.5+ 官方单通道 LayerBackdrop）：
 *   - rememberLayerBackdrop(backgroundColor = surface) 一次记录背景与内容
 *   - 设备不支持 RuntimeShader / RenderEffect 时自动退化为 null（纯色回退）
 */
@Composable
fun rememberBlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || !isRuntimeShaderSupported() || !isRenderEffectSupported()) return null
    return rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
}

/**
 * 状态栏沉浸：把栏内内容压到状态栏下面。
 * inset 的 padding 加在模糊节点外面，避免把内容挤出采样区。
 */
@Composable
fun ImmersiveTopInset(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) { content() }
}

/**
 * 沉浸式栏容器：模糊层用 matchParentSize 铺满「状态栏 + 栏体」，
 * 内容层单独吃 statusBars inset。
 */
@Composable
fun ImmersiveBar(
    blurModifier: Modifier,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().then(blurModifier))
        ImmersiveTopInset { content() }
    }
}

/** 把内容放进毛玻璃容器（backdrop 为 null 时就是普通 Box）。 */
@Composable
fun BlurredBar(
    backdrop: LayerBackdrop?,
    blurActive: Boolean = true,
    content: @Composable () -> Unit,
) {
    ImmersiveBar(
        blurModifier = if (blurActive && backdrop != null) {
            Modifier.textureBlur(
                backdrop = backdrop,
                shape = RectangleShape,
                blurRadius = 25f,
                colors = BlurDefaults.blurColors(
                    blendColors = listOf(
                        BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(0.8f)),
                    ),
                ),
            )
        } else {
            Modifier
        },
    ) { content() }
}

/**
 * 顶栏「渐隐」毛玻璃（标准底栏样式使用）：MIUIX 官方 progressiveTextureBlur + ProgressiveBlur.Top。
 */
@Composable
fun ProgressiveBlurredBar(
    backdrop: LayerBackdrop?,
    blurRadius: Float = 25f,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = if (backdrop != null) {
            Modifier.progressiveTextureBlur(
                backdrop = backdrop,
                shape = RectangleShape,
                blurRadius = blurRadius,
                gradient = ProgressiveBlur.Top.copy(
                    startFraction = 0f,
                    endFraction = 1f,
                    curve = 2f,
                ),
                colors = BlurDefaults.blurColors(
                    blendColors = listOf(
                        BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(0.8f)),
                    ),
                ),
            )
        } else {
            Modifier
        },
    ) {
        ImmersiveTopInset { content() }
    }
}

/** 修饰符版：把毛玻璃效果挂到标准 NavigationBar / NavigationRail 上。 */
@Composable
fun Modifier.barBlur(backdrop: LayerBackdrop?): Modifier =
    if (backdrop != null) {
        this.textureBlur(
            backdrop = backdrop,
            shape = RectangleShape,
            blurRadius = 25f,
            colors = BlurColors(
                blendColors = listOf(
                    BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(0.87f)),
                ),
            ),
        )
    } else this

/** 内容层：把滚动内容作为毛玻璃/OS4 玻璃材质的取样源（backdrop 为 null 时原样返回）。 */
@Composable
fun Modifier.contentBlur(backdrop: LayerBackdrop?): Modifier =
    if (backdrop != null) this.layerBackdrop(backdrop) else this

/** 当前页面的毛玻璃采样源（由外壳提供；为 null 表示模糊关闭或设备不支持）。 */
val LocalBlurBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** 主题设置页中的模糊预览卡（MIUIX 官方 BlurSection 结构）。 */
@Composable
fun MiuixBlurPreviewCard() {
    val backdrop = rememberLayerBackdrop()
    val surface = MiuixTheme.colorScheme.surface
    Card(cornerRadius = 16.dp) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = "模糊预览",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(160.dp),
            ) {
                Box(Modifier.matchParentSize().layerBackdrop(backdrop)) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF3B82F6), Color(0xFF22C55E),
                                        Color(0xFFEAB308), Color(0xFFEF4444),
                                    ),
                                ),
                            ),
                    )
                    Text(
                        text = "MIUIX blur\nmiuix-blur / textureBlur",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                Box(
                    Modifier
                        .matchParentSize()
                        .textureBlur(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(12.dp),
                            blurRadius = 25f,
                            colors = BlurDefaults.blurColors(
                                blendColors = listOf(
                                    BlendColorEntry(color = surface.copy(0.8f)),
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "模糊生效时这里应看不到清晰文字",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}
