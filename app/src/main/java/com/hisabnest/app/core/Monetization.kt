package com.hisabnest.app.core

/**
 * Monetization state (M12, owner decision 2026-12-21).
 *
 * HisabNest launches completely FREE with NO ADS and no locked
 * features — the same path as MHUSIQ. A later release may add ads
 * plus a premium option that removes them. Until then:
 *
 * - No ads SDK (AdMob/UMP) and no Play Billing dependency is in the
 *   build, so the Play Console "contains ads" answer is honestly No
 *   and Data Safety needs no advertising-ID declaration.
 * - Nothing in the app checks [isPremium] to gate a feature, and
 *   there is no paywall or premium UI anywhere.
 *
 * When ads + premium arrive, wire a real entitlement source behind
 * this object (Play Billing purchase state, cached offline) and an
 * ads gate that reads [adsEnabled]; feature code should keep asking
 * here instead of scattering checks. Do not flip these constants
 * without shipping the matching SDKs, consent flow, privacy-policy
 * update and Play declarations in the same release.
 */
object Monetization {

    /** True only when the user holds the premium entitlement. */
    const val isPremium: Boolean = false

    /**
     * True only when ads may be shown. Always false while the app
     * ships without an ads SDK; premium must force this false.
     */
    const val adsEnabled: Boolean = false

    /** Every feature is available to everyone in this release. */
    const val allFeaturesFree: Boolean = true
}
