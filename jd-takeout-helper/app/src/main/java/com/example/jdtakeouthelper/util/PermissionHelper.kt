package com.example.jdtakeouthelper.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import com.example.jdtakeouthelper.service.ScreenCaptureAccessibilityService

object PermissionHelper {

    fun hasOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = "${context.packageName}/${ScreenCaptureAccessibilityService::class.java.name}"
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun getRestrictedTip(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return when (Build.MANUFACTURER.lowercase()) {
            "xiaomi", "redmi", "poco" ->
                "小米/红米机型若提示受限设置：点「应用信息」→ 右上角「⋮」→ 允许受限设置，再开启无障碍。"
            "samsung" ->
                "三星机型若提示受限设置：点「应用信息」→ 右上角「⋮」→ 允许受限设置，再开启无障碍。"
            "oppo", "realme", "oneplus" ->
                "OPPO/一加机型若无法开启：点「应用信息」→ 右上角「⋮」→ 允许受限设置。"
            else -> null
        }
    }
}
