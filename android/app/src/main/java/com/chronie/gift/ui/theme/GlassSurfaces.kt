package com.chronie.gift.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Whether the active Miuix theme is dark. Mirrors the library's own luminance check so
 * glass styles, strokes and ambient underlays stay in sync with the rendered colors.
 */
@Composable
fun isDarkGlassTheme(): Boolean {
    val mode = MiuixTheme.colorSchemeMode
    return when (mode) {
        ColorSchemeMode.Dark, ColorSchemeMode.MonetDark -> true
        ColorSchemeMode.Light, ColorSchemeMode.MonetLight -> false
        else -> MiuixTheme.colorScheme.background.luminance() < 0.5f
    }
}

/**
 * Creates the recorded scene backdrop for a page.
 *
 * A subtle ambient wash is painted into the capture layer so glass refraction, blur and
 * edge highlights have real color variation to sample instead of a flat surface.
 */
@Composable
fun rememberPageBackdrop(): LayerBackdrop {
    val surface = MiuixTheme.colorScheme.surface
    val primary = MiuixTheme.colorScheme.primary
    val secondary = MiuixTheme.colorScheme.secondaryContainer
    val tertiary = MiuixTheme.colorScheme.tertiaryContainer
    val isDark = isDarkGlassTheme()
    val primaryAlpha = if (isDark) 0.16f else 0.20f
    val secondaryAlpha = if (isDark) 0.18f else 0.34f
    val tertiaryAlpha = if (isDark) 0.12f else 0.24f
    return rememberLayerBackdrop(
        backgroundColor = surface,
        onDrawUnderlay = {
            val radius = maxOf(size.width, size.height) * 0.72f
            listOf(
                Triple(Offset(size.width * 0.12f, size.height * 0.08f), primary, primaryAlpha),
                Triple(Offset(size.width * 0.92f, size.height * 0.72f), secondary, secondaryAlpha),
                Triple(Offset(size.width * 0.35f, size.height * 0.98f), tertiary, tertiaryAlpha),
            ).forEach { (center, color, alpha) ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    center = center,
                    radius = radius,
                )
            }
        },
    )
}

/** The recorded background layer. Glass surfaces must be composed outside this box. */
@Composable
fun PageBackdrop(backdrop: LayerBackdrop, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().layerBackdrop(backdrop))
}

/**
 * Real backdrop-sampled liquid glass surface with continuous squircle corners, bloom rim and
 * drop shadow. Falls back to an opaque themed card when runtime shaders are unavailable.
 */
@Composable
fun Modifier.glassSurface(
    backdrop: Backdrop?,
    cornerRadius: Dp = 20.dp,
): Modifier {
    val isDark = isDarkGlassTheme()
    val shape = remember(cornerRadius) { GlassShape(cornerRadius) }
    val style = GlassDefaults.style(isDark)
    val stroke = GlassEdgeStrokes.forTheme(isDark)
    val shadow = remember(isDark) {
        GlassShadows.Regular.copy(
            color = Color.Black.copy(alpha = if (isDark) 0.24f else 0.05f),
        )
    }
    val containerColor = MiuixTheme.colorScheme.surfaceContainer
    val fallback = remember(cornerRadius, containerColor) {
        Modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
    }
    return this.glassPanel(
        backdrop = backdrop,
        shape = shape,
        style = style,
        stroke = stroke,
        shadow = shadow,
        fallback = fallback,
    )
}

/** Height of the floating bottom navigation bar (kept in sync with [com.chronie.gift.ui.components.FloatingBottomBar]). */
val FloatingNavBarHeight = 64.dp

/** Breathing gap between the floating bar and the bottom-most control or scroll item. */
private val FloatingNavBarClearanceGap = 12.dp

/**
 * Keeps a bottom-most control clear of the floating nav bar without shrinking the
 * page's content area. The page background and content still extend behind the
 * translucent bar, so the liquid glass samples real content instead of a blank strip.
 */
fun Modifier.floatingNavBarControlPadding(isWideScreen: Boolean): Modifier =
    this.then(
        if (isWideScreen) {
            Modifier
        } else {
            Modifier
                .navigationBarsPadding()
                .padding(bottom = FloatingNavBarHeight + FloatingNavBarClearanceGap)
        }
    )

/**
 * Extra bottom padding for scrollable content under the floating nav bar.
 * Applied inside the scroll container so items flow behind the glass bar while the
 * last item can still be scrolled clear of it.
 */
@Composable
fun floatingNavBarScrollBottomPadding(isWideScreen: Boolean): Dp {
    if (isWideScreen) return 0.dp
    val navBarBottom = WindowInsets.navigationBars
        .asPaddingValues(LocalDensity.current)
        .calculateBottomPadding()
    return FloatingNavBarHeight + FloatingNavBarClearanceGap + navBarBottom
}

/** Backdrop-sampled glass card, used in place of ordinary [top.yukonga.miuix.kmp.basic.Card]. */
@Composable
fun GlassSurfaceCard(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    insideMargin: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .glassPress(interactionSource, enabled = onClick != null)
            .glassSurface(backdrop, cornerRadius)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(insideMargin),
        content = content,
    )
}

/** Backdrop-sampled glass action button with press-scale feedback. */
@Composable
fun GlassActionButton(
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    insideMargin: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .glassPress(interactionSource, enabled = enabled)
            .glassSurface(backdrop, cornerRadius)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(insideMargin),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
