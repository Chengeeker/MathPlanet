package com.game.maths

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private const val POLICY_REVISION = 1

@Composable
internal fun PrivacyNotice(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("math_planet_privacy", Context.MODE_PRIVATE)
    }
    var acknowledged by remember(preferences) {
        mutableStateOf(preferences.getInt("acknowledged_revision", 0) >= POLICY_REVISION)
    }
    var showPolicy by rememberSaveable { mutableStateOf(false) }

    if (acknowledged) {
        content()
    } else {
        Box(Modifier.fillMaxSize().background(PlanetBackground))
        if (showPolicy) {
            PrivacyPolicyDialog(onClose = { showPolicy = false })
        } else {
            AlertDialog(
                onDismissRequest = { (context as? Activity)?.finish() },
                properties = DialogProperties(dismissOnClickOutside = false),
                title = { Text("隐私提示") },
                text = {
                    Text(
                        "数学星球可以离线游玩。练习进度保存在这台设备，你可以在家长数据中心管理练习统计。" +
                            "\n\n未满 14 周岁的用户，请由监护人陪同阅读并确认。"
                    )
                },
                dismissButton = {
                    TextButton(onClick = { showPolicy = true }) { Text("查看隐私政策") }
                },
                confirmButton = {
                    Button(onClick = {
                        preferences.edit().putInt("acknowledged_revision", POLICY_REVISION).apply()
                        acknowledged = true
                    }) { Text("开始使用") }
                }
            )
        }
    }
}

@Composable
internal fun PrivacyPolicyDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val policyText = remember(context.resources) {
        context.resources.openRawResource(R.raw.privacy_policy).bufferedReader().use { it.readText() }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
                    TextButton(onClick = onClose) { Text("返回") }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Text(
                            "数学星球隐私政策",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall
                        )
                        SelectionContainer {
                            Text(
                                policyText.trim(),
                                modifier = Modifier.padding(vertical = 16.dp),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
