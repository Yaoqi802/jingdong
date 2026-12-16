package com.example.jdtakeouthelper.engine

import com.example.jdtakeouthelper.model.Coupon
import com.example.jdtakeouthelper.model.Dish
import com.example.jdtakeouthelper.model.FullReductionRule
import com.example.jdtakeouthelper.model.Store
import com.example.jdtakeouthelper.model.StoreCategory

data class ParsedScreenData(
    val coupons: List<Coupon> = emptyList(),
    val stores: List<Store> = emptyList(),
    val detectedMonthlyRate: Double? = null,
    val detectedMonthlyCount: Int? = null
)

/**
 * 解析京东 App 屏幕可见文本（只读，适配「我的优惠券」「我的超级月卡」「秒送外卖列表/门店页」）
 */
object JdScreenParser {

    private val priceRegex = Regex("""[¥￥]\s*(\d+(?:\.\d{1,2})?)""")
    private val minSpendRegex = Regex("""满\s*(\d+(?:\.\d{1,2})?)\s*可用""")
    private val fullReductionRegex = Regex("""(\d+)\s*减\s*(\d+)""")
    private val minOrderRegex = Regex("""起送约?[¥￥]?\s*(\d+(?:\.\d{1,2})?)""")
    private val deliveryFeeRegex = Regex("""配送费?[¥￥]?\s*(\d+(?:\.\d{1,2})?)""")
    private val minutesRegex = Regex("""约?\s*(\d{1,3})\s*分钟""")
    private val distanceRegex = Regex("""(\d+(?:\.\d{1,2})?)\s*km""", RegexOption.IGNORE_CASE)
    private val ratingRegex = Regex("""([345]\.\d)\s*分""")
    private val foldRegex = Regex("""([5-9](?:\.\d)?)\s*折""")
    private val remainCardRegex = Regex("""剩余\s*(\d+)\s*张""")

    fun parse(rawTexts: List<String>): ParsedScreenData {
        val texts = rawTexts.map { it.trim() }.filter { it.isNotEmpty() }
        if (texts.isEmpty()) return ParsedScreenData()

        val coupons = parseCoupons(texts)
        val stores = parseStores(texts)
        val monthlyRate = parseMonthlyRate(texts)
        val monthlyCount = parseMonthlyCount(texts)

        return ParsedScreenData(
            coupons = coupons,
            stores = stores,
            detectedMonthlyRate = monthlyRate,
            detectedMonthlyCount = monthlyCount
        )
    }

    private fun parseCoupons(texts: List<String>): List<Coupon> {
        val result = mutableListOf<Coupon>()
        for (i in texts.indices) {
            val line = texts[i]
            val isNoThreshold = line.contains("无门槛")
            val minMatch = minSpendRegex.find(line)

            if (minMatch != null || isNoThreshold) {
                val minSpend = if (isNoThreshold) 0.0 else (minMatch?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0)
                val windowStart = maxOf(0, i - 4)
                val windowEnd = minOf(texts.lastIndex, i + 3)

                var discount: Double? = null
                var nameCandidate: String? = null

                for (j in windowStart..windowEnd) {
                    val t = texts[j]
                    if (discount == null) {
                        val pm = priceRegex.find(t)
                        val v = pm?.groupValues?.get(1)?.toDoubleOrNull()
                        if (v != null && v in 0.5..200.0) {
                            discount = v
                        }
                    }
                    if (nameCandidate == null && t.length in 3..18 &&
                        (t.contains("券") || t.contains("红包") || t.contains("餐补") || t.contains("好运"))
                    ) {
                        nameCandidate = t
                    }
                }

                if (discount != null && discount > 0) {
                    val label = nameCandidate ?: if (minSpend == 0.0) {
                        "无门槛¥${DealCalculator.trimZero(discount)}券"
                    } else {
                        "满${DealCalculator.trimZero(minSpend)}减${DealCalculator.trimZero(discount)}券"
                    }
                    result.add(
                        Coupon(
                            name = label,
                            minSpend = minSpend,
                            discount = discount,
                            stackableWithStorePromo = !label.contains("新人") && !label.contains("专享")
                        )
                    )
                }
            }
        }
        return result.distinctBy { "${it.minSpend}_${it.discount}_${it.name}" }
    }

    private fun parseMonthlyRate(texts: List<String>): Double? {
        val joined = texts.joinToString(" ")
        if (!joined.contains("月卡") && !joined.contains("折上折")) return null
        val match = foldRegex.find(joined) ?: return null
        val fold = match.groupValues[1].toDoubleOrNull() ?: return null
        return if (fold in 5.0..9.9) fold / 10.0 else null
    }

    private fun parseMonthlyCount(texts: List<String>): Int? {
        val joined = texts.joinToString(" ")
        if (!joined.contains("月卡")) return null
        return remainCardRegex.find(joined)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun parseStores(texts: List<String>): List<Store> {
        val stores = mutableListOf<Store>()
        val anchors = texts.indices.filter { minOrderRegex.containsMatchIn(texts[it]) }

        for ((idxPos, anchorIdx) in anchors.withIndex()) {
            val prevBoundary = if (idxPos == 0) maxOf(0, anchorIdx - 6) else maxOf(anchors[idxPos - 1] + 1, anchorIdx - 6)
            val nextBoundary = if (idxPos == anchors.lastIndex) minOf(texts.lastIndex, anchorIdx + 18) else minOf(anchors[idxPos + 1] - 1, anchorIdx + 18)

            var storeName: String? = null
            var isSelfOp = false
            for (j in anchorIdx - 1 downTo prevBoundary) {
                val t = texts[j]
                if (t.contains("自营")) isSelfOp = true
                if (t.length in 3..26 &&
                    !t.contains("分钟") &&
                    !t.contains("km", ignoreCase = true) &&
                    !t.contains("分") &&
                    !t.contains("售") &&
                    !t.contains("准时") &&
                    !t.startsWith("¥") &&
                    !t.startsWith("￥") &&
                    t != "外卖" && t != "自营"
                ) {
                    storeName = t
                    break
                }
            }
            if (storeName == null) continue

            val blockTexts = texts.subList(prevBoundary, nextBoundary + 1)
            val blockJoined = blockTexts.joinToString(" ")

            val minOrder = minOrderRegex.find(texts[anchorIdx])?.groupValues?.get(1)?.toDoubleOrNull() ?: 15.0
            val deliveryFee = when {
                blockJoined.contains("免运费") || blockJoined.contains("免配送") -> 0.0
                else -> deliveryFeeRegex.find(blockJoined)?.groupValues?.get(1)?.toDoubleOrNull() ?: 3.0
            }
            val minutes = minutesRegex.find(blockJoined)?.groupValues?.get(1)?.toIntOrNull() ?: 28
            val distance = distanceRegex.find(blockJoined)?.groupValues?.get(1)?.toDoubleOrNull() ?: 1.5
            val rating = ratingRegex.find(blockJoined)?.groupValues?.get(1)?.toDoubleOrNull() ?: 4.7

            val rules = fullReductionRegex.findAll(blockJoined).mapNotNull { m ->
                val t = m.groupValues[1].toDoubleOrNull()
                val d = m.groupValues[2].toDoubleOrNull()
                if (t != null && d != null && t >= 10 && d in 1.0..t) FullReductionRule(t, d) else null
            }.distinctBy { "${it.threshold}-${it.discount}" }.sortedBy { it.threshold }.toList()

            val dishes = mutableListOf<Dish>()
            for (k in (anchorIdx + 1)..nextBoundary) {
                val pm = priceRegex.find(texts[k]) ?: continue
                val price = pm.groupValues[1].toDoubleOrNull() ?: continue
                if (price < 3.0 || price > 300.0) continue
                if (texts[k].contains("起送") || texts[k].contains("减")) continue

                val prevText = texts.getOrNull(k - 1).orEmpty()
                val dishName = if (prevText.length in 2..20 &&
                    !prevText.startsWith("¥") &&
                    !prevText.startsWith("￥") &&
                    !prevText.contains("月卡价") &&
                    !prevText.contains("去使用") &&
                    !prevText.contains("运费")
                ) prevText else "${storeName.take(6)}热销餐"

                if (dishes.none { it.name == dishName && it.price == price }) {
                    dishes.add(Dish(name = dishName, price = price, packagingFee = 1.5))
                }
            }

            if (dishes.isNotEmpty()) {
                stores.add(
                    Store(
                        name = storeName,
                        category = StoreCategory.guessFromText("$storeName ${dishes.joinToString { it.name }}"),
                        isSelfOperated = isSelfOp || storeName.contains("自营"),
                        rating = rating,
                        deliveryMinutes = minutes,
                        distanceKm = distance,
                        minOrderThreshold = minOrder,
                        deliveryFee = deliveryFee,
                        fullReductions = rules,
                        dishes = dishes
                    )
                )
            }
        }
        return stores.distinctBy { it.name }
    }
}
