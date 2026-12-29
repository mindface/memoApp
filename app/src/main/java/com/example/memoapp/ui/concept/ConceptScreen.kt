package com.example.memoapp.ui.concept

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.memoapp.ConceptMode
import com.example.memoapp.ConceptViewModel
import com.example.memoapp.model.CanvasElement

@Composable
fun ConceptScreen(
    viewModel: ConceptViewModel,
    onShowTextDialog: (Float, Float) -> Unit,
    onShowUrlDialog: (Float, Float) -> Unit,
    onShowImagePicker: (Float, Float) -> Unit,
    onDirectAddImage: () -> Unit,
    onShowColorPicker: () -> Unit,
    onEditSelectedText: (CanvasElement) -> Unit,
    onNavigateToItem: (itemType: String, itemId: String) -> Unit,
    onRegisterEditTitleAction: (() -> Unit) -> Unit,
    onRegisterCloudSettingsAction: (() -> Unit) -> Unit,
    onRegisterStyleSettingsAction: (() -> Unit) -> Unit,
    onRegisterExportImageAction: (() -> Unit) -> Unit
) {
    val elements = viewModel.elements
    val mode by viewModel.currentMode.collectAsStateWithLifecycle()
    val selectedElement by viewModel.selectedElement.collectAsStateWithLifecycle()
    val canPaste by viewModel.canPaste.collectAsStateWithLifecycle()
    val viewOffset by viewModel.viewOffset.collectAsStateWithLifecycle()
    val viewScale by viewModel.viewScale.collectAsStateWithLifecycle()
    val isGridEnabled by viewModel.isGridEnabled.collectAsStateWithLifecycle()
    val isUiVisible by viewModel.isUiVisible.collectAsStateWithLifecycle()
    val isLocalOnly by viewModel.isLocalOnly.collectAsStateWithLifecycle()
    val activeModal by viewModel.activeModal.collectAsStateWithLifecycle()
    val availableSymbols by viewModel.availableSymbols.collectAsStateWithLifecycle()
    val availableNotes by viewModel.availableNotes.collectAsStateWithLifecycle()
    val availableLogItems by viewModel.availableLogItems.collectAsStateWithLifecycle()
    val availableConcepts by viewModel.availableConcepts.collectAsStateWithLifecycle()
    val selectedItemDetail by viewModel.selectedItemDetail.collectAsStateWithLifecycle()
    val quickColors = viewModel.quickColors
    val context = androidx.compose.ui.platform.LocalContext.current
    val isReFormation = viewModel.isReFormation
    var canvasSize by remember { mutableStateOf(Size.Zero) }

    // 保存・エクスポート結果のトースト表示
    LaunchedEffect(Unit) {
        viewModel.saveResult.collect { success ->
            val message = if (success) "保存完了" else "保存に失敗しました"
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.exportResult.collect { message ->
            if (message != null) {
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val conceptTitle by viewModel.conceptTitle.collectAsStateWithLifecycle()
    var showEditTitleDialog by remember { mutableStateOf(false) }
    var editTitleText by remember { mutableStateOf(conceptTitle) }

    LaunchedEffect(conceptTitle) {
        editTitleText = conceptTitle
    }

    if (showEditTitleDialog) {
        AlertDialog(
            onDismissRequest = { showEditTitleDialog = false },
            title = { Text("プロジェクトタイトルの編集") },
            text = {
                OutlinedTextField(
                    value = editTitleText,
                    onValueChange = { editTitleText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (editTitleText.isNotBlank()) {
                        viewModel.updateConceptTitle(editTitleText)
                    }
                    showEditTitleDialog = false
                }) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditTitleDialog = false }) {
                    Text("キャンセル")
                }
            }
        )
    }

    LaunchedEffect(Unit) {
        onRegisterEditTitleAction { showEditTitleDialog = true }
        onRegisterCloudSettingsAction { viewModel.setActiveModal(com.example.memoapp.ConceptModalType.CLOUD) }
        onRegisterStyleSettingsAction { viewModel.setActiveModal(com.example.memoapp.ConceptModalType.STYLE) }
        onRegisterExportImageAction { viewModel.exportCanvasAsImage(context) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            // 空のTopAppBarを削除し、ヘッダーの隙間を完全に解消
        },
        bottomBar = {
            if (isUiVisible) {
                ConceptBottomBar(
                    selectedElement = selectedElement,
                    canPaste = canPaste,
                    onDelete = { viewModel.deleteSelectedElement() },
                    onCopy = { viewModel.copySelectedElement() },
                    onPaste = { viewModel.pasteElement() },
                    onShowCloudSettings = { viewModel.setActiveModal(com.example.memoapp.ConceptModalType.CLOUD) },
                    onShowStyleSettings = { viewModel.setActiveModal(com.example.memoapp.ConceptModalType.STYLE) },
                    onShowItemDetail = { viewModel.loadItemDetail(it) },
                    onOpenLinkedItem = { el ->
                        el.linkedItemId?.let { id ->
                            el.linkedItemType?.let { type ->
                                onNavigateToItem(type, id)
                            }
                        }
                    },
                    onSendToBack = { viewModel.sendSelectedToBack() },
                    onBringToFront = { viewModel.bringSelectedToFront() },
                    onEditSelected = { selectedElement?.let { onEditSelectedText(it) } },
                    onChangeFontSize = { viewModel.changeFontSize(it) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF5F5F5))
                .onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }
        ) {
            ConceptCanvas(
                elements = elements,
                selectedElement = selectedElement,
                viewOffset = viewOffset,
                viewScale = viewScale,
                isGridEnabled = isGridEnabled,
                currentMode = mode,
                onSelectElement = { viewModel.selectElement(it) },
                onCanvasClick = { x, y ->
                    when (mode) {
                        ConceptMode.ADD_RECT -> viewModel.addElement("RECTANGLE", x, y)
                        ConceptMode.ADD_CIRCLE -> viewModel.addElement("CIRCLE", x, y)
                        ConceptMode.ADD_TEXT -> onShowTextDialog(x, y)
                        ConceptMode.ADD_ARROW -> viewModel.addElement("ARROW", x, y)
                        ConceptMode.ADD_LINKED -> {
                            viewModel.setInsertionPoint(x, y)
                            viewModel.setActiveModal(com.example.memoapp.ConceptModalType.ITEM_PICKER)
                        }
                        ConceptMode.ADD_IMAGE -> onShowImagePicker(x, y)
                        ConceptMode.ADD_URL -> onShowUrlDialog(x, y)
                        ConceptMode.PAN_ZOOM -> {}
                    }
                },
                onElementUpdate = { viewModel.updateElement(it) },
                onViewStateUpdate = { offset, scale -> viewModel.updateViewState(offset, scale) },
                onSnapToGrid = { viewModel.snapToGrid(it) },
                onOpenItemDetail = { viewModel.loadItemDetail(it) }
            )

            if (isUiVisible) {
                ConceptToolbar(
                    currentMode = mode,
                    isGridEnabled = isGridEnabled,
                    isReFormation = isReFormation,
                    onModeChange = { viewModel.setMode(it) },
                    onAddImageClick = onDirectAddImage,
                    onFitToScreen = { viewModel.smartZoom(canvasSize.width, canvasSize.height) },
                    onToggleGrid = { viewModel.toggleGrid() },
                    onSaveLocal = { viewModel.saveLocalOnly(context) },
                    onSaveFirebase = { viewModel.saveToFirebase(context) },
                    onExportImage = { viewModel.exportCanvasAsImage(context) },
                    onCopyLlmContext = { viewModel.copyLlmContextToClipboard(context) },
                    modifier = Modifier.align(Alignment.TopStart)
                )

                Text(
                    text = "Mode: ${mode.name}",
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    color = Color.White
                )

                // オブジェクト操作中 (selectedElement != null) は自動非表示
                if (selectedElement == null) {
                    ConceptZoomControls(
                        currentScale = viewScale,
                        onZoomIn = { viewModel.zoomIn(canvasSize.width, canvasSize.height) },
                        onZoomOut = { viewModel.zoomOut(canvasSize.width, canvasSize.height) },
                        onResetZoom = { viewModel.resetZoom(canvasSize.width, canvasSize.height) },
                        onSmartZoom = { viewModel.smartZoom(canvasSize.width, canvasSize.height) },
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }
            } else {
                FloatingActionButton(
                    onClick = { viewModel.toggleUiVisible() },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(
                        painter = androidx.compose.ui.res.painterResource(id = android.R.drawable.ic_menu_view),
                        contentDescription = "Show UI"
                    )
                }
            }

            when (activeModal) {
                com.example.memoapp.ConceptModalType.CLOUD -> {
                    val targetEl = selectedElement ?: elements.firstOrNull() ?: run {
                        viewModel.addElement("RECTANGLE", 100f, 100f, "Project Item")
                        elements.firstOrNull()
                    }
                    if (targetEl != null) {
                        ConceptCloudModal(
                            selectedElement = targetEl,
                            onToggleShare = { viewModel.toggleElementSharing() },
                            onDismiss = { viewModel.setActiveModal(com.example.memoapp.ConceptModalType.NONE) }
                        )
                    }
                }
                com.example.memoapp.ConceptModalType.STYLE -> {
                    val targetEl = selectedElement ?: elements.firstOrNull() ?: run {
                        viewModel.addElement("RECTANGLE", 100f, 100f, "Project Item")
                        elements.firstOrNull()
                    }
                    if (targetEl != null) {
                        ConceptStyleModal(
                            selectedElement = targetEl,
                            availableSymbols = availableSymbols,
                            quickColors = quickColors,
                            onInsertSymbol = { viewModel.insertSymbolText(it) },
                            onCopyText = { text ->
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText("concept_text", text)
                                clipboard.setPrimaryClip(clip)
                                android.widget.Toast.makeText(context, "コピーしました", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            onShareText = { text ->
                                val sendIntent = android.content.Intent().apply {
                                    action = android.content.Intent.ACTION_SEND
                                    putExtra(android.content.Intent.EXTRA_TEXT, text)
                                    type = "text/plain"
                                }
                                val shareIntent = android.content.Intent.createChooser(sendIntent, null)
                                context.startActivity(shareIntent)
                            },
                            onUpdateBodyColor = { viewModel.updateElementBodyColor(it) },
                            onPickBodyColor = {
                                viewModel.setColorTarget("BODY")
                                onShowColorPicker()
                            },
                            onUpdateStrokeColor = { viewModel.updateElementStrokeColor(it) },
                            onPickStrokeColor = {
                                viewModel.setColorTarget("STROKE")
                                onShowColorPicker()
                            },
                            onUpdateDrawStyle = { viewModel.setElementDrawStyle(it) },
                            onToggleLock = { viewModel.toggleLock() },
                            onDismiss = { viewModel.setActiveModal(com.example.memoapp.ConceptModalType.NONE) }
                        )
                    }
                }
                com.example.memoapp.ConceptModalType.ITEM_PICKER -> {
                    ConceptItemPickerModal(
                        availableNotes = availableNotes,
                        availableLogItems = availableLogItems,
                        availableConcepts = availableConcepts,
                        onItemSelected = { type, id, title ->
                            viewModel.addLinkedElement(type, id, title)
                        },
                        onDismiss = { viewModel.setActiveModal(com.example.memoapp.ConceptModalType.NONE) }
                    )
                }
                com.example.memoapp.ConceptModalType.ITEM_DETAIL -> {}
                com.example.memoapp.ConceptModalType.NONE -> {}
            }
        }
    }
}
