package com.example.jdtakeouthelper.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object JdLauncher {

    private const val JD_PACKAGE_NAME = "com.jingdong.app.mall"

    /**
     * 复制商铺/菜品名称并尝试唤起手机上的京东 App（未安装则打开京东秒送网页版）
     */
    fun openJdMiaosong(context: Context, keyword: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("jd_search_keyword", keyword))

        Toast.makeText(
            context,
            "已复制「$keyword」，正在跳转京东秒送（直接粘贴搜索即可）",
            Toast.LENGTH_LONG
        ).show()

        // 1. 优先尝试通过京东 App Scheme 唤起搜索/首页
        val encoded = Uri.encode(keyword)
        val deepLinkUri = Uri.parse(
            "openapp.jdmobile://virtual?params=%7B%22category%22%3A%22jump%22%2C%22des%22%3A%22productList%22%2C%22keyWord%22%3A%22$encoded%22%7D"
        )
        val schemeIntent = Intent(Intent.ACTION_VIEW, deepLinkUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launchedScheme = runCatching {
            context.startActivity(schemeIntent)
            true
        }.getOrDefault(false)

        if (launchedScheme) return

        // 2. 次选：直接启动已安装的京东 App
        val launchIntent = context.packageManager.getLaunchIntentForPackage(JD_PACKAGE_NAME)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return
        }

        // 3. 兜底：打开浏览器搜索页
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://so.m.jd.com/ware/search.action?keyword=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(webIntent) }
    }
}
