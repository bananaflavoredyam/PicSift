package com.bananaflavoredyam.picsift

import android.net.Uri
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun SwipeScreen(vm: MainViewModel) {
    BackHandler { vm.screen = Screen.Home }

    val current = vm.current
    val total = vm.queue.size

    Box(
        Modifier
            .fillMaxSize()
            .background(DeckDark)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            // ---- 위쪽: 닫기 / 진행 / 되돌리기 ----
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.screen = Screen.Home }) {
                    Icon(Icons.Filled.Close, contentDescription = "닫기", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (current == null) "완료" else "${vm.index + 1} / $total",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "오늘 ${vm.today.reviewed} / ${vm.goal}장",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = { vm.undo() }, enabled = vm.canUndo) {
                    Text(
                        "↶ 되돌리기",
                        color = if (vm.canUndo) Color.White else Color.White.copy(alpha = 0.3f),
                    )
                }
            }
            LinearProgressIndicator(
                progress = { if (total == 0) 0f else vm.index.toFloat() / total },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.15f),
            )

            if (current == null) {
                SessionSummary(vm, Modifier.weight(1f))
            } else {
                SwipeDeck(vm, current, vm.next, Modifier.weight(1f))
            }
        }

        if (vm.celebrate) {
            LaunchedEffect(Unit) {
                delay(2500)
                vm.celebrate = false
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 72.dp)
                    .background(Sun, RoundedCornerShape(50))
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text(
                    "🎉 오늘 목표 ${vm.goal}장 달성!",
                    color = Color(0xFF3A2E00),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SwipeDeck(vm: MainViewModel, current: MediaItem, next: MediaItem?, modifier: Modifier) {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var height by remember { mutableFloatStateOf(1f) }
    var busy by remember { mutableStateOf(false) }

    // 카드를 위(버림) 또는 아래(보관)로 날려 보내고 다음 장으로 넘어가요.
    fun fly(discard: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            offset.animateTo(
                targetValue = if (discard) -height * 1.15f else height * 1.15f,
                animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing),
            )
            vm.decide(discard)
            offset.snapTo(0f)
            busy = false
        }
    }

    Column(modifier) {
        Text(
            "위로 밀면 버리고 · 아래로 밀면 보관해요",
            color = Color.White.copy(alpha = 0.45f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .onSizeChanged { height = it.height.toFloat().coerceAtLeast(1f) }
        ) {
            val pull = (abs(offset.value) / (height * 0.5f)).coerceIn(0f, 1f)

            // 다음 장 (뒤에 살짝 작게)
            if (next != null) {
                MediaCard(
                    item = next,
                    playVideo = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = 0.92f + 0.08f * pull
                            scaleX = s
                            scaleY = s
                            alpha = 0.4f + 0.6f * pull
                        },
                )
            }

            // 지금 장
            key(current.id) {
                MediaCard(
                    item = current,
                    playVideo = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = offset.value
                            rotationZ = offset.value / height * 4f
                        },
                )
            }

            // 밀고 있는 방향 표시 (빨강 = 버림, 초록 = 보관)
            val frac = (offset.value / (height * 0.16f)).coerceIn(-1f, 1f)
            if (frac != 0f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = offset.value
                            rotationZ = offset.value / height * 4f
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background((if (frac < 0f) DiscardRed else KeepGreen).copy(alpha = 0.35f * abs(frac))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (frac < 0f) "버림" else "보관",
                        color = Color.White.copy(alpha = abs(frac)),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            // 손가락 입력을 받는 투명한 판 (카드와 함께 움직이지 않아요)
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(current.id) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = {
                                if (!busy) {
                                    val velocity = tracker.calculateVelocity().y
                                    val off = offset.value
                                    val threshold = size.height * 0.16f
                                    when {
                                        off < -threshold || (velocity < -1800f && off < 0f) -> fly(true)
                                        off > threshold || (velocity > 1800f && off > 0f) -> fly(false)
                                        else -> scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.7f)) }
                                    }
                                }
                            },
                            onDragCancel = {
                                if (!busy) scope.launch { offset.animateTo(0f) }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                if (!busy) {
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    scope.launch { offset.snapTo(offset.value + dragAmount) }
                                }
                            },
                        )
                    }
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = { fly(true) },
                colors = ButtonDefaults.buttonColors(containerColor = DiscardRed, contentColor = Color.White),
                modifier = Modifier.weight(1f).height(54.dp),
            ) { Text("↑ 버리기", style = MaterialTheme.typography.titleMedium) }
            Button(
                onClick = { fly(false) },
                colors = ButtonDefaults.buttonColors(containerColor = KeepGreen, contentColor = Color.White),
                modifier = Modifier.weight(1f).height(54.dp),
            ) { Text("↓ 보관", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
private fun SessionSummary(vm: MainViewModel, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "이번 세트 끝!",
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "${vm.queue.size}장 중 ${vm.sessionDiscarded}장을 임시 휴지통에 담았어요",
            color = Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
        Text(
            "${formatBytes(vm.sessionDiscardedBytes)} 정리 예정",
            color = Color.White.copy(alpha = 0.6f),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "오늘 ${vm.today.reviewed} / ${vm.goal}장",
            color = Sun,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = { vm.screen = Screen.Trash },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Forest),
        ) { Text("임시 휴지통 확인하기") }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { vm.startSession() },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("같은 조건으로 한 세트 더", color = Color.White) }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { vm.screen = Screen.Home }) {
            Text("처음으로", color = Color.White.copy(alpha = 0.7f))
        }
    }
}

/** 사진 또는 동영상 한 장을 카드로 보여줘요. */
@Composable
fun MediaCard(item: MediaItem, playVideo: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1C1E1D))
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        if (item.isVideo && playVideo) {
            MutedLoopingVideo(item.uri, Modifier.fillMaxSize())
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.isVideo) {
                    Text(
                        "▶ ${formatDuration(item.durationMs)}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(formatBytes(item.size), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text(
                "${formatDate(item.dateMillis)} · ${folderLabel(item.bucketName)}",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** 소리 없이 반복 재생되는 동영상 */
@Composable
fun MutedLoopingVideo(uri: Uri, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val exo = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(androidx.media3.common.MediaItem.fromUri(uri))
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(exo) {
        onDispose { exo.release() }
    }
    AndroidView(
        factory = { ctx ->
            val view = LayoutInflater.from(ctx).inflate(R.layout.video_player, null, false) as PlayerView
            view.player = exo
            view
        },
        modifier = modifier,
        update = { view -> view.player = exo },
        onRelease = { view -> view.player = null },
    )
}
