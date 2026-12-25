package com.chronie.gift.ui.screens

import android.annotation.SuppressLint
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.res.stringResource
import com.chronie.gift.ui.theme.isDarkGlassTheme
import com.chronie.gift.ui.markdown.MarkdownRenderer
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.android.*
import io.ktor.client.request.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.*
import com.chronie.gift.R
import com.chronie.gift.data.ServerConfig
import android.widget.Toast
import com.chronie.gift.ui.permissions.rememberLocalNetworkPermissionRequester
import com.chronie.gift.ui.LocalShellIsWide
import com.chronie.gift.ui.LocalShowFloatingNavBar
import com.chronie.gift.ui.theme.GiftIcons
import com.chronie.gift.ui.theme.GlassActionButton
import com.chronie.gift.ui.theme.GlassSurfaceCard
import com.chronie.gift.ui.theme.PageBackdrop
import com.chronie.gift.ui.theme.rememberPageBackdrop
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Serializable
data class ApiResponse<T>(
    val success: Boolean,
    val data: T,
    val message: String? = null
)

@Serializable
data class MarkdownContent(
    val filename: String,
    val content: String
)

object MarkdownApiClient {
    private const val MAX_CONTENT_LENGTH = 500000
    
    val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json()
        }
        engine {
            connectTimeout = 10000
            socketTimeout = 30000
        }
    }

    suspend fun fetchMarkdownContent(baseUrl: String, filename: String): String {
        val response = client.get("$baseUrl/api/outdate-test/markdown/$filename")
        val apiResponse = response.body<ApiResponse<MarkdownContent>>()
        if (apiResponse.success) {
            val content = apiResponse.data.content
            if (content.length > MAX_CONTENT_LENGTH) {
                return content.substring(0, MAX_CONTENT_LENGTH)
            }
            return content
        } else {
            throw Exception("API returned success=false")
        }
    }

    suspend fun fetchMarkdownFiles(baseUrl: String): List<String> {
        val response = client.get("$baseUrl/api/outdate-test/markdown")
        val apiResponse = response.body<ApiResponse<List<String>>>()
        if (apiResponse.success) {
            return apiResponse.data.take(50)
        } else {
            throw Exception("API returned success=false")
        }
    }
}

fun parseFilename(filename: String): Triple<String, String, String> {
    val match = Regex("^(\\d{2})(\\d{2})(\\d{2})\\.md$").matchEntire(filename)
    if (match != null) {
        val year = "20${match.groupValues[1]}"
        val month = match.groupValues[2]
        val activity = match.groupValues[3]
        return Triple(year, month, activity)
    }
    return Triple("", "", "")
}

@Composable
fun getMonthName(month: String): String {
    val monthNames = listOf(
        stringResource(id = R.string.month_1),
        stringResource(id = R.string.month_2),
        stringResource(id = R.string.month_3),
        stringResource(id = R.string.month_4),
        stringResource(id = R.string.month_5),
        stringResource(id = R.string.month_6),
        stringResource(id = R.string.month_7),
        stringResource(id = R.string.month_8),
        stringResource(id = R.string.month_9),
        stringResource(id = R.string.month_10),
        stringResource(id = R.string.month_11),
        stringResource(id = R.string.month_12)
    )
    
    return try {
        val monthIndex = month.toInt() - 1
        if (monthIndex in 0..11) {
            monthNames[monthIndex]
        } else {
            month
        }
    } catch (_: Exception) {
        month
    }
}

@Composable
fun Sidebar(
    files: List<String>,
    onFileSelected: (String) -> Unit,
    selectedFile: String? = null,
    paddingValues: PaddingValues = PaddingValues(0.dp),
    backdrop: Backdrop? = null
) {
    GlassSurfaceCard(
        backdrop = backdrop,
        modifier = Modifier
            .width(250.dp)
            .fillMaxHeight()
            .padding(
                top = paddingValues.calculateTopPadding(),
                start = 12.dp,
                end = 12.dp,
                bottom = 12.dp
            ),
        cornerRadius = 16.dp,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(8.dp)
        ) {
            items(files) { file ->
                val (year, month, activity) = parseFilename(file)
                val displayText = if (year.isNotEmpty() && month.isNotEmpty()) {
                    val monthName = getMonthName(month)
                    "${stringResource(id = R.string.date_format, year, monthName)} ${if (activity.isNotEmpty()) "${stringResource(id = R.string.activity)}$activity" else ""}"
                } else {
                    file
                }

                GlassSurfaceCard(
                    backdrop = backdrop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    insideMargin = PaddingValues(0.dp),
                    onClick = { onFileSelected(file) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = displayText,
                            modifier = Modifier
                                .padding(12.dp)
                                .weight(1f),
                            style = MiuixTheme.textStyles.body2,
                            color = if (file == selectedFile) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.onSurface
                            }
                        )

                        if (file == selectedFile) {
                            Icon(
                                imageVector = GiftIcons.Ok,
                                contentDescription = "Selected",
                                tint = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private val HttpStatusLine = Regex("^\\d{3}\\b")

/** Splits a network error into the human-readable summary and the technical detail block. */
private fun splitErrorMessage(raw: String): Pair<String, String> {
    val lines = raw.lines()
        .map { it.trim().removePrefix(":").trim() }
        .filter { it.isNotEmpty() }
    if (lines.isEmpty()) return "" to ""
    val statusIndex = lines.indexOfFirst { HttpStatusLine.containsMatchIn(it) }
    return if (statusIndex >= 0) {
        lines.take(statusIndex + 1).joinToString("\n") to lines.drop(statusIndex + 1).joinToString("\n")
    } else {
        lines.first() to lines.drop(1).joinToString("\n")
    }
}

@Composable
fun ContentArea(
    content: String?,
    isLoading: Boolean,
    errorMessage: String?,
    paddingValues: PaddingValues,
    backdrop: Backdrop? = null,
    onRetry: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = paddingValues.calculateTopPadding(),
                start = paddingValues.calculateStartPadding(LocalLayoutDirection.current),
                end = paddingValues.calculateEndPadding(LocalLayoutDirection.current)
            )
    ) {
        when {
            isLoading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = stringResource(id = R.string.loading_text), style = MiuixTheme.textStyles.body2)
                }
            }
            errorMessage != null -> {
                val (summary, detail) = remember(errorMessage) { splitErrorMessage(errorMessage) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassSurfaceCard(
                        backdrop = backdrop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp),
                        cornerRadius = 22.dp,
                        insideMargin = PaddingValues(24.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MiuixTheme.colorScheme.error.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = GiftIcons.Error,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = stringResource(id = R.string.error_title),
                                style = MiuixTheme.textStyles.headline1,
                                fontWeight = FontWeight.Bold,
                                color = MiuixTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = summary,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                            lineHeight = 22.sp,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (detail.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 128.dp)
                                    .verticalScroll(rememberScrollState())
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = detail,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                                    lineHeight = 20.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        GlassActionButton(
                            onClick = onRetry,
                            backdrop = backdrop,
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = GiftIcons.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.server_status_retry),
                                    style = MiuixTheme.textStyles.body1,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            content != null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    MarkdownRenderer(
                        markdown = content,
                        modifier = Modifier.fillMaxWidth(0.9f),
                        backdrop = backdrop
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(text = stringResource(id = R.string.please_select_file), style = MiuixTheme.textStyles.body2)
                }
            }
        }
    }
}

@Composable
fun AnswerKeysScreen() {
    val screenBackdrop = rememberPageBackdrop()
    val isWideShell = LocalShellIsWide.current
    val hideInnerTopBar = isWideShell && LocalShowFloatingNavBar.current

    Scaffold(
        topBar = {
            if (!hideInnerTopBar) {
                GlassTopAppBar(
                    style = GlassDefaults.style(isDarkGlassTheme()),
                    title = stringResource(id = R.string.tab_answers),
                    expandable = false,
                    progressiveBlur = true,
                    backdrop = screenBackdrop,
                    defaultWindowInsetsPadding = !isWideShell,
                )
            }
        },
        // Keep the bottom system-bar inset out of the content safe area so markdown
        // flows behind the floating liquid-glass nav bar.
        contentWindowInsets = if (hideInnerTopBar) {
            WindowInsets(0)
        } else {
            WindowInsets.statusBars.union(WindowInsets.displayCutout)
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            PageBackdrop(screenBackdrop)
            MainContent(paddingValues = paddingValues, backdrop = screenBackdrop)
        }
    }
}

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
fun MainContent(paddingValues: PaddingValues, backdrop: Backdrop? = null) {
    val context = LocalContext.current
    val baseUrl = remember { ServerConfig.getApiBaseUrl(context) }
    val scope = rememberCoroutineScope()

    val (markdownFiles, setMarkdownFiles) = remember { mutableStateOf<List<String>>(emptyList()) }
    val (selectedFile, setSelectedFile) = remember { mutableStateOf<String?>(null) }
    val (markdownContent, setMarkdownContent) = remember { mutableStateOf<String?>(null) }
    val (isLoading, setIsLoading) = remember { mutableStateOf(false) }
    val (errorMessage, setErrorMessage) = remember { mutableStateOf<String?>(null) }

    // Android 17 LNP: gate all local-network (192.168.10.9:3002) access behind the
    // ACCESS_LOCAL_NETWORK permission. On denial we surface a clear message.
    val lnpRequester = rememberLocalNetworkPermissionRequester(
        onDenied = {
            setIsLoading(false)
            setErrorMessage(context.getString(R.string.lan_permission_denied))
        }
    )

    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val isSmallScreen = screenWidth < 600.dp

    val errorGettingFiles = stringResource(id = R.string.error_getting_files)
    val errorGettingContent = stringResource(id = R.string.error_getting_content)
    val activityString = stringResource(id = R.string.activity)

    var refreshTrigger by remember { mutableIntStateOf(0) }

    // File-picker popup state is hoisted above the layout branches so it survives recomposition.
    var showFileMenu by remember { mutableStateOf(false) }
    var fileMenuAnchorBounds by remember { mutableStateOf(Rect.Zero) }
    val fileMenuMounted = remember { mutableStateOf(false) }

    LaunchedEffect(showFileMenu) {
        if (showFileMenu) {
            fileMenuMounted.value = true
        } else if (fileMenuMounted.value) {
            // Keep the popup host alive until GlassDropdownPopup finishes its exit arc.
            delay(400)
            fileMenuMounted.value = false
        }
    }

    val refreshData = suspend {
        setIsLoading(true)
        setErrorMessage(null)
        showFileMenu = false
        try {
            val files = withContext(Dispatchers.IO) {
                MarkdownApiClient.fetchMarkdownFiles(baseUrl)
            }
            setMarkdownFiles(files)
            if (files.isNotEmpty()) {
                setSelectedFile(files.first())
            }
        } catch (e: Exception) {
            val errorMsg = "$errorGettingFiles: ${e.message ?: ""}"
            setErrorMessage(errorMsg)
        } finally {
            setIsLoading(false)
        }
    }

    LaunchedEffect(Unit, refreshTrigger) {
        lnpRequester.ensure { scope.launch { refreshData() } }
    }

    LaunchedEffect(selectedFile) {
        if (selectedFile != null) {
            lnpRequester.ensure {
                scope.launch {
                    setIsLoading(true)
                    setErrorMessage(null)
                    try {
                        val content = withContext(Dispatchers.IO) {
                            MarkdownApiClient.fetchMarkdownContent(baseUrl, selectedFile)
                        }
                        setMarkdownContent(content)
                    } catch (e: Exception) {
                        val errorMsg = "$errorGettingContent: ${e.message ?: ""}"
                        setErrorMessage(errorMsg)
                    } finally {
                        setIsLoading(false)
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            setMarkdownContent(null)
        }
    }

    PullToRefresh(
        isRefreshing = isLoading,
        onRefresh = { refreshTrigger++ }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isSmallScreen) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = paddingValues.calculateTopPadding())
                ) {
                    if (markdownFiles.isNotEmpty() && selectedFile != null) {
                        val (year, month, activity) = parseFilename(selectedFile)
                        val displayText = if (year.isNotEmpty() && month.isNotEmpty()) {
                            val monthName = getMonthName(month)
                            "${
                                stringResource(
                                    id = R.string.date_format,
                                    year,
                                    monthName
                                )
                            } ${if (activity.isNotEmpty()) "$activityString$activity" else ""}"
                        } else {
                            selectedFile
                        }

                        // Clear the top bar's progressive blur overhang so the selector never
                        // appears merged into or overlapped by the title bar.
                        Spacer(modifier = Modifier.height(12.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            GlassSurfaceCard(
                                backdrop = backdrop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { fileMenuAnchorBounds = it.boundsInWindow() },
                                insideMargin = PaddingValues(0.dp),
                                onClick = { showFileMenu = true }
                            ) {
                                Text(
                                    text = displayText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    style = MiuixTheme.textStyles.body2,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        ContentArea(
                            content = markdownContent,
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            paddingValues = PaddingValues(start = 16.dp, end = 16.dp),
                            backdrop = backdrop,
                            onRetry = { refreshTrigger++ }
                        )
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    Sidebar(
                        files = markdownFiles,
                        onFileSelected = { file -> setSelectedFile(file) },
                        selectedFile = selectedFile,
                        paddingValues = paddingValues,
                        backdrop = backdrop
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))

                            ContentArea(
                                content = markdownContent,
                                isLoading = isLoading,
                                errorMessage = errorMessage,
                                paddingValues = paddingValues,
                                backdrop = backdrop,
                                onRetry = { refreshTrigger++ }
                            )
                        }
                    }
                }
            }

            // Host the dropdown in the root Scaffold popup layer. Keeping it out of the
            // selector's Box prevents the menu from inflating the column and pushing the
            // document content off screen while the menu is open.
            if (isSmallScreen && fileMenuMounted.value && markdownFiles.isNotEmpty() && selectedFile != null) {
                val selectedIndex = markdownFiles.indexOf(selectedFile)
                MiuixPopupUtils.Companion.PopupLayout(
                    visible = fileMenuMounted,
                    enableWindowDim = false,
                    enableBackHandler = false,
                    enterTransition = EnterTransition.None,
                    exitTransition = ExitTransition.None,
                    renderInRootScaffold = true,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        GlassDropdownPopup(
                            visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(isDarkGlassTheme())),
                            show = showFileMenu,
                            onDismissRequest = { showFileMenu = false },
                            anchorBounds = fileMenuAnchorBounds,
                            backdrop = backdrop,
                        ) {
                            markdownFiles.forEachIndexed { index, file ->
                                val (itemYear, itemMonth, itemActivity) = parseFilename(file)
                                val itemDisplayText =
                                    if (itemYear.isNotEmpty() && itemMonth.isNotEmpty()) {
                                        val itemMonthName = getMonthName(itemMonth)
                                        "${
                                            stringResource(
                                                id = R.string.date_format,
                                                itemYear,
                                                itemMonthName
                                            )
                                        } ${if (itemActivity.isNotEmpty()) "$activityString$itemActivity" else ""}"
                                    } else {
                                        file
                                    }

                                GlassPopupItem(
                                    text = itemDisplayText,
                                    selected = selectedIndex == index,
                                    onClick = {
                                        setSelectedFile(markdownFiles[index])
                                        showFileMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
