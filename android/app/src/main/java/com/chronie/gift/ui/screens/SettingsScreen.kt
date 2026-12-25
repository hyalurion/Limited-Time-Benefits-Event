package com.chronie.gift.ui.screens

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chronie.gift.R
import com.chronie.gift.data.ServerConfig
import com.chronie.gift.data.ThemeManager
import com.chronie.gift.ui.LocalShellIsWide
import com.chronie.gift.ui.LocalShowFloatingNavBar
import com.chronie.gift.ui.theme.GiftIcons
import com.chronie.gift.ui.theme.GlassActionButton
import com.chronie.gift.ui.theme.GlassSurfaceCard
import com.chronie.gift.ui.theme.PageBackdrop
import com.chronie.gift.ui.theme.floatingNavBarScrollBottomPadding
import com.chronie.gift.ui.theme.isDarkGlassTheme
import com.chronie.gift.ui.theme.rememberPageBackdrop
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun SettingsScreen(
    onThemeUpdated: (String) -> Unit = {},
    onLanguageUpdated: (String?) -> Unit = {},
    currentLanguageCode: String? = null,
    onCheckUpdate: () -> Unit = {},
    isCheckingUpdate: Boolean = false,
    onNavigateToLicenses: () -> Unit = {},
    onNavigateToFoodSettings: () -> Unit = {},
    onNavigateToServerStatus: () -> Unit = {}
) {
    val context = LocalContext.current
    val themeManager = remember { ThemeManager(context) }
    val scrollBehavior = MiuixScrollBehavior()
    val screenBackdrop = rememberPageBackdrop()

    val themeOptions = listOf(
        stringResource(id = R.string.theme_auto),
        stringResource(id = R.string.theme_light),
        stringResource(id = R.string.theme_dark)
    )
    val themeCodes = listOf("auto", "light", "dark")
    val savedTheme = themeManager.getSavedTheme()
    val initialThemeIndex = themeCodes.indexOf(savedTheme).takeIf { it >= 0 } ?: 2
    var selectedThemeIndex by remember { mutableIntStateOf(initialThemeIndex) }

    val languageOptions = listOf(
        stringResource(id = R.string.language_follow_system),
        stringResource(id = R.string.language_zh_cn),
        stringResource(id = R.string.language_zh_tw),
        stringResource(id = R.string.language_en),
        stringResource(id = R.string.language_ja),
    )
    val languageCodes = listOf(null, "zh-CN", "zh-TW", "en", "ja")
    val initialLanguageIndex = if (currentLanguageCode == null) {
        0
    } else {
        languageCodes.indexOf(currentLanguageCode).takeIf { it >= 0 } ?: 0
    }
    var selectedLanguageIndex by remember { mutableIntStateOf(initialLanguageIndex) }

    val apiUrlState = rememberTextFieldState(ServerConfig.getApiBaseUrl(context))
    val monitorUrlState = rememberTextFieldState(ServerConfig.getMonitorBaseUrl(context))
    var showAddressSheet by remember { mutableStateOf(false) }

    val hideInnerTopBar = LocalShellIsWide.current && LocalShowFloatingNavBar.current

    Scaffold(
        topBar = {
            if (!hideInnerTopBar) {
                GlassTopAppBar(
                    style = GlassDefaults.style(isDarkGlassTheme()),
                    title = stringResource(id = R.string.tab_settings),
                    largeTitle = stringResource(id = R.string.tab_settings),
                    scrollBehavior = scrollBehavior,
                    backdrop = screenBackdrop,
                )
            }
        },
        // Content draws into the bottom navigation bar area behind the floating glass bar.
        contentWindowInsets = if (hideInnerTopBar) {
            WindowInsets(0)
        } else {
            WindowInsets.statusBars.union(WindowInsets.displayCutout)
        }
    ) { paddingValues ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Box(modifier = Modifier.fillMaxSize()) {
                PageBackdrop(screenBackdrop)

                // On large screens the settings content is capped to 80% width and centered so it
                // does not stretch across the whole window.
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = if (isWideScreen) Alignment.TopCenter else Alignment.TopStart
                ) {
                    Column(
                        modifier = (if (isWideScreen) Modifier.fillMaxWidth(0.8f) else Modifier.fillMaxWidth())
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = paddingValues.calculateTopPadding() + 8.dp,
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 24.dp + floatingNavBarScrollBottomPadding(isWideScreen = isWideScreen)
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmallTitle(text = stringResource(id = R.string.general_settings_title))

                        GlassSurfaceCard(
                            backdrop = screenBackdrop,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            GlassDropdownPreference(
                                title = stringResource(id = R.string.language_settings),
                                items = languageOptions,
                                selectedIndex = selectedLanguageIndex,
                                backdrop = screenBackdrop,
                                visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(isDarkGlassTheme())),
                                startAction = {
                                    Icon(
                                        imageVector = GiftIcons.Translate,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                onSelectedIndexChange = { index ->
                                    selectedLanguageIndex = index
                                    val languageCode = languageCodes[index]
                                    onLanguageUpdated(languageCode)
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.language_switched, languageOptions[index]),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                            GlassDropdownPreference(
                                title = stringResource(id = R.string.theme_settings),
                                items = themeOptions,
                                selectedIndex = selectedThemeIndex,
                                backdrop = screenBackdrop,
                                visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(isDarkGlassTheme())),
                                startAction = {
                                    Icon(
                                        imageVector = GiftIcons.Background,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                onSelectedIndexChange = { index ->
                                    selectedThemeIndex = index
                                    val themeCode = themeCodes[index]
                                    themeManager.saveTheme(themeCode)
                                    onThemeUpdated(themeCode)
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.theme_switched, themeOptions[index]),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }

                        SmallTitle(text = stringResource(id = R.string.food_settings_section))
                        SettingsEntryCard(
                            backdrop = screenBackdrop,
                            icon = GiftIcons.ListView,
                            title = stringResource(id = R.string.food_manage_title),
                            showChevron = true,
                            onClick = onNavigateToFoodSettings
                        )

                        SmallTitle(text = stringResource(id = R.string.server_status_section))
                        SettingsEntryCard(
                            backdrop = screenBackdrop,
                            icon = GiftIcons.Home,
                            title = stringResource(id = R.string.server_status_entry),
                            showChevron = true,
                            onClick = onNavigateToServerStatus
                        )

                        // Extra breathing room before the three ungrouped entries below.
                        Spacer(modifier = Modifier.height(20.dp))

                        // These three entries intentionally have no SmallTitle header.
                        SettingsEntryCard(
                            backdrop = screenBackdrop,
                            icon = GiftIcons.Link,
                            title = stringResource(id = R.string.server_address_section),
                            showChevron = true,
                            onClick = { showAddressSheet = true }
                        )

                        SettingsEntryCard(
                            backdrop = screenBackdrop,
                            icon = GiftIcons.Update,
                            title = if (isCheckingUpdate) {
                                stringResource(id = R.string.update_checking)
                            } else {
                                stringResource(id = R.string.update_check_manually)
                            },
                            accent = true,
                            onClick = onCheckUpdate
                        )

                        SettingsEntryCard(
                            backdrop = screenBackdrop,
                            icon = GiftIcons.SelectAll,
                            title = stringResource(id = R.string.open_source_licenses),
                            accent = true,
                            showChevron = true,
                            onClick = onNavigateToLicenses
                        )

                        val packageInfo = remember {
                            try {
                                context.packageManager.getPackageInfo(context.packageName, 0)
                            } catch (_: PackageManager.NameNotFoundException) {
                                null
                            }
                        }
                        val versionName = packageInfo?.versionName ?: "unknown"

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "v.$versionName",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                            )
                        }
                    }
                }
            }

            // Server Address bottom sheet.
            GlassBottomSheet(
                show = showAddressSheet,
                onDismissRequest = { showAddressSheet = false },
                backdrop = screenBackdrop,
                title = stringResource(id = R.string.server_address_section),
            ) { _ ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassTextField(
                        state = apiUrlState,
                        label = stringResource(id = R.string.server_api_address_label),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassTextField(
                        state = monitorUrlState,
                        label = stringResource(id = R.string.server_monitor_address_label),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassActionButton(
                            onClick = {
                                val normalizedApi = ServerConfig.normalize(apiUrlState.text.toString())
                                val normalizedMonitor = ServerConfig.normalize(monitorUrlState.text.toString())
                                if (normalizedApi == null || normalizedMonitor == null) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.server_address_invalid),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    ServerConfig.saveApiBaseUrl(context, normalizedApi)
                                    ServerConfig.saveMonitorBaseUrl(context, normalizedMonitor)
                                    apiUrlState.setTextAndPlaceCursorAtEnd(ServerConfig.getApiBaseUrl(context))
                                    monitorUrlState.setTextAndPlaceCursorAtEnd(ServerConfig.getMonitorBaseUrl(context))
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.server_address_saved),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            backdrop = screenBackdrop,
                            modifier = Modifier.weight(1f),
                            cornerRadius = 16.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.server_address_save),
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        GlassActionButton(
                            onClick = {
                                ServerConfig.reset(context)
                                apiUrlState.setTextAndPlaceCursorAtEnd(ServerConfig.DEFAULT_API_BASE_URL)
                                monitorUrlState.setTextAndPlaceCursorAtEnd(ServerConfig.DEFAULT_MONITOR_BASE_URL)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.server_address_saved),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            backdrop = screenBackdrop,
                            modifier = Modifier.weight(1f),
                            cornerRadius = 16.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.server_address_reset),
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

/** A single glass entry row, with an optional trailing chevron. */
@Composable
private fun SettingsEntryCard(
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
    accent: Boolean = false,
    showChevron: Boolean = false,
) {
    GlassSurfaceCard(
        backdrop = backdrop,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.body1,
                    color = if (accent) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    }
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = GiftIcons.ChevronForward,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
