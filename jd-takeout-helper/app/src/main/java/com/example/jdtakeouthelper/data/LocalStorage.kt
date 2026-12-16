package com.example.jdtakeouthelper.data

import android.content.Context
import com.example.jdtakeouthelper.model.Coupon
import com.example.jdtakeouthelper.model.Dish
import com.example.jdtakeouthelper.model.FullReductionRule
import com.example.jdtakeouthelper.model.MonthlyCardConfig
import com.example.jdtakeouthelper.model.Store
import com.example.jdtakeouthelper.model.StoreCategory
import org.json.JSONArray
import org.json.JSONObject

class LocalStorage(context: Context) {

    private val prefs = context.getSharedPreferences("jd_takeout_helper_v2_prefs", Context.MODE_PRIVATE)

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
                deliveryFeeDiscount = o.optDouble("deliveryFeeDiscount", 3.0)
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

    private fun defaultCoupons(): List<Coupon> = listOf(
        Coupon(name = "超级餐补券 满20减9", minSpend = 20.0, discount = 9.0, stackableWithStorePromo = true),
        Coupon(name = "秒送外卖券 满15减6", minSpend = 15.0, discount = 6.0, stackableWithStorePromo = true),
        Coupon(name = "大额专享券 满30减14", minSpend = 30.0, discount = 14.0, stackableWithStorePromo = false)
    )

    private fun defaultStores(): List<Store> = listOf(
        // 汉堡披萨
        Store(
            name = "塔斯汀中国汉堡（示例）",
            category = StoreCategory.BURGER_PIZZA,
            rating = 4.8,
            deliveryMinutes = 26,
            distanceKm = 1.2,
            minOrderThreshold = 15.0,
            deliveryFee = 3.0,
            fullReductions = listOf(FullReductionRule(20.0, 4.0), FullReductionRule(35.0, 9.0)),
            dishes = listOf(
                Dish(name = "香辣鸡腿中国汉堡+可乐", price = 19.9, packagingFee = 1.5),
                Dish(name = "藤椒鸡腿双堡单人餐", price = 28.9, packagingFee = 2.0)
            )
        ),
        Store(
            name = "必胜客宅急送（示例）",
            category = StoreCategory.BURGER_PIZZA,
            rating = 4.7,
            deliveryMinutes = 34,
            distanceKm = 2.1,
            minOrderThreshold = 25.0,
            deliveryFee = 4.0,
            fullReductions = listOf(FullReductionRule(35.0, 8.0)),
            dishes = listOf(
                Dish(name = "超级至尊9寸披萨单人享", price = 34.0, packagingFee = 2.5)
            )
        ),
        // 咖啡奶茶
        Store(
            name = "库迪咖啡 COTTI（示例）",
            category = StoreCategory.COFFEE_TEA,
            rating = 4.9,
            deliveryMinutes = 19,
            distanceKm = 0.8,
            minOrderThreshold = 15.0,
            deliveryFee = 2.5,
            fullReductions = listOf(FullReductionRule(18.0, 3.0)),
            dishes = listOf(
                Dish(name = "生椰拿铁大杯+美式双杯", price = 19.8, packagingFee = 1.5),
                Dish(name = "潘帕斯蓝生酪拿铁", price = 15.9, packagingFee = 1.0)
            )
        ),
        Store(
            name = "霸王茶姬（示例）",
            category = StoreCategory.COFFEE_TEA,
            rating = 4.8,
            deliveryMinutes = 24,
            distanceKm = 1.4,
            minOrderThreshold = 18.0,
            deliveryFee = 3.0,
            fullReductions = listOf(FullReductionRule(25.0, 4.0)),
            dishes = listOf(
                Dish(name = "伯牙绝弦大杯（标准冰）", price = 20.0, packagingFee = 1.5)
            )
        ),
        // 米粉面饭
        Store(
            name = "七鲜小厨·京东自营（示例）",
            category = StoreCategory.RICE_NOODLE,
            isSelfOperated = true,
            rating = 4.8,
            deliveryMinutes = 28,
            distanceKm = 1.1,
            minOrderThreshold = 15.0,
            deliveryFee = 3.0,
            fullReductions = listOf(FullReductionRule(20.0, 4.0), FullReductionRule(35.0, 9.0)),
            dishes = listOf(
                Dish(name = "现炒小炒牛肉+五常米饭", price = 22.8, packagingFee = 1.5),
                Dish(name = "招牌黑金香菇卤肉饭", price = 18.5, packagingFee = 1.5)
            )
        ),
        // 便利店
        Store(
            name = "7-ELEVEN 便利店（示例）",
            category = StoreCategory.CONVENIENCE,
            rating = 4.7,
            deliveryMinutes = 22,
            distanceKm = 0.7,
            minOrderThreshold = 20.0,
            deliveryFee = 3.0,
            fullReductions = listOf(FullReductionRule(25.0, 5.0)),
            dishes = listOf(
                Dish(name = "好炖关东煮+饭团+乌龙茶", price = 23.5, packagingFee = 1.0),
                Dish(name = "黑椒鸡排便当+酸奶", price = 21.9, packagingFee = 1.0)
            )
        ),
        // 水果生鲜
        Store(
            name = "百果园（示例）",
            category = StoreCategory.FRUIT_FRESH,
            rating = 4.8,
            deliveryMinutes = 30,
            distanceKm = 1.6,
            minOrderThreshold = 20.0,
            deliveryFee = 3.5,
            fullReductions = listOf(FullReductionRule(29.0, 6.0)),
            dishes = listOf(
                Dish(name = "鲜切麒麟西瓜+阳光玫瑰拼盘", price = 28.8, packagingFee = 1.5)
            )
        ),
        // 夜宵烧烤
        Store(
            name = "木屋烧烤（示例）",
            category = StoreCategory.BBQ_SNACK,
            rating = 4.6,
            deliveryMinutes = 35,
            distanceKm = 2.3,
            minOrderThreshold = 25.0,
            deliveryFee = 4.0,
            fullReductions = listOf(FullReductionRule(35.0, 8.0)),
            dishes = listOf(
                Dish(name = "羔羊肉串6串+烤鸡翅+烤茄子", price = 36.0, packagingFee = 2.0)
            )
        )
    )

    companion object {
        private const val KEY_COUPONS = "coupons_json"
        private const val KEY_MONTHLY_CARD = "monthly_card_json"
        private const val KEY_STORES = "stores_json"
    }
}
