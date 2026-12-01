@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.bananaflavoredyam.picsift

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun FilterScreen(vm: MainViewModel) {
    BackHandler { vm.screen = Screen.Home }

    val f = vm.filter
    val all = vm.allMedia
    val folders = remember(all) { vm.folders() }
    // 폴더·종류 조건까지만 적용한 목록 (연도·월 선택지를 만들 때 써요)
    val base = remember(all, f.folderIds, f.kind) { all.filter { vm.baseMatch(f, it) } }
    val years = remember(base) { base.map { it.year }.distinct().sortedDescending() }
    val monthCounts = remember(base, f.year) {
        base.filter { it.year == f.year }.groupingBy { it.month }.eachCount()
    }
    val matches = remember(f, all, vm.pendingIds, vm.keptIds) { vm.matching(f) }
    val sessionSize = if (f.limit > 0) minOf(f.limit, matches.size) else matches.size
    var showRangePicker by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("무엇을 정리할까요?") },
                navigationIcon = {
                    IconButton(onClick = { vm.screen = Screen.Home }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Text(
                        "조건에 맞는 것 ${matches.size}개",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { vm.startSession() },
                        enabled = sessionSize > 0,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        Text(
                            if (sessionSize > 0) "${sessionSize}장 정리 시작" else "조건에 맞는 사진이 없어요",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        },
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Section("폴더 (여러 개 고를 수 있어요)") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FilterChip(
                        selected = f.folderIds.isEmpty(),
                        onClick = { vm.filter = f.copy(folderIds = emptySet()) },
                        label = { Text("전체 ${all.size}") },
                    )
                    folders.forEach { folder ->
                        val selected = folder.id in f.folderIds
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val ids = if (selected) f.folderIds - folder.id else f.folderIds + folder.id
                                vm.filter = f.copy(folderIds = ids)
                            },
                            label = { Text("${folderLabel(folder.name)} ${folder.count}") },
                        )
                    }
                }
            }

            Section("종류") {
                ChoiceRow(
                    options = listOf(MediaKind.ALL to "전체", MediaKind.PHOTO to "사진만", MediaKind.VIDEO to "동영상만"),
                    selected = f.kind,
                    onSelect = { vm.filter = f.copy(kind = it) },
                )
            }

            Section("기간") {
                ChoiceRow(
                    options = listOf(
                        PeriodMode.ALL to "전체",
                        PeriodMode.YEAR to "연도",
                        PeriodMode.MONTH to "월",
                        PeriodMode.RANGE to "직접 고르기",
                    ),
                    selected = f.periodMode,
                    onSelect = { mode ->
                        val year = if (f.year in years || years.isEmpty()) f.year else years.first()
                        vm.filter = f.copy(periodMode = mode, year = year)
                        if (mode == PeriodMode.RANGE && f.rangeStartDay == null) showRangePicker = true
                    },
                )
                when (f.periodMode) {
                    PeriodMode.YEAR, PeriodMode.MONTH -> {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            years.forEach { y ->
                                FilterChip(
                                    selected = f.year == y,
                                    onClick = { vm.filter = f.copy(year = y) },
                                    label = { Text("${y}년") },
                                )
                            }
                        }
                        if (f.periodMode == PeriodMode.MONTH) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                (1..12).forEach { m ->
                                    val count = monthCounts[m] ?: 0
                                    FilterChip(
                                        selected = f.month == m,
                                        onClick = { vm.filter = f.copy(month = m) },
                                        enabled = count > 0,
                                        label = { Text("${m}월") },
                                    )
                                }
                            }
                        }
                    }
                    PeriodMode.RANGE -> {
                        Spacer(Modifier.height(10.dp))
                        val start = f.rangeStartDay
                        OutlinedButton(onClick = { showRangePicker = true }) {
                            Text(
                                if (start == null) "날짜 범위 고르기"
                                else "${formatEpochDay(start)} ~ ${formatEpochDay(f.rangeEndDay ?: start)}"
                            )
                        }
                    }
                    PeriodMode.ALL -> {}
                }
            }

            Section("순서") {
                ChoiceRow(
                    options = listOf(Order.NEWEST to "최신순", Order.OLDEST to "오래된순", Order.RANDOM to "랜덤"),
                    selected = f.order,
                    onSelect = { vm.filter = f.copy(order = it) },
                )
            }

            Section("한 번에 몇 장씩") {
                ChoiceRow(
                    options = listOf(30 to "30장", 50 to "50장", 100 to "100장", 200 to "200장", 500 to "500장", 0 to "전부"),
                    selected = f.limit,
                    onSelect = { vm.filter = f.copy(limit = it) },
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("이미 본 사진도 포함", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "보관하기로 했던 사진도 다시 보여줘요",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = f.includeSeen, onCheckedChange = { vm.filter = f.copy(includeSeen = it) })
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showRangePicker) {
        RangePickerDialog(
            onDismiss = { showRangePicker = false },
            onConfirm = { startDay, endDay ->
                vm.filter = vm.filter.copy(
                    periodMode = PeriodMode.RANGE,
                    rangeStartDay = startDay,
                    rangeEndDay = endDay,
                )
                showRangePicker = false
            },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun RangePickerDialog(onDismiss: () -> Unit, onConfirm: (Long, Long) -> Unit) {
    val state = rememberDateRangePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val start = state.selectedStartDateMillis
                    if (start != null) {
                        val end = state.selectedEndDateMillis ?: start
                        onConfirm(toEpochDay(start), toEpochDay(end))
                    }
                },
                enabled = state.selectedStartDateMillis != null,
            ) { Text("확인") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        },
    ) {
        DateRangePicker(state = state, modifier = Modifier.weight(1f))
    }
}

// DatePicker는 UTC 자정 기준 millis를 돌려줘요.
private fun toEpochDay(utcMillis: Long): Long = Math.floorDiv(utcMillis, 86_400_000L)

@Suppress("unused")
private fun todayEpochDay(): Long = LocalDate.now().toEpochDay()
