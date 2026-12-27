package com.myreeldiary.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myreeldiary.app.BuildConfig
import com.myreeldiary.app.data.AppThemeMode
import com.myreeldiary.app.data.RatingDisplayMode
import com.myreeldiary.app.ui.MainViewModel
import com.myreeldiary.app.ui.components.SectionDividerLabel
import com.myreeldiary.app.ui.theme.LocalReelColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    viewModel: MainViewModel,
    biometricAvailable: Boolean,
    onSetupPin: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalReelColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val themeMode by viewModel.themeMode.collectAsState()
    val ratingDisplay by viewModel.ratingDisplay.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val updateStatus by viewModel.updateStatus.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()

    var ghRepo by remember { mutableStateOf(viewModel.prefs.githubRepo) }
    var ghBranch by remember { mutableStateOf(viewModel.prefs.githubBranch) }
    var ghToken by remember { mutableStateOf(viewModel.prefs.githubToken) }
    var autoSync by remember { mutableStateOf(viewModel.prefs.autoSyncEnabled) }
    var autoUpdate by remember { mutableStateOf(viewModel.prefs.autoCheckUpdates) }
    var lockEnabled by remember { mutableStateOf(viewModel.prefs.lockEnabled) }
    var bioEnabled by remember { mutableStateOf(viewModel.prefs.biometricEnabled) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.cardTop,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Settings", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = c.brassLight)

            // Theme picker
            SectionDividerLabel("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val swatches = listOf(
                    AppThemeMode.DARK to Color(0xFF1C1208),
                    AppThemeMode.OLED to Color(0xFF000000),
                    AppThemeMode.INDIGO to Color(0xFF1A1830),
                    AppThemeMode.LIGHT to Color(0xFFF4EDE0)
                )
                swatches.forEach { (mode, swatchColor) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { viewModel.setThemeMode(mode) }) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(if (themeMode == mode) 2.5.dp else 1.dp, if (themeMode == mode) c.brassLight else c.border, CircleShape)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(mode.label, fontSize = 10.5.sp, color = if (themeMode == mode) c.brassLight else c.textDim)
                    }
                }
            }

            // Rating display
            SectionDividerLabel("Rating Display")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RatingDisplayMode.entries.forEach { mode ->
                    val sel = ratingDisplay == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) c.brass else c.surface)
                            .border(1.dp, if (sel) c.brassLight else c.border, RoundedCornerShape(10.dp))
                            .clickable { viewModel.setRatingDisplay(mode) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(mode.label, color = if (sel) c.inkOnBrass else c.textDim, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            // GitHub Database & Sync
            SectionDividerLabel("GitHub Database & Sync")
            Text(
                "Loads data/movies.json & data/challenges.json from GitHub. Add a Fine-Grained Personal Access Token (Contents: Read & Write) to push changes back automatically.",
                color = c.textDim,
                fontSize = 11.5.sp
            )
            OutlinedTextField(
                value = ghRepo,
                onValueChange = { ghRepo = it },
                label = { Text("GitHub Repo (owner/repo)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = ghBranch,
                onValueChange = { ghBranch = it },
                label = { Text("Branch") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = ghToken,
                onValueChange = { ghToken = it },
                label = { Text("GitHub Personal Access Token") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto-sync on app launch", color = c.textPrimary, fontSize = 13.sp)
                Switch(
                    checked = autoSync,
                    onCheckedChange = {
                        autoSync = it
                        viewModel.prefs.autoSyncEnabled = it
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = c.inkOnBrass, checkedTrackColor = c.brass)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        viewModel.prefs.githubRepo = ghRepo
                        viewModel.prefs.githubBranch = ghBranch
                        viewModel.prefs.githubToken = ghToken
                        viewModel.syncFromGitHub(silent = false)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CloudDownload, null, tint = c.brassLight, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Pull", color = c.textPrimary)
                }
                Button(
                    onClick = {
                        viewModel.prefs.githubRepo = ghRepo
                        viewModel.prefs.githubBranch = ghBranch
                        viewModel.prefs.githubToken = ghToken
                        viewModel.pushAllToGitHub()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.brass, contentColor = c.inkOnBrass),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Push", fontWeight = FontWeight.Bold)
                }
            }
            Text(
                "Status: ${syncState.message}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = c.textDim
            )

            // Automatic App Updates
            SectionDividerLabel("App Updates (GitHub Releases)")
            Text(
                "Installed version: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.5.sp,
                color = c.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Check for updates on launch", color = c.textPrimary, fontSize = 13.sp)
                Switch(
                    checked = autoUpdate,
                    onCheckedChange = {
                        autoUpdate = it
                        viewModel.prefs.autoCheckUpdates = it
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = c.inkOnBrass, checkedTrackColor = c.brass)
                )
            }
            OutlinedButton(
                onClick = {
                    viewModel.prefs.githubRepo = ghRepo
                    viewModel.checkForUpdates(silent = false)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.SystemUpdate, null, tint = c.brassLight, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Check for Updates", color = c.brassLight)
            }
            if (availableUpdate != null && downloadProgress == null) {
                Button(
                    onClick = { viewModel.downloadAndInstallUpdate(availableUpdate!!) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.cinemaGreen, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download & Install ${availableUpdate!!.tagName}")
                }
            }
            if (downloadProgress != null) {
                LinearProgressIndicator(
                    progress = { downloadProgress ?: 0f },
                    color = c.brassLight,
                    trackColor = c.bgBottom,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (updateStatus.isNotBlank()) {
                Text(updateStatus, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = c.textDim)
            }

            // App Lock
            SectionDividerLabel("App Lock")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Require 4-digit PIN", color = c.textPrimary, fontSize = 13.sp)
                Switch(
                    checked = lockEnabled,
                    onCheckedChange = { enable ->
                        if (enable) {
                            onDismiss()
                            onSetupPin()
                        } else {
                            lockEnabled = false
                            bioEnabled = false
                            viewModel.prefs.lockEnabled = false
                            viewModel.prefs.biometricEnabled = false
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = c.inkOnBrass, checkedTrackColor = c.brass)
                )
            }
            if (lockEnabled) {
                OutlinedButton(onClick = { onDismiss(); onSetupPin() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Change PIN", color = c.textPrimary)
                }
                if (biometricAvailable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fingerprint / Face unlock", color = c.textPrimary, fontSize = 13.sp)
                        Switch(
                            checked = bioEnabled,
                            onCheckedChange = {
                                bioEnabled = it
                                viewModel.prefs.biometricEnabled = it
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = c.inkOnBrass, checkedTrackColor = c.brass)
                        )
                    }
                }
            }
        }
    }
}
