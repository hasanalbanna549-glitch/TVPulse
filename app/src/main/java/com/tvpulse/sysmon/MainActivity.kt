package com.tvpulse.sysmon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvpulse.sysmon.ui.TVPulseApp
import com.tvpulse.sysmon.ui.TVPulseViewModel
import com.tvpulse.sysmon.ui.theme.TVPulseTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TVPulseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TVPulseTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                TVPulseApp(
                    state = uiState,
                    onSelectSection = viewModel::selectSection,
                    onSelectPollingInterval = viewModel::setPollingInterval,
                    onTogglePollingPaused = viewModel::togglePollingPaused,
                    onRefreshNow = viewModel::refreshNow,
                    onSelectAppFilter = viewModel::setAppFilter,
                    onSelectAppSort = viewModel::setAppSort,
                    onRefreshApps = viewModel::refreshAppStorage,
                    onStartSpeedTest = viewModel::startSpeedTest,
                    onCancelSpeedTest = viewModel::cancelSpeedTest
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onHostResumed()
    }
}
