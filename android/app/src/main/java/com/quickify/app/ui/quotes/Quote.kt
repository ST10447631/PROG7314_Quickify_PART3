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

enum class ReliabilityTier(
    @StringRes val labelRes: Int,
    @DrawableRes val badgeBackgroundRes: Int,
    @ColorRes val badgeTextColorRes: Int
) {
    BRONZE(R.string.tier_bronze, R.drawable.bg_badge_tier_bronze, R.color.tier_bronze_text),
    SILVER(R.string.tier_silver, R.drawable.bg_badge_tier_silver, R.color.tier_silver_text),
    GOLD(R.string.tier_gold, R.drawable.bg_badge_tier_gold, R.color.tier_gold_text)
}

enum class ArrivalWindow(@StringRes val labelRes: Int) {
    WITHIN_1_HOUR(R.string.arrival_within_1_hour),
    WITHIN_3_HOURS(R.string.arrival_within_3_hours),
    TODAY(R.string.arrival_today),
    TOMORROW(R.string.arrival_tomorrow)
}

data class Quote(
    val id: String,
    val requestId: String,
    val businessName: String,
    val rating: Float,
    val completedJobCount: Int,
    val tier: ReliabilityTier,
    val certifications: List<String>,
    val distanceKm: Double?,
    val amount: BigDecimal,
    val arrivalWindow: ArrivalWindow,
    val note: String? = null,
    val documentName: String? = null
) : Serializable

fun Intent.getQuoteExtra(name: String): Quote? = getSerializableCompat(name)

fun TextView.styleAsTierBadge(tier: ReliabilityTier) {
    setBackgroundResource(tier.badgeBackgroundRes)
    setTextColor(ContextCompat.getColor(context, tier.badgeTextColorRes))
}

fun TextView.showRating(rating: Float) {
    text = context.getString(R.string.rating_value, rating)
    contentDescription = context.getString(R.string.rating_description, rating)
}

fun TextView.showRatingOrNewProvider(rating: Float) {
    if (rating > 0f) {
        showRating(rating)
    } else {
        val label = context.getString(R.string.rating_new_provider)
        text = label
        contentDescription = label
    }
}
