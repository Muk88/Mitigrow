package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EcoFormatters
import com.example.data.MarketplaceItem
import com.example.data.RedemptionRecord
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.DuoButton
import com.example.ui.components.DuoCard
import com.example.ui.components.DuoOutlinedButton
import com.example.ui.theme.DuoBlue
import com.example.ui.theme.DuoBlueShadow
import com.example.ui.theme.DuoGold
import com.example.ui.theme.DuoGoldShadow
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenShadow
import com.example.ui.theme.DuoOrange
import com.example.ui.theme.DuoOrangeShadow
import com.example.ui.theme.DuoPurple
import com.example.ui.theme.FredokaFontFamily

@Composable
fun MarketplaceScreen(
    profile: UserProfile?,
    itemsState: UiState<List<MarketplaceItem>>,
    redemptionsState: UiState<List<RedemptionRecord>>,
    isBusy: Boolean,
    onCreateListing: (
        title: String,
        description: String,
        category: String,
        coinPrice: Long,
        cashPriceLabel: String,
        stockCount: Long
    ) -> Unit,
    onRedeemItem: (MarketplaceItem) -> Unit,
    onOpenNurseryAccountSetup: () -> Unit
) {
    var activeTab by rememberSaveable { mutableStateOf("SHOP") } // SHOP | VOUCHERS
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val coins = profile?.ecoCoins ?: 0L
    val isNursery = profile?.accountType == "NURSERY"

    val categories = listOf(
        "ALL" to "All",
        "SEEDLING" to "Seedlings",
        "STORE_DISCOUNT" to "Discounts",
        "ECO_PRODUCT" to "Eco Goods",
        "CARBON_OFFSET" to "Offsets"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Live Coin Balance
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Market",
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = CircleShape,
                        color = DuoGold.copy(alpha = 0.2f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = null,
                                tint = DuoGoldShadow,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "$coins",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = DuoGoldShadow
                            )
                        }
                    }
                }
            }

            // Segmented Switch: Shop | Vouchers
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeTab == "SHOP") {
                        DuoButton(
                            text = "Shop",
                            onClick = { activeTab = "SHOP" },
                            containerColor = DuoGreen,
                            shadowColor = DuoGreenShadow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("market_tab_shop")
                        )
                        DuoOutlinedButton(
                            text = "Vouchers",
                            onClick = { activeTab = "VOUCHERS" },
                            accentColor = DuoBlue,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("market_tab_vouchers")
                        )
                    } else {
                        DuoOutlinedButton(
                            text = "Shop",
                            onClick = { activeTab = "SHOP" },
                            accentColor = DuoGreen,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("market_tab_shop")
                        )
                        DuoButton(
                            text = "Vouchers",
                            onClick = { activeTab = "VOUCHERS" },
                            containerColor = DuoBlue,
                            shadowColor = DuoBlueShadow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("market_tab_vouchers")
                        )
                    }
                }
            }

            // Action bar: Publish listing or switch to Nursery
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DuoButton(
                        text = "List Item",
                        icon = Icons.Filled.Add,
                        containerColor = DuoOrange,
                        shadowColor = DuoOrangeShadow,
                        enabled = !isBusy,
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("create_listing_button")
                    )
                    if (!isNursery) {
                        DuoOutlinedButton(
                            text = "Nursery",
                            icon = Icons.Filled.Agriculture,
                            accentColor = DuoGreen,
                            onClick = onOpenNurseryAccountSetup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nursery_setup_button")
                        )
                    }
                }
            }

            if (activeTab == "SHOP") {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { (key, label) ->
                            FilterChip(
                                selected = selectedCategory == key,
                                onClick = { selectedCategory = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                when (itemsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = DuoGreen)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            DuoCard { Text(itemsState.message, color = MaterialTheme.colorScheme.error) }
                        }
                    }

                    is UiState.Success -> {
                        val filtered = itemsState.data.filter {
                            selectedCategory == "ALL" || it.category == selectedCategory
                        }
                        if (filtered.isEmpty()) {
                            item {
                                DuoCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "No listings yet",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        DuoButton(
                                            text = "Add",
                                            onClick = { showCreateDialog = true }
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { item ->
                                MarketItemCard(
                                    item = item,
                                    canAfford = coins >= item.coinPrice && item.stockCount > 0,
                                    isBusy = isBusy,
                                    onRedeem = { onRedeemItem(item) }
                                )
                            }
                        }
                    }
                }
            } else {
                when (redemptionsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = DuoBlue)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            DuoCard { Text(redemptionsState.message, color = MaterialTheme.colorScheme.error) }
                        }
                    }

                    is UiState.Success -> {
                        if (redemptionsState.data.isEmpty()) {
                            item {
                                DuoCard {
                                    Text(
                                        text = "No vouchers yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(redemptionsState.data, key = { it.id }) { record ->
                                DuoCard(borderColor = DuoBlue) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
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
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(DuoBlue),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ConfirmationNumber,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = record.itemTitle,
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = record.sellerName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = DuoBlue.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = record.voucherCode,
                                                fontFamily = FredokaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = DuoBlueShadow,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showCreateDialog) {
        CreateListingDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, desc, cat, price, cash, stock ->
                showCreateDialog = false
                onCreateListing(title, desc, cat, price, cash, stock)
            }
        )
    }
}

@Composable
private fun MarketItemCard(
    item: MarketplaceItem,
    canAfford: Boolean,
    isBusy: Boolean,
    onRedeem: () -> Unit
) {
    val accent = marketCategoryColor(item.category)
    DuoCard(borderColor = accent.copy(alpha = 0.6f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = marketCategoryIcon(item.category),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = listOfNotNull(
                        item.sellerName.takeIf { it.isNotBlank() },
                        item.sellerLocation.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f)
            ) {
                Text(
                    text = EcoFormatters.marketCategoryLabel(item.category),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (item.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MonetizationOn,
                        contentDescription = null,
                        tint = DuoGoldShadow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${item.coinPrice}",
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = DuoGoldShadow
                    )
                }
                if (item.cashPriceLabel.isNotBlank()) {
                    Text(
                        text = "• ${item.cashPriceLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "• ${item.stockCount} left",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DuoButton(
                text = "Redeem",
                enabled = canAfford && !isBusy,
                containerColor = DuoGreen,
                shadowColor = DuoGreenShadow,
                onClick = onRedeem,
                modifier = Modifier.testTag("redeem_item_${item.id}")
            )
        }
    }
}

private fun marketCategoryColor(category: String): Color = when (category) {
    "SEEDLING" -> DuoGreen
    "STORE_DISCOUNT" -> DuoOrange
    "CARBON_OFFSET" -> DuoBlue
    else -> DuoPurple
}

private fun marketCategoryIcon(category: String): ImageVector = when (category) {
    "SEEDLING" -> Icons.Filled.Spa
    "STORE_DISCOUNT" -> Icons.Filled.LocalOffer
    "CARBON_OFFSET" -> Icons.Filled.Verified
    else -> Icons.Filled.ShoppingBag
}

@Composable
private fun CreateListingDialog(
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        category: String,
        coinPrice: Long,
        cashPriceLabel: String,
        stockCount: Long
    ) -> Unit
) {
    val cats = listOf(
        "SEEDLING" to "Seedling",
        "STORE_DISCOUNT" to "Discount",
        "ECO_PRODUCT" to "Eco Good",
        "CARBON_OFFSET" to "Offset"
    )
    var category by remember { mutableStateOf("SEEDLING") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var coinPrice by remember { mutableStateOf("10") }
    var cashLabel by remember { mutableStateOf("") }
    var stockText by remember { mutableStateOf("20") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Listing", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(cats) { (key, label) ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("listing_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Details") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("listing_desc_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = coinPrice,
                        onValueChange = { coinPrice = it.filter(Char::isDigit) },
                        label = { Text("Coins") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter(Char::isDigit) },
                        label = { Text("Stock") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = cashLabel,
                    onValueChange = { cashLabel = it },
                    label = { Text("Optional price / % off") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            DuoButton(
                text = "Publish",
                enabled = title.trim().length >= 3 && description.trim().length >= 3,
                onClick = {
                    onSave(
                        title.trim(),
                        description.trim(),
                        category,
                        coinPrice.toLongOrNull()?.coerceAtLeast(1L) ?: 10L,
                        cashLabel.trim(),
                        stockText.toLongOrNull()?.coerceAtLeast(1L) ?: 10L
                    )
                },
                modifier = Modifier.testTag("confirm_listing_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
