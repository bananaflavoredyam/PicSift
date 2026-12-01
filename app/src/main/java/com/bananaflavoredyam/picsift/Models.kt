package com.bananaflavoredyam.picsift

import android.content.IntentSender
import android.net.Uri
import java.time.LocalDate

/** 갤러리의 사진 또는 동영상 하나 */
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val bucketId: Long,
    val bucketName: String,
    val dateMillis: Long,
    val year: Int,
    val month: Int,
    val epochDay: Long,
    val size: Long,
    val durationMs: Long,
)

data class Folder(val id: Long, val name: String, val count: Int, val size: Long)

enum class Screen { Home, Filter, Swipe, Trash }
enum class Order { NEWEST, OLDEST, RANDOM }
enum class MediaKind { ALL, PHOTO, VIDEO }
enum class PeriodMode { ALL, YEAR, MONTH, RANGE }

/** 정리할 사진을 고르는 조건. 모든 조건은 서로 겹쳐서(AND) 적용돼요. */
data class FilterState(
    val folderIds: Set<Long> = emptySet(), // 비어 있으면 전체 폴더
    val kind: MediaKind = MediaKind.ALL,
    val periodMode: PeriodMode = PeriodMode.ALL,
    val year: Int = LocalDate.now().year,
    val month: Int = LocalDate.now().monthValue,
    val rangeStartDay: Long? = null, // LocalDate.toEpochDay()
    val rangeEndDay: Long? = null,
    val order: Order = Order.NEWEST,
    val limit: Int = 100, // 0이면 전부
    val includeSeen: Boolean = false,
)

data class Decision(val item: MediaItem, val discarded: Boolean)

data class DayStats(
    val reviewed: Int = 0,
    val discarded: Int = 0,
    val discardedBytes: Long = 0L,
)

data class Totals(val trashedCount: Int = 0, val trashedBytes: Long = 0L)

data class MediaTarget(val id: Long, val uri: Uri, val size: Long)

data class TrashInfo(val items: List<MediaTarget>) {
    val count: Int get() = items.size
    val bytes: Long get() = items.sumOf { it.size }
}

enum class RequestKind { TRASH, DELETE_FOREVER }

/** 휴대폰 시스템에 보내는 삭제 요청 (확인창) */
class SystemRequest(
    val kind: RequestKind,
    val intentSender: IntentSender,
    val targets: List<MediaTarget>,
)
