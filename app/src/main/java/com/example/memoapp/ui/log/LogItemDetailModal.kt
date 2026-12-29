package com.example.memoapp.ui.log

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogItemDetailModal(
    isShared: Boolean,
    noteContent: String,
    startTime: String = "",
    endTime: String = "",
    isScheduleEnabled: Boolean = false,
    onSaveSchedule: ((String, String, Boolean) -> Unit)? = null,
    onOpenSchedulePage: (() -> Unit)? = null,
    onToggleShare: (Boolean) -> Unit,
    onSymbolize: () -> Unit,
    onShareExternally: () -> Unit,
    onPopOut: () -> Unit,
    onTimer: () -> Unit,
    onCopy: (String) -> Unit,
    onContentChange: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var currentContent by remember(noteContent) { mutableStateOf(noteContent) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = Color.White,
        contentWindowInsets = { WindowInsets.ime }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "ノートの詳細・共有",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(16.dp)
            )

            // Content Preview with Minimap & Interactive Checklist support
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 220.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(0xFFFAFAFA), shape = MaterialTheme.shapes.small)
                        .padding(8.dp)
                        .verticalScroll(scrollState)
                ) {
                    com.example.memoapp.ui.components.ChecklistTextView(
                        content = currentContent.ifEmpty { "(本文がありません)" },
                        onContentChange = { updated ->
                            currentContent = updated
                            onContentChange?.invoke(updated)
                        }
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                com.example.memoapp.ui.components.ScrollbarWithJumpModal(
                    lines = currentContent.lines(),
                    onJumpToLine = { index ->
                        val lines = currentContent.lines()
                        if (lines.isNotEmpty()) {
                            val ratio = index.toFloat() / lines.size.coerceAtLeast(1)
                            val targetScroll = (scrollState.maxValue * ratio).toInt()
                            coroutineScope.launch {
                                scrollState.animateScrollTo(targetScroll)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxHeight()
                )
            }

            // Actions Group
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopy(currentContent) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painter = painterResource(id = android.R.drawable.ic_menu_edit), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("コピー", fontSize = 12.sp)
                }
                
                OutlinedButton(
                    onClick = onTimer,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painter = painterResource(id = android.R.drawable.ic_menu_recent_history), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("タイマー", fontSize = 12.sp)
                }

                Button(
                    onClick = { onPopOut() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(painter = painterResource(id = android.R.drawable.ic_menu_slideshow), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("小窓", fontSize = 12.sp)
                }
            }

            // Schedule Registration Card (Right below 小窓 button)
            var editStart by remember(startTime) { mutableStateOf(startTime.ifEmpty { "09:00" }) }
            var editEnd by remember(endTime) { mutableStateOf(endTime.ifEmpty { "18:00" }) }
            var editEnabled by remember(isScheduleEnabled) { mutableStateOf(isScheduleEnabled) }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FA))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⏰ スケジュール時間帯の登録",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Switch(
                            checked = editEnabled,
                            onCheckedChange = {
                                editEnabled = it
                                onSaveSchedule?.invoke(editStart, editEnd, it)
                            }
                        )
                    }

                    if (editEnabled) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = editStart,
                                onValueChange = {
                                    editStart = it
                                    onSaveSchedule?.invoke(it, editEnd, editEnabled)
                                },
                                label = { Text("開始", fontSize = 10.sp) },
                                modifier = Modifier.weight(1f),
                                textStyle = MaterialTheme.typography.bodySmall,
                                singleLine = true
                            )
                            Text("〜", fontSize = 12.sp)
                            OutlinedTextField(
                                value = editEnd,
                                onValueChange = {
                                    editEnd = it
                                    onSaveSchedule?.invoke(editStart, it, editEnabled)
                                },
                                label = { Text("終了", fontSize = 10.sp) },
                                modifier = Modifier.weight(1f),
                                textStyle = MaterialTheme.typography.bodySmall,
                                singleLine = true
                            )
                        }
                    }

                    if (onOpenSchedulePage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onOpenSchedulePage() },
                            modifier = Modifier.fillMaxWidth().height(36.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("📅 スケジュール別ページで表示", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Firebase Cloud Sync
            ListItem(
                headlineContent = { Text("Firebase クラウド同期") },
                supportingContent = { Text("このノートをクラウドに保存して同期します") },
                leadingContent = { 
                    Icon(
                        painter = painterResource(id = android.R.drawable.ic_menu_upload),
                        contentDescription = null,
                        tint = if (isShared) MaterialTheme.colorScheme.primary else Color.Gray
                    ) 
                },
                trailingContent = {
                    Switch(
                        checked = isShared,
                        onCheckedChange = { onToggleShare(it) }
                    )
                }
            )

            HorizontalDivider()

            // Symbolize Action
            ListItem(
                headlineContent = { Text("シンボルとして保存") },
                supportingContent = { Text("内容をシンボルリストに登録し、Concepts等で再利用可能にします") },
                leadingContent = { 
                    Icon(
                        painter = painterResource(id = android.R.drawable.ic_menu_save), 
                        contentDescription = null 
                    ) 
                },
                modifier = Modifier.clickable { onSymbolize() }
            )

            // External Share
            ListItem(
                headlineContent = { Text("外部アプリで共有") },
                supportingContent = { Text("他のアプリにテキストを送信します") },
                leadingContent = { 
                    Icon(
                        painter = painterResource(id = android.R.drawable.ic_menu_share), 
                        contentDescription = null 
                    ) 
                },
                modifier = Modifier.clickable { onShareExternally() }
            )
        }
    }
}
