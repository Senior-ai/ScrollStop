package com.senior.scrollstop.billing

import android.app.Activity
import android.content.Context

/** GitHub build: no Google Play Billing. Premium comes from a licence key instead. */
object PlayStore {
    const val AVAILABLE = false

    fun refresh(context: Context, onUpdate: () -> Unit = {}) = Unit

    fun price(context: Context, onPrice: (String) -> Unit) = Unit

    fun buy(activity: Activity, onUpdate: () -> Unit) = Unit
}
