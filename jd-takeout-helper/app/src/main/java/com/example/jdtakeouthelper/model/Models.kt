package com.example.jdtakeouthelper.model

import java.util.UUID

/** 仓库中的红包/平台券 */
data class Coupon(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val minSpend: Double,
    val discount: Double,
    val stackableWithStorePromo: Boolean = true,
    val enabled: Boolean = true
)

/** 月卡 / 会员额外权益 */
data class MonthlyCardConfig(
    val enabled: Boolean = true,
    val extraDiscount: Double = 2.0,
    val extraDiscountMinSpend: Double = 15.0,
    val deliveryFeeDiscount: Double = 3.0
)

/** 店铺阶梯满减规则（如满20减4） */
data class FullReductionRule(
    val threshold: Double,
    val discount: Double
)

/** 单个菜品/套餐 */
data class Dish(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val price: Double,
    val packagingFee: Double = 1.0
)

/** 商铺信息 */
data class Store(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val minOrderThreshold: Double,
    val deliveryFee: Double,
    val fullReductions: List<FullReductionRule> = emptyList(),
    val dishes: List<Dish> = emptyList()
)

/** 单个菜品的最终最优计算结果 */
data class DealResult(
    val store: Store,
    val dish: Dish,
    val subtotalWithPackaging: Double,
    val meetsThreshold: Boolean,
    val shortageAmount: Double,
    val originalDeliveryFee: Double,
    val actualDeliveryFee: Double,
    val storeReduction: Double,
    val appliedCoupon: Coupon?,
    val couponDiscount: Double,
    val monthlyCardExtraDiscount: Double,
    val finalPrice: Double,
    val totalSaved: Double,
    val strategyNote: String
)
