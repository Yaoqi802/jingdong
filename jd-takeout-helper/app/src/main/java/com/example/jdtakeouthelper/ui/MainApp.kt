package com.example.jdtakeouthelper.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jdtakeouthelper.data.LocalStorage
import com.example.jdtakeouthelper.engine.DealCalculator
import com.example.jdtakeouthelper.model.Coupon
import com.example.jdtakeouthelper.model.DealResult
import com.example.jdtakeouthelper.model.Dish
import com.example.jdtakeouthelper.model.MonthlyCardConfig
import com.example.jdtakeouthelper.model.Store

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(storage: LocalStorage) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var coupons by remember { mutableStateOf(storage.loadCoupons()) }
    var monthlyCard by remember { mutableStateOf(storage.loadMonthlyCard()) }
    var stores by remember { mutableStateOf(storage.loadStores()) }
    var onlyQualified by remember { mutableStateOf(false) }

    fun updateCoupons(newList: List<Coupon>) {
        coupons = newList
        storage.saveCoupons(newList)
    }

    fun updateMonthlyCard(newConfig: MonthlyCardConfig) {
        monthlyCard = newConfig
        storage.saveMonthlyCard(newConfig)
    }

    fun updateStores(newList: List<Store>) {
        stores = newList
        storage.saveStores(newList)
    }

    val rankedDeals = remember(stores, coupons, monthlyCard, onlyQualified) {
        DealCalculator.rankAllDeals(stores, coupons, monthlyCard, onlyQualified)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        when (selectedTab) {
                            0 -> "外卖低价排序"
                            1 -> "我的红包与月卡"
                            else -> "商铺与菜品库"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Star, contentDescription = null) },
                    label = { Text("比价排序") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("红包库") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null) },
                    label = { Text("商铺菜品") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                0 -> RankingScreen(
                    deals = rankedDeals,
                    activeCouponCount = coupons.count { it.enabled },
                    monthlyCard = monthlyCard,
                    onlyQualified = onlyQualified,
                    onToggleOnlyQualified = { onlyQualified = it }
                )
                1 -> WalletScreen(
                    coupons = coupons,
                    monthlyCard = monthlyCard,
                    onUpdateCoupons = ::updateCoupons,
                    onUpdateMonthlyCard = ::updateMonthlyCard
                )
                2 -> StoresScreen(
                    stores = stores,
                    onUpdateStores = ::updateStores
                )
            }
        }
    }
}

@Composable
private fun RankingScreen(
    deals: List<DealResult>,
    activeCouponCount: Int,
    monthlyCard: MonthlyCardConfig,
    onlyQualified: Boolean,
    onToggleOnlyQualified: (Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "已启用 $activeCouponCount 张红包 · 月卡${if (monthlyCard.enabled) "已开启" else "未开启"}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "按最终实付价从低到高实时排序",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("仅看达起送", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(6.dp))
                        Switch(checked = onlyQualified, onCheckedChange = onToggleOnlyQualified)
                    }
                }
            }
        }

        if (deals.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("暂无符合条件的菜品，请在“商铺菜品”页添加", color = Color.Gray)
                }
            }
        } else {
            itemsIndexed(deals) { index, deal ->
                DealResultCard(rank = index + 1, deal = deal)
            }
        }
    }
}

@Composable
private fun DealResultCard(rank: Int, deal: DealResult) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val badgeColor = if (rank == 1 && deal.meetsThreshold) {
                            MaterialTheme.colorScheme.primary
                        } else MaterialTheme.colorScheme.secondary
                        Surface(
                            color = badgeColor,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = if (rank == 1 && deal.meetsThreshold) "TOP 1 最划算" else "第 $rank 名",
                                color = Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            deal.store.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.DarkGray
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        deal.dish.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "¥${DealCalculator.trimZero(deal.finalPrice)}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "共省 ¥${DealCalculator.trimZero(deal.totalSaved)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (!deal.meetsThreshold) {
                Surface(
                    color = Color(0xFFFFF3CD),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "未达起送门槛（起送 ¥${DealCalculator.trimZero(deal.store.minOrderThreshold)}，还差 ¥${DealCalculator.trimZero(deal.shortageAmount)} 凑单）",
                        color = Color(0xFF856404),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider()

            // 费用拆解明细
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                DetailRow("菜品原价 + 打包费", "¥${DealCalculator.trimZero(deal.dish.price)} + ¥${DealCalculator.trimZero(deal.dish.packagingFee)}")
                DetailRow(
                    "配送费",
                    if (deal.actualDeliveryFee < deal.originalDeliveryFee)
                        "¥${DealCalculator.trimZero(deal.actualDeliveryFee)}（原 ¥${DealCalculator.trimZero(deal.originalDeliveryFee)}，月卡已减）"
                    else
                        "¥${DealCalculator.trimZero(deal.actualDeliveryFee)}"
                )
                if (deal.storeReduction > 0) {
                    DetailRow("店铺满减", "-¥${DealCalculator.trimZero(deal.storeReduction)}", highlight = true)
                }
                if (deal.appliedCoupon != null && deal.couponDiscount > 0) {
                    DetailRow("最佳红包（${deal.appliedCoupon.name}）", "-¥${DealCalculator.trimZero(deal.couponDiscount)}", highlight = true)
                }
                if (deal.monthlyCardExtraDiscount > 0) {
                    DetailRow("月卡再减", "-¥${DealCalculator.trimZero(deal.monthlyCardExtraDiscount)}", highlight = true)
                }
            }

            Text(
                deal.strategyNote,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlight) MaterialTheme.colorScheme.primary else Color.Black
        )
    }
}

@Composable
private fun WalletScreen(
    coupons: List<Coupon>,
    monthlyCard: MonthlyCardConfig,
    onUpdateCoupons: (List<Coupon>) -> Unit,
    onUpdateMonthlyCard: (MonthlyCardConfig) -> Unit
) {
    var showAddCoupon by remember { mutableStateOf(false) }

    var extraDiscountText by remember(monthlyCard) { mutableStateOf(DealCalculator.trimZero(monthlyCard.extraDiscount)) }
    var extraMinText by remember(monthlyCard) { mutableStateOf(DealCalculator.trimZero(monthlyCard.extraDiscountMinSpend)) }
    var deliveryDiscountText by remember(monthlyCard) { mutableStateOf(DealCalculator.trimZero(monthlyCard.deliveryFeeDiscount)) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("月卡 / 会员再减设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Switch(
                                checked = monthlyCard.enabled,
                                onCheckedChange = { onUpdateMonthlyCard(monthlyCard.copy(enabled = it)) }
                            )
                        }
                        if (monthlyCard.enabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = extraMinText,
                                    onValueChange = {
                                        extraMinText = it
                                        it.toDoubleOrNull()?.let { v -> onUpdateMonthlyCard(monthlyCard.copy(extraDiscountMinSpend = v)) }
                                    },
                                    label = { Text("再减门槛(元)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = extraDiscountText,
                                    onValueChange = {
                                        extraDiscountText = it
                                        it.toDoubleOrNull()?.let { v -> onUpdateMonthlyCard(monthlyCard.copy(extraDiscount = v)) }
                                    },
                                    label = { Text("月卡立减(元)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = deliveryDiscountText,
                                onValueChange = {
                                    deliveryDiscountText = it
                                    it.toDoubleOrNull()?.let { v -> onUpdateMonthlyCard(monthlyCard.copy(deliveryFeeDiscount = v)) }
                                },
                                label = { Text("配送费最高减免(元)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    "我的红包仓库（${coupons.size} 张）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            itemsIndexed(coupons) { _, coupon ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(coupon.name, fontWeight = FontWeight.Bold)
                            Text(
                                "满 ¥${DealCalculator.trimZero(coupon.minSpend)} 减 ¥${DealCalculator.trimZero(coupon.discount)} · ${if (coupon.stackableWithStorePromo) "可叠加店铺满减" else "不可叠加满减"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.DarkGray
                            )
                        }
                        Switch(
                            checked = coupon.enabled,
                            onCheckedChange = { checked ->
                                onUpdateCoupons(coupons.map { if (it.id == coupon.id) it.copy(enabled = checked) else it })
                            }
                        )
                        IconButton(onClick = { onUpdateCoupons(coupons.filterNot { it.id == coupon.id }) }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }

        FloatingActionButton(
            onClick = { showAddCoupon = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "添加红包")
        }
    }

    if (showAddCoupon) {
        AddCouponDialog(
            onDismiss = { showAddCoupon = false },
            onConfirm = { newCoupon ->
                onUpdateCoupons(coupons + newCoupon)
                showAddCoupon = false
            }
        )
    }
}

@Composable
private fun AddCouponDialog(onDismiss: () -> Unit, onConfirm: (Coupon) -> Unit) {
    var name by remember { mutableStateOf("") }
    var minSpend by remember { mutableStateOf("20") }
    var discount by remember { mutableStateOf("8") }
    var stackable by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加仓库红包") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("红包名称（可选）") },
                    placeholder = { Text("如：外卖神券满20减8") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minSpend,
                        onValueChange = { minSpend = it },
                        label = { Text("门槛(元)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = discount,
                        onValueChange = { discount = it },
                        label = { Text("减免(元)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("可与店铺满减叠加")
                    Switch(checked = stackable, onCheckedChange = { stackable = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val m = minSpend.toDoubleOrNull() ?: 0.0
                val d = discount.toDoubleOrNull() ?: 0.0
                if (d > 0) {
                    val finalName = name.trim().ifEmpty { "满${DealCalculator.trimZero(m)}减${DealCalculator.trimZero(d)}红包" }
                    onConfirm(Coupon(name = finalName, minSpend = m, discount = d, stackableWithStorePromo = stackable))
                }
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun StoresScreen(
    stores: List<Store>,
    onUpdateStores: (List<Store>) -> Unit
) {
    var showAddStore by remember { mutableStateOf(false) }
    var addDishForStore by remember { mutableStateOf<Store?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(stores) { _, store ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(store.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "起送 ¥${DealCalculator.trimZero(store.minOrderThreshold)} · 配送 ¥${DealCalculator.trimZero(store.deliveryFee)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.DarkGray
                                )
                                if (store.fullReductions.isNotEmpty()) {
                                    Text(
                                        "店铺满减：${DealCalculator.formatFullReductions(store.fullReductions)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(onClick = { onUpdateStores(stores.filterNot { it.id == store.id }) }) {
                                Icon(Icons.Default.Delete, contentDescription = "删除商铺")
                            }
                        }

                        HorizontalDivider()

                        store.dishes.forEach { dish ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${dish.name}（¥${DealCalculator.trimZero(dish.price)} + 打包¥${DealCalculator.trimZero(dish.packagingFee)}）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    onUpdateStores(stores.map { s ->
                                        if (s.id == store.id) s.copy(dishes = s.dishes.filterNot { it.id == dish.id }) else s
                                    })
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "删除菜品", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { addDishForStore = store },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("添加菜品 / 套餐")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }

        FloatingActionButton(
            onClick = { showAddStore = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "添加商铺")
        }
    }

    if (showAddStore) {
        AddStoreDialog(
            onDismiss = { showAddStore = false },
            onConfirm = { newStore ->
                onUpdateStores(stores + newStore)
                showAddStore = false
            }
        )
    }

    addDishForStore?.let { targetStore ->
        AddDishDialog(
            storeName = targetStore.name,
            onDismiss = { addDishForStore = null },
            onConfirm = { newDish ->
                onUpdateStores(stores.map { s ->
                    if (s.id == targetStore.id) s.copy(dishes = s.dishes + newDish) else s
                })
                addDishForStore = null
            }
        )
    }
}

@Composable
private fun AddStoreDialog(onDismiss: () -> Unit, onConfirm: (Store) -> Unit) {
    var name by remember { mutableStateOf("") }
    var minThreshold by remember { mutableStateOf("20") }
    var deliveryFee by remember { mutableStateOf("3") }
    var promoText by remember { mutableStateOf("20-3, 35-8") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加商铺") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("商铺名称") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minThreshold,
                        onValueChange = { minThreshold = it },
                        label = { Text("起送价(元)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = deliveryFee,
                        onValueChange = { deliveryFee = it },
                        label = { Text("配送费(元)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = promoText,
                    onValueChange = { promoText = it },
                    label = { Text("阶梯满减（格式如 20-3, 35-8）") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    onConfirm(
                        Store(
                            name = name.trim(),
                            minOrderThreshold = minThreshold.toDoubleOrNull() ?: 0.0,
                            deliveryFee = deliveryFee.toDoubleOrNull() ?: 0.0,
                            fullReductions = DealCalculator.parseFullReductions(promoText)
                        )
                    )
                }
            }) { Text("添加") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun AddDishDialog(storeName: String, onDismiss: () -> Unit, onConfirm: (Dish) -> Unit) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("1.5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("为「$storeName」添加菜品") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("菜品/套餐名称") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("价格(元)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pkg,
                        onValueChange = { pkg = it },
                        label = { Text("打包费(元)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = price.toDoubleOrNull()
                if (name.isNotBlank() && p != null && p > 0) {
                    onConfirm(Dish(name = name.trim(), price = p, packagingFee = pkg.toDoubleOrNull() ?: 0.0))
                }
            }) { Text("添加") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
