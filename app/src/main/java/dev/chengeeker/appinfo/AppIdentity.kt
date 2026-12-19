package dev.chengeeker.appinfo

import android.content.Context
import com.game.maths.BuildConfig

internal const val appName = "数学星球"
internal val appVersion: String = BuildConfig.VERSION_NAME
internal val buildNumber: Long = BuildConfig.VERSION_CODE.toLong()
internal val releaseFeed = ReleaseFeed("MathPlanet")

internal fun Context.privacyText(): String = resources.openRawResource(com.game.maths.R.raw.privacy_policy)
    .bufferedReader().use { it.readText().replace("\r\n", "\n").trim() }
