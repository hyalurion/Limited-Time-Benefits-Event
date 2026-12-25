package com.chronie.gift.ui.miniprogram

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chronie.gift.ui.theme.GiftIcons
import com.chronie.gift.ui.theme.GlassActionButton
import com.chronie.gift.ui.theme.GlassSurfaceCard
import com.chronie.gift.ui.theme.glassSurface
import com.chronie.gift.ui.theme.isDarkGlassTheme
import kotlinx.coroutines.flow.drop
import org.json.JSONArray
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Declarative native layer of Miuix liquid-glass components configured by Web.
 *
 * Components are grouped by their `dock` ("top", "center", "bottom") and are
 * composed outside the recorded backdrop layer so every surface samples the
 * real WebView/ambient scene. The layer itself does not consume pointer input,
 * so uncovered areas keep scrolling the WebView underneath.
 */
@Composable
fun NativeGlassComponentLayer(
    components: List<NativeGlassComponent>,
    backdrop: Backdrop?,
    topInset: Dp,
    bottomInset: Dp,
    onEvent: (String, JSONObject) -> Unit,
) {
    if (components.isEmpty()) return
    val groups = remember(components) {
        mapOf(
            "top" to components.filter { it.dock == "top" },
            "center" to components.filter { it.dock == "center" },
            "bottom" to components.filter { it.dock !in listOf("top", "center") },
        )
    }

    DockColumn(
        items = groups.getValue("top"),
        backdrop = backdrop,
        alignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .padding(top = topInset, start = 16.dp, end = 16.dp, bottom = 16.dp),
        onEvent = onEvent,
    )
    DockColumn(
        items = groups.getValue("center"),
        backdrop = backdrop,
        alignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        onEvent = onEvent,
    )
    DockColumn(
        items = groups.getValue("bottom"),
        backdrop = backdrop,
        alignment = Alignment.BottomCenter,
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, bottom = bottomInset),
        onEvent = onEvent,
    )
}

@Composable
private fun DockColumn(
    items: List<NativeGlassComponent>,
    backdrop: Backdrop?,
    alignment: Alignment,
    modifier: Modifier,
    onEvent: (String, JSONObject) -> Unit,
) {
    if (items.isEmpty()) return
    Box(modifier = modifier, contentAlignment = alignment) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items.forEach { component ->
                NativeGlassItem(component, backdrop, onEvent)
            }
        }
    }
}

@Composable
private fun NativeGlassItem(
    component: NativeGlassComponent,
    backdrop: Backdrop?,
    onEvent: (String, JSONObject) -> Unit,
) {
    val props = component.props
    fun emit(event: String, extra: Map<String, Any> = emptyMap()) {
        val data = JSONObject().put("id", component.id).put("type", component.type)
        extra.forEach { (key, value) -> data.put(key, value) }
        onEvent(event, data)
    }

    when (component.type) {
        "card" -> GlassSurfaceCard(
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = props.optDouble("cornerRadius", 20.0).dp,
        ) {
            val title = props.optString("title")
            if (title.isNotBlank()) {
                Text(text = title, style = MiuixTheme.textStyles.body1)
            }
            val content = props.optString("content")
            if (content.isNotBlank()) {
                Text(text = content, style = MiuixTheme.textStyles.body2)
            }
        }

        "text" -> GlassSurfaceCard(
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = props.optDouble("cornerRadius", 18.0).dp,
            insideMargin = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp, vertical = 12.dp
            ),
        ) {
            Text(
                text = props.optString("text"),
                style = MiuixTheme.textStyles.body2,
                textAlign = when (props.optString("align")) {
                    "center" -> TextAlign.Center
                    "end" -> TextAlign.End
                    else -> TextAlign.Start
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        "button" -> GlassActionButton(
            onClick = { emit("glassComponentTap") },
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
            enabled = props.optBoolean("enabled", true),
            cornerRadius = props.optDouble("cornerRadius", 28.0).dp,
        ) {
            Text(text = props.optString("text", component.id), style = MiuixTheme.textStyles.button)
        }

        "fab" -> Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = when (props.optString("align")) {
                "start" -> Alignment.CenterStart
                "end" -> Alignment.CenterEnd
                else -> Alignment.Center
            },
        ) {
            GlassFloatingActionButton(
                onClick = { emit("glassComponentTap") },
                backdrop = backdrop,
                style = GlassDefaults.style(isDarkGlassTheme()),
            ) {
                Icon(
                    imageVector = symbolOf(props.optString("icon", "add")),
                    contentDescription = props.optString("text", component.id),
                )
            }
        }

        "toolbar" -> {
            val actions = props.optJSONArray("actions")
            GlassFloatingToolbar(
                modifier = Modifier.wrapContentWidth(),
                backdrop = backdrop,
                style = GlassDefaults.style(isDarkGlassTheme()),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (actions == null || actions.length() == 0) {
                        Text(
                            text = props.optString("text", component.id),
                            modifier = Modifier.padding(horizontal = 12.dp),
                            style = MiuixTheme.textStyles.body2,
                        )
                    } else {
                        for (i in 0 until actions.length()) {
                            val action = actions.optJSONObject(i) ?: continue
                            val actionName = action.optString("action", i.toString())
                            GlassIconButton(
                                onClick = { emit("glassComponentTap", mapOf("action" to actionName)) },
                                backdrop = backdrop,
                                style = GlassDefaults.style(isDarkGlassTheme()),
                            ) {
                                Icon(
                                    imageVector = symbolOf(action.optString("icon", "add")),
                                    contentDescription = action.optString("text", actionName),
                                )
                            }
                        }
                    }
                }
            }
        }

        "segmented", "tabs" -> {
            val items = stringList(props, "items")
            if (items.isNotEmpty() && backdrop != null) {
                val selected = props.optInt("selectedIndex", 0).coerceIn(0, items.lastIndex)
                val onSelect: (Int) -> Unit = { index ->
                    emit("glassComponentChange", mapOf("index" to index, "text" to items[index]))
                }
                if (component.type == "segmented") {
                    GlassSegmentedTabRow(
                        tabs = items,
                        selectedIndex = selected,
                        onSelect = onSelect,
                        backdrop = backdrop,
                    )
                } else {
                    GlassTabRow(
                        tabs = items,
                        selectedIndex = selected,
                        onSelect = onSelect,
                        backdrop = backdrop,
                    )
                }
            }
        }

        "chips" -> {
            val items = stringList(props, "items")
            if (items.isNotEmpty()) {
                val selected = props.optInt("selectedIndex", -1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items.forEachIndexed { index, label ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .glassSurface(backdrop, cornerRadius = 20.dp)
                                .then(
                                    if (index == selected) {
                                        Modifier.background(MiuixTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    } else Modifier
                                )
                                .clickable(role = Role.Button) {
                                    emit(
                                        "glassComponentChange",
                                        mapOf("index" to index, "text" to label),
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                color = if (index == selected) MiuixTheme.colorScheme.primary
                                else MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        "switch" -> GlassSurfaceCard(
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            insideMargin = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp, vertical = 10.dp
            ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = props.optString("text", component.id), style = MiuixTheme.textStyles.body1)
                Switch(
                    checked = props.optBoolean("checked", false),
                    onCheckedChange = { checked ->
                        emit("glassComponentChange", mapOf("checked" to checked))
                    },
                )
            }
        }

        "slider" -> GlassSurfaceCard(
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            insideMargin = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp, vertical = 12.dp
            ),
        ) {
            val label = props.optString("text")
            if (label.isNotBlank()) {
                Text(text = label, style = MiuixTheme.textStyles.body2)
            }
            val min = props.optDouble("min", 0.0).toFloat()
            val max = props.optDouble("max", 100.0).toFloat().coerceAtLeast(min + 1f)
            val value = props.optDouble("value", min.toDouble()).toFloat().coerceIn(min, max)
            val steps = props.optInt("steps", 0).coerceAtLeast(0)
            Slider(
                value = value,
                onValueChange = { newValue ->
                    emit("glassComponentChange", mapOf("value" to newValue.toDouble()))
                },
                valueRange = min..max,
                steps = steps,
            )
        }

        "search" -> GlassSurfaceCard(
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            insideMargin = androidx.compose.foundation.layout.PaddingValues(12.dp),
        ) {
            val state = rememberTextFieldState(props.optString("value"))
            LaunchedEffect(state) {
                snapshotFlow { state.text.toString() }
                    .drop(1)
                    .collect { text ->
                        emit("glassComponentInput", mapOf("text" to text))
                    }
            }
            GlassTextField(
                state = state,
                label = props.optString("label", "Search"),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        "progress" -> GlassSurfaceCard(
            backdrop = backdrop,
            modifier = Modifier.wrapContentWidth(),
            cornerRadius = 20.dp,
            insideMargin = androidx.compose.foundation.layout.PaddingValues(16.dp),
        ) {
            CircularProgressIndicator()
        }
    }
}

private fun stringList(props: JSONObject, key: String): List<String> {
    val array: JSONArray = props.optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).map { array.optString(it) }
}

private fun symbolOf(name: String): ImageVector = when (name.lowercase()) {
    "home" -> GiftIcons.Home
    "answers", "file" -> GiftIcons.Answers
    "grid", "apps" -> GiftIcons.MiniPrograms
    "settings" -> GiftIcons.Settings
    "search" -> GiftIcons.Search
    "star", "favorite" -> GiftIcons.Star
    "share" -> GiftIcons.Share
    "check", "ok", "done" -> GiftIcons.Ok
    "back" -> GiftIcons.Back
    "close" -> GiftIcons.Close
    "delete", "trash" -> GiftIcons.Delete
    "edit" -> GiftIcons.Edit
    "refresh" -> GiftIcons.Refresh
    "list", "menu" -> GiftIcons.ListView
    "music" -> GiftIcons.Music
    "pause" -> GiftIcons.Pause
    "play" -> GiftIcons.Play
    "link" -> GiftIcons.Link
    "help" -> GiftIcons.Help
    else -> MiuixIcons.Symbol.Add.toImageVector()
}
