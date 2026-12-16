package com.example.jdtakeouthelper.ui

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.jdtakeouthelper.data.LocalStorage
import com.example.jdtakeouthelper.engine.DealCalculator
import com.example.jdtakeouthelper.model.CaptureRecord
import com.example.jdtakeouthelper.model.Coupon
import com.example.jdtakeouthelper.model.DealResult
import com.example.jdtakeouthelper.model.Dish
import com.example.jdtakeouthelper.model.MonthlyCardConfig
import com.example.jdtakeouthelper.model.SortMode
import com.example.jdtakeouthelper.model.Store
import com.example.jdtakeouthelper.model.StoreCategory
import com.example.jdtakeouthelper.service.FloatingOverlayService
import com.example.jdtakeouthelper.util.JdLauncher
import com.example.jdtakeouthelper.util.PermissionHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(storage: LocalStorage, resumeTick: Int) {
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var coupons by remember { mutableStateOf(storage.loadCoupons()) }
    var monthlyCard by remember { mutableStateOf(storage.loadMonthlyCard()) }
    var stores by remember { mutableStateOf(storage.loadStores()) }
    var history by remember { mutableStateOf(storage.loadCaptureHistory()) }

    var hasOverlay by remember { mutableStateOf(PermissionHelper.hasOverlayPermission(context)) }
    var hasAccessibility by remember { mutableStateOf(PermissionHelper.isAccessibilityEnabled(context)) }
    var overlayRunning by remember { mutableStateOf(FloatingOverlayService.isRunning) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    var selectedCategory by remember { mutableStateOf(StoreCategory.ALL) }
    var sortMode by remember { mutableStateOf(SortMode.LOWEST_PRICE) }
    var searchQuery by remember { mutableStateOf("") }
    var onlyQualified by remember { mutableStateOf(false) }

    // 页面返回前台时刷新权限与本地数据
    LaunchedEffect(resumeTick) {
        hasOverlay = PermissionHelper.hasOverlayPermission(context)
        hasAccessibility = PermissionHelper.isAccessibilityEnabled(context)
        overlayRunning = FloatingOverlayService.isRunning
        coupons = storage.loadCoupons()
        monthlyCard = storage.loadMonthlyCard()
        stores = storage.loadStores()
        history = storage.loadCaptureHistory()
    }

    // 监听悬浮窗写入变化，实时刷新列表
    DisposableEffect(storage) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            coupons = storage.loadCoupons()
            monthlyCard = storage.loadMonthlyCard()
            stores = storage.loadStores()
            history = storage.loadCaptureHistory()
        }
        storage.prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { storage.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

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

    fun toggleFloatingAndOpenJd() {
        hasOverlay = PermissionHelper.hasOverlayPermission(context)
        hasAccessibility = PermissionHelper.isAccessibilityEnabled(context)
        if (!hasOverlay || !hasAccessibility) {
            showPermissionDialog = true
            return
        }
        if (FloatingOverlayService.isRunning) {
            context.stopService(Intent(context, FloatingOverlayService::class.java))
            overlayRunning = false
        } else {
            ContextCompat.startForegroundService(context, Intent(context, FloatingOverlayService::class.java))
            overlayRunning = true
            JdLauncher.openJdAppOnly(context)
        }
    }

    val rankedDeals = remember(stores, coupons, monthlyCard, selectedCategory, searchQuery, onlyQualified, sortMode) {
        DealCalculator.rankAllDeals(
            stores = stores,
            coupons = coupons,
            monthlyCard = monthlyCard,
            category = selectedCategory,
            searchQuery = searchQuery,
            onlyQualified = onlyQualified,
            sortMode = sortMode
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (selectedTab != 0) {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            if (selectedTab == 1) "我的红包与超级月卡" else "商铺与菜品管理",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        TextButton(onClick = {
                            storage.clearSampleData()
                            stores = storage.loadStores()
                            coupons = storage.loadCoupons()
                        }) {
                            Text("清空示例", fontSize = 12.sp)
                        }
                    }
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Star, contentDescription = null) },
                    label = { Text("秒送比价") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("红包月卡") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null) },
                    label = { Text("商铺管理") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                0 -> MiaosongHomeScreen(
                    deals = rankedDeals,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    sortMode = sortMode,
                    onSelectSortMode = { sortMode = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onlyQualified = onlyQualified,
                    onToggleOnlyQualified = { onlyQualified = it },
                    activeCouponCount = coupons.count { it.enabled },
                    monthlyCard = monthlyCard,
                    overlayRunning = overlayRunning,
                    historyCount = history.size,
                    onToggleFloating = ::toggleFloatingAndOpenJd,
                    onOpenHistory = { showHistoryDialog = true }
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

    if (showPermissionDialog) {
        val tip = PermissionHelper.getRestrictedTip()
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("开启悬浮窗实时采集权限") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("挂起悬浮窗读取京东页面上的券额与价格，需要开启以下两项系统权限（仅只读识别，不自动点击）：")
                    Text("1. 悬浮窗权限：${if (hasOverlay) "已开启 ✓" else "未开启"}")
                    Text("2. 无障碍只读服务：${if (hasAccessibility) "已开启 ✓" else "未开启"}")
                    if (tip != null) {
                        HorizontalDivider()
                        Text(tip, fontSize = 12.sp, color = Color.DarkGray)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionDialog = false
                    if (!hasOverlay) PermissionHelper.openOverlaySettings(context)
                    else PermissionHelper.openAccessibilitySettings(context)
                }) {
                    Text(if (!hasOverlay) "去开悬浮窗" else "去开无障碍")
                }
            },
            dismissButton = {
                if (tip != null) {
                    TextButton(onClick = { PermissionHelper.openAppDetailsSettings(context) }) {
                        Text("应用信息")
                    }
                } else {
                    TextButton(onClick = { showPermissionDialog = false }) { Text("稍后") }
                }
            }
        )
    }

    if (showHistoryDialog) {
        val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("悬浮窗采集历史（最近 ${history.size} 条）") },
            text = {
                if (history.isEmpty()) {
                    Text("还没有采集记录。点击顶部「挂浮窗去京东」后，在京东优惠券或秒送页点「采集本页」即可自动入库。")
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(history) { rec: CaptureRecord ->
                            Text(
                                "${fmt.format(Date(rec.timestamp))} · ${rec.summary}",
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("知道了") }
            }
        )
    }
}

@Composable
private fun MiaosongHomeScreen(
    deals: List<DealResult>,
    selectedCategory: StoreCategory,
    onSelectCategory: (StoreCategory) -> Unit,
    sortMode: SortMode,
    onSelectSortMode: (SortMode) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onlyQualified: Boolean,
    onToggleOnlyQualified: (Boolean) -> Unit,
    activeCouponCount: Int,
    monthlyCard: MonthlyCardConfig,
    overlayRunning: Boolean,
    historyCount: Int,
    onToggleFloating: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(top = 12.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "秒送",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = JdRed
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(color = JdYellowTag, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "浮窗比价",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF332200),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenHistory,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("历史($historyCount)", fontSize = 11.sp)
                    }
                    Button(
                        onClick = onToggleFloating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (overlayRunning) JdGreen else JdRed
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            if (overlayRunning) "关闭浮窗" else "挂浮窗去京东",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.5.dp, JdRed, RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("搜已采集的门店、汉堡、奶茶或菜品", color = Color.Gray, fontSize = 13.sp, maxLines = 1)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "清除", modifier = Modifier.size(16.dp))
                    }
                }
                Button(
                    onClick = {
                        if (searchQuery.isNotBlank()) JdLauncher.openJdMiaosong(context, searchQuery)
                        else JdLauncher.openJdAppOnly(context)
                    },
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("搜京东", fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(StoreCategory.entries) { category ->
                    val selected = category == selectedCategory
                    Surface(
                        color = if (selected) JdGoldBg else Color(0xFFF4F5F7),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable { onSelectCategory(category) }
                    ) {
                        Text(
                            text = category.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) JdGoldText else Color(0xFF333333),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SortMode.entries.forEach { mode ->
                        val active = mode == sortMode
                        Text(
                            text = mode.label,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) JdRed else Color.DarkGray,
                            modifier = Modifier.clickable { onSelectSortMode(mode) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("仅看达起送", fontSize = 12.sp, color = Color.DarkGray)
                    Spacer(Modifier.width(4.dp))
                    Switch(checked = onlyQualified, onCheckedChange = onToggleOnlyQualified, modifier = Modifier.height(24.dp))
                }
            }
        }

        Surface(color = JdGoldBg, modifier = Modifier.fillMaxWidth()) {
            val monthlyLabel = if (monthlyCard.enabled) {
                "月卡剩余${monthlyCard.remainingCount}张(${DealCalculator.formatDiscountFold(monthlyCard.discountRate)} + 立减¥${DealCalculator.trimZero(monthlyCard.extraDiscount)})"
            } else "月卡未开启"
            Text(
                text = "当前库：$activeCouponCount 张券 · $monthlyLabel",
                fontSize = 11.sp,
                color = JdGoldText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (deals.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("暂无菜品，点击右上角「挂浮窗去京东」即可采集真实门店", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                itemsIndexed(deals) { index, deal ->
                    MiaosongDealCard(
                        rank = index + 1,
                        deal = deal,
                        onGoJd = { JdLauncher.openJdMiaosong(context, "${deal.store.name.replace("（示例）", "")} ${deal.dish.name}") }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiaosongDealCard(rank: Int, deal: DealResult, onGoJd: () -> Unit) {
    var expanded by remember { mutableStateOf(rank <= 2) }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        color = if (deal.store.isSelfOperated) JdRed else JdYellowTag,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (deal.store.isSelfOperated) "自营" else deal.store.category.badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (deal.store.isSelfOperated) Color.White else Color(0xFF332200),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(deal.store.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                Text("约${deal.store.deliveryMinutes}分 · ${DealCalculator.trimZero(deal.store.distanceKm)}km", fontSize = 11.sp, color = Color.Gray)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${deal.store.rating}分", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = JdRed)
                Text("起送约¥${DealCalculator.trimZero(deal.store.minOrderThreshold)}", fontSize = 12.sp, color = Color.DarkGray)
                val deliveryLabel = if (deal.actualDeliveryFee <= 0.0) "免运费" else "配送¥${DealCalculator.trimZero(deal.actualDeliveryFee)}"
                Surface(
                    color = if (deal.actualDeliveryFee <= 0.0) Color(0xFFE6F7F0) else Color(0xFFF4F5F7),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = deliveryLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (deal.actualDeliveryFee <= 0.0) JdGreen else Color.DarkGray,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                if (rank == 1 && deal.meetsThreshold) {
                    Surface(color = JdRedLight, shape = RoundedCornerShape(4.dp)) {
                        Text("本栏最划算", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = JdRed, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(deal.dish.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1A1A1A))
                    Text("原价+打包 ¥${DealCalculator.trimZero(deal.subtotalWithPackaging)} · 共省 ¥${DealCalculator.trimZero(deal.totalSaved)}", fontSize = 12.sp, color = JdGreen)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("¥${DealCalculator.trimZero(deal.finalPrice)}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = JdRed)
                        Text("预估到手", fontSize = 10.sp, color = Color.Gray)
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = onGoJd,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("去京东", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (!deal.meetsThreshold) {
                Surface(color = Color(0xFFFFF3CD), shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("未达起送价（还差 ¥${DealCalculator.trimZero(deal.shortageAmount)} 凑单）", color = Color(0xFF856404), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(deal.strategyNote, fontSize = 11.sp, color = Color.Gray)
                Text(if (expanded) "收起明细 ▲" else "查看明细 ▼", fontSize = 11.sp, color = JdRed)
            }

            if (expanded) {
                Surface(color = Color(0xFFFAFAFC), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        DetailRow("商品原价 + 打包费", "¥${DealCalculator.trimZero(deal.dish.price)} + ¥${DealCalculator.trimZero(deal.dish.packagingFee)}")
                        DetailRow(
                            "配送费",
                            if (deal.actualDeliveryFee < deal.originalDeliveryFee) "¥${DealCalculator.trimZero(deal.actualDeliveryFee)}（原¥${DealCalculator.trimZero(deal.originalDeliveryFee)}，月卡已减）"
                            else "¥${DealCalculator.trimZero(deal.actualDeliveryFee)}"
                        )
                        if (deal.storeReduction > 0) DetailRow("店铺满减", "-¥${DealCalculator.trimZero(deal.storeReduction)}", true)
                        if (deal.appliedCoupon != null && deal.couponDiscount > 0) DetailRow("匹配红包（${deal.appliedCoupon.name}）", "-¥${DealCalculator.trimZero(deal.couponDiscount)}", true)
                        if (deal.monthlyCardExtraDiscount > 0) DetailRow("月卡固定立减", "-¥${DealCalculator.trimZero(deal.monthlyCardExtraDiscount)}", true)
                        if (deal.monthlyCardRateSaved > 0) DetailRow("超级月卡折上折", "-¥${DealCalculator.trimZero(deal.monthlyCardRateSaved)}", true)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, highlight: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, color = Color.DarkGray)
        Text(value, fontSize = 12.sp, fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal, color = if (highlight) JdRed else Color(0xFF222222))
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
    var extraDiscountText by remember { mutableStateOf(DealCalculator.trimZero(monthlyCard.extraDiscount)) }
    var extraMinText by remember { mutableStateOf(DealCalculator.trimZero(monthlyCard.extraDiscountMinSpend)) }
    var rateText by remember { mutableStateOf(DealCalculator.trimZero(monthlyCard.discountRate * 10.0)) }
    var deliveryDiscountText by remember { mutableStateOf(DealCalculator.trimZero(monthlyCard.deliveryFeeDiscount)) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("超级月卡（剩余 ${monthlyCard.remainingCount} 张）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Switch(checked = monthlyCard.enabled, onCheckedChange = { onUpdateMonthlyCard(monthlyCard.copy(enabled = it)) })
                        }
                        if (monthlyCard.enabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = extraMinText,
                                    onValueChange = { extraMinText = it; it.toDoubleOrNull()?.let { v -> onUpdateMonthlyCard(monthlyCard.copy(extraDiscountMinSpend = v)) } },
                                    label = { Text("立减门槛(元)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = extraDiscountText,
                                    onValueChange = { extraDiscountText = it; it.toDoubleOrNull()?.let { v -> onUpdateMonthlyCard(monthlyCard.copy(extraDiscount = v)) } },
                                    label = { Text("月卡立减(元)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = rateText,
                                    onValueChange = { rateText = it; it.toDoubleOrNull()?.let { fold -> if (fold in 5.0..10.0) onUpdateMonthlyCard(monthlyCard.copy(discountRate = fold / 10.0)) } },
                                    label = { Text("月卡折扣(如9.5)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = deliveryDiscountText,
                                    onValueChange = { deliveryDiscountText = it; it.toDoubleOrNull()?.let { v -> onUpdateMonthlyCard(monthlyCard.copy(deliveryFeeDiscount = v)) } },
                                    label = { Text("运费减免(元)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item { Text("我的红包仓库（${coupons.size} 张）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }

            itemsIndexed(coupons) { _, coupon ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(coupon.name, fontWeight = FontWeight.Bold)
                            Text(
                                "满 ¥${DealCalculator.trimZero(coupon.minSpend)} 减 ¥${DealCalculator.trimZero(coupon.discount)} · ${if (coupon.stackableWithStorePromo) "可叠加满减" else "不可叠加"}",
                                style = MaterialTheme.typography.bodySmall, color = Color.DarkGray
                            )
                        }
                        Switch(
                            checked = coupon.enabled,
                            onCheckedChange = { checked -> onUpdateCoupons(coupons.map { if (it.id == coupon.id) it.copy(enabled = checked) else it }) }
                        )
                        IconButton(onClick = { onUpdateCoupons(coupons.filterNot { it.id == coupon.id }) }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }

        FloatingActionButton(onClick = { showAddCoupon = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)) {
            Icon(Icons.Default.Add, contentDescription = "添加红包")
        }
    }

    if (showAddCoupon) {
        AddCouponDialog(onDismiss = { showAddCoupon = false }, onConfirm = { onUpdateCoupons(coupons + it); showAddCoupon = false })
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
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("红包名称（可选）") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minSpend, onValueChange = { minSpend = it }, label = { Text("门槛(元)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = discount, onValueChange = { discount = it }, label = { Text("减免(元)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun StoresScreen(stores: List<Store>, onUpdateStores: (List<Store>) -> Unit) {
    var filterCategory by remember { mutableStateOf(StoreCategory.ALL) }
    var showAddStore by remember { mutableStateOf(false) }
    var addDishForStore by remember { mutableStateOf<Store?>(null) }

    val visibleStores = remember(stores, filterCategory) {
        if (filterCategory == StoreCategory.ALL) stores else stores.filter { it.category == filterCategory }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StoreCategory.entries) { cat ->
                    FilterChip(selected = filterCategory == cat, onClick = { filterCategory = cat }, label = { Text(cat.label, fontSize = 12.sp) })
                }
            }
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(visibleStores) { _, store ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = JdGoldBg, shape = RoundedCornerShape(4.dp)) {
                                            Text(store.category.label, fontSize = 10.sp, color = JdGoldText, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(store.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Text("起送 ¥${DealCalculator.trimZero(store.minOrderThreshold)} · 配送 ¥${DealCalculator.trimZero(store.deliveryFee)} · 约${store.deliveryMinutes}分", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                                    if (store.fullReductions.isNotEmpty()) {
                                        Text("店铺满减：${DealCalculator.formatFullReductions(store.fullReductions)}", style = MaterialTheme.typography.bodySmall, color = JdRed)
                                    }
                                }
                                IconButton(onClick = { onUpdateStores(stores.filterNot { it.id == store.id }) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "删除商铺")
                                }
                            }
                            HorizontalDivider()
                            store.dishes.forEach { dish ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${dish.name}（¥${DealCalculator.trimZero(dish.price)} + 打包¥${DealCalculator.trimZero(dish.packagingFee)}）", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onUpdateStores(stores.map { s -> if (s.id == store.id) s.copy(dishes = s.dishes.filterNot { it.id == dish.id }) else s }) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "删除菜品", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            OutlinedButton(onClick = { addDishForStore = store }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("添加菜品 / 商品")
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
        FloatingActionButton(onClick = { showAddStore = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)) {
            Icon(Icons.Default.Add, contentDescription = "添加商铺")
        }
    }

    if (showAddStore) {
        AddStoreDialog(onDismiss = { showAddStore = false }, onConfirm = { onUpdateStores(stores + it); showAddStore = false })
    }
    addDishForStore?.let { target ->
        AddDishDialog(storeName = target.name, onDismiss = { addDishForStore = null }, onConfirm = { dish ->
            onUpdateStores(stores.map { s -> if (s.id == target.id) s.copy(dishes = s.dishes + dish) else s })
            addDishForStore = null
        })
    }
}

@Composable
private fun AddStoreDialog(onDismiss: () -> Unit, onConfirm: (Store) -> Unit) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(StoreCategory.RICE_NOODLE) }
    var minThreshold by remember { mutableStateOf("15") }
    var deliveryFee by remember { mutableStateOf("3") }
    var deliveryMinutes by remember { mutableStateOf("28") }
    var distanceKm by remember { mutableStateOf("1.5") }
    var promoText by remember { mutableStateOf("20-4, 35-9") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加商铺") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("商铺名称") }, singleLine = true)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StoreCategory.selectableCategories) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label, fontSize = 11.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minThreshold, onValueChange = { minThreshold = it }, label = { Text("起送(元)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = deliveryFee, onValueChange = { deliveryFee = it }, label = { Text("配送(元)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = deliveryMinutes, onValueChange = { deliveryMinutes = it }, label = { Text("时长(分)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = distanceKm, onValueChange = { distanceKm = it }, label = { Text("距离(km)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = promoText, onValueChange = { promoText = it }, label = { Text("满减规则（如 20-4, 35-9）") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    onConfirm(
                        Store(
                            name = name.trim(),
                            category = category,
                            deliveryMinutes = deliveryMinutes.toIntOrNull() ?: 28,
                            distanceKm = distanceKm.toDoubleOrNull() ?: 1.5,
                            minOrderThreshold = minThreshold.toDoubleOrNull() ?: 0.0,
                            deliveryFee = deliveryFee.toDoubleOrNull() ?: 0.0,
                            fullReductions = DealCalculator.parseFullReductions(promoText)
                        )
                    )
                }
            }) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun AddDishDialog(storeName: String, onDismiss: () -> Unit, onConfirm: (Dish) -> Unit) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("1.5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("为「$storeName」添加商品") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("菜品/商品名称") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("价格(元)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = pkg, onValueChange = { pkg = it }, label = { Text("打包费(元)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
