package com.dsh.refreshswitch

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * 悬浮面板（OS4 柔光玻璃重构版）：
 *
 * - 使用带真正 [Window] 的 `TYPE_APPLICATION_OVERLAY` Dialog，启用 Android 12+ 官方
 *   `window.setBackgroundBlurRadius(px)`（绝不使用会整屏虚化的 `FLAG_BLUR_BEHIND`）：
 *   由 SurfaceFlinger 硬件合成器按 24dp 圆角实时采样并模糊面板背后任意应用/视频内容，
 *   全帧率、高采样率、零截图延迟、无四角黑影裁切。
 * - `FLAG_WATCH_OUTSIDE_TOUCH` + `ACTION_OUTSIDE` → 点面板外任意位置即播退场动画并关闭。
 */
object OverlayPanel {

    /** 卡片宽度（dp）——与旧版保持一致的紧凑尺寸。 */
    private const val CARD_WIDTH_DP = 300f

    /** 面板圆角（dp）——窗口模糊裁剪圆角与 Compose 玻璃卡片圆角严格一致。 */
    internal const val CARD_RADIUS_DP = 24f

    /** SurfaceFlinger 硬件实时背景模糊半径（dp，换算 px 后传给 setBackgroundBlurRadius）。 */
    private const val BLUR_RADIUS_DP = 36f

    @Volatile private var dialog: Dialog? = null
    @Volatile private var owner: OverlayOwner? = null
    @Volatile private var lastWm: WindowManager? = null
    @Volatile private var shownAtMs: Long = 0L

    private val handler = Handler(Looper.getMainLooper())
    private val finishHideRunnable = Runnable { finishHide() }

    /** 退出动画进行中：Compose 侧据此播放淡出。 */
    internal val dismissingState = mutableStateOf(false)

    /** 面板已就绪（实时硬件模糊无需等待截图，直接就绪播放入场动画）。 */
    internal val revealedState = mutableStateOf(false)

    /** 本次展示是否启用了实时硬件模糊。 */
    internal val liveBlurState = mutableStateOf(false)

    @JvmStatic
    fun canShow(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    @JvmStatic
    fun isShowing(): Boolean {
        val d = dialog ?: return false
        val decor = d.window?.decorView
        return d.isShowing && decor != null && decor.isAttachedToWindow && decor.visibility == View.VISIBLE
    }

    @JvmStatic
    fun show(ctx: Context): Boolean {
        handler.removeCallbacks(finishHideRunnable)
        val existing = dialog
        if (existing != null) {
            val decor = existing.window?.decorView
            val genuinelyVisible = existing.isShowing &&
                !dismissingState.value &&
                decor != null &&
                decor.isAttachedToWindow &&
                decor.visibility == View.VISIBLE
            if (genuinelyVisible) {
                // 面板已在屏幕上正常显示：刷新防误触窗口时间，避免通知栏收起瞬间的 ACTION_OUTSIDE 将其关闭
                shownAtMs = SystemClock.uptimeMillis()
                return true
            }
            // 残留的隐藏/退场中窗口（例如系统置为 GONE）：彻底销毁后重建
            finishHide()
        }
        if (!canShow(ctx)) return false
        dismissingState.value = false
        revealedState.value = false
        return try {
            val themedCtx = ContextThemeWrapper(ctx.applicationContext, R.style.OverlayGlassDialog)
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val dm = ctx.resources.displayMetrics
            val density = dm.density
            val screenW = if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds.width() else dm.widthPixels
            val cardW = minOf((screenW * 0.86f).toInt(), (CARD_WIDTH_DP * density).toInt())
            val radiusPx = CARD_RADIUS_DP * density

            val crossBlurSupported = Build.VERSION.SDK_INT >= 31 && wm.isCrossWindowBlurEnabled
            val blurEnabled = SwitchService.isBlur(ctx) && crossBlurSupported
            liveBlurState.value = blurEnabled

            val o = OverlayOwner()
            val dlg = object : Dialog(themedCtx, R.style.OverlayGlassDialog) {
                override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                    if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                        // 刚弹出 350ms 内忽略 ACTION_OUTSIDE，防止点击通知收起通知栏时的残留抬手事件把面板秒关
                        if (SystemClock.uptimeMillis() - shownAtMs >= 350L) {
                            OverlayPanel.hide()
                        }
                        return true
                    }
                    return super.dispatchTouchEvent(ev)
                }

                override fun onTouchEvent(event: MotionEvent): Boolean {
                    if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                        if (SystemClock.uptimeMillis() - shownAtMs >= 350L) {
                            OverlayPanel.hide()
                        }
                        return true
                    }
                    return super.onTouchEvent(event)
                }
            }
            dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            // 由上方 dispatchTouchEvent 统一处理带防误触保护的外部点击，避免 Dialog 底层绕过 finishHide 直接 cancel
            dlg.setCanceledOnTouchOutside(false)
            dlg.setOnCancelListener { OverlayPanel.hide() }
            dlg.setOnDismissListener {
                if (dialog === dlg) finishHide()
            }

            val win = dlg.window ?: return false
            win.setType(
                if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE,
            )
            // 绝不设置 FLAG_BLUR_BEHIND / FLAG_DIM_BEHIND：只模糊窗口自身圆角区域，不模糊/不压暗外部屏幕
            win.clearFlags(
                WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    or WindowManager.LayoutParams.FLAG_BLUR_BEHIND,
            )
            win.addFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                    or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            )
            win.setFormat(PixelFormat.TRANSLUCENT)
            win.setGravity(Gravity.CENTER)
            win.setElevation(0f)
            win.setWindowAnimations(R.style.OverlayGlassAnimation)

            // 先访问 decorView 触发 PhoneWindow.installDecor()，再设置圆角背景与实时背景模糊
            win.decorView.apply {
                setViewTreeLifecycleOwner(o)
                setViewTreeViewModelStoreOwner(o)
                setViewTreeSavedStateRegistryOwner(o)
                clipToOutline = true
            }

            // 窗口圆角背景：SurfaceFlinger 的 setBackgroundBlurRadius 按此 GradientDrawable 的圆角精确裁剪模糊区
            val bgDrawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusPx
                setColor(Color.TRANSPARENT)
            }
            win.setBackgroundDrawable(bgDrawable)
            if (Build.VERSION.SDK_INT >= 31) {
                win.setBackgroundBlurRadius(if (blurEnabled) (BLUR_RADIUS_DP * density).toInt() else 0)
            }

            val lp = win.attributes
            lp.width = cardW
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT
            if (Build.VERSION.SDK_INT >= 31) {
                lp.blurBehindRadius = 0
            }
            if (Build.VERSION.SDK_INT >= 28) {
                lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            win.attributes = lp

            val cv = ComposeView(themedCtx).apply {
                layoutParams = ViewGroup.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT)
                setViewTreeLifecycleOwner(o)
                setViewTreeViewModelStoreOwner(o)
                setViewTreeSavedStateRegistryOwner(o)
                setContent {
                    when (UiStyle.of(SwitchService.getUiStyle(ctx))) {
                        UiStyle.MIUIX -> AppTheme {
                            MiuixPopupHost {
                                PanelRoot(
                                    glassBlur = liveBlurState.value,
                                    onOpenApp = {
                                        SwitchService.openApp(ctx)
                                        hide()
                                    },
                                )
                            }
                        }

                        UiStyle.M3E -> M3eTheme {
                            M3ePanelRoot(
                                translucent = liveBlurState.value,
                                onOpenApp = {
                                    SwitchService.openApp(ctx)
                                    hide()
                                },
                            )
                        }

                        UiStyle.COUI -> CouiPanelRoot(
                            glassBlur = liveBlurState.value,
                            onOpenApp = {
                                SwitchService.openApp(ctx)
                                hide()
                            },
                        )
                    }
                }
            }
            dlg.setContentView(cv)

            o.start()
            dlg.show()
            // show() 之后再强制一次精确宽度与实时模糊半径（防止部分 ROM 重置）
            win.setLayout(cardW, WindowManager.LayoutParams.WRAP_CONTENT)
            if (Build.VERSION.SDK_INT >= 31) {
                win.setBackgroundBlurRadius(if (blurEnabled) (BLUR_RADIUS_DP * density).toInt() else 0)
            }

            dialog = dlg
            owner = o
            lastWm = wm
            shownAtMs = SystemClock.uptimeMillis()
            revealedState.value = true
            Log.i(ModeUtil.TAG, "overlay shown (blur=$blurEnabled)")
            true
        } catch (t: Throwable) {
            Log.e(ModeUtil.TAG, "overlay show failed", t)
            finishHide()
            false
        }
    }

    /** Compose 侧自带轮询，无需外部刷新。 */
    @JvmStatic
    fun refresh() {}

    /** 请求关闭：直接 dismiss Dialog，由 WindowManager/SurfaceFlinger 同步播放窗口退场动画（模糊区与面板一体缩放淡出）。 */
    @JvmStatic
    fun hide() {
        if (dialog == null) return
        finishHide()
    }

    /** 真正移除悬浮窗（幂等，确保不残留 GONE 状态的幽灵窗口）。 */
    @JvmStatic
    fun finishHide() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            handler.post { finishHide() }
            return
        }
        handler.removeCallbacks(finishHideRunnable)
        val d = dialog
        val o = owner
        val wm = lastWm
        dialog = null
        owner = null
        lastWm = null
        liveBlurState.value = false
        revealedState.value = false
        dismissingState.value = false
        val decor = try { d?.window?.decorView } catch (ignored: Throwable) { null }
        try {
            if (d != null && d.isShowing) d.dismiss()
        } catch (t: Throwable) {
            Log.e(ModeUtil.TAG, "overlay dismiss failed", t)
        }
        try {
            if (decor != null && decor.isAttachedToWindow && wm != null) {
                wm.removeViewImmediate(decor)
            }
        } catch (ignored: Throwable) {
        }
        try {
            o?.destroy()
        } catch (ignored: Throwable) {
        }
    }

    @JvmStatic
    fun openSystemSettings(ctx: Context) {
        try {
            val i = Intent("miui.intent.action.SCREEN_REFRESH")
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        } catch (t: Throwable) {
            try {
                val i = Intent(Settings.ACTION_DISPLAY_SETTINGS)
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            } catch (ignored: Throwable) {
            }
        }
        hide()
    }

    internal fun isLandscape(ctx: Context): Boolean =
        ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
}

/**
 * MIUIX 悬浮面板根：严格填满窗口 100% 尺寸（零内外偏差），进退场动画统一交由窗口级
 * `OverlayGlassAnimation` 驱动，保证 SurfaceFlinger 硬件模糊块与面板卡片完全同步缩放淡出。
 */
@androidx.compose.runtime.Composable
private fun PanelRoot(
    glassBlur: Boolean,
    onOpenApp: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val st = androidx.compose.runtime.remember { AppState(ctx) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { st.refresh() }
            kotlinx.coroutines.delay(1000)
        }
    }

    Box(Modifier.fillMaxWidth()) {
        PanelContent(
            st = st,
            modifier = Modifier.fillMaxWidth(),
            glassBlur = glassBlur,
            onOpenApp = onOpenApp,
        )
    }
}

/** 供非 Activity 窗口使用的 Compose 宿主（Lifecycle + ViewModelStore + SavedState）。 */
private class OverlayOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val controller = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

    fun start() {
        controller.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
