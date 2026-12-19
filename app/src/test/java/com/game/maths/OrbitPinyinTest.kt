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
