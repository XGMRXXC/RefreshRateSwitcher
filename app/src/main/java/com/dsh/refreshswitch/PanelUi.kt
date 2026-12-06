package com.dsh.refreshswitch

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Unlock
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 悬浮面板的进出场动画：淡入 + 轻微缩放（不修改窗口外框，零裁切阴影）。
 */
@Composable
fun PanelEnterExit(
    dismissing: Boolean,
    ready: Boolean = true,
    content: @Composable () -> Unit,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(ready) { if (ready) entered = true }

    val shown = entered && !dismissing
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (shown) 200 else 140,
            easing = if (shown) LinearOutSlowInEasing else FastOutLinearInEasing,
        ),
        label = "panelEnterExit",
    )
    Box(
        Modifier.graphicsLayer {
            alpha = progress
            val s = 0.94f + 0.06f * progress
            scaleX = s
            scaleY = s
        },
    ) {
        content()
    }
}

/**
 * OS4 柔光玻璃悬浮面板（悬浮窗与降级对话框共用）：
 *
 * - 尺寸保持紧凑（300dp 宽，与旧版基本一致）；
 * - 窗口层由 SurfaceFlinger `setBackgroundBlurRadius` 按 24dp 圆角实时采样模糊背后内容；
 * - 面板主体采用 OS4 柔光玻璃染色层 + 顶部柔光渐变 + MIUIX 官方 `edgeStroke` 定向高光描边，
 *   去掉会被窗口裁切的 `.shadow()`，彻底消除四角异常黑影；
 * - 面板内部所有控件（右上角跳转圆钮、状态胶囊、刷新率挡位芯片、锁定开关条）统一采用柔光玻璃风格。
 */
@Composable
fun PanelContent(
    st: AppState,
    modifier: Modifier = Modifier,
    glassBlur: Boolean = false,
    onOpenApp: () -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val dark = isSystemInDarkTheme()

    fun asyncRefresh() {
        scope.launch { withContext(Dispatchers.IO) { st.refresh() } }
    }

    val locked = st.lockEnabled && st.lockedFps > 0
    val panelShape = RoundedCornerShape(OverlayPanel.CARD_RADIUS_DP.dp)

    // OS4 柔光玻璃表面底色：开实时模糊时通透、关模糊时自动退化为高对比度不透明材质
    val glassBase = when {
        glassBlur && dark -> Color(0xFF1C1E22).copy(alpha = 0.56f)
        glassBlur -> Color(0xFFFAFBFD).copy(alpha = 0.58f)
        else -> MiuixTheme.colorScheme.surfaceContainer
    }
    // 顶部柔光高光渐变，模拟玻璃表面散射光
    val glassSheen = Brush.verticalGradient(
        colors = if (dark) {
            listOf(Color.White.copy(alpha = if (glassBlur) 0.11f else 0.05f), Color.Transparent)
        } else {
            listOf(Color.White.copy(alpha = if (glassBlur) 0.42f else 0.25f), Color.Transparent)
        },
    )
    // MIUIX 官方 OS4 定向玻璃描边
    val glassRimStroke = if (dark) GlassEdgeStrokes.MiddleDark else GlassEdgeStrokes.MiddleLight
    val fallbackRimColor = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.72f)
    val subTextColor = MiuixTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.68f else 0.62f)

    Box(
        modifier = modifier
            .clip(panelShape)
            .background(glassBase, panelShape)
            .background(glassSheen, panelShape)
            .border(0.75.dp, fallbackRimColor, panelShape)
            .edgeStroke(shape = panelShape, stroke = glassRimStroke),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // ---- 标题行：柔光标签 + 圆形玻璃跳转按钮 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "刷新率",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = subTextColor,
                    modifier = Modifier.weight(1f),
                )
                GlassCircleAction(
                    dark = dark,
                    glassBlur = glassBlur,
                    onClick = { Haptics.click(view); onOpenApp() },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Forward.toImageVector(),
                        contentDescription = "进入应用",
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // ---- 当前刷新率（大字）+ 柔光玻璃锁定状态胶囊 ----
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (st.fps > 0) "${st.fps}" else "--",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary,
                )
                Text(
                    text = " Hz",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = subTextColor,
                    modifier = Modifier.padding(start = 2.dp, bottom = 3.dp),
                )
                Spacer(Modifier.weight(1f))
                GlassStatusPill(
                    text = when {
                        locked -> "已锁定 ${st.lockedFps}Hz"
                        st.screen.arr && st.capFps >= 60 -> "最高 ${st.capFps}Hz"
                        else -> "未锁定"
                    },
                    locked = locked,
                    dark = dark,
                    glassBlur = glassBlur,
                )
            }

            // ---- 挡位：3 列紧凑柔光玻璃芯片 ----
            val perRow = 3
            st.modes.chunked(perRow).forEachIndexed { rowIndex, rowModes ->
                if (rowIndex > 0) Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowModes.forEach { m ->
                        GlassPanelChip(
                            label = m.shortLabel(),
                            active = st.fps > 0 && m.fpsInt() == st.fps,
                            dark = dark,
                            glassBlur = glassBlur,
                            radius = 13.dp,
                            modifier = Modifier.weight(1f),
                        ) {
                            Haptics.tick(view)
                            SwitchService.setCapFps(ctx, m.fpsInt())
                            if (SwitchService.isLockEnabled(ctx)) {
                                SwitchService.lockTo(ctx, m.id, m.fpsInt())
                            } else {
                                if (!ModeUtil.applyMode(ctx, m.id)) {
                                    toast(ctx, "需要 root 权限")
                                }
                            }
                            if (!SwitchService.isNotifyEnabled(ctx)) Daemon.sync(ctx)
                            asyncRefresh()
                        }
                    }
                    repeat(perRow - rowModes.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            // ---- 锁定开关：内嵌柔光玻璃胶囊条（LTPO 屏自动隐藏）----
            if (!st.screen.arr) {
                val stripShape = RoundedCornerShape(14.dp)
                val stripBg = when {
                    dark -> Color.White.copy(alpha = if (glassBlur) 0.08f else 0.06f)
                    else -> Color.White.copy(alpha = if (glassBlur) 0.48f else 0.72f)
                }
                val stripRim = if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.70f)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(stripShape)
                        .background(stripBg, stripShape)
                        .border(0.75.dp, stripRim, stripShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "锁定刷新率",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    MiuixSwitch(
                        checked = locked,
                        onCheckedChange = { _ ->
                            Haptics.confirm(view)
                            if (SwitchService.isLockEnabled(ctx)) {
                                SwitchService.unlock(ctx)
                            } else {
                                val m = ModeUtil.findByFps(ctx, ModeUtil.currentFps(ctx), 1)
                                if (m != null) SwitchService.lockTo(ctx, m.id, m.fpsInt())
                                else SwitchService.setLockEnabled(ctx, true)
                            }
                            if (!SwitchService.isNotifyEnabled(ctx)) Daemon.sync(ctx)
                            asyncRefresh()
                        },
                    )
                }
            }

            Text(
                text = rememberForegroundRuleText() + "\n点击面板外任意位置关闭",
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = subTextColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
        }
    }
}

/** 柔光玻璃圆形小图标按钮（右上角进入应用）。 */
@Composable
private fun GlassCircleAction(
    dark: Boolean,
    glassBlur: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = tween(120, easing = FastOutSlowInEasing),
        label = "glassCircleScale",
    )
    val fill = when {
        dark -> Color.White.copy(alpha = if (glassBlur) 0.12f else 0.09f)
        else -> Color.White.copy(alpha = if (glassBlur) 0.56f else 0.85f)
    }
    val rim = if (dark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.82f)
    Box(
        modifier = Modifier
            .size(32.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(fill, CircleShape)
            .border(0.75.dp, rim, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** 柔光玻璃锁定状态胶囊。 */
@Composable
private fun GlassStatusPill(
    text: String,
    locked: Boolean,
    dark: Boolean,
    glassBlur: Boolean,
) {
    val shape = RoundedCornerShape(percent = 50)
    val bg by animateColorAsState(
        targetValue = when {
            locked -> MiuixTheme.colorScheme.primary.copy(alpha = if (dark) 0.28f else 0.16f)
            dark -> Color.White.copy(alpha = if (glassBlur) 0.10f else 0.08f)
            else -> Color.White.copy(alpha = if (glassBlur) 0.52f else 0.80f)
        },
        animationSpec = tween(180),
        label = "statusPillBg",
    )
    val rim = when {
        locked -> MiuixTheme.colorScheme.primary.copy(alpha = if (dark) 0.48f else 0.32f)
        dark -> Color.White.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.78f)
    }
    val fg = if (locked) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg, shape)
            .border(0.75.dp, rim, shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (locked) MiuixIcons.Symbol.Lock.toImageVector() else MiuixIcons.Symbol.Unlock.toImageVector(),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}

/** 柔光玻璃刷新率挡位芯片（按压轻缩 + 平滑切色 + 玻璃高光描边）。 */
@Composable
private fun GlassPanelChip(
    label: String,
    active: Boolean,
    dark: Boolean,
    glassBlur: Boolean,
    radius: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(120, easing = FastOutSlowInEasing),
        label = "chipScale",
    )
    val bg by animateColorAsState(
        targetValue = when {
            active -> MiuixTheme.colorScheme.primary.copy(alpha = if (glassBlur) 0.88f else 1f)
            dark -> Color.White.copy(alpha = if (glassBlur) 0.11f else 0.08f)
            else -> Color.White.copy(alpha = if (glassBlur) 0.50f else 0.78f)
        },
        animationSpec = tween(180),
        label = "chipBg",
    )
    val rim = when {
        active -> Color.White.copy(alpha = if (dark) 0.28f else 0.42f)
        dark -> Color.White.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.78f)
    }
    val fg by animateColorAsState(
        targetValue = if (active) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
        animationSpec = tween(180),
        label = "chipFg",
    )

    Box(
        modifier = modifier
            .height(38.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg, shape)
            .border(0.75.dp, rim, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** 悬浮窗底部提示：当前前台应用是否有自动化规则。 */
@Composable
internal fun rememberForegroundRuleText(): String {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("当前应用不处于自动化设置中") }
    LaunchedEffect(Unit) {
        while (true) {
            val t = withContext(Dispatchers.IO) {
                val pkg = AutoRules.foregroundPackage()
                val fps = if (pkg.isNullOrEmpty()) 0 else AutoRules.ruleFps(ctx, pkg)
                if (fps > 0) "当前应用处于自动化设置中，设置的刷新率为 ${fps}Hz"
                else "当前应用不处于自动化设置中"
            }
            text = t
            kotlinx.coroutines.delay(1000)
        }
    }
    return text
}
