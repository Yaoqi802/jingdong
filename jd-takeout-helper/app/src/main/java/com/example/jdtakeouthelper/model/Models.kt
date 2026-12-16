package com.example.jdtakeouthelper.model

import java.util.UUID

/** 仿京东秒送的业务栏目 */
enum class StoreCategory(val label: String, val badgeText: String) {
    ALL("全部推荐", "全部"),
    BURGER_PIZZA("汉堡披萨", "汉堡"),
    COFFEE_TEA("咖啡奶茶", "饮品"),
    RICE_NOODLE("米粉面饭", "简餐"),
    CONVENIENCE("便利店", "便利"),
    FRUIT_FRESH("水果生鲜", "生鲜"),
    BBQ_SNACK("夜宵烧烤", "夜宵");

    companion object {
        val selectableCategories: List<StoreCategory>
            get() = entries.filter { it != ALL }

        fun fromNameOrDefault(name: String?): StoreCategory {
            return entries.firstOrNull { it.name == name } ?: RICE_NOODLE
        }
    }
}

enum class SortMode(val label: String) {
    LOWEST_PRICE("实付最低"),
    FASTEST_DELIVERY("配送最快"),
    LOWEST_DELIVERY_FEE("运费最低")
}

/** 仓库中的红包/超级餐补券 */
data class Coupon(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val minSpend: Double,
    val discount: Double,
    val stackableWithStorePromo: Boolean = true,
    val enabled: Boolean = true
)

/** 超级月卡 / 会员权益配置（支持立减 + 折扣 + 运费减免） */
data class MonthlyCardConfig(
    val enabled: Boolean = true,
    val extraDiscount: Double = 2.0,
    val extraDiscountMinSpend: Double = 15.0,
    val discountRate: Double = 0.95, // 如 0.95 表示 9.5 折，1.0 表示无折扣
    val deliveryFeeDiscount: Double = 3.0
)

/** 店铺阶梯满减规则（如满20减4） */
data class FullReductionRule(
    val threshold: Double,
    val discount: Double
)

/** 单个菜品/商品 */
data class Dish(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val price: Double,
    val packagingFee: Double = 1.0
)

/** 商铺信息（含栏目与配送属性） */
data class Store(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: StoreCategory = StoreCategory.RICE_NOODLE,
    val isSelfOperated: Boolean = false,
    val rating: Double = 4.7,
    val deliveryMinutes: Int = 28,
    val distanceKm: Double = 1.5,
    val minOrderThreshold: Double,
    val deliveryFee: Double,
    val fullReductions: List<FullReductionRule> = emptyList(),
    val dishes: List<Dish> = emptyList()
)

/** 单个商品的最终最优计算结果 */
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
    val monthlyCardRateSaved: Double,
    val finalPrice: Double,
    val totalSaved: Double,
    val strategyNote: String
)
