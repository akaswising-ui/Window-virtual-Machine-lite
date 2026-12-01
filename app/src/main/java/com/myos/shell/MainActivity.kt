package com.myos.shell

import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {
    private external fun nativeInspectExe(path: String): String
    private external fun nativeMessageBoxDemo(title: String, message: String): String

    companion object {
        init {
            System.loadLibrary("myos_native")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createVirtualFileSystem()

        val openDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importIntoSandbox(uri)
        }

        setContent {
            MaterialTheme {
                MyOSDesktop(
                    rootPath = File(filesDir, "C").absolutePath,
                    onImport = { callback ->
                        importedCallback = callback
                        openDocument.launch(arrayOf("*/*"))
                    },
                    onInspect = { path -> nativeInspectExe(path) },
                    onMessageBoxDemo = { title, message -> nativeMessageBoxDemo(title, message) }
                )
            }
        }
    }

    private fun createVirtualFileSystem() {
        listOf(
            "C/System",
            "C/Users/Guest/Desktop",
            "C/Users/Guest/Downloads",
            "C/Users/Guest/Documents",
            "C/Program Files"
        ).forEach { File(filesDir, it).mkdirs() }
    }

    private fun importIntoSandbox(uri: Uri) {
        try {
            val displayName = queryDisplayName(uri)
            if (!displayName.endsWith(".exe", ignoreCase = true)) {
                Toast.makeText(this, "Please select a .exe file.", Toast.LENGTH_LONG).show()
                return
            }

            val downloads = File(filesDir, "C/Users/Guest/Downloads").apply { mkdirs() }
            val safeName = displayName.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._ -]"), "_")
            val destination = File(downloads, safeName)
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Unable to open the selected file." }
                FileOutputStream(destination).use { output -> input.copyTo(output) }
            }
            Toast.makeText(this, "Imported to C:\\Users\\Guest\\Downloads", Toast.LENGTH_LONG).show()
            importedCallback?.invoke(destination)
        } catch (error: Exception) {
            Toast.makeText(this, "Import failed: ${error.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
        }
    }

    private var importedCallback: ((File) -> Unit)? = null

    private fun queryDisplayName(uri: Uri): String {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "program.exe"
        val cursor: Cursor? = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = it.getString(index) ?: name
            }
        }
        return name
    }
}

private val Background = Color(0xFF0B1220)
private val Panel = Color(0xFF151F31)
private val PanelLight = Color(0xFF1C2A40)
private val Accent = Color(0xFF6CA8FF)
private val TextPrimary = Color(0xFFEAF1FF)
private val TextMuted = Color(0xFFA7B5CC)
private val Good = Color(0xFF6BD6A0)

@Composable
private fun MyOSDesktop(
    rootPath: String,
    onImport: (((File) -> Unit) -> Unit),
    onInspect: (String) -> String,
    onMessageBoxDemo: (String, String) -> String
) {
    var currentFile by remember { mutableStateOf<File?>(null) }
    var inspection by remember { mutableStateOf("No .exe selected. Import a Windows executable to inspect its PE headers.") }
    var terminalInput by remember { mutableStateOf("help") }
    var terminalOutput by remember { mutableStateOf("MyOS Terminal v0.1\nType help and tap Run.") }
    var showExplorer by remember { mutableStateOf(true) }
    var showInspector by remember { mutableStateOf(true) }
    var showTerminal by remember { mutableStateOf(false) }
    var showProcesses by remember { mutableStateOf(false) }
    var showDrawer by remember { mutableStateOf(false) }
    val importedFiles = remember { mutableStateListOf<String>() }

    fun addImportedFile(file: File) {
        currentFile = file
        if (!importedFiles.contains(file.name)) importedFiles.add(file.name)
        inspection = onInspect(file.absolutePath)
        terminalOutput += "\nImported: ${file.name}\nPE inspection completed."
        showExplorer = true
        showInspector = true
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Background) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF101A2B)).padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("MyOS", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Mobile Desktop Environment · ARM64", color = TextMuted, fontSize = 11.sp)
                }
                Text("● ONLINE", color = Good, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier.width(86.dp).background(Color(0xFF101827)).padding(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SideApp("Home", "⌂", true) { showDrawer = false }
                    SideApp("Files", "▣", showExplorer) { showExplorer = !showExplorer }
                    SideApp("EXE", "EXE", showInspector) { showInspector = !showInspector }
                    SideApp("Terminal", ">_", showTerminal) { showTerminal = !showTerminal }
                    SideApp("Processes", "▤", showProcesses) { showProcesses = !showProcesses }
                    Spacer(Modifier.weight(1f))
                    SideApp("Apps", "⋮", showDrawer) { showDrawer = !showDrawer }
                }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Text("Desktop", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text("A sandboxed Windows-style workspace running inside Android.", color = TextMuted, fontSize = 12.sp)

                    if (showDrawer) {
                        MyWindow("App drawer", onClose = { showDrawer = false }) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QuickApp("File Explorer") { showExplorer = true; showDrawer = false }
                                QuickApp("PE Inspector") { showInspector = true; showDrawer = false }
                                QuickApp("Terminal") { showTerminal = true; showDrawer = false }
                            }
                        }
                    }

                    if (showExplorer) {
                        MyWindow("File Explorer  ·  C:", onClose = { showExplorer = false }) {
                            Text("C:\\", color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("  System/", color = TextMuted, fontSize = 12.sp)
                            Text("  Users/Guest/Desktop/", color = TextMuted, fontSize = 12.sp)
                            Text("  Users/Guest/Downloads/", color = TextMuted, fontSize = 12.sp)
                            Text("  Program Files/", color = TextMuted, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            Text("Imported executables", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            if (importedFiles.isEmpty()) {
                                Text("No files imported yet.", color = TextMuted, fontSize = 12.sp)
                            } else {
                                importedFiles.forEach { Text("▣  $it", color = TextMuted, fontSize = 12.sp) }
                            }
                            Button(onClick = { onImport(::addImportedFile) }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                                Text("Import .exe", color = Color(0xFF071326))
                            }
                        }
                    }

                    if (showInspector) {
                        MyWindow("Windows EXE · PE Inspector", onClose = { showInspector = false }) {
                            Text(currentFile?.name ?: "No executable selected", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(inspection, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
                            TextButton(onClick = {
                                inspection = onMessageBoxDemo("MyOS demo", "Native C++ Win32 API stub")
                                showTerminal = true
                            }) {
                                Text("Test native MessageBoxA stub", color = Accent)
                            }
                            Text("Safety: imported files are inspected only; they are not executed.", color = Good, fontSize = 10.sp)
                        }
                    }

                    if (showTerminal) {
                        MyWindow("Terminal", onClose = { showTerminal = false }) {
                            Text(terminalOutput, color = Good, fontSize = 11.sp, lineHeight = 16.sp)
                            OutlinedTextField(
                                value = terminalInput,
                                onValueChange = { terminalInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Command", color = TextMuted) }
                            )
                            Button(onClick = {
                                val response = when (terminalInput.trim().lowercase()) {
                                    "help" -> "Commands: help, ver, whoami, dir, clear"
                                    "ver" -> "MyOS Mobile 0.1.0 (Android ARM64)"
                                    "whoami" -> "C:\\Users\\Guest"
                                    "dir" -> "System/  Users/  Program Files/"
                                    "clear" -> ""
                                    else -> "'${terminalInput.trim()}' is not a built-in command."
                                }
                                terminalOutput = if (terminalInput.trim().equals("clear", true)) "" else "$terminalOutput\n> $terminalInput\n$response"
                            }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                                Text("Run command", color = Color(0xFF071326))
                            }
                        }
                    }

                    if (showProcesses) {
                        MyWindow("Process Manager", onClose = { showProcesses = false }) {
                            Text("MyOS Shell  ·  Running", color = Good, fontSize = 12.sp)
                            Text("PE Inspector  ·  Idle", color = TextMuted, fontSize = 12.sp)
                            Text("Win32 Demo Stub  ·  On demand", color = TextMuted, fontSize = 12.sp)
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Execution backend status", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("PE parsing + JNI bridge: enabled", color = Good, fontSize = 11.sp)
                            Text("Wine / Box64 x86-to-ARM translation: not integrated", color = TextMuted, fontSize = 11.sp)
                            Text("This build cannot launch normal Windows applications yet.", color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF101A2B)).padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { showDrawer = !showDrawer },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 13.dp, vertical = 7.dp)
                ) { Text("Start", color = Color(0xFF071326), fontSize = 12.sp) }
                Text("MyOS", color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("ARM64", color = TextMuted, fontSize = 10.sp)
                Text("12:00", color = TextPrimary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SideApp(title: String, glyph: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().background(if (selected) PanelLight else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(glyph, color = if (selected) Accent else TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(title, color = TextMuted, fontSize = 9.sp)
    }
}

@Composable
private fun QuickApp(label: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = PanelLight),
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(label, modifier = Modifier.padding(10.dp), color = TextPrimary, fontSize = 11.sp)
    }
}

@Composable
private fun MyWindow(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(13.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(Accent, RoundedCornerShape(50)))
                Spacer(Modifier.width(8.dp))
                Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("×", color = TextMuted, fontSize = 17.sp) }
            }
            content()
        }
    }
}