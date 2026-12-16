package com.example.jdtakeouthelper.data

import android.content.Context
import android.content.SharedPreferences
import com.example.jdtakeouthelper.engine.ParsedScreenData
import com.example.jdtakeouthelper.model.CaptureRecord
import com.example.jdtakeouthelper.model.Coupon
import com.example.jdtakeouthelper.model.Dish
import com.example.jdtakeouthelper.model.FullReductionRule
import com.example.jdtakeouthelper.model.MonthlyCardConfig
import com.example.jdtakeouthelper.model.Store
import com.example.jdtakeouthelper.model.StoreCategory
import org.json.JSONArray
import org.json.JSONObject

class LocalStorage(context: Context) {

    val prefs: SharedPreferences =
        context.getSharedPreferences("jd_takeout_helper_v3_prefs", Context.MODE_PRIVATE)

    fun loadCoupons(): List<Coupon> {
        val raw = prefs.getString(KEY_COUPONS, null) ?: return defaultCoupons()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Coupon(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    minSpend = o.optDouble("minSpend", 0.0),
                    discount = o.optDouble("discount", 0.0),
                    stackableWithStorePromo = o.optBoolean("stackable", true),
                    enabled = o.optBoolean("enabled", true)
                )
            }
        }.getOrElse { defaultCoupons() }
    }

    fun saveCoupons(coupons: List<Coupon>) {
        val arr = JSONArray()
        coupons.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("minSpend", c.minSpend)
                put("discount", c.discount)
                put("stackable", c.stackableWithStorePromo)
                put("enabled", c.enabled)
            })
        }
        prefs.edit().putString(KEY_COUPONS, arr.toString()).apply()
    }

    fun loadMonthlyCard(): MonthlyCardConfig {
        val raw = prefs.getString(KEY_MONTHLY_CARD, null) ?: return MonthlyCardConfig()
        return runCatching {
            val o = JSONObject(raw)
            MonthlyCardConfig(
                enabled = o.optBoolean("enabled", true),
                extraDiscount = o.optDouble("extraDiscount", 2.0),
                extraDiscountMinSpend = o.optDouble("extraDiscountMinSpend", 15.0),
                discountRate = o.optDouble("discountRate", 0.95),
                deliveryFeeDiscount = o.optDouble("deliveryFeeDiscount", 3.0),
                remainingCount = o.optInt("remainingCount", 24)
            )
        }.getOrElse { MonthlyCardConfig() }
    }

    fun saveMonthlyCard(config: MonthlyCardConfig) {
        val o = JSONObject().apply {
            put("enabled", config.enabled)
            put("extraDiscount", config.extraDiscount)
            put("extraDiscountMinSpend", config.extraDiscountMinSpend)
            put("discountRate", config.discountRate)
            put("deliveryFeeDiscount", config.deliveryFeeDiscount)
            put("remainingCount", config.remainingCount)
        }
        prefs.edit().putString(KEY_MONTHLY_CARD, o.toString()).apply()
    }

    fun loadStores(): List<Store> {
        val raw = prefs.getString(KEY_STORES, null) ?: return defaultStores()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val rulesArr = o.optJSONArray("rules") ?: JSONArray()
                val rules = (0 until rulesArr.length()).map { j ->
                    val ro = rulesArr.getJSONObject(j)
                    FullReductionRule(ro.optDouble("t", 0.0), ro.optDouble("d", 0.0))
                }
                val dishesArr = o.optJSONArray("dishes") ?: JSONArray()
                val dishes = (0 until dishesArr.length()).map { j ->
                    val doObj = dishesArr.getJSONObject(j)
                    Dish(
                        id = doObj.optString("id"),
                        name = doObj.optString("name"),
                        price = doObj.optDouble("price", 0.0),
                        packagingFee = doObj.optDouble("pkg", 0.0)
                    )
                }
                Store(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    category = StoreCategory.fromNameOrDefault(o.optString("category")),
                    isSelfOperated = o.optBoolean("selfOp", false),
                    rating = o.optDouble("rating", 4.7),
                    deliveryMinutes = o.optInt("minutes", 28),
                    distanceKm = o.optDouble("distance", 1.5),
                    minOrderThreshold = o.optDouble("minThreshold", 0.0),
                    deliveryFee = o.optDouble("deliveryFee", 0.0),
                    fullReductions = rules,
                    dishes = dishes
                )
            }
        }.getOrElse { defaultStores() }
    }

    fun saveStores(stores: List<Store>) {
        val arr = JSONArray()
        stores.forEach { s ->
            val rulesArr = JSONArray()
            s.fullReductions.forEach { r ->
                rulesArr.put(JSONObject().apply {
                    put("t", r.threshold)
                    put("d", r.discount)
                })
            }
            val dishesArr = JSONArray()
            s.dishes.forEach { d ->
                dishesArr.put(JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("price", d.price)
                    put("pkg", d.packagingFee)
                })
            }
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("category", s.category.name)
                put("selfOp", s.isSelfOperated)
                put("rating", s.rating)
                put("minutes", s.deliveryMinutes)
                put("distance", s.distanceKm)
                put("minThreshold", s.minOrderThreshold)
                put("deliveryFee", s.deliveryFee)
                put("rules", rulesArr)
                put("dishes", dishesArr)
            })
        }
        prefs.edit().putString(KEY_STORES, arr.toString()).apply()
    }

    fun loadCaptureHistory(): List<CaptureRecord> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CaptureRecord(o.optLong("ts"), o.optString("summary"))
            }
        }.getOrElse { emptyList() }
    }

    fun appendCaptureHistory(summary: String) {
        val updated = (listOf(CaptureRecord(System.currentTimeMillis(), summary)) + loadCaptureHistory()).take(30)
        val arr = JSONArray()
        updated.forEach { r ->
            arr.put(JSONObject().apply {
                put("ts", r.timestamp)
                put("summary", r.summary)
            })
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    /** 清空所有示例门店与示例红包，只保留真实数据 */
    fun clearSampleData() {
        saveStores(loadStores().filterNot { it.name.contains("示例") })
        saveCoupons(loadCoupons().filterNot { it.name.contains("示例") })
    }

    /** 将悬浮窗采集到的京东屏幕数据合并去重并保存，返回摘要文案 */
    fun mergeParsedScreenData(parsed: ParsedScreenData): String {
        var addedCoupons = 0
        var addedStores = 0
        var addedDishes = 0

        if (parsed.coupons.isNotEmpty()) {
            val existing = loadCoupons().toMutableList()
            for (c in parsed.coupons) {
                val dup = existing.any { it.minSpend == c.minSpend && it.discount == c.discount && it.name == c.name }
                if (!dup) {
                    existing.add(0, c)
                    addedCoupons++
                }
            }
            if (addedCoupons > 0) saveCoupons(existing)
        }

        if (parsed.detectedMonthlyRate != null || parsed.detectedMonthlyCount != null) {
            val cur = loadMonthlyCard()
            saveMonthlyCard(
                cur.copy(
                    enabled = true,
                    discountRate = parsed.detectedMonthlyRate ?: cur.discountRate,
                    remainingCount = parsed.detectedMonthlyCount ?: cur.remainingCount
                )
            )
        }

        if (parsed.stores.isNotEmpty()) {
            val existing = loadStores().toMutableList()
            for (newStore in parsed.stores) {
                val idx = existing.indexOfFirst { it.name == newStore.name }
                if (idx == -1) {
                    existing.add(0, newStore)
                    addedStores++
                    addedDishes += newStore.dishes.size
                } else {
                    val old = existing[idx]
                    val mergedDishes = old.dishes.toMutableList()
                    for (d in newStore.dishes) {
                        if (mergedDishes.none { it.name == d.name && it.price == d.price }) {
                            mergedDishes.add(d)
                            addedDishes++
                        }
                    }
                    existing[idx] = old.copy(
                        minOrderThreshold = newStore.minOrderThreshold,
                        deliveryFee = newStore.deliveryFee,
                        deliveryMinutes = newStore.deliveryMinutes,
                        distanceKm = newStore.distanceKm,
                        fullReductions = newStore.fullReductions.ifEmpty { old.fullReductions },
                        dishes = mergedDishes
                    )
                }
            }
            if (addedStores > 0 || addedDishes > 0) saveStores(existing)
        }

        val parts = mutableListOf<String>()
        if (addedCoupons > 0) parts.add("新增 $addedCoupons 张优惠券")
        if (addedStores > 0) parts.add("新增 $addedStores 家门店")
        if (addedDishes > 0) parts.add("$addedDishes 道菜品")
        if (parsed.detectedMonthlyCount != null) parts.add("月卡剩余 ${parsed.detectedMonthlyCount} 张")

        val summary = if (parts.isEmpty()) {
            "当前页暂无新的券或门店数据（可滑到京东“我的优惠券”或“秒送外卖”页再点采集）"
        } else {
            "采集成功：" + parts.joinToString("，")
        }
        if (parts.isNotEmpty()) appendCaptureHistory(summary)
        return summary
    }

    private fun defaultCoupons(): List<Coupon> = listOf(
        Coupon(name = "超级餐补券（示例）", minSpend = 25.0, discount = 13.0, stackableWithStorePromo = true),
        Coupon(name = "晚餐超补好运券（示例）", minSpend = 5.0, discount = 4.0, stackableWithStorePromo = true),
        Coupon(name = "无门槛超补券（示例）", minSpend = 0.0, discount = 3.01, stackableWithStorePromo = true)
    )

    private fun defaultStores(): List<Store> = listOf(
        Store(
            name = "七鲜小厨·京东自营（示例）",
            category = StoreCategory.RICE_NOODLE,
            isSelfOperated = true,
            rating = 4.8,
            deliveryMinutes = 28,
            distanceKm = 1.1,
            minOrderThreshold = 15.0,
            deliveryFee = 0.0,
            fullReductions = listOf(FullReductionRule(20.0, 4.0)),
            dishes = listOf(
                Dish(name = "现炒小炒牛肉+五常米饭", price = 22.8, packagingFee = 1.5)
            )
        ),
        Store(
            name = "塔斯汀中国汉堡（示例）",
            category = StoreCategory.BURGER_PIZZA,
            rating = 4.8,
            deliveryMinutes = 26,
            distanceKm = 1.2,
            minOrderThreshold = 15.0,
            deliveryFee = 3.0,
            fullReductions = listOf(FullReductionRule(20.0, 4.0)),
            dishes = listOf(
                Dish(name = "香辣鸡腿中国汉堡+可乐", price = 19.9, packagingFee = 1.5)
            )
        )
    )

    companion object {
        private const val KEY_COUPONS = "coupons_json"
        private const val KEY_MONTHLY_CARD = "monthly_card_json"
        private const val KEY_STORES = "stores_json"
        private const val KEY_HISTORY = "capture_history_json"
    }
}
