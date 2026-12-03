package com.example.ui.recap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.example.util.formatRupiah

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditorDialog(
    editingExpense: Expense?,
    targetDateLabel: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, category: ExpenseCategory, amount: Long, note: String) -> Unit
) {
    var title by remember(editingExpense) { mutableStateOf(editingExpense?.title.orEmpty()) }
    var amountText by remember(editingExpense) {
        mutableStateOf(editingExpense?.amount?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var selectedCategory by remember(editingExpense) {
        mutableStateOf(editingExpense?.categoryEnum() ?: ExpenseCategory.BAHAN_SEBRING)
    }
    var note by remember(editingExpense) { mutableStateOf(editingExpense?.note.orEmpty()) }
    var titleError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }

    val quickAmounts = listOf(10_000L, 20_000L, 50_000L, 100_000L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (editingExpense == null) {
                        stringResource(R.string.expense_add_title)
                    } else {
                        stringResource(R.string.expense_edit_title)
                    }
                )
                if (editingExpense == null && !targetDateLabel.isNullOrBlank()) {
                    Text(
                        text = targetDateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        if (it.length <= 100) {
                            title = it
                            titleError = false
                        }
                    },
                    label = { Text(stringResource(R.string.expense_title_label)) },
                    placeholder = { Text(stringResource(R.string.expense_title_hint)) },
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text(stringResource(R.string.error_expense_title_required)) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_title_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        amountText = input.filter { it.isDigit() }.take(9)
                        amountError = false
                    },
                    label = { Text(stringResource(R.string.expense_amount_label)) },
                    placeholder = { Text(stringResource(R.string.expense_amount_hint)) },
                    prefix = { Text("Rp ") },
                    isError = amountError,
                    supportingText = if (amountError) {
                        { Text(stringResource(R.string.error_expense_amount_invalid)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickAmounts.forEach { nominal ->
                        SuggestionChip(
                            onClick = {
                                amountText = nominal.toString()
                                amountError = false
                            },
                            label = {
                                Text(
                                    text = formatRupiah(nominal),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.expense_category_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpenseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                leadingIcon = {
                                    Icon(
                                        imageVector = cat.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(cat.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cat.accentColor(),
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("expense_cat_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text(stringResource(R.string.expense_note_label)) },
                    placeholder = { Text(stringResource(R.string.expense_note_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val parsedAmount = amountText.toLongOrNull() ?: 0L
                    titleError = cleanTitle.isEmpty()
                    amountError = parsedAmount < 100L || parsedAmount > 100_000_000L
                    if (!titleError && !amountError) {
                        onSave(cleanTitle, selectedCategory, parsedAmount, note)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("save_expense_button")
            ) {
                Text(stringResource(R.string.menu_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.menu_cancel))
            }
        }
    )
}
