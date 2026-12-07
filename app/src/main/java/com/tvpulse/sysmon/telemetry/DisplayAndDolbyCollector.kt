package com.tvpulse.sysmon.telemetry

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import com.tvpulse.sysmon.model.AmbientLightState
import com.tvpulse.sysmon.model.DisplayAndDolbyState
import com.tvpulse.sysmon.model.DisplayModeSummary
import com.tvpulse.sysmon.model.DolbyStreamStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale
import kotlin.math.roundToInt

class DisplayAndDolbyCollector(private val context: Context) {

    private val displayManager =
        context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val dolbyDecodersCached: List<String> by lazy { detectDolbyVisionDecoders() }

    fun ambientLightFlow(): Flow<AmbientLightState> = callbackFlow {
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (sensorManager == null || lightSensor == null) {
            trySend(
                AmbientLightState(
                    hasSensor = false,
                    lux = null,
                    conditionLabel = "No ambient light sensor on TV"
                )
            )
            awaitClose { }
            return@callbackFlow
        }

        trySend(
            AmbientLightState(
                hasSensor = true,
                lux = null,
                conditionLabel = "Waiting for sensor reading..."
            )
        )

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val luxValue = event?.values?.firstOrNull() ?: return
                trySend(
                    AmbientLightState(
                        hasSensor = true,
                        lux = luxValue,
                        conditionLabel = classifyLux(luxValue)
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    fun collect(currentAmbientLight: AmbientLightState): DisplayAndDolbyState {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val activeMode = display?.mode

        val width = activeMode?.physicalWidth ?: 0
        val height = activeMode?.physicalHeight ?: 0
        val refreshRate = activeMode?.refreshRate ?: 0f

        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display?.getRealMetrics(metrics)

        val supportedModes = display?.supportedModes
            ?.map { mode ->
                DisplayModeSummary(
                    width = mode.physicalWidth,
                    height = mode.physicalHeight,
                    refreshRate = mode.refreshRate,
                    isCurrent = activeMode != null && mode.modeId == activeMode.modeId
                )
            }
            ?.sortedWith(
                compareByDescending<DisplayModeSummary> { it.width * it.height }
                    .thenByDescending { it.refreshRate }
            )
            .orEmpty()

        val hdrCapabilities = display?.hdrCapabilities
        val rawHdrTypes: IntArray = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && activeMode != null) {
            activeMode.supportedHdrTypes
        } else {
            @Suppress("DEPRECATION")
            hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
        }

        val hdrTypeNames = rawHdrTypes.map { mapHdrType(it) }.distinct()
        val dvDisplaySupported = rawHdrTypes.any { it == Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION }

        val maxLum = hdrCapabilities?.desiredMaxLuminance?.takeIf { it > 0f }
        val maxAvgLum = hdrCapabilities?.desiredMaxAverageLuminance?.takeIf { it > 0f }
        val minLum = hdrCapabilities?.desiredMinLuminance?.takeIf { it >= 0f }

        val dvDecoders = dolbyDecodersCached
        val dvDecoderSupported = dvDecoders.isNotEmpty()

        val hdrSdrRatio = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            display != null &&
            display.isHdrSdrRatioAvailable
        ) {
            display.hdrSdrRatio
        } else {
            null
        }

        val (streamStatus, streamDetail) = evaluateDolbyStreamStatus(
            dvDisplaySupported = dvDisplaySupported,
            dvDecoderSupported = dvDecoderSupported,
            hdrSdrRatio = hdrSdrRatio
        )

        val (brightnessPct, brightnessRaw, brightnessMode) = readBrightnessState()

        return DisplayAndDolbyState(
            widthPx = width,
            heightPx = height,
            refreshRateHz = refreshRate,
            densityDpi = metrics.densityDpi,
            isWideColorGamut = display?.isWideColorGamut ?: false,
            supportedModes = supportedModes,
            hdrTypesSupported = hdrTypeNames,
            maxLuminanceNits = maxLum,
            maxAvgLuminanceNits = maxAvgLum,
            minLuminanceNits = minLum,
            dolbyVisionDisplaySupported = dvDisplaySupported,
            dolbyVisionDecoderSupported = dvDecoderSupported,
            dolbyVisionDecoders = dvDecoders,
            dolbyStreamStatus = streamStatus,
            dolbyStreamDetail = streamDetail,
            hdrSdrRatio = hdrSdrRatio,
            systemBrightnessPercent = brightnessPct,
            systemBrightnessRaw = brightnessRaw,
            brightnessMode = brightnessMode,
            ambientLight = currentAmbientLight
        )
    }

    private fun mapHdrType(hdrType: Int): String {
        return when (hdrType) {
            Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
            Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
            Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    hdrType == Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS
                ) {
                    "HDR10+"
                } else {
                    "HDR Type ($hdrType)"
                }
            }
        }
    }

    private fun detectDolbyVisionDecoders(): List<String> {
        return try {
            val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
            codecList.codecInfos
                .filter { info ->
                    !info.isEncoder && info.supportedTypes.any {
                        it.equals(MediaFormat.MIMETYPE_VIDEO_DOLBY_VISION, ignoreCase = true)
                    }
                }
                .map { info ->
                    val hwTag = if (isHardwareCodec(info)) "HW" else "SW"
                    "${info.name} ($hwTag)"
                }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun isHardwareCodec(info: MediaCodecInfo): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.isHardwareAccelerated
        } else {
            !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                !info.name.startsWith("c2.android.", ignoreCase = true)
        }
    }

    private fun evaluateDolbyStreamStatus(
        dvDisplaySupported: Boolean,
        dvDecoderSupported: Boolean,
        hdrSdrRatio: Float?
    ): Pair<DolbyStreamStatus, String> {
        if (!dvDisplaySupported && !dvDecoderSupported) {
            return DolbyStreamStatus.NOT_SUPPORTED to
                "Neither the connected display/EDID nor MediaCodec reports Dolby Vision support."
        }

        val mediaAudioActive = isMediaPlaybackActive()

        // On Android 14+ (API 34+), hdrSdrRatio > 1.05 indicates active HDR/Dolby Vision surface composition
        if (hdrSdrRatio != null && hdrSdrRatio > 1.05f && dvDisplaySupported) {
            return DolbyStreamStatus.ACTIVE_DETECTED to
                "Active HDR/Dolby Vision composition detected (HDR/SDR ratio ${String.format(Locale.US, "%.2fx", hdrSdrRatio)})."
        }

        if (mediaAudioActive) {
            return DolbyStreamStatus.MEDIA_ACTIVE_UNVERIFIED to
                "Active media playback detected via AudioManager, but Android sandboxes third-party inspection of another app's active Dolby Vision video track."
        }

        return DolbyStreamStatus.IDLE to
            "Hardware/display capability ready; no active media playback stream currently detected."
    }

    private fun isMediaPlaybackActive(): Boolean {
        val manager = audioManager ?: return false
        return try {
            val configs = manager.activePlaybackConfigurations
            if (configs.isNotEmpty()) {
                configs.any { config ->
                    val usage = config.audioAttributes.usage
                    usage == AudioAttributes.USAGE_MEDIA ||
                        usage == AudioAttributes.USAGE_GAME ||
                        usage == AudioAttributes.USAGE_UNKNOWN
                }
            } else {
                manager.isMusicActive
            }
        } catch (_: Throwable) {
            try {
                manager.isMusicActive
            } catch (_: Throwable) {
                false
            }
        }
    }

    private fun readBrightnessState(): Triple<Int?, Int?, String> {
        val resolver = context.contentResolver
        val raw = try {
            Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (_: Throwable) {
            null
        }
        val mode = try {
            when (Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE)) {
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC -> "Automatic"
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL -> "Manual"
                else -> "Unknown"
            }
        } catch (_: Throwable) {
            "TV Panel / External"
        }

        val pct = raw?.let { ((it.coerceIn(0, 255) / 255f) * 100f).roundToInt() }
        return Triple(pct, raw, mode)
    }

    private fun classifyLux(lux: Float): String {
        return when {
            lux < 10f -> "Dark Room (Cinema)"
            lux < 60f -> "Dim Living Room"
            lux < 300f -> "Normal Indoor"
            lux < 1000f -> "Bright Room"
            else -> "Very Bright / Direct Light"
        }
    }
}
