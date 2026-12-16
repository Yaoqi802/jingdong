package com.example.jdtakeouthelper.engine

import com.example.jdtakeouthelper.model.Coupon
import com.example.jdtakeouthelper.model.DealResult
import com.example.jdtakeouthelper.model.Dish
import com.example.jdtakeouthelper.model.FullReductionRule
import com.example.jdtakeouthelper.model.MonthlyCardConfig
import com.example.jdtakeouthelper.model.SortMode
import com.example.jdtakeouthelper.model.Store
import com.example.jdtakeouthelper.model.StoreCategory
import kotlin.math.max
import kotlin.math.round

object DealCalculator {

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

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
        return rules.joinToString(" · ") {
            "满${trimZero(it.threshold)}减${trimZero(it.discount)}"
        }
    }

    fun formatFullReductionsInput(rules: List<FullReductionRule>): String {
        return rules.joinToString(", ") {
            "${trimZero(it.threshold)}-${trimZero(it.discount)}"
        }
    }

    fun trimZero(v: Double): String {
        val r = round2(v)
        return if (r == r.toLong().toDouble()) r.toLong().toString()
        else String.format("%.2f", r).trimEnd('0').trimEnd('.')
    }

    fun formatDiscountFold(rate: Double): String {
        val fold = round2(rate * 10.0)
        return "${trimZero(fold)}折"
    }

    /**
     * 按栏目、搜索词、起送门槛与排序方式计算所有最优到手价
     */
    fun rankAllDeals(
        stores: List<Store>,
        coupons: List<Coupon>,
        monthlyCard: MonthlyCardConfig,
        category: StoreCategory,
        searchQuery: String,
        onlyQualified: Boolean,
        sortMode: SortMode
    ): List<DealResult> {
        val activeCoupons = coupons.filter { it.enabled }
        val query = searchQuery.trim().lowercase()
        val results = mutableListOf<DealResult>()

        for (store in stores) {
            if (category != StoreCategory.ALL && store.category != category) continue
            for (dish in store.dishes) {
                if (query.isNotEmpty()) {
                    val matched = store.name.lowercase().contains(query) ||
                        dish.name.lowercase().contains(query) ||
                        store.category.label.lowercase().contains(query)
                    if (!matched) continue
                }
                val res = calculateSingleDeal(store, dish, activeCoupons, monthlyCard)
                if (!onlyQualified || res.meetsThreshold) {
                    results.add(res)
                }
            }
        }

        return when (sortMode) {
            SortMode.LOWEST_PRICE -> results.sortedWith(
                compareBy<DealResult> { !it.meetsThreshold }
                    .thenBy { it.finalPrice }
                    .thenByDescending { it.totalSaved }
            )
            SortMode.FASTEST_DELIVERY -> results.sortedWith(
                compareBy<DealResult> { !it.meetsThreshold }
                    .thenBy { it.store.deliveryMinutes }
                    .thenBy { it.finalPrice }
            )
            SortMode.LOWEST_DELIVERY_FEE -> results.sortedWith(
                compareBy<DealResult> { !it.meetsThreshold }
                    .thenBy { it.actualDeliveryFee }
                    .thenBy { it.finalPrice }
            )
        }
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

        // 1. 配送费及超级月卡运费减免
        val deliverySaved = if (monthlyCard.enabled) {
            minOf(store.deliveryFee, max(0.0, monthlyCard.deliveryFeeDiscount))
        } else 0.0
        val actualDelivery = round2(max(0.0, store.deliveryFee - deliverySaved))

        // 2. 店铺阶梯满减
        val bestStoreReduction = store.fullReductions
            .filter { subtotal >= it.threshold }
            .maxOfOrNull { it.discount } ?: 0.0

        // 3. 方案A（店铺满减 + 可叠加红包）vs 方案B（高额不可叠加券）
        val afterStoreReduction = round2(max(0.0, subtotal - bestStoreReduction))
        val bestStackableCoupon = activeCoupons
            .filter { it.stackableWithStorePromo && afterStoreReduction >= it.minSpend }
            .maxByOrNull { it.discount }
        val planADiscount = round2(bestStoreReduction + (bestStackableCoupon?.discount ?: 0.0))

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
            strategyNote = "单用高额券更省（未叠加店铺满减）"
        } else {
            chosenStoreReduction = bestStoreReduction
            chosenCoupon = bestStackableCoupon
            chosenCouponDiscount = bestStackableCoupon?.discount ?: 0.0
            strategyNote = when {
                chosenStoreReduction > 0 && chosenCoupon != null -> "店铺满减 + 仓库最佳红包叠加"
                chosenCoupon != null -> "已自动匹配仓库最佳红包"
                chosenStoreReduction > 0 -> "已命中店铺阶梯满减"
                else -> "暂无可用满减或红包"
            }
        }

        // 4. 超级月卡再减（先算固定立减，再算折上折）
        val monthlyExtra = if (monthlyCard.enabled && subtotal >= monthlyCard.extraDiscountMinSpend) {
            max(0.0, monthlyCard.extraDiscount)
        } else 0.0

        val beforeRate = max(0.01, round2(subtotal - chosenStoreReduction - chosenCouponDiscount - monthlyExtra))
        val validRate = monthlyCard.discountRate.coerceIn(0.5, 1.0)
        val afterRate = if (monthlyCard.enabled && validRate < 1.0) {
            max(0.01, round2(beforeRate * validRate))
        } else beforeRate
        val monthlyRateSaved = round2(max(0.0, beforeRate - afterRate))

        val grossTotal = round2(subtotal + store.deliveryFee)
        val finalPrice = round2(afterRate + actualDelivery)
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
            monthlyCardRateSaved = monthlyRateSaved,
            finalPrice = finalPrice,
            totalSaved = totalSaved,
            strategyNote = strategyNote
        )
    }
}
