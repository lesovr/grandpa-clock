package com.grandpa.clockwidget

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object LunarCalendar {

    data class LunarDate(
        val year: Int,
        val month: Int,
        val day: Int,
        val isLeap: Boolean,
        val ganZhiYear: String,
        val zodiac: String,
        val monthText: String,
        val dayText: String,
        val festival: String?
    ) {
        fun formatCompact(): String {
            val base = "农历 ${if (isLeap) "闰" else ""}$monthText$dayText"
            return if (!festival.isNullOrEmpty()) "$base · $festival" else base
        }

        fun formatFull(): String {
            val base = "农历 $ganZhiYear${zodiac}年 ${if (isLeap) "闰" else ""}$monthText$dayText"
            return if (!festival.isNullOrEmpty()) "$base · $festival" else base
        }
    }

    private val LUNAR_INFO = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
        0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5d0, 0x14573, 0x052d0, 0x0a9a8, 0x0e950, 0x06aa0,
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b5a0, 0x195a6,
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0,
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
        0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252,
        0x0d520
    )

    private val TIAN_GAN = arrayOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
    private val DI_ZHI = arrayOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")
    private val ZODIAC = arrayOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")
    private val LUNAR_MONTHS = arrayOf(
        "正月", "二月", "三月", "四月", "五月", "六月",
        "七月", "八月", "九月", "十月", "冬月", "腊月"
    )
    private val LUNAR_DAYS = arrayOf(
        "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
        "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
        "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
    )

    private fun leapMonth(y: Int): Int = LUNAR_INFO[y - 1900] and 0xf
    private fun leapDays(y: Int): Int = if (leapMonth(y) != 0) {
        if ((LUNAR_INFO[y - 1900] and 0x10000) != 0) 30 else 29
    } else 0
    private fun monthDays(y: Int, m: Int): Int =
        if ((LUNAR_INFO[y - 1900] and (0x10000 shr m)) != 0) 30 else 29
    private fun yearDays(y: Int): Int {
        var total = 348
        val info = LUNAR_INFO[y - 1900]
        var mask = 0x8000
        while (mask > 0x8) {
            if ((info and mask) != 0) total++
            mask = mask shr 1
        }
        return total + leapDays(y)
    }

    fun fromSolar(date: LocalDate): LunarDate {
        val base = LocalDate.of(1900, 1, 31)
        var offset = ChronoUnit.DAYS.between(base, date).toInt().coerceAtLeast(0)
        var ly = 1900
        while (ly < 2100 && offset > 0) {
            val yd = yearDays(ly)
            if (offset < yd) break
            offset -= yd
            ly++
        }
        val lmLeap = leapMonth(ly)
        var isLeap = false
        var lm = 1
        while (lm <= 12 && offset > 0) {
            val md = if (lmLeap > 0 && lm == (lmLeap + 1) && !isLeap) {
                lm--; isLeap = true; leapDays(ly)
            } else monthDays(ly, lm)
            if (offset < md) break
            offset -= md
            if (isLeap && lm == lmLeap) isLeap = false
            lm++
        }
        if (offset == 0 && lmLeap > 0 && lm == lmLeap + 1) {
            if (isLeap) isLeap = false else { isLeap = true; lm-- }
        }
        val ld = offset + 1
        val ganZhi = TIAN_GAN[(ly - 4) % 10] + DI_ZHI[(ly - 4) % 12]
        val zodiac = ZODIAC[(ly - 4) % 12]
        val monthText = LUNAR_MONTHS[(lm - 1).coerceIn(0, 11)]
        val dayText = LUNAR_DAYS[(ld - 1).coerceIn(0, 29)]
        return LunarDate(ly, lm, ld, isLeap, ganZhi, zodiac, monthText, dayText, getFestival(ly, lm, ld, isLeap))
    }

    private fun getFestival(ly: Int, lm: Int, ld: Int, isLeap: Boolean): String? {
        if (isLeap) return null
        if (lm == 12 && ld == monthDays(ly, 12)) return "除夕"
        return when (lm * 100 + ld) {
            101 -> "春节"
            115 -> "元宵节"
            202 -> "龙抬头"
            505 -> "端午节"
            707 -> "七夕"
            715 -> "中元节"
            815 -> "中秋节"
            909 -> "重阳节"
            1208 -> "腊八节"
            1223 -> "小年"
            else -> null
        }
    }

    fun formatSolarCompact(date: LocalDate): String {
        val weekNames = arrayOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
        return "${date.monthValue}月${date.dayOfMonth}日 ${weekNames[date.dayOfWeek.value - 1]}"
    }

    fun formatSolarFull(date: LocalDate): String {
        val weekNames = arrayOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
        return "${date.year}年${date.monthValue}月${date.dayOfMonth}日 ${weekNames[date.dayOfWeek.value - 1]}"
    }
}
