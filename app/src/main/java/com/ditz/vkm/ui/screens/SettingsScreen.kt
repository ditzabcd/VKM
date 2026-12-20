package com.ditz.vkm.ui.screens
import androidx.compose.ui.res.stringResource

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ditz.vkm.R
import com.ditz.vkm.service.BatteryMonitorService
import com.ditz.vkm.service.BatterySessionTracker
import com.ditz.vkm.service.BootSettingsManager
import com.ditz.vkm.service.GameBoostAutoBoost
import com.ditz.vkm.service.TuningProfile
import com.ditz.vkm.shell.ShellManager
import com.ditz.vkm.ui.components.*
import com.ditz.vkm.ui.viewmodel.AppLocale
import com.ditz.vkm.ui.viewmodel.AppTheme
import com.ditz.vkm.ui.viewmodel.PowerViewModel
import com.ditz.vkm.ui.viewmodel.SettingsViewModel
import com.ditz.vkm.utils.BatteryStatsResetPrefs
import com.ditz.vkm.utils.AppBuildInfo
import com.ditz.vkm.utils.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    powerViewModel: PowerViewModel = viewModel(),
    onOpenDrawer: () -> Unit = {},
    onRequestShizukuPermission: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {}
) {
    val theme by viewModel.theme.collectAsState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    // --- Tuning profile export/import ---
    var pendingImport by remember { mutableStateOf<TuningProfile.Profile?>(null) }
    val profileExportedMsg = stringResource(R.string.tuning_profile_exported)
    val profileImportedMsg = stringResource(R.string.tuning_profile_imported)
    fun profileError(e: Throwable) = context.getString(R.string.tuning_profile_failed, e.message ?: e.javaClass.simpleName)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    val json = TuningProfile.toJson(TuningProfile.read(context))
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
                }.fold({ profileExportedMsg }, ::profileError)
            }
            snackbarHostState.showSnackbar(message)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        coroutineScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readNBytesCompat(MAX_PROFILE_BYTES + 1) }
                    require(bytes.size <= MAX_PROFILE_BYTES) { "File too large" }
                    TuningProfile.fromJson(String(bytes))
                }
            }.onSuccess { pendingImport = it }
                .onFailure { snackbarHostState.showSnackbar(profileError(it)) }
        }
    }

    // --- Power Calibration state ---
    val savedMultiplier by powerViewModel.calibrationMultiplier.collectAsState()
    val powerStatus by powerViewModel.powerStatus.collectAsState()
    var calibrationMultiplierText by remember { mutableStateOf(savedMultiplier.toString()) }
    var userHasEdited by remember { mutableStateOf(false) }
    LaunchedEffect(savedMultiplier) {
        if (!userHasEdited) calibrationMultiplierText = savedMultiplier.toString()
    }
    var calibrationSaveError by remember { mutableStateOf(false) }

    // --- Battery Notification state ---
    val batteryPrefs = remember { context.getSharedPreferences(BatteryMonitorService.PREFS_NAME, Context.MODE_PRIVATE) }
    var batteryNotificationEnabled by remember {
        mutableStateOf(batteryPrefs.getBoolean(BatteryMonitorService.PREF_NOTIFICATION_ENABLED, false))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            setBatteryNotification(context, true)
            batteryNotificationEnabled = true
        }
    }

    val updateIntervalOptions = remember {
        listOf(
            "5s" to 5_000L,
            "10s" to 10_000L,
            "30s" to 30_000L,
            context.getString(com.ditz.vkm.R.string.one_min) to 60_000L,
            context.getString(com.ditz.vkm.R.string.five_min) to 300_000L,
            context.getString(com.ditz.vkm.R.string.ten_min) to 600_000L
        )
    }
    var selectedIntervalMs by remember {
        mutableStateOf(batteryPrefs.getLong("battery_update_interval_ms", BatterySessionTracker.DEFAULT_UPDATE_INTERVAL_MS))
    }
    var showIntervalMenu by remember { mutableStateOf(false) }

    // --- Battery Stats Reset state (T1) ---
    var resetOnUnplug by remember {
        mutableStateOf(BatteryStatsResetPrefs.isOnUnplug(context))
    }
    var resetOnFull by remember {
        mutableStateOf(BatteryStatsResetPrefs.isOnFull(context))
    }
    var resetOnBoot by remember {
        mutableStateOf(BatteryStatsResetPrefs.isOnBoot(context))
    }
    val defaultChecking = stringResource(com.ditz.vkm.R.string.reset_method_checking)
        var resetMethod by remember { mutableStateOf(defaultChecking) }
    LaunchedEffect(Unit) {
        resetMethod = withContext(Dispatchers.IO) {
            runCatching {
                when {
                    ShellManager.hasShizuku() -> context.getString(com.ditz.vkm.R.string.reset_method_shizuku)
                    ShellManager.hasRoot() -> context.getString(com.ditz.vkm.R.string.reset_method_root)
                    else -> context.getString(com.ditz.vkm.R.string.reset_method_unavailable)
                }
            }.getOrDefault(context.getString(com.ditz.vkm.R.string.reset_method_unavailable))
        }
    }
    var lastResetTick by remember { mutableStateOf(0) }
    val lastResetDisplay = remember(lastResetTick) {
        val current = BatteryStatsResetPrefs.getLastReset(context)
        current?.let { (at, trigger) ->
            val agoMs = System.currentTimeMillis() - at
            val mins = agoMs / 60_000
            val rel = when {
                mins < 1L -> context.getString(com.ditz.vkm.R.string.just_now)
                mins < 60L -> context.getString(com.ditz.vkm.R.string.mins_ago_format, mins.toInt())
                mins < 1440L -> context.getString(com.ditz.vkm.R.string.hours_ago_format, (mins / 60L).toInt())
                else -> context.getString(com.ditz.vkm.R.string.days_ago_format, (mins / 1440L).toInt())
            }
            context.getString(com.ditz.vkm.R.string.last_reset_format, rel, trigger)
        } ?: context.getString(com.ditz.vkm.R.string.last_reset_never)
    }

    fun toggleBatteryNotification(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            setBatteryNotification(context, enabled)
            batteryNotificationEnabled = enabled
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MediumTopAppBar(
                navigationIcon = {
                     IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(com.ditz.vkm.R.string.menu))
                    }
                },
                title = {
                    Text(
                        stringResource(com.ditz.vkm.R.string.settings),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black
                    )
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = 32.dp,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item {
                val (appVersion, appVersionCode, appBuildDate) = rememberAppBuildInfo()
                AppInfoCard(
                    appName = stringResource(com.ditz.vkm.R.string.minimal_kernel_manager),
                    version = appVersion,
                    versionCode = appVersionCode,
                    buildDate = appBuildDate
                )
            }

            // Access Method Card - NEW for v1.1
            item {
                Spacer(modifier = Modifier.height(8.dp))
                AccessMethodCard(
                    onRequestShizukuPermission = onRequestShizukuPermission
                )
            }

            // Language
            item {
                SettingsSection(title = stringResource(com.ditz.vkm.R.string.language)) {
                    val currentLocale = viewModel.locale.collectAsState().value
                    SettingsItem(
                        icon = Icons.Default.Translate,
                        title = stringResource(com.ditz.vkm.R.string.language),
                        subtitle = when(currentLocale) {
                            AppLocale.SYSTEM -> stringResource(com.ditz.vkm.R.string.system_default)
                            AppLocale.EN -> "English"
                            AppLocale.ZH_CN -> "简体中文"
                        },
                        onClick = { showLanguageDialog = true }
                    )
                }
            }

            item {
                SettingsSection(title = stringResource(com.ditz.vkm.R.string.appearance)) {
                    SettingsItem(
                        icon = Icons.Default.Palette,
                        title = stringResource(com.ditz.vkm.R.string.theme),
                        subtitle = when(theme) {
                            AppTheme.SYSTEM -> stringResource(com.ditz.vkm.R.string.system_default)
                            AppTheme.DYNAMIC -> stringResource(com.ditz.vkm.R.string.theme_dynamic)
                            AppTheme.LIGHT -> stringResource(com.ditz.vkm.R.string.theme_light)
                            AppTheme.DARK -> stringResource(com.ditz.vkm.R.string.theme_dark)
                            AppTheme.AMOLED -> stringResource(com.ditz.vkm.R.string.theme_amoled)
                            AppTheme.NORD -> stringResource(com.ditz.vkm.R.string.theme_nord)
                            AppTheme.NORD_LIGHT -> stringResource(com.ditz.vkm.R.string.theme_nord_light)
                            AppTheme.DRACULA -> stringResource(com.ditz.vkm.R.string.theme_dracula)
                            AppTheme.MONOKAI -> stringResource(com.ditz.vkm.R.string.theme_monokai)
                            AppTheme.GRUVBOX -> stringResource(com.ditz.vkm.R.string.theme_gruvbox)
                            AppTheme.GRUVBOX_LIGHT -> stringResource(com.ditz.vkm.R.string.theme_gruvbox_light)
                            AppTheme.SOLARIZED -> "Solarized Dark"
                            AppTheme.SOLARIZED_LIGHT -> stringResource(com.ditz.vkm.R.string.theme_solarized_light)
                            AppTheme.SYNTHWAVE -> stringResource(com.ditz.vkm.R.string.theme_synthwave)
                            AppTheme.ONE_LIGHT -> stringResource(com.ditz.vkm.R.string.theme_one_light)
                        },
                        onClick = { showThemeDialog = true }
                    )
                }
            }

            // Power Calibration - moved from Overlay page
            item {
                Spacer(modifier = Modifier.height(16.dp))
                SettingsSection(title = stringResource(com.ditz.vkm.R.string.power_calibration)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val liveCalibrated = kotlin.math.abs(powerStatus.powerW) * savedMultiplier
                        val polaritySign = if (powerStatus.isCharging) "+" else "-"
                        val polarityColor = if (powerStatus.isCharging)
                            androidx.compose.ui.graphics.Color(0xFF4CAF50)
                        else
                            MaterialTheme.colorScheme.error
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(com.ditz.vkm.R.string.raw_power),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${polaritySign}%.3f W".format(kotlin.math.abs(powerStatus.powerW)),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = polarityColor
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(com.ditz.vkm.R.string.calibrated_multiplier_format, "$savedMultiplier"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${polaritySign}%.3f W".format(liveCalibrated),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = stringResource(com.ditz.vkm.R.string.calibration_multiplier),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = calibrationMultiplierText,
                                onValueChange = {
                                    calibrationMultiplierText = it
                                    userHasEdited = true
                                    calibrationSaveError = false
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text(stringResource(com.ditz.vkm.R.string.multiplier)) },
                                placeholder = { Text(stringResource(com.ditz.vkm.R.string.eg_1_1)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                isError = calibrationSaveError,
                                supportingText = if (calibrationSaveError) {
                                    { Text(stringResource(com.ditz.vkm.R.string.invalid_number), color = MaterialTheme.colorScheme.error) }
                                } else null
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    val normalised = calibrationMultiplierText.trim().replace(',', '.')
                                    val v = normalised.toFloatOrNull()
                                    if (v != null && v > 0f) {
                                        powerViewModel.saveCalibrationMultiplier(v)
                                        userHasEdited = false
                                        calibrationSaveError = false
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(context.getString(com.ditz.vkm.R.string.multiplier_saved_format, "${v}"))
                                        }
                                    } else {
                                        calibrationSaveError = true
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Save, contentDescription = stringResource(com.ditz.vkm.R.string.save_multiplier))
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    powerViewModel.saveCalibrationMultiplier(1.0f)
                                    userHasEdited = false
                                    calibrationSaveError = false
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(context.getString(com.ditz.vkm.R.string.reset_to_one_multiplier))
                                    }
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Icon(Icons.Default.SettingsBackupRestore, contentDescription = stringResource(com.ditz.vkm.R.string.reset_to_1x))
                            }
                        }
                        Text(
                            text = stringResource(com.ditz.vkm.R.string.multiplier_saved_desc_format, "$savedMultiplier"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Battery Notification Toggle
            item {
                Spacer(modifier = Modifier.height(16.dp))
                SettingsSection(title = stringResource(com.ditz.vkm.R.string.notifications)) {
                    SettingsItem(
                        icon = if (batteryNotificationEnabled) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                        title = stringResource(com.ditz.vkm.R.string.battery_monitor),
                        subtitle = if (batteryNotificationEnabled) stringResource(com.ditz.vkm.R.string.notification_active_desc) else stringResource(com.ditz.vkm.R.string.enable_notification_desc),
                        onClick = { toggleBatteryNotification(!batteryNotificationEnabled) },
                        trailing = {
                            Switch(
                                checked = batteryNotificationEnabled,
                                onCheckedChange = { toggleBatteryNotification(it) }
                            )
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Navigate to full notification customise screen
                    SettingsItem(
                        icon = Icons.Default.Tune,
                        title = stringResource(com.ditz.vkm.R.string.customise_notification),
                        subtitle = stringResource(com.ditz.vkm.R.string.configure_when_charging),
                        onClick = onOpenNotificationSettings
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = stringResource(com.ditz.vkm.R.string.refresh_interval),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box {
                            val currentLabel = updateIntervalOptions.find { it.second == selectedIntervalMs }?.first ?: "30s"
                            AssistChip(
                                onClick = { showIntervalMenu = true },
                                label = { Text(currentLabel) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                            DropdownMenu(
                                expanded = showIntervalMenu,
                                onDismissRequest = { showIntervalMenu = false }
                            ) {
                                updateIntervalOptions.forEach { (label, ms) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            selectedIntervalMs = ms
                                            batteryPrefs.edit().putLong("battery_update_interval_ms", ms).apply()
                                            showIntervalMenu = false
                                        },
                                        leadingIcon = {
                                            if (ms == selectedIntervalMs) {
                                                Icon(
                                                    Icons.Default.Timer,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(com.ditz.vkm.R.string.longer_intervals_reduce_battery_usage),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // Battery Stats Reset (T1)
            item {
                Spacer(modifier = Modifier.height(16.dp))
                SettingsSection(title = stringResource(com.ditz.vkm.R.string.battery_stats_reset)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(com.ditz.vkm.R.string.auto_reset_battery_stats),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        Text(
                            text = stringResource(com.ditz.vkm.R.string.reset_will_use_format, resetMethod),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (resetMethod == "unavailable")
                                MaterialTheme.colorScheme.error
                            else
                                MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = lastResetDisplay,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        SwitchRow(
                            label = stringResource(com.ditz.vkm.R.string.reset_on_charger_unplug),
                            checked = resetOnUnplug,
                            onCheckedChange = {
                                resetOnUnplug = it
                                BatteryStatsResetPrefs.setOnUnplug(context, it)
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        SwitchRow(
                            label = stringResource(com.ditz.vkm.R.string.reset_on_100),
                            checked = resetOnFull,
                            onCheckedChange = {
                                resetOnFull = it
                                BatteryStatsResetPrefs.setOnFull(context, it)
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        SwitchRow(
                            label = stringResource(com.ditz.vkm.R.string.reset_on_reboot),
                            checked = resetOnBoot,
                            onCheckedChange = {
                                resetOnBoot = it
                                BatteryStatsResetPrefs.setOnBoot(context, it)
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            FilledTonalButton(
                                enabled = resetMethod != "unavailable",
                                onClick = {
                                    coroutineScope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            ShellManager.exec("dumpsys batterystats --reset")
                                        }
                                        if (result.isSuccess) {
                                            BatteryStatsResetPrefs.recordReset(context, "manual")
                                            lastResetTick++
                                            snackbarHostState.showSnackbar(context.getString(com.ditz.vkm.R.string.battery_stats_reset_toast))
                                        } else {
                                            snackbarHostState.showSnackbar(context.getString(com.ditz.vkm.R.string.battery_stats_reset_failed_format, result.stderr.ifBlank { "exit ${result.exitCode}" }))
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(com.ditz.vkm.R.string.reset_now))
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                SettingsSection(title = stringResource(R.string.tuning_profile)) {
                    SettingsItem(
                        icon = Icons.Default.Upload,
                        title = stringResource(R.string.tuning_profile_export),
                        subtitle = stringResource(R.string.tuning_profile_export_desc),
                        onClick = { exportLauncher.launch("mkm-tuning-profile.json") }
                    )
                    SettingsItem(
                        icon = Icons.Default.Download,
                        title = stringResource(R.string.tuning_profile_import),
                        subtitle = stringResource(R.string.tuning_profile_import_desc),
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    onClick = { uriHandler.openUri("https://github.com/ditzabcd/VKM") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    ListItem(
                        headlineContent = { Text(stringResource(com.ditz.vkm.R.string.star_on_github), fontWeight = FontWeight.Bold) },
                        supportingContent = { Text(stringResource(com.ditz.vkm.R.string.mkm_project_desc)) },
                        leadingContent = {
                            Icon(Icons.Default.Star, contentDescription = null)
                        },
                        modifier = Modifier.padding(8.dp),
                        colors = ListItemDefaults.colors(
                            containerColor = androidx.compose.ui.graphics.Color.Transparent
                        )
                    )
                }
            }

        }
    }

    pendingImport?.let { profile ->
        val counts = profile.summary().counts
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.tuning_profile_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.tuning_profile_summary,
                        counts[BootSettingsManager.PREFS_FILE] ?: 0,
                        counts[GameBoostAutoBoost.PREFS] ?: 0,
                        counts[TuningProfile.MEMORY_BOOT_PREFS] ?: 0,
                        profile.rejected
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = profile.files.isNotEmpty(),
                    onClick = {
                        pendingImport = null
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) { TuningProfile.apply(context, profile) }
                            snackbarHostState.showSnackbar(profileImportedMsg)
                        }
                    }
                ) { Text(stringResource(R.string.tuning_profile_import_action)) }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    val systemDefaultLabel = stringResource(com.ditz.vkm.R.string.system_default)
    if (showLanguageDialog) {
        SelectionBottomSheet(
            title = stringResource(com.ditz.vkm.R.string.language),
            items = AppLocale.values().map { it.name },
            selectedItem = viewModel.locale.collectAsState().value.name,
            onDismiss = { showLanguageDialog = false },
            onItemSelected = {
                viewModel.setLocale(AppLocale.valueOf(it))
                (context as? android.app.Activity)?.recreate()
                showLanguageDialog = false
            },
            itemLabel = { localeName ->
                when(AppLocale.valueOf(localeName)) {
                    AppLocale.SYSTEM -> systemDefaultLabel
                    AppLocale.EN -> "English"
                    AppLocale.ZH_CN -> "简体中文"
                }
            }
        )
    }

    if (showThemeDialog) {
        SelectionBottomSheet(
            title = stringResource(com.ditz.vkm.R.string.app_theme),
            items = AppTheme.values().map { it.name },
            selectedItem = theme.name,
            onDismiss = { showThemeDialog = false },
            onItemSelected = {
                viewModel.setTheme(AppTheme.valueOf(it))
                showThemeDialog = false
            },
            itemLabel = {
                when(AppTheme.valueOf(it)) {
                    AppTheme.SYSTEM -> context.getString(com.ditz.vkm.R.string.system_default)
                    AppTheme.DYNAMIC -> context.getString(com.ditz.vkm.R.string.theme_dynamic)
                    AppTheme.LIGHT -> context.getString(com.ditz.vkm.R.string.theme_light)
                    AppTheme.DARK -> context.getString(com.ditz.vkm.R.string.theme_dark)
                    AppTheme.AMOLED -> context.getString(com.ditz.vkm.R.string.theme_amoled)
                    AppTheme.NORD -> context.getString(com.ditz.vkm.R.string.theme_nord)
                    AppTheme.NORD_LIGHT -> context.getString(com.ditz.vkm.R.string.theme_nord_light)
                    AppTheme.DRACULA -> context.getString(com.ditz.vkm.R.string.theme_dracula)
                    AppTheme.MONOKAI -> context.getString(com.ditz.vkm.R.string.theme_monokai)
                    AppTheme.GRUVBOX -> context.getString(com.ditz.vkm.R.string.theme_gruvbox)
                    AppTheme.GRUVBOX_LIGHT -> context.getString(com.ditz.vkm.R.string.theme_gruvbox_light)
                    AppTheme.SOLARIZED -> "Solarized Dark"
                    AppTheme.SOLARIZED_LIGHT -> context.getString(com.ditz.vkm.R.string.theme_solarized_light)
                    AppTheme.SYNTHWAVE -> context.getString(com.ditz.vkm.R.string.theme_synthwave)
                    AppTheme.ONE_LIGHT -> context.getString(com.ditz.vkm.R.string.theme_one_light)
                }
            }
        )
    }
}

/**
 * Reads version name, version code and build date from build data
 * ([AppBuildInfo] / BuildConfig) with PackageManager fallback.
 *
 * @return Triple(versionLabel e.g. "v1.9", versionCode e.g. "10", buildDate e.g. "September 04, 2026")
 */
@Composable
private fun rememberAppBuildInfo(): Triple<String, String, String> {
    val context = LocalContext.current
    return remember { AppBuildInfo.resolve(context) }
}

private const val MAX_PROFILE_BYTES = 256 * 1024

/** Bounded read (InputStream.readNBytes is API 33+). */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (out.size() < limit) {
        val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}

private fun setBatteryNotification(context: Context, enabled: Boolean) {
    context.getSharedPreferences(BatteryMonitorService.PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(BatteryMonitorService.PREF_NOTIFICATION_ENABLED, enabled)
        .apply()

    val intent = Intent(context, BatteryMonitorService::class.java).apply {
        action = if (enabled) BatteryMonitorService.ACTION_START else BatteryMonitorService.ACTION_STOP
    }
    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
    } else {
        context.startService(intent)
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
