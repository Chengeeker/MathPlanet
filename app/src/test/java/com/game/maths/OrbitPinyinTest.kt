package com.game.maths

import org.junit.Assert.assertEquals
import org.junit.Test

class OrbitPinyinTest {
    // Stub just the ICU result. The production override logic must also work on a JVM.
    private fun corrected(text: String, afterNumber: Boolean = false): String {
        val syllables = MutableList(text.length) { "_" }
        PinyinReadings.correctReadings(text, syllables, afterNumber)
        return syllables.joinToString(" ")
    }

    @Test fun routeAndInstructionLabelsKeepAllOccurrencesAndSurroundingWords() {
        assertEquals("_ dì tú _ dì diǎn _ dì diǎn", corrected("点地图选地点换地点"))
        assertEquals("tiǎo zhàn _ _ zháo jí", corrected("挑战不用着急"))
        assertEquals("zhǐ gù zhe _ _", corrected("只顾着防守"))
        assertEquals("chéng zhǎng tè cháng lěi jī", corrected("成长特长累积"))
    }

    @Test fun sameCharacterCanHaveDifferentReadingsInTheSameLine() {
        assertEquals("kòng dì kōng zhōng kòng gé", corrected("空地空中空格"))
        assertEquals("bǔ jǐ jiāo gěi", corrected("补给交给"))
        assertEquals("fǎn huán hái kě _", corrected("返还还可以"))
        assertEquals("guān qiǎ kǎ pái", corrected("关卡卡牌"))
        assertEquals("zhī hái huì", corrected("只还会", afterNumber = true))
        assertEquals("_ _", corrected("只在"))
    }

    @Test fun adventureLabelsResolveOnlyTheAmbiguousWords() {
        assertEquals("tiáo zhěng _ _", corrected("调整题目"))
        assertEquals("dá tí zǎn shèng shuǐ", corrected("答题攒圣水"))
        assertEquals("bù shù kǎ shǔ xìng", corrected("步数卡属性"))
        assertEquals("pào tǎ fáng yù tǎ", corrected("炮塔防御塔"))
        assertEquals("xuǎn zé shù xué _ _", corrected("选择数学冒险"))
        assertEquals("kǎ pái _ _ _", corrected("卡牌攻城战"))
        assertEquals("_ _ dà hēng", corrected("开店大亨"))
        assertEquals("dá tí zhuàn jīn bì", corrected("答题赚金币"))
        assertEquals("sān zhī _ _ _", corrected("三只相同的"))
        assertEquals("dá tí zǎn néng liàng", corrected("答题攒能量"))
        assertEquals("hái néng _ _", corrected("还能邀请"))
        assertEquals("shí tou", corrected("石头"))
        assertEquals("_ _ _ hái shì _ _", corrected("走上路还是下路"))
        assertEquals("_ jǐ bù", corrected("走几步"))
        assertEquals("shù zì _ _ _ bù shù", corrected("数字牌算好步数"))
        assertEquals("_ jìn tóu _ dēng long", corrected("路尽头的灯笼"))
    }

    @Test fun gameActionsKeepCountersRowsAndOrdinalsDistinct() {
        assertEquals("dá duì yì tí", corrected("答对一题"))
        assertEquals("qiē huàn _ _", corrected("切换目标"))
        assertEquals("shàng zhèn dǎng zhù zhòng jī", corrected("上阵挡住重击"))
        assertEquals("yì pái qián pái hòu pái", corrected("一排前排后排"))
        assertEquals("tóng yì háng qián pái", corrected("同一行前排"))
        assertEquals("háng hòu pái", corrected("行后排", afterNumber = true))
        assertEquals("xíng chéng", corrected("行程", afterNumber = true))
        assertEquals("_ yī bō _ yì bō", corrected("第一波下一波"))
        assertEquals("_ yī zhī _ yì zhī", corrected("第一只下一只"))
        assertEquals("_ _ _ _", corrected("只攻击它"))
        assertEquals("dǎo xià", corrected("倒下"))
    }

    @Test fun countingInWorkedSolutionsUsesTheVerbReading() {
        val add = MathTeachingSteps.explainSingle(1, Operation.ADD, 3, 4)
        val subtract = MathTeachingSteps.explainSingle(7, Operation.SUBTRACT, 2, 5)
        for (example in listOf(add, subtract)) {
            val syllables = corrected(example).split(" ")
            val readings = example.indices.filter { example[it] == '数' }.map { syllables[it] }
            assertEquals(listOf("shǔ", "shǔ"), readings)
        }
        assertEquals("dào zhe shǔ", corrected("倒着数"))
        assertEquals("yí gè yí gè shǔ", corrected("一个一个数"))
        assertEquals("shù liàng hái chà _ _", corrected("数量还差多少"))
    }

    @Test fun establishedMathAndMusicReadingsStillApply() {
        assertEquals("shǔ yì shǔ shù zì fàn wéi", corrected("数一数数字范围"))
        assertEquals("yīn yuè lè yuán", corrected("音乐乐园"))
        assertEquals("shù xué mó fǎ", corrected("数学魔法"))
    }
}
