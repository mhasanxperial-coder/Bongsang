package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.model.DrawingPoint
import com.example.data.model.DrawingStroke
import com.example.data.model.DrawingTextAnnotation
import com.example.data.model.Shopdrawing
import com.example.data.model.ShopdrawingFileType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

enum class DrawingTool(val label: String) {
    HIGHLIGHTER("Stabilo"),
    PEN("Coretan"),
    TEXT("Teks Huruf")
}

private val StabiloColors = listOf(
    0xFFFFEE58L to "Kuning",
    0xFF69F0AEL to "Hijau",
    0xFFFF80ABL to "Pink",
    0xFF40C4FFL to "Biru",
    0xFFFFAB40L to "Oranye"
)

private val PenTextColors = listOf(
    0xFFDC2626L to "Merah",
    0xFF1D4ED8L to "Biru",
    0xFF0F172AL to "Hitam",
    0xFF059669L to "Hijau",
    0xFFFFFFFFL to "Putih"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopdrawingEditorScreen(
    shopdrawing: Shopdrawing,
    canEdit: Boolean,
    onSaveAnnotations: (List<DrawingStroke>, List<DrawingTextAnnotation>) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }

    var currentPage by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(shopdrawing.pageCount.coerceAtLeast(1)) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoadingPage by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var activeTool by remember { mutableStateOf(DrawingTool.HIGHLIGHTER) }
    var selectedColorHex by remember { mutableStateOf(0xFFFFEE58L) }
    var strokeWidthDp by remember { mutableFloatStateOf(20f) }

    val strokes = remember(shopdrawing.id) {
        mutableStateListOf<DrawingStroke>().apply { addAll(shopdrawing.parsedStrokes()) }
    }
    val textAnnotations = remember(shopdrawing.id) {
        mutableStateListOf<DrawingTextAnnotation>().apply { addAll(shopdrawing.parsedTextAnnotations()) }
    }
    var activePoints by remember { mutableStateOf<List<DrawingPoint>>(emptyList()) }

    var pendingTextTapNormalized by remember { mutableStateOf<DrawingPoint?>(null) }
    var editingTextAnnotation by remember { mutableStateOf<DrawingTextAnnotation?>(null) }

    // Render PDF page or JPG image from local app storage
    LaunchedEffect(shopdrawing.localFileUri, currentPage) {
        isLoadingPage = true
        loadError = null
        val result = withContext(Dispatchers.IO) {
            loadShopdrawingPageBitmap(context, shopdrawing, currentPage)
        }
        result.onSuccess { (bmp, pages) ->
            renderedBitmap = bmp
            totalPages = pages
            isLoadingPage = false
        }.onFailure { err ->
            loadError = err.localizedMessage ?: "File gambar/PDF lokal tidak ditemukan di perangkat ini."
            isLoadingPage = false
        }
    }

    Scaffold(
        containerColor = Color(0xFF0F172A),
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = {
                    Column {
                        Text(shopdrawing.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            text = "${shopdrawing.fileType} • ${shopdrawing.fileName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    if (renderedBitmap != null) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    exportAnnotatedBitmapAndShare(
                                        context = context,
                                        baseBitmap = renderedBitmap!!,
                                        title = shopdrawing.title,
                                        strokes = strokes.filter { it.pageIndex == currentPage },
                                        texts = textAnnotations.filter { it.pageIndex == currentPage }
                                    )
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Bagikan hasil coretan")
                        }
                    }
                    if (canEdit) {
                        IconButton(
                            onClick = {
                                onSaveAnnotations(strokes.toList(), textAnnotations.toList())
                                scope.launch { snackbarHostState.showSnackbar("Anotasi stabilo & teks disimpan.") }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("save_shopdrawing_annotations")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "Simpan anotasi")
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Page navigation for multi-page PDF
                    if (totalPages > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (currentPage > 0) currentPage-- },
                                enabled = currentPage > 0
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Halaman sebelumnya")
                            }
                            Text(
                                text = "Halaman ${currentPage + 1} / $totalPages",
                                style = MaterialTheme.typography.labelLarge
                            )
                            IconButton(
                                onClick = { if (currentPage < totalPages - 1) currentPage++ },
                                enabled = currentPage < totalPages - 1
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Halaman berikutnya")
                            }
                        }
                    }

                    if (canEdit) {
                        // Tool Mode Row: Stabilo | Coretan | Teks Huruf | Undo | Clear
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = activeTool == DrawingTool.HIGHLIGHTER,
                                onClick = {
                                    activeTool = DrawingTool.HIGHLIGHTER
                                    selectedColorHex = 0xFFFFEE58L
                                    strokeWidthDp = 22f
                                },
                                leadingIcon = { Icon(Icons.Rounded.Highlight, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                label = { Text("Stabilo") }
                            )
                            FilterChip(
                                selected = activeTool == DrawingTool.PEN,
                                onClick = {
                                    activeTool = DrawingTool.PEN
                                    selectedColorHex = 0xFFDC2626L
                                    strokeWidthDp = 4f
                                },
                                leadingIcon = { Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                label = { Text("Coretan") }
                            )
                            FilterChip(
                                selected = activeTool == DrawingTool.TEXT,
                                onClick = {
                                    activeTool = DrawingTool.TEXT
                                    selectedColorHex = 0xFFDC2626L
                                },
                                leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                label = { Text("Huruf / Teks") }
                            )
                            OutlinedButton(
                                onClick = {
                                    val lastStrokeIdx = strokes.indexOfLast { it.pageIndex == currentPage }
                                    if (lastStrokeIdx >= 0) {
                                        strokes.removeAt(lastStrokeIdx)
                                    } else {
                                        val lastTextIdx = textAnnotations.indexOfLast { it.pageIndex == currentPage }
                                        if (lastTextIdx >= 0) textAnnotations.removeAt(lastTextIdx)
                                    }
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Undo", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    strokes.removeAll { it.pageIndex == currentPage }
                                    textAnnotations.removeAll { it.pageIndex == currentPage }
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Bersihkan halaman", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Bersihkan", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        // Color Palette Row
                        val palette = if (activeTool == DrawingTool.HIGHLIGHTER) StabiloColors else PenTextColors
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (activeTool == DrawingTool.TEXT) "Ketuk gambar untuk tambah teks:" else "Pilih warna:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            palette.forEach { (hex, label) ->
                                val isSelected = selectedColorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColorHex = hex }
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSaveAnnotations(strokes.toList(), textAnnotations.toList())
                                    scope.launch { snackbarHostState.showSnackbar("Anotasi stabilo & teks disimpan.") }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                            ) {
                                Text("Simpan")
                            }
                        }
                    } else {
                        Text(
                            text = "Mode Read-Only: Hanya pemilik proyek yang dapat mencoret atau menambah huruf pada shopdrawing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoadingPage -> CircularProgressIndicator(color = Color.White)
                loadError != null -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Preview File Lokal Tidak Tersedia", style = MaterialTheme.typography.titleMedium)
                            Text(loadError!!, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "Tersimpan ${strokes.size} goresan stabilo/pena & ${textAnnotations.size} catatan huruf di cloud.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                renderedBitmap != null -> {
                    val bmp = renderedBitmap!!
                    val ratio = (bmp.width.toFloat() / bmp.height.toFloat()).coerceIn(0.4f, 2.2f)
                    val density = LocalDensity.current

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                    ) {
                        val canvasWidthPx = with(density) { maxWidth.toPx() }
                        val canvasHeightPx = with(density) { maxHeight.toPx() }

                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = shopdrawing.title,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Drawing Canvas for Stabilo & Coretan Pena
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (canEdit && activeTool != DrawingTool.TEXT) {
                                        Modifier.pointerInput(activeTool, selectedColorHex, currentPage, strokeWidthDp) {
                                            detectDragGestures(
                                                onDragStart = { offset ->
                                                    val nx = (offset.x / size.width).coerceIn(0f, 1f).toDouble()
                                                    val ny = (offset.y / size.height).coerceIn(0f, 1f).toDouble()
                                                    activePoints = listOf(DrawingPoint(nx, ny))
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f).toDouble()
                                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f).toDouble()
                                                    activePoints = activePoints + DrawingPoint(nx, ny)
                                                },
                                                onDragEnd = {
                                                    if (activePoints.isNotEmpty()) {
                                                        strokes.add(
                                                            DrawingStroke(
                                                                colorHex = selectedColorHex,
                                                                widthDp = strokeWidthDp.toDouble(),
                                                                isHighlighter = activeTool == DrawingTool.HIGHLIGHTER,
                                                                pageIndex = currentPage,
                                                                points = activePoints
                                                            )
                                                        )
                                                    }
                                                    activePoints = emptyList()
                                                },
                                                onDragCancel = {
                                                    activePoints = emptyList()
                                                }
                                            )
                                        }
                                    } else if (canEdit && activeTool == DrawingTool.TEXT) {
                                        Modifier.pointerInput(currentPage, selectedColorHex) {
                                            detectTapGestures { offset ->
                                                val nx = (offset.x / size.width).coerceIn(0.05f, 0.9f).toDouble()
                                                val ny = (offset.y / size.height).coerceIn(0.05f, 0.9f).toDouble()
                                                pendingTextTapNormalized = DrawingPoint(nx, ny)
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            val pageStrokes = strokes.filter { it.pageIndex == currentPage }
                            pageStrokes.forEach { stroke ->
                                drawNormalizedStroke(stroke, size.width, size.height)
                            }
                            if (activePoints.isNotEmpty()) {
                                drawNormalizedStroke(
                                    DrawingStroke(
                                        colorHex = selectedColorHex,
                                        widthDp = strokeWidthDp.toDouble(),
                                        isHighlighter = activeTool == DrawingTool.HIGHLIGHTER,
                                        pageIndex = currentPage,
                                        points = activePoints
                                    ),
                                    size.width,
                                    size.height
                                )
                            }
                        }

                        // Text Callout Annotations Overlay
                        textAnnotations.filter { it.pageIndex == currentPage }.forEach { annotation ->
                            val xPx = (annotation.x * canvasWidthPx).roundToInt()
                            val yPx = (annotation.y * canvasHeightPx).roundToInt()
                            Surface(
                                color = Color.White.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, Color(annotation.colorHex)),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .offset { IntOffset(xPx, yPx) }
                                    .clickable(enabled = canEdit) {
                                        editingTextAnnotation = annotation
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = annotation.text,
                                        color = Color(annotation.colorHex),
                                        fontSize = annotation.fontSizeSp.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (canEdit) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit teks",
                                            tint = Color(annotation.colorHex),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingTextTapNormalized?.let { pt ->
        TextAnnotationInputDialog(
            initialText = "",
            isEdit = false,
            onDismiss = { pendingTextTapNormalized = null },
            onDelete = null,
            onConfirm = { newText ->
                textAnnotations.add(
                    DrawingTextAnnotation(
                        id = UUID.randomUUID().toString().take(12),
                        text = newText,
                        x = pt.x,
                        y = pt.y,
                        colorHex = selectedColorHex,
                        fontSizeSp = 14.0,
                        pageIndex = currentPage
                    )
                )
                pendingTextTapNormalized = null
            }
        )
    }

    editingTextAnnotation?.let { existing ->
        TextAnnotationInputDialog(
            initialText = existing.text,
            isEdit = true,
            onDismiss = { editingTextAnnotation = null },
            onDelete = {
                textAnnotations.removeAll { it.id == existing.id }
                editingTextAnnotation = null
            },
            onConfirm = { updatedText ->
                val idx = textAnnotations.indexOfFirst { it.id == existing.id }
                if (idx >= 0) {
                    textAnnotations[idx] = existing.copy(text = updatedText)
                }
                editingTextAnnotation = null
            }
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNormalizedStroke(
    stroke: DrawingStroke,
    width: Float,
    height: Float
) {
    if (stroke.points.isEmpty()) return
    val baseColor = Color(stroke.colorHex)
    val drawColor = if (stroke.isHighlighter) baseColor.copy(alpha = 0.38f) else baseColor
    val strokePx = stroke.widthDp.toFloat().dp.toPx()

    if (stroke.points.size == 1) {
        val pt = stroke.points.first()
        drawCircle(
            color = drawColor,
            radius = strokePx / 2f,
            center = Offset((pt.x * width).toFloat(), (pt.y * height).toFloat())
        )
        return
    }

    val path = Path().apply {
        val first = stroke.points.first()
        moveTo((first.x * width).toFloat(), (first.y * height).toFloat())
        for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i]
            lineTo((pt.x * width).toFloat(), (pt.y * height).toFloat())
        }
    }
    drawPath(
        path = path,
        color = drawColor,
        style = Stroke(
            width = strokePx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

@Composable
private fun TextAnnotationInputDialog(
    initialText: String,
    isEdit: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Catatan Huruf" else "Tambah Teks di Shopdrawing") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Tulis catatan / kode revisi *") },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim()) },
                enabled = text.trim().isNotEmpty()
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        }
    )
}

private fun loadShopdrawingPageBitmap(
    context: android.content.Context,
    shopdrawing: Shopdrawing,
    pageIndex: Int
): Result<Pair<Bitmap, Int>> {
    return try {
        val file = File(context.filesDir, shopdrawing.localFileUri)
        if (!file.exists()) {
            return Result.failure(IllegalStateException("File shopdrawing tidak ditemukan di penyimpanan lokal perangkat."))
        }
        if (shopdrawing.fileType == ShopdrawingFileType.PDF.name) {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                val renderer = PdfRenderer(descriptor)
                renderer.use { pdf ->
                    val count = pdf.pageCount.coerceAtLeast(1)
                    val safeIndex = pageIndex.coerceIn(0, count - 1)
                    val page = pdf.openPage(safeIndex)
                    page.use { p ->
                        val scale = (1400f / p.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
                        val w = (p.width * scale).roundToInt().coerceAtLeast(100)
                        val h = (p.height * scale).roundToInt().coerceAtLeast(100)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(AndroidColor.WHITE)
                        p.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        Result.success(bitmap to count)
                    }
                }
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sampleSize = 1
            while (opts.outWidth / sampleSize > 1600 || opts.outHeight / sampleSize > 1600) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                ?: return Result.failure(IllegalStateException("Gagal membaca gambar JPG/PNG."))
            Result.success(bmp to 1)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private suspend fun exportAnnotatedBitmapAndShare(
    context: android.content.Context,
    baseBitmap: Bitmap,
    title: String,
    strokes: List<DrawingStroke>,
    texts: List<DrawingTextAnnotation>
) {
    val exportedFile = withContext(Dispatchers.IO) {
        val outBmp = baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = AndroidCanvas(outBmp)
        val w = outBmp.width.toFloat()
        val h = outBmp.height.toFloat()

        strokes.forEach { stroke ->
            if (stroke.points.isNotEmpty()) {
                val paint = AndroidPaint().apply {
                    isAntiAlias = true
                    color = Color(stroke.colorHex).toArgb()
                    alpha = if (stroke.isHighlighter) 96 else 255
                    style = AndroidPaint.Style.STROKE
                    strokeWidth = (stroke.widthDp.toFloat() * (w / 400f)).coerceAtLeast(4f)
                    strokeCap = AndroidPaint.Cap.ROUND
                    strokeJoin = AndroidPaint.Join.ROUND
                }
                val path = AndroidPath().apply {
                    val first = stroke.points.first()
                    moveTo((first.x * w).toFloat(), (first.y * h).toFloat())
                    for (i in 1 until stroke.points.size) {
                        val pt = stroke.points[i]
                        lineTo((pt.x * w).toFloat(), (pt.y * h).toFloat())
                    }
                }
                canvas.drawPath(path, paint)
            }
        }

        texts.forEach { txt ->
            val bgPaint = AndroidPaint().apply {
                color = AndroidColor.argb(225, 255, 255, 255)
                style = AndroidPaint.Style.FILL
            }
            val textPaint = AndroidPaint().apply {
                isAntiAlias = true
                color = Color(txt.colorHex).toArgb()
                textSize = (txt.fontSizeSp.toFloat() * (w / 320f)).coerceAtLeast(22f)
                isFakeBoldText = true
            }
            val x = (txt.x * w).toFloat()
            val y = (txt.y * h).toFloat() + textPaint.textSize
            val textWidth = textPaint.measureText(txt.text)
            canvas.drawRoundRect(
                x - 8f,
                y - textPaint.textSize,
                x + textWidth + 8f,
                y + 10f,
                10f,
                10f,
                bgPaint
            )
            canvas.drawText(txt.text, x, y, textPaint)
        }

        val exportDir = File(context.cacheDir, "shared_drawings").apply { mkdirs() }
        val file = File(exportDir, "shopdrawing_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            outBmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        file
    }

    val uri: Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        exportedFile
    )
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Shopdrawing: $title")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Bagikan Shopdrawing"))
}
