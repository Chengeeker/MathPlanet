package com.game.maths

/** Keep tap sounds independent of translated text. A warning is not a wrong answer. */
internal enum class BoardCue { TAP, OPEN, REWARD }
internal data class BoardFeedback(val message: String, val cue: BoardCue)

internal fun SunChange.signedAmount() = if (amount > 0) "+$amount" else "−${-amount}"

// Keep the cost on the deployment strip, away from the arriving unit and high spikes.
internal fun SunChange.labelColumn(reverse: Boolean) = when {
    !reverse || amount >= 0 || col !in 6..8 -> col + .5f
    col == 8 -> 6.7f
    else -> 8.4f
}

internal fun DefenseEngine.playCell(row: Int, col: Int): BoardFeedback {
    val battle = special
    val vaseCount = battle?.vases?.size
    val picked = battle?.picked
    val uses = picked?.uses
    val oldPlants = plants.size
    val oldPoints = garden?.arcade?.points
    val oldCards = battle?.cards?.size
    val oldShots = shots.size
    val oldSelection = selected
    val message = tapCell(row, col)
    val cue = when {
        vaseCount != battle?.vases?.size -> BoardCue.OPEN
        uses != picked?.uses || oldPlants != plants.size || oldPoints != garden?.arcade?.points ||
            oldCards != battle?.cards?.size || oldShots != shots.size ||
            oldSelection != null && selected == null -> BoardCue.REWARD
        else -> BoardCue.TAP
    }
    return BoardFeedback(message, cue)
}

internal val GardenRun.unitLabel: String get() = if (multiFlag) "旗" else "盘"

internal fun GardenRun.recordLabel(previousBest: Int): String {
    val record = maxOf(completed, previousBest)
    return when {
        completed > previousBest -> "新纪录 · $record $unitLabel"
        record > 0 -> "最好 $record $unitLabel"
        else -> "挑战第 1 $unitLabel"
    }
}

internal fun GardenRun.setupTitle(): String = when {
    resting && survival -> "已守住 $completed 旗 · 换卡整备"
    resting -> "第 $completed 盘过关！"
    level.endless && survival -> "${level.title}无尽版"
    level.endless -> level.title
    else -> "${level.label} · ${level.title}"
}

internal fun GardenRun.refitHint(): String {
    val general = "点选已带的卡即可换下，阵地保留"
    if (!level.endless) return general
    val enemies = level.survivalPreview(nextFlag).flatMap { it.second }
    return when {
        ZombieKind.BALLOON in enemies -> "防气球，带三叶草或仙人掌"
        ZombieKind.DIGGER in enemies -> "防矿工，带分裂豆或火爆辣椒"
        ZombieKind.CATAPULT in enemies -> "用叶子保护伞保护后排，地刺拦车"
        ZombieKind.POGO in enemies -> "用高坚果挡住跳跳僵尸"
        ZombieKind.LADDER in enemies -> "留意扶梯僵尸，它能爬过高坚果"
        ZombieKind.ZAMBONI in enemies -> "用地刺拦住冰车"
        else -> general
    }
}

internal fun GardenRun.setupGoal(game: DefenseEngine): String = when {
    resting && survival -> "第 $nextFlag 旗 · 保留阵地、阳光和冷却时间，可换卡。每旗手答 3 题，植物击倒 2 个。"
    reverse && puzzle != null && resting -> {
        val carry = puzzle.carry(completed)
        "剩 ${puzzle.budget} 阳光，最多带入 200。带入 $carry ＋ 补给 ${puzzle.allowance(completed)} ＝ 下盘 ${puzzle.nextBudget(completed)} 阳光"
    }
    reverse && puzzle != null -> "开局 ☀ ${puzzle.nextBudget(completed)} · 吃掉一株向日葵得 125 阳光，夺取五颗星${if (level.endless) "后继续下一盘" else "就过关"}。"
    puzzle != null -> {
        val start = when {
            resting -> "保留 ${game.lives} 颗心和 ${game.mowerRows.size} 辆清扫车。第 $nextFlag 盘"
            level.endless -> "一盘接一盘！第 1 盘"
            else -> "本关"
        }
        "$start · 砸完 ${puzzle.vaseCount(completed)} 个罐子，答对 ${puzzle.answerGoal(completed)} 题，植物击倒 ${puzzle.killGoal(completed)} 个并清场。"
    }
    else -> level.objective
}

internal fun GardenRun.resultDetail(game: DefenseEngine, previousBest: Int): String {
    val shortfall = if (reverse && !game.won && puzzle != null && game.zombies.isEmpty()) {
        val min = game.special?.cards?.minOfOrNull { it.price }
        if (min != null && puzzle.budget < min) "剩 ${puzzle.budget} 阳光，最少需要 $min。 " else ""
    } else ""
    val achievement = when {
        multiFlag -> "已守住 $completed 旗"
        reverse -> "完成 $completed 盘 · 夺星 ${puzzle!!.captured.size}/5"
        task == GardenTask.AQUARIUM -> if (game.won) "已换得奖杯" else "小鱼饿跑了，注意喂食"
        level.endless -> "已完成 $completed 盘"
        game.won -> "核心生命 ${game.lives}/5"
        else -> "核心已被突破，试试换一种布阵。"
    }
    return shortfall + achievement + if (level.endless) " · " + recordLabel(previousBest) else ""
}
