package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
