package com.tvpulse.sysmon.telemetry

import com.tvpulse.sysmon.model.SpeedTestState
import kotlinx.coroutines.CancellationException
import java.net.HttpURLConnection
import java.net.URL

/** Bounded public-endpoint test. It transfers at most 4 MiB down and 512 KiB up per run. */
class SpeedTestCollector {
    fun run(onProgress: (SpeedTestState) -> Unit): SpeedTestState {
        return try {
            val probes = mutableListOf<Long>()
            repeat(3) {
                val started = System.nanoTime()
                val connection = (URL("https://www.google.com/generate_204").openConnection() as HttpURLConnection)
                try {
                    connection.requestMethod = "HEAD"
                    connection.connectTimeout = 2500
                    connection.readTimeout = 2500
                    connection.instanceFollowRedirects = true
                    connection.connect()
                    connection.responseCode
                    probes += ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(0L)
                } finally {
                    connection.disconnect()
                }
            }
            val latency = probes.average().toLong()
            val jitter = if (probes.size < 2) 0L else
                probes.zipWithNext { a, b -> kotlin.math.abs(a - b) }.average().toLong()
            onProgress(SpeedTestState(running = true, phase = "Downloading sample…", latencyMs = latency, jitterMs = jitter))

            val downloadBytes = 4 * 1024 * 1024
            val downloadStarted = System.nanoTime()
            val down = (URL("https://speed.cloudflare.com/__down?bytes=$downloadBytes").openConnection() as HttpURLConnection)
            var received = 0L
            try {
                down.connectTimeout = 5000
                down.readTimeout = 7000
                down.setRequestProperty("Cache-Control", "no-cache")
                down.inputStream.use { input ->
                    val buffer = ByteArray(32 * 1024)
                    while (received < downloadBytes) {
                        val count = input.read(buffer, 0, minOf(buffer.size.toLong(), downloadBytes - received).toInt())
                        if (count < 0) break
                        received += count
                        val elapsed = ((System.nanoTime() - downloadStarted) / 1_000_000L).coerceAtLeast(1L)
                        val mbps = received * 8.0 / elapsed / 1000.0
                        onProgress(SpeedTestState(
                            running = true,
                            phase = "Downloading ${(received * 100 / downloadBytes).coerceIn(0, 99)}%…",
                            latencyMs = latency,
                            jitterMs = jitter,
                            downloadMbps = mbps
                        ))
                    }
                }
            } finally {
                down.disconnect()
            }
            if (received == 0L) error("The speed-test endpoint returned no download data.")
            val downloadMbps = received * 8.0 / ((System.nanoTime() - downloadStarted).coerceAtLeast(1L) / 1_000_000_000.0) / 1_000_000.0
            onProgress(SpeedTestState(running = true, phase = "Uploading sample…", latencyMs = latency, jitterMs = jitter, downloadMbps = downloadMbps))

            val payload = ByteArray(512 * 1024)
            val up = URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection
            val uploadStarted = System.nanoTime()
            try {
                up.requestMethod = "POST"
                up.doOutput = true
                up.connectTimeout = 5000
                up.readTimeout = 7000
                up.setFixedLengthStreamingMode(payload.size)
                up.setRequestProperty("Content-Type", "application/octet-stream")
                up.outputStream.use { it.write(payload) }
                val code = up.responseCode
                if (code !in 200..299) error("Upload endpoint returned HTTP $code.")
            } finally {
                up.disconnect()
            }
            val uploadMbps = payload.size * 8.0 / ((System.nanoTime() - uploadStarted).coerceAtLeast(1L) / 1_000_000_000.0) / 1_000_000.0
            SpeedTestState(phase = "Complete", latencyMs = latency, jitterMs = jitter, downloadMbps = downloadMbps, uploadMbps = uploadMbps)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            SpeedTestState(phase = "Unavailable", error = error.message?.take(180) ?: "Network test failed. Check connectivity and try again.")
        }
    }
}
