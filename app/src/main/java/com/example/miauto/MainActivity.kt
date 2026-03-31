@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.miauto

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.miauto.ui.theme.MiAutoTheme
import java.io.File
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val securityManager = SecurityManager(this)
        
        enableEdgeToEdge()
        setContent {
            var unlockTrigger by remember { mutableLongStateOf(System.currentTimeMillis()) }
            var isUnlocked by remember(unlockTrigger) { mutableStateOf(false) }

            MiAutoTheme {
                if (isUnlocked) {
                    MainContent(
                        securityManager = securityManager,
                        onLockRequested = { unlockTrigger = System.currentTimeMillis() }
                    )
                } else {
                    PinLockScreen(
                        securityManager = securityManager,
                        onUnlocked = { isUnlocked = true }
                    )
                }
            }
        }
    }
}

@Composable
fun MainContent(securityManager: SecurityManager, onLockRequested: () -> Unit) {
    val context = LocalContext.current
    val fileList = remember { mutableStateListOf<File>() }
    var selectedFile by remember { mutableStateOf<File?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    fun loadFiles() {
        fileList.clear()
        val files = context.filesDir.listFiles()
        if (files != null) {
            fileList.addAll(files.sortedByDescending { it.lastModified() })
        }
    }

    LaunchedEffect(Unit) {
        loadFiles()
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            saveFileToInternalStorage(context, it)
            loadFiles()
        }
    }

    // VISOR DE ARCHIVOS
    if (selectedFile != null) {
        val file = selectedFile!!
        val isImage = file.name.lowercase().let { 
            it.endsWith(".jpg") || it.endsWith(".png") || it.endsWith(".jpeg") 
        }
        val isPdf = file.name.lowercase().endsWith(".pdf")

        AlertDialog(
            onDismissRequest = { selectedFile = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxSize(),
            text = {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (isImage) {
                        AsyncImage(
                            model = file,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentScale = ContentScale.Fit
                        )
                    } else if (isPdf) {
                        PdfViewer(file, modifier = Modifier.weight(1f))
                    } else {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(100.dp))
                        Text(file.name, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { openFileExternally(context, file) }) {
                            Text("Abrir con otra aplicación")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedFile = null }) { Text("Cerrar") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("¿Cambiar PIN?") },
            text = { Text("Se borrará tu PIN actual y tendrás que configurar uno nuevo.") },
            confirmButton = {
                TextButton(onClick = {
                    securityManager.deletePin()
                    showDeleteDialog = false
                    onLockRequested()
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Mis Documentos Seguros") },
                actions = {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Default.LockReset, contentDescription = "Cambiar PIN")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { filePickerLauncher.launch("*/*") },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Añadir Archivo")
            }
        }
    ) { innerPadding ->
        if (fileList.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(text = "No hay archivos guardados. Pulsa +")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(fileList) { file ->
                    FileItem(file, onClick = { selectedFile = file })
                }
            }
        }
    }
}

@Composable
fun FileItem(file: File, onClick: () -> Unit) {
    val isImage = file.name.lowercase().let { 
        it.endsWith(".jpg") || it.endsWith(".png") || it.endsWith(".jpeg") 
    }
    val isPdf = file.name.lowercase().endsWith(".pdf")

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    isImage -> Icons.Default.Image
                    isPdf -> Icons.Default.PictureAsPdf
                    else -> Icons.Default.Description
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun PdfViewer(file: File, modifier: Modifier = Modifier) {
    val renderer = remember(file) {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        PdfRenderer(pfd)
    }

    DisposableEffect(renderer) {
        onDispose {
            renderer.close()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(renderer.pageCount) { index ->
            PdfPage(renderer, index)
        }
    }
}

@Composable
fun PdfPage(renderer: PdfRenderer, pageIndex: Int) {
    val bitmap = remember(renderer, pageIndex) {
        renderer.openPage(pageIndex).use { page ->
            val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "Página ${pageIndex + 1}",
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat()),
        contentScale = ContentScale.Fit
    )
}

fun openFileExternally(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, context.contentResolver.getType(uri) ?: "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Abrir con..."))
    } catch (e: Exception) {
        // Manejar error si no hay apps para abrir el archivo
    }
}

fun saveFileToInternalStorage(context: Context, uri: Uri) {
    val fileName = getFileName(context, uri) ?: "archivo_${System.currentTimeMillis()}"
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(File(context.filesDir, fileName)).use { output ->
            input.copyTo(output)
        }
    }
}

fun getFileName(context: Context, uri: Uri): String? {
    var name: String? = null
    context.contentResolver.query(uri, null, null, null, null)?.use {
        if (it.moveToFirst()) {
            val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1) name = it.getString(nameIndex)
        }
    }
    return name
}
