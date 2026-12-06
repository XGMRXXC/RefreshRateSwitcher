package com.dsh.refreshswitch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner

/**
 * MIUIX 的原生弹层 / NavDisplay / GlassSearchOverlay 需要 [LocalNavigationEventDispatcherOwner]。
 * 在 Activity（androidx.activity 1.13.0+）中已原生提供并接入系统返回键与预测性返回手势，直接复用；
 * 仅在无宿主场景（如悬浮窗 OverlayPanel）下兜底创建一个独立的 dispatcher。
 */
@Composable
fun MiuixPopupHost(content: @Composable () -> Unit) {
    val existing = LocalNavigationEventDispatcherOwner.current
    if (existing != null) {
        content()
    } else {
        val owner = rememberNavigationEventDispatcherOwner(parent = null)
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
            content()
        }
    }
}
