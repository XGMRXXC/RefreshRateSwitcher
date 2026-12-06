package com.dsh.refreshswitch

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.effect.CouiContour
import com.itos.coui.effect.CouiContourStyle
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.SpotlightPreset
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.effect.rememberCouiSpotlight
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageColors
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Group as CouiGroup
import com.itos.coui.layout.Item as CouiItem
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.menu.CouiMenuDefaults
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu as CouiMenu
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.navigation.CouiNavigationItem
import com.itos.coui.navigation.NavigationBar as CouiNavigationBar
import com.itos.coui.scroll.couiVerticalScroll
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.search.SearchBar as CouiSearchBar
import com.itos.coui.search.rememberCouiSearchBarState
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import com.itos.coui.switch.CouiSwitchDefaults
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.text.rememberCouiTextStyle
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.CollapsingTopAppBar as CouiCollapsingTopAppBar
import com.itos.coui.topappbar.CouiCollapsingAppBarDefaults
import com.itos.coui.topappbar.CouiTopAppBarButtonDefaults
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.LargeTopAppBar as CouiLargeTopAppBar
import com.itos.coui.topappbar.TopAppBarButton as CouiTopAppBarButton
import com.itos.coui.topappbar.TopAppBarButtonGroup as CouiTopAppBarButtonGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// ColorOS 17 UI 套件（ItosEO/COUI-Kit v17.0.0：凝光视效 / 轮廓光 / 跟手光）
// =====================================================================

@RequiresApi(34)
private class CouiShellRenderers {
    val bottom = CouiFloatingRenderer()
}

@Composable
private fun couiAsyncRefresh(st: AppState): () -> Unit {
    val scope = rememberCoroutineScope()
    return { scope.launch { withContext(Dispatchers.IO) { st.refresh() } } }
}

/** ColorOS 17 外壳：官方 CouiTheme + ProvideCouiMenuBackdrop + Scaffold + 折叠大标题 + 凝光胶囊底栏。 */
@Composable
fun CouiShell(
    st: AppState,
    startTab: Int = 0,
    onTabChange: (Int) -> Unit = {},
) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val view = LocalView.current
    val auto = st.autoEnabled
    val pageCount = if (auto) 3 else 2
    var tab by rememberSaveable { mutableIntStateOf(startTab.coerceIn(0, pageCount - 1)) }
    var themeOpen by rememberSaveable { mutableStateOf(false) }
    var autoQuery by rememberSaveable { mutableStateOf("") }
    var autoSearching by rememberSaveable { mutableStateOf(false) }
    var autoMenuExpanded by remember { mutableStateOf(false) }
    var rulesVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(pageCount) {
        if (tab > pageCount - 1) {
            tab = pageCount - 1
            onTabChange(tab)
        }
    }
    LaunchedEffect(tab, auto) {
        if (!(auto && tab == 1)) {
            autoSearching = false
            autoQuery = ""
            autoMenuExpanded = false
        }
    }

    val openOverlay: () -> Unit = {
        if (!OverlayPanel.show(ctx)) toast(ctx, "需要悬浮窗权限")
    }

    CouiTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalCouiContourGlowEnabled provides st.blurEnabled) {
            ProvideCouiMenuBackdrop { windowSource ->
                val windowBackdrop = rememberCouiWindowBackdrop()
                val colors = CouiPageDefaults.themeColors(dark)

                ProvideCouiMenuBackdrop(backdrop = if (st.blurEnabled) windowBackdrop else null) {
                    if (themeOpen) {
                        BackHandler { themeOpen = false }
                        Box(Modifier.fillMaxSize().then(windowSource).background(colors.background)) {
                            CouiThemeSettingsScreen(st, dark, colors) { themeOpen = false }
                        }
                    } else {
                        val renderers = remember {
                            if (Build.VERSION.SDK_INT >= 34) runCatching { CouiShellRenderers() }.getOrNull() else null
                        }
                        val homeScroll = rememberScrollState()
                        val settingsScroll = rememberScrollState()
                        val autoListState = rememberLazyListState()
                        val searchListState = rememberLazyListState()
                        val density = LocalDensity.current

                        val homeBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(
                            canScroll = { homeScroll.maxValue > 0 },
                        )
                        val autoBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(
                            canScroll = { autoListState.canScrollForward || autoListState.canScrollBackward },
                        )
                        val settingsBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(
                            canScroll = { settingsScroll.maxValue > 0 },
                        )

                        val activeBehavior = when (tab) {
                            0 -> homeBehavior
                            1 -> if (auto) autoBehavior else settingsBehavior
                            else -> settingsBehavior
                        }
                        val isAutoTab = auto && tab == 1
                        val searchState = key(isAutoTab) { rememberCouiSearchBarState(isAutoTab && autoSearching) }

                        BackHandler(enabled = isAutoTab && autoSearching) {
                            autoSearching = false
                            autoQuery = ""
                        }
                        LaunchedEffect(autoQuery) {
                            if (searchListState.firstVisibleItemIndex > 0 || searchListState.firstVisibleItemScrollOffset > 0) {
                                searchListState.scrollToItem(0)
                            }
                        }

                        val title = when (tab) {
                            0 -> "刷新率"
                            1 -> if (auto) "自动化" else "设置"
                            else -> "设置"
                        }

                        val navItems = if (auto) {
                            listOf(
                                CouiNavigationItem(
                                    title = "主页",
                                    icon = CouiIcons.Filled.Grid,
                                    selectedIcon = CouiIcons.Filled.Grid,
                                ),
                                CouiNavigationItem(
                                    title = "自动化",
                                    icon = CouiIcons.Outlined.SliderCustom,
                                    selectedIcon = CouiIcons.Filled.GridSliders,
                                ),
                                CouiNavigationItem(
                                    title = "设置",
                                    icon = CouiIcons.Outlined.Setting,
                                    selectedIcon = CouiIcons.Filled.Setting,
                                ),
                            )
                        } else {
                            listOf(
                                CouiNavigationItem(
                                    title = "主页",
                                    icon = CouiIcons.Filled.Grid,
                                    selectedIcon = CouiIcons.Filled.Grid,
                                ),
                                CouiNavigationItem(
                                    title = "设置",
                                    icon = CouiIcons.Outlined.Setting,
                                    selectedIcon = CouiIcons.Filled.Setting,
                                ),
                            )
                        }

                        val selectTab: (Int) -> Unit = { idx ->
                            if (idx != tab) {
                                Haptics.click(view)
                                tab = idx
                                onTabChange(idx)
                            }
                        }

                        Box(Modifier.fillMaxSize().then(windowSource).background(colors.background)) {
                            CouiScaffold(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .nestedScroll(activeBehavior.nestedScrollConnection),
                                containerColor = colors.background,
                                topBar = {
                                    if (isAutoTab) {
                                        CouiCollapsingTopAppBar(
                                            state = autoBehavior.state,
                                            searchState = searchState,
                                            title = title,
                                            color = colors.title,
                                            dark = dark,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box(Modifier.weight(1f)) {
                                                    CouiSearchBar(
                                                        state = searchState,
                                                        query = autoQuery,
                                                        onQueryChange = { autoQuery = it },
                                                        onExpandedChange = { exp ->
                                                            autoSearching = exp
                                                            if (!exp) autoQuery = ""
                                                        },
                                                        placeholder = "搜索应用",
                                                        cancelText = "取消",
                                                        clearDescription = "清空",
                                                        dark = dark,
                                                        shadowProgress = autoBehavior.state.collapsedFraction,
                                                    )
                                                }
                                                if (!searchState.active) {
                                                    Box {
                                                        if (Build.VERSION.SDK_INT >= 34) {
                                                            CouiTopAppBarButton(
                                                                onClick = {
                                                                    Haptics.click(view)
                                                                    autoMenuExpanded = true
                                                                },
                                                            ) {
                                                                Icon(
                                                                    imageVector = CouiIcons.Outlined.More,
                                                                    contentDescription = "更多",
                                                                    tint = colors.title,
                                                                    modifier = Modifier.size(22.dp),
                                                                )
                                                            }
                                                        } else {
                                                            val src = remember { MutableInteractionSource() }
                                                            Box(
                                                                Modifier
                                                                    .size(40.dp)
                                                                    .clip(CircleShape)
                                                                    .couiButtonFeedback(dark, src, true)
                                                                    .clickable(src, null) {
                                                                        Haptics.click(view)
                                                                        autoMenuExpanded = true
                                                                    },
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                Icon(
                                                                    imageVector = CouiIcons.Outlined.More,
                                                                    contentDescription = "更多",
                                                                    tint = colors.title,
                                                                    modifier = Modifier.size(22.dp),
                                                                )
                                                            }
                                                        }
                                                        CouiMenu(
                                                            expanded = autoMenuExpanded,
                                                            onDismissRequest = { autoMenuExpanded = false },
                                                            items = listOf(
                                                                CouiMenuItem(
                                                                    value = "sys",
                                                                    text = "显示系统应用",
                                                                    checked = st.autoShowSystem,
                                                                ),
                                                            ),
                                                            onItemClick = {
                                                                Haptics.click(view)
                                                                autoMenuExpanded = false
                                                                AutoRules.setShowSystem(ctx, !st.autoShowSystem)
                                                                st.refresh()
                                                            },
                                                            offset = DpOffset(0.dp, 4.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        val barColors = CouiTopAppBarDefaults.colors(
                                            titleColor = colors.title,
                                            dark = dark,
                                        )
                                        CouiLargeTopAppBar(
                                            title = {
                                                BasicText(
                                                    text = title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = LocalCouiTextStyle.current.copy(color = colors.title),
                                                )
                                            },
                                            scrollBehavior = activeBehavior,
                                            dark = dark,
                                            colors = barColors,
                                        )
                                    }
                                },
                                bottomBar = {
                                    if (Build.VERSION.SDK_INT >= 34 && renderers != null) {
                                        Box(Modifier.fillMaxWidth()) {
                                            CouiNavigationBar(
                                                modifier = Modifier.align(Alignment.BottomCenter),
                                                renderer = renderers.bottom,
                                                items = navItems,
                                                selectedIndex = tab.coerceIn(0, navItems.lastIndex),
                                                visible = !(isAutoTab && searchState.active),
                                                onSelection = selectTab,
                                            )
                                        }
                                    } else if (!(isAutoTab && searchState.active)) {
                                        CouiFallbackBottomBar(
                                            items = navItems,
                                            selectedIndex = tab.coerceIn(0, navItems.lastIndex),
                                            dark = dark,
                                            colors = colors,
                                            onSelect = selectTab,
                                        )
                                    }
                                },
                            ) { innerPadding ->
                                val contentPadding = remember(activeBehavior.state, innerPadding, density) {
                                    activeBehavior.state.contentPadding(innerPadding, density)
                                }
                                when (tab) {
                                    0 -> CouiHomeContent(
                                        st = st,
                                        dark = dark,
                                        colors = colors,
                                        scrollState = homeScroll,
                                        contentPadding = contentPadding,
                                        innerPadding = innerPadding,
                                        onOpenOverlay = openOverlay,
                                    )

                                    1 -> if (auto) {
                                        CouiAutomationContent(
                                            st = st,
                                            dark = dark,
                                            colors = colors,
                                            listState = autoListState,
                                            searchListState = searchListState,
                                            searchState = searchState,
                                            query = autoQuery,
                                            rulesVersion = rulesVersion,
                                            onRulesChanged = { rulesVersion++ },
                                            contentPadding = contentPadding,
                                            innerPadding = innerPadding,
                                        )
                                    } else {
                                        CouiSettingsContent(
                                            st = st,
                                            dark = dark,
                                            colors = colors,
                                            scrollState = settingsScroll,
                                            contentPadding = contentPadding,
                                            innerPadding = innerPadding,
                                            onOpenTheme = { themeOpen = true },
                                        )
                                    }

                                    else -> CouiSettingsContent(
                                        st = st,
                                        dark = dark,
                                        colors = colors,
                                        scrollState = settingsScroll,
                                        contentPadding = contentPadding,
                                        innerPadding = innerPadding,
                                        onOpenTheme = { themeOpen = true },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** API 33 降级底栏（API 34+ 自动使用 COUI-Kit 官方凝光流体胶囊 NavigationBar）。 */
@Composable
private fun CouiFallbackBottomBar(
    items: List<CouiNavigationItem>,
    selectedIndex: Int,
    dark: Boolean,
    colors: CouiPageColors,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.card)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val sel = index == selectedIndex
            val tint = if (sel) colors.accent else colors.summary
            val src = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(CouiShape(16.dp, 2f))
                    .couiButtonFeedback(dark, src, true)
                    .clickable(src, null) { onSelect(index) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = if (sel) item.selectedIcon else item.icon,
                    contentDescription = item.title,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(2.dp))
                CouiText(
                    text = item.title,
                    kind = CouiTextKind.GroupFooter,
                    color = tint,
                )
            }
        }
    }
}

// =====================================================================
// ColorOS 17 主页
// =====================================================================

@Composable
private fun CouiHomeContent(
    st: AppState,
    dark: Boolean,
    colors: CouiPageColors,
    scrollState: androidx.compose.foundation.ScrollState,
    contentPadding: PaddingValues,
    innerPadding: PaddingValues,
    onOpenOverlay: () -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val refresh = couiAsyncRefresh(st)
    val overscroll = rememberCouiOverscrollEffect()
    val locked = st.lockEnabled && st.lockedFps > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .couiVerticalScroll(scrollState, overscrollEffect = overscroll)
            .padding(contentPadding)
            .consumeWindowInsets(innerPadding)
            .padding(bottom = 24.dp),
    ) {
        // ---- Hero 状态卡（ColorOS 17 凝光强调卡 + 跟手光） ----
        val heroShape = CouiShape(24.dp, cornerWeight = 3f)
        val (heroLightInput, heroDrawLight) = rememberCouiSpotlight(
            interactive = true,
            preset = SpotlightPreset.OpaqueMedium1,
            dark = dark,
        )
        val heroBg = if (locked) {
            colors.accent.copy(alpha = if (dark) 0.24f else 0.12f)
        } else {
            colors.card
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CouiPageDefaults.horizontalMargin, vertical = 8.dp)
                .clip(heroShape)
                .background(heroBg, heroShape)
                .then(heroLightInput)
                .drawBehind { heroDrawLight?.invoke(this) }
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        CouiText(
                            text = when {
                                locked -> "已锁定 ${st.lockedFps}Hz"
                                st.screen.arr && st.capFps >= 60 -> "最高 ${st.capFps}Hz"
                                else -> "未锁定（自适应）"
                            },
                            kind = CouiTextKind.ItemTitle,
                            color = if (locked) colors.accent else colors.title,
                        )
                        Spacer(Modifier.height(2.dp))
                        CouiText(
                            text = if (locked) "系统或应用改动将由免冻结守护自动恢复"
                            else "点击下方挡位可即时切换刷新率",
                            kind = CouiTextKind.ItemSummary,
                            color = colors.summary,
                        )
                    }
                    CouiButton(
                        text = "悬浮窗",
                        onClick = { Haptics.click(view); onOpenOverlay() },
                        style = CouiButtonStyle.Secondary,
                        modifier = Modifier.height(38.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CouiStatChip(
                        label = "当前刷新率",
                        value = if (st.fps > 0) "${st.fps} Hz" else "--",
                        accent = colors.accent,
                        dark = dark,
                        colors = colors,
                        modifier = Modifier.weight(1f),
                    )
                    CouiStatChip(
                        label = if (locked) "锁定目标" else "当前上限",
                        value = when {
                            locked -> "${st.lockedFps} Hz"
                            st.capFps >= 60 -> "${st.capFps} Hz"
                            else -> "自适应"
                        },
                        accent = colors.title,
                        dark = dark,
                        colors = colors,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // ---- 快捷挡位选择（官方 COUI Button：胶囊弹性按压 + 跟手光 + 轮廓光） ----
        CouiGroup(
            title = "选择挡位",
            footer = "点击即切换；若锁定已开启，同时会将其设为锁定目标",
            colors = colors,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val perRow = 4
                st.modes.chunked(perRow).forEach { rowModes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowModes.forEach { m ->
                            val active = st.fps > 0 && m.fpsInt() == st.fps
                            CouiButton(
                                text = m.shortLabel(),
                                onClick = {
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
                                    refresh()
                                },
                                style = if (active) CouiButtonStyle.Primary else CouiButtonStyle.Secondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                            )
                        }
                        repeat(perRow - rowModes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        // ---- 锁定控制（LTPO 自动隐藏） ----
        if (!st.screen.arr) {
            CouiGroup(title = "刷新率锁定", colors = colors) {
                CouiSwitchRow(
                    title = "持续锁定当前刷新率",
                    summary = if (locked) "已锁定 ${st.lockedFps}Hz · 后台免冻结守护生效中" else "关闭后交还系统自适应调节",
                    checked = locked,
                    dark = dark,
                    colors = colors,
                    onCheckedChange = { on ->
                        Haptics.confirm(view)
                        if (!on) {
                            SwitchService.unlock(ctx)
                        } else {
                            val m = ModeUtil.findByFps(ctx, ModeUtil.currentFps(ctx), 1)
                            if (m != null) SwitchService.lockTo(ctx, m.id, m.fpsInt())
                            else SwitchService.setLockEnabled(ctx, true)
                        }
                        if (!SwitchService.isNotifyEnabled(ctx)) Daemon.sync(ctx)
                        refresh()
                    },
                )
            }
        }

        // ---- 多屏选择（仅多屏设备） ----
        if (st.displays.size > 1) {
            val current = st.displays.firstOrNull { it.id == st.targetDisplay } ?: st.displays.firstOrNull()
            val selectedIdx = st.displays.indexOfFirst { it.id == st.targetDisplay }.coerceAtLeast(0)
            CouiGroup(title = "多屏控制", colors = colors) {
                CouiMenuPickerRow(
                    title = "控制屏幕",
                    valueText = current?.label() ?: "—",
                    options = st.displays.map { it.label() },
                    selectedIndex = selectedIdx,
                    dark = dark,
                    colors = colors,
                ) { idx ->
                    val d = st.displays.getOrNull(idx) ?: return@CouiMenuPickerRow
                    SwitchService.setTargetDisplay(ctx, d.id)
                    ScreenInfo.invalidate()
                    toast(ctx, "已切到 " + d.label())
                    refresh()
                }
            }
        }

        // ---- 屏幕信息 ----
        CouiGroup(title = "屏幕信息", colors = colors) {
            CouiInfoRow("分辨率", if (st.screen.width > 0) "${st.screen.width} × ${st.screen.height}" else "—", colors)
            CouiDivider(color = colors.divider)
            CouiInfoRow("刷新率范围", st.screen.rangeText(), colors)
            CouiDivider(color = colors.divider)
            CouiInfoRow("当前模式", if (st.screen.modeFps > 0) "${st.screen.modeFps} Hz" else "—", colors)
            CouiDivider(color = colors.divider)
            CouiInfoRow("实际渲染", if (st.screen.renderFps > 0) "${st.screen.renderFps} Hz" else "—", colors)
            CouiDivider(color = colors.divider)
            CouiInfoRow("面板类型", if (st.screen.arr) "LTPO / 可变刷新率" else "固定刷新率", colors)
            CouiDivider(color = colors.divider)
            CouiInfoRow("屏幕密度", if (st.screen.densityDpi > 0) "${st.screen.densityDpi} dpi" else "—", colors)
        }
    }
}

@Composable
private fun CouiStatChip(
    label: String,
    value: String,
    accent: Color,
    dark: Boolean,
    colors: CouiPageColors,
    modifier: Modifier = Modifier,
) {
    val bg = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.04f)
    Column(
        modifier = modifier
            .clip(CouiShape(16.dp, 2f))
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        CouiText(text = label, kind = CouiTextKind.ItemSummary, color = colors.summary)
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = value,
            style = rememberCouiTextStyle(CouiTextKind.ItemTitle).copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            ),
        )
    }
}

// =====================================================================
// ColorOS 17 自动化页（CollapsingTopAppBar + SearchBar + COUI Menu）
// =====================================================================

@Composable
private fun CouiAutomationContent(
    st: AppState,
    dark: Boolean,
    colors: CouiPageColors,
    listState: androidx.compose.foundation.lazy.LazyListState,
    searchListState: androidx.compose.foundation.lazy.LazyListState,
    searchState: com.itos.coui.search.CouiSearchBarState,
    query: String,
    rulesVersion: Int,
    onRulesChanged: () -> Unit,
    contentPadding: PaddingValues,
    innerPadding: PaddingValues,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    var rules by remember { mutableStateOf(AutoRules.allRules(ctx)) }
    val (allApps, icons, loading) = rememberAppList(st.autoShowSystem, 0)
    val sortedApps = remember(allApps, rules) {
        allApps.sortedWith(compareByDescending<Array<String>> { (rules[it[0]] ?: 0) > 0 }.thenBy { it[1].lowercase() })
    }
    val filteredApps = remember(sortedApps, query) { filterApps(sortedApps, query) }
    val options = remember(st.modes) { ruleOptions(st) }

    LaunchedEffect(allApps, rulesVersion) { rules = AutoRules.allRules(ctx) }

    Box(Modifier.fillMaxSize()) {
        // ---- 主列表 ----
        LazyColumn(
            state = listState,
            userScrollEnabled = !searchState.active,
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding)
                .graphicsLayer { alpha = searchState.contentAlpha }
                .then(if (searchState.active) Modifier.clearAndSetSemantics {} else Modifier),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            if (loading && sortedApps.isEmpty()) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CouiText(text = "正在加载应用列表…", kind = CouiTextKind.ItemSummary, color = colors.summary)
                    }
                }
            } else {
                item(key = "apps-group") {
                    CouiGroup(
                        title = "应用规则（共 ${rules.size} 条生效）",
                        colors = colors,
                    ) {
                        sortedApps.forEachIndexed { idx, app ->
                            if (idx > 0) {
                                CouiDivider(startIndent = 68.dp, color = colors.divider)
                            }
                            val pkg = app[0]
                            val label = app[1]
                            val current = rules[pkg] ?: 0
                            CouiAppRuleRow(
                                label = label,
                                pkg = pkg,
                                icon = icons[pkg],
                                current = current,
                                options = options,
                                enabled = !searchState.active,
                                dark = dark,
                                colors = colors,
                                onPick = { fps ->
                                    AutoRules.setRule(ctx, pkg, fps)
                                    rules = AutoRules.allRules(ctx)
                                    onRulesChanged()
                                },
                            )
                        }
                    }
                }
            }
        }

        // ---- 搜索展开态结果层（官方 CollapsingTopAppBar + SearchBar 动画联动） ----
        if (searchState.active) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.background)
                    .imePadding()
                    .then(if (searchState.expanded) Modifier else Modifier.clearAndSetSemantics {})
                    .graphicsLayer {
                        alpha = searchState.resultsAlpha
                        translationY = with(density) {
                            CouiCollapsingAppBarDefaults.resultsStartOffset.toPx()
                        } * (1f - searchState.resultsAlpha)
                    },
            ) {
                LazyColumn(
                    state = searchListState,
                    userScrollEnabled = searchState.expanded,
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                    contentPadding = PaddingValues(
                        top = contentPadding.calculateTopPadding(),
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    ),
                ) {
                    if (filteredApps.isEmpty()) {
                        item(key = "empty") {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CouiText(text = "没有匹配的应用", kind = CouiTextKind.ItemSummary, color = colors.summary)
                            }
                        }
                    } else {
                        item(key = "search-results") {
                            CouiGroup(colors = colors) {
                                filteredApps.forEachIndexed { idx, app ->
                                    if (idx > 0) CouiDivider(startIndent = 68.dp, color = colors.divider)
                                    val pkg = app[0]
                                    val label = app[1]
                                    val current = rules[pkg] ?: 0
                                    CouiAppRuleRow(
                                        label = label,
                                        pkg = pkg,
                                        icon = icons[pkg],
                                        current = current,
                                        options = options,
                                        enabled = searchState.expanded,
                                        dark = dark,
                                        colors = colors,
                                        onPick = { fps ->
                                            AutoRules.setRule(ctx, pkg, fps)
                                            rules = AutoRules.allRules(ctx)
                                            onRulesChanged()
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
}

/** ColorOS 17 应用规则行：点击按触点弹出官方 COUI Menu（Fast Kawase 凝光模糊 + 轮廓光 + 勾选标记）。 */
@Composable
private fun CouiAppRuleRow(
    label: String,
    pkg: String,
    icon: ImageBitmap?,
    current: Int,
    options: List<Pair<Int, String>>,
    enabled: Boolean,
    dark: Boolean,
    colors: CouiPageColors,
    onPick: (Int) -> Unit,
) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    val anchor = rememberCouiMenuAnchor()
    val valueLabel = options.firstOrNull { it.first == current }?.second ?: "关闭"
    val active = current > 0

    Box {
        CouiItem(
            modifier = Modifier.couiMenuAnchor(anchor),
            icon = {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CouiShape(10.dp, 2f))
                        .background(if (dark) Color.White.copy(0.08f) else Color.Black.copy(0.05f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(34.dp))
                    }
                }
            },
            iconSize = 38.dp,
            summary = {
                CouiText(
                    text = shortPkg(pkg),
                    kind = CouiTextKind.ItemSummary,
                    color = colors.summary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CouiText(
                        text = valueLabel,
                        kind = CouiTextKind.ItemSummary,
                        color = if (active) colors.accent else colors.summary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = CouiIcons.Outlined.Popup,
                        contentDescription = null,
                        tint = if (active) colors.accent else colors.summary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            },
            onClick = {
                Haptics.click(view)
                anchor.open { expanded = true }
            },
            enabled = enabled,
            dark = dark,
        ) {
            CouiText(
                text = label,
                kind = CouiTextKind.ItemTitle,
                color = colors.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CouiMenu(
            modifier = Modifier.heightIn(max = 360.dp),
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = options.map { (fps, text) ->
                CouiMenuItem(value = fps, text = text, selected = fps == current)
            },
            onItemClick = { item ->
                Haptics.tick(view)
                expanded = false
                onPick(item.value)
            },
            anchor = anchor,
            showSelectionCheckmark = true,
        )
    }
}

// =====================================================================
// ColorOS 17 设置页 & 主题设置二级页
// =====================================================================

@Composable
private fun CouiSettingsContent(
    st: AppState,
    dark: Boolean,
    colors: CouiPageColors,
    scrollState: androidx.compose.foundation.ScrollState,
    contentPadding: PaddingValues,
    innerPadding: PaddingValues,
    onOpenTheme: () -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val refresh = couiAsyncRefresh(st)
    val overscroll = rememberCouiOverscrollEffect()
    val style = UiStyle.of(SwitchService.getUiStyle(ctx))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .couiVerticalScroll(scrollState, overscrollEffect = overscroll)
            .padding(contentPadding)
            .consumeWindowInsets(innerPadding)
            .padding(bottom = 24.dp),
    ) {
        // ---- 界面 ----
        CouiGroup(title = "界面", colors = colors) {
            CouiItem(
                summary = {
                    CouiText(
                        text = style.label + " · " + if (st.blurEnabled) "凝光模糊已开" else "凝光模糊已关",
                        kind = CouiTextKind.ItemSummary,
                        color = colors.summary,
                    )
                },
                trailing = {
                    Icon(
                        imageVector = CouiIcons.Filled.Next,
                        contentDescription = null,
                        tint = colors.summary,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = { Haptics.click(view); onOpenTheme() },
                dark = dark,
            ) {
                CouiText(text = "主题设置", kind = CouiTextKind.ItemTitle, color = colors.title)
            }
        }

        // ---- 自动化 ----
        CouiGroup(title = "自动化", colors = colors) {
            CouiSwitchRow(
                title = "按应用自动切换刷新率",
                summary = if (st.autoEnabled) "已开启 · 共 ${AutoRules.ruleCount(ctx)} 条规则，底栏显示「自动化」页"
                else "打开后底栏才会出现「自动化」页",
                checked = st.autoEnabled,
                dark = dark,
                colors = colors,
                onCheckedChange = { on ->
                    Haptics.click(view)
                    AutoRules.setEnabled(ctx, on)
                    toast(ctx, if (on) "自动化已开" else "自动化已关")
                    refresh()
                },
            )
        }

        // ---- 通知 ----
        CouiGroup(title = "通知与守护", colors = colors) {
            CouiSwitchRow(
                title = "常驻通知",
                summary = "在通知栏显示当前刷新率与点击呼出悬浮窗",
                checked = st.notifyEnabled,
                dark = dark,
                colors = colors,
                onCheckedChange = { on ->
                    Haptics.click(view)
                    SwitchService.setNotifyEnabled(ctx, on)
                    toast(ctx, if (on) "通知已开" else "通知已关")
                    refresh()
                },
            )
            CouiDivider(color = colors.divider)
            CouiSwitchRow(
                title = "Toast 提示",
                summary = if (st.toastEnabled) "显示全部操作与自动化切换提示" else "已关闭，所有 Toast 都不再弹出",
                checked = st.toastEnabled,
                dark = dark,
                colors = colors,
                onCheckedChange = { on ->
                    Haptics.click(view)
                    SwitchService.setToastEnabled(ctx, on)
                    if (on) toast(ctx, "提示已开")
                    refresh()
                },
            )
            CouiDivider(color = colors.divider)
            CouiSwitchRow(
                title = "通知被关闭后自动重发",
                summary = "手动划掉常驻通知后自动重发，避免入口丢失",
                checked = st.resendEnabled,
                dark = dark,
                colors = colors,
                onCheckedChange = { on ->
                    Haptics.click(view)
                    SwitchService.setResendEnabled(ctx, on)
                    if (on) {
                        SwitchService.resendNotification(ctx)
                        toast(ctx, "已重发一次通知，之后被关闭会自动重发")
                    } else {
                        toast(ctx, "已关闭自动重发")
                    }
                    refresh()
                },
            )
            CouiDivider(color = colors.divider)
            CouiItem(
                summary = {
                    CouiText(
                        text = if (st.notifyEnabled && st.daemonPid > 0) {
                            "通知栏常驻 · root 免冻结守护运行中（PID ${st.daemonPid}）"
                        } else if (st.notifyEnabled) {
                            "通知栏常驻 · 前台服务运行中"
                        } else if (st.daemonPid > 0) {
                            "root 免冻结守护运行中 · PID ${st.daemonPid}"
                        } else {
                            "root 守护未运行（需 root 权限）"
                        },
                        kind = CouiTextKind.ItemSummary,
                        color = colors.summary,
                    )
                },
                dark = dark,
            ) {
                CouiText(text = "守护状态", kind = CouiTextKind.ItemTitle, color = colors.title)
            }
        }

        // ---- 界面显示 ----
        CouiGroup(title = "界面显示", colors = colors) {
            CouiSwitchRow(
                title = "隐藏桌面图标",
                summary = "隐藏后仍可从悬浮窗右上角进入本应用",
                checked = st.hideIcon,
                dark = dark,
                colors = colors,
                onCheckedChange = { on ->
                    Haptics.click(view)
                    SwitchService.setHideIcon(ctx, on)
                    toast(ctx, if (on) "图标已隐藏" else "图标已显示")
                    refresh()
                },
            )
            CouiDivider(color = colors.divider)
            CouiSwitchRow(
                title = "隐藏后台任务",
                summary = "最近任务列表里看不到本应用，服务照常运行",
                checked = st.hideRecents,
                dark = dark,
                colors = colors,
                onCheckedChange = { on ->
                    Haptics.click(view)
                    SwitchService.setHideRecents(ctx, on)
                    toast(ctx, if (on) "已隐藏后台任务" else "已显示后台任务")
                    refresh()
                },
            )
        }

        // ---- 权限与守护 ----
        CouiGroup(title = "权限与守护", colors = colors) {
            CouiActionRow(
                title = "悬浮窗权限",
                summary = if (st.overlayGranted) "已开启，通知点击直接弹出凝光悬浮窗" else "未开启，请先授权",
                action = if (st.overlayGranted) "已开启" else "去开启",
                dark = dark,
                colors = colors,
            ) {
                if (ModeUtil.hasRoot() && ModeUtil.grantOverlay()) {
                    toast(ctx, "已通过 root 授予")
                    st.refresh()
                } else {
                    SysActions.openOverlaySettings(ctx)
                }
                refresh()
            }
            CouiDivider(color = colors.divider)
            CouiActionRow(
                title = "电池优化白名单",
                summary = if (st.batteryWhitelisted) "已加入，不易被系统回收" else "未加入，可能被系统回收",
                action = if (st.batteryWhitelisted) "已完成" else "去设置",
                dark = dark,
                colors = colors,
            ) { SysActions.openBatterySettings(ctx) }
            CouiDivider(color = colors.divider)
            CouiActionRow(
                title = "自启动（HyperOS）",
                summary = "允许后台自启，被杀后可自动恢复",
                action = "去设置",
                dark = dark,
                colors = colors,
            ) {
                Haptics.click(view)
                SysActions.openAutostart(ctx)
            }
            CouiDivider(color = colors.divider)
            CouiActionRow(
                title = "重启常驻服务",
                summary = "立即重新拉起前台服务与 root 免冻结守护",
                action = "执行",
                dark = dark,
                colors = colors,
            ) {
                Haptics.click(view)
                SwitchService.start(ctx)
                RestartJobService.schedule(ctx)
                toast(ctx, "已重启服务")
                refresh()
            }
        }

        // ---- 关于 ----
        CouiGroup(title = "关于", colors = colors) {
            CouiInfoRow("版本", "4.2.3", colors)
            CouiDivider(color = colors.divider)
            CouiInfoRow(
                "root",
                when {
                    !st.rootChecked -> "检测中…"
                    st.root -> "已授权 ✓"
                    else -> "未授权 ✗"
                },
                colors,
            )
            CouiDivider(color = colors.divider)
            CouiInfoRow("界面套件", "ColorOS 17 (COUI-Kit 17.0.0)", colors)
        }
    }
}

/** ColorOS 17 主题设置二级页：官方 LargeTopAppBar + TopAppBarButton 返回 + COUI Menu 菜单。 */
@Composable
private fun CouiThemeSettingsScreen(
    st: AppState,
    dark: Boolean,
    colors: CouiPageColors,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val refresh = couiAsyncRefresh(st)
    val style = UiStyle.of(SwitchService.getUiStyle(ctx))
    val scroll = rememberScrollState()
    val overscroll = rememberCouiOverscrollEffect()
    val density = LocalDensity.current
    val behavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(canScroll = { scroll.maxValue > 0 })

    CouiScaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(behavior.nestedScrollConnection),
        containerColor = colors.background,
        topBar = {
            val barColors = CouiTopAppBarDefaults.colors(titleColor = colors.title, dark = dark)
            CouiLargeTopAppBar(
                title = {
                    BasicText(
                        text = "主题设置",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = LocalCouiTextStyle.current.copy(color = colors.title),
                    )
                },
                navigationIcon = {
                    if (Build.VERSION.SDK_INT >= 34) {
                        CouiTopAppBarButton(onClick = { Haptics.click(view); onBack() }) {
                            Icon(
                                imageVector = CouiIcons.Filled.Back,
                                contentDescription = "返回",
                                tint = colors.title,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else {
                        val src = remember { MutableInteractionSource() }
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .couiButtonFeedback(dark, src, true)
                                .clickable(src, null) { Haptics.click(view); onBack() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = CouiIcons.Filled.Back,
                                contentDescription = "返回",
                                tint = colors.title,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                },
                scrollBehavior = behavior,
                dark = dark,
                colors = barColors,
            )
        },
    ) { innerPadding ->
        val contentPadding = remember(behavior.state, innerPadding, density) {
            behavior.state.contentPadding(innerPadding, density)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .couiVerticalScroll(scroll, overscrollEffect = overscroll)
                .padding(contentPadding)
                .consumeWindowInsets(innerPadding)
                .padding(bottom = 24.dp),
        ) {
            CouiGroup(title = "主题", colors = colors) {
                CouiMenuPickerRow(
                    title = "界面风格",
                    valueText = style.label,
                    options = UiStyle.entries.map { it.label },
                    selectedIndex = style.id,
                    dark = dark,
                    colors = colors,
                ) { idx ->
                    SwitchService.setUiStyle(ctx, idx)
                    (ctx as? Activity)?.recreate()
                }
                CouiDivider(color = colors.divider)
                CouiSwitchRow(
                    title = "凝光模糊与轮廓光",
                    summary = if (st.blurEnabled) "已开启：菜单、底栏与悬浮窗启用实时模糊和凝光轮廓"
                    else "关闭后使用高对比度纯色材质",
                    checked = st.blurEnabled,
                    dark = dark,
                    colors = colors,
                    onCheckedChange = {
                        Haptics.click(view)
                        SwitchService.setBlur(ctx, it)
                        refresh()
                    },
                )
            }
        }
    }
}

// =====================================================================
// ColorOS 17 通用设置行（Switch / Menu / Action / Info）
// =====================================================================

@Composable
private fun CouiSwitchRow(
    title: String,
    summary: String? = null,
    checked: Boolean,
    dark: Boolean,
    colors: CouiPageColors,
    onCheckedChange: (Boolean) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    CouiItem(
        modifier = Modifier
            .defaultMinSize(minHeight = CouiPageDefaults.rowMinHeight)
            .couiButtonFeedback(dark, source, true, list = true)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        summary = summary?.let { s ->
            { CouiText(text = s, kind = CouiTextKind.ItemSummary, color = colors.summary) }
        },
        trailing = {
            CouiSwitch(
                checked = checked,
                onCheckedChange = null,
                interactionSource = source,
                onDragCheckedChange = onCheckedChange,
                dark = dark,
                colors = CouiSwitchDefaults.colors(colors.accent, dark),
            )
        },
        dark = dark,
    ) {
        CouiText(text = title, kind = CouiTextKind.ItemTitle, color = colors.title)
    }
}

@Composable
private fun CouiMenuPickerRow(
    title: String,
    valueText: String,
    options: List<String>,
    selectedIndex: Int,
    dark: Boolean,
    colors: CouiPageColors,
    onPick: (Int) -> Unit,
) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    val anchor = rememberCouiMenuAnchor()

    Box {
        CouiItem(
            modifier = Modifier.couiMenuAnchor(anchor),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CouiText(text = valueText, kind = CouiTextKind.ItemSummary, color = colors.summary)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = CouiIcons.Outlined.Popup,
                        contentDescription = null,
                        tint = colors.summary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            },
            onClick = {
                Haptics.click(view)
                anchor.open { expanded = true }
            },
            dark = dark,
        ) {
            CouiText(text = title, kind = CouiTextKind.ItemTitle, color = colors.title)
        }
        CouiMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = options.mapIndexed { idx, label ->
                CouiMenuItem(value = idx, text = label, selected = idx == selectedIndex)
            },
            onItemClick = { item ->
                Haptics.tick(view)
                expanded = false
                onPick(item.value)
            },
            anchor = anchor,
            showSelectionCheckmark = true,
        )
    }
}

@Composable
private fun CouiActionRow(
    title: String,
    summary: String,
    action: String,
    dark: Boolean,
    colors: CouiPageColors,
    onClick: () -> Unit,
) {
    CouiItem(
        summary = { CouiText(text = summary, kind = CouiTextKind.ItemSummary, color = colors.summary) },
        trailing = {
            CouiText(
                text = action,
                kind = CouiTextKind.ItemSummary,
                color = colors.accent,
                modifier = Modifier.padding(start = 8.dp),
            )
        },
        onClick = onClick,
        dark = dark,
    ) {
        CouiText(text = title, kind = CouiTextKind.ItemTitle, color = colors.title)
    }
}

@Composable
private fun CouiInfoRow(
    label: String,
    value: String,
    colors: CouiPageColors,
) {
    CouiItem(
        trailing = { CouiText(text = value, kind = CouiTextKind.ItemSummary, color = colors.summary) },
    ) {
        CouiText(text = label, kind = CouiTextKind.ItemTitle, color = colors.title)
    }
}

// =====================================================================
// ColorOS 17「凝光视效」悬浮窗（配合 OverlayPanel 实时硬件背景模糊）
// =====================================================================

@Composable
fun CouiPanelRoot(
    glassBlur: Boolean,
    onOpenApp: () -> Unit,
) {
    val ctx = LocalContext.current
    val dark = isSystemInDarkTheme()
    val st = remember { AppState(ctx) }

    LaunchedEffect(Unit) {
        while (true) {
            withContext(Dispatchers.IO) { st.refresh() }
            delay(1000)
        }
    }

    CouiTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalCouiContourGlowEnabled provides glassBlur) {
            CouiPanelContent(
                st = st,
                dark = dark,
                glassBlur = glassBlur,
                onOpenApp = onOpenApp,
            )
        }
    }
}

/**
 * ColorOS 17 凝光悬浮窗主体：
 * - 几何：CouiShape(24.dp, cornerWeight = 2f) 连续曲率超椭圆；
 * - 表面：API 33+ 使用 COUI-Kit 官方 `CouiContour(Dialog)` 凝光白光轮廓与内晕（直接叠加在系统实时模糊之上）；
 * - 光效：COUI-Kit 官方 `rememberCouiSpotlight(TranslucentLarge1)` 触摸跟手光斑；
 * - 控件：全部使用官方 COUI `Button`（弹性形变 + 跟手光 + 轮廓光）与 COUI `Switch`。
 */
@Composable
private fun CouiPanelContent(
    st: AppState,
    dark: Boolean,
    glassBlur: Boolean,
    onOpenApp: () -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val colors = CouiPageDefaults.themeColors(dark)
    val locked = st.lockEnabled && st.lockedFps > 0

    fun asyncRefresh() {
        scope.launch { withContext(Dispatchers.IO) { st.refresh() } }
    }

    val panelShape = CouiShape(OverlayPanel.CARD_RADIUS_DP.dp, cornerWeight = 2f)
    val surfaceColor = when {
        glassBlur && dark -> Color(0xFF1A1C20).copy(alpha = 0.62f)
        glassBlur -> Color(0xFFFAFBFD).copy(alpha = 0.66f)
        else -> colors.card
    }

    // 官方 COUI 凝光轮廓与内晕（输出已包含 surfaceColor，不叠加双层底色）
    val contour = remember {
        if (Build.VERSION.SDK_INT >= 33) CouiContour(floating = false, style = CouiContourStyle.Dialog) else null
    }
    val (spotlightInput, drawSpotlight) = rememberCouiSpotlight(
        interactive = true,
        preset = SpotlightPreset.TranslucentLarge1,
        dark = dark,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(panelShape)
            .then(spotlightInput)
            .drawBehind {
                if (Build.VERSION.SDK_INT >= 33 && contour != null) {
                    val radiusPx = OverlayPanel.CARD_RADIUS_DP.dp.toPx()
                    val shader = contour.shader(
                        size = size,
                        density = density,
                        radiusPx = radiusPx,
                        cornerWeight = 2f,
                        surfaceColor = surfaceColor,
                        innerGlowAlpha = if (glassBlur) (if (dark) 0.24f else 0.34f) else 0.14f,
                        lineAlpha = if (glassBlur) (if (dark) 0.42f else 0.72f) else 0.22f,
                        effectAlpha = 1f,
                    )
                    drawRect(brush = ShaderBrush(shader))
                } else {
                    drawRect(color = surfaceColor)
                }
                drawSpotlight?.invoke(this)
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // ---- 顶行：标题 + COUI 圆形进入应用按钮 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                CouiText(
                    text = "刷新率",
                    kind = CouiTextKind.GroupTitle,
                    color = colors.summary,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                )
                val openSrc = remember { MutableInteractionSource() }
                val circleBg = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(circleBg, CircleShape)
                        .couiButtonFeedback(dark, openSrc, true)
                        .clickable(openSrc, null, role = Role.Button) {
                            Haptics.click(view)
                            onOpenApp()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CouiIcons.Filled.Next,
                        contentDescription = "进入应用",
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // ---- 当前刷新率大字 + ColorOS 17 状态胶囊 ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = if (st.fps > 0) "${st.fps}" else "--",
                    style = rememberCouiTextStyle(CouiTextKind.ItemTitle).copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                    ),
                )
                BasicText(
                    text = " Hz",
                    style = rememberCouiTextStyle(CouiTextKind.ItemSummary).copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.summary,
                    ),
                    modifier = Modifier.padding(start = 2.dp, top = 8.dp),
                )
                Spacer(Modifier.weight(1f))
                val pillBg = if (locked) {
                    colors.accent.copy(alpha = if (dark) 0.28f else 0.15f)
                } else {
                    if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f)
                }
                val pillFg = if (locked) colors.accent else colors.summary
                Row(
                    modifier = Modifier
                        .clip(CouiCapsuleShape)
                        .background(pillBg, CouiCapsuleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = CouiIcons.Filled.Lock,
                        contentDescription = null,
                        tint = pillFg,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    BasicText(
                        text = when {
                            locked -> "已锁定 ${st.lockedFps}Hz"
                            st.screen.arr && st.capFps >= 60 -> "最高 ${st.capFps}Hz"
                            else -> "未锁定"
                        },
                        style = rememberCouiTextStyle(CouiTextKind.GroupFooter).copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = pillFg,
                        ),
                        maxLines = 1,
                    )
                }
            }

            // ---- 刷新率挡位：3 列 COUI 官方胶囊 Button（弹性形变 + 跟手光 + 轮廓光） ----
            val perRow = 3
            st.modes.chunked(perRow).forEachIndexed { rowIndex, rowModes ->
                if (rowIndex > 0) Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowModes.forEach { m ->
                        val active = st.fps > 0 && m.fpsInt() == st.fps
                        CouiButton(
                            text = m.shortLabel(),
                            onClick = {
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
                            },
                            style = if (active) CouiButtonStyle.Primary else CouiButtonStyle.Secondary,
                            colors = if (active) {
                                CouiButtonDefaults.primaryColors(colors.accent)
                            } else {
                                CouiButtonDefaults.secondaryColors(dark = dark)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                        )
                    }
                    repeat(perRow - rowModes.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            // ---- 锁定开关条（COUI 官方 Switch） ----
            if (!st.screen.arr) {
                val stripBg = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.045f)
                val stripShape = CouiShape(16.dp, 2f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(stripShape)
                        .background(stripBg, stripShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CouiText(
                        text = "锁定刷新率",
                        kind = CouiTextKind.ItemTitle,
                        color = colors.title,
                        modifier = Modifier.weight(1f),
                    )
                    CouiSwitch(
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
                        dark = dark,
                        colors = CouiSwitchDefaults.colors(colors.accent, dark),
                    )
                }
            }

            BasicText(
                text = rememberForegroundRuleText() + "\n点击面板外任意位置关闭",
                style = rememberCouiTextStyle(CouiTextKind.GroupFooter).copy(
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = colors.summary,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
        }
    }
}
