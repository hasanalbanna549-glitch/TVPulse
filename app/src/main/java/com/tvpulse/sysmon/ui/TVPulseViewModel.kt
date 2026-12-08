package com.tvpulse.sysmon.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tvpulse.sysmon.model.AmbientLightState
import com.tvpulse.sysmon.model.AppFilter
import com.tvpulse.sysmon.model.AppSort
import com.tvpulse.sysmon.model.NavSection
import com.tvpulse.sysmon.model.PollingInterval
import com.tvpulse.sysmon.model.TVPulseUiState
import com.tvpulse.sysmon.model.SpeedTestState
import com.tvpulse.sysmon.telemetry.AppStorageCollector
import com.tvpulse.sysmon.telemetry.CpuAndThermalCollector
import com.tvpulse.sysmon.telemetry.DeviceAndNetworkCollector
import com.tvpulse.sysmon.telemetry.DisplayAndDolbyCollector
import com.tvpulse.sysmon.telemetry.MemoryAndStorageCollector
import com.tvpulse.sysmon.telemetry.SystemHealthEvaluator
import com.tvpulse.sysmon.telemetry.SpeedTestCollector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class TVPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val cpuCollector = CpuAndThermalCollector(application)
    private val memoryCollector = MemoryAndStorageCollector(application)
    private val displayCollector = DisplayAndDolbyCollector(application)
    private val deviceNetCollector = DeviceAndNetworkCollector(application)
    private val appStorageCollector = AppStorageCollector(application)
    private val speedTestCollector = SpeedTestCollector()

    private val _uiState = MutableStateFlow(TVPulseUiState())
    val uiState: StateFlow<TVPulseUiState> = _uiState.asStateFlow()

    private val telemetryMutex = Mutex()

    @Volatile
    private var latestAmbientLight = AmbientLightState()

    private var pollingJob: Job? = null
    private var appScanJob: Job? = null
    private var speedTestJob: Job? = null

    init {
        observeAmbientLight()
        startPollingLoop()
        refreshAppStorage()
    }

    private fun observeAmbientLight() {
        viewModelScope.launch {
            displayCollector.ambientLightFlow().collect { lightState ->
                latestAmbientLight = lightState
                _uiState.update { current ->
                    current.copy(
                        displayAndDolby = current.displayAndDolby.copy(
                            ambientLight = lightState
                        )
                    )
                }
            }
        }
    }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                val snapshot = _uiState.value
                if (!snapshot.isPollingPaused) {
                    collectLiveTelemetry()
                }
                delay(_uiState.value.pollingInterval.millis)
            }
        }
    }

    private suspend fun collectLiveTelemetry() {
        telemetryMutex.withLock {
            val (cpu, mem, display, devNet) = withContext(Dispatchers.IO) {
                val c = cpuCollector.collect()
                val m = memoryCollector.collect()
                val d = displayCollector.collect(latestAmbientLight)
                val n = deviceNetCollector.collect()
                Quadruple(c, m, d, n)
            }
            val health = SystemHealthEvaluator.evaluate(cpu, mem, devNet)
            val now = System.currentTimeMillis()
            _uiState.update { current ->
                current.copy(
                    lastUpdatedEpochMs = now,
                    cpuAndThermal = cpu,
                    memoryAndStorage = mem,
                    displayAndDolby = display,
                    deviceAndNetwork = devNet,
                    health = health
                )
            }
        }
    }

    fun selectSection(section: NavSection) {
        _uiState.update { it.copy(selectedSection = section) }
    }

    fun setPollingInterval(interval: PollingInterval) {
        _uiState.update { it.copy(pollingInterval = interval, isPollingPaused = false) }
        startPollingLoop()
    }

    fun togglePollingPaused() {
        _uiState.update { it.copy(isPollingPaused = !it.isPollingPaused) }
    }

    fun refreshNow() {
        viewModelScope.launch {
            collectLiveTelemetry()
        }
        if (_uiState.value.selectedSection == NavSection.APPS) {
            refreshAppStorage()
        }
    }

    fun refreshAppStorage() {
        appScanJob?.cancel()
        appScanJob = viewModelScope.launch {
            val currentFilter = _uiState.value.appStorage.filter
            val currentSort = _uiState.value.appStorage.sort
            _uiState.update { it.copy(appStorage = it.appStorage.copy(isLoading = true)) }
            val result = withContext(Dispatchers.IO) {
                appStorageCollector.collect(currentFilter, currentSort)
            }
            _uiState.update { it.copy(appStorage = result) }
        }
    }

    fun onHostResumed() {
        val currentPermission = appStorageCollector.hasUsageStatsPermission()
        if (currentPermission != _uiState.value.appStorage.hasUsageAccess) {
            refreshAppStorage()
        }
        refreshNow()
    }

    fun setAppFilter(filter: AppFilter) {
        _uiState.update { state ->
            val current = state.appStorage
            val visible = appStorageCollector.applyFilterAndSort(
                entries = current.allApps,
                filter = filter,
                sort = current.sort
            )
            state.copy(
                appStorage = current.copy(
                    filter = filter,
                    visibleApps = visible,
                    totalMeasuredBytes = visible.sumOf { it.totalBytes },
                    totalReclaimableCacheBytes = visible.sumOf { it.cacheBytes ?: 0L }
                )
            )
        }
    }

    fun setAppSort(sort: AppSort) {
        _uiState.update { state ->
            val current = state.appStorage
            val visible = appStorageCollector.applyFilterAndSort(
                entries = current.allApps,
                filter = current.filter,
                sort = sort
            )
            state.copy(
                appStorage = current.copy(
                    sort = sort,
                    visibleApps = visible
                )
            )
        }
    }

    fun startSpeedTest() {
        if (_uiState.value.speedTest.running) return
        speedTestJob?.cancel()
        speedTestJob = viewModelScope.launch {
            _uiState.update { it.copy(speedTest = SpeedTestState(running = true, phase = "Checking latency…")) }
            val result = withContext(Dispatchers.IO) {
                speedTestCollector.run { progress ->
                    _uiState.update { it.copy(speedTest = progress) }
                }
            }
            _uiState.update { it.copy(speedTest = result) }
        }
    }

    fun cancelSpeedTest() {
        speedTestJob?.cancel()
        speedTestJob = null
        _uiState.update { it.copy(speedTest = SpeedTestState(phase = "Cancelled")) }
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
