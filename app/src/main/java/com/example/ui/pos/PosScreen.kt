package com.example.ui.pos

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.example.data.SaleTransaction
import com.example.data.UiState
import com.example.ui.CartSummary
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.example.util.decodeThumbnailBitmap
import com.example.util.formatCompactRupiah
import com.example.util.formatRupiah

private const val KASIR_PREFS_NAME = "kasir_prefs"
private const val KEY_GRID_COLUMNS = "grid_columns"

@Composable
fun PosScreen(
    menuState: UiState<List<MenuItem>>,
    cartQuantities: Map<String, Int>,
    cartSummary: CartSummary,
    todayRevenue: Long,
    isBusy: Boolean,
    completedTransaction: SaleTransaction?,
    onAddToCart: (MenuItem) -> Unit,
    onDecrementFromCart: (String) -> Unit,
    onClearCart: () -> Unit,
    onSubmitSale: (paidAmount: Long, note: String) -> Unit,
    onDismissCompleted: () -> Unit,
    onSeedStarterMenu: () -> Unit,
    onNavigateToMenuTab: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(KASIR_PREFS_NAME, Context.MODE_PRIVATE)
    }
    var gridColumns by remember {
        mutableIntStateOf(prefs.getInt(KEY_GRID_COLUMNS, 2).coerceIn(2, 5))
    }
    var showColumnMenu by remember { mutableStateOf(false) }

    var selectedCategory by remember { mutableStateOf<MenuCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showPaymentSheet by remember { mutableStateOf(false) }
    var isCartExpanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Stand Header with live Today's Revenue pill
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = stringResource(R.string.app_tagline),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = stringResource(R.string.kasir_today_sales),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = formatRupiah(todayRevenue),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.testTag("today_revenue_badge")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.kasir_search_hint),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pos_search_input")
                        )

                        Box {
                            Surface(
                                onClick = { showColumnMenu = true },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .height(54.dp)
                                    .widthIn(min = 56.dp)
                                    .testTag("grid_columns_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = stringResource(R.string.cd_grid_columns),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = "${gridColumns}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showColumnMenu,
                                onDismissRequest = { showColumnMenu = false }
                            ) {
                                Text(
                                    text = stringResource(R.string.kasir_grid_columns_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                listOf(2, 3, 4, 5).forEach { cols ->
                                    val isCurrent = gridColumns == cols
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "$cols Kolom",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = if (isCurrent) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        },
                                        trailingIcon = if (isCurrent) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            gridColumns = cols
                                            prefs.edit().putInt(KEY_GRID_COLUMNS, cols).apply()
                                            showColumnMenu = false
                                        },
                                        modifier = Modifier.testTag("grid_col_$cols")
                                    )
                                }
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text(stringResource(R.string.cat_all)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("filter_cat_all")
                            )
                        }
                        items(MenuCategory.entries) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    selectedCategory = if (selectedCategory == category) null else category
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = category.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(category.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = category.accentColor(),
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("filter_cat_${category.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Main content area
            when (menuState) {
                UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = menuState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is UiState.Success -> {
                    val activeMenus = remember(menuState.data) {
                        menuState.data.filter { it.available }
                    }
                    if (menuState.data.isEmpty()) {
                        EmptyStandMenuState(
                            isBusy = isBusy,
                            onLoadStarter = onSeedStarterMenu,
                            onAddOwnMenu = onNavigateToMenuTab
                        )
                    } else {
                        val filtered = remember(activeMenus, selectedCategory, searchQuery) {
                            activeMenus.filter { item ->
                                val matchesCat = selectedCategory == null || item.categoryEnum() == selectedCategory
                                val matchesSearch = searchQuery.isBlank() ||
                                    item.name.contains(searchQuery.trim(), ignoreCase = true)
                                matchesCat && matchesSearch
                            }
                        }

                        if (filtered.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.kasir_empty_filter),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val bottomSpacer = if (cartSummary.entries.isNotEmpty()) 140.dp else 20.dp
                            val gridSpacing = when (gridColumns) {
                                2 -> 12.dp
                                3 -> 10.dp
                                4 -> 7.dp
                                else -> 5.dp
                            }
                            val edgePadding = when (gridColumns) {
                                2 -> 16.dp
                                3 -> 12.dp
                                4 -> 10.dp
                                else -> 8.dp
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(gridColumns),
                                contentPadding = PaddingValues(
                                    start = edgePadding,
                                    end = edgePadding,
                                    top = 12.dp,
                                    bottom = bottomSpacer
                                ),
                                horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                                verticalArrangement = Arrangement.spacedBy(gridSpacing),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filtered, key = { it.id }) { item ->
                                    val qty = cartQuantities[item.id] ?: 0
                                    PosMenuTile(
                                        item = item,
                                        quantity = qty,
                                        gridColumns = gridColumns,
                                        onTapAdd = { onAddToCart(item) },
                                        onTapDecrement = { onDecrementFromCart(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Order & Checkout Bar ("Selesai / Bayar")
        AnimatedVisibility(
            visible = cartSummary.entries.isNotEmpty(),
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(visible = isCartExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.kasir_order_detail),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                TextButton(
                                    onClick = {
                                        isCartExpanded = false
                                        onClearCart()
                                    },
                                    modifier = Modifier.testTag("clear_cart_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.kasir_clear_cart))
                                }
                            }
                            cartSummary.entries.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.menuItem.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatRupiah(entry.subtotal),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { onDecrementFromCart(entry.menuItem.id) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Remove,
                                                contentDescription = stringResource(R.string.cd_decrease_qty),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = "${entry.quantity}",
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            onClick = { onAddToCart(entry.menuItem) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = stringResource(R.string.cd_increase_qty),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { isCartExpanded = !isCartExpanded }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                                .testTag("toggle_cart_summary_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingBag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${cartSummary.totalQuantity} item",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = if (isCartExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = formatRupiah(cartSummary.totalAmount),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("cart_total_amount_text")
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Button(
                            onClick = {
                                isCartExpanded = false
                                showPaymentSheet = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("checkout_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.kasir_checkout_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPaymentSheet || completedTransaction != null) {
        PaymentBottomSheet(
            cartSummary = cartSummary,
            isSaving = isBusy,
            completedTransaction = completedTransaction,
            onDismiss = { showPaymentSheet = false },
            onConfirmPayment = { paidAmount, note ->
                onSubmitSale(paidAmount, note)
            },
            onStartNewOrder = {
                showPaymentSheet = false
                onDismissCompleted()
            }
        )
    }
}

@Composable
private fun PosMenuTile(
    item: MenuItem,
    quantity: Int,
    gridColumns: Int,
    onTapAdd: () -> Unit,
    onTapDecrement: () -> Unit
) {
    val category = item.categoryEnum()
    val accent = category.accentColor()
    val isSelected = quantity > 0
    val thumbnailBitmap = remember(item.imageBase64) { decodeThumbnailBitmap(item.imageBase64) }

    val cardCorner = when (gridColumns) {
        2 -> 16.dp
        3 -> 14.dp
        4 -> 11.dp
        else -> 9.dp
    }

    Card(
        onClick = onTapAdd,
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("menu_tile_${item.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Square 1:1 thumbnail area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.10f),
                                accent.copy(alpha = 0.22f)
                            )
                        )
                    )
            ) {
                if (thumbnailBitmap != null) {
                    Image(
                        bitmap = thumbnailBitmap,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle top scrim so floating badges stay readable on bright photos
                    if (isSelected || gridColumns <= 3) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (gridColumns <= 3) 44.dp else 32.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.34f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                } else {
                    val iconCircleSize = when (gridColumns) {
                        2 -> 64.dp
                        3 -> 48.dp
                        4 -> 38.dp
                        else -> 30.dp
                    }
                    val iconSize = when (gridColumns) {
                        2 -> 34.dp
                        3 -> 26.dp
                        4 -> 20.dp
                        else -> 16.dp
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(iconCircleSize)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = category.icon(),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }

                // Category badge on top-start when unselected (2-3 columns only to stay uncluttered)
                if (!isSelected && gridColumns <= 3) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(if (gridColumns == 2) 8.dp else 6.dp)
                    ) {
                        Text(
                            text = category.displayName,
                            style = if (gridColumns == 2) {
                                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                            } else {
                                MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            color = accent,
                            maxLines = 1,
                            modifier = Modifier.padding(
                                horizontal = if (gridColumns == 2) 8.dp else 6.dp,
                                vertical = 2.dp
                            )
                        )
                    }
                }

                // Floating decrement button & quantity pill when item is in cart
                if (isSelected) {
                    val overlayPad = when (gridColumns) {
                        2 -> 7.dp
                        3 -> 5.dp
                        else -> 4.dp
                    }
                    val decSize = when (gridColumns) {
                        2 -> 30.dp
                        3 -> 26.dp
                        else -> 22.dp
                    }
                    val decIconSize = when (gridColumns) {
                        2 -> 17.dp
                        3 -> 15.dp
                        else -> 13.dp
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(overlayPad)
                            .size(decSize)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                            .clickable(onClick = onTapDecrement)
                            .testTag("decrement_tile_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.cd_decrease_qty),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(decIconSize)
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(999.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(overlayPad)
                    ) {
                        Text(
                            text = if (gridColumns <= 3) "${quantity}x" else "$quantity",
                            style = when (gridColumns) {
                                2 -> MaterialTheme.typography.labelLarge
                                3 -> MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                else -> MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(
                                horizontal = if (gridColumns <= 3) 8.dp else 6.dp,
                                vertical = if (gridColumns <= 3) 3.dp else 2.dp
                            )
                        )
                    }
                }
            }

            // Bottom product info area (scaled cleanly for 2, 3, 4, or 5 columns)
            val infoHorizontalPad = when (gridColumns) {
                2 -> 10.dp
                3 -> 8.dp
                4 -> 6.dp
                else -> 4.dp
            }
            val infoVerticalPad = when (gridColumns) {
                2 -> 9.dp
                3 -> 7.dp
                4 -> 6.dp
                else -> 5.dp
            }
            val nameStyle = when (gridColumns) {
                2 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                3 -> MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 16.sp
                )
                4 -> MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 13.sp
                )
                else -> MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 12.sp
                )
            }
            val priceStyle = when (gridColumns) {
                2 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                3 -> MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                4 -> MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                else -> MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            val formattedPrice = if (gridColumns <= 3) {
                formatRupiah(item.price)
            } else {
                formatCompactRupiah(item.price)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = infoHorizontalPad, vertical = infoVerticalPad),
                verticalArrangement = Arrangement.spacedBy(if (gridColumns <= 3) 3.dp else 2.dp)
            ) {
                Text(
                    text = item.name,
                    style = nameStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (gridColumns == 5) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formattedPrice,
                    style = priceStyle,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyStandMenuState(
    isBusy: Boolean,
    onLoadStarter: () -> Unit,
    onAddOwnMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.kasir_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.kasir_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onLoadStarter,
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("load_starter_menu_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.kasir_load_starter))
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onAddOwnMenu,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("go_add_own_menu_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.kasir_add_own_menu))
        }
    }
}
