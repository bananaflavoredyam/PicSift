@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.bananaflavoredyam.picsift

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(vm: MainViewModel) {
    val context = LocalContext.current
    var showGoalDialog by remember { mutableStateOf(false) }
    var confirmEmpty by remember { mutableStateOf(false) }

    val galleryBytes = remember(vm.allMedia) { vm.allMedia.sumOf { it.size } }
    val pendingItems = vm.pendingItems()
    val pendingBytes = pendingItems.sumOf { it.size }
    val t = vm.today
    val goal = vm.goal

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(
                    "PicSift",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "오늘도 착착, 갤러리 정리",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // ---- 오늘의 정리 ----
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "오늘의 정리",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showGoalDialog = true }) {
                            Text("목표 ${goal}장 ✎")
                        }
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${t.reviewed}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            " / ${goal}장",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (t.reviewed.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "버리기로 한 것 ${t.discarded}장 · ${formatBytes(t.discardedBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "갤러리 전체 용량 대비 ${formatPercent(t.discardedBytes, galleryBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (t.reviewed >= goal) {
                        Spacer(Modifier.height(6.dp))
                        Text("🎉 오늘 목표 달성!", fontWeight = FontWeight.Bold)
                    }
                    if (vm.streak > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text("🔥 ${vm.streak}일 연속 목표 달성 중", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Button(
                onClick = { vm.screen = Screen.Filter },
                modifier = Modifier.fillMaxWidth().height(58.dp),
            ) {
                Text("정리 시작하기", style = MaterialTheme.typography.titleMedium)
            }

            // ---- 임시 휴지통 ----
            InfoCard(
                title = "임시 휴지통",
                value = "${pendingItems.size}개 · ${formatBytes(pendingBytes)}",
                sub = if (pendingItems.isEmpty()) "위로 밀어 버린 사진이 여기 모여요" else "눌러서 확인하고, 한 번에 휴대폰 휴지통으로 보내요",
                onClick = { vm.screen = Screen.Trash },
            )

            // ---- 갤러리 ----
            InfoCard(
                title = "내 갤러리",
                value = "${vm.allMedia.size}개 · ${formatBytes(galleryBytes)}",
                sub = "지금까지 PicSift로 휴대폰 휴지통에 보낸 것 ${vm.totals.trashedCount}개 · ${formatBytes(vm.totals.trashedBytes)}",
            )

            // ---- 휴대폰 휴지통 ----
            val phoneTrash = vm.phoneTrash
            if (phoneTrash != null) {
                InfoCard(
                    title = "휴대폰 휴지통",
                    value = "${phoneTrash.count}개 · ${formatBytes(phoneTrash.bytes)}",
                    sub = "30일 동안 복구할 수 있고, 그 뒤에 자동으로 지워져요. 지금 바로 공간을 비우려면 완전히 비우기를 누르세요.",
                    actionLabel = "완전히 비우기",
                    actionEnabled = phoneTrash.count > 0,
                    onAction = { confirmEmpty = true },
                )
            }

            // ---- 미디어 관리 권한 ----
            if (Build.VERSION.SDK_INT >= 31) {
                val canManage = remember(vm.resumeTick) { MediaStore.canManageMedia(context) }
                InfoCard(
                    title = "확인창 없이 바로 보내기",
                    value = if (canManage) "켜짐" else "꺼짐",
                    sub = if (canManage) {
                        "휴대폰 휴지통으로 보낼 때 확인창이 뜨지 않아요."
                    } else {
                        "켜두면 휴대폰 휴지통으로 보낼 때마다 뜨는 확인창을 건너뛸 수 있어요. (설정 > 미디어 관리 앱)"
                    },
                    actionLabel = if (canManage) null else "설정 열기",
                    onAction = {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_MANAGE_MEDIA,
                            Uri.parse("package:" + context.packageName),
                        )
                        runCatching { context.startActivity(intent) }
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showGoalDialog) {
        GoalDialog(
            current = goal,
            onDismiss = { showGoalDialog = false },
            onSave = {
                vm.changeGoal(it)
                showGoalDialog = false
            },
        )
    }

    if (confirmEmpty) {
        val info = vm.phoneTrash
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("휴대폰 휴지통 완전히 비우기") },
            text = {
                Text(
                    "휴대폰 휴지통에 있는 ${info?.count ?: 0}개(${formatBytes(info?.bytes ?: 0L)})를 영구 삭제해요. " +
                        "다시 되돌릴 수 없어요. 다른 앱이 휴지통에 넣은 항목도 함께 지워질 수 있어요."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmpty = false
                    vm.emptyPhoneTrash()
                }) { Text("영구 삭제", color = DiscardRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text("취소") }
            },
        )
    }
}

@Composable
private fun InfoCard(
    title: String,
    value: String,
    sub: String? = null,
    onClick: (() -> Unit)? = null,
    actionLabel: String? = null,
    actionEnabled: Boolean = true,
    onAction: () -> Unit = {},
) {
    val colors = CardDefaults.cardColors(containerColor = Color.White)
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (sub != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (actionLabel != null) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onAction, enabled = actionEnabled) { Text(actionLabel) }
            }
        }
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), colors = colors, content = body)
    } else {
        Card(modifier = Modifier.fillMaxWidth(), colors = colors, content = body)
    }
}

@Composable
private fun GoalDialog(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("하루 목표") },
        text = {
            Column {
                Text("하루에 몇 장씩 정리할까요?")
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(50, 100, 200, 300).forEach { n ->
                        FilterChip(
                            selected = text == n.toString(),
                            onClick = { text = n.toString() },
                            label = { Text("${n}장") },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() }.take(4) },
                    label = { Text("직접 입력 (장)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { text.toIntOrNull()?.takeIf { it > 0 }?.let(onSave) },
                enabled = (text.toIntOrNull() ?: 0) > 0,
            ) { Text("저장") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        },
    )
}
