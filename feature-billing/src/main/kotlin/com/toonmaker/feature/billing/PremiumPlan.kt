package com.toonmaker.feature.billing

/**
 * The only paid plan: Premium, ₹55 per month. There is deliberately no annual plan.
 * The price itself is set in the Play Console; the app shows Play's formatted price and
 * falls back to [DISPLAY_PRICE] when offline.
 */
object PremiumPlan {
    const val PRODUCT_ID = "toonmaker_premium"
    const val BASE_PLAN_ID = "monthly"
    const val BILLING_PERIOD = "P1M"
    const val DISPLAY_PRICE = "₹55/month"

    val benefits = listOf(
        "No advertisements",
        "Expanded character library and animation actions",
        "Premium effects",
        "AI assistant features",
        "Offline speech recognition and automatic subtitles",
        "Advanced audio tools",
        "1080p export on supported devices",
        "Unlimited local projects",
    )
}

data class MonthlyOffer(val formattedPrice: String, val offerToken: String)

sealed interface PurchaseOutcome {
    data object Started : PurchaseOutcome
    data class Unavailable(val message: String) : PurchaseOutcome
}
