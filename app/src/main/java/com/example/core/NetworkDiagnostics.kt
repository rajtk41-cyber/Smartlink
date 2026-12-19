package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

data class NetworkSnapshot(
    val connected: Boolean = false,
    val transportLabel: String = "Offline",
    val vpnActive: Boolean = false,
    val metered: Boolean = false,
    val availableMemoryMb: Int = 512,
    val totalMemoryMb: Int = 4096,
    val lowMemoryFlag: Boolean = false,
    val lastPingMs: Int? = null
)

object NetworkDiagnostics {
    private val pingClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    fun readSnapshot(context: Context, lastPingMs: Int? = null): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }

        val vpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val metered = cm?.isActiveNetworkMetered == true

        val transportLabel = when {
            caps == null -> "Offline"
            vpnActive && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi + VPN"
            vpnActive && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular + VPN"
            vpnActive -> "VPN Tunnel"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availMb = (memInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(1)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1)

        return NetworkSnapshot(
            connected = connected,
            transportLabel = transportLabel,
            vpnActive = vpnActive,
            metered = metered,
            availableMemoryMb = availMb,
            totalMemoryMb = totalMb,
            lowMemoryFlag = memInfo.lowMemory,
            lastPingMs = lastPingMs
        )
    }

    suspend fun measureHttpsLatency(url: String = "https://www.google.com/generate_204"): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(url).head().build()
                val start = System.nanoTime()
                pingClient.newCall(request).execute().use { response ->
                    val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
                    if (response.isSuccessful || response.code in 200..399) {
                        Result.success(elapsedMs)
                    } else {
                        Result.success(elapsedMs)
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun measureEndpointTcpLatency(host: String, port: Int): Result<Int> =
        withContext(Dispatchers.IO) {
            val cleanHost = host.trim()
            if (cleanHost.isBlank() || port !in 1..65535) {
                return@withContext Result.failure(IllegalArgumentException("Invalid host or port"))
            }
            val start = System.nanoTime()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(cleanHost, port), 3500)
                }
                val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
                Result.success(elapsedMs)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
