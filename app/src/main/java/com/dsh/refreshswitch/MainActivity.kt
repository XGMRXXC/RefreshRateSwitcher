package com.dsh.refreshswitch

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.NavigationBar as M3NavigationBar
import androidx.compose.material3.NavigationBarItem as M3NavigationBarItem
import androidx.compose.material3.NavigationRail as M3NavigationRail
import androidx.compose.material3.NavigationRailItem as M3NavigationRailItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import androidx.activity.compose.BackHandler
import androidx.compose.animation.slideOutHorizontally
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.blur.layerBackdrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail as MiuixNavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiuixNavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.glass.rememberGlassSearchBarAlpha
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 应用外壳：按风格分别使用 MIUIX 或 Material3 组件；横屏时底栏自动移到左侧导航栏。 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 状态栏/导航栏沉浸：内容绘制到系统栏下方（栏背景透明，图标颜色跟随深浅色主题）
        enableEdgeToEdge()
        SwitchService.start(this)
        RestartJobService.schedule(this)
        requestNotifPermission()
        setContent { AppRoot() }
    }

    /** "隐藏后台任务"：离开界面即结束并移除任务。 */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && SwitchService.isHideRecents(this)) {
            finishAndRemoveTask()
        }
    }

    private fun requestNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val st = remember { AppState(ctx) }
    val style = UiStyle.of(SwitchService.getUiStyle(ctx))

    // 当前页签用 rememberSaveable 保存，横竖屏旋转时不会重置回主页
    var shellTab by rememberSaveable { mutableIntStateOf(0) }

    // 打开应用先立刻适配一次（重新枚举主屏 display 0 的挡位、重新检测 root），
    // 之后每秒在 IO 线程刷新（读 sysfs / 调用 su 不能放主线程）
    // 首次进入若未授予悬浮窗权限，直接带用户去系统设置授权（不再使用 root 授权）
    LaunchedEffect(Unit) {
        if (!com.dsh.refreshswitch.OverlayPanel.canShow(ctx)) {
            kotlinx.coroutines.delay(600)
            toast(ctx, "请授予「显示在其他应用上层」权限")
            SysActions.openOverlaySettings(ctx)
        }
    }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            st.refreshModes()
            st.refresh()
        }
        while (true) {
            withContext(Dispatchers.IO) { st.refresh() }
            delay(1000)
        }
    }

    when (style) {
        UiStyle.MIUIX -> AppTheme {
            ApplySystemBarAppearance()
            // MIUIX 原生下拉弹层 / NavDisplay 预测性返回需要 NavigationEventDispatcherOwner
            MiuixPopupHost {
                // MIUIX 官方 Navigation Page（miuix-nav：连续栈深度 + MiuixDefault 视差/变暗/圆角裁剪 + 1:1 跟手滑动返回）
                val backStack = rememberNavBackStack<AppRoute>(AppRoute.Main)
                val navCornerRadius = rememberNavSystemCornerRadius()
                val backdropColor = MiuixTheme.colorScheme.surface
                val effects = remember(navCornerRadius, backdropColor) {
                    NavDisplayEffects(
                        enableCornerClip = true,
                        cornerClipRadius = navCornerRadius,
                        cornerClipMode = NavCornerClipMode.Leading,
                        dimAmount = 0.5f,
                        blockInputDuringTransition = true,
                        backdropColor = backdropColor,
                    )
                }
                val swipeBackDirection = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
                    NavSwipeDirection.RightToLeft
                } else {
                    NavSwipeDirection.LeftToRight
                }
                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier.fillMaxSize(),
                    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                    transition = NavTransitions.MiuixDefault,
                    effects = effects,
                ) {
                    entry<AppRoute.Main> {
                        MiuixShell(
                            st = st,
                            onOpenTheme = {
                                if (backStack.lastOrNull() != AppRoute.ThemeSettings) {
                                    backStack.add(AppRoute.ThemeSettings)
                                }
                            },
                            startTab = shellTab,
                            onTabChange = { shellTab = it },
                        )
                    }
                    entry<AppRoute.ThemeSettings>(swipeDismiss = swipeBackDirection) {
                        MiuixThemeSettingsScreen(st) {
                            if (backStack.size > 1) backStack.removeLastOrNull()
                        }
                    }
                }
            }
        }
        UiStyle.M3E -> M3eTheme {
            ApplySystemBarAppearance()
            M3eShell(st)
        }
        UiStyle.COUI -> {
            ApplySystemBarAppearance()
            CouiShell(
                st = st,
                startTab = shellTab,
                onTabChange = { shellTab = it },
            )
        }
    }
}

/** 页码状态（两种风格共用，支持左右滑动）。 */
@Composable
private fun rememberTabPager(pageCount: Int): PagerState =
    rememberPagerState(pageCount = { pageCount })

/** 可左右滑动的页面容器（裁剪，避免滑出时与侧栏串台）。 */
@Composable
private fun TabPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    HorizontalPager(
        state = state,
        modifier = modifier.clipToBounds(),
    ) { index -> content(index) }
}

// =====================================================================
// MIUIX 外壳
// =====================================================================

@Composable
private fun MiuixShell(
    st: AppState,
    onOpenTheme: () -> Unit,
    startTab: Int = 0,
    onTabChange: (Int) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val auto = st.autoEnabled
    var autoSearching by rememberSaveable { mutableStateOf(false) }
    var autoMenuShow by remember { mutableStateOf(false) }
    val autoMenuAnchor = rememberGlassPopupAnchor()
    var rulesVersion by remember { mutableIntStateOf(0) }
    val searchListState = rememberLazyListState()
    val searchBarAlpha = rememberGlassSearchBarAlpha(autoSearching)
    val pageCount = if (auto) 3 else 2
    val pager = rememberPagerState(initialPage = startTab.coerceIn(0, pageCount - 1), pageCount = { pageCount })
    // 滑动切页或点击切页后，把当前页同步回 rememberSaveable，横竖屏旋转不会重置回主页
    LaunchedEffect(pager.settledPage) {
        onTabChange(pager.settledPage.coerceAtMost(pageCount - 1))
    }
    val tab = pager.currentPage.coerceAtMost(pageCount - 1)
    // 离开自动化页时自动收起搜索浮层与菜单
    LaunchedEffect(tab, auto) {
        if (!(auto && tab == 1)) {
            autoSearching = false
            autoMenuShow = false
        }
    }
    // 每次打开搜索时重置列表到顶部，避免上次滚动残留的深色图标压在状态栏下方形成黑块
    LaunchedEffect(autoSearching) {
        if (autoSearching) {
            searchListState.scrollToItem(0)
        }
    }
    val scrollBehavior = MiuixScrollBehavior()
    val topScrollMod = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    val floating = st.bottomBarStyle == BarStyle.FLOATING
    // 毛玻璃 / OS4 液态玻璃采样源（主题设置里的「模糊」开关控制）
    val backdrop = rememberBlurBackdrop(st.blurEnabled)
    val wide = isWideScreen()
    val expandRail = LocalConfiguration.current.screenWidthDp >= 1200
    val glassRailState = rememberGlassNavigationRailState(initialExpanded = expandRail)
    LaunchedEffect(expandRail) { glassRailState.expanded = expandRail }
    // 关掉自动化后当前页可能越界，回到最后一页
    LaunchedEffect(pageCount) { if (pager.currentPage > pageCount - 1) pager.scrollToPage(pageCount - 1) }
    val title = when (tab) {
        0 -> "刷新率"
        1 -> if (auto) "自动化" else "设置"
        else -> "设置"
    }
    val openOverlay: () -> Unit = {
        if (!OverlayPanel.show(ctx)) toast(ctx, "需要悬浮窗权限")
    }
    // 内容层 inset 由外壳传入：= 顶栏/底栏高度。页面把它当 contentPadding，
    // 所以首尾内容不被栏挡住，滚动时内容会穿过栏底作为模糊/玻璃采样源。
    val page: @Composable (Int, PaddingValues) -> Unit = { t, inset ->
        when (t) {
            0 -> HomeScreen(st, openOverlay, inset)
            1 -> if (auto) MiuixAutomationScreen(st, inset, rulesVersion, { rulesVersion++ })
            else SettingsScreen(st, onOpenTheme, inset)
            else -> SettingsScreen(st, onOpenTheme, inset)
        }
    }
    val navItems = remember(auto) {
        if (auto) {
            listOf(
                HomeIcon to "主页",
                MiuixIcons.Symbol.Tune.toImageVector() to "自动化",
                MiuixIcons.Symbol.Settings.toImageVector() to "设置",
            )
        } else {
            listOf(
                HomeIcon to "主页",
                MiuixIcons.Symbol.Settings.toImageVector() to "设置",
            )
        }
    }
    val go: (Int) -> Unit = { i -> onTabChange(i); scope.launch { pager.animateScrollToPage(i) } }
    val topBarSearchMod = Modifier.glassSearchBarTransition(autoSearching, st.blurEnabled) { 1f }
    // 进入搜索态时 GlassNavigationRail 会随底层容器一起淡出，不再额外下压搜索栏，避免状态栏下方留出大片空带
    val searchTopExtra = 0.dp

    // 根 Scaffold + Box：同时作为 SuperDropdown / GlassIconDropdownMenu / GlassSearchOverlay 的宿主，
    // 确保玻璃下拉菜单和全屏搜索浮层浮在导航栏与内容层之上，且搜索结果里的下拉选择也能正常弹出。
    MiuixScaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0),
    ) { _ ->
        Box(
            Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = searchBarAlpha.value }
                    .then(if (autoSearching) Modifier.clearAndSetSemantics { } else Modifier),
            ) {
                // 横屏 / 宽屏：悬浮样式用 OS4 官方 GlassNavigationRail；标准样式用官方 NavigationRail。
                if (wide) {
                    if (floating) {
                        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        var barHeightPx by remember { mutableIntStateOf(0) }
                        val pageInset = PaddingValues(
                            top = with(LocalDensity.current) { barHeightPx.toDp() },
                            bottom = navBottomPad,
                        )
                        val railShiftMod = Modifier.layout { measurable, constraints ->
                            val inset = ((GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth).toPx() *
                                glassRailState.progress).roundToInt()
                            val placeable = measurable.measure(constraints.offset(horizontal = -inset))
                            layout(constraints.maxWidth, placeable.height) {
                                placeable.placeRelative(inset, 0)
                            }
                        }
                        Box(Modifier.fillMaxSize()) {
                            // ① 内容层（铺满并挂 contentBlur，供 GlassTopAppBar / GlassNavigationRail / GlassDropdownPreference 共同采样）
                            Box(Modifier.fillMaxSize().contentBlur(backdrop)) {
                                CompositionLocalProvider(LocalBlurBackdrop provides backdrop) {
                                    Box(Modifier.fillMaxSize().then(railShiftMod)) {
                                        TabPager(
                                            pager,
                                            Modifier.fillMaxSize().then(topScrollMod),
                                        ) { page(it, pageInset) }
                                    }
                                }
                            }
                            // ② OS4 官方 GlassTopAppBar（兄弟层，不自采样；折叠成顶部药丸时标题平滑隐去）
                            Box(
                                Modifier
                                    .align(Alignment.TopStart)
                                    .fillMaxWidth()
                                    .then(railShiftMod)
                                    .onSizeChanged { barHeightPx = it.height },
                            ) {
                                GlassTopAppBar(
                                    title = title,
                                    contentModifier = topBarSearchMod,
                                    expandable = false,
                                    backdrop = backdrop,
                                    progressiveBlur = st.blurEnabled,
                                    scrollBehavior = scrollBehavior,
                                    titleAlpha = { glassRailState.progress },
                                    centerObstructionStart = if (!glassRailState.expanded && glassRailState.collapsedWidth > 0.dp) {
                                        glassRailState.collapsedStart
                                    } else {
                                        Dp.Unspecified
                                    },
                                    actions = {
                                        if (auto && tab == 1) {
                                            MiuixAutoTopActions(
                                                showSystem = st.autoShowSystem,
                                                onSearch = { autoMenuShow = false; autoSearching = true },
                                                onToggleSystem = {
                                                    AutoRules.setShowSystem(ctx, !st.autoShowSystem)
                                                    st.refresh()
                                                },
                                                backdrop = backdrop,
                                                useGlass = true,
                                                menuAnchor = autoMenuAnchor,
                                                onOpenMenu = { autoMenuShow = true },
                                            )
                                        }
                                    },
                                )
                            }
                            // ③ OS4 官方 GlassNavigationRail（浮于内容与顶栏之上）
                            MiuixGlassRail(
                                items = navItems,
                                selected = tab,
                                onSelect = go,
                                backdrop = backdrop,
                                state = glassRailState,
                            )
                        }
                    } else {
                        MiuixScaffold { scaffoldPadding ->
                            val ld = LocalLayoutDirection.current
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(
                                        start = scaffoldPadding.calculateStartPadding(ld),
                                        end = scaffoldPadding.calculateEndPadding(ld),
                                        bottom = scaffoldPadding.calculateBottomPadding(),
                                    )
                                    .background(MiuixTheme.colorScheme.surface),
                            ) {
                                Row(Modifier.fillMaxSize()) {
                                    val railState = rememberNavigationRailState(NavigationRailValue.Collapsed)
                                    MiuixNavigationRail(
                                        state = railState,
                                        modifier = Modifier.barBlur(backdrop).windowInsetsPadding(WindowInsets.statusBars),
                                    ) {
                                        navItems.forEachIndexed { i, (icon, label) ->
                                            MiuixNavigationRailItem(
                                                selected = tab == i,
                                                onClick = { Haptics.click(ctx); go(i) },
                                                icon = icon,
                                                label = label,
                                            )
                                        }
                                    }
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(MiuixTheme.colorScheme.surface),
                                    ) {
                                        var barHeightPx by remember { mutableIntStateOf(0) }
                                        val pageInset = PaddingValues(top = with(LocalDensity.current) { barHeightPx.toDp() })
                                        Box(Modifier.fillMaxSize()) {
                                            Box(Modifier.fillMaxSize().contentBlur(backdrop)) {
                                                CompositionLocalProvider(LocalBlurBackdrop provides backdrop) {
                                                    TabPager(
                                                        pager,
                                                        Modifier.fillMaxSize().then(topScrollMod),
                                                    ) { page(it, pageInset) }
                                                }
                                            }
                                            Box(
                                                Modifier
                                                    .align(Alignment.TopStart)
                                                    .onSizeChanged { barHeightPx = it.height },
                                            ) {
                                                ProgressiveBlurredBar(backdrop) {
                                                    MiuixTopAppBar(
                                                        title = title,
                                                        modifier = topBarSearchMod,
                                                        scrollBehavior = scrollBehavior,
                                                        color = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                                                        actions = {
                                                            if (auto && tab == 1) {
                                                                MiuixAutoTopActions(
                                                                    showSystem = st.autoShowSystem,
                                                                    onSearch = { autoMenuShow = false; autoSearching = true },
                                                                    onToggleSystem = {
                                                                        AutoRules.setShowSystem(ctx, !st.autoShowSystem)
                                                                        st.refresh()
                                                                    },
                                                                    backdrop = backdrop,
                                                                    useGlass = false,
                                                                    menuAnchor = autoMenuAnchor,
                                                                    onOpenMenu = { autoMenuShow = true },
                                                                )
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    MiuixScaffold(
                        topBar = {
                            if (floating) {
                                GlassTopAppBar(
                                    title = title,
                                    contentModifier = topBarSearchMod,
                                    backdrop = backdrop,
                                    progressiveBlur = st.blurEnabled,
                                    scrollBehavior = scrollBehavior,
                                    actions = {
                                        if (auto && tab == 1) {
                                            MiuixAutoTopActions(
                                                showSystem = st.autoShowSystem,
                                                onSearch = { autoMenuShow = false; autoSearching = true },
                                                onToggleSystem = {
                                                    AutoRules.setShowSystem(ctx, !st.autoShowSystem)
                                                    st.refresh()
                                                },
                                                backdrop = backdrop,
                                                useGlass = true,
                                                menuAnchor = autoMenuAnchor,
                                                onOpenMenu = { autoMenuShow = true },
                                            )
                                        }
                                    },
                                )
                            } else {
                                ProgressiveBlurredBar(backdrop) {
                                    MiuixTopAppBar(
                                        title = title,
                                        modifier = topBarSearchMod,
                                        scrollBehavior = scrollBehavior,
                                        color = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                                        actions = {
                                            if (auto && tab == 1) {
                                                MiuixAutoTopActions(
                                                    showSystem = st.autoShowSystem,
                                                    onSearch = { autoMenuShow = false; autoSearching = true },
                                                    onToggleSystem = {
                                                        AutoRules.setShowSystem(ctx, !st.autoShowSystem)
                                                        st.refresh()
                                                    },
                                                    backdrop = backdrop,
                                                    useGlass = false,
                                                    menuAnchor = autoMenuAnchor,
                                                    onOpenMenu = { autoMenuShow = true },
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        },
                        bottomBar = {
                            if (floating) {
                                // OS4 官方悬浮玻璃底栏（GlassNavigationBar）
                                MiuixGlassBottomBar(
                                    items = navItems,
                                    selected = tab,
                                    onSelect = go,
                                    backdrop = backdrop,
                                )
                            } else {
                                Box(Modifier.barBlur(backdrop)) {
                                    Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                                        MiuixNavigationBar(color = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface) {
                                            navItems.forEachIndexed { i, (icon, label) ->
                                                MiuixNavigationBarItem(
                                                    selected = tab == i,
                                                    onClick = { Haptics.click(ctx); go(i) },
                                                    icon = icon,
                                                    label = label,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    ) { padding ->
                        val pageInset = PaddingValues(
                            top = padding.calculateTopPadding(),
                            bottom = padding.calculateBottomPadding(),
                        )
                        Box(Modifier.fillMaxSize().contentBlur(backdrop)) {
                            CompositionLocalProvider(LocalBlurBackdrop provides backdrop) {
                                TabPager(
                                    pager,
                                    Modifier.fillMaxSize().then(topScrollMod),
                                ) { page(it, pageInset) }
                            }
                        }
                    }
                }
            }

            // 官方 OS4 玻璃形变下拉菜单（⋮ 按钮弹出，悬浮/标准底栏均统一使用 OS4 样式）
            GlassIconDropdownMenu(
                show = autoMenuShow,
                onDismissRequest = { autoMenuShow = false },
                anchor = autoMenuAnchor,
                anchorContent = {
                    Icon(
                        imageVector = MiuixIcons.Symbol.More.toImageVector(),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                },
                entries = listOf(
                    DropdownEntry(
                        listOf(
                            DropdownItem(
                                text = "显示系统应用",
                                selected = st.autoShowSystem,
                                onClick = {
                                    Haptics.click(ctx)
                                    autoMenuShow = false
                                    AutoRules.setShowSystem(ctx, !st.autoShowSystem)
                                    st.refresh()
                                },
                            ),
                        ),
                    ),
                ),
                backdrop = backdrop,
            )

            // 官方 OS4 液态玻璃搜索浮层（含顶栏淡出模糊过渡 + 弹性进退场 + 滚动渐进虚化）
            GlassSearchOverlay(
                expanded = autoSearching,
                onDismissRequest = { autoSearching = false },
                label = "搜索应用",
                scrollMaterialThreshold = 0.dp,
                blurEnabled = st.blurEnabled,
                searchTopPadding = { searchTopExtra },
                scrollOffset = {
                    if (searchListState.firstVisibleItemIndex > 0) {
                        Float.MAX_VALUE
                    } else {
                        searchListState.firstVisibleItemScrollOffset.toFloat()
                    }
                },
            ) { query ->
                MiuixAutomationSearchResults(
                    st = st,
                    query = query,
                    listState = searchListState,
                    rulesVersion = rulesVersion,
                    onRulesChanged = { rulesVersion++ },
                    searchTopExtra = searchTopExtra,
                )
            }
            // 搜索态状态栏保护带：覆盖状态栏高度，防止深色应用图标滚入状态栏产生黑块
            if (autoSearching) {
                val surface = MiuixTheme.colorScheme.surface
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(surface),
                )
            }
        }
    }
}

// =====================================================================
// M3E 外壳（Material 3）
// =====================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun M3eShell(st: AppState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val auto = st.autoEnabled
    var autoQuery by remember { mutableStateOf("") }
    var autoSearching by remember { mutableStateOf(false) }
    var themeOpen by remember { mutableStateOf(false) }   // 主题设置二级页

    // 二级页 = 独立整页：整体替换掉外壳（顶栏/底栏随之消失，无需条件补丁）
    if (themeOpen) {
        M3eThemeSettingsScreen(st) { themeOpen = false }
        return
    }
    val pageCount = if (auto) 3 else 2
    val pager = rememberPagerState(pageCount = { pageCount })
    val tab = pager.currentPage.coerceAtMost(pageCount - 1)
    val wide = isWideScreen()
    LaunchedEffect(pageCount) { if (pager.currentPage > pageCount - 1) pager.scrollToPage(pageCount - 1) }
    val title = when (tab) {
        0 -> "刷新率"
        1 -> if (auto) "自动化" else "设置"
        else -> "设置"
    }
    val pageIcon = when (tab) {
        0 -> HomeIcon
        1 -> if (auto) MiuixIcons.Symbol.Tune.toImageVector() else MiuixIcons.Symbol.Settings.toImageVector()
        else -> MiuixIcons.Symbol.Settings.toImageVector()
    }
    val openOverlay: () -> Unit = {
        if (!OverlayPanel.show(ctx)) toast(ctx, "需要悬浮窗权限")
    }
    val page: @Composable (Int) -> Unit = { t ->
        when (t) {
            0 -> M3eHomeScreen(st, openOverlay)
            1 -> if (auto) M3eAutomationScreen(st, autoQuery)
            else M3eSettingsScreen(st) { themeOpen = true }
            else -> M3eSettingsScreen(st) { themeOpen = true }
        }
    }
    val navItems = remember(auto) {
        if (auto) {
            listOf(
                HomeIcon to "主页",
                MiuixIcons.Symbol.Tune.toImageVector() to "自动化",
                MiuixIcons.Symbol.Settings.toImageVector() to "设置",
            )
        } else {
            listOf(
                HomeIcon to "主页",
                MiuixIcons.Symbol.Settings.toImageVector() to "设置",
            )
        }
    }
    val go: (Int) -> Unit = { i -> scope.launch { pager.animateScrollToPage(i) } }

    val floating = st.bottomBarStyle == BarStyle.FLOATING

    if (wide) {
        Row(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            if (floating) {
                // 横屏 + 悬浮底栏：胶囊竖排到左侧
                Box(
                    Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    M3eFloatingNav(navItems, tab, go, vertical = true)
                }
            } else {
                // 横屏 + 贴地底栏：M3 NavigationRail（自带窗口 inset）
                M3NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    navItems.forEachIndexed { i, (icon, label) ->
                        M3NavigationRailItem(
                            selected = tab == i,
                            onClick = { Haptics.click(ctx); go(i) },
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(label) },
                        )
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom,
                        ),
                    ),
            ) {
                M3eTopBar(
                title = if (autoSearching && tab == 1) "" else title,
                icon = pageIcon,
                actions = {
                    if (autoSearching && tab == 1) {
                        M3eAutoSearchField(
                            query = autoQuery,
                            onQueryChange = { autoQuery = it },
                            onClose = { autoQuery = ""; autoSearching = false },
                        )
                    } else if (auto && tab == 1) {
                        M3eAutoTopActions(
                            showSystem = st.autoShowSystem,
                            onSearch = { autoSearching = true },
                            onToggleSystem = {
                                AutoRules.setShowSystem(ctx, !st.autoShowSystem)
                                st.refresh()
                            },
                        )
                    }
                },
            )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    TabPager(pager, Modifier.fillMaxSize()) { page(it) }
                }
            }
        }
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                M3eTopBar(
                title = if (autoSearching && tab == 1) "" else title,
                icon = pageIcon,
                actions = {
                    if (autoSearching && tab == 1) {
                        M3eAutoSearchField(
                            query = autoQuery,
                            onQueryChange = { autoQuery = it },
                            onClose = { autoQuery = ""; autoSearching = false },
                        )
                    } else if (auto && tab == 1) {
                        M3eAutoTopActions(
                            showSystem = st.autoShowSystem,
                            onSearch = { autoSearching = true },
                            onToggleSystem = {
                                AutoRules.setShowSystem(ctx, !st.autoShowSystem)
                                st.refresh()
                            },
                        )
                    }
                },
            )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    TabPager(pager, Modifier.fillMaxSize()) { page(it) }
                }
            }
            if (floating) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(bottom = 12.dp),
                ) {
                    M3eFloatingNav(navItems, tab, go, vertical = false)
                }
            } else {
                // 贴地底栏：容器色覆盖到手势条区域，避免底部出现异色条
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
                ) {
                    M3NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        navItems.forEachIndexed { i, (icon, label) ->
                            M3NavigationBarItem(
                                selected = tab == i,
                                onClick = { Haptics.click(ctx); go(i) },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }
    }
}

