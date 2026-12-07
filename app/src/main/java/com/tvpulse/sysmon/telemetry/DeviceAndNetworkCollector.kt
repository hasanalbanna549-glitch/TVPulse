package com.tvpulse.sysmon.telemetry

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.tvpulse.sysmon.model.AudioDeviceSummary
import com.tvpulse.sysmon.model.CodecSummary
import com.tvpulse.sysmon.model.DeviceAndNetworkState
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

class DeviceAndNetworkCollector(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val staticIdentity: StaticDeviceIdentity by lazy { readStaticIdentity() }
    private val staticCodecs: List<CodecSummary> by lazy { readKeyVideoDecoders() }

    private data class StaticDeviceIdentity(
        val socManufacturer: String,
        val socModel: String,
        val kernelVersion: String,
        val isLeanback: Boolean,
        val isGoogleTv: Boolean
    )

    fun collect(): DeviceAndNetworkState {
        val net = readNetworkInfo()
        val audioOutputs = readAudioOutputs()

        return DeviceAndNetworkState(
            manufacturer = Build.MANUFACTURER ?: "Unknown",
            brand = Build.BRAND ?: "Unknown",
            model = Build.MODEL ?: "Unknown",
            device = Build.DEVICE ?: "Unknown",
            product = Build.PRODUCT ?: "Unknown",
            board = Build.BOARD ?: "Unknown",
            hardware = Build.HARDWARE ?: "Unknown",
            socManufacturer = staticIdentity.socManufacturer,
            socModel = staticIdentity.socModel,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH ?: "Unknown",
            buildDisplay = Build.DISPLAY ?: "Unknown",
            fingerprint = Build.FINGERPRINT ?: "Unknown",
            kernelVersion = staticIdentity.kernelVersion,
            bootloader = Build.BOOTLOADER ?: "Unknown",
            isLeanbackDevice = staticIdentity.isLeanback,
            isGoogleTv = staticIdentity.isGoogleTv,
            networkConnected = net.connected,
            networkValidated = net.validated,
            connectionType = net.connectionType,
            interfaceName = net.interfaceName,
            ipv4Addresses = net.ipv4,
            ipv6Addresses = net.ipv6,
            dnsServers = net.dnsServers,
            downstreamKbps = net.downstreamKbps,
            upstreamKbps = net.upstreamKbps,
            wifiLinkSpeedMbps = net.wifiLinkSpeedMbps,
            wifiRssiDbm = net.wifiRssiDbm,
            wifiFrequencyMhz = net.wifiFrequencyMhz,
            wifiSignalQuality = net.wifiSignalQuality,
            videoDecoders = staticCodecs,
            audioOutputs = audioOutputs
        )
    }

    private fun readStaticIdentity(): StaticDeviceIdentity {
        val socMfg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.takeIf { it != Build.UNKNOWN && it.isNotBlank() } ?: "Unavailable"
        } else {
            "Requires Android 12+"
        }
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it != Build.UNKNOWN && it.isNotBlank() } ?: "Unavailable"
        } else {
            Build.HARDWARE ?: "Unavailable"
        }

        val osVer = System.getProperty("os.version")
        val procVersion = Formatters.safeReadFileText("/proc/version")
        val kernel = when {
            !procVersion.isNullOrBlank() -> procVersion.substringBefore(" (").ifBlank { osVer ?: "Unknown" }
            !osVer.isNullOrBlank() -> osVer
            else -> "Unknown"
        }

        val pm = context.packageManager
        val isLeanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val isGoogleTv = pm.hasSystemFeature("com.google.android.tv") ||
            isPackageInstalled(pm, "com.google.android.apps.tv.launcherx")

        return StaticDeviceIdentity(
            socManufacturer = socMfg,
            socModel = socModel,
            kernelVersion = kernel,
            isLeanback = isLeanback,
            isGoogleTv = isGoogleTv
        )
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private data class NetSnapshot(
        val connected: Boolean,
        val validated: Boolean,
        val connectionType: String,
        val interfaceName: String?,
        val ipv4: List<String>,
        val ipv6: List<String>,
        val dnsServers: List<String>,
        val downstreamKbps: Int?,
        val upstreamKbps: Int?,
        val wifiLinkSpeedMbps: Int?,
        val wifiRssiDbm: Int?,
        val wifiFrequencyMhz: Int?,
        val wifiSignalQuality: String?
    )

    private fun readNetworkInfo(): NetSnapshot {
        val cm = connectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val linkProps = if (activeNetwork != null) cm.getLinkProperties(activeNetwork) else null

        if (activeNetwork == null || caps == null) {
            val fallbackIps = readFallbackInterfaceIps()
            return NetSnapshot(
                connected = false,
                validated = false,
                connectionType = "Disconnected",
                interfaceName = null,
                ipv4 = fallbackIps.first,
                ipv6 = fallbackIps.second,
                dnsServers = emptyList(),
                downstreamKbps = null,
                upstreamKbps = null,
                wifiLinkSpeedMbps = null,
                wifiRssiDbm = null,
                wifiFrequencyMhz = null,
                wifiSignalQuality = null
            )
        }

        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

        val typeLabel = buildList {
            if (isEthernet) add("Ethernet")
            if (isWifi) add("Wi-Fi")
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("Cellular")
            if (isVpn) add("VPN")
        }.ifEmpty { listOf("Other") }.joinToString(" + ")

        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        val ipv4List = mutableListOf<String>()
        val ipv6List = mutableListOf<String>()
        linkProps?.linkAddresses?.forEach { linkAddr ->
            val addr = linkAddr.address
            val host = addr.hostAddress ?: return@forEach
            when (addr) {
                is Inet4Address -> ipv4List.add(host)
                is Inet6Address -> if (!addr.isLinkLocalAddress) {
                    ipv6List.add(host.substringBefore('%'))
                }
            }
        }
        if (ipv4List.isEmpty() && ipv6List.isEmpty()) {
            val fallback = readFallbackInterfaceIps()
            ipv4List.addAll(fallback.first)
            ipv6List.addAll(fallback.second)
        }

        val dns = linkProps?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()

        var linkSpeed: Int? = null
        var rssi: Int? = null
        var freq: Int? = null
        var signalQuality: String? = null

        if (isWifi) {
            val wifiInfo: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps.transportInfo as? WifiInfo ?: safeLegacyWifiInfo()
            } else {
                safeLegacyWifiInfo()
            }
            if (wifiInfo != null) {
                linkSpeed = wifiInfo.linkSpeed.takeIf { it > 0 }
                rssi = wifiInfo.rssi.takeIf { it > -127 && it < 0 }
                freq = wifiInfo.frequency.takeIf { it > 0 }
                signalQuality = rssi?.let { classifyRssi(it) }
            }
        }

        return NetSnapshot(
            connected = true,
            validated = validated,
            connectionType = typeLabel,
            interfaceName = linkProps?.interfaceName,
            ipv4 = ipv4List,
            ipv6 = ipv6List,
            dnsServers = dns,
            downstreamKbps = caps.linkDownstreamBandwidthKbps.takeIf { it > 0 },
            upstreamKbps = caps.linkUpstreamBandwidthKbps.takeIf { it > 0 },
            wifiLinkSpeedMbps = linkSpeed,
            wifiRssiDbm = rssi,
            wifiFrequencyMhz = freq,
            wifiSignalQuality = signalQuality
        )
    }

    @Suppress("DEPRECATION")
    private fun safeLegacyWifiInfo(): WifiInfo? {
        return try {
            wifiManager?.connectionInfo
        } catch (_: Throwable) {
            null
        }
    }

    private fun readFallbackInterfaceIps(): Pair<List<String>, List<String>> {
        val v4 = mutableListOf<String>()
        val v6 = mutableListOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return v4 to v6
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    val host = addr.hostAddress ?: continue
                    if (addr is Inet4Address) {
                        v4.add(host)
                    } else if (addr is Inet6Address && !addr.isLinkLocalAddress) {
                        v6.add(host.substringBefore('%'))
                    }
                }
            }
        } catch (_: Throwable) {
            // Safe fallback
        }
        return v4 to v6
    }

    private fun classifyRssi(rssi: Int): String {
        return when {
            rssi >= -55 -> "Excellent ($rssi dBm)"
            rssi >= -67 -> "Good ($rssi dBm)"
            rssi >= -75 -> "Fair ($rssi dBm)"
            else -> "Weak ($rssi dBm)"
        }
    }

    private fun readKeyVideoDecoders(): List<CodecSummary> {
        val interestingMimes = setOf(
            "video/av01",
            "video/hevc",
            "video/dolby-vision",
            "video/x-vnd.on2.vp9",
            "video/avc"
        )
        return try {
            val list = MediaCodecList(MediaCodecList.ALL_CODECS)
            val result = mutableListOf<CodecSummary>()
            for (info in list.codecInfos) {
                if (info.isEncoder) continue
                val matchedMime = info.supportedTypes.firstOrNull { it.lowercase() in interestingMimes }
                    ?: continue
                val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isHardwareAccelerated
                } else {
                    !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                        !info.name.startsWith("c2.android.", ignoreCase = true)
                }
                result.add(
                    CodecSummary(
                        name = info.name,
                        mimeType = formatMimeLabel(matchedMime),
                        isHardware = isHw
                    )
                )
            }
            result.sortedWith(
                compareByDescending<CodecSummary> { it.isHardware }
                    .thenBy { it.mimeType }
                    .thenBy { it.name }
            ).take(16)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun formatMimeLabel(mime: String): String {
        return when (mime.lowercase()) {
            "video/av01" -> "AV1"
            "video/hevc" -> "HEVC (H.265)"
            "video/dolby-vision" -> "Dolby Vision"
            "video/x-vnd.on2.vp9" -> "VP9"
            "video/avc" -> "H.264 (AVC)"
            else -> mime
        }
    }

    private fun readAudioOutputs(): List<AudioDeviceSummary> {
        val manager = audioManager ?: return emptyList()
        return try {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .map { device ->
                    val typeLabel = mapAudioDeviceType(device.type)
                    val encodings = device.encodings.map { mapAudioEncoding(it) }.distinct()
                    AudioDeviceSummary(
                        name = device.productName?.toString()?.ifBlank { typeLabel } ?: typeLabel,
                        typeLabel = typeLabel,
                        encodings = encodings
                    )
                }
                .distinctBy { "${it.typeLabel}:${it.name}:${it.encodings.joinToString()}" }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun mapAudioDeviceType(type: Int): String {
        return when (type) {
            AudioDeviceInfo.TYPE_HDMI -> "HDMI"
            AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI ARC"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "TV Speaker"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
            AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Optical / SPDIF"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "3.5mm Audio"
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    type == AudioDeviceInfo.TYPE_HDMI_EARC
                ) {
                    "HDMI eARC"
                } else {
                    "Output ($type)"
                }
            }
        }
    }

    private fun mapAudioEncoding(encoding: Int): String {
        return when (encoding) {
            AudioFormat.ENCODING_PCM_16BIT -> "PCM 16-bit"
            AudioFormat.ENCODING_PCM_FLOAT -> "PCM Float"
            AudioFormat.ENCODING_AC3 -> "Dolby Digital (AC-3)"
            AudioFormat.ENCODING_E_AC3 -> "Dolby Digital Plus (E-AC-3)"
            AudioFormat.ENCODING_DOLBY_TRUEHD -> "Dolby TrueHD"
            AudioFormat.ENCODING_DTS -> "DTS"
            AudioFormat.ENCODING_DTS_HD -> "DTS-HD"
            else -> {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                        encoding == AudioFormat.ENCODING_E_AC3_JOC -> "Dolby Atmos (E-AC-3 JOC)"
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        encoding == AudioFormat.ENCODING_DOLBY_MAT -> "Dolby MAT (Atmos)"
                    else -> "Fmt($encoding)"
                }
            }
        }
    }
}
