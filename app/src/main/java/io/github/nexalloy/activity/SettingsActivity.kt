@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.nexalloy.activity

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.morphe.extension.shared.Utils
import io.github.libxposed.service.XposedService
import io.github.nexalloy.AppPatchInfo
import io.github.nexalloy.BuildConfig
import io.github.nexalloy.R
import io.github.nexalloy.appPatchConfigurations
import io.github.nexalloy.common.ACTION_CHECK_MODULE_UPDATE
import io.github.nexalloy.common.CHECK_BETA_UPDATES
import io.github.nexalloy.common.MODULE_BUILD_LABEL
import io.github.nexalloy.common.NEXALLOY_PROJECT_URL
import io.github.nexalloy.common.UpdateChecker
import io.github.nexalloy.common.confirmNightlyDownload
import kotlin.system.exitProcess

private data class LicenseEntry(val title: String, val summary: String, val url: String)

private const val PIKO_PROJECT_URL = "https://github.com/crimera/piko"

private val openSourceLicenses = listOf(
    LicenseEntry("Morphe Patches", "GNU General Public License v3.0", "https://github.com/MorpheApp/morphe-patches"),
    LicenseEntry("hoodles Morphe Patches", "GNU General Public License v3.0", "https://github.com/hoo-dles/morphe-patches"),
    LicenseEntry("Morphe Patcher", "GNU General Public License v3.0", "https://github.com/MorpheApp/morphe-patcher"),
    LicenseEntry("ReVanced Patches", "GNU General Public License v3.0", "https://github.com/revanced/revanced-patches"),
    LicenseEntry("Piko", "GNU General Public License v3.0", PIKO_PROJECT_URL),
    LicenseEntry("Piko Patches Library", "GNU General Public License v3.0 or later", "https://github.com/crimera/piko-patches-library"),
    LicenseEntry("DexKit", "LGPL-3.0 license, LuckyPray", "https://github.com/LuckyPray/DexKit"),
    LicenseEntry("Kotlin", "Apache License 2.0, Kotlin Team", "https://kotlinlang.org/"),
    LicenseEntry("Gson", "Apache License 2.0, Copyright 2008 Google Inc.", "https://github.com/google/gson/"),
    LicenseEntry("Fuel", "MIT License, Copyright (c) 2020 Kittinun Vantasin", "https://github.com/kittinunf/fuel"),
    LicenseEntry("LSPosed", "GNU General Public License v3.0, Copyright (C) 2021 LSPosed Contributors", "https://github.com/LSPosed/LSPosed"),
)

private data class AppRowModel(
    val info: AppPatchInfo,
    val installed: Boolean,
    val inScope: Boolean,
    val versionName: String?,
    val icon: ImageBitmap?,
    val activePatches: Int,
    val totalPatches: Int,
)

private enum class ModuleStatus {
    Checking,
    Activated,
    Inactive,
}

private const val SERVICE_BIND_GRACE_MS = 2000L

class SettingsActivity : ComponentActivity(), SettingApplication.ServiceStateListener {

    private var mService by mutableStateOf<XposedService?>(null)
    private var moduleStatus by mutableStateOf(ModuleStatus.Checking)
    private var enabledScope by mutableStateOf<Set<String>?>(null)
    private var disableAutoCheck by mutableStateOf(false)
    private var checkBetaUpdates by mutableStateOf(false)
    private var hideLauncherIcon by mutableStateOf(false)
    private var refreshTick by mutableIntStateOf(0)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val inactiveTimeout = Runnable {
        if (moduleStatus == ModuleStatus.Checking) {
            moduleStatus = ModuleStatus.Inactive
        }
    }

    private var autoUpdateChecked = false
    private lateinit var updateDownload: UpdateDownload
    private val updateChecker = UpdateChecker(
        onUpdateAvailable = { release, versionName, betaUpdates, startImmediately ->
            updateDownload.show(release, versionName, betaUpdates, startImmediately)
        }
    ) {
        mService?.getRemotePreferences("prefs")?.getBoolean(CHECK_BETA_UPDATES, false) ?: false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishAndRemoveTask()
                exitProcess(0)
            }
        })

        Utils.setContext(this)
        updateChecker.setActivity(this)
        updateDownload = UpdateDownload(this)
        hideLauncherIcon = isLauncherIconHidden()
        SettingApplication.mService?.let(::applyServiceState)
            ?: mainHandler.postDelayed(inactiveTimeout, SERVICE_BIND_GRACE_MS)

        setContent {
            NexAlloyTheme {
                SettingsHomeScreen(
                    moduleStatus = moduleStatus,
                    service = mService,
                    enabledScope = enabledScope,
                    refreshTick = refreshTick,
                    hideLauncherIcon = hideLauncherIcon,
                    disableAutoCheck = disableAutoCheck,
                    checkBetaUpdates = checkBetaUpdates,
                    onToggleHideIcon = ::toggleLauncherIcon,
                    onToggleDisableAutoCheck = { toggleModulePref("disable_auto_check_update", !disableAutoCheck) },
                    onToggleBetaUpdates = { toggleModulePref(CHECK_BETA_UPDATES, !checkBetaUpdates) },
                    onCheckForUpdate = { updateChecker.checkUpdate(silent = false) },
                    onDownloadNightly = {
                        confirmNightlyDownload(this) {
                            updateChecker.checkUpdate(silent = false, requestedBetaUpdates = true, startImmediately = true)
                        }
                    },
                    onOpenUrl = ::openUrl,
                    onOpenApp = ::openAppSettings,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        SettingApplication.addServiceStateListener(this, true)
    }

    override fun onResume() {
        super.onResume()
        updateDownload.resume()
        refreshTick++
        val currentIntent = intent
        if (currentIntent.action == ACTION_CHECK_MODULE_UPDATE) {
            currentIntent.action = null
            autoUpdateChecked = true
            updateChecker.checkUpdate(
                silent = false,
                requestedBetaUpdates = currentIntent.getBooleanExtra(CHECK_BETA_UPDATES, false),
                startImmediately = currentIntent.component?.className == UPDATE_SETTINGS_ALIAS
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onPause() {
        updateDownload.pause()
        super.onPause()
    }

    override fun onStop() {
        SettingApplication.removeServiceStateListener(this)
        super.onStop()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(inactiveTimeout)
        updateDownload.close()
        super.onDestroy()
    }

    override fun onServiceStateChanged(service: XposedService?) {
        runOnUiThread {
            applyServiceState(service)
        }
    }

    private fun applyServiceState(service: XposedService?) {
        mService = service
        if (service == null) {
            enabledScope = null
            if (moduleStatus == ModuleStatus.Activated) {
                moduleStatus = ModuleStatus.Inactive
            }
            refreshTick++
            return
        }

        mainHandler.removeCallbacks(inactiveTimeout)
        val activated = runCatching {
            val prefs = service.getRemotePreferences("prefs")
            service.apiVersion
            disableAutoCheck = prefs.getBoolean("disable_auto_check_update", false)
            checkBetaUpdates = prefs.getBoolean(CHECK_BETA_UPDATES, false)
            enabledScope = runCatching { service.scope.toSet() }.getOrNull()
            true
        }.getOrDefault(false)

        if (!activated) {
            enabledScope = null
        }
        moduleStatus = if (activated) ModuleStatus.Activated else ModuleStatus.Inactive
        refreshTick++

        if (activated && !autoUpdateChecked && intent.action != ACTION_CHECK_MODULE_UPDATE) {
            autoUpdateChecked = true
            updateChecker.autoCheckUpdate()
        }
    }

    private fun isLauncherIconHidden(): Boolean {
        val aliasName = ComponentName(this, SettingsActivity::class.java.name + "Alias")
        return packageManager.getComponentEnabledSetting(aliasName) ==
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }

    private fun toggleLauncherIcon() {
        val newHidden = !hideLauncherIcon
        hideLauncherIcon = newHidden
        val aliasName = ComponentName(this, SettingsActivity::class.java.name + "Alias")
        val status = if (newHidden) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        packageManager.setComponentEnabledSetting(aliasName, status, PackageManager.DONT_KILL_APP)
    }

    private fun toggleModulePref(key: String, newValue: Boolean) {
        val prefs = mService?.let { runCatching { it.getRemotePreferences("prefs") }.getOrNull() } ?: return
        prefs.edit().putBoolean(key, newValue).apply()
        if (key == CHECK_BETA_UPDATES) checkBetaUpdates = newValue
        else disableAutoCheck = newValue
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun openAppSettings(appPatchInfo: AppPatchInfo) {
        val inScope = enabledScope == null || appPatchInfo.packageName in enabledScope!!
        startActivity(
            Intent(this, AppPatchSettingsActivity::class.java).apply {
                putExtra(AppPatchSettingsActivity.ARGUMENT_PACKAGE_NAME, appPatchInfo.packageName)
                putExtra(AppPatchSettingsActivity.ARGUMENT_IN_SCOPE, inScope)
            }
        )
    }
}

@Composable
private fun SettingsHomeScreen(
    moduleStatus: ModuleStatus,
    service: XposedService?,
    enabledScope: Set<String>?,
    refreshTick: Int,
    hideLauncherIcon: Boolean,
    disableAutoCheck: Boolean,
    checkBetaUpdates: Boolean,
    onToggleHideIcon: () -> Unit,
    onToggleDisableAutoCheck: () -> Unit,
    onToggleBetaUpdates: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onDownloadNightly: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenApp: (AppPatchInfo) -> Unit,
) {
    val context = LocalContext.current
    val moduleActivated = moduleStatus == ModuleStatus.Activated
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val listState = rememberLazyListState()
    var showingUpdates by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showingUpdates) { showingUpdates = false }
    var showModuleDetails by remember { mutableStateOf(false) }

    val appRows = remember(service, moduleActivated, enabledScope, refreshTick) {
        appPatchConfigurations.map { info ->
            val pkgInfo = runCatching { context.packageManager.getPackageInfo(info.packageName, 0) }.getOrNull()
            val installed = pkgInfo != null
            val inScope = enabledScope == null || info.packageName in enabledScope
            val icon = if (installed) loadAppIcon(context, info.packageName) else null
            val userPatches = info.userPatches()
            val active = if (moduleActivated && service != null) {
                runCatching {
                    val prefs = service.getRemotePreferences(info.packageName)
                    countActivePatches(info, readSettingsState(info, prefs))
                }.getOrDefault(0)
            } else {
                0
            }
            AppRowModel(
                info = info,
                installed = installed,
                inScope = inScope,
                versionName = pkgInfo?.versionName,
                icon = icon,
                activePatches = active,
                totalPatches = userPatches.size,
            )
        }
    }

    val installedApps = remember(appRows) {
        appRows.filter { it.installed }.sortedByDescending { it.inScope }
    }
    val uninstalledApps = remember(appRows) { appRows.filter { !it.installed } }
    var showUninstalled by remember(installedApps.isEmpty()) {
        mutableStateOf(installedApps.isEmpty())
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(if (showingUpdates) R.string.check_for_update_title else R.string.app_name),
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    if (showingUpdates) {
                        IconButton(onClick = { showingUpdates = false }) {
                            Icon(NexIcons.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        if (showingUpdates) {
            UpdateSettings(
                modifier = Modifier.padding(innerPadding),
                moduleActivated = moduleActivated,
                disableAutoCheck = disableAutoCheck,
                checkBetaUpdates = checkBetaUpdates,
                onToggleDisableAutoCheck = onToggleDisableAutoCheck,
                onToggleBetaUpdates = onToggleBetaUpdates,
                onCheckForUpdate = onCheckForUpdate,
                onDownloadNightly = onDownloadNightly,
            )
            return@Scaffold
        }
        AnimatedVisibility(
            // The list waits for the service so the footer never shows alone and
            // the app rows never pop in above it.
            visible = moduleStatus != ModuleStatus.Checking,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (moduleStatus) {
                    ModuleStatus.Checking -> Unit
                    ModuleStatus.Inactive -> {
                        item(key = "status_inactive") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = stringResource(R.string.module_not_activated_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.module_not_activated_summary),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                    ModuleStatus.Activated -> {
                        if (installedApps.isNotEmpty()) {
                            item(key = "installed_header") {
                                SectionLabel(stringResource(R.string.settings_installed_apps))
                            }
                            items(installedApps, key = { it.info.packageName }) { row ->
                                AppCard(row = row, onClick = { onOpenApp(row.info) })
                            }
                        }

                        if (uninstalledApps.isNotEmpty()) {
                            item(key = "uninstalled_toggle") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showUninstalled = !showUninstalled }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_other_supported_apps, uninstalledApps.size),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = if (showUninstalled) NexIcons.ExpandLess else NexIcons.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (showUninstalled) {
                                items(uninstalledApps, key = { it.info.packageName }) { row ->
                                    AppCard(row = row, onClick = { onOpenApp(row.info) })
                                }
                            }
                        }
                    }
                }

                item(key = "footer_header") {
                    SectionLabel(stringResource(R.string.settings_module_info))
                }

                item(key = "footer_card") {
                    val buildAge = remember {
                        DateUtils.getRelativeTimeSpanString(BuildConfig.COMMIT_DATE * 1000).toString()
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column {
                            InfoRow(
                                title = stringResource(R.string.check_for_update_title),
                                subtitle = "$MODULE_BUILD_LABEL · ${BuildConfig.BUILD_TYPE} · $buildAge",
                                onClick = { showingUpdates = true },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsSwitchRow(
                                title = stringResource(R.string.hide_icon_title),
                                checked = hideLauncherIcon,
                                onToggle = onToggleHideIcon,
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            InfoRow(
                                title = stringResource(R.string.settings_project_homepage),
                                subtitle = "GitHub",
                                onClick = { onOpenUrl(NEXALLOY_PROJECT_URL) },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            InfoRow(
                                title = stringResource(R.string.faq_title),
                                subtitle = stringResource(R.string.settings_faq_summary),
                                onClick = { onOpenUrl("$NEXALLOY_PROJECT_URL/wiki/Frequently-Asked-Questions") },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            InfoRow(
                                title = stringResource(R.string.settings_module_details),
                                subtitle = stringResource(R.string.settings_licenses_summary),
                                onClick = { showModuleDetails = true },
                            )
                        }
                    }
                }

                item(key = "slogan") {
                    Text(
                        text = stringResource(R.string.slogan_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (showModuleDetails) {
        AlertDialog(
            onDismissRequest = { showModuleDetails = false },
            title = { Text(stringResource(R.string.settings_module_details)) },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item {
                        InfoRow(
                            title = stringResource(R.string.morphe_settings),
                            subtitle = stringResource(R.string.settings_patch_version, BuildConfig.PATCH_VERSION),
                            onClick = { onOpenUrl("https://morphe.software") },
                        )
                    }
                    item {
                        InfoRow(
                            title = stringResource(R.string.piko_settings),
                            subtitle = stringResource(R.string.settings_patch_version, BuildConfig.PIKO_PATCH_VERSION),
                            onClick = { onOpenUrl(PIKO_PROJECT_URL) },
                        )
                    }
                    item {
                        SectionLabel(stringResource(R.string.open_source_license))
                    }
                    items(openSourceLicenses) { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenUrl(entry.url) }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = entry.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModuleDetails = false }) {
                    Text(stringResource(R.string.settings_close))
                }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun AppCard(
    row: AppRowModel,
    onClick: () -> Unit,
) {
    val notInstalledText = stringResource(R.string.settings_not_installed)
    val notInScopeText = stringResource(R.string.settings_not_in_scope)
    val activeText = if (row.totalPatches > 0) {
        stringResource(R.string.settings_active_patches, row.activePatches, row.totalPatches)
    } else {
        null
    }
    val muted = !row.inScope
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (muted) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (row.icon != null) {
                Image(
                    bitmap = row.icon,
                    contentDescription = null,
                    colorFilter = if (muted) grayscaleFilter else null,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(11.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = row.info.appName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.info.appName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
                    if (row.versionName != null) append("v${row.versionName}") else append(notInstalledText)
                    if (muted && row.installed) {
                        append(" · ")
                        append(notInScopeText)
                    } else if (activeText != null) {
                        append(" · ")
                        append(activeText)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = NexIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpdateSettings(
    modifier: Modifier,
    moduleActivated: Boolean,
    disableAutoCheck: Boolean,
    checkBetaUpdates: Boolean,
    onToggleDisableAutoCheck: () -> Unit,
    onToggleBetaUpdates: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onDownloadNightly: () -> Unit,
) {
    val context = LocalContext.current
    var useIntent by remember { mutableStateOf(context.useIntentInstaller) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    InfoRow(stringResource(R.string.check_for_update_title), MODULE_BUILD_LABEL, onCheckForUpdate)
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    InfoRow(
                        title = stringResource(R.string.nightly_download_title),
                        subtitle = stringResource(R.string.nightly_build_description),
                        onClick = onDownloadNightly,
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    SettingsSwitchRow(
                        title = stringResource(R.string.auto_check_update_title),
                        checked = !disableAutoCheck,
                        enabled = moduleActivated,
                        onToggle = onToggleDisableAutoCheck,
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    SettingsSwitchRow(
                        title = stringResource(R.string.check_beta_updates_title),
                        checked = checkBetaUpdates,
                        enabled = moduleActivated,
                        onToggle = onToggleBetaUpdates,
                    )
                }
            }
        }
        item { SectionLabel(stringResource(R.string.update_install_method)) }
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.selectableGroup()) {
                    InstallMethodRow(
                        title = stringResource(R.string.update_install_session),
                        selected = !useIntent,
                        onClick = {
                            context.useIntentInstaller = false
                            useIntent = false
                        },
                    )
                    InstallMethodRow(
                        title = stringResource(R.string.update_install_intent),
                        selected = useIntent,
                        onClick = {
                            context.useIntentInstaller = true
                            useIntent = true
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InstallMethodRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
        RadioButton(selected, onClick = null)
    }
}

@Composable
private fun SettingsSwitchRow(title: String, checked: Boolean, enabled: Boolean = true, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .toggleable(checked, enabled = enabled, role = Role.Switch) { onToggle() }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun InfoRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = NexIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
