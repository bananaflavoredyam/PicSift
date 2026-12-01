package com.bananaflavoredyam.picsift

import android.app.Application
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = MediaRepository(app)
    private val store = Store(app)

    var screen by mutableStateOf(Screen.Home)
    var message by mutableStateOf<String?>(null)
    var celebrate by mutableStateOf(false)

    // ---- 갤러리 ----
    var loading by mutableStateOf(true)
        private set
    var allMedia by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    private var byId by mutableStateOf<Map<Long, MediaItem>>(emptyMap())
    private var refreshing = false

    // ---- 임시 휴지통 / 이미 본 사진 ----
    var pendingIds by mutableStateOf<Set<Long>>(emptySet())
        private set
    var keptIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    // ---- 정리 세션 ----
    var filter by mutableStateOf(FilterState())
    var queue by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var index by mutableIntStateOf(0)
        private set
    private val history = ArrayList<Decision>()
    var canUndo by mutableStateOf(false)
        private set
    var sessionDiscarded by mutableIntStateOf(0)
        private set
    var sessionDiscardedBytes by mutableLongStateOf(0L)
        private set

    // ---- 목표 / 통계 ----
    var goal by mutableIntStateOf(store.goal)
        private set
    var today by mutableStateOf(store.today())
        private set
    var streak by mutableIntStateOf(0)
        private set
    var totals by mutableStateOf(store.totals())
        private set
    var phoneTrash by mutableStateOf<TrashInfo?>(null)
        private set
    var resumeTick by mutableIntStateOf(0)
        private set

    // ---- 휴대폰 휴지통으로 보내기 / 영구 삭제 ----
    var systemRequest by mutableStateOf<SystemRequest?>(null)
        private set
    private val chunks = ArrayDeque<Pair<RequestKind, List<MediaTarget>>>()
    private var opCount = 0
    private var opBytes = 0L

    init {
        pendingIds = store.pending.load()
        keptIds = store.kept.load()
        streak = store.streak(goal)
    }

    val current: MediaItem? get() = queue.getOrNull(index)
    val next: MediaItem? get() = queue.getOrNull(index + 1)

    fun onResume() {
        today = store.today()
        streak = store.streak(goal)
        resumeTick += 1
    }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            try {
                val list = withContext(Dispatchers.IO) { repo.loadAll() }
                val map = list.associateBy { it.id }
                allMedia = list
                byId = map
                // 다른 앱에서 이미 지워진 사진은 기록에서 빼요.
                if (list.isNotEmpty()) {
                    val p = pendingIds.filterTo(LinkedHashSet<Long>()) { it in map }
                    if (p.size != pendingIds.size) {
                        pendingIds = p
                        store.pending.rewrite(p)
                    }
                    val k = keptIds.filterTo(HashSet<Long>()) { it in map }
                    if (k.size != keptIds.size) {
                        keptIds = k
                        store.kept.rewrite(k)
                    }
                }
            } catch (e: Exception) {
                message = "갤러리를 불러오지 못했어요: ${e.message}"
            } finally {
                loading = false
                refreshing = false
            }
            refreshPhoneTrash()
        }
    }

    fun pendingItems(): List<MediaItem> {
        val map = byId
        return pendingIds.mapNotNull { map[it] }
    }

    fun folders(): List<Folder> = allMedia
        .groupBy { it.bucketId }
        .map { (id, items) -> Folder(id, items.first().bucketName, items.size, items.sumOf { it.size }) }
        .sortedByDescending { it.count }

    /** 폴더 + 종류 조건 */
    fun baseMatch(f: FilterState, m: MediaItem): Boolean {
        val folderOk = f.folderIds.isEmpty() || m.bucketId in f.folderIds
        val kindOk = when (f.kind) {
            MediaKind.ALL -> true
            MediaKind.PHOTO -> !m.isVideo
            MediaKind.VIDEO -> m.isVideo
        }
        return folderOk && kindOk
    }

    private fun periodMatch(f: FilterState, m: MediaItem): Boolean = when (f.periodMode) {
        PeriodMode.ALL -> true
        PeriodMode.YEAR -> m.year == f.year
        PeriodMode.MONTH -> m.year == f.year && m.month == f.month
        PeriodMode.RANGE -> {
            val start = f.rangeStartDay
            if (start == null) true else m.epochDay in start..(f.rangeEndDay ?: start)
        }
    }

    /** 지금 조건에 맞는 사진 전체 (임시 휴지통에 있는 건 항상 제외) */
    fun matching(f: FilterState = filter): List<MediaItem> {
        val pending = pendingIds
        val kept = keptIds
        return allMedia.filter { m ->
            baseMatch(f, m) && periodMatch(f, m) &&
                m.id !in pending && (f.includeSeen || m.id !in kept)
        }
    }

    fun startSession() {
        val items = matching()
        if (items.isEmpty()) {
            message = "조건에 맞는 사진을 모두 봤어요"
            return
        }
        val ordered = when (filter.order) {
            Order.NEWEST -> items.sortedByDescending { it.dateMillis }
            Order.OLDEST -> items.sortedBy { it.dateMillis }
            Order.RANDOM -> items.shuffled()
        }
        queue = if (filter.limit > 0) ordered.take(filter.limit) else ordered
        index = 0
        history.clear()
        canUndo = false
        sessionDiscarded = 0
        sessionDiscardedBytes = 0L
        screen = Screen.Swipe
    }

    /** discard = true: 위로(버림), false: 아래로(보관) */
    fun decide(discard: Boolean) {
        val item = current ?: return
        if (discard) {
            pendingIds = LinkedHashSet(pendingIds).apply { add(item.id) }
            store.pending.add(item.id)
            sessionDiscarded += 1
            sessionDiscardedBytes += item.size
        } else {
            keptIds = HashSet(keptIds).apply { add(item.id) }
            store.kept.add(item.id)
        }
        val before = today.reviewed
        today = store.record(discard, item.size, 1)
        if (before < goal && today.reviewed >= goal) {
            celebrate = true
            streak = store.streak(goal)
        }
        history.add(Decision(item, discard))
        canUndo = true
        index += 1
    }

    fun undo() {
        val d = history.removeLastOrNull() ?: return
        if (d.discarded) {
            pendingIds = LinkedHashSet(pendingIds).apply { remove(d.item.id) }
            store.pending.remove(d.item.id)
            sessionDiscarded -= 1
            sessionDiscardedBytes -= d.item.size
        } else {
            keptIds = HashSet(keptIds).apply { remove(d.item.id) }
            store.kept.remove(d.item.id)
        }
        today = store.record(d.discarded, d.item.size, -1)
        streak = store.streak(goal)
        index = (index - 1).coerceAtLeast(0)
        canUndo = history.isNotEmpty()
    }

    /** 임시 휴지통에서 골라 살리기 (살린 건 '보관'으로 기록) */
    fun restore(ids: Set<Long>) {
        if (ids.isEmpty()) return
        val p = LinkedHashSet(pendingIds)
        val k = HashSet(keptIds)
        var count = 0
        var bytes = 0L
        for (id in ids) {
            if (p.remove(id)) {
                store.pending.remove(id)
                k.add(id)
                store.kept.add(id)
                count += 1
                bytes += byId[id]?.size ?: 0L
            }
        }
        pendingIds = p
        keptIds = k
        today = store.adjustDiscarded(-count, -bytes)
        message = "${count}개를 살렸어요"
    }

    fun changeGoal(value: Int) {
        store.goal = value
        goal = value
        streak = store.streak(value)
    }

    fun sendPendingToPhoneTrash() {
        val targets = pendingItems().map { MediaTarget(it.id, it.uri, it.size) }
        startRequests(RequestKind.TRASH, targets)
    }

    fun emptyPhoneTrash() {
        startRequests(RequestKind.DELETE_FOREVER, phoneTrash?.items.orEmpty())
    }

    private fun startRequests(kind: RequestKind, targets: List<MediaTarget>) {
        if (targets.isEmpty() || systemRequest != null) return
        chunks.clear()
        targets.chunked(CHUNK_SIZE).forEach { chunks.addLast(kind to it) }
        opCount = 0
        opBytes = 0L
        launchNext()
    }

    private fun launchNext() {
        val (kind, targets) = chunks.removeFirstOrNull() ?: return
        try {
            val resolver = getApplication<Application>().contentResolver
            val uris = targets.map { it.uri }
            val pendingIntent = when (kind) {
                RequestKind.TRASH -> MediaStore.createTrashRequest(resolver, uris, true)
                RequestKind.DELETE_FOREVER -> MediaStore.createDeleteRequest(resolver, uris)
            }
            systemRequest = SystemRequest(kind, pendingIntent.intentSender, targets)
        } catch (e: Exception) {
            chunks.clear()
            message = "요청을 만들지 못했어요: ${e.message}"
        }
    }

    /** 시스템 확인창의 결과 */
    fun onSystemResult(ok: Boolean) {
        val req = systemRequest ?: return
        systemRequest = null
        if (!ok) {
            chunks.clear()
            message = if (opCount > 0) {
                "${opCount}개까지 처리하고 멈췄어요"
            } else {
                "취소했어요. 임시 휴지통은 그대로예요."
            }
            refreshPhoneTrash()
            return
        }
        val ids = req.targets.mapTo(HashSet()) { it.id }
        val bytes = req.targets.sumOf { it.size }
        opCount += ids.size
        opBytes += bytes
        if (req.kind == RequestKind.TRASH) {
            val p = LinkedHashSet(pendingIds)
            p.removeAll(ids)
            pendingIds = p
            store.pending.rewrite(p)
            allMedia = allMedia.filter { it.id !in ids }
            byId = byId - ids
            totals = store.addTrashed(ids.size, bytes)
        }
        if (chunks.isEmpty()) {
            message = when (req.kind) {
                RequestKind.TRASH -> "${opCount}개(${formatBytes(opBytes)})를 휴대폰 휴지통으로 보냈어요"
                RequestKind.DELETE_FOREVER -> "${opCount}개(${formatBytes(opBytes)})를 영구 삭제했어요"
            }
            refreshPhoneTrash()
        } else {
            launchNext()
        }
    }

    fun refreshPhoneTrash() {
        viewModelScope.launch {
            phoneTrash = withContext(Dispatchers.IO) {
                runCatching { TrashInfo(repo.loadTrashed()) }.getOrNull()
            }
        }
    }

    companion object {
        const val CHUNK_SIZE = 300
    }
}
