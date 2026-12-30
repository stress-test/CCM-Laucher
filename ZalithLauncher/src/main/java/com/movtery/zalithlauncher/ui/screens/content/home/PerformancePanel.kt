// SPDX-License-Identifier: GPL-3.0-or-later
package com.movtery.zalithlauncher.ui.screens.content.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.performance.PerformanceProfile
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.setting.GameUiSettings
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.utils.computeGameRenderSize
import com.movtery.zalithlauncher.utils.getRealScreenSize

private val Mint = Color(0xFF90FACE)
private val Ink = Color(0xFF071E26)

private val PerformanceProfile.titleId: Int
    get() = when (this) {
        PerformanceProfile.ORIGINAL -> R.string.ccm_original
        PerformanceProfile.BALANCED -> R.string.ccm_balanced
        PerformanceProfile.FAST -> R.string.ccm_fast
        PerformanceProfile.MAX -> R.string.ccm_max
    }

private val PerformanceProfile.detailId: Int
    get() = when (this) {
        PerformanceProfile.ORIGINAL -> R.string.ccm_original_info
        PerformanceProfile.BALANCED -> R.string.ccm_balanced_info
        PerformanceProfile.FAST -> R.string.ccm_fast_info
        PerformanceProfile.MAX -> R.string.ccm_max_info
    }

/** Static, cached block landscape. No bitmaps, animation loop or blur pass. */
private fun Modifier.horizon() = drawWithCache {
    val w = size.width
    val h = size.height
    val sky = Brush.verticalGradient(listOf(Color(0xFF102039), Color(0xFF24676E), Color(0xFF79DEAE)))
    val shade = Brush.horizontalGradient(listOf(Ink, Ink.copy(alpha = 0.65f), Color.Transparent))
    val block = (w / 88f).coerceAtLeast(1f)
    fun ridge(levels: List<Int>): Path = Path().apply {
        moveTo(0f, h)
        levels.forEachIndexed { index, level ->
            val y = h * level / 100f
            lineTo(w * index / levels.size, y)
            lineTo(w * (index + 1) / levels.size, y)
        }
        lineTo(w, h)
        close()
    }
    val back = ridge(listOf(66,68,65,64,60,52,48,43,51,47,43,38,32,24,29,34,40,50,55,48,44,40))
    val front = ridge(listOf(82,85,80,75,70,65,62,69,76,80,77,72,67,63,58,49,44,38,46,52,55,59,64,66,63,55,51))
    val stars = List(24) { i -> Offset((i * 37 % 93) * w / 100f, (i * 13 % 37 + 5) * h / 100f) }
    val sun = minOf(h * 0.24f, w * 0.08f)
    onDrawBehind {
        drawRect(sky)
        for (star in stars) drawRect(Color(0x889CFFE4), star, Size(block * .32f, block * .32f))
        drawRect(Color(0xFFFFDB9B), Offset(w * .49f, h * .18f), Size(sun, sun))
        drawPath(back, Color(0xFF2D7275))
        drawPath(front, Color(0xFF123F4A))
        drawRect(shade)
    }
}

@Composable
private fun previewSize(profile: PerformanceProfile): IntSize {
    val context = LocalContext.current
    val screen = remember(context, LocalConfiguration.current) { getRealScreenSize(context) }
    return computeGameRenderSize(
        screen, RendererSettings.resolutionRule.state, RendererSettings.resolutionRatio.state,
        RendererSettings.customResolutionWidth.state, RendererSettings.customResolutionHeight.state, profile
    )
}

@Composable
internal fun LaunchPanel(
    onPlay: (Version) -> Unit,
    onVersions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selected by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val refreshing by VersionsManager.isRefreshing.collectAsStateWithLifecycle()
    val version = selected
    BoxWithConstraints(modifier.clip(RoundedCornerShape(22.dp)).horizon().padding(14.dp)) {
        val compact = maxWidth < 355.dp
        val details: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    version?.getVersionName() ?: stringResource(R.string.ccm_welcome),
                    color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = { if (version == null) onVersions() else onPlay(version) },
                    enabled = !refreshing,
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(painterResource(if (version == null) R.drawable.ic_add else R.drawable.ic_play_arrow_filled),
                        contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (version == null) R.string.versions_manage_install_new else R.string.main_launch_game),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                details()
                PerformanceButton(Modifier.fillMaxWidth())
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { details() }
                PerformanceButton(Modifier.width(172.dp))
            }
        }
    }
}

@Composable
internal fun PerformanceButton(modifier: Modifier = Modifier) {
    val mode = RendererSettings.performanceProfile.state
    val size = previewSize(mode)
    var open by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.clip(RoundedCornerShape(16.dp))
            .background(Ink.copy(alpha = .92f))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ccm_choose)) { open = true }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(painterResource(R.drawable.ic_rocket_launch_filled), null, Modifier.size(21.dp), tint = Mint)
        Column(Modifier.weight(1f)) {
            Text(stringResource(mode.titleId), color = Mint, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${size.width} × ${size.height}", color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        Icon(painterResource(R.drawable.ic_arrow_right_rounded), null, Modifier.size(18.dp), tint = Color.White)
    }
    if (open) ProfilePicker(mode) { open = false }
}

@Composable
private fun ProfilePicker(active: PerformanceProfile, dismiss: () -> Unit) {
    var pending by remember(active) { mutableStateOf(active) }
    val size = previewSize(pending)
    val base = previewSize(PerformanceProfile.ORIGINAL)
    val savings = if (base.width == 0 || base.height == 0) 0 else
        (100.0 - 100.0 * size.width * size.height / (base.width.toLong() * base.height)).roundToInt().coerceIn(0, 100)
    val initialFps = GameUiSettings.showFPS.flow.value && GameUiSettings.showMenuBall.flow.value
    var fps by remember { mutableStateOf(initialFps) }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(12.dp).widthIn(max = 550.dp).fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(24.dp)
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.ccm_choose), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.ccm_estimate, size.width, size.height, savings),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = dismiss) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.ccm_close))
                    }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PerformanceProfile.entries.forEach { mode ->
                            val chosen = pending == mode
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                                    .selectable(chosen, role = Role.RadioButton, onClick = { pending = mode })
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RadioButton(selected = chosen, onClick = null)
                                val ink = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(mode.titleId), color = ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                    Text(stringResource(mode.detailId), color = ink, style = MaterialTheme.typography.bodySmall)
                                }
                                if (mode != PerformanceProfile.ORIGINAL) {
                                    Text("${mode.scale}%", color = ink, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ccm_fps), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = fps, onCheckedChange = { fps = it })
                    }
                    Text(stringResource(R.string.ccm_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    onClick = {
                        RendererSettings.performanceProfile.save(pending)
                        if (fps != initialFps) {
                            if (fps) GameUiSettings.showMenuBall.save(true)
                            GameUiSettings.showFPS.save(fps)
                        }
                        dismiss()
                    }
                ) { Text(stringResource(R.string.ccm_apply)) }
            }
        }
    }
}
