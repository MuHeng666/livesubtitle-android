package com.livesubtitle.app.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.livesubtitle.app.core.NetworkMode

/**
 * 网络模式判定。
 * AUTO: 有网走云端，无网走离线
 * DOMESTIC: 只允许国内直连端点
 * VPN: 允许任意端点（用户自行配置代理/VPN）
 * OFFLINE: 强制离线，不发任何网络请求
 */
class NetworkManager(private val context: Context) {
    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun shouldUseCloud(mode: NetworkMode): Boolean = when (mode) {
        NetworkMode.OFFLINE -> false
        NetworkMode.DOMESTIC -> isOnline()
        NetworkMode.VPN -> isOnline()
        NetworkMode.AUTO -> isOnline()
    }
}
