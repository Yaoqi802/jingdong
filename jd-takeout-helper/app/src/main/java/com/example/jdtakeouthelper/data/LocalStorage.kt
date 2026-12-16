package com.example.jdtakeouthelper.data

import android.content.Context
import com.example.jdtakeouthelper.model.Coupon
import com.example.jdtakeouthelper.model.Dish
import com.example.jdtakeouthelper.model.FullReductionRule
import com.example.jdtakeouthelper.model.MonthlyCardConfig
import com.example.jdtakeouthelper.model.Store
import org.json.JSONArray
import org.json.JSONObject

class LocalStorage(context: Context) {

    private val prefs = context.getSharedPreferences("jd_takeout_helper_prefs", Context.MODE_PRIVATE)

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
                deliveryFeeDiscount = o.optDouble("deliveryFeeDiscount", 3.0)
            )
        }.getOrElse { MonthlyCardConfig() }
    }

    fun saveMonthlyCard(config: MonthlyCardConfig) {
        val o = JSONObject().apply {
            put("enabled", config.enabled)
            put("extraDiscount", config.extraDiscount)
            put("extraDiscountMinSpend", config.extraDiscountMinSpend)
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
                put("minThreshold", s.minOrderThreshold)
                put("deliveryFee", s.deliveryFee)
                put("rules", rulesArr)
                put("dishes", dishesArr)
            })
        }
        prefs.edit().putString(KEY_STORES, arr.toString()).apply()
    }

    private fun defaultCoupons(): List<Coupon> = listOf(
        Coupon(name = "京东外卖满20减9红包", minSpend = 20.0, discount = 9.0, stackableWithStorePromo = true),
        Coupon(name = "京东外卖满15减6红包", minSpend = 15.0, discount = 6.0, stackableWithStorePromo = true),
        Coupon(name = "大额专享满30减14券", minSpend = 30.0, discount = 14.0, stackableWithStorePromo = false)
    )

    private fun defaultStores(): List<Store> = listOf(
        Store(
            name = "老乡鸡（示例店）",
            minOrderThreshold = 20.0,
            deliveryFee = 3.5,
            fullReductions = listOf(FullReductionRule(20.0, 3.0), FullReductionRule(35.0, 8.0)),
            dishes = listOf(
                Dish(name = "葱油鸡+米饭单人餐", price = 23.8, packagingFee = 2.0),
                Dish(name = "农家小炒肉套餐", price = 28.0, packagingFee = 2.0)
            )
        ),
        Store(
            name = "塔斯汀汉堡（示例店）",
            minOrderThreshold = 15.0,
            deliveryFee = 3.0,
            fullReductions = listOf(FullReductionRule(20.0, 4.0)),
            dishes = listOf(
                Dish(name = "香辣鸡腿中国汉堡+可乐", price = 19.9, packagingFee = 1.5),
                Dish(name = "双堡单人饱腹餐", price = 29.9, packagingFee = 2.0)
            )
        ),
        Store(
            name = "张亮麻辣烫（示例店）",
            minOrderThreshold = 20.0,
            deliveryFee = 2.5,
            fullReductions = listOf(FullReductionRule(25.0, 5.0)),
            dishes = listOf(
                Dish(name = "经典骨汤单人荤素碗", price = 24.5, packagingFee = 2.0),
                Dish(name = "轻量素菜解馋碗", price = 15.0, packagingFee = 1.5)
            )
        )
    )

    companion object {
        private const val KEY_COUPONS = "coupons_json"
        private const val KEY_MONTHLY_CARD = "monthly_card_json"
        private const val KEY_STORES = "stores_json"
    }
}
