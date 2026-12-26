package com.chronie.gift.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.chronie.gift.R
import com.chronie.gift.data.MiniProgramApi
import com.chronie.gift.ui.components.FloatingBottomBar
import com.chronie.gift.ui.components.FloatingBottomBarItem
import com.chronie.gift.ui.components.FloatingBottomBarMode
import com.chronie.gift.data.MiniProgramManifest
import com.chronie.gift.data.MiniProgramOfflineCache
import com.chronie.gift.data.MiniProgramStore
import com.chronie.gift.data.ServerConfig
import com.chronie.gift.ui.navigation.MiniProgramRunnerKey
import com.chronie.gift.ui.permissions.rememberLocalNetworkPermissionRequester
import com.chronie.gift.ui.theme.GiftIcons
import com.chronie.gift.ui.theme.GlassActionButton
import com.chronie.gift.ui.theme.GlassSurfaceCard
import com.chronie.gift.ui.theme.PageBackdrop
import com.chronie.gift.ui.theme.glassSurface
import com.chronie.gift.ui.theme.isDarkGlassTheme
import com.chronie.gift.ui.theme.rememberPageBackdrop
import com.chronie.gift.ui.miniprogram.BridgeActionSheetRequest
import com.chronie.gift.ui.miniprogram.BridgeDialogRequest
import com.chronie.gift.ui.miniprogram.BridgeGlassSheetRequest
import com.chronie.gift.ui.miniprogram.MiniProgramBridge
import com.chronie.gift.ui.miniprogram.MiniProgramRuntime
import com.chronie.gift.ui.miniprogram.NativeGlassComponentLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.rememberCoroutineScope

/**
 * Full-screen WebView runner for a hosted mini-program.
 *
 * The server catalog is loaded first so the runtime knows the manifest (name,
 * entry, icon, storage namespace). All native UI, features and layout calls
 * from the web page are handled by [MiniProgramRuntime].
 */
@Composable
fun MiniProgramRunnerScreen(
    navKey: MiniProgramRunnerKey,
    onBack: () -> Unit,
    onOpenMiniProgram: (String) -> Unit,
    onManifestResolved: (MiniProgramManifest) -> Unit = {},
) {
    val context = LocalContext.current
    val baseUrl = remember { ServerConfig.getApiBaseUrl(context) }
    var manifest by remember { mutableStateOf<MiniProgramManifest?>(null) }
    var loadError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val lnpRequester = rememberLocalNetworkPermissionRequester(
        onDenied = { loadError = true }
    )

    LaunchedEffect(navKey.id, baseUrl) {
        lnpRequester.ensure {
            scope.launch {
                val resolvedManifest = runCatching {
                    withContext(Dispatchers.IO) { MiniProgramApi.fetchMiniPrograms(context, baseUrl) }
                }.getOrNull()
                    ?.firstOrNull { it.id == navKey.id }
                    ?: MiniProgramManifest(id = navKey.id, name = navKey.id, entry = navKey.entry)
                manifest = resolvedManifest
                onManifestResolved(resolvedManifest)
            }
        }
    }

    val resolved = manifest
    if (resolved == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loadError) {
                Text(
                    text = stringResource(R.string.mini_programs_error),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                )
            } else {
                CircularProgressIndicator()
            }
        }
        return
    }

    RunnerContent(
        manifest = resolved,
        baseUrl = baseUrl,
        onBack = onBack,
        onOpenMiniProgram = onOpenMiniProgram,
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun RunnerContent(
    manifest: MiniProgramManifest,
    baseUrl: String,
    onBack: () -> Unit,
    onOpenMiniProgram: (String) -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    // GiftTheme overrides LocalContext with a locale ConfigurationContext (ContextImpl),
    // so resolve the hosting Activity through the ContextWrapper chain instead of casting.
    val activity = remember(view) {
        view.context.findActivity() ?: context.findActivity()
    }
    if (activity == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.mini_programs_error),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            )
        }
        return
    }
    val screenBackdrop = rememberPageBackdrop()
    val isDark = isDarkGlassTheme()
    val store = remember { MiniProgramStore(context) }
    val scrollBehavior = MiuixScrollBehavior()
    var pageLoadFailed by remember { mutableStateOf(false) }

    val runtime = remember(manifest, baseUrl) {
        MiniProgramRuntime(
            activity = activity,
            manifest = manifest,
            baseUrl = baseUrl,
            store = store,
            darkTheme = isDark,
            onNavigateTo = onOpenMiniProgram,
            onNavigateBack = onBack,
        )
    }

    // Keep the WebView's theme contract synchronized with the host's Miuix theme.
    LaunchedEffect(isDark) {
        runtime.syncTheme(isDark)
    }

    // Stable lambdas prevent FloatingBottomBar's LaunchedEffects from restarting on
    // every recomposition while the tab selection is driven by runtime state.
    val selectedIndexProvider = remember(runtime) { { runtime.selectedTabIndex } }
    val tabSelectionHandler = remember(runtime) { { index: Int ->
        if (runtime.selectedTabIndex != index) runtime.notifyTabBarTap(index)
    } }

    DisposableEffect(runtime) {
        onDispose {
            runtime.dispatchEvent("hide", emptyMap<String, Any>())
            runtime.webView?.stopLoading()
            runtime.webView?.destroy()
            runtime.dispose()
        }
    }

    BackHandler(enabled = true) {
        if (runtime.interceptBack) {
            runtime.dispatchEvent("back", emptyMap<String, Any>())
        } else {
            onBack()
        }
    }

    val entryUrl = remember(manifest, baseUrl) { manifest.entryUrl(baseUrl) }

    Scaffold(
        topBar = {
            if (runtime.navBar.visible) {
                // Compact centered title with progressive glass band; the close control
                // lives on the trailing edge so the title stays optically centered.
                GlassTopAppBar(
                    style = GlassDefaults.style(isDarkGlassTheme()),
                    title = runtime.navBar.title,
                    largeTitle = runtime.navBar.title,
                    expandable = false,
                    progressiveBlur = true,
                    backdrop = screenBackdrop,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {},
                    actions = {
                        runtime.navBar.rightText?.let { text ->
                            Text(
                                text = text,
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .clickable(
                                        role = Role.Button,
                                        onClick = {
                                            runtime.dispatchEvent(
                                                "menuTap",
                                                mapOf("text" to text),
                                            )
                                        },
                                    ),
                            )
                        }
                        if (runtime.navBar.showBackButton) {
                            GlassIconButton(
                                onClick = onBack,
                                backdrop = screenBackdrop,
                                style = GlassDefaults.style(isDarkGlassTheme()),
                            ) {
                                Icon(
                                    imageVector = GiftIcons.Close,
                                    contentDescription = stringResource(R.string.mini_programs_close),
                                )
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (runtime.tabBar.visible && runtime.tabBar.items.isNotEmpty()) {
                // Reuse the host's real backdrop-sampled liquid glass floating bar
                // (vibrancy + lens + interactive highlight) instead of a flat card.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FloatingBottomBar(
                        modifier = Modifier.wrapContentWidth(),
                        selectedIndex = selectedIndexProvider,
                        onSelected = tabSelectionHandler,
                        backdrop = screenBackdrop,
                        tabsCount = runtime.tabBar.items.size,
                        mode = FloatingBottomBarMode.LiquidGlass,
                        // autoWidth also enables per-tab width measurement used by the
                        // indicator; keeping it false falls back to hardcoded 72dp geometry.
                        autoWidth = true,
                        isTopMode = true,
                        contentGap = 8.dp,
                    ) {
                        runtime.tabBar.items.forEachIndexed { index, label ->
                            FloatingBottomBarItem(
                                onClick = { runtime.notifyTabBarTap(index) },
                                tabIndex = index,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0),
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            PageBackdrop(screenBackdrop)

            val topPadding = paddingValues.calculateTopPadding()
            val bottomPadding = paddingValues.calculateBottomPadding()
            val layout = runtime.layout
            val containerModifier = Modifier
                .fillMaxSize()
                .padding(
                    // GlassTopAppBar's progressive band overhangs by 10.dp.
                    top = topPadding + 12.dp + layout.contentInsetTop,
                    bottom = bottomPadding + layout.contentInsetBottom,
                    start = layout.contentInsetStart,
                    end = layout.contentInsetEnd,
                )
                .then(
                    if (layout.backgroundColor != null) {
                        Modifier.background(layout.backgroundColor)
                    } else {
                        Modifier
                    }
                )
                // Do not clip the WebView container: Compose's clip creates an
                // offscreen render node that can drop nested composited layers
                // inside WebView fixed overlays (dialog scrim paints, panel vanishes).
                .then(
                    if (layout.maxWidth != null) Modifier.widthIn(max = layout.maxWidth) else Modifier
                )
                .align(if (layout.align == "center") Alignment.Center else Alignment.TopStart)

            Box(modifier = containerModifier) {
                PullToRefresh(
                    isRefreshing = runtime.isRefreshing,
                    onRefresh = { runtime.notifyPullToRefresh() },
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                // An opaque background keeps WebView on its own hardware
                                // surface: a transparent surface composited over Compose's
                                // backdrop layer could drop nested fixed-overlay panels.
                                setBackgroundColor(
                                    if (isDark) {
                                        AndroidColor.rgb(0x0A, 0x0A, 0x0A)
                                    } else {
                                        AndroidColor.rgb(0xFF, 0xFF, 0xFF)
                                    }
                                )
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.setSupportZoom(false)
                                settings.builtInZoomControls = false
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                settings.userAgentString =
                                    "${settings.userAgentString} GiftMiniProgram/1.0"
                                addJavascriptInterface(MiniProgramBridge(runtime), "GiftNative")
                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(
                                        view: WebView,
                                        request: WebResourceRequest,
                                    ): WebResourceResponse? {
                                        if (request.method != "GET") return null
                                        val url = request.url.toString()
                                        val relativePath = MiniProgramOfflineCache.relativePathOf(
                                            url, baseUrl, manifest.id,
                                        ) ?: return null
                                        val bytes = MiniProgramOfflineCache.fetchAndCache(
                                            context.applicationContext,
                                            url,
                                            baseUrl,
                                            manifest.id,
                                            relativePath,
                                        ) ?: MiniProgramOfflineCache.readFile(
                                            context.applicationContext,
                                            baseUrl,
                                            manifest.id,
                                            relativePath,
                                        ) ?: return null
                                        val mime = MiniProgramOfflineCache.mimeTypeOf(relativePath)
                                        val encoding = if (
                                            mime.startsWith("text/") ||
                                            mime == "application/javascript" ||
                                            mime == "application/json" ||
                                            mime == "image/svg+xml"
                                        ) "UTF-8" else null
                                        return WebResourceResponse(
                                            mime,
                                            encoding,
                                            ByteArrayInputStream(bytes),
                                        )
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView,
                                        request: WebResourceRequest,
                                    ): Boolean {
                                        val uri = request.url
                                        return when (uri.scheme) {
                                            "http", "https" -> {
                                                if (uri.toString().startsWith(baseUrl)) {
                                                    false
                                                } else {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                                    } catch (_: Exception) {
                                                        // No browser available; ignore external navigation.
                                                    }
                                                    true
                                                }
                                            }
                                            else -> true
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        pageLoadFailed = false
                                        runtime.applyThemeToWebView()
                                        runtime.dispatchEvent(
                                            "ready",
                                            mapOf(
                                                "id" to manifest.id,
                                                "entry" to manifest.entry,
                                                "theme" to if (runtime.isDarkTheme) "dark" else "light",
                                            ),
                                        )
                                        runtime.dispatchEvent("show", emptyMap<String, Any>())
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            pageLoadFailed = true
                                        }
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onJsAlert(
                                        view: WebView,
                                        url: String,
                                        message: String,
                                        result: JsResult,
                                    ): Boolean {
                                        AlertDialog.Builder(context)
                                            .setTitle(manifest.name)
                                            .setMessage(message)
                                            .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
                                            .setOnCancelListener { result.cancel() }
                                            .show()
                                        return true
                                    }

                                    override fun onJsConfirm(
                                        view: WebView,
                                        url: String,
                                        message: String,
                                        result: JsResult,
                                    ): Boolean {
                                        AlertDialog.Builder(context)
                                            .setTitle(manifest.name)
                                            .setMessage(message)
                                            .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
                                            .setNegativeButton(android.R.string.cancel) { _, _ -> result.cancel() }
                                            .setOnCancelListener { result.cancel() }
                                            .show()
                                        return true
                                    }
                                }
                                runtime.webView = this
                                loadUrl(entryUrl)
                            }
                        },
                    )
                }

                if (pageLoadFailed) {
                    GlassSurfaceCard(
                        backdrop = screenBackdrop,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.mini_programs_load_failed),
                            style = MiuixTheme.textStyles.body2,
                        )
                        Spacer(Modifier.height(12.dp))
                        GlassActionButton(
                            onClick = {
                                pageLoadFailed = false
                                runtime.webView?.reload()
                            },
                            backdrop = screenBackdrop,
                        ) {
                            Text(stringResource(R.string.mini_programs_retry))
                        }
                    }
                }
            }

            // Web-configured Miuix liquid-glass components rendered as a native layer.
            NativeGlassComponentLayer(
                components = runtime.glassComponents,
                backdrop = screenBackdrop,
                topInset = if (runtime.navBar.visible) 72.dp else 16.dp,
                bottomInset = if (runtime.tabBar.visible) 88.dp else 24.dp,
                onEvent = { event, data -> runtime.dispatchEvent(event, data) },
            )

            // Native loading overlay.
            runtime.loadingMessage?.let { message ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassSurfaceCard(backdrop = screenBackdrop) {
                        CircularProgressIndicator()
                        if (message.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = message,
                                style = MiuixTheme.textStyles.body2,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            // Native toast overlay.
            runtime.toast?.let { currentToast ->
                LaunchedEffect(currentToast.token) {
                    delay(currentToast.durationMs.toLong())
                    runtime.clearToast()
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 96.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    GlassSurfaceCard(
                        backdrop = screenBackdrop,
                        cornerRadius = 22.dp,
                        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = currentToast.message,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Miuix dialogs register their state in the nearest Scaffold's popup
            // host. MiniProgramActivity has no outer Scaffold, so these must stay
            // inside this Scaffold's composition and opt out of root hosting;
            // otherwise the state lands in an orphan list and nothing renders.
            var lastDialog by remember { mutableStateOf<BridgeDialogRequest?>(null) }
            val dialog = runtime.dialogRequest
            LaunchedEffect(dialog) {
                if (dialog != null) lastDialog = dialog
            }
            val shownDialog = dialog ?: lastDialog
            GlassDialog(
                title = shownDialog?.title.orEmpty(),
                summary = shownDialog?.content,
                show = dialog != null,
                backdrop = screenBackdrop,
                renderInRootScaffold = false,
                onDismissRequest = { runtime.resolveDialog(false) },
                onDismissFinished = { lastDialog = null },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (shownDialog?.showCancel != false) {
                        GlassDialogButton(
                            onClick = { runtime.resolveDialog(false) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(shownDialog?.cancelText ?: stringResource(R.string.mini_programs_cancel))
                        }
                    }
                    GlassDialogButton(
                        onClick = { runtime.resolveDialog(true) },
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(shownDialog?.confirmText ?: stringResource(R.string.mini_programs_confirm))
                    }
                }
            }

            var lastSheet by remember { mutableStateOf<BridgeActionSheetRequest?>(null) }
            val sheet = runtime.actionSheetRequest
            LaunchedEffect(sheet) {
                if (sheet != null) lastSheet = sheet
            }
            val shownSheet = sheet ?: lastSheet
            GlassDialog(
                title = shownSheet?.title ?: stringResource(R.string.mini_programs_more),
                show = sheet != null,
                backdrop = screenBackdrop,
                renderInRootScaffold = false,
                onDismissRequest = { runtime.resolveActionSheet(-1) },
                onDismissFinished = { lastSheet = null },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    shownSheet?.items?.forEachIndexed { index, item ->
                        GlassDialogButton(
                            onClick = { runtime.resolveActionSheet(index) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(item)
                        }
                    }
                    GlassDialogButton(
                        onClick = { runtime.resolveActionSheet(-1) },
                        role = GlassDialogButtonRole.Destructive,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(shownSheet?.cancelText ?: stringResource(R.string.mini_programs_cancel))
                    }
                }
            }

            // Progressive-blur Miuix glass bottom sheet exposed to mini-programs.
            var lastGlassSheet by remember { mutableStateOf<BridgeGlassSheetRequest?>(null) }
            val glassSheet = runtime.glassSheetRequest
            LaunchedEffect(glassSheet) {
                if (glassSheet != null) lastGlassSheet = glassSheet
            }
            val shownGlassSheet = glassSheet ?: lastGlassSheet
            GlassBottomSheet(
                show = glassSheet != null,
                onDismissRequest = { runtime.resolveGlassSheet(-1) },
                onDismissFinished = { lastGlassSheet = null },
                backdrop = screenBackdrop,
                progressiveBlur = true,
                renderInRootScaffold = false,
                title = shownGlassSheet?.title ?: stringResource(R.string.mini_programs_more),
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    shownGlassSheet?.items?.forEachIndexed { index, item ->
                        GlassSurfaceCard(
                            backdrop = screenBackdrop,
                            cornerRadius = 18.dp,
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            onClick = { runtime.resolveGlassSheet(index) },
                        ) {
                            Text(text = item, style = MiuixTheme.textStyles.body1)
                        }
                    }
                }
            }
        }
    }
}

/** Walks the ContextWrapper chain to find the hosting Activity. */
private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current != null) {
        if (current is Activity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}
