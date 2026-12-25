package com.chronie.gift.ui.theme

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Background
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.MindMap
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchDevice
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.icon.symbol.Update
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * Cached ImageVector adapters for the miuix-icons-symbol variable icon library.
 *
 * Miuix 0.9.5-rc06 removed the legacy miuix-icons module; all application icons now come
 * from MiuixIcons.Symbol and are materialized once here for ImageVector-based slots.
 */
object GiftIcons {
    val Home: ImageVector by lazy { MiuixIcons.Symbol.SearchDevice.toImageVector() }
    val Answers: ImageVector by lazy { MiuixIcons.Symbol.File.toImageVector() }
    val MiniPrograms: ImageVector by lazy { MiuixIcons.Symbol.GridView.toImageVector() }
    val Settings: ImageVector by lazy { MiuixIcons.Symbol.Settings.toImageVector() }
    val Search: ImageVector by lazy { MiuixIcons.Symbol.Search.toImageVector() }
    val Star: ImageVector by lazy { MiuixIcons.Symbol.Starred.toImageVector() }
    val StarFilled: ImageVector by lazy { MiuixIcons.Symbol.FavoritesFill.toImageVector() }
    val Share: ImageVector by lazy { MiuixIcons.Symbol.Share.toImageVector() }
    val Help: ImageVector by lazy { MiuixIcons.Symbol.Help.toImageVector() }
    val Error: ImageVector by lazy { MiuixIcons.Symbol.Error1.toImageVector() }
    val MindMap: ImageVector by lazy { MiuixIcons.Symbol.MindMap.toImageVector() }
    val Refresh: ImageVector by lazy { MiuixIcons.Symbol.Refresh.toImageVector() }
    val Ok: ImageVector by lazy { MiuixIcons.Symbol.Ok.toImageVector() }
    val Back: ImageVector by lazy { MiuixIcons.Symbol.Back.toImageVector() }
    val Close: ImageVector by lazy { MiuixIcons.Symbol.Close1.toImageVector() }
    val Delete: ImageVector by lazy { MiuixIcons.Symbol.Delete.toImageVector() }
    val Edit: ImageVector by lazy { MiuixIcons.Symbol.Edit.toImageVector() }
    val ChevronForward: ImageVector by lazy { MiuixIcons.Symbol.ChevronForward.toImageVector() }
    val Background: ImageVector by lazy { MiuixIcons.Symbol.Background.toImageVector() }
    val ListView: ImageVector by lazy { MiuixIcons.Symbol.ListView.toImageVector() }
    val Update: ImageVector by lazy { MiuixIcons.Symbol.Update.toImageVector() }
    val SelectAll: ImageVector by lazy { MiuixIcons.Symbol.SelectAll.toImageVector() }
    val Translate: ImageVector by lazy { MiuixIcons.Symbol.Translate.toImageVector() }
    val Link: ImageVector by lazy { MiuixIcons.Symbol.Link.toImageVector() }
    val Music: ImageVector by lazy { MiuixIcons.Symbol.Music1.toImageVector() }
    val Pause: ImageVector by lazy { MiuixIcons.Symbol.Pause.toImageVector() }
    val Play: ImageVector by lazy { MiuixIcons.Symbol.Play.toImageVector() }
}
