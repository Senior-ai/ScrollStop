package com.senior.scrollstop.billing

/** The Premium subscription as sold on Google Play. Set up in Play Console with these IDs. */
object Subscription {
    const val PRODUCT_ID = "premium_monthly"
    const val BASE_PLAN_ID = "monthly"

    const val MANAGE_URL =
        "https://play.google.com/store/account/subscriptions?sku=$PRODUCT_ID&package=com.senior.scrollstop"
}
