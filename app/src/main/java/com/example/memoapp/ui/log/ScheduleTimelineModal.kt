package com.example.memoapp.ui.log

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.memoapp.model.LogItem
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleTimelineModal(
    logItems: List<LogItem>,
    onDismiss: () -> Unit
) {
    var currentTimeStr by remember { mutableStateOf("") }
    var currentMin by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            val cal = Calendar.getInstance()
            currentTimeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(cal.time)
            currentMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            delay(1000L)
        }
    }

    // Helper to parse time string like "09:00" or "9:30" to minutes from 00:00
    fun parseTimeToMinutes(timeStr: String): Int? {
        val parts = timeStr.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return (h * 60 + m).coerceIn(0, 1439)
    }

    fun isTaskActive(startStr: String, endStr: String): Boolean {
        val startM = parseTimeToMinutes(startStr) ?: return false
        val endM = parseTimeToMinutes(endStr) ?: return false
        return if (startM <= endM) {
            currentMin in startM..endM
        } else {
            currentMin >= startM || currentMin <= endM
        }
    }

    val scheduledTasks = remember(logItems) {
        logItems.filter { it.isScheduleEnabled || (it.startTime.isNotBlank() && it.endTime.isNotBlank()) }
            .sortedBy { parseTimeToMinutes(it.startTime) ?: 9999 }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "1日スケジュール割り当て一覧",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "現在: $currentTimeStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (scheduledTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "スケジュール時間が設定されたタスクがありません。\n(小窓または設定ダイアログから時間帯を指定できます)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                ) {
                    items(scheduledTasks, key = { it.id }) { item ->
                        val isActive = isTaskActive(item.startTime, item.endTime)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) Color(0xFFE8F0FE) else Color(0xFFF8F9FA)
                            ),
                            border = if (isActive) androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF4285F4)) else null
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = if (isActive) Color(0xFF4285F4) else Color.LightGray,
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = "${item.startTime.ifEmpty { "00:00" }} 〜 ${item.endTime.ifEmpty { "23:59" }}",
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                        )
                                    }

                                    if (isActive) {
                                        Text(
                                            text = "🟢 実行中",
                                            fontSize = 11.sp,
                                            color = Color(0xFF1E88E5),
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                        )
                                    } else {
                                        Text(
                                            text = "⚪ 割り当て済み",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = item.title.ifEmpty { "無題タスク" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                )

                                if (item.content.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.DarkGray,
                                        maxLines = 2,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("閉じる")
            }
        }
    }
}
