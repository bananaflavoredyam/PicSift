package com.bananaflavoredyam.picsift

import android.content.Context
import java.io.File
import java.time.LocalDate

/**
 * id 목록을 파일에 한 줄씩 덧붙여 저장해요. ("+123" 추가, "-123" 제거)
 * 스와이프할 때마다 바로 기록하니까 앱이 갑자기 꺼져도 남아 있어요.
 */
class IdLog(private val file: File) {

    fun load(): LinkedHashSet<Long> {
        val set = LinkedHashSet<Long>()
        if (!file.exists()) return set
        try {
            file.forEachLine { line ->
                if (line.length >= 2) {
                    val id = line.substring(1).toLongOrNull()
                    if (id != null) {
                        when (line[0]) {
                            '+' -> set.add(id)
                            '-' -> set.remove(id)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        // 기록이 너무 길어지면 정리해서 다시 써요.
        if (file.length() > (set.size + 200) * 24L) rewrite(set)
        return set
    }

    fun add(id: Long) = append("+$id\n")

    fun remove(id: Long) = append("-$id\n")

    private fun append(text: String) {
        try {
            file.appendText(text)
        } catch (_: Exception) {
        }
    }

    fun rewrite(ids: Collection<Long>) {
        try {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(ids.joinToString(separator = "") { "+$it\n" })
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }
}

/** 임시 휴지통, 본 사진 기록, 하루 통계, 목표를 저장해요. */
class Store(context: Context) {

    private val prefs = context.getSharedPreferences("picsift", Context.MODE_PRIVATE)

    val pending = IdLog(File(context.filesDir, "pending_trash.log"))
    val kept = IdLog(File(context.filesDir, "kept.log"))

    var goal: Int
        get() = prefs.getInt("goal", 100)
        set(value) {
            prefs.edit().putInt("goal", value).apply()
        }

    fun day(date: LocalDate): DayStats {
        val k = date.toString()
        return DayStats(
            reviewed = prefs.getInt("rev_$k", 0),
            discarded = prefs.getInt("disc_$k", 0),
            discardedBytes = prefs.getLong("discb_$k", 0L),
        )
    }

    fun today(): DayStats = day(LocalDate.now())

    /** sign = +1 (스와이프) 또는 -1 (되돌리기) */
    fun record(discarded: Boolean, size: Long, sign: Int): DayStats {
        val now = LocalDate.now()
        val k = now.toString()
        val d = day(now)
        val editor = prefs.edit().putInt("rev_$k", maxOf(0, d.reviewed + sign))
        if (discarded) {
            editor.putInt("disc_$k", maxOf(0, d.discarded + sign))
            editor.putLong("discb_$k", maxOf(0L, d.discardedBytes + sign * size))
        }
        editor.apply()
        return day(now)
    }

    /** 임시 휴지통에서 살린 만큼 오늘의 '버림' 기록을 줄여요. */
    fun adjustDiscarded(count: Int, bytes: Long): DayStats {
        val now = LocalDate.now()
        val k = now.toString()
        val d = day(now)
        prefs.edit()
            .putInt("disc_$k", maxOf(0, d.discarded + count))
            .putLong("discb_$k", maxOf(0L, d.discardedBytes + bytes))
            .apply()
        return day(now)
    }

    /** 목표를 채운 날이 며칠 연속인지 */
    fun streak(goal: Int): Int {
        var date = LocalDate.now()
        if (day(date).reviewed < goal) date = date.minusDays(1)
        var count = 0
        while (count < 3650 && day(date).reviewed >= goal) {
            count += 1
            date = date.minusDays(1)
        }
        return count
    }

    fun totals(): Totals = Totals(
        trashedCount = prefs.getInt("total_count", 0),
        trashedBytes = prefs.getLong("total_bytes", 0L),
    )

    fun addTrashed(count: Int, bytes: Long): Totals {
        val t = totals()
        prefs.edit()
            .putInt("total_count", t.trashedCount + count)
            .putLong("total_bytes", t.trashedBytes + bytes)
            .apply()
        return totals()
    }
}
