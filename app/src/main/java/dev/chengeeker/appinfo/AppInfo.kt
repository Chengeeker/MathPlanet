package dev.chengeeker.appinfo

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.WindowManager.LayoutParams.MATCH_PARENT
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.game.maths.AdventureMenu
import com.game.maths.DefensePlant
import com.game.maths.GardenButton
import com.game.maths.OrbitSheetPanel
import com.game.maths.PlanetBackground
import com.game.maths.PlantPortrait
import com.game.maths.R
import com.game.maths.SmallPill
import com.game.maths.SpaceInk
import com.game.maths.gardenSurface
import com.game.maths.orbitScroll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

internal val InfoBlue = Color(0xFF34486B)

@Composable
internal fun InfoBusyIcon() {
    PlantPortrait(DefensePlant.SUN, Modifier.size(32.dp).clearAndSetSemantics {
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }, animate = true)
}

@Composable
internal fun AppInfoPrompt(
    title: String, detail: String, close: () -> Unit, modifier: Modifier = Modifier,
    body: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Keep the actions reachable even when the content needs to scroll.
        OrbitSheetPanel(modifier.widthIn(max = 510.dp).fillMaxWidth(.94f).padding(vertical = 8.dp),
            body = {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.mascot), contentDescription = null,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = .8f)).padding(4.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, Modifier.semantics { heading() }, color = SpaceInk,
                            fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black)
                        Text(detail, color = InfoBlue, fontSize = 15.sp, lineHeight = 22.sp)
                    }
                }
                body()
            }, actions = actions)
    }
}

internal class AppInfoActions(
    val check: () -> Unit,
    val licenses: () -> Unit,
    val privacy: () -> Unit,
    val about: () -> Unit
)

@Composable
internal fun rememberAppInfo(pulse: () -> Unit): AppInfoActions {
    var checking by remember { mutableStateOf(false) }
    var document by rememberSaveable { mutableStateOf<String?>(null) }
    if (checking) UpdateDialog(releaseFeed, appVersion, buildNumber, pulse) { checking = false }
    document?.let { page ->
        if (page == "about") {
            AppInfoPrompt("关于应用", "$appName\n版本 $appVersion（$buildNumber）", { document = null }) {
                GardenButton("关闭", Modifier.fillMaxWidth()) { pulse(); document = null }
            }
        } else {
            AppDocument(page == "privacy", pulse) { document = null }
        }
    }
    return remember {
        AppInfoActions({ checking = true }, { document = "licenses" }, { document = "privacy" }, { document = "about" })
    }
}

private data class Notice(val name: String, val license: String, val path: String)

private fun Context.assetText(path: String) = assets.open(path).bufferedReader().use { it.readText().replace("\r\n", "\n").trim() }

private fun Context.notices(): List<Notice> {
    val index = JSONArray(assetText("app_info/notices.json"))
    return List(index.length()) { i ->
        val item = index.getJSONObject(i)
        Notice(item.getString("name"), item.getString("license"), item.getString("path"))
    }
}

@Composable
internal fun AppDocument(privacy: Boolean, pulse: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    var selected by rememberSaveable(privacy) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    var notices by remember { mutableStateOf<List<Notice>?>(null) }
    var content by remember(selected) { mutableStateOf<String?>(null) }
    var failed by remember(selected) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val back: () -> Unit = { if (selected != null) selected = null else close() }
    val title = selected ?: if (privacy) "隐私政策" else "开放源代码许可"
    LaunchedEffect(privacy, selected, retry) {
        failed = false
        val name = selected
        try {
            if (!privacy && notices == null) notices = withContext(Dispatchers.IO) { context.notices() }
            if (privacy || name != null) {
                val path = notices?.firstOrNull { it.name == name }?.path
                content = withContext(Dispatchers.IO) {
                    if (privacy) context.privacyText() else context.assetText(requireNotNull(path))
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed = true
        }
    }
    Dialog(
        onDismissRequest = back,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val surface = Color(0xFF81D8FF)
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(window, surface) {
            if (window == null) return@LaunchedEffect
            window.setLayout(MATCH_PARENT, MATCH_PARENT)
            window.setBackgroundDrawable(ColorDrawable(surface.toArgb()))
            if (Build.VERSION.SDK_INT >= 29) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT < 35) {
                @Suppress("DEPRECATION")
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
            val darkIcons = surface.luminance() > 0.5f
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = darkIcons
                isAppearanceLightNavigationBars = darkIcons
            }
        }
        // Keep the opaque artwork under both system bars. Only the reader is inset.
        val readingDensity = LocalDensity.current
        AdventureMenu(Modifier.fillMaxSize().background(PlanetBackground)) { _, _ ->
            Column(Modifier.widthIn(max = 760.dp).fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SmallPill("返回") { pulse(); back() }
                    Text(title, Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
                        color = SpaceInk, fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(8.dp))
                when {
                    failed -> GardenButton("读取失败，点此重试", Modifier.align(Alignment.CenterHorizontally)) { pulse(); retry++ }
                    !privacy && selected == null && notices != null -> {
                        LazyColumn(Modifier.fillMaxSize(), state = listState,
                            verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                            items(notices.orEmpty(), key = { it.name }) { item ->
                                Row(Modifier.fillMaxWidth().gardenSurface()
                                    .clickable(role = Role.Button) { pulse(); selected = item.name }
                                    .heightIn(min = 76.dp).padding(horizontal = 18.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, color = SpaceInk, fontSize = 17.sp,
                                            lineHeight = 23.sp, fontWeight = FontWeight.Bold)
                                        Text(item.license, color = InfoBlue, fontSize = 14.sp, lineHeight = 21.sp)
                                    }
                                    Text("›", color = InfoBlue, fontSize = 26.sp, fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(start = 10.dp).clearAndSetSemantics { })
                                }
                            }
                        }
                    }
                    content != null -> key(title) {
                        Column(Modifier.fillMaxWidth().weight(1f).gardenSurface()
                            .orbitScroll(rememberScrollState(), light = true, innerPadding = true)
                            .padding(horizontal = 18.dp, vertical = 16.dp)) {
                            CompositionLocalProvider(LocalDensity provides readingDensity) {
                                SelectionContainer {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        if (privacy) {
                                            Text("$appName 隐私政策", Modifier.semantics { heading() },
                                                color = SpaceInk, fontSize = 21.sp, lineHeight = 28.sp,
                                                fontWeight = FontWeight.Black)
                                            content.orEmpty().split("\n\n").forEach { paragraph ->
                                                val section = paragraph.firstOrNull()?.isDigit() == true && ". " in paragraph.take(4)
                                                Text(paragraph,
                                                    if (section) Modifier.padding(top = 8.dp).semantics { heading() } else Modifier,
                                                    color = SpaceInk, fontSize = if (section) 18.sp else 16.sp,
                                                    lineHeight = if (section) 26.sp else 24.sp,
                                                    fontWeight = if (section) FontWeight.Bold else FontWeight.Normal)
                                            }
                                        } else {
                                            Text(content.orEmpty(), color = SpaceInk, fontSize = 15.sp, lineHeight = 22.sp)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    else -> Row(Modifier.align(Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically) {
                        InfoBusyIcon()
                        Text("正在读取…", color = SpaceInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
