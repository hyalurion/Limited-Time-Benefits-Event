package com.chronie.gift.ui.screens

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chronie.gift.ui.theme.isDarkGlassTheme
import com.chronie.gift.R
import com.chronie.gift.data.LicensesData
import com.chronie.gift.ui.theme.GiftIcons
import com.chronie.gift.ui.theme.GlassSurfaceCard
import com.chronie.gift.ui.theme.PageBackdrop
import com.chronie.gift.ui.theme.rememberPageBackdrop
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
private fun LicenseListHeader() {
    Column {
        Spacer(modifier = Modifier.height(8.dp))
        SmallTitle(text = stringResource(id = R.string.licenses_subtitle))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(id = R.string.licenses_description),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        SmallTitle(text = stringResource(id = R.string.licenses_list_title))
    }
}

@Composable
private fun LicenseCard(
    name: String,
    version: String,
    license: String,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassSurfaceCard(
        backdrop = backdrop,
        modifier = modifier,
        onClick = onClick,
    ) {
        Text(
            text = name,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${stringResource(id = R.string.license_version)}: $version",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${stringResource(id = R.string.license_type)}: $license",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.primary
        )
    }
}

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun LicensesScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scrollBehavior = MiuixScrollBehavior()
    val screenBackdrop = rememberPageBackdrop()
    var selectedLicense by remember { mutableStateOf<com.chronie.gift.data.LicenseInfo?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                style = GlassDefaults.style(isDarkGlassTheme()),
                title = stringResource(id = R.string.licenses_title),
                scrollBehavior = scrollBehavior,
                backdrop = screenBackdrop,
                navigationIcon = {
                    GlassIconButton(onClick = onBack, backdrop = screenBackdrop, style = GlassDefaults.style(isDarkGlassTheme())) {
                        Icon(
                            imageVector = GiftIcons.Back,
                            contentDescription = "Back",
                            tint = MiuixTheme.colorScheme.onBackground
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Box(modifier = Modifier.fillMaxSize()) {
                PageBackdrop(screenBackdrop)

                // On large screens the open-source list is capped to 80% width and centered, and the
                // license cards flow in a responsive grid (multiple per row) instead of one column.
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = if (isWideScreen) Alignment.TopCenter else Alignment.TopStart
                ) {
                    if (isWideScreen) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.Start),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(
                                top = paddingValues.calculateTopPadding(),
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 16.dp
                            )
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LicenseListHeader()
                            }
                            items(LicensesData.licenses) { license ->
                                LicenseCard(
                                    name = license.name,
                                    version = license.version,
                                    license = license.license,
                                    backdrop = screenBackdrop,
                                ) {
                                    selectedLicense = license
                                    showDialog = true
                                }
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Spacer(modifier = Modifier.height(32.dp))
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = paddingValues.calculateTopPadding(),
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 16.dp
                            )
                        ) {
                            item { LicenseListHeader() }
                            items(LicensesData.licenses) { license ->
                                LicenseCard(
                                    name = license.name,
                                    version = license.version,
                                    license = license.license,
                                    backdrop = screenBackdrop,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                ) {
                                    selectedLicense = license
                                    showDialog = true
                                }
                            }
                            item { Spacer(modifier = Modifier.height(32.dp)) }
                        }
                    }
                }
            }

            // Kept composed across the hide animation so the glass dialog can finish its exit.
            GlassDialog(
                show = showDialog,
                onDismissRequest = { showDialog = false },
                onDismissFinished = { selectedLicense = null },
                backdrop = screenBackdrop,
                title = selectedLicense?.name ?: "",
            ) {
                selectedLicense?.let { license ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(400.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = license.version,
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        Text(
                            text = license.license,
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.primary
                        )
                        Text(
                            text = license.licenseText,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                        )
                        GlassDialogButton(
                            onClick = {
                                try {
                                    uriHandler.openUri(license.url)
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.open_link_failed),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "View Source",
                                style = MiuixTheme.textStyles.button
                            )
                        }
                    }
                }
            }
        }
    }
}
