package org.pdffreedom.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PdfFreedomApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfFreedomApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var english by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pages by remember { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            errorMessage = null
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                            ?: error("Unable to open PDF")
                        descriptor.use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                require(renderer.pageCount > 0) { "PDF has no pages" }
                                renderer.openPage(0).use { page ->
                                    val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    bitmap to renderer.pageCount
                                }
                            }
                        }
                    }
                }
                result.onSuccess { (bitmap, count) -> preview = bitmap; pages = count }
                    .onFailure { preview = null; errorMessage = if (english) "Could not preview this PDF." else "Nu s-a putut previzualiza acest PDF." }
            }
        }
    }

    MaterialTheme {
        Scaffold(topBar = {
            TopAppBar(title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Default.Description, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("PDF Freedom", fontWeight = FontWeight.Bold)
                }
            }, actions = {
                OutlinedButton(onClick = { english = !english }, modifier = Modifier.padding(end = 8.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.Language, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (english) "EN" else "RO")
                }
            })
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(if (english) "Your documents, your freedom." else "Documentele tale, libertatea ta.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(if (english) "A private, open-source PDF workspace for Android." else "Un spațiu PDF privat și open-source pentru Android.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        androidx.compose.material3.Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(32.dp))
                        Text(if (english) "Open a PDF document" else "Deschide un document PDF", style = MaterialTheme.typography.titleLarge)
                        Text(if (english) "Select a PDF from your device. This starter version previews its first page." else "Alege un PDF de pe dispozitiv. Această versiune inițială previzualizează prima pagină.")
                        Button(onClick = { picker.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
                            androidx.compose.material3.Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (english) "Choose PDF" else "Alege PDF")
                        }
                    }
                }
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                preview?.let { bitmap ->
                    Text(if (english) "Preview · $pages pages" else "Previzualizare · $pages pagini", fontWeight = FontWeight.SemiBold)
                    Card(Modifier.fillMaxWidth()) {
                        Image(bitmap.asImageBitmap(), contentDescription = "PDF page", modifier = Modifier.fillMaxWidth().height(360.dp))
                    }
                } ?: run {
                    Spacer(Modifier.height(4.dp))
                    Text(if (english) "Coming next: multi-page reading, annotations, signatures and PDF tools." else "Urmează: citire multipagină, adnotări, semnături și instrumente PDF.")
                }
            }
        }
    }
}
