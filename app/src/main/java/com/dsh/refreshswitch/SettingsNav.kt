package com.dsh.refreshswitch

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

/**
 * 应用路由键（MIUIX 官方 miuix-nav）：
 * 标注 @Serializable，支持配置变更（横竖屏旋转）与进程重建后自动保存/恢复返回栈。
 */
@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Main : AppRoute

    @Serializable
    data object ThemeSettings : AppRoute
}
