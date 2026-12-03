package com.example.ui.recap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.SaleTransaction
import com.example.data.UiState
import com.example.ui.ChartBarPoint
import com.example.ui.RecapPeriod
import com.example.ui.RecapSummary
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.example.util.formatDateTimeFull
import com.example.util.formatRupiah
import com.example.util.formatTimeOnly

private enum class RecapDetailTab {
    SALES,
    EXPENSES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecapScreen(
    transactionsState: UiState<List<SaleTransaction>>,
    expensesState: UiState<List<Expense>>,
    selectedPeriod: RecapPeriod,
    recapSummary: RecapSummary,
    isBusy: Boolean,
    onSelectPeriod: (RecapPeriod) -> Unit,
    onNavigatePeriod: (Int) -> Unit,
    onResetPeriod: () -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onSaveExpense: (
        editingExpense: Expense?,
        title: String,
        category: ExpenseCategory,
        amount: Long,
        note: String,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    var activeSection by rememberSaveable { mutableStateOf(RecapDetailTab.SALES) }
    var selectedTransaction by remember { mutableStateOf<SaleTransaction?>(null) }
    var pendingDeleteTxId by remember { mutableStateOf<String?>(null) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var pendingDeleteExpenseId by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header + Daily/Monthly/Yearly Segmented Switcher
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.recap_title),
                        style = MaterialTheme.typography.headlineSmall
                    )

                    val periodOptions = listOf(
                        RecapPeriod.DAILY to stringResource(R.string.recap_daily),
                        RecapPeriod.MONTHLY to stringResource(R.string.recap_monthly),
                        RecapPeriod.YEARLY to stringResource(R.string.recap_yearly)
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        periodOptions.forEachIndexed { index, (period, label) ->
                            SegmentedButton(
                                selected = selectedPeriod == period,
                                onClick = { onSelectPeriod(period) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = periodOptions.size
                                ),
                                modifier = Modifier.testTag("recap_tab_${period.name.lowercase()}")
                            ) {
                                Text(text = label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onNavigatePeriod(-1) },
                            modifier = Modifier.testTag("recap_prev_period_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_prev_period)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = recapSummary.periodLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.testTag("recap_period_label")
                                )
                            }
                            if (!recapSummary.isCurrentPeriod) {
                                Text(
                                    text = stringResource(R.string.recap_back_to_current),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onResetPeriod)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { onNavigatePeriod(1) },
                            enabled = !recapSummary.isCurrentPeriod,
                            modifier = Modifier.testTag("recap_next_period_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_next_period)
                            )
                        }
                    }
                }
            }

            val isLoading = transactionsState is UiState.Loading && expensesState is UiState.Loading
            val errorMsg = (transactionsState as? UiState.Error)?.message
                ?: (expensesState as? UiState.Error)?.message

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                errorMsg != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errorMsg,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Hero Profit & Cashflow Summary Card
                        item {
                            RevenueHeroCard(summary = recapSummary)
                        }

                        // Clean Penjualan | Pengeluaran toggle
                        item {
                            val sectionOptions = listOf(
                                RecapDetailTab.SALES to "${stringResource(R.string.recap_section_sales)} (${recapSummary.transactionCount})",
                                RecapDetailTab.EXPENSES to "${stringResource(R.string.recap_section_expenses)} (${recapSummary.expenses.size})"
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                sectionOptions.forEachIndexed { index, (tab, label) ->
                                    SegmentedButton(
                                        selected = activeSection == tab,
                                        onClick = { activeSection = tab },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = sectionOptions.size
                                        ),
                                        modifier = Modifier.testTag("recap_section_${tab.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (activeSection == RecapDetailTab.SALES) {
                            if (recapSummary.chartBars.isNotEmpty() && recapSummary.totalRevenue > 0L) {
                                item {
                                    RevenueBarChartCard(
                                        title = if (recapSummary.period == RecapPeriod.MONTHLY) {
                                            stringResource(R.string.recap_chart_monthly_title)
                                        } else {
                                            stringResource(R.string.recap_chart_yearly_title)
                                        },
                                        bars = recapSummary.chartBars
                                    )
                                }
                            }

                            if (recapSummary.transactions.isEmpty()) {
                                item { EmptyRecapState() }
                            } else {
                                if (recapSummary.categoryBreakdowns.isNotEmpty()) {
                                    item { CategoryBreakdownCard(recapSummary = recapSummary) }
                                }
                                if (recapSummary.topItems.isNotEmpty()) {
                                    item { TopItemsCard(recapSummary = recapSummary) }
                                }
                                item {
                                    Text(
                                        text = "${stringResource(R.string.recap_history_title)} (${recapSummary.transactionCount})",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                items(recapSummary.transactions, key = { it.id }) { tx ->
                                    TransactionHistoryCard(
                                        transaction = tx,
                                        showDate = recapSummary.period != RecapPeriod.DAILY,
                                        onClick = { selectedTransaction = tx }
                                    )
                                }
                            }
                        } else {
                            if (recapSummary.expenses.isEmpty()) {
                                item { EmptyExpenseState() }
                            } else {
                                if (recapSummary.expenseBreakdowns.isNotEmpty()) {
                                    item { ExpenseBreakdownCard(recapSummary = recapSummary) }
                                }
                                item {
                                    Text(
                                        text = "${stringResource(R.string.expense_history_title)} (${recapSummary.expenses.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                items(recapSummary.expenses, key = { it.id }) { expense ->
                                    ExpenseHistoryCard(
                                        expense = expense,
                                        showDate = recapSummary.period != RecapPeriod.DAILY,
                                        onEdit = {
                                            editingExpense = expense
                                            showExpenseDialog = true
                                        },
                                        onDelete = { pendingDeleteExpenseId = expense.id }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Single quick button to record stand expenses without cluttering navigation
        ExtendedFloatingActionButton(
            onClick = {
                editingExpense = null
                showExpenseDialog = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.expense_add_fab)) },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_expense_fab")
        )
    }

    if (showExpenseDialog) {
        val dateLabel = if (selectedPeriod == RecapPeriod.DAILY) recapSummary.periodLabel else null
        ExpenseEditorDialog(
            editingExpense = editingExpense,
            targetDateLabel = dateLabel,
            isBusy = isBusy,
            onDismiss = { showExpenseDialog = false },
            onSave = { title, category, amount, note ->
                onSaveExpense(editingExpense, title, category, amount, note) {
                    showExpenseDialog = false
                    activeSection = RecapDetailTab.EXPENSES
                }
            }
        )
    }

    // Transaction Receipt Detail Sheet
    val detailTx = selectedTransaction
    if (detailTx != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedTransaction = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.recap_detail_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = formatDateTimeFull(detailTx.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${detailTx.totalQuantity} item",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                detailTx.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${item.quantity} x ${formatRupiah(item.unitPrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatRupiah(item.subtotal),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                DetailAmountRow(stringResource(R.string.kasir_total_label), formatRupiah(detailTx.totalAmount), highlight = true)
                DetailAmountRow(stringResource(R.string.pay_cash_received), formatRupiah(detailTx.paidAmount), highlight = false)
                DetailAmountRow(stringResource(R.string.pay_change_label), formatRupiah(detailTx.changeAmount), highlight = true)

                if (detailTx.note.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Catatan: ${detailTx.note}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                OutlinedButton(
                    onClick = {
                        pendingDeleteTxId = detailTx.id
                        selectedTransaction = null
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_transaction_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.recap_delete_tx),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (pendingDeleteTxId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteTxId = null },
            title = { Text(stringResource(R.string.recap_delete_confirm_title)) },
            text = { Text(stringResource(R.string.recap_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pendingDeleteTxId
                        pendingDeleteTxId = null
                        if (id != null) onDeleteTransaction(id)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.menu_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTxId = null }) {
                    Text(stringResource(R.string.menu_cancel))
                }
            }
        )
    }

    if (pendingDeleteExpenseId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteExpenseId = null },
            title = { Text(stringResource(R.string.expense_delete_confirm_title)) },
            text = { Text(stringResource(R.string.expense_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pendingDeleteExpenseId
                        pendingDeleteExpenseId = null
                        if (id != null) onDeleteExpense(id)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.menu_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteExpenseId = null }) {
                    Text(stringResource(R.string.menu_cancel))
                }
            }
        )
    }
}

@Composable
private fun RevenueHeroCard(summary: RecapSummary) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.primary
                    )
                )
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.recap_net_profit),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.86f)
                )
                Text(
                    text = formatRupiah(summary.netProfit),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    modifier = Modifier.testTag("recap_net_profit_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStatPill(
                    label = stringResource(R.string.recap_income_label),
                    value = formatRupiah(summary.totalRevenue),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("recap_total_revenue_text")
                )
                HeroStatPill(
                    label = stringResource(R.string.recap_expense_label),
                    value = formatRupiah(summary.totalExpenses),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("recap_total_expense_text")
                )
            }

            Text(
                text = "${summary.transactionCount} transaksi • ${summary.totalItemsSold} item terjual • ${summary.expenses.size} belanja",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.84f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RevenueBarChartCard(
    title: String,
    bars: List<ChartBarPoint>
) {
    val maxVal = remember(bars) { (bars.maxOfOrNull { it.value } ?: 0L).coerceAtLeast(1L) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val count = bars.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.62f).coerceIn(4f, 44f)
                val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

                bars.forEachIndexed { index, point ->
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = radius
                    )
                    if (point.value > 0L) {
                        val ratio = (point.value.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
                        val barHeight = size.height * ratio
                        drawRoundRect(
                            color = if (point.highlighted || point.value == maxVal) primaryColor else inactiveColor,
                            topLeft = Offset(left, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = radius
                        )
                    }
                }
            }

            val labelStep = if (bars.size > 14) 5 else 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                bars.forEachIndexed { idx, point ->
                    if (labelStep == 1 || idx == 0 || (idx + 1) % labelStep == 0 || idx == bars.lastIndex) {
                        Text(
                            text = point.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (point.highlighted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(recapSummary: RecapSummary) {
    val total = recapSummary.totalRevenue.coerceAtLeast(1L)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.recap_category_breakdown),
                style = MaterialTheme.typography.titleMedium
            )
            recapSummary.categoryBreakdowns.forEach { row ->
                val accent = row.category.accentColor()
                val progress = (row.revenue.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = row.category.icon(),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${row.category.displayName} (${row.quantity} item)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                        Text(
                            text = formatRupiah(row.revenue),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = accent,
                        trackColor = accent.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun TopItemsCard(recapSummary: RecapSummary) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.recap_top_items),
                style = MaterialTheme.typography.titleMedium
            )
            recapSummary.topItems.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Column {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.quantity} terjual",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = formatRupiah(item.revenue),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionHistoryCard(
    transaction: SaleTransaction,
    showDate: Boolean,
    onClick: () -> Unit
) {
    val summaryText = remember(transaction.items) {
        transaction.items.joinToString(", ") { "${it.name} x${it.quantity}" }
    }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_card_${transaction.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (showDate) {
                            "${formatDateTimeFull(transaction.createdAt)} • Bayar ${formatRupiah(transaction.paidAmount)}"
                        } else {
                            "${formatTimeOnly(transaction.createdAt)} • Kembali ${formatRupiah(transaction.changeAmount)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatRupiah(transaction.totalAmount),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun EmptyRecapState() {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_recap_empty_1796293885458),
                contentDescription = stringResource(R.string.cd_empty_recap),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = stringResource(R.string.recap_empty_title),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.recap_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DetailAmountRow(label: String, value: String, highlight: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
