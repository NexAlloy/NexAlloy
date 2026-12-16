@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.nexalloy.activity

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.libxposed.service.XposedService
import io.github.nexalloy.AppPatchInfo
import io.github.nexalloy.R
import io.github.nexalloy.appPatchConfigurations
import io.github.nexalloy.appPatchesByPackage

class AppPatchSettingsActivity : ComponentActivity(), SettingApplication.ServiceStateListener {

    companion object {
        const val ARGUMENT_PACKAGE_NAME = "package_name_key"
        private const val ARGUMENT_APP_NAME = "app_name_key"
        const val ARGUMENT_IN_SCOPE = "in_scope_key"
        private const val STATE_UNSAVED_RESTART = "unsaved_restart"
    }

    private lateinit var appPatchInfo: AppPatchInfo
    private var remotePrefs by mutableStateOf<SharedPreferences?>(null)
    private var settingsState by mutableStateOf<SettingsState?>(null)
    private var hasUnsavedRestart by mutableStateOf(false)
    private var inScope by mutableStateOf(true)
    private var isInstalled by mutableStateOf(false)
    private var versionName by mutableStateOf<String?>(null)
    private var appIcon by mutableStateOf<ImageBitmap?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val packageName = intent.getStringExtra(ARGUMENT_PACKAGE_NAME)
        val appName = intent.getStringExtra(ARGUMENT_APP_NAME)?.substringBefore(" (")
        appPatchInfo = packageName?.let(appPatchesByPackage::get)
            ?: appPatchConfigurations.find { it.appName == appName }
            ?: throw IllegalArgumentException("AppPatchInfo not found for ${packageName ?: appName}")

        inScope = intent.getBooleanExtra(ARGUMENT_IN_SCOPE, true)
        hasUnsavedRestart = savedInstanceState?.getBoolean(STATE_UNSAVED_RESTART) ?: false
        refreshPackageInfo()
        val sections = buildSettingsSections(appPatchInfo)

        setContent {
            NexAlloyTheme {
                AppPatchSettingsScreen(
                    appPatchInfo = appPatchInfo,
                    appIcon = appIcon,
                    isInstalled = isInstalled,
                    inScope = inScope,
                    versionName = versionName,
                    sections = sections,
                    state = settingsState,
                    hasChanges = hasUnsavedRestart,
                    onBack = { finish() },
                    onTogglePatch = { key, checked ->
                        val prefs = remotePrefs ?: return@AppPatchSettingsScreen
                        val current = settingsState ?: return@AppPatchSettingsScreen
                        settingsState = current.withBooleans(mapOf(key to checked))
                        prefs.edit().putBoolean(key, checked).apply()
                        hasUnsavedRestart = true
                    },
                    onResetDefaults = {
                        val prefs = remotePrefs ?: return@AppPatchSettingsScreen
                        val defaults = defaultSettingsState(appPatchInfo)
                        settingsState = defaults
                        writeSettingsState(prefs, defaults)
                        hasUnsavedRestart = true
                    },
                    onDisableAll = {
                        val prefs = remotePrefs ?: return@AppPatchSettingsScreen
                        val current = settingsState ?: return@AppPatchSettingsScreen
                        val disabled = current.copy(booleans = current.booleans.mapValues { false })
                        settingsState = disabled
                        writeSettingsState(prefs, disabled)
                        hasUnsavedRestart = true
                    },
                    onOpenAppInfo = ::openAppInfo,
                    onLaunchApp = ::launchApp,
                )
            }
        }
    }

    private fun launchApp() {
        packageManager.getLaunchIntentForPackage(appPatchInfo.packageName)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(it)
        }
    }

    private fun openAppInfo() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:${appPatchInfo.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_UNSAVED_RESTART, hasUnsavedRestart)
    }

    override fun onStart() {
        super.onStart()
        SettingApplication.addServiceStateListener(this, true)
    }

    override fun onResume() {
        super.onResume()
        refreshPackageInfo()
    }

    private fun refreshPackageInfo() {
        val pkgInfo = runCatching { packageManager.getPackageInfo(appPatchInfo.packageName, 0) }.getOrNull()
        isInstalled = pkgInfo != null
        versionName = pkgInfo?.versionName
        appIcon = if (pkgInfo != null) loadAppIcon(this, appPatchInfo.packageName) else null
    }

    override fun onStop() {
        SettingApplication.removeServiceStateListener(this)
        super.onStop()
    }

    override fun onServiceStateChanged(service: XposedService?) {
        runOnUiThread {
            if (service == null) {
                remotePrefs = null
                settingsState = null
                return@runOnUiThread
            }
            val prefs = runCatching { service.getRemotePreferences(appPatchInfo.packageName) }.getOrNull()
            inScope = runCatching { appPatchInfo.packageName in service.scope }.getOrDefault(inScope)
            remotePrefs = prefs
            settingsState = prefs?.let { readSettingsState(appPatchInfo, it) }
        }
    }
}

@Composable
private fun AppPatchSettingsScreen(
    appPatchInfo: AppPatchInfo,
    appIcon: ImageBitmap?,
    isInstalled: Boolean,
    inScope: Boolean,
    versionName: String?,
    sections: List<SettingSection>,
    state: SettingsState?,
    hasChanges: Boolean,
    onBack: () -> Unit,
    onTogglePatch: (String, Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    onDisableAll: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onLaunchApp: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }
    var showRecommendedVersion by rememberSaveable { mutableStateOf(false) }
    val supportedVersion = appPatchInfo.supportedVersion
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        searchQuery = ""
    }

    if (showRecommendedVersion && supportedVersion != null) {
        AlertDialog(
            onDismissRequest = { showRecommendedVersion = false },
            title = { Text(stringResource(R.string.recommended_version)) },
            text = { Text(supportedVersion.format(LocalContext.current)) },
            confirmButton = {
                TextButton(onClick = { showRecommendedVersion = false }) {
                    Text(stringResource(R.string.settings_close))
                }
            },
        )
    }

    val filteredSections = remember(sections, state, searchQuery) {
        if (state == null) return@remember emptyList()
        val q = searchQuery.trim().lowercase()
        sections.mapNotNull { section ->
            val visibleItems = section.items.filter { item ->
                q.isEmpty() || item.title.lowercase().contains(q) || item.description.lowercase().contains(q)
            }
            if (visibleItems.isEmpty()) null else section.copy(items = visibleItems)
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (searchOpen) {
                                searchOpen = false
                                searchQuery = ""
                            } else {
                                onBack()
                            }
                        }
                    ) {
                        Icon(NexIcons.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                    }
                },
                title = {
                    if (searchOpen) {
                        LaunchedEffect(Unit) {
                            searchFocusRequester.requestFocus()
                        }
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.settings_search_patches)) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester),
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (appIcon != null) {
                                Image(
                                    bitmap = appIcon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column {
                                Text(
                                    text = appPatchInfo.appName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (versionName != null) {
                                    Text(
                                        text = "v$versionName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (searchOpen) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(NexIcons.Close, contentDescription = stringResource(R.string.settings_clear_search))
                            }
                        }
                    } else {
                        IconButton(onClick = { searchOpen = true }) {
                            Icon(NexIcons.Search, contentDescription = stringResource(R.string.settings_search_patches))
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(NexIcons.MoreVert, contentDescription = stringResource(R.string.settings_more_options))
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.settings_reset_defaults)) },
                                    enabled = state != null,
                                    onClick = {
                                        menuExpanded = false
                                        onResetDefaults()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.settings_disable_all)) },
                                    enabled = state != null,
                                    onClick = {
                                        menuExpanded = false
                                        onDisableAll()
                                    },
                                )
                                if (isInstalled || supportedVersion != null) {
                                    HorizontalDivider()
                                }
                                if (supportedVersion != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.recommended_version)) },
                                        onClick = {
                                            menuExpanded = false
                                            showRecommendedVersion = true
                                        },
                                    )
                                }
                                if (isInstalled) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.settings_launch_app, appPatchInfo.appName)) },
                                        onClick = {
                                            menuExpanded = false
                                            onLaunchApp()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.settings_app_info)) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenAppInfo()
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = hasChanges && isInstalled && inScope,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_restart_to_apply, appPatchInfo.appName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = onOpenAppInfo) {
                            Text(stringResource(R.string.settings_app_info))
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        if (state == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.settings_waiting_service),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!inScope && isInstalled) {
                    item(key = "not_in_scope") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_not_in_scope_banner, appPatchInfo.appName),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                }

                if (filteredSections.isEmpty() && searchQuery.isNotBlank()) {
                    item(key = "no_matches") {
                        Text(
                            text = stringResource(R.string.settings_no_matching_patches),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        )
                    }
                }

                filteredSections.forEach { section ->
                    item(key = "section_${section.titleRes}") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(section.titleRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column {
                                    section.items.forEachIndexed { index, item ->
                                        if (index > 0) {
                                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        }
                                        ToggleRow(
                                            item = item,
                                            checked = state.bool(item.key, item.defaultValue),
                                            onCheckedChange = { checked ->
                                                haptic.performHapticFeedback(
                                                    if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
                                                )
                                                onTogglePatch(item.key, checked)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isInstalled && inScope && !hasChanges && searchQuery.isBlank()) {
                    item(key = "force_stop_hint") {
                        Text(
                            text = stringResource(R.string.settings_restart_to_apply, appPatchInfo.appName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }

                item(key = "bottom_pad") {
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    item: PatchToggle,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (item.description.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}
