package dev.chengeeker.appinfo

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.game.maths.GardenButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.game.maths.OrbitSheetPanel
import com.game.maths.OrbitTapGuard
import com.game.maths.SpaceInk
import com.game.maths.StarGold
import com.game.maths.orbitTapBoundary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private class RateLimited : IOException()

private fun ReleaseFeed.request(path: String, accept: String): String {
    val connection = URL("https://api.github.com/repos/Chengeeker/$repository/$path")
        .openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 8_000
        connection.readTimeout = 12_000
        connection.useCaches = false
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", accept)
        connection.setRequestProperty("User-Agent", "Android-Release-Check")
        when (connection.responseCode) {
            200 -> connection.inputStream.bufferedReader().use { it.readText() }
            403, 429 -> throw RateLimited()
            else -> throw IOException()
        }
    } finally {
        connection.disconnect()
    }
}

internal fun releaseRows(rows: JSONArray, preview: Boolean): List<Release> = buildList {
    for (i in 0 until rows.length()) {
        val row = rows.getJSONObject(i)
        if (row.getBoolean("draft") || row.getBoolean("prerelease") != preview) continue
        val files = row.getJSONArray("assets")
        val apks = buildList {
            for (j in 0 until files.length()) {
                val file = files.getJSONObject(j)
                val name = file.getString("name")
                if (file.optString("state") == "uploaded" && file.optLong("size") > 0 &&
                    name.endsWith(".apk", ignoreCase = true)
                ) add(name)
            }
        }
        add(Release(row.getString("tag_name"), preview, apks = apks,
            notes = row.optString("name") + "\n" + row.optString("body")))
    }
}

private suspend fun ReleaseFeed.check(preview: Boolean, installed: String, code: Long): Candidate? =
    withContext(Dispatchers.IO) {
        val releases = mutableListOf<Release>()
        var page = 1
        do {
            ensureActive()
            val rows = JSONArray(request("releases?per_page=100&page=$page", "application/vnd.github+json"))
            releases += releaseRows(rows, preview)
            page++
        } while (rows.length() == 100)
        val candidate = select(releases, preview, installed, code) ?: return@withContext null
        if (candidate.code != null || (!candidate.newer && candidate.version != installed)) {
            return@withContext candidate
        }
        ensureActive()
        val module = when (repository) {
            "Qili" -> "android/app/"
            "LucentUI" -> "demo/"
            "Hinge-Xposed" -> ""
            else -> "app/"
        }
        val source = "contents/${module}build.gradle.kts?ref=${Uri.encode(candidate.tag)}"
        try {
            val script = request(source, "application/vnd.github.raw+json")
            candidate.withBuild(taggedBuild(script, candidate.version), installed, code)
        } catch (_: IOException) {
            candidate
        }
    }

internal fun ReleaseFeed.link(candidate: Candidate): Uri {
    val uri = Uri.parse("https://github.com/Chengeeker/$repository/releases").buildUpon()
    val file = candidate.apk
    return if (file != null) uri.appendPath("download").appendPath(candidate.tag).appendPath(file).build()
    else uri.appendPath("tag").appendPath(candidate.tag).build()
}

internal fun browserIntent(uri: Uri): Intent = Intent(Intent.ACTION_VIEW, uri).apply {
    addCategory(Intent.CATEGORY_BROWSABLE)
    selector = Intent(Intent.ACTION_VIEW, Uri.parse("https:")).addCategory(Intent.CATEGORY_BROWSABLE)
}

private class CheckRequest(val preview: Boolean)
private data class CheckResult(val candidate: Candidate? = null, val error: String? = null)

@Composable
internal fun UpdateDialog(
    feed: ReleaseFeed,
    installed: String,
    code: Long,
    pulse: () -> Unit,
    load: suspend (Boolean) -> Candidate? = { feed.check(it, installed, code) },
    open: ((Uri) -> Unit)? = null,
    close: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("app_release_channel", Context.MODE_PRIVATE) }
    var preview by remember(prefs) { mutableStateOf(prefs.getBoolean("preview", false)) }
    var request by remember { mutableStateOf<CheckRequest?>(CheckRequest(preview)) }
    var result by remember(request) { mutableStateOf<CheckResult?>(null) }
    var openFailed by remember(request) { mutableStateOf(false) }
    val active = request
    LaunchedEffect(active) {
        if (active == null) return@LaunchedEffect
        result = try {
            CheckResult(load(active.preview))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: RateLimited) {
            CheckResult(error = "请求过于频繁，请稍后重试")
        } catch (_: Exception) {
            CheckResult(error = "检查失败")
        }
    }
    val busy = active != null && result == null
    val candidate = result?.candidate
    val failure = result?.error
    val message = when {
        failure != null -> failure
        busy -> "正在检查…"
        active == null -> "尚未检查"
        candidate == null -> if (preview) "暂无预发行版" else "暂无正式版"
        candidate.newer -> candidate.label
        else -> "已是最新版本"
    }
    val taps = remember { OrbitTapGuard() }
    val panel = Modifier.orbitTapBoundary(taps) { candidate?.newer == true }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        OrbitSheetPanel(panel.widthIn(max = 356.dp).fillMaxWidth(.94f).padding(vertical = 8.dp), body = {
            Text("检查更新", Modifier.padding(vertical = 6.dp).semantics { heading() }, color = SpaceInk,
                fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            VersionRow("当前版本", "$installed（$code）")
            VersionRow(if (candidate?.newer == true) "最新版本" else "检查结果", message,
                busy = busy, error = failure != null, announce = true)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().selectableGroup().height(IntrinsicSize.Min)) {
                listOf("正式版", "预发行版").forEachIndexed { index, label ->
                    val selected = preview == (index == 1)
                    val shape = if (index == 0) RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
                        else RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                    Box(Modifier.weight(1f).fillMaxHeight().clip(shape).background(if (selected) StarGold else Color.White)
                        .border(1.5.dp, if (selected) Color(0xFFBB7E27) else Color(0xFFD8C9A7), shape)
                        .selectable(selected, role = Role.RadioButton, onClick = {
                            pulse()
                            if (!selected) {
                                request = null
                                preview = index == 1
                                prefs.edit().putBoolean("preview", preview).apply()
                            }
                        }).heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selected) {
                                Text("✓", Modifier.clearAndSetSemantics {}, color = SpaceInk,
                                    fontWeight = FontWeight.Black, fontSize = 15.sp)
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(label, color = SpaceInk, fontSize = 15.sp, lineHeight = 21.sp,
                                textAlign = TextAlign.Center, fontWeight = if (selected) FontWeight.Black else FontWeight.Bold)
                        }
                    }
                }
            }
            // A result must never turn the "check" button under a finger into a browser link.
            if (candidate?.newer == true) {
                Spacer(Modifier.height(8.dp))
                GardenButton(if (candidate.apk == null) "查看发行页" else "下载更新", Modifier.fillMaxWidth()) {
                    pulse()
                    val link = feed.link(candidate)
                    openFailed = runCatching {
                        if (open != null) open(link) else context.startActivity(browserIntent(link))
                    }.isFailure
                }
            }
            if (openFailed) {
                Text("无法打开浏览器", Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = Color(0xFF993A24), fontSize = 15.sp)
            }
        }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                GardenButton("关闭", Modifier.weight(1f), primary = false, onClick = { pulse(); close() })
                GardenButton("检查更新", Modifier.weight(1f), primary = candidate?.newer != true, enabled = !busy) {
                    pulse()
                    request = CheckRequest(preview)
                }
            }
        }
    }
}

@Composable
private fun VersionRow(
    key: String, value: String, busy: Boolean = false, error: Boolean = false, announce: Boolean = false
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(key, color = InfoBlue, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.width(10.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (busy) {
                InfoBusyIcon()
                Spacer(Modifier.width(6.dp))
            }
            Text(value, Modifier.semantics { if (announce) liveRegion = LiveRegionMode.Polite },
                color = if (error) Color(0xFF993A24) else SpaceInk, textAlign = TextAlign.End,
                fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
