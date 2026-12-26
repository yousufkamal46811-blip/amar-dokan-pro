package com.example.data

import android.content.Context

class PreferencesManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "amar_dokan_pro_prefs"
        private const val K_SHOP_NAME = "shop_name"
        private const val K_SHOP_PHONE = "shop_phone"
        private const val K_SHOP_ADDRESS = "shop_address"
        private const val K_GEMINI_KEY = "gemini_api_key"
        private const val K_LOCK_ENABLED = "app_lock_enabled"
        private const val K_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val K_OWNER_PIN = "owner_pin"
        private const val K_STAFF_MODE = "staff_mode"
        private const val K_PRINTER_MAC = "printer_mac"
        private const val K_PRINTER_NAME = "printer_name"
        private const val K_PRINTER_WIDTH = "printer_width_mm"
        private const val K_SYNC_ENABLED = "cloud_sync_enabled"
        private const val K_SHOP_SYNC_ID = "shop_sync_id"
    }

    fun loadSettings(): ShopSettings = ShopSettings(
        shopName = prefs.getString(K_SHOP_NAME, "আমার দোকান প্রো") ?: "আমার দোকান প্রো",
        shopPhone = prefs.getString(K_SHOP_PHONE, "") ?: "",
        shopAddress = prefs.getString(K_SHOP_ADDRESS, "") ?: "",
        geminiApiKey = prefs.getString(K_GEMINI_KEY, "") ?: "",
        appLockEnabled = prefs.getBoolean(K_LOCK_ENABLED, false),
        biometricEnabled = prefs.getBoolean(K_BIOMETRIC_ENABLED, false),
        ownerPin = prefs.getString(K_OWNER_PIN, "1234") ?: "1234",
        staffMode = prefs.getBoolean(K_STAFF_MODE, false),
        printerMac = prefs.getString(K_PRINTER_MAC, "") ?: "",
        printerName = prefs.getString(K_PRINTER_NAME, "") ?: "",
        printerWidthMm = prefs.getInt(K_PRINTER_WIDTH, 58),
        syncEnabled = prefs.getBoolean(K_SYNC_ENABLED, false),
        shopSyncId = prefs.getString(K_SHOP_SYNC_ID, "") ?: ""
    )

    fun saveSettings(settings: ShopSettings) {
        prefs.edit()
            .putString(K_SHOP_NAME, settings.shopName.trim().ifEmpty { "আমার দোকান প্রো" })
            .putString(K_SHOP_PHONE, settings.shopPhone.trim())
            .putString(K_SHOP_ADDRESS, settings.shopAddress.trim())
            .putString(K_GEMINI_KEY, settings.geminiApiKey.trim())
            .putBoolean(K_LOCK_ENABLED, settings.appLockEnabled)
            .putBoolean(K_BIOMETRIC_ENABLED, settings.biometricEnabled)
            .putString(K_OWNER_PIN, settings.ownerPin.trim().ifEmpty { "1234" })
            .putBoolean(K_STAFF_MODE, settings.staffMode)
            .putString(K_PRINTER_MAC, settings.printerMac.trim())
            .putString(K_PRINTER_NAME, settings.printerName.trim())
            .putInt(K_PRINTER_WIDTH, if (settings.printerWidthMm == 80) 80 else 58)
            .putBoolean(K_SYNC_ENABLED, settings.syncEnabled)
            .putString(K_SHOP_SYNC_ID, settings.shopSyncId.trim())
            .apply()
    }

    fun getGeminiApiKey(): String = prefs.getString(K_GEMINI_KEY, "")?.trim().orEmpty()
}
