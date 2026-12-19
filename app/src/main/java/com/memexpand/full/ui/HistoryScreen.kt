package com.memexpand.full.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memexpand.full.HistoryEntry
import com.memexpand.full.HistoryType
import com.memexpand.full.formatBytes
import com.memexpand.full.formatDateTime
import com.memexpand.full.formatDuration

@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    onClear: () -> Unit
) {
    val c = MiTheme.colors
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("操作记录", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = c.text)
                Spacer(Modifier.height(4.dp))
                Text("扩容、停止与释放都会被记录（最多 50 条）", fontSize = 13.sp, color = c.textSecondary)
            }
            if (history.isNotEmpty()) {
                Text(
                    text = "分享",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.accent,
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .clickable {
                            try {
                                val text = buildHistoryText(history)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "内存扩容 · 操作记录")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(intent, "分享操作记录"))
                            } catch (e: Exception) {
                                Toast.makeText(context, "分享失败：${e.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "清空",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.red,
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .clickable(onClick = onClear)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        if (history.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(c.card),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.History, null, tint = c.textTertiary, modifier = Modifier.size(44.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text("暂无操作记录", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "每次扩容、停止或释放空间后，都会在这里留下记录，方便随时查看。",
                    fontSize = 13.sp,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(60.dp))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
            ) {
                history.forEach { entry ->
                    HistoryCard(entry)
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HistoryCard(entry: HistoryEntry) {
    val c = MiTheme.colors
    val title: String
    val tint: Color
    val bg: Color
    val icon: ImageVector
    when (entry.type) {
        HistoryType.EXPAND -> {
            title = "扩容成功"
            tint = c.green
            bg = c.greenSoft
            icon = Icons.Rounded.CheckCircle
        }
        HistoryType.STOPPED -> {
            title = "已停止扩容"
            tint = c.accent
            bg = c.accentSoft
            icon = Icons.Rounded.Cancel
        }
        HistoryType.RELEASE -> {
            title = "释放空间"
            tint = c.accent
            bg = c.accentSoft
            icon = Icons.Rounded.Restore
        }
        else -> {
            title = "扩容失败"
            tint = c.orange
            bg = c.orangeSoft
            icon = Icons.Rounded.ErrorOutline
        }
    }
    MiCard(horizontalPadding = 16.dp, verticalPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, bg, size = 40.dp, iconSize = 21.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                    if (entry.durationMs > 0L) {
                        Spacer(Modifier.width(8.dp))
                        Text("耗时 ${formatDuration(entry.durationMs)}", fontSize = 11.5.sp, color = c.textTertiary)
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(formatDateTime(entry.timeMs))
                        if (entry.note.isNotEmpty()) {
                            append(" · ")
                            append(entry.note)
                        }
                    },
                    fontSize = 12.sp,
                    color = c.textSecondary
                )
            }
            if (entry.sizeBytes > 0L) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatBytes(entry.sizeBytes),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.type == HistoryType.EXPAND) c.green else c.text
                )
            }
        }
    }
}

private fun buildHistoryText(history: List<HistoryEntry>): String {
    val sb = StringBuilder("内存扩容 · 操作记录\n\n")
    history.forEach { e ->
        val name = when (e.type) {
            HistoryType.EXPAND -> "扩容成功"
            HistoryType.STOPPED -> "已停止扩容"
            HistoryType.RELEASE -> "释放空间"
            else -> "扩容失败"
        }
        sb.append(formatDateTime(e.timeMs)).append("  ").append(name)
        if (e.sizeBytes > 0L) sb.append("  ").append(formatBytes(e.sizeBytes))
        if (e.durationMs > 0L) sb.append("  耗时 ").append(formatDuration(e.durationMs))
        if (e.note.isNotEmpty()) sb.append("  ").append(e.note)
        sb.append('\n')
    }
    return sb.toString().trimEnd()
}