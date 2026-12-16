package com.example.jdtakeouthelper.engine

import com.example.jdtakeouthelper.model.Coupon
import com.example.jdtakeouthelper.model.DealResult
import com.example.jdtakeouthelper.model.Dish
import com.example.jdtakeouthelper.model.FullReductionRule
import com.example.jdtakeouthelper.model.MonthlyCardConfig
import com.example.jdtakeouthelper.model.Store
import kotlin.math.max
import kotlin.math.round

object DealCalculator {

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    /**
     * 解析类似 "20-4, 35-10, 50-15" 的阶梯满减字符串
     */
    fun parseFullReductions(raw: String): List<FullReductionRule> {
        return raw.split(",", "，", "/", " ")
            .map { it.trim() }
            .filter { it.contains("-") }
            .mapNotNull { token ->
                val parts = token.split("-")
                val threshold = parts.getOrNull(0)?.toDoubleOrNull()
                val discount = parts.getOrNull(1)?.toDoubleOrNull()
                if (threshold != null && discount != null && threshold > 0 && discount > 0) {
                    FullReductionRule(threshold, discount)
                } else null
            }
            .sortedBy { it.threshold }
    }

    fun formatFullReductions(rules: List<FullReductionRule>): String {
        return rules.joinToString(", ") {
            "${trimZero(it.threshold)}-${trimZero(it.discount)}"
        }
    }

    fun trimZero(v: Double): String {
        val r = round2(v)
        return if (r == r.toLong().toDouble()) r.toLong().toString() else String.format("%.2f", r).trimEnd('0').trimEnd('.')
    }

    /**
     * 计算所有商铺 × 菜品的最优到手价，并按实付价从低到高排序
     */
    fun rankAllDeals(
        stores: List<Store>,
        coupons: List<Coupon>,
        monthlyCard: MonthlyCardConfig,
        onlyQualified: Boolean
    ): List<DealResult> {
        val activeCoupons = coupons.filter { it.enabled }
        val results = mutableListOf<DealResult>()

        for (store in stores) {
            for (dish in store.dishes) {
                val res = calculateSingleDeal(store, dish, activeCoupons, monthlyCard)
                if (!onlyQualified || res.meetsThreshold) {
                    results.add(res)
                }
            }
        }

        // 先排满足起送门槛的，再按最终实付价从低到高排序，同价按省钱更多排序
        return results.sortedWith(
            compareBy<DealResult> { !it.meetsThreshold }
                .thenBy { it.finalPrice }
                .thenByDescending { it.totalSaved }
        )
    }

    fun calculateSingleDeal(
        store: Store,
        dish: Dish,
        activeCoupons: List<Coupon>,
        monthlyCard: MonthlyCardConfig
    ): DealResult {
        val subtotal = round2(dish.price + dish.packagingFee)
        val meetsThreshold = subtotal >= store.minOrderThreshold
        val shortage = if (meetsThreshold) 0.0 else round2(store.minOrderThreshold - subtotal)

        // 1. 配送费及月卡配送减免
        val deliverySaved = if (monthlyCard.enabled) {
            minOf(store.deliveryFee, max(0.0, monthlyCard.deliveryFeeDiscount))
        } else 0.0
        val actualDelivery = round2(max(0.0, store.deliveryFee - deliverySaved))

        // 2. 店铺阶梯满减（基于商品+打包小计）
        val bestStoreReduction = store.fullReductions
            .filter { subtotal >= it.threshold }
            .maxOfOrNull { it.discount } ?: 0.0

        // 3. 比较两种方案：
        // 方案A：店铺满减 + 可叠加红包中减免最大的一张
        val afterStoreReduction = round2(max(0.0, subtotal - bestStoreReduction))
        val bestStackableCoupon = activeCoupons
            .filter { it.stackableWithStorePromo && afterStoreReduction >= it.minSpend }
            .maxByOrNull { it.discount }
        val planADiscount = round2(bestStoreReduction + (bestStackableCoupon?.discount ?: 0.0))

        // 方案B：不使用店铺满减，仅使用不可叠加（或更高门槛）红包中减免最大的一张
        val bestStandaloneCoupon = activeCoupons
            .filter { !it.stackableWithStorePromo && subtotal >= it.minSpend }
            .maxByOrNull { it.discount }
        val planBDiscount = round2(bestStandaloneCoupon?.discount ?: 0.0)

        val chosenStoreReduction: Double
        val chosenCoupon: Coupon?
        val chosenCouponDiscount: Double
        val strategyNote: String

        if (planBDiscount > planADiscount && bestStandaloneCoupon != null) {
            chosenStoreReduction = 0.0
            chosenCoupon = bestStandaloneCoupon
            chosenCouponDiscount = bestStandaloneCoupon.discount
            strategyNote = "单用高额红包更划算（未叠加店铺满减）"
        } else {
            chosenStoreReduction = bestStoreReduction
            chosenCoupon = bestStackableCoupon
            chosenCouponDiscount = bestStackableCoupon?.discount ?: 0.0
            strategyNote = when {
                chosenStoreReduction > 0 && chosenCoupon != null -> "店铺满减 + 仓库最佳红包叠加"
                chosenCoupon != null -> "已自动匹配最佳红包"
                chosenStoreReduction > 0 -> "已命中店铺满减"
                else -> "暂无可用红包或满减"
            }
        }

        // 4. 月卡额外立减
        val monthlyExtra = if (monthlyCard.enabled && subtotal >= monthlyCard.extraDiscountMinSpend) {
            max(0.0, monthlyCard.extraDiscount)
        } else 0.0

        val grossTotal = round2(subtotal + store.deliveryFee)
        val foodAfterAllDiscounts = max(0.01, round2(subtotal - chosenStoreReduction - chosenCouponDiscount - monthlyExtra))
        val finalPrice = round2(foodAfterAllDiscounts + actualDelivery)
        val totalSaved = round2(max(0.0, grossTotal - finalPrice))

        return DealResult(
            store = store,
            dish = dish,
            subtotalWithPackaging = subtotal,
            meetsThreshold = meetsThreshold,
            shortageAmount = shortage,
            originalDeliveryFee = store.deliveryFee,
            actualDeliveryFee = actualDelivery,
            storeReduction = chosenStoreReduction,
            appliedCoupon = chosenCoupon,
            couponDiscount = chosenCouponDiscount,
            monthlyCardExtraDiscount = monthlyExtra,
            finalPrice = finalPrice,
            totalSaved = totalSaved,
            strategyNote = strategyNote
        )
    }
}
