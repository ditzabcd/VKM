package com.ditz.vkm.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ditz.vkm.data.HomeData
import com.ditz.vkm.ui.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(),
    onOpenDrawer: () -> Unit = {},
    onNavigate: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    LifecycleResumeEffect(viewModel) {
        viewModel.startPolling()
        onPauseOrDispose { viewModel.stopPolling() }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("VKM", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(com.ditz.vkm.R.string.menu))
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }, enabled = !isRefreshing) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { innerPadding ->
        uiState?.let { data ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { DeviceCard(data) }
                item { StatisticsCard(data) }
                item { MenuCard(onNavigate) }
            }
        }
    }
}

@Composable
private fun DeviceCard(data: HomeData) {
    val overview = data.overview
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = overview.deviceName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(com.ditz.vkm.R.string.kernel_format, overview.kernelVersion),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "${stringResource(com.ditz.vkm.R.string.root)}: " +
                        if (overview.isRootActive) stringResource(com.ditz.vkm.R.string.active)
                        else stringResource(com.ditz.vkm.R.string.inactive),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (overview.isRootActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error
                )
                Text(
                    text = "${stringResource(com.ditz.vkm.R.string.shizuku)}: " +
                        if (overview.isShizukuActive) stringResource(com.ditz.vkm.R.string.active)
                        else stringResource(com.ditz.vkm.R.string.inactive),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatisticsCard(data: HomeData) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StatRow(
                title = stringResource(com.ditz.vkm.R.string.cpu),
                value = "${(data.cpu.overallUsage * 100).toInt()}%",
                detail = stringResource(com.ditz.vkm.R.string.cores_active_format, data.cpu.totalCores),
                progress = data.cpu.overallUsage
            )
            StatRow(
                title = stringResource(com.ditz.vkm.R.string.ram),
                value = "${data.memory.usedUi} / ${data.memory.totalUi}",
                detail = stringResource(com.ditz.vkm.R.string.percent_used_format, (data.memory.usagePercent * 100).toInt()),
                progress = data.memory.usagePercent
            )
            StatRow(
                title = stringResource(com.ditz.vkm.R.string.gpu),
                value = data.gpu.currentFreq,
                detail = if (!data.gpu.frequencyAvailable && data.gpu.freqRequiresRoot)
                    stringResource(com.ditz.vkm.R.string.gpu_load_root_format, (data.gpu.loadPercent * 100).toInt())
                else stringResource(com.ditz.vkm.R.string.gpu_load_format, (data.gpu.loadPercent * 100).toInt()),
                progress = data.gpu.loadPercent
            )
            StatRow(
                title = stringResource(com.ditz.vkm.R.string.swap),
                value = data.swap.totalUi,
                detail = if (data.swap.isActive)
                    stringResource(com.ditz.vkm.R.string.swap_active_format, (data.swap.usagePercent * 100).toInt())
                else stringResource(com.ditz.vkm.R.string.inactive),
                progress = data.swap.usagePercent
            )
            if (data.cpuTemp > 0f || data.batteryTemp > 0f) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "CPU ${"%.1f".format(data.cpuTemp)}°C",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Battery ${"%.1f".format(data.batteryTemp)}°C",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatRow(title: String, value: String, detail: String, progress: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MenuCard(onNavigate: (String) -> Unit) {
    val items = listOf(
        Triple(stringResource(com.ditz.vkm.R.string.cpu), "cpu", Icons.Filled.DeveloperBoard),
        Triple(stringResource(com.ditz.vkm.R.string.gpu), "gpu", Icons.Filled.VideogameAsset),
        Triple(stringResource(com.ditz.vkm.R.string.ram), "ram", Icons.Filled.Memory),
        Triple(stringResource(com.ditz.vkm.R.string.storage), "storage", Icons.Filled.SdStorage),
        Triple(stringResource(com.ditz.vkm.R.string.power), "power", Icons.Filled.Bolt),
        Triple(stringResource(com.ditz.vkm.R.string.battery), "battery", Icons.Filled.BatteryFull),
        Triple(stringResource(com.ditz.vkm.R.string.settings), "settings", Icons.Filled.Settings)
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column {
            items.forEach { (label, route, icon) ->
                MenuRow(label = label, icon = icon, onClick = { onNavigate(route) })
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
