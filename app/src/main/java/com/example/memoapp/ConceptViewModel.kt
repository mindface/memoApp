package com.example.memoapp

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.memoapp.model.CanvasElement
import com.example.memoapp.model.Concept
import com.example.memoapp.model.ReFormation
import com.example.memoapp.model.Symbol
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class ConceptMode { PAN_ZOOM, ADD_RECT, ADD_CIRCLE, ADD_TEXT, ADD_ARROW, ADD_LINKED, ADD_IMAGE, ADD_URL }
enum class ConceptModalType { NONE, CLOUD, STYLE, ITEM_PICKER, ITEM_DETAIL }

class ConceptViewModel(application: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(application) {
    private val db: FirebaseFirestore = Firebase.firestore
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val conceptId: String = savedStateHandle["conceptId"] ?: savedStateHandle["reformationId"] ?: ""
    val isReFormation: Boolean = savedStateHandle.contains("reformationId")
            && !savedStateHandle.get<String>("reformationId").isNullOrEmpty()

    val elements = mutableStateListOf<CanvasElement>()
    private var elementsListener: ListenerRegistration? = null

    private val _currentMode = MutableStateFlow(ConceptMode.PAN_ZOOM)
    val currentMode: StateFlow<ConceptMode> = _currentMode.asStateFlow()

    private val _selectedColor = MutableStateFlow(android.graphics.Color.BLUE)
    val selectedColor: StateFlow<Int> = _selectedColor.asStateFlow()

    val quickColors = listOf(
        android.graphics.Color.parseColor("#F44336"), // Red
        android.graphics.Color.parseColor("#2196F3"), // Blue
        android.graphics.Color.parseColor("#4CAF50"), // Green
        android.graphics.Color.parseColor("#FFEB3B"), // Yellow
        android.graphics.Color.parseColor("#FF9800"), // Orange
        android.graphics.Color.parseColor("#000000"), // Black
        android.graphics.Color.parseColor("#FFFFFF")  // White
    )

    private val _selectedElement = MutableStateFlow<CanvasElement?>(null)
    val selectedElement: StateFlow<CanvasElement?> = _selectedElement.asStateFlow()

    private val _conceptTitle = MutableStateFlow<String>("")
    val conceptTitle: StateFlow<String> = _conceptTitle.asStateFlow()

    private val _canPaste = MutableStateFlow(false)
    val canPaste: StateFlow<Boolean> = _canPaste.asStateFlow()

    private var clipboard: CanvasElement? = null

    private val _saveResult = MutableSharedFlow<Boolean>()
    val saveResult: SharedFlow<Boolean> = _saveResult

    private val _exportResult = MutableSharedFlow<String?>()
    val exportResult: SharedFlow<String?> = _exportResult

    private val _viewOffset = MutableStateFlow(Offset.Zero)
    val viewOffset: StateFlow<Offset> = _viewOffset.asStateFlow()

    private val _viewScale = MutableStateFlow(1f)
    val viewScale: StateFlow<Float> = _viewScale.asStateFlow()

    private val _insertionPoint = MutableStateFlow(Offset.Zero)
    val insertionPoint: StateFlow<Offset> = _insertionPoint.asStateFlow()

    private val _isGridEnabled = MutableStateFlow(true)
    val isGridEnabled: StateFlow<Boolean> = _isGridEnabled.asStateFlow()

    private val _isUiVisible = MutableStateFlow(true)
    val isUiVisible: StateFlow<Boolean> = _isUiVisible.asStateFlow()

    fun toggleUiVisible() {
        _isUiVisible.value = !_isUiVisible.value
    }

    private val _isLocalOnly = MutableStateFlow(false)
    val isLocalOnly: StateFlow<Boolean> = _isLocalOnly.asStateFlow()

    private val _colorTarget = MutableStateFlow("BODY") // BODY or STROKE
    val colorTarget: StateFlow<String> = _colorTarget.asStateFlow()

    private val _activeModal = MutableStateFlow(ConceptModalType.NONE)
    val activeModal: StateFlow<ConceptModalType> = _activeModal.asStateFlow()

    private val _availableSymbols = MutableStateFlow<List<Symbol>>(emptyList())
    val availableSymbols: StateFlow<List<Symbol>> = _availableSymbols.asStateFlow()

    private val _availableNotes = MutableStateFlow<List<com.example.memoapp.model.Note>>(emptyList())
    val availableNotes: StateFlow<List<com.example.memoapp.model.Note>> = _availableNotes.asStateFlow()

    private val _availableLogItems = MutableStateFlow<List<com.example.memoapp.model.LogItem>>(emptyList())
    val availableLogItems: StateFlow<List<com.example.memoapp.model.LogItem>> = _availableLogItems.asStateFlow()

    private val _availableConcepts = MutableStateFlow<List<Concept>>(emptyList())
    val availableConcepts: StateFlow<List<Concept>> = _availableConcepts.asStateFlow()

    private val _selectedItemDetail = MutableStateFlow<Pair<String, String>?>(null)
    val selectedItemDetail: StateFlow<Pair<String, String>?> = _selectedItemDetail.asStateFlow()

    private var conceptMetadata: Concept? = null
    private var reFormationMetadata: ReFormation? = null
    private var symbolsListener: ListenerRegistration? = null
    private var notesListener: ListenerRegistration? = null
    private var conceptsListener: ListenerRegistration? = null

    init {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            fetchCanvasElements()
            fetchAvailableSymbols(currentUser.uid)
            fetchAvailableNotes(currentUser.uid)
            fetchAvailableLogItems()
            fetchAvailableConcepts(currentUser.uid)

            val collectionName = if (isReFormation) "reformations" else "concepts"
            if (conceptId.isNotEmpty()) {
                db.collection(collectionName).document(conceptId).addSnapshotListener { doc, _ ->
                    if (doc != null && doc.exists()) {
                        _conceptTitle.value = doc.getString("title") ?: ""
                    }
                }
            }
        }
    }

    fun updateConceptTitle(newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty() || conceptId.isEmpty()) return
        val collectionName = if (isReFormation) "reformations" else "concepts"
        db.collection(collectionName).document(conceptId)
            .update("title", trimmed, "updatedAt", System.currentTimeMillis())
            .addOnSuccessListener {
                _conceptTitle.value = trimmed
            }
    }

    fun setActiveModal(type: ConceptModalType) {
        _activeModal.value = type
    }

    fun loadItemDetail(element: CanvasElement) {
        val itemId = element.linkedItemId ?: return
        val itemType = element.linkedItemType ?: return
        selectElement(element)

        when (itemType) {
            "NOTE" -> {
                val note = _availableNotes.value.find { it.id == itemId }
                _selectedItemDetail.value = (note?.title ?: element.text) to (note?.content ?: "")
                setActiveModal(ConceptModalType.ITEM_DETAIL)
            }
            "LOG_ITEM" -> {
                val item = _availableLogItems.value.find { it.id == itemId }
                _selectedItemDetail.value = (item?.title ?: element.text) to (item?.content ?: "")
                setActiveModal(ConceptModalType.ITEM_DETAIL)
            }
            "CONCEPT" -> {
                val concept = _availableConcepts.value.find { it.id == itemId }
                _selectedItemDetail.value = (concept?.title ?: element.text) to "Concept ID: ${concept?.id ?: itemId}"
                setActiveModal(ConceptModalType.ITEM_DETAIL)
            }
        }
    }

    private fun fetchAvailableSymbols(userId: String) {
        symbolsListener?.remove()
        symbolsListener = db.collection("symbols")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshots, e ->
                if (e != null || snapshots == null) return@addSnapshotListener
                val list = snapshots.toObjects(Symbol::class.java)
                _availableSymbols.value = list.sortedByDescending { it.updated_at }
            }
    }

    private fun fetchAvailableNotes(userId: String) {
        notesListener?.remove()
        notesListener = db.collection("notes")
            .whereEqualTo("user_id", userId)
            .addSnapshotListener { snapshots, e ->
                if (e != null || snapshots == null) return@addSnapshotListener
                val list = snapshots.documents.mapNotNull { it.toObject(com.example.memoapp.model.Note::class.java)?.apply { id = it.id } }
                _availableNotes.value = list
            }
    }

    private fun fetchAvailableConcepts(userId: String) {
        conceptsListener?.remove()
        conceptsListener = db.collection("concepts")
            .whereEqualTo("user_id", userId)
            .addSnapshotListener { snapshots, e ->
                if (e != null || snapshots == null) return@addSnapshotListener
                val list = snapshots.documents.mapNotNull { it.toObject(Concept::class.java)?.apply { id = it.id } }
                    .filter { it.id != conceptId } // Don't link to self
                _availableConcepts.value = list
            }
    }

    private fun fetchAvailableLogItems() {
        viewModelScope.launch {
            val repo = com.example.memoapp.LogItemRepository(getApplication())
            _availableLogItems.value = repo.getAll()
        }
    }

    fun setInsertionPoint(x: Float, y: Float) {
        _insertionPoint.value = Offset(x, y)
    }

    fun addLinkedElement(itemType: String, itemId: String, title: String) {
        val userId = auth.currentUser?.uid ?: return
        if (conceptId.isEmpty()) return

        val x = _insertionPoint.value.x
        val y = _insertionPoint.value.y

        val maxZ = elements.maxOfOrNull { it.zIndex } ?: 0
        val newElement = CanvasElement(
            id = db.collection("canvas_elements").document().id,
            userId = userId,
            conceptId = conceptId,
            type = "RECTANGLE", // Represent as a rectangle
            x = snapToGrid(x),
            y = snapToGrid(y),
            width = 250f,
            height = 80f,
            text = title,
            color = android.graphics.Color.WHITE,
            fontSize = 16f,
            strokeColor = when(itemType) {
                "NOTE" -> android.graphics.Color.BLUE
                "LOG_ITEM" -> android.graphics.Color.GREEN
                "CONCEPT" -> android.graphics.Color.RED
                else -> android.graphics.Color.BLACK
            },
            drawStyle = 0, // Fill + Stroke
            linkedItemId = itemId,
            linkedItemType = itemType,
            zIndex = maxZ + 1
        )
        elements.add(newElement)
        selectElement(newElement)
        setActiveModal(ConceptModalType.NONE)
        _currentMode.value = ConceptMode.PAN_ZOOM
    }

    fun insertSymbolText(content: String) {
        _selectedElement.value?.let { element ->
            if (element.type == "TEXT") {
                val updated = element.copy(text = content)
                updateElement(updated)
                // Force a measure update by temporarily resetting width if needed, 
                // but our LaunchedEffect in Canvas should handle width <= 1f.
                // Let's just update the text and see.
            }
        }
    }

    fun toggleGrid() {
        _isGridEnabled.value = !_isGridEnabled.value
    }

    fun snapToGrid(value: Float): Float {
        if (!_isGridEnabled.value) return value
        val gridSize = 50f
        return (value / gridSize).roundToInt() * gridSize
    }

    fun setMode(mode: ConceptMode) {
        _currentMode.value = mode
    }

    fun setColorTarget(target: String) {
        _colorTarget.value = target
    }

    fun setSelectedColor(color: Int) {
        if (_colorTarget.value == "STROKE") {
            updateElementStrokeColor(color)
        } else {
            _selectedColor.value = color
            _selectedElement.value?.let { element ->
                val updated = element.copy(color = color)
                _selectedElement.value = updated
                updateElement(updated)
            }
        }
    }

    fun selectElement(element: CanvasElement?) {
        _selectedElement.value = element
        if (element != null) {
            _currentMode.value = ConceptMode.PAN_ZOOM
        }
    }

    fun toggleElementSharing() {
        _selectedElement.value?.let { element ->
            val updated = element.copy(isShared = !element.isShared)
            updateElement(updated)
            // Update local state immediately
            if (updated.isShared) {
                conceptMetadata = conceptMetadata?.copy(hasSharedContent = true)
            } else {
                val anyShared = elements.any { it.isShared }
                conceptMetadata = conceptMetadata?.copy(hasSharedContent = anyShared)
            }
        }
    }

    fun cycleElementStyle() {
        _selectedElement.value?.let { element ->
            if (element.type == "RECTANGLE" || element.type == "CIRCLE") {
                val nextStyle = (element.drawStyle + 1) % 3
                val updated = element.copy(drawStyle = nextStyle)
                updateElement(updated)
            }
        }
    }

    fun updateElementStrokeColor(color: Int) {
        _selectedElement.value?.let { element ->
            val updated = element.copy(strokeColor = color)
            updateElement(updated)
        }
    }

    fun updateElementBodyColor(color: Int) {
        _selectedColor.value = color
        _selectedElement.value?.let { element ->
            val updated = element.copy(color = color)
            _selectedElement.value = updated
            updateElement(updated)
        }
    }

    fun setElementDrawStyle(style: Int) {
        _selectedElement.value?.let { element ->
            if (element.type == "RECTANGLE" || element.type == "CIRCLE") {
                val updated = element.copy(drawStyle = style)
                updateElement(updated)
            }
        }
    }

    fun addElement(type: String, x: Float, y: Float, text: String = "") {
        val userId = auth.currentUser?.uid ?: return
        if (conceptId.isEmpty()) return
        
        val snappedX = snapToGrid(x)
        val snappedY = snapToGrid(y)
        
        val maxZ = elements.maxOfOrNull { it.zIndex } ?: 0
        val newElement = CanvasElement(
            id = db.collection("canvas_elements").document().id,
            userId = userId,
            conceptId = conceptId,
            type = type,
            x = snappedX,
            y = snappedY,
            width = if (type == "TEXT") 1f else if (type == "ARROW") 160f else 150f,
            height = if (type == "TEXT") 1f else if (type == "ARROW") 40f else 150f,
            text = text,
            color = _selectedColor.value,
            zIndex = maxZ + 1
        )
        elements.add(newElement)
        selectElement(newElement)
        _currentMode.value = ConceptMode.PAN_ZOOM
    }

    fun addImageElement(uri: String, x: Float, y: Float) {
        val userId = auth.currentUser?.uid ?: return
        if (conceptId.isEmpty()) return

        val snappedX = snapToGrid(x)
        val snappedY = snapToGrid(y)
        val maxZ = elements.maxOfOrNull { it.zIndex } ?: 0

        val newElement = CanvasElement(
            id = db.collection("canvas_elements").document().id,
            userId = userId,
            conceptId = conceptId,
            type = "IMAGE",
            x = snappedX,
            y = snappedY,
            width = 200f,
            height = 200f,
            imageUri = uri,
            zIndex = maxZ + 1
        )
        elements.add(newElement)
        selectElement(newElement)
        _currentMode.value = ConceptMode.PAN_ZOOM
    }

    fun addUrlElement(url: String, x: Float, y: Float) {
        val userId = auth.currentUser?.uid ?: return
        if (conceptId.isEmpty()) return

        val snappedX = snapToGrid(x)
        val snappedY = snapToGrid(y)
        val maxZ = elements.maxOfOrNull { it.zIndex } ?: 0

        val newElement = CanvasElement(
            id = db.collection("canvas_elements").document().id,
            userId = userId,
            conceptId = conceptId,
            type = "URL",
            x = snappedX,
            y = snappedY,
            width = 220f,
            height = 80f,
            text = url,
            url = url,
            zIndex = maxZ + 1
        )
        elements.add(newElement)
        selectElement(newElement)
        _currentMode.value = ConceptMode.PAN_ZOOM
    }

    fun updateElement(element: CanvasElement) {
        val index = elements.indexOfFirst { it.id == element.id }
        if (index != -1) {
            elements[index] = element
        }
        if (_selectedElement.value?.id == element.id) {
            _selectedElement.value = element
        }
    }

    fun toggleLock() {
        val sel = _selectedElement.value ?: return
        val updated = sel.copy(isLocked = !sel.isLocked)
        updateElement(updated)
        if (updated.id.isNotEmpty()) {
            db.collection("canvas_elements").document(updated.id).set(updated)
        }
        saveCanvasElements(getApplication())
    }

    fun deleteSelectedElement() {
        _selectedElement.value?.let { element ->
            val idToDelete = element.id
            elements.removeAll { it.id == idToDelete }
            _selectedElement.value = null
            
            // クラウドから削除
            if (idToDelete.isNotEmpty()) {
                db.collection("canvas_elements").document(idToDelete).delete()
                    .addOnSuccessListener { Log.d("Firestore", "Deleted element: $idToDelete") }
                    .addOnFailureListener { e -> Log.e("Firestore", "Failed to delete element", e) }
            }
            
            // ローカルキャッシュも更新して、削除を確定させる
            saveCanvasElements(getApplication())
        }
    }

    fun copySelectedElement() {
        _selectedElement.value?.let { element ->
            clipboard = element.copy()
            _canPaste.value = true
            viewModelScope.launch { _exportResult.emit("コピーしました") }
        }
    }

    fun pasteElement() {
        val item = clipboard ?: return
        val userId = auth.currentUser?.uid ?: return
        
        val maxZ = elements.maxOfOrNull { it.zIndex } ?: 0
        val newId = db.collection("canvas_elements").document().id
        
        val pasted = item.copy(
            id = newId,
            userId = userId,
            x = item.x + 40f,
            y = item.y + 40f,
            zIndex = maxZ + 1
        )
        
        elements.add(pasted)
        selectElement(pasted)
        viewModelScope.launch { _exportResult.emit("貼り付けました") }
    }

    fun bringSelectedToFront() {
        _selectedElement.value?.let { element ->
            val maxZ = elements.maxOfOrNull { it.zIndex } ?: 0
            val updated = element.copy(zIndex = maxZ + 1)
            updateElement(updated)
            updateElementsList()
        }
    }

    fun sendSelectedToBack() {
        _selectedElement.value?.let { element ->
            val minZ = elements.minOfOrNull { it.zIndex } ?: 0
            val updated = element.copy(zIndex = minZ - 1)
            updateElement(updated)
            updateElementsList()
        }
    }

    fun changeFontSize(delta: Float) {
        _selectedElement.value?.let { element ->
            val newSize = (element.fontSize + delta).coerceAtLeast(8f)
            val ratio = if (element.fontSize > 0f) newSize / element.fontSize else 1f
            val updated = if (element.type == "RECTANGLE" && element.linkedItemId != null) {
                element.copy(
                    fontSize = newSize,
                    width = (element.width * ratio).coerceAtLeast(100f),
                    height = (element.height * ratio).coerceAtLeast(40f)
                )
            } else {
                element.copy(
                    fontSize = newSize,
                    width = element.width * ratio,
                    height = newSize + 10f
                )
            }
            updateElement(updated)
        }
    }

    private fun updateElementsList() {
        val sorted = elements.sortedBy { it.zIndex }
        elements.clear()
        elements.addAll(sorted)
    }

    private fun fetchCanvasElements() {
        if (conceptId.isEmpty()) return
        
        val context = getApplication<Application>()
        var hasLocal = false
        
        if (isReFormation) {
            val localRepo = ReFormationLocalRepository(context)
            val localData = localRepo.loadLocal(conceptId)
            if (localData != null) {
                hasLocal = true
                _isLocalOnly.value = true
                reFormationMetadata = localData.reformation
                _viewOffset.value = Offset(localData.reformation.lastViewX, localData.reformation.lastViewY)
                _viewScale.value = localData.reformation.lastViewScale
                elements.clear()
                elements.addAll(localData.elements)
            }

            db.collection("reformations").document(conceptId).get().addOnSuccessListener { doc ->
                doc.toObject(ReFormation::class.java)?.let { ref ->
                    reFormationMetadata = ref
                    if (!hasLocal) {
                        _viewOffset.value = Offset(ref.lastViewX, ref.lastViewY)
                        _viewScale.value = if (ref.lastViewScale > 0.01f) ref.lastViewScale else 1f
                        _isLocalOnly.value = false
                    }
                }
            }
        } else {
            val localRepo = ConceptLocalRepository(context)
            val localData = localRepo.loadLocal(conceptId)
            if (localData != null) {
                hasLocal = true
                _isLocalOnly.value = true
                conceptMetadata = localData.concept
                _viewOffset.value = Offset(localData.concept.lastViewX, localData.concept.lastViewY)
                _viewScale.value = localData.concept.lastViewScale
                elements.clear()
                elements.addAll(localData.elements)
            }

            db.collection("concepts").document(conceptId).get().addOnSuccessListener { doc ->
                doc.toObject(Concept::class.java)?.let { concept ->
                    conceptMetadata = concept
                    if (!hasLocal) {
                        _viewOffset.value = Offset(concept.lastViewX, concept.lastViewY)
                        _viewScale.value = if (concept.lastViewScale > 0.01f) concept.lastViewScale else 1f
                        _isLocalOnly.value = false
                    }
                }
            }
        }
        
        elementsListener?.remove()
        elementsListener = db.collection("canvas_elements")
            .whereEqualTo("concept_id", conceptId)
            .addSnapshotListener { snapshots, e ->
                if (e != null || snapshots == null) return@addSnapshotListener
                val list = snapshots.mapNotNull { document ->
                    try {
                        document.toObject(CanvasElement::class.java)?.apply { id = document.id }
                    } catch (err: Exception) { null }
                }.sortedBy { it.zIndex }
                
                if (!hasLocal) {
                    elements.clear()
                    elements.addAll(list)
                }
            }
    }

    fun saveLocalOnly(context: Context) {
        val userId = auth.currentUser?.uid ?: return
        if (conceptId.isEmpty()) return

        if (isReFormation) {
            val currentRef = reFormationMetadata ?: ReFormation(id = conceptId, userId = userId, title = "Untitled")
            val updatedRef = currentRef.copy(
                lastViewX = _viewOffset.value.x,
                lastViewY = _viewOffset.value.y,
                lastViewScale = _viewScale.value,
                updatedAt = System.currentTimeMillis(),
                hasSharedContent = elements.any { it.isShared }
            )
            reFormationMetadata = updatedRef
            ReFormationLocalRepository(context).saveLocal(updatedRef, elements.toList())
        } else {
            val currentConcept = conceptMetadata ?: Concept(id = conceptId, userId = userId, title = "Untitled")
            val updatedConcept = currentConcept.copy(
                lastViewX = _viewOffset.value.x,
                lastViewY = _viewOffset.value.y,
                lastViewScale = _viewScale.value,
                updatedAt = System.currentTimeMillis(),
                hasSharedContent = elements.any { it.isShared }
            )
            conceptMetadata = updatedConcept
            ConceptLocalRepository(context).saveLocal(updatedConcept, elements.toList())
        }
        viewModelScope.launch { _exportResult.emit("ローカルに保存しました") }
    }

    fun saveToFirebase(context: Context) {
        val userId = auth.currentUser?.uid ?: return
        if (conceptId.isEmpty()) return

        if (!NetworkUtils.isNetworkAvailable(context)) {
            viewModelScope.launch { _exportResult.emit("ネットワークに接続してください") }
            return
        }

        val anyShared = elements.any { it.isShared }
        val collectionName = if (isReFormation) "reformations" else "concepts"

        val metadataObj: Any = if (isReFormation) {
            val currentRef = reFormationMetadata ?: ReFormation(id = conceptId, userId = userId, title = "Untitled")
            val updatedRef = currentRef.copy(
                lastViewX = _viewOffset.value.x,
                lastViewY = _viewOffset.value.y,
                lastViewScale = _viewScale.value,
                updatedAt = System.currentTimeMillis(),
                hasSharedContent = anyShared
            )
            reFormationMetadata = updatedRef
            ReFormationLocalRepository(context).saveLocal(updatedRef, elements.toList())
            updatedRef
        } else {
            val currentConcept = conceptMetadata ?: Concept(id = conceptId, userId = userId, title = "Untitled")
            val updatedConcept = currentConcept.copy(
                lastViewX = _viewOffset.value.x,
                lastViewY = _viewOffset.value.y,
                lastViewScale = _viewScale.value,
                updatedAt = System.currentTimeMillis(),
                hasSharedContent = anyShared
            )
            conceptMetadata = updatedConcept
            ConceptLocalRepository(context).saveLocal(updatedConcept, elements.toList())
            updatedConcept
        }

        // 2. Upload Shared items to Firestore
        val batch = db.batch()
        val sharedElements = elements.filter { it.isShared }

        // Note: Elements that were previously shared but now are NOT should be handled.
        // For simplicity in this v1, we focus on uploading what is currently marked as shared.

        for (element in sharedElements) {
            val finalId = element.id.ifEmpty { db.collection("canvas_elements").document().id }
            element.id = finalId
            val docRef = db.collection("canvas_elements").document(finalId)
            element.userId = userId
            element.conceptId = conceptId
            batch.set(docRef, element)
        }
        
        batch.commit().addOnSuccessListener {
            db.collection(collectionName).document(conceptId).set(metadataObj)
            viewModelScope.launch { 
                _exportResult.emit("Firebaseに同期しました (${sharedElements.size}件)")
                _saveResult.emit(true)
            }
        }.addOnFailureListener { e ->
            Log.e("Firestore", "Failed to sync to Firebase", e)
            viewModelScope.launch { _exportResult.emit("Firebaseへの保存に失敗しました") }
        }
    }

    fun fitToScreen(canvasWidth: Float, canvasHeight: Float) {
        if (elements.isEmpty() || canvasWidth <= 0f || canvasHeight <= 0f) return

        val minX = elements.minOf { it.x }
        val maxX = elements.maxOf { it.x + it.width }
        val minY = elements.minOf { it.y }
        val maxY = elements.maxOf { it.y + it.height }

        val boxW = (maxX - minX).coerceAtLeast(100f)
        val boxH = (maxY - minY).coerceAtLeast(100f)

        val padding = 100f
        val scaleX = canvasWidth / (boxW + padding * 2)
        val scaleY = canvasHeight / (boxH + padding * 2)
        val newScale = minOf(scaleX, scaleY).coerceIn(0.2f, 3.0f)

        val newOffsetX = (canvasWidth - boxW * newScale) / 2f - minX * newScale
        val newOffsetY = (canvasHeight - boxH * newScale) / 2f - minY * newScale

        _viewScale.value = newScale
        _viewOffset.value = Offset(newOffsetX, newOffsetY)
    }

    fun focusOnElement(element: CanvasElement, canvasWidth: Float, canvasHeight: Float) {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return
        val centerX = element.x + element.width / 2f
        val centerY = element.y + element.height / 2f

        val fitScaleX = canvasWidth / (element.width * 2f).coerceAtLeast(100f)
        val fitScaleY = canvasHeight / (element.height * 2f).coerceAtLeast(100f)
        val targetScale = minOf(fitScaleX, fitScaleY).coerceIn(0.5f, 2.5f)

        val targetOffsetX = canvasWidth / 2f - centerX * targetScale
        val targetOffsetY = canvasHeight / 2f - centerY * targetScale

        _viewScale.value = targetScale
        _viewOffset.value = Offset(targetOffsetX, targetOffsetY)
    }

    fun smartZoom(canvasWidth: Float, canvasHeight: Float) {
        val selected = _selectedElement.value
        if (selected != null) {
            focusOnElement(selected, canvasWidth, canvasHeight)
        } else {
            fitToScreen(canvasWidth, canvasHeight)
        }
    }

    fun zoomIn(canvasWidth: Float, canvasHeight: Float) {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return
        val oldScale = _viewScale.value
        val newScale = (oldScale * 1.25f).coerceAtMost(5.0f)
        if (newScale == oldScale) return

        val cx = canvasWidth / 2f
        val cy = canvasHeight / 2f
        val oldOffset = _viewOffset.value
        val scaleRatio = newScale / oldScale
        val newOffset = Offset(
            cx - (cx - oldOffset.x) * scaleRatio,
            cy - (cy - oldOffset.y) * scaleRatio
        )
        _viewScale.value = newScale
        _viewOffset.value = newOffset
    }

    fun zoomOut(canvasWidth: Float, canvasHeight: Float) {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return
        val oldScale = _viewScale.value
        val newScale = (oldScale * 0.8f).coerceAtLeast(0.1f)
        if (newScale == oldScale) return

        val cx = canvasWidth / 2f
        val cy = canvasHeight / 2f
        val oldOffset = _viewOffset.value
        val scaleRatio = newScale / oldScale
        val newOffset = Offset(
            cx - (cx - oldOffset.x) * scaleRatio,
            cy - (cy - oldOffset.y) * scaleRatio
        )
        _viewScale.value = newScale
        _viewOffset.value = newOffset
    }

    fun resetZoom(canvasWidth: Float, canvasHeight: Float) {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return
        val oldScale = _viewScale.value
        if (oldScale == 1.0f) return
        val newScale = 1.0f

        val cx = canvasWidth / 2f
        val cy = canvasHeight / 2f
        val oldOffset = _viewOffset.value
        val scaleRatio = newScale / oldScale
        val newOffset = Offset(
            cx - (cx - oldOffset.x) * scaleRatio,
            cy - (cy - oldOffset.y) * scaleRatio
        )
        _viewScale.value = newScale
        _viewOffset.value = newOffset
    }

    fun copyLlmContextToClipboard(context: Context) {
        val title = _conceptTitle.value.ifBlank { "Untitled Canvas" }
        val sortedElements = elements.sortedWith(compareBy({ it.y }, { it.x }))

        val sb = StringBuilder()
        sb.appendLine("# キャンバス構成データ: $title")
        sb.appendLine("要素数: ${sortedElements.size}")
        sb.appendLine()

        sb.appendLine("## 要素一覧 (配置順: 上→下、左→右):")
        sortedElements.forEachIndexed { index, el ->
            val typeName = when (el.type) {
                "RECTANGLE" -> "四角形"
                "CIRCLE" -> "円"
                "TEXT" -> "テキスト"
                "ARROW" -> "矢印"
                "URL" -> "URLリンク"
                "IMAGE" -> "画像"
                else -> el.type
            }
            val contentStr = if (el.text.isNotBlank()) "「${el.text}」" else "(テキストなし)"
            val boundsStr = "座標(x:${el.x.toInt()}, y:${el.y.toInt()}, w:${el.width.toInt()}, h:${el.height.toInt()})"
            val linkStr = if (!el.linkedItemId.isNullOrBlank()) " [リンク: ${el.linkedItemType ?: "ITEM"} (${el.linkedItemId})]" else ""

            sb.appendLine("${index + 1}. [$typeName] $contentStr - $boundsStr$linkStr")
        }

        sb.appendLine()
        sb.appendLine("## JSON形式構造データ (LLM解析・更新用):")
        sb.appendLine("```json")
        try {
            val jsonArray = sortedElements.map { el ->
                mapOf(
                    "id" to el.id,
                    "type" to el.type,
                    "text" to el.text,
                    "x" to el.x,
                    "y" to el.y,
                    "width" to el.width,
                    "height" to el.height,
                    "rotation" to el.rotation,
                    "linkedItemId" to el.linkedItemId,
                    "linkedItemType" to el.linkedItemType
                )
            }
            val gson = com.google.gson.GsonBuilder().setPrettyPrinting().create()
            sb.appendLine(gson.toJson(mapOf("title" to title, "elements" to jsonArray)))
        } catch (_: Exception) {
            sb.appendLine("[]")
        }
        sb.appendLine("```")

        val generatedText = sb.toString()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val clip = android.content.ClipData.newPlainText("canvas_llm_context", generatedText)
        clipboard.setPrimaryClip(clip)

        viewModelScope.launch {
            _exportResult.emit("LLM用データをクリップボードにコピーしました")
        }
    }

    fun saveCanvasElements(context: Context) {
        // Redirect legacy save to local-only for safety, or prompt user.
        // Given the request, we'll make this a dual-save or just keep it for internal use.
        saveLocalOnly(context)
    }

    fun pushToCloud(context: Context) {
        if (!NetworkUtils.isNetworkAvailable(context)) {
            viewModelScope.launch { _exportResult.emit("ネットワークに接続してください") }
            return
        }
        saveCanvasElements(context)
    }

    fun updateViewState(offset: Offset, scale: Float) {
        _viewOffset.value = offset
        _viewScale.value = scale
    }

    fun exportCanvasAsImage(context: Context) {
        if (elements.isEmpty()) {
            viewModelScope.launch { _exportResult.emit("保存する要素がありません") }
            return
        }

        viewModelScope.launch {
            try {
                var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxX = Float.MIN_VALUE; var maxY = Float.MIN_VALUE
                elements.forEach {
                    minX = minOf(minX, it.x); minY = minOf(minY, it.y)
                    maxX = maxOf(maxX, it.x + it.width); maxY = maxOf(maxY, it.y + it.height)
                }
                val padding = 50f
                val width = (maxX - minX + padding * 2).toInt().coerceAtLeast(1)
                val height = (maxY - minY + padding * 2).toInt().coerceAtLeast(1)

                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)

                val paint = Paint().apply { isAntiAlias = true }
                elements.forEach { element ->
                    paint.color = element.color
                    val rx = element.x - minX + padding
                    val ry = element.y - minY + padding
                    when (element.type) {
                        "RECTANGLE" -> canvas.drawRect(rx, ry, rx + element.width, ry + element.height, paint)
                        "CIRCLE" -> canvas.drawCircle(rx + element.width / 2, ry + element.height / 2, element.width / 2, paint)
                        "TEXT" -> {
                            paint.textSize = element.fontSize
                            val b = Rect(); paint.getTextBounds(element.text, 0, element.text.length, b)
                            canvas.drawText(element.text, rx, ry - b.top, paint)
                        }
                    }
                }

                val filename = "concept_${System.currentTimeMillis()}.png"
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val cv = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename); put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MemoApp"); put(MediaStore.Images.Media.IS_PENDING, 1) }
                }
                val uri = context.contentResolver.insert(collection, cv)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { cv.clear(); cv.put(MediaStore.Images.Media.IS_PENDING, 0); context.contentResolver.update(uri, cv, null, null) }
                    _exportResult.emit("画像を保存しました: $filename")
                } else { _exportResult.emit("保存に失敗しました") }
            } catch (e: Exception) { _exportResult.emit("エラーが発生しました: ${e.message}") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        elementsListener?.remove()
        symbolsListener?.remove()
        notesListener?.remove()
        conceptsListener?.remove()
    }
}
