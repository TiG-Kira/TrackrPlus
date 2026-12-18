package com.trackr.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import com.trackr.core.model.TransitCodeProvider

/**
 * 乘车码唤醒与应用跳转工具类（支持支付宝乘车码与云闪付乘车码）
 */
object TransitCodeHelper {

    const val PACKAGE_ALIPAY = "com.eg.android.AlipayGphone"
    const val PACKAGE_UNIONPAY = "com.unionpay"
    const val PACKAGE_DIDI = "com.sdu.didi.psnger"

    // 滴滴出行乘客端可能的包名（国内版为主；其他渠道版本兼容）
    private val DIDI_PACKAGES = listOf(
        PACKAGE_DIDI,
        "com.didi.passenger",
        "com.didiglobal.passenger",
    )

    // 支付宝乘车码通用 Scheme（系统级秒开）
    const val SCHEME_ALIPAY_TRANSIT = "alipays://platformapi/startapp?appId=200011235"

    // 云闪付全国通用乘车码 Scheme（基于全国通用版 rnhtmlridingcode 路由，避免地区限定）
    const val SCHEME_UNIONPAY_TRANSIT = "upwallet://rn/rnhtmlridingcode"

    // 滴滴出行乘车码：优先尝试直达乘车码页的 Deeplink，均无法解析时回退为打开滴滴出行首页
    private val DIDI_TRANSIT_CANDIDATES = listOf(
        "didipasnger://transitcode",
        "diditaxi://transitcode",
        "didipasnger://transit_code",
    )

    /**
     * 根据渠道打开乘车码
     */
    fun openTransitCode(context: Context, provider: TransitCodeProvider): Boolean {
        return when (provider) {
            TransitCodeProvider.ALIPAY -> openAlipayTransitCode(context)
            TransitCodeProvider.UNIONPAY -> openUnionPayTransitCode(context)
            TransitCodeProvider.DIDI -> openDidiTransitCode(context)
            TransitCodeProvider.ASK_ALWAYS -> false
        }
    }

    /**
     * 唤起支付宝乘车码（系统级支持全局 Scheme 直达）
     */
    fun openAlipayTransitCode(context: Context): Boolean {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SCHEME_ALIPAY_TRANSIT)).apply {
                setPackage(PACKAGE_ALIPAY)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (_: Exception) {
            // 降级尝试：不限 package 直接打开
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(SCHEME_ALIPAY_TRANSIT)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                return true
            } catch (_: Exception) {
                // 再次降级：直接打开支付宝 App 主页
                val launchIntent = context.packageManager.getLaunchIntentForPackage(PACKAGE_ALIPAY)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    Toast.makeText(context, "已打开支付宝，请在首页使用乘车码", Toast.LENGTH_SHORT).show()
                    return true
                } else {
                    Toast.makeText(context, "未安装支付宝，无法打开乘车码", Toast.LENGTH_SHORT).show()
                    return false
                }
            }
        }
    }

    /**
     * 唤起云闪付乘车码（全国通用版直达）
     */
    fun openUnionPayTransitCode(context: Context): Boolean {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SCHEME_UNIONPAY_TRANSIT)).apply {
                setPackage(PACKAGE_UNIONPAY)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (_: Exception) {
            // 降级尝试：不限定 package 直接调用系统解析
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(SCHEME_UNIONPAY_TRANSIT)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                return true
            } catch (_: Exception) {
                // 降级尝试：若 Scheme 无法直接拉起，尝试直接打开云闪付 App
                val launchIntent = context.packageManager.getLaunchIntentForPackage(PACKAGE_UNIONPAY)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    Toast.makeText(context, "已打开云闪付，请在首页使用乘车码", Toast.LENGTH_SHORT).show()
                    return true
                } else {
                    Toast.makeText(context, "未安装云闪付客户端，无法打开乘车码", Toast.LENGTH_SHORT).show()
                    return false
                }
            }
        }
    }

    /**
     * 检查是否安装了支付宝
     */
    fun isAlipayInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(PACKAGE_ALIPAY, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * 检查是否安装了云闪付
     */
    fun isUnionPayInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(PACKAGE_UNIONPAY, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * 唤起滴滴出行乘车码：逐个尝试可直达乘车码页的 Deeplink（需能解析到已安装的滴滴出行），
     * 全部不可用时打开滴滴出行主界面（乘车码入口在首页右上角）。
     */
    fun openDidiTransitCode(context: Context): Boolean {
        val installed = installedDidiPackage(context)
        if (installed == null) {
            Toast.makeText(context, "未安装滴滴出行，无法打开乘车码", Toast.LENGTH_SHORT).show()
            return false
        }
        for (uri in DIDI_TRANSIT_CANDIDATES) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                    setPackage(installed)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Exception) {
                // 继续尝试下一个候选
            }
        }
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(installed)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                Toast.makeText(context, "已打开滴滴出行，请在首页使用乘车码", Toast.LENGTH_SHORT).show()
                true
            } else {
                Toast.makeText(context, "未安装滴滴出行，无法打开乘车码", Toast.LENGTH_SHORT).show()
                false
            }
        } catch (_: Exception) {
            Toast.makeText(context, "无法打开滴滴出行", Toast.LENGTH_SHORT).show()
            false
        }
    }

    /**
     * 检查是否安装了滴滴出行（Android 11+ 需在 Manifest 的 queries 中声明包名才查得到）
     */
    fun isDidiInstalled(context: Context): Boolean = installedDidiPackage(context) != null

    /** 已安装的滴滴出行包名；没装返回 null */
    private fun installedDidiPackage(context: Context): String? {
        val pm = context.packageManager
        for (pkg in DIDI_PACKAGES) {
            try {
                pm.getPackageInfo(pkg, 0)
                return pkg
            } catch (_: PackageManager.NameNotFoundException) {
                // 尝试下一个包名
            }
        }
        return null
    }
}
