package com.example.jdtakeouthelper.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * 只读屏幕文字识别服务：仅在用户开启悬浮窗采集时读取京东界面可见文字，不执行任何点击/手势操作
 */
class ScreenCaptureAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastAutoCaptureTime = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!autoCaptureEnabled) return
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg != "com.jingdong.app.mall") return

        val now = System.currentTimeMillis()
        if (now - lastAutoCaptureTime < 1800L) return
        lastAutoCaptureTime = now

        handler.postDelayed({
            val texts = captureVisibleTexts()
            if (texts.isNotEmpty()) {
                onAutoTextsCaptured?.invoke(texts)
            }
        }, 400L)
    }

    override fun onInterrupt() {
        // no-op
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun captureVisibleTexts(): List<String> {
        val root = rootInActiveWindow ?: return emptyList()
        val collected = mutableListOf<String>()
        traverse(root, collected)
        return collected
    }

    private fun traverse(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (node == null) return
        val text = node.text?.toString()?.trim()
        if (!text.isNullOrEmpty()) out.add(text)
        val desc = node.contentDescription?.toString()?.trim()
        if (!desc.isNullOrEmpty() && desc != text) out.add(desc)
        for (i in 0 until node.childCount) {
            traverse(node.getChild(i), out)
        }
    }

    companion object {
        @Volatile
        var instance: ScreenCaptureAccessibilityService? = null

        @Volatile
        var autoCaptureEnabled: Boolean = false

        var onAutoTextsCaptured: ((List<String>) -> Unit)? = null
    }
}
