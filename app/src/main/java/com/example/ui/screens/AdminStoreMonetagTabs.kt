package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AdminStoreManagementTab(
    products: List<StoreProduct>,
    orders: List<PaymentOrder>,
    onUpsertProduct: (StoreProduct) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<StoreProduct?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    val approvedOrders = orders.filter { it.status == PaymentOrderStatus.APPROVED }
    val approvedRevenue = approvedOrders.sumOf { it.amountBdt }
    val filtered = remember(products, search) {
        if (search.isBlank()) products
        else products.filter {
            it.name.contains(search, true) || it.category.contains(search, true) || it.id.contains(search, true)
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_store_mgmt_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, GlassBorderGreen.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("STORE PRODUCT MANAGEMENT (${products.size})", color = NeonGreenGlow, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        Text("Approved Sales: ${approvedOrders.size} • Real Revenue: ৳$approvedRevenue BDT", color = TextMuted, fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            isCreatingNew = true
                            editingProduct = StoreProduct(
                                id = "prod_${System.currentTimeMillis()}",
                                name = "New BDT Bundle",
                                description = "Custom owner store offer",
                                category = PremiumCategory.SPECIAL_BUNDLES.name,
                                basePriceBdt = 99,
                                currentPrice = 99,
                                minAllowedPrice = 10,
                                maxAllowedPrice = 10000,
                                rewardCoins = 50000,
                                rewardGems = 50
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("store_add_product_btn")
                    ) {
                        Text("+ Product", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search store products...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(filtered, key = { it.id }) { prod ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, if (prod.isActive) GlassBorderGreen.copy(alpha = 0.35f) else LudoRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.name, color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("${prod.category} • ${prod.availability.label}", color = TextMuted, fontSize = 10.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("৳${prod.effectivePriceBdt()}", color = NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black)
                        if (prod.hasActiveSale()) {
                            Text("SALE -${prod.discountPercent}%", color = PrimaryGold, fontFamily = MonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(prod.description, color = TextMuted, fontSize = 10.sp, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { onUpsertProduct(prod.copy(isActive = !prod.isActive)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (prod.isActive) "Disable" else "Enable", color = if (prod.isActive) Color(0xFFF59E0B) else NeonGreenGlow, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            isCreatingNew = false
                            editingProduct = prod
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Edit", color = SecondaryNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onDeleteProduct(prod.id) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Delete", color = LudoRed, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    if (editingProduct != null) {
        StoreProductEditorDialog(
            initial = editingProduct!!,
            isNew = isCreatingNew,
            onDismiss = { editingProduct = null },
            onSave = { updated ->
                onUpsertProduct(updated)
                editingProduct = null
            }
        )
    }
}

@Composable
private fun StoreProductEditorDialog(
    initial: StoreProduct,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (StoreProduct) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var desc by remember { mutableStateOf(initial.description) }
    var category by remember { mutableStateOf(initial.category) }
    var priceText by remember { mutableStateOf(initial.currentPrice.toString()) }
    var minText by remember { mutableStateOf(initial.minAllowedPrice.toString()) }
    var maxText by remember { mutableStateOf(initial.maxAllowedPrice.toString()) }
    var coinsText by remember { mutableStateOf(initial.rewardCoins.toString()) }
    var gemsText by remember { mutableStateOf(initial.rewardGems.toString()) }
    var availability by remember { mutableStateOf(initial.availability) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceCard,
        title = { Text(if (isNew) "Create Store Product" else "Edit Store Product", color = NeonGreenGlow, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { c -> c.isDigit() } },
                        label = { Text("Price (BDT)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = coinsText,
                        onValueChange = { coinsText = it.filter { c -> c.isDigit() } },
                        label = { Text("Coins") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gemsText,
                        onValueChange = { gemsText = it.filter { c -> c.isDigit() } },
                        label = { Text("Gems") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it.filter { c -> c.isDigit() } },
                        label = { Text("Min BDT") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { maxText = it.filter { c -> c.isDigit() } },
                        label = { Text("Max BDT") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ProductAvailability.entries.forEach { av ->
                        val active = availability == av
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) NeonGreenPrimary else SurfaceDark)
                                .clickable { availability = av }
                                .padding(horizontal = 8.dp)
                        ) {
                            Text(av.label, color = if (active) Color.Black else TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.toIntOrNull() ?: initial.currentPrice
                    onSave(
                        initial.copy(
                            name = name,
                            description = desc,
                            category = category,
                            basePriceBdt = price,
                            currentPrice = price,
                            minAllowedPrice = minText.toIntOrNull() ?: 0,
                            maxAllowedPrice = maxText.toIntOrNull() ?: 50000,
                            rewardCoins = coinsText.toIntOrNull() ?: 0,
                            rewardGems = gemsText.toIntOrNull() ?: 0,
                            availability = availability
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save Product", color = Color.Black, fontWeight = FontWeight.Black)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
fun AdminProductPriceTab(
    products: List<StoreProduct>,
    priceHistory: List<ProductPriceHistoryRecord>,
    onUpdatePrice: (
        productId: String,
        newPrice: Int,
        newSalePrice: Int?,
        discountStartMs: Long,
        discountEndMs: Long,
        isActive: Boolean,
        availability: ProductAvailability,
        reason: String
    ) -> Unit,
    onRestorePrice: (ProductPriceHistoryRecord) -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()) }
    var selectedProductId by remember(products) { mutableStateOf(products.firstOrNull()?.id) }
    val selected = products.firstOrNull { it.id == selectedProductId } ?: products.firstOrNull()

    var newPriceText by remember(selected?.id, selected?.currentPrice) { mutableStateOf(selected?.currentPrice?.toString() ?: "") }
    var salePriceText by remember(selected?.id, selected?.salePrice) { mutableStateOf(selected?.salePrice?.toString() ?: "") }
    var discountHoursText by remember(selected?.id) { mutableStateOf("24") }
    var reasonText by remember(selected?.id) { mutableStateOf("Owner scheduled promotional update") }
    var isActive by remember(selected?.id, selected?.isActive) { mutableStateOf(selected?.isActive ?: true) }
    var availability by remember(selected?.id, selected?.availability) { mutableStateOf(selected?.availability ?: ProductAvailability.ACTIVE) }

    val parsedPrice = newPriceText.toIntOrNull()
    val parsedSale = salePriceText.toIntOrNull()?.takeIf { it > 0 }
    val boundsValid = selected != null && parsedPrice != null &&
        parsedPrice in selected.minAllowedPrice..selected.maxAllowedPrice &&
        (parsedSale == null || parsedSale in 1 until parsedPrice)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_price_mgmt_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, GlassBorderGreen.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("DYNAMIC PRODUCT PRICING & PROMOTIONS", color = NeonGreenGlow, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text("Price edits immediately sync to the live BDT Store and write an immutable rollback record.", color = TextMuted, fontSize = 10.sp)

                if (products.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        products.forEach { prod ->
                            val isSel = prod.id == selected?.id
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) NeonGreenPrimary else SurfaceDark)
                                    .clickable { selectedProductId = prod.id }
                                    .padding(horizontal = 10.dp)
                            ) {
                                Text("${prod.name} (৳${prod.effectivePriceBdt()})", color = if (isSel) Color.Black else TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (selected != null) {
                    Text(
                        text = "Allowed Bounds: ৳${selected.minAllowedPrice} .. ৳${selected.maxAllowedPrice}",
                        color = SecondaryNeon,
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newPriceText,
                            onValueChange = { newPriceText = it.filter { c -> c.isDigit() } },
                            label = { Text("Regular Price (BDT)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("price_regular_input")
                        )
                        OutlinedTextField(
                            value = salePriceText,
                            onValueChange = { salePriceText = it.filter { c -> c.isDigit() } },
                            label = { Text("Sale Price (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("price_sale_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = discountHoursText,
                            onValueChange = { discountHoursText = it.filter { c -> c.isDigit() } },
                            label = { Text("Sale Hours (0=Always)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text("Active", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(checked = isActive, onCheckedChange = { isActive = it })
                        }
                    }
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Price Change Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val previewText = if (parsedPrice != null) {
                        val effective = parsedSale ?: parsedPrice
                        "Preview: ৳${selected.effectivePriceBdt()} -> ৳$effective BDT"
                    } else "Enter valid numeric price"

                    Text(previewText, color = if (boundsValid) NeonGreenGlow else LudoRed, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                    Button(
                        onClick = {
                            val p = parsedPrice ?: return@Button
                            val hrs = discountHoursText.toLongOrNull() ?: 0L
                            val now = System.currentTimeMillis()
                            val startMs = if (parsedSale != null && hrs > 0L) now else 0L
                            val endMs = if (parsedSale != null && hrs > 0L) now + hrs * 3_600_000L else 0L
                            onUpdatePrice(selected.id, p, parsedSale, startMs, endMs, isActive, availability, reasonText)
                        },
                        enabled = boundsValid,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("price_confirm_update_btn")
                    ) {
                        Text("Confirm & Sync Live Price", color = Color.Black, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        item { Text("PRICE AUDIT & ROLLBACK HISTORY (${priceHistory.size})", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        items(priceHistory.take(25), key = { it.id }) { hist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(1.dp, SurfaceCardBorder, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${hist.productName}: ৳${hist.previousPrice} -> ৳${hist.newPrice}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${hist.reason} • ${fmt.format(Date(hist.timestampMs))}", color = TextMuted, fontSize = 10.sp)
                }
                OutlinedButton(
                    onClick = { onRestorePrice(hist) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Restore", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AdminMonetagAdsTab(
    appSettings: AppSettingsCloud,
    adSettings: List<AdSettingRecord>,
    onToggleGlobalAds: (Boolean) -> Unit,
    onSavePlacement: (AdSettingRecord) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_monetag_ads_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, GlassBorderGreen.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("MONETAG ADS & NON-GAMEPLAY PLACEMENTS", color = NeonGreenGlow, fontSize = 14.sp, fontWeight = FontWeight.Black)
                Text("Revenue / eCPM Telemetry: Unavailable (Connect Monetag SSP API Token)", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Policy Guard: Ads are strictly blocked during active Ludo and Snake Ludo gameplay.", color = TextMuted, fontSize = 10.sp)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Master Monetag Switch", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = appSettings.adsEnabled,
                        onCheckedChange = onToggleGlobalAds,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = NeonGreenPrimary),
                        modifier = Modifier.testTag("monetag_master_switch")
                    )
                }
            }
        }

        val orderedPlacements = MonetagPlacement.entries.map { pl ->
            adSettings.firstOrNull { it.placement == pl } ?: AdSettingRecord(id = "monetag_${pl.name}", placement = pl)
        }

        items(orderedPlacements, key = { it.placement.name }) { setting ->
            MonetagPlacementCard(setting = setting, onSave = onSavePlacement)
        }
    }
}

@Composable
private fun MonetagPlacementCard(
    setting: AdSettingRecord,
    onSave: (AdSettingRecord) -> Unit
) {
    var enabled by remember(setting.id, setting.enabled) { mutableStateOf(setting.enabled) }
    var zoneId by remember(setting.id, setting.zoneId) { mutableStateOf(setting.zoneId) }
    var directLink by remember(setting.id, setting.directLinkUrl) { mutableStateOf(setting.directLinkUrl) }
    var cooldown by remember(setting.id, setting.cooldownSeconds) { mutableStateOf(setting.cooldownSeconds.toString()) }
    var maxPerSession by remember(setting.id, setting.maxPerSession) { mutableStateOf(setting.maxPerSession.toString()) }
    var testMode by remember(setting.id, setting.testMode) { mutableStateOf(setting.testMode) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCard)
            .border(1.dp, if (setting.status == "ACTIVE") NeonGreenPrimary.copy(alpha = 0.5f) else SurfaceCardBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(setting.placement.title, color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("${setting.placement.description} • Status: ${setting.status}", color = TextMuted, fontSize = 10.sp)
            }
            Switch(checked = enabled, onCheckedChange = { enabled = it })
        }

        Text(
            text = "Session Stats — Impressions: ${setting.sessionImpressions} • Clicks: ${setting.sessionClicks} • Errors: ${setting.sessionErrors}",
            color = SecondaryNeon,
            fontFamily = MonoFontFamily,
            fontSize = 10.sp
        )
        if (setting.lastError.isNotBlank()) {
            Text("Last Error: ${setting.lastError}", color = LudoRed, fontSize = 10.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = zoneId, onValueChange = { zoneId = it }, label = { Text("Zone ID") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(
                value = cooldown,
                onValueChange = { cooldown = it.filter { c -> c.isDigit() } },
                label = { Text("Cooldown(s)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.8f)
            )
            OutlinedTextField(
                value = maxPerSession,
                onValueChange = { maxPerSession = it.filter { c -> c.isDigit() } },
                label = { Text("Max/Sess") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.7f)
            )
        }

        OutlinedTextField(
            value = directLink,
            onValueChange = { directLink = it },
            label = { Text("Monetag Direct Link URL (https://...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = testMode, onCheckedChange = { testMode = it })
                Text("Test Mode", color = TextWhite, fontSize = 11.sp)
            }
            Button(
                onClick = {
                    onSave(
                        setting.copy(
                            enabled = enabled,
                            zoneId = zoneId.trim(),
                            directLinkUrl = directLink.trim(),
                            cooldownSeconds = cooldown.toIntOrNull() ?: 120,
                            maxPerSession = maxPerSession.toIntOrNull() ?: 4,
                            testMode = testMode
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save ${setting.placement.name}", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}
