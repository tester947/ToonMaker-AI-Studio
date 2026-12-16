package com.toonmaker.core.common.premium

import kotlinx.coroutines.flow.StateFlow

/** Whether the user has the ₹55/month Premium plan. Implemented by feature-billing. */
interface Entitlements {
    val isPremium: StateFlow<Boolean>
}

/** What the free plan includes. Premium removes these limits (and ads). */
object FreePlanLimits {
    const val MAX_PROJECTS = 10
}
