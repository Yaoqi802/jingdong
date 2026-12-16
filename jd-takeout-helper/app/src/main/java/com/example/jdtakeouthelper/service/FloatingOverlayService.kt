package com.example.jdtakeouthelper.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.jdtakeouthelper.MainActivity
import com.example.jdtakeouthelper.data.LocalStorage
import com.example.jdtakeouthelper.engine.DealCalculator
import com.example.jdtakeouthelper.engine.JdScreenParser
import kotlin.math.abs

class FloatingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var layoutParams: WindowManager.LayoutParams
    private lateinit var storage: LocalStorage
    private var rootView: LinearLayout? = null
    private var isExpanded = true
    private var lastStatus = "打开京东券包或秒送页后点「采集本页」"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        storage = LocalStorage(applicationContext)
        startForegroundCompat()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        ScreenCaptureAccessibilityService.onAutoTextsCaptured = { texts ->
            val parsed = JdScreenParser.parse(texts)
            if (parsed.coupons.isNotEmpty() || parsed.stores.isNotEmpty() || parsed.detectedMonthlyCount != null) {
                val summary = storage.mergeParsedScreenData(parsed)
                if (summary.startsWith("采集成功")) {
                    lastStatus = summary
                    rootView?.post { renderUi() }
                }
            }
        }

        showFloatingWindow()
    }

    private fun startForegroundCompat() {
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun showFloatingWindow() {
        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 260
        }

        rootView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        renderUi()
        attachDragListener(rootView!!)
        windowManager.addView(rootView, layoutParams)
    }

    private fun renderUi() {
        val container = rootView ?: return
        container.removeAllViews()

        val deals = DealCalculator.rankAllDeals(
            stores = storage.loadStores(),
            coupons = storage.loadCoupons(),
            monthlyCard = storage.loadMonthlyCard(),
            onlyQualified = true
        )
        val best = deals.firstOrNull()

        if (!isExpanded) {
            container.setPadding(24, 14, 24, 14)
            container.background = GradientDrawable().apply {
                setColor(Color.parseColor("#E6E1251B"))
                cornerRadius = 56f
            }
            val pill = TextView(this).apply {
                text = if (best != null) "省钱 ¥${DealCalculator.trimZero(best.finalPrice)}" else "省钱浮窗"
                setTextColor(Color.WHITE)
                textSize = 13f
            }
            container.addView(pill)
            return
        }

        // 展开态紧凑卡片
        container.setPadding(24, 18, 24, 18)
        container.background = GradientDrawable().apply {
            setColor(Color.parseColor("#F21C1E26"))
            cornerRadius = 28f
        }

        val header = TextView(this).apply {
            text = "秒送实时比价（点击拖动）"
            setTextColor(Color.parseColor("#FFD633"))
            textSize = 13f
        }
        container.addView(header)

        val statusTv = TextView(this).apply {
            text = lastStatus
            setTextColor(Color.parseColor("#D1D5DB"))
            textSize = 11f
            setPadding(0, 6, 0, 8)
            maxWidth = 620
        }
        container.addView(statusTv)

        if (deals.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "暂无达起送菜品，请浏览京东后点采集"
                setTextColor(Color.WHITE)
                textSize = 12f
            }
            container.addView(emptyTv)
        } else {
            deals.take(3).forEachIndexed { idx, d ->
                val row = TextView(this).apply {
                    text = "${idx + 1}. ¥${DealCalculator.trimZero(d.finalPrice)}  ${d.store.name.take(7)}·${d.dish.name.take(8)}"
                    setTextColor(if (idx == 0) Color.parseColor("#6EE7B7") else Color.WHITE)
                    textSize = 12f
                    setPadding(0, 2, 0, 2)
                }
                container.addView(row)
            }
        }

        // 操作按钮行
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 0)
        }

        btnRow.addView(makeBtn("采集本页", "#E1251B") { captureCurrentScreenNow() })
        btnRow.addView(
            makeBtn(
                if (ScreenCaptureAccessibilityService.autoCaptureEnabled) "自动:开" else "自动:关",
                if (ScreenCaptureAccessibilityService.autoCaptureEnabled) "#1F7A5A" else "#374151"
            ) {
                ScreenCaptureAccessibilityService.autoCaptureEnabled =
                    !ScreenCaptureAccessibilityService.autoCaptureEnabled
                renderUi()
            }
        )
        btnRow.addView(makeBtn("回App", "#374151") {
            val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        })
        btnRow.addView(makeBtn("收起", "#374151") {
            isExpanded = false
            renderUi()
        })
        btnRow.addView(makeBtn("关闭", "#4B5563") { stopSelf() })

        container.addView(btnRow)
    }

    private fun captureCurrentScreenNow() {
        val svc = ScreenCaptureAccessibilityService.instance
        if (svc == null) {
            Toast.makeText(this, "请先在系统设置中开启“秒送省钱助手”无障碍只读服务", Toast.LENGTH_LONG).show()
            return
        }
        val texts = svc.captureVisibleTexts()
        val parsed = JdScreenParser.parse(texts)
        val summary = storage.mergeParsedScreenData(parsed)
        lastStatus = summary
        Toast.makeText(this, summary, Toast.LENGTH_SHORT).show()
        renderUi()
    }

    private fun makeBtn(label: String, bgHex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            setTextColor(Color.WHITE)
            setPadding(14, 6, 14, 6)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 14f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 8
            }
            setOnClickListener { onClick() }
        }
    }

    private fun attachDragListener(view: View) {
        var initX = 0
        var initY = 0
        var downX = 0f
        var downY = 0f

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = layoutParams.x
                    initY = layoutParams.y
                    downX = event.rawX
                    downY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    layoutParams.x = initX + (event.rawX - downX).toInt()
                    layoutParams.y = initY + (event.rawY - downY).toInt()
                    windowManager.updateViewLayout(view, layoutParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val isClick = abs(event.rawX - downX) < 12 && abs(event.rawY - downY) < 12
                    if (isClick && !isExpanded) {
                        isExpanded = true
                        renderUi()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun createNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "秒送比价悬浮窗", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("秒送省钱悬浮窗运行中")
            .setContentText("在京东页面点击「采集本页」即可更新最低价排序")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        isRunning = false
        ScreenCaptureAccessibilityService.onAutoTextsCaptured = null
        ScreenCaptureAccessibilityService.autoCaptureEnabled = false
        rootView?.let { runCatching { windowManager.removeView(it) } }
        rootView = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "floating_miaosong_channel"
        private const val NOTIFICATION_ID = 2001

        @Volatile
        var isRunning: Boolean = false
    }
}
