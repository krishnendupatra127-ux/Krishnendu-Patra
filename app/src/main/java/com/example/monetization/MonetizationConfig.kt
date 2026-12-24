package com.example.monetization

import android.net.Uri

enum class PlanBillingPeriod {
    MONTHLY,
    YEARLY,
    LIFETIME
}

data class SubscriptionPlan(
    val id: String,
    val productId: String,
    val period: PlanBillingPeriod,
    val amountInr: String,
    val titleEn: String,
    val titleBn: String,
    val priceDisplayEn: String,
    val priceDisplayBn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val badgeEn: String? = null,
    val badgeBn: String? = null
) {
    fun title(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
    fun priceDisplay(isBengali: Boolean): String = if (isBengali) priceDisplayBn else priceDisplayEn
    fun subtitle(isBengali: Boolean): String = if (isBengali) subtitleBn else subtitleEn
    fun badge(isBengali: Boolean): String? = if (isBengali) badgeBn else badgeEn
}

data class QuotaStatus(
    val todayAiRepliesUsed: Int = 0,
    val todayAiRepliesLimit: Int = MonetizationConfig.FREE_DAILY_AI_REPLIES,
    val todaySpamScansUsed: Int = 0,
    val todaySpamScansLimit: Int = MonetizationConfig.FREE_DAILY_SPAM_SCANS,
    val replyRulesUsed: Int = 0,
    val replyRulesLimit: Int = MonetizationConfig.FREE_MAX_REPLY_RULES,
    val spamRulesUsed: Int = 0,
    val spamRulesLimit: Int = MonetizationConfig.FREE_MAX_SPAM_RULES,
    val isProActive: Boolean = false
) {
    val canSendAiReply: Boolean
        get() = isProActive || todayAiRepliesUsed < todayAiRepliesLimit

    val canScanSpam: Boolean
        get() = isProActive || todaySpamScansUsed < todaySpamScansLimit

    val canAddReplyRule: Boolean
        get() = isProActive || replyRulesUsed < replyRulesLimit

    val canAddSpamRule: Boolean
        get() = isProActive || spamRulesUsed < spamRulesLimit
}

/**
 * Single source of truth for pricing, product IDs, default UPI ID, and free-tier quotas.
 * Update these values before publishing to Google Play Console.
 */
object MonetizationConfig {
    // Default owner UPI ID (editable in-app anytime via DataStore)
    const val DEFAULT_UPI_ID = "8509079766@fam"
    const val DEFAULT_PAYEE_NAME = "Krishnendu AI"

    // App identity & user-provided external APK SHA-256 hash/fingerprint reference
    const val APP_PACKAGE_ID = "com.aistudio.krishnenduai.vxqplm"
    const val EXTERNAL_APK_SHA256 = "988d3f061dd215fcdd3ce173e091d97ccb7228007f734463315f9ebca705080d"
    const val EXTERNAL_APK_SHA256_COLON =
        "98:8D:3F:06:1D:D2:15:FC:DD:3C:E1:73:E0:91:D9:7C:CB:72:28:00:7F:73:44:63:31:5F:9E:BC:A7:05:08:0D"

    fun isValidWebUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase()
        return (scheme == "https" || scheme == "http") && !parsed.host.isNullOrBlank()
    }

    // Strict UPI VPA format validation
    private val UPI_ID_REGEX = Regex("^[a-zA-Z0-9._-]{2,256}@[a-zA-Z]{2,64}$")

    fun isValidUpiId(raw: String): Boolean = UPI_ID_REGEX.matches(raw.trim())

    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String = DEFAULT_PAYEE_NAME,
        amountInr: String? = null,
        transactionNote: String = "Krishnendu AI Support"
    ): Uri {
        val builder = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", upiId.trim())
            .appendQueryParameter("pn", payeeName.trim())
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", transactionNote.trim())
        if (!amountInr.isNullOrBlank()) {
            builder.appendQueryParameter("am", amountInr.trim())
        }
        return builder.build()
    }

    // Free tier limits (generous enough for real daily evaluation while creating a clear Pro upgrade path)
    const val FREE_DAILY_AI_REPLIES = 20
    const val FREE_DAILY_SPAM_SCANS = 10
    const val FREE_MAX_REPLY_RULES = 10
    const val FREE_MAX_SPAM_RULES = 10

    // Google Play Console Product IDs (replace or match in Play Console -> Monetize -> Products)
    const val PRODUCT_ID_MONTHLY = "krishnendu_pro_monthly"
    const val PRODUCT_ID_YEARLY = "krishnendu_pro_yearly"
    const val PRODUCT_ID_LIFETIME = "krishnendu_pro_lifetime"

    // Google AdMob placeholder unit references (configure real IDs in AdMob console)
    const val ADMOB_BANNER_UNIT_KEY = "BANNER_UNIT_ID"
    const val ADMOB_REWARDED_UNIT_KEY = "REWARDED_UNIT_ID"

    val plans: List<SubscriptionPlan> = listOf(
        SubscriptionPlan(
            id = "monthly",
            productId = PRODUCT_ID_MONTHLY,
            period = PlanBillingPeriod.MONTHLY,
            amountInr = "99",
            titleEn = "Monthly Pro",
            titleBn = "মাসিক প্রো",
            priceDisplayEn = "₹99 / mo",
            priceDisplayBn = "₹৯৯ / মাস",
            subtitleEn = "Flexible monthly billing via Google Play",
            subtitleBn = "যেকোনো সময় বাতিলযোগ্য (Google Play)"
        ),
        SubscriptionPlan(
            id = "yearly",
            productId = PRODUCT_ID_YEARLY,
            period = PlanBillingPeriod.YEARLY,
            amountInr = "799",
            titleEn = "Yearly Pro",
            titleBn = "বার্ষিক প্রো",
            priceDisplayEn = "₹799 / yr",
            priceDisplayBn = "₹৭৯৯ / বছর",
            subtitleEn = "Save ~33% compared to monthly billing",
            subtitleBn = "মাসিকের তুলনায় প্রায় ৩৩% সাশ্রয়",
            badgeEn = "BEST VALUE",
            badgeBn = "সেরা অফার"
        ),
        SubscriptionPlan(
            id = "lifetime",
            productId = PRODUCT_ID_LIFETIME,
            period = PlanBillingPeriod.LIFETIME,
            amountInr = "1499",
            titleEn = "Lifetime Pass",
            titleBn = "লাইফটাইম পাস",
            priceDisplayEn = "₹1,499 once",
            priceDisplayBn = "₹১,৪৯৯ একবার",
            subtitleEn = "One-time purchase, permanent Pro unlock",
            subtitleBn = "একবার পেমেন্টে আজীবন প্রো সুবিধা"
        )
    )
}

/**
 * Clean contract to plug in the official Google Play Billing Library (`com.android.billingclient:billing-ktx`)
 * after creating products in Google Play Console.
 */
interface BillingGateway {
    val isBillingConnected: Boolean
    fun getAvailablePlans(): List<SubscriptionPlan>
}

/**
 * Clean contract to plug in Google Mobile Ads (AdMob) SDK for banner & rewarded ads.
 */
interface AdGateway {
    val isAdSdkConfigured: Boolean
}

object UnconfiguredBillingGateway : BillingGateway {
    override val isBillingConnected: Boolean = false
    override fun getAvailablePlans(): List<SubscriptionPlan> = MonetizationConfig.plans
}

object UnconfiguredAdGateway : AdGateway {
    override val isAdSdkConfigured: Boolean = false
}
