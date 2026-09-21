package com.quickify.app.ui.provider.onboarding

/** Intent-extra keys used to carry the answers from step to step; only step 3 talks to the API. */
object ProviderOnboardingExtras {
    const val BUSINESS_NAME = "provider_business_name"
    const val BUSINESS_EMAIL = "provider_business_email"
    const val PHONE = "provider_phone"                  // already normalised to +27...
    const val CATEGORY_IDS = "provider_category_ids"    // ArrayList<String> of category slugs

}