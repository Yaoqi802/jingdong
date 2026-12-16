package com.example.jdtakeouthelper.model

import java.util.UUID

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

        fun guessFromText(text: String): StoreCategory {
            return when {
                listOf("汉堡", "披萨", "炸鸡", "肯德基", "麦当劳", "塔斯汀", "必胜客", "华莱士").any { text.contains(it) } -> BURGER_PIZZA
                listOf("咖啡", "奶茶", "茶姬", "瑞幸", "库迪", "喜茶", "蜜雪", "一点点", "星巴克", "古茗", "茶百道").any { text.contains(it) } -> COFFEE_TEA
                listOf("便利", "7-ELEVEN", "711", "罗森", "全家", "超市", "百货", "屈臣氏", "买药").any { text.contains(it) } -> CONVENIENCE
                listOf("水果", "百果园", "鲜果", "生鲜", "蔬菜", "西瓜", "草莓", "盒马").any { text.contains(it) } -> FRUIT_FRESH
                listOf("烧烤", "烤串", "小龙虾", "夜宵", "卤味", "鸭脖", "熟食", "凉拌", "炸串").any { text.contains(it) } -> BBQ_SNACK
                else -> RICE_NOODLE
            }
        }
    }
}

enum class SortMode(val label: String) {
    LOWEST_PRICE("实付最低"),
    FASTEST_DELIVERY("配送最快"),
    LOWEST_DELIVERY_FEE("运费最低")
}

data class Coupon(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val minSpend: Double,
    val discount: Double,
    val stackableWithStorePromo: Boolean = true,
    val enabled: Boolean = true
)

data class MonthlyCardConfig(
    val enabled: Boolean = true,
    val extraDiscount: Double = 2.0,
    val extraDiscountMinSpend: Double = 15.0,
    val discountRate: Double = 0.95,
    val deliveryFeeDiscount: Double = 3.0,
    val remainingCount: Int = 24
)

data class FullReductionRule(
    val threshold: Double,
    val discount: Double
)

data class Dish(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val price: Double,
    val packagingFee: Double = 1.0
)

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

data class CaptureRecord(
    val timestamp: Long = System.currentTimeMillis(),
    val summary: String
)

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
