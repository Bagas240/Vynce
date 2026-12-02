package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.update.GitHubReleaseInfo
import com.example.ui.theme.VynceTheme
import java.io.File
import java.util.Locale

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateDownloadState {
        val fraction: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else null
    }
    data class ReadyToInstall(val apkFilePath: String) : UpdateDownloadState
    data class Failed(val message: String) : UpdateDownloadState
}

@Composable
fun AppUpdatePopup(
    release: GitHubReleaseInfo?,
    downloadState: UpdateDownloadState,
    onStartInstall: () -> Unit,
    onInstallReadyFile: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    AnimatedVisibility(
        visible = release != null,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(200)
        ) + fadeOut(tween(180)),
        modifier = modifier
    ) {
        val info = release ?: return@AnimatedVisibility
        val hasDirectApk = !info.apkDownloadUrl.isNullOrBlank()

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("app_update_popup"),
            shape = RoundedCornerShape(24.dp),
            color = VynceTheme.colors.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VynceTheme.colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = vynceIcon("system_update"),
                            contentDescription = null,
                            tint = VynceTheme.colors.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Tersedia versi terbaru ${info.tagName}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sizeText = if (info.apkSizeBytes > 0L) {
                            " · ${formatBytesCompact(info.apkSizeBytes)}"
                        } else ""
                        Text(
                            text = when (downloadState) {
                                is UpdateDownloadState.Downloading -> {
                                    val done = formatBytesCompact(downloadState.downloadedBytes)
                                    val total = if (downloadState.totalBytes > 0L) {
                                        " / ${formatBytesCompact(downloadState.totalBytes)}"
                                    } else ""
                                    "Mengunduh paket APK ($done$total)..."
                                }
                                is UpdateDownloadState.ReadyToInstall -> "APK siap dipasang."
                                is UpdateDownloadState.Failed -> downloadState.message
                                is UpdateDownloadState.Idle -> if (hasDirectApk) {
                                    "${info.releaseName}$sizeText"
                                } else {
                                    "${info.releaseName} tersedia di GitHub"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (downloadState is UpdateDownloadState.Failed) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (downloadState !is UpdateDownloadState.Downloading) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = vynceIcon("close"),
                                contentDescription = "Tutup info update",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (downloadState is UpdateDownloadState.Downloading) {
                    val fraction = downloadState.fraction
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (fraction != null) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = VynceTheme.colors.accent,
                                trackColor = VynceTheme.colors.surfaceContainerHigh
                            )
                            Text(
                                text = "${(fraction * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = VynceTheme.colors.accent,
                                trackColor = VynceTheme.colors.surfaceContainerHigh
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onDismiss,
                        enabled = downloadState !is UpdateDownloadState.Downloading,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(42.dp)
                            .testTag("app_update_dismiss_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Nanti",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            when (downloadState) {
                                is UpdateDownloadState.Downloading -> Unit
                                is UpdateDownloadState.ReadyToInstall -> onInstallReadyFile(downloadState.apkFilePath)
                                else -> {
                                    if (hasDirectApk) {
                                        onStartInstall()
                                    } else {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        runCatching { context.startActivity(intent) }
                                        onDismiss()
                                    }
                                }
                            }
                        },
                        enabled = downloadState !is UpdateDownloadState.Downloading,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(42.dp)
                            .testTag("app_update_install_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.accent,
                        contentColor = VynceTheme.colors.onAccent
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = vynceIcon(
                                    when {
                                        downloadState is UpdateDownloadState.ReadyToInstall -> "system_update"
                                        hasDirectApk -> "download"
                                        else -> "open_in_new"
                                    }
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when (downloadState) {
                                    is UpdateDownloadState.Downloading -> "Mengunduh..."
                                    is UpdateDownloadState.ReadyToInstall -> "Pasang sekarang"
                                    is UpdateDownloadState.Failed -> "Coba lagi"
                                    is UpdateDownloadState.Idle -> if (hasDirectApk) "Install" else "Buka GitHub"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}

fun launchApkInstallerOrPermission(context: Context, apkFilePath: String): Boolean {
    val file = File(apkFilePath)
    if (!file.exists()) return false

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        val permIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(permIntent) }
        return false
    }

    val contentUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching {
        context.startActivity(installIntent)
        true
    }.getOrDefault(false)
}

private fun formatBytesCompact(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}
