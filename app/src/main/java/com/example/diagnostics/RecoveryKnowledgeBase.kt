package com.example.diagnostics

object RecoveryKnowledgeBase {

    val frpGuideTopics: List<FrpGuideTopic> = listOf(
        FrpGuideTopic(
            id = "what_is_frp",
            title = "How Factory Reset Protection (FRP) Works",
            summary = "FRP is a built-in Android security feature (Android 5.1+) that prevents unauthorized use after an untrusted reset.",
            keyPoints = listOf(
                "Triggers when a device is reset from Recovery Mode, Fastboot, or Find My Device while a Google account is still signed in.",
                "Does NOT trigger after a trusted reset performed inside Settings > System > Reset options after unlocking the screen.",
                "Requires the exact Google account email and password previously synced on the device."
            ),
            toneLabel = "CORE CONCEPT"
        ),
        FrpGuideTopic(
            id = "password_cooldown",
            title = "24–72 Hour Password Change Cooldown",
            summary = "If you recently reset your Google account password, Google may temporarily block FRP sign-in for security.",
            keyPoints = listOf(
                "Wait 24 to 72 hours after changing a forgotten Google password before retrying setup on the locked device.",
                "Avoid repeated failed sign-in attempts during the cooldown window, as some OEMs extend the lock timer.",
                "Ensure the device has an active Wi-Fi or mobile data connection during setup verification."
            ),
            toneLabel = "IMPORTANT"
        ),
        FrpGuideTopic(
            id = "before_service",
            title = "Preparing for Authorized OEM or Carrier Service",
            summary = "When account credentials cannot be recovered, only an authorized manufacturer or carrier service center can verify ownership.",
            keyPoints = listOf(
                "Bring the original purchase receipt or invoice showing the seller, date, and device serial/IMEI.",
                "Share your device model, Android version, and build number (exportable from this app's diagnostic summary).",
                "Avoid third-party bypass tools or unverified firmware files, which can permanently damage partitions or trip security fuses."
            ),
            toneLabel = "OWNERSHIP PROOF"
        )
    )

    val oemGuidelines: List<OemRecoveryGuideline> = listOf(
        OemRecoveryGuideline(
            id = "google_pixel",
            manufacturerName = "Google Pixel & Android One",
            matchKeywords = listOf("google", "pixel", "nexus"),
            lockMechanisms = "Google FRP",
            checklistSteps = listOf(
                "Sign in using the primary Google account that was active on the Pixel prior to reset.",
                "Use Google Username Recovery if unsure which @gmail.com or Workspace address was synced.",
                "For Google Workspace (work/school) managed devices, contact your IT administrator for device unlock or wipe approval.",
                "For second-hand devices, the previous owner must complete setup or remove the device from their Google Account."
            ),
            officialSupportTitle = "Google Pixel & Android Help",
            officialSupportUrl = "https://support.google.com/android/answer/9459346",
            secondaryLinkTitle = "Google Account Recovery",
            secondaryLinkUrl = "https://accounts.google.com/signin/recovery"
        ),
        OemRecoveryGuideline(
            id = "samsung",
            manufacturerName = "Samsung Galaxy",
            matchKeywords = listOf("samsung"),
            lockMechanisms = "Google FRP + Samsung Account Reactivation Lock",
            checklistSteps = listOf(
                "Samsung devices may enforce both Google FRP and a separate Samsung Account lock after an untrusted reset.",
                "Verify both your Google credentials and your Samsung Account credentials (if SmartThings Find / Reactivation Lock was enabled).",
                "Do not flash unverified firmware or attempt unofficial OTG exploits—tripping Knox Warranty Void (0x1) permanently disables Samsung Pass and Secure Folder.",
                "Authorized Samsung Service Centers can verify proof of purchase and perform official factory recovery."
            ),
            officialSupportTitle = "Samsung Official Support",
            officialSupportUrl = "https://www.samsung.com/support/",
            secondaryLinkTitle = "Samsung Account Recovery",
            secondaryLinkUrl = "https://account.samsung.com/"
        ),
        OemRecoveryGuideline(
            id = "motorola",
            manufacturerName = "Motorola",
            matchKeywords = listOf("motorola", "moto", "lenovo"),
            lockMechanisms = "Google FRP",
            checklistSteps = listOf(
                "Enter the previously synced Google account email and password on the Verify your account screen.",
                "Motorola's official Software Fix (Rescue and Smart Assistant) updates or restores stock firmware but preserves FRP security state.",
                "Contact Motorola Support with your original proof of purchase and IMEI if you are the original owner and cannot recover the account."
            ),
            officialSupportTitle = "Motorola Official Support",
            officialSupportUrl = "https://en-us.support.motorola.com/"
        ),
        OemRecoveryGuideline(
            id = "xiaomi",
            manufacturerName = "Xiaomi / Redmi / POCO",
            matchKeywords = listOf("xiaomi", "redmi", "poco"),
            lockMechanisms = "Google FRP + Mi Account Find Device",
            checklistSteps = listOf(
                "HyperOS / MIUI devices may display a 'This device is locked' Mi Account screen in addition to Google FRP.",
                "Recover your Mi Account password via phone number or recovery email at account.xiaomi.com.",
                "If locked by Google FRP after clearing Mi Account, sign in with the previously synced Google account or visit an authorized Mi Service Center with your invoice."
            ),
            officialSupportTitle = "Xiaomi Global Support",
            officialSupportUrl = "https://www.mi.com/global/support/",
            secondaryLinkTitle = "Mi Account Recovery",
            secondaryLinkUrl = "https://account.xiaomi.com/"
        ),
        OemRecoveryGuideline(
            id = "oneplus_oppo",
            manufacturerName = "OnePlus / OPPO / realme",
            matchKeywords = listOf("oneplus", "oppo", "realme"),
            lockMechanisms = "Google FRP + HeyTap / OnePlus Account",
            checklistSteps = listOf(
                "Verify whether a HeyTap / OnePlus Account lock screen appears alongside Google FRP verification.",
                "Wait out the 24–72 hour security window if you just reset your Google password.",
                "Bring the original purchase invoice and government ID to an authorized OnePlus or OPPO service center for ownership-verified assistance."
            ),
            officialSupportTitle = "OnePlus Official Support",
            officialSupportUrl = "https://service.oneplus.com/"
        )
    )

    fun sortGuidelinesForDevice(manufacturer: String): List<OemRecoveryGuideline> {
        val normalized = manufacturer.trim().lowercase()
        val matched = oemGuidelines.filter { oem ->
            oem.matchKeywords.any { kw -> normalized.contains(kw) }
        }
        val others = oemGuidelines.filterNot { it in matched }
        return matched + others
    }

    fun isMatchedManufacturer(guideline: OemRecoveryGuideline, manufacturer: String): Boolean {
        val normalized = manufacturer.trim().lowercase()
        return guideline.matchKeywords.any { kw -> normalized.contains(kw) }
    }
}
