package com.dsh.refreshswitch

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState

/** MIUIX 底栏样式：仅「标准」与「悬浮底栏」。 */
object BarStyle {
    const val STANDARD = 0
    const val FLOATING = 1

    val labels = listOf("标准", "悬浮底栏")
}

/**
 * OS4 官方悬浮玻璃底栏（竖屏 / 手机）：
 * 直接使用 MIUIX 0.9.5+ `miuix-glass` 提供的 [GlassNavigationBar]：
 *   - 官方液态柔光玻璃材质（backdrop 为 null 时自动退化为 surfaceContainer 纯色）
 *   - 官方描边、阴影、按压透明度、拖拽预览与松手切页交互
 *   - 自带系统导航栏安全区 inset
 */
@Composable
fun MiuixGlassBottomBar(
    items: List<Pair<ImageVector, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop? = null,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val glassItems = remember(items) {
        items.map { (icon, label) -> GlassNavigationItem(icon = icon, label = label) }
    }
    GlassNavigationBar(
        items = glassItems,
        selectedIndex = selected,
        onSelect = { idx ->
            Haptics.click(view)
            onSelect(idx)
        },
        backdrop = backdrop,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    )
}

/**
 * OS4 官方宽屏悬浮玻璃侧边栏（平板横屏适配）：
 * 直接使用 MIUIX 0.9.5+ `miuix-glass` 提供的 [GlassNavigationRail]：
 *   - 折叠态：顶部居中的纯文字玻璃药丸（带展开开关，支持横向拖拽切页）
 *   - 展开态：左侧悬浮玻璃侧栏（图标 + 文字，支持平滑形变展开/收起）
 */
@Composable
fun MiuixGlassRail(
    items: List<Pair<ImageVector, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop? = null,
    state: GlassNavigationRailState = rememberGlassNavigationRailState(initialExpanded = false),
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val glassItems = remember(items) {
        items.map { (icon, label) -> GlassNavigationItem(icon = icon, label = label) }
    }
    GlassNavigationRail(
        items = glassItems,
        selectedIndex = selected,
        onSelect = { idx ->
            Haptics.click(view)
            onSelect(idx)
        },
        backdrop = backdrop,
        state = state,
        modifier = modifier,
        defaultWindowInsetsPadding = true,
    )
}

/** MIUIX 单选行：直接用 MIUIX 原生 SuperDropdown（行 + ⌃⌄ + 原生 popup）。 */
@Composable
fun MiuixPickerRow(
    title: String,
    value: String,
    options: List<String>,
    selectedIndex: Int,
    onPick: (Int) -> Unit,
) {
    top.yukonga.miuix.kmp.extra.SuperDropdown(
        items = options,
        selectedIndex = selectedIndex,
        title = title,
        summary = null,
        showValue = true,
        renderInRootScaffold = true,
        onSelectedIndexChange = { onPick(it) },
    )
}
