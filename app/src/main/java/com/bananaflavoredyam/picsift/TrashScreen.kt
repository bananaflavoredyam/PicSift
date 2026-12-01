@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.bananaflavoredyam.picsift

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

@Composable
fun TrashScreen(vm: MainViewModel) {
    BackHandler { vm.screen = Screen.Home }

    val list = vm.pendingItems()
    val bytes = list.sumOf { it.size }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var preview by remember { mutableStateOf<MediaItem?>(null) }
    val busy = vm.systemRequest != null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("임시 휴지통")
                        Text(
                            "${list.size}개 · ${formatBytes(bytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.screen = Screen.Home }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                actions = {
                    if (selected.isNotEmpty()) {
                        TextButton(onClick = { selected = emptySet() }) { Text("선택 해제") }
                    } else if (list.isNotEmpty()) {
                        TextButton(onClick = { selected = list.map { it.id }.toSet() }) { Text("전체 선택") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            if (list.isNotEmpty()) {
                Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp)
                    ) {
                        if (selected.isNotEmpty()) {
                            Button(
                                onClick = {
                                    vm.restore(selected)
                                    selected = emptySet()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KeepGreen),
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                            ) { Text("선택한 ${selected.size}개 살리기", style = MaterialTheme.typography.titleMedium) }
                        } else {
                            Text(
                                "살릴 것만 눌러서 고르고, 나머지는 한 번에 보내요. 길게 누르면 크게 볼 수 있어요.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { vm.sendPendingToPhoneTrash() },
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(containerColor = DiscardRed),
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                            ) {
                                Text(
                                    "${list.size}개 모두 휴대폰 휴지통으로",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "휴대폰 휴지통에서는 30일 동안 복구할 수 있어요",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        },
    ) { pad ->
        if (list.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "비어 있어요.\n정리 화면에서 위로 밀어 버린 사진이 여기 모여요.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 108.dp),
                contentPadding = PaddingValues(
                    start = 4.dp,
                    end = 4.dp,
                    top = pad.calculateTopPadding() + 4.dp,
                    bottom = pad.calculateBottomPadding() + 4.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(list, key = { it.id }) { m ->
                    val isSelected = m.id in selected
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { selected = if (isSelected) selected - m.id else selected + m.id },
                                onLongClick = { preview = m },
                            )
                    ) {
                        AsyncImage(
                            model = m.uri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (m.isVideo) {
                            Text(
                                "▶ ${formatDuration(m.durationMs)}",
                                color = Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                        if (isSelected) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(KeepGreen.copy(alpha = 0.45f))
                            )
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "살리기로 선택됨",
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    val shown = preview
    if (shown != null) {
        Dialog(
            onDismissRequest = { preview = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { preview = null }
                    .padding(12.dp)
            ) {
                MediaCard(item = shown, playVideo = true, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
