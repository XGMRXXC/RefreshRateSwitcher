package top.yukonga.miuix.kmp.extra

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.dsh.refreshswitch.LocalBlurBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * MIUIX 0.9.5+ 兼容层。
 *
 * - `SuperSwitch` → `SwitchPreference`
 * - `SuperDropdown` → OS4 官方 `GlassDropdownPreference`（带实时 backdrop 玻璃材质 + 弹性形变弹层）
 */
@Composable
fun SuperSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    summary: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    SwitchPreference(
        checked = checked,
        onCheckedChange = onCheckedChange,
        title = title,
        summary = summary,
        enabled = enabled,
        modifier = modifier,
    )
}

@Composable
fun SuperDropdown(
    items: List<String>,
    selectedIndex: Int,
    title: String,
    summary: String? = null,
    showValue: Boolean = true,
    renderInRootScaffold: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
    onSelectedIndexChange: (Int) -> Unit,
) {
    GlassDropdownPreference(
        onSelectedIndexChange = onSelectedIndexChange,
        items = items,
        selectedIndex = selectedIndex,
        title = title,
        backdrop = LocalBlurBackdrop.current,
        summary = summary,
        showValue = showValue,
        renderInRootScaffold = renderInRootScaffold,
        startAction = startAction,
    )
}
