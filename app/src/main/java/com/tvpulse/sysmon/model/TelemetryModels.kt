package com.tvpulse.sysmon.model

import androidx.compose.runtime.Immutable

enum class NavSection(val title: String, val shortTitle: String) {
    OVERVIEW("System Overview", "Overview"),
    CPU_THERMAL("CPU & Thermal", "CPU"),
    RAM_STORAGE("RAM & Storage", "Memory"),
    DISPLAY_DOLBY("Display & Dolby", "Display"),
    APPS("Per-App Storage", "Apps"),
    DEVICE_NET("Device & Network", "Device"),
    SPEED_TEST("Network Speed Test", "Speed Test"),
    KEY_REMAPPER("Key Remapper", "Remapper"),
    CAST_REMOTE("Cast & Remote", "Cast & Remote")
}

enum class PollingInterval(val millis: Long, val label: String) {
    FAST_1S(1000L, "1s"),
    NORMAL_2S(2000L, "2s"),
    RELAXED_5S(5000L, "5s")
}

enum class HealthLevel {
    HEALTHY,
    ELEVATED,
    WARNING
}

@Immutable
data class HealthAlert(
    val severity: HealthLevel,
    val title: String,
    val detail: String,
    val targetSection: NavSection
)

@Immutable
data class SystemHealthState(
    val score: Int = 100,
    val level: HealthLevel = HealthLevel.HEALTHY,
    val summaryLabel: String = "Normal Operation",
    val alerts: List<HealthAlert> = emptyList()
)

@Immutable
data class CpuCoreInfo(
    val coreIndex: Int,
    val isOnline: Boolean,
    val currentFreqMhz: Int?,
    val minFreqMhz: Int?,
    val maxFreqMhz: Int?,
    val governor: String?,
    val utilizationPercent: Float?
)

@Immutable
data class ThermalZoneInfo(
    val name: String,
    val tempCelsius: Float
)

@Immutable
data class CpuAndThermalState(
    val overallUtilizationPercent: Float? = null,
    val utilizationHistory: List<Float> = emptyList(),
    val coreCount: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
    val cores: List<CpuCoreInfo> = emptyList(),
    val abis: List<String> = emptyList(),
    val cpuArchitecture: String = "Unknown",
    val cpuHardware: String = "Unknown",
    val cpuFeatures: List<String> = emptyList(),
    val loadAverage1m: String = "N/A",
    val loadAverage5m: String = "N/A",
    val loadAverage15m: String = "N/A",
    val loadAverageRaw: String = "Unavailable",
    val uptimeMillis: Long = 0L,
    val activeUptimeMillis: Long = 0L,
    val thermalStatusLabel: String = "Unknown",
    val thermalStatusLevel: HealthLevel = HealthLevel.HEALTHY,
    val thermalHeadroom: Float? = null,
    val thermalZones: List<ThermalZoneInfo> = emptyList(),
    val sysfsFreqReadable: Boolean = false,
    val sysfsThermalReadable: Boolean = false
)

@Immutable
data class StorageVolumeInfo(
    val name: String,
    val path: String?,
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val usedPercent: Float,
    val isRemovable: Boolean,
    val isEmulated: Boolean,
    val state: String
)

@Immutable
data class MemoryAndStorageState(
    val ramTotalBytes: Long = 0L,
    val ramAvailableBytes: Long = 0L,
    val ramUsedBytes: Long = 0L,
    val ramUsedPercent: Float = 0f,
    val lowMemoryThresholdBytes: Long = 0L,
    val isLowMemory: Boolean = false,
    val cachedBytes: Long? = null,
    val buffersBytes: Long? = null,
    val swapTotalBytes: Long? = null,
    val swapFreeBytes: Long? = null,
    val internalTotalBytes: Long = 0L,
    val internalFreeBytes: Long = 0L,
    val internalAvailableBytes: Long = 0L,
    val internalUsedBytes: Long = 0L,
    val internalUsedPercent: Float = 0f,
    val externalVolumes: List<StorageVolumeInfo> = emptyList()
)

enum class DolbyStreamStatus(val label: String) {
    ACTIVE_DETECTED("Active Stream Detected"),
    MEDIA_ACTIVE_UNVERIFIED("Media Playing (Stream Metadata Sandboxed)"),
    IDLE("Idle — No Active Playback"),
    NOT_SUPPORTED("Not Supported")
}

@Immutable
data class DisplayModeSummary(
    val width: Int,
    val height: Int,
    val refreshRate: Float,
    val isCurrent: Boolean
)

@Immutable
data class AmbientLightState(
    val hasSensor: Boolean = false,
    val lux: Float? = null,
    val conditionLabel: String = "No ambient light sensor on TV"
)

@Immutable
data class DisplayAndDolbyState(
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val refreshRateHz: Float = 0f,
    val densityDpi: Int = 0,
    val isWideColorGamut: Boolean = false,
    val supportedModes: List<DisplayModeSummary> = emptyList(),
    val hdrTypesSupported: List<String> = emptyList(),
    val maxLuminanceNits: Float? = null,
    val maxAvgLuminanceNits: Float? = null,
    val minLuminanceNits: Float? = null,
    val dolbyVisionDisplaySupported: Boolean = false,
    val dolbyVisionDecoderSupported: Boolean = false,
    val dolbyVisionDecoders: List<String> = emptyList(),
    val dolbyStreamStatus: DolbyStreamStatus = DolbyStreamStatus.NOT_SUPPORTED,
    val dolbyStreamDetail: String = "",
    val hdrSdrRatio: Float? = null,
    val systemBrightnessPercent: Int? = null,
    val systemBrightnessRaw: Int? = null,
    val brightnessMode: String = "Unavailable",
    val ambientLight: AmbientLightState = AmbientLightState()
)

@Immutable
data class CodecSummary(
    val name: String,
    val mimeType: String,
    val isHardware: Boolean
)

@Immutable
data class AudioDeviceSummary(
    val name: String,
    val typeLabel: String,
    val encodings: List<String>
)

@Immutable
data class DeviceAndNetworkState(
    val manufacturer: String = "Unknown",
    val brand: String = "Unknown",
    val model: String = "Unknown",
    val device: String = "Unknown",
    val product: String = "Unknown",
    val board: String = "Unknown",
    val hardware: String = "Unknown",
    val socManufacturer: String = "Unavailable",
    val socModel: String = "Unavailable",
    val androidVersion: String = "Unknown",
    val sdkInt: Int = 0,
    val securityPatch: String = "Unknown",
    val buildDisplay: String = "Unknown",
    val fingerprint: String = "Unknown",
    val kernelVersion: String = "Unknown",
    val bootloader: String = "Unknown",
    val isLeanbackDevice: Boolean = false,
    val isGoogleTv: Boolean = false,
    val networkConnected: Boolean = false,
    val networkValidated: Boolean = false,
    val connectionType: String = "Disconnected",
    val interfaceName: String? = null,
    val ipv4Addresses: List<String> = emptyList(),
    val ipv6Addresses: List<String> = emptyList(),
    val dnsServers: List<String> = emptyList(),
    val downstreamKbps: Int? = null,
    val upstreamKbps: Int? = null,
    val wifiLinkSpeedMbps: Int? = null,
    val wifiRssiDbm: Int? = null,
    val wifiFrequencyMhz: Int? = null,
    val wifiSignalQuality: String? = null,
    val videoDecoders: List<CodecSummary> = emptyList(),
    val audioOutputs: List<AudioDeviceSummary> = emptyList()
)

enum class AppFilter(val label: String) {
    USER_SIDELOADED("User & Sideloaded"),
    SYSTEM("System Apps"),
    ALL("All Apps")
}

enum class AppSort(val label: String) {
    TOTAL_SIZE("Largest Total"),
    CACHE_SIZE("Largest Cache"),
    NAME("Name A–Z")
}

@Immutable
data class AppStorageEntry(
    val packageName: String,
    val label: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val isUpdatedSystemApp: Boolean,
    val installerLabel: String,
    val apkBytes: Long,
    val dataBytes: Long?,
    val cacheBytes: Long?,
    val totalBytes: Long,
    val statsRestricted: Boolean
)

@Immutable
data class AppStorageState(
    val hasUsageAccess: Boolean = false,
    val isLoading: Boolean = true,
    val filter: AppFilter = AppFilter.USER_SIDELOADED,
    val sort: AppSort = AppSort.TOTAL_SIZE,
    val allApps: List<AppStorageEntry> = emptyList(),
    val visibleApps: List<AppStorageEntry> = emptyList(),
    val totalMeasuredBytes: Long = 0L,
    val totalReclaimableCacheBytes: Long = 0L,
    val userAppsCount: Int = 0,
    val systemAppsCount: Int = 0,
    val errorMessage: String? = null
)

@Immutable
data class TVPulseUiState(
    val selectedSection: NavSection = NavSection.OVERVIEW,
    val pollingInterval: PollingInterval = PollingInterval.NORMAL_2S,
    val isPollingPaused: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L,
    val cpuAndThermal: CpuAndThermalState = CpuAndThermalState(),
    val memoryAndStorage: MemoryAndStorageState = MemoryAndStorageState(),
    val displayAndDolby: DisplayAndDolbyState = DisplayAndDolbyState(),
    val deviceAndNetwork: DeviceAndNetworkState = DeviceAndNetworkState(),
    val appStorage: AppStorageState = AppStorageState(),
    val health: SystemHealthState = SystemHealthState(),
    val speedTest: SpeedTestState = SpeedTestState()
)

@Immutable
data class SpeedTestState(
    val running: Boolean = false,
    val phase: String = "Ready",
    val latencyMs: Long? = null,
    val jitterMs: Long? = null,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val error: String? = null
)
