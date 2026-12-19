package com.game.maths

import android.app.Activity
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

private const val POLICY_REVISION = 2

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
        val view = LocalView.current
        val settings = remember(context) {
            context.getSharedPreferences("math_planet_settings", Context.MODE_PRIVATE)
        }
        val pulse: () -> Unit = {
            if (settings.getBoolean("haptic", true)) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
        Box(Modifier.fillMaxSize().background(PlanetBackground))
        if (showPolicy) {
            PrivacyPolicyDialog(pulse, onClose = { showPolicy = false })
        } else {
            PlanetPrompt(
                title = "隐私提示",
                message = "数学星球可以离线游玩。练习进度保存在本机，练习统计可在家长数据中心管理。只有点击「检查更新」才会连接 GitHub 查询版本。" +
                    "\n\n未满 14 周岁的用户，请由监护人陪同阅读并确认。",
                primary = "开始使用", secondary = "查看隐私政策", secondaryColor = Color.White,
                dismissOutside = false, onDismiss = { (context as? Activity)?.finish() },
                onSecondary = { pulse(); showPolicy = true },
                onPrimary = {
                    pulse()
                    preferences.edit().putInt("acknowledged_revision", POLICY_REVISION).apply()
                    acknowledged = true
                }
            )
        }
    }
}

@Composable
internal fun PrivacyPolicyDialog(pulse: () -> Unit, onClose: () -> Unit) {
    dev.chengeeker.appinfo.AppDocument(true, pulse, onClose)
}
