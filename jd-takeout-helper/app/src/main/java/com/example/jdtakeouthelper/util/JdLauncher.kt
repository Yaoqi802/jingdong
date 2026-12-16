package com.example.jdtakeouthelper.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object JdLauncher {

    private const val JD_PACKAGE_NAME = "com.jingdong.app.mall"

    fun openJdAppOnly(context: Context) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(JD_PACKAGE_NAME)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            Toast.makeText(context, "未检测到京东 App，正在打开网页版", Toast.LENGTH_SHORT).show()
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://m.jd.com"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(webIntent) }
        }
    }

    fun openJdMiaosong(context: Context, keyword: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("jd_search_keyword", keyword))

        Toast.makeText(
            context,
            "已复制「$keyword」，正在跳转京东（直接粘贴搜索下单）",
            Toast.LENGTH_LONG
        ).show()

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

        val launchIntent = context.packageManager.getLaunchIntentForPackage(JD_PACKAGE_NAME)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return
        }

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://so.m.jd.com/ware/search.action?keyword=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(webIntent) }
    }
}
