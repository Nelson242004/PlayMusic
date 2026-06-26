@file:Suppress("KotlinConstantConditions")

package com.github.soundpod.ui.screens.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.core.ui.LocalAppearance
import com.github.soundpod.BuildConfig
import com.github.soundpod.R
import com.github.soundpod.github.UpdateMessage
import com.github.soundpod.ui.common.IconSource
import com.github.soundpod.ui.common.UpdateStatus
import com.github.soundpod.ui.components.SettingsCard
import com.github.soundpod.ui.components.SwitchSetting
import com.github.soundpod.viewmodels.AboutViewModel

@Composable
fun AboutSettingsContent(
    viewModel: AboutViewModel = viewModel()
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    // Collect States from ViewModel
    val updateStatus by viewModel.updateStatus.collectAsState()
    val seamlessUpdateEnabled by viewModel.seamlessUpdateEnabled.collectAsState()
    val includePrerelease by viewModel.includePrerelease.collectAsState()
    val showAlertEnabled by viewModel.showAlertEnabled.collectAsState()
    val showPermissionDialog by viewModel.showPermissionDialog.collectAsState()

    val checkInstallPermission = {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else true
        } catch (_: SecurityException) {
            false
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume(checkInstallPermission())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 16.dp)
    ) {
        val (colorPalette) = LocalAppearance.current

        SettingsCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier.size(132.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.penguin_policode),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(20.dp)
                            .clip(MaterialTheme.shapes.extraLarge)
                    )
                }

                Text(
                    text = stringResource(id = R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(id = R.string.version, viewModel.currentVersion),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorPalette.text.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(id = R.string.playmusic_by_policode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 22.dp),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(id = R.string.policode_about_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorPalette.text.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = { uriHandler.openUri(POLICODE_URL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 22.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Text(text = stringResource(id = R.string.visit_policode))
                }

                OutlinedButton(
                    onClick = { uriHandler.openUri(F_DROID_URL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Text(text = stringResource(id = R.string.view_on_f_droid))
                }
            }
        }

        if (BuildConfig.ENABLE_UPDATER) {
            UpdateMessage(
                status = updateStatus,
                onUpdateClick = { viewModel.downloadUpdate() },
                onInstallClick = { file -> viewModel.installUpdate(file) }
            )
        }

        if (BuildConfig.ENABLE_UPDATER) {
            Spacer(modifier = Modifier.height(16.dp))
            SettingsCard {
                SwitchSetting(
                    icon = IconSource.Vector(Icons.Default.Update),
                    title = stringResource(id = R.string.beta_updates),
                    description = stringResource(id = R.string.beta_updates_description),
                    switchState = includePrerelease,
                    onSwitchChange = { enabled ->
                        viewModel.toggleIncludePrerelease(enabled)
                    }
                )

                SwitchSetting(
                    icon = IconSource.Vector(Icons.Default.Update),
                    title = stringResource(id = R.string.seamless_update),
                    description = stringResource(id = R.string.seamless_update_description),
                    switchState = seamlessUpdateEnabled,
                    onSwitchChange = { isChecked ->
                        viewModel.toggleSeamlessUpdate(isChecked, checkInstallPermission())
                    }
                )

                SwitchSetting(
                    icon = IconSource.Vector(Icons.Default.Notifications),
                    title = stringResource(id = R.string.update_alert),
                    description = stringResource(id = R.string.update_alert_desription),
                    switchState = showAlertEnabled,
                    onSwitchChange = { enabled ->
                        viewModel.toggleUpdateAlert(enabled)
                    }
                )
            }
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissPermissionDialog() },
            icon = { Icon(Icons.Outlined.Security, null) },
            title = { Text(stringResource(id = R.string.enable_seamless_update)) },
            text = { Text(stringResource(id = R.string.enable_seamless_update_description)) },
            confirmButton = {
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                            data = "package:${context.packageName}".toUri()
                        }
                        context.startActivity(intent)
                    }
                }) { Text(stringResource(id = R.string.settings)) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPermissionDialog() }) {
                    Text(stringResource(id = R.string.cancel))
                }
            }
        )
    }
}

private const val POLICODE_URL = "https://policode.netlify.app"
private const val F_DROID_URL = "https://f-droid.org/packages/com.github.soundpod"
