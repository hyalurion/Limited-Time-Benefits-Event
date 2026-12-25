package com.chronie.gift.ui.screens

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chronie.gift.ui.theme.isDarkGlassTheme
import com.chronie.gift.R
import com.chronie.gift.data.FoodItem
import com.chronie.gift.data.FoodStore
import com.chronie.gift.ui.theme.GiftIcons
import com.chronie.gift.ui.theme.GlassActionButton
import com.chronie.gift.ui.theme.GlassSurfaceCard
import com.chronie.gift.ui.theme.PageBackdrop
import com.chronie.gift.ui.theme.rememberPageBackdrop
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.flow.drop

/**
 * Second-level page for the "今天吃什么" wheel, opened from the Settings tab.
 *
 * Replaces the `_showFoodManagementDialog` bottom sheet style dialog from
 * `flutter_app/lib/pages/food_page.dart`: same two panes (add a dish / list all
 * dishes), but pushed onto the app back stack so it gets the standard top app
 * bar, back gesture and screen transitions every other sub page in the app has.
 *
 * The glass tab row is pinned in the bar's `bottomContent` so it stays reachable
 * while the large title folds away.
 */
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun FoodSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        FoodStore.ensureLoaded(context)
    }

    val scrollBehavior = MiuixScrollBehavior()
    val screenBackdrop = rememberPageBackdrop()

    var selectedTab by remember { mutableIntStateOf(0) }

    // Both dialogs stay composed until their exit animation finishes, so each one
    // is driven by two pieces of state: the dish being acted on (kept alive until
    // `onDismissFinished`) and a separate `show` flag that starts the hide
    // animation as soon as it flips to false.
    var pendingDeleteFood by remember { mutableStateOf<FoodItem?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var editingFood by remember { mutableStateOf<FoodItem?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    val editNameState = rememberTextFieldState()
    val editWeightState = rememberTextFieldState()
    val editPriceState = rememberTextFieldState()
    val budgetState = rememberTextFieldState(FoodStore.DEFAULT_BUDGET.formatInput())

    val manageTitle = stringResource(id = R.string.food_manage_title)
    val tabs = listOf(
        stringResource(id = R.string.food_add_tab),
        stringResource(id = R.string.food_list_tab)
    )

    Scaffold(
        topBar = {
            GlassTopAppBar(
                style = GlassDefaults.style(isDarkGlassTheme()),
                title = manageTitle,
                largeTitle = manageTitle,
                scrollBehavior = scrollBehavior,
                backdrop = screenBackdrop,
                navigationIcon = {
                    GlassIconButton(onClick = onBack, backdrop = screenBackdrop, style = GlassDefaults.style(isDarkGlassTheme())) {
                        Icon(
                            imageVector = GiftIcons.Back,
                            contentDescription = stringResource(id = R.string.back)
                        )
                    }
                },
                bottomContent = {
                    GlassTabRow(
                        style = GlassDefaults.style(isDarkGlassTheme()),
                        tabs = tabs,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        backdrop = screenBackdrop,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 12.dp)
                    )
                }
            )
        }
    ) { paddingValues ->
        val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 600.dp
                val horizontalPadding = if (isWide) Modifier.fillMaxWidth(0.8f) else Modifier.fillMaxWidth()

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = if (isWide) Alignment.TopCenter else Alignment.TopStart
                ) {
                    PageBackdrop(screenBackdrop)

                    if (selectedTab == 0) {
                        AddFoodPane(
                            modifier = horizontalPadding,
                            scrollBehavior = scrollBehavior,
                            backdrop = screenBackdrop,
                            budgetState = budgetState
                        )
                    } else {
                        FoodListPane(
                            modifier = horizontalPadding,
                            scrollBehavior = scrollBehavior,
                            backdrop = screenBackdrop,
                            onDelete = {
                                pendingDeleteFood = it
                                showDeleteDialog = true
                            },
                            onEdit = { food ->
                                editingFood = food
                                editNameState.setTextAndPlaceCursorAtEnd(food.name)
                                editWeightState.setTextAndPlaceCursorAtEnd(food.weight.formatInput())
                                // The seeded menu ships with prices, so most dishes
                                // open with one filled in. Dishes added before
                                // pricing existed have none, and guessing one
                                // would present a made-up number as if it were
                                // the user's own.
                                editPriceState.setTextAndPlaceCursorAtEnd(food.price?.formatInput() ?: "")
                                showEditDialog = true
                            }
                        )
                    }
                }
            }

            // Second confirmation before a dish is removed.
            GlassDialog(
                title = stringResource(id = R.string.food_delete_confirm_title),
                summary = stringResource(id = R.string.food_delete_confirm_summary)
                    .format(pendingDeleteFood?.name ?: ""),
                show = showDeleteDialog,
                backdrop = screenBackdrop,
                onDismissRequest = { showDeleteDialog = false },
                onDismissFinished = { pendingDeleteFood = null }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassDialogButton(
                        onClick = { showDeleteDialog = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(id = R.string.food_cancel),
                            style = MiuixTheme.textStyles.button
                        )
                    }
                    GlassDialogButton(
                        onClick = {
                            // Snapshot the id: the row is already gone from
                            // the list by the time the exit animation ends.
                            pendingDeleteFood?.let { FoodStore.delete(context, it.id) }
                            showDeleteDialog = false
                        },
                        role = GlassDialogButtonRole.Destructive,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(id = R.string.food_delete),
                            style = MiuixTheme.textStyles.button
                        )
                    }
                }
            }

            // Edit an existing dish: rename it, retype the weight, or let a price
            // work the weight out.
            GlassDialog(
                title = stringResource(id = R.string.food_edit_title),
                show = showEditDialog,
                backdrop = screenBackdrop,
                onDismissRequest = { showEditDialog = false },
                onDismissFinished = { editingFood = null }
            ) {
                editingFood?.let { dish ->
                    val emptyNameError = stringResource(id = R.string.food_name_empty)
                    val badWeightError = stringResource(id = R.string.food_weight_invalid)
                    val savedTemplate = stringResource(id = R.string.food_saved)

                    // Keep the computed weight in sync when price or budget changes.
                    RecomputeWeightOnPriceChange(
                        price = editPriceState,
                        budget = budgetState,
                        target = editWeightState,
                    )

                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        GlassTextField(
                            state = editNameState,
                            modifier = Modifier.fillMaxWidth(),
                            label = stringResource(id = R.string.food_name_label),
                            lineLimits = TextFieldLineLimits.SingleLine
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GlassTextField(
                                state = editPriceState,
                                modifier = Modifier.weight(1f),
                                label = stringResource(id = R.string.food_price_label),
                                lineLimits = TextFieldLineLimits.SingleLine,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            GlassTextField(
                                state = budgetState,
                                modifier = Modifier.weight(1f),
                                label = stringResource(id = R.string.food_budget_label),
                                lineLimits = TextFieldLineLimits.SingleLine,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                        }

                        Text(
                            text = stringResource(id = R.string.food_price_helper)
                                .format(FoodStore.MAX_WEIGHT.formatInput()),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        GlassTextField(
                            state = editWeightState,
                            modifier = Modifier.fillMaxWidth(),
                            label = stringResource(id = R.string.food_weight_label),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlassDialogButton(
                                onClick = { showEditDialog = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.food_cancel),
                                    style = MiuixTheme.textStyles.button
                                )
                            }
                            GlassDialogButton(
                                onClick = {
                                    val trimmed = editNameState.text.toString().trim()
                                    if (trimmed.isEmpty()) {
                                        Toast.makeText(context, emptyNameError, Toast.LENGTH_SHORT).show()
                                        return@GlassDialogButton
                                    }
                                    val parsed = editWeightState.text.toString().trim().toDoubleOrNull()
                                    if (parsed == null || parsed <= 0.0) {
                                        Toast.makeText(context, badWeightError, Toast.LENGTH_SHORT).show()
                                        return@GlassDialogButton
                                    }
                                    // A blank (or unparsable) price box means
                                    // "this dish has no price", not "keep the old one".
                                    val newPrice = editPriceState.text.toString().trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                                    FoodStore.update(context, dish.id, trimmed, parsed, newPrice)
                                    Toast.makeText(context, savedTemplate.format(trimmed), Toast.LENGTH_SHORT).show()
                                    showEditDialog = false
                                },
                                role = GlassDialogButtonRole.Primary,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.food_save),
                                    style = MiuixTheme.textStyles.button
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pane 1: type a dish name, then either let a price work the weight out or
 * type the weight by hand.
 */
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
private fun AddFoodPane(
    modifier: Modifier = Modifier,
    scrollBehavior: ScrollBehavior? = null,
    backdrop: Backdrop?,
    budgetState: TextFieldState
) {
    val context = LocalContext.current

    val nameState = rememberTextFieldState()
    val weightState = rememberTextFieldState("1.0")
    val priceState = rememberTextFieldState()

    val nameEmptyError = stringResource(id = R.string.food_name_empty)
    val addedTemplate = stringResource(id = R.string.food_added)

    RecomputeWeightOnPriceChange(
        price = priceState,
        budget = budgetState,
        target = weightState,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .nestedScrollIf(scrollBehavior)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        SmallTitle(text = stringResource(id = R.string.food_add_title))

        Spacer(modifier = Modifier.height(12.dp))

        GlassTextField(
            state = nameState,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(id = R.string.food_name_label),
            lineLimits = TextFieldLineLimits.SingleLine
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassTextField(
                state = priceState,
                modifier = Modifier.weight(1f),
                label = stringResource(id = R.string.food_price_label),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            GlassTextField(
                state = budgetState,
                modifier = Modifier.weight(1f),
                label = stringResource(id = R.string.food_budget_label),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }

        Text(
            text = stringResource(id = R.string.food_price_helper)
                .format(FoodStore.MAX_WEIGHT.formatInput()),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        GlassTextField(
            state = weightState,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(id = R.string.food_weight_label),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        Text(
            text = stringResource(id = R.string.food_weight_helper),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        GlassActionButton(
            onClick = {
                val trimmed = nameState.text.toString().trim()
                if (trimmed.isEmpty()) {
                    Toast.makeText(context, nameEmptyError, Toast.LENGTH_SHORT).show()
                    return@GlassActionButton
                }
                val parsed = weightState.text.toString().trim().toDoubleOrNull()
                val finalWeight = if (parsed == null || parsed <= 0.0) 1.0 else parsed
                val newPrice = priceState.text.toString().trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                FoodStore.add(context, trimmed, finalWeight, newPrice)
                Toast.makeText(context, String.format(addedTemplate, trimmed), Toast.LENGTH_SHORT).show()
                nameState.setTextAndPlaceCursorAtEnd("")
                weightState.setTextAndPlaceCursorAtEnd("1.0")
                priceState.setTextAndPlaceCursorAtEnd("")
            },
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(id = R.string.food_add),
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Pane 2: every dish currently on the wheel, with its weight and edit/delete actions. */
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
private fun FoodListPane(
    modifier: Modifier = Modifier,
    scrollBehavior: ScrollBehavior? = null,
    backdrop: Backdrop?,
    onDelete: (FoodItem) -> Unit = {},
    onEdit: (FoodItem) -> Unit = {}
) {
    val context = LocalContext.current
    val foods = FoodStore.items
    val restoredToast = stringResource(id = R.string.food_restore_done)
    val weightTemplate = stringResource(id = R.string.food_weight_format)
    val weightPriceTemplate = stringResource(id = R.string.food_weight_price_format)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .nestedScrollIf(scrollBehavior),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
    ) {
        if (foods.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.food_empty_list),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                    )
                }
            }
        } else {
            item {
                SmallTitle(text = stringResource(id = R.string.food_list_tab))
                Spacer(modifier = Modifier.height(8.dp))
            }

            items(foods, key = { it.id }) { food ->
                GlassSurfaceCard(
                    backdrop = backdrop,
                    modifier = Modifier.padding(bottom = 8.dp),
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = food.name, style = MiuixTheme.textStyles.body1)
                            Text(
                                text = if (food.price != null) {
                                    weightPriceTemplate.format(
                                        formatWeight(food.weight),
                                        formatWeight(food.price)
                                    )
                                } else {
                                    String.format(weightTemplate, formatWeight(food.weight))
                                },
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                            )
                        }
                        Row {
                            GlassIconButton(
                                style = GlassDefaults.style(isDarkGlassTheme()),
                                onClick = { onEdit(food) },
                                backdrop = backdrop,
                                surfaceAlpha = 0.7f
                            ) {
                                Icon(
                                    imageVector = GiftIcons.Edit,
                                    contentDescription = stringResource(id = R.string.food_edit),
                                    tint = MiuixTheme.colorScheme.onSurfaceContainerVariant
                                )
                            }
                            GlassIconButton(
                                style = GlassDefaults.style(isDarkGlassTheme()),
                                onClick = { onDelete(food) },
                                backdrop = backdrop,
                                surfaceAlpha = 0.7f
                            ) {
                                Icon(
                                    imageVector = GiftIcons.Delete,
                                    contentDescription = stringResource(id = R.string.food_delete),
                                    tint = MiuixTheme.colorScheme.onSurfaceContainerVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                GlassActionButton(
                    onClick = {
                        FoodStore.restoreDefaults(context)
                        Toast.makeText(context, restoredToast, Toast.LENGTH_SHORT).show()
                    },
                    backdrop = backdrop,
                    cornerRadius = 20.dp,
                    insideMargin = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.food_restore_default),
                        style = MiuixTheme.textStyles.body2
                    )
                }
            }
        }
    }
}

/** Applies [behavior]'s nested scroll connection, or does nothing when there is none. */
private fun Modifier.nestedScrollIf(behavior: ScrollBehavior?): Modifier =
    if (behavior == null) this else this.nestedScroll(behavior.nestedScrollConnection)

/** Trims a weight to at most two decimals so "1.0" does not render as "1.000000". */
private fun formatWeight(value: Double): String {
    val rounded = kotlin.math.round(value * 100.0) / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}

/** Same trimming as [formatWeight], used for text that has to parse back into a double. */
private fun Double.formatInput(): String = formatWeight(this)

/** Replaces [TextFieldState] content only when it differs from [value]. */
private fun TextFieldState.setTextIfChanged(value: String) {
    if (text.toString() != value) setTextAndPlaceCursorAtEnd(value)
}

/**
 * Derives the weight field from price and budget after user edits.
 *
 * The first emission is skipped so pre-filling the fields when opening the edit
 * dialog does not overwrite the dish's saved weight with a value computed from
 * a possibly different budget.
 */
@Composable
private fun RecomputeWeightOnPriceChange(
    price: TextFieldState,
    budget: TextFieldState,
    target: TextFieldState,
) {
    LaunchedEffect(price, budget, target) {
        snapshotFlow { price.text.toString() to budget.text.toString() }
            .drop(1)
            .collect { (priceText, budgetText) ->
                val p = priceText.trim().toDoubleOrNull() ?: return@collect
                val b = budgetText.trim().toDoubleOrNull() ?: return@collect
                FoodStore.weightFromPrice(p, b)?.let {
                    target.setTextIfChanged(it.formatInput())
                }
            }
    }
}
