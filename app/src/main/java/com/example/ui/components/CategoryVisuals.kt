package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.ExpenseCategory
import com.example.data.MenuCategory
import com.example.ui.theme.CategoryKopiColor
import com.example.ui.theme.CategoryLainnyaColor
import com.example.ui.theme.CategoryMinumanColor
import com.example.ui.theme.CategorySebringColor

fun MenuCategory.accentColor(): Color = when (this) {
    MenuCategory.SEBRING -> CategorySebringColor
    MenuCategory.MINUMAN -> CategoryMinumanColor
    MenuCategory.KOPI -> CategoryKopiColor
    MenuCategory.LAINNYA -> CategoryLainnyaColor
}

fun MenuCategory.icon(): ImageVector = when (this) {
    MenuCategory.SEBRING -> Icons.Rounded.Whatshot
    MenuCategory.MINUMAN -> Icons.Rounded.LocalDrink
    MenuCategory.KOPI -> Icons.Rounded.Coffee
    MenuCategory.LAINNYA -> Icons.Rounded.LunchDining
}

fun ExpenseCategory.accentColor(): Color = when (this) {
    ExpenseCategory.BAHAN_SEBRING -> CategorySebringColor
    ExpenseCategory.KOPI_MINUMAN -> CategoryKopiColor
    ExpenseCategory.CUP_KEMASAN -> CategoryMinumanColor
    ExpenseCategory.LAINNYA -> CategoryLainnyaColor
}

fun ExpenseCategory.icon(): ImageVector = when (this) {
    ExpenseCategory.BAHAN_SEBRING -> Icons.Rounded.ShoppingBasket
    ExpenseCategory.KOPI_MINUMAN -> Icons.Rounded.Coffee
    ExpenseCategory.CUP_KEMASAN -> Icons.Rounded.Inventory2
    ExpenseCategory.LAINNYA -> Icons.Rounded.Receipt
}
