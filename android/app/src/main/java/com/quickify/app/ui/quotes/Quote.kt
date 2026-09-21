package com.quickify.app.ui.quotes

import android.content.Intent
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.quickify.app.ui.common.getSerializableCompat
import com.quickify.app.R
import java.io.Serializable
import java.math.BigDecimal

/** Provider reliability tier. Mirrors the backend's ReliabilityTier (Bronze, Silver, Gold). */
enum class ReliabilityTier(
    @StringRes val labelRes: Int,
    @DrawableRes val badgeBackgroundRes: Int,
    @ColorRes val badgeTextColorRes: Int
) {
    BRONZE(R.string.tier_bronze, R.drawable.bg_badge_tier_bronze, R.color.tier_bronze_text),
    SILVER(R.string.tier_silver, R.drawable.bg_badge_tier_silver, R.color.tier_silver_text),
    GOLD(R.string.tier_gold, R.drawable.bg_badge_tier_gold, R.color.tier_gold_text)
}

/** When the provider says they can arrive. Mirrors the backend's ArrivalWindow. */
enum class ArrivalWindow(@StringRes val labelRes: Int) {
    WITHIN_1_HOUR(R.string.arrival_within_1_hour),
    WITHIN_3_HOURS(R.string.arrival_within_3_hours),
    TODAY(R.string.arrival_today),
    TOMORROW(R.string.arrival_tomorrow)
}

/**
 * A provider's quote on a request, as shown to the customer. Built from the API's quote DTO by
 * [com.quickify.app.data.QuoteRepository].
 */
data class Quote(
    val id: String,
    /** The request this quote is on; needed to accept it (POST /requests/{requestId}/accept). */
    val requestId: String,
    val businessName: String,
    /** Provider's mean rating, 0 to 5. 0 means the provider has no rating yet. */
    val rating: Float,
    /** Jobs the provider has completed on Quickify (the API has no review count). */
    val completedJobCount: Int,
    val tier: ReliabilityTier,
    /** Badges shown on the detail screen besides the tier, from the API: e.g. "Verified", "IOPSA". */
    val certifications: List<String>,
    /** Distance from the provider's base to the request, or null when the API couldn't work it out. */
    val distanceKm: Double?,
    /** Authoritative price in Rand. */
    val amount: BigDecimal,
    val arrivalWindow: ArrivalWindow,
    /** Optional note from the provider. */
    val note: String? = null,
    /** File name of the optional itemised quote PDF. The API doesn't return one yet, so always null. */
    val documentName: String? = null
) : Serializable // Serializable so it can travel in an Intent extra without the parcelize plugin.

/** Reads a [Quote] passed as an Intent extra (a Serializable, so no parcelize plugin is needed). */
fun Intent.getQuoteExtra(name: String): Quote? = getSerializableCompat(name)

/** Gives a badge TextView the fill and text colour of the given tier (gold, silver or bronze). */
fun TextView.styleAsTierBadge(tier: ReliabilityTier) {
    setBackgroundResource(tier.badgeBackgroundRes)
    setTextColor(ContextCompat.getColor(context, tier.badgeTextColorRes))
}

/** Shows [rating] as a number (the star icon sits beside it in the layout) with a spoken description. */
fun TextView.showRating(rating: Float) {
    text = context.getString(R.string.rating_value, rating)
    contentDescription = context.getString(R.string.rating_description, rating)
}
