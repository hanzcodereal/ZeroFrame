package com.hanzdev.zeroframe.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.hanzdev.zeroframe.system.AdbProtocolClient
import com.hanzdev.zeroframe.ui.theme.ZeroFrameTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class JunkGroup(val title: String, val files: List<File>, val safe: Boolean) {
    val bytes = files.sumOf { it.length() }
}

private fun scanJunk(root: File): List<JunkGroup> {
    val temp = mutableListOf<File>()
    val thumbs = mutableListOf<File>()
    val partial = mutableListOf<File>()
    val apks = mutableListOf<File>()
    val empty = mutableListOf<File>()
    val androidDir = File(root, "Android")

    fun walk(dir: File, depth: Int, insideThumbs: Boolean) {
        val children = dir.listFiles() ?: return
        if (children.isEmpty() && depth > 1) empty.add(dir)
        for (file in children) {
            if (file == androidDir || file.canonicalPath != file.absolutePath) continue
            if (file.isDirectory) {
                walk(file, depth + 1, insideThumbs || file.name.equals(".thumbnails", true))
                continue
            }
            val ext = file.extension.lowercase()
            when {
                insideThumbs -> thumbs.add(file)
                ext in setOf("tmp", "temp", "log") -> temp.add(file)
                ext in setOf("crdownload", "part", "partial") -> partial.add(file)
                ext in setOf("apk", "xapk", "apks") -> apks.add(file)
            }
        }
    }
    walk(root, 0, false)

    return listOf(
        JunkGroup("File sementara & log", temp, true),
        JunkGroup("Cache thumbnail", thumbs, true),
        JunkGroup("Unduhan tidak selesai", partial, false),
        JunkGroup("File APK installer", apks, false),
        JunkGroup("Folder kosong", empty, true)
    ).filter { it.files.isNotEmpty() }
}

class CleanerActivity : ComponentActivity() {
    private var hasAccess by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf("")
    private var groups by mutableStateOf<List<JunkGroup>>(emptyList())
    private var selected by mutableStateOf<Set<String>>(emptySet())

    private val legacyPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshAccess() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ZeroFrameTheme {
                Surface(Modifier.fillMaxSize()) { CleanerContent() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAccess()
    }

    private fun refreshAccess() {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val changed = granted && !hasAccess
        hasAccess = granted
        if (changed) scan()
    }

    private fun requestAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val direct = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(direct) }.onFailure {
                runCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            }
        } else {
            legacyPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    private fun scan(note: String = "") {
        lifecycleScope.launch {
            busy = true
            message = note
            groups = withContext(Dispatchers.IO) { scanJunk(Environment.getExternalStorageDirectory()) }
            selected = groups.filter { it.safe }.map { it.title }.toSet()
            busy = false
        }
    }

    private fun clean() {
        lifecycleScope.launch {
            busy = true
            val targets = groups.filter { it.title in selected }.flatMap { it.files }
            val (count, bytes) = withContext(Dispatchers.IO) {
                var count = 0
                var bytes = 0L
                for (file in targets) {
                    val size = if (file.isFile) file.length() else 0L
                    if (file.delete()) {
                        count++
                        bytes += size
                    }
                }
                count to bytes
            }
            scan("$count item dihapus, ${Formatter.formatFileSize(this@CleanerActivity, bytes)} dibebaskan")
        }
    }

    private fun cleanAllAppCaches() {
        lifecycleScope.launch {
            busy = true
            message = "Membersihkan cache semua aplikasi..."
            val result = withContext(Dispatchers.IO) {
                val stat = { StatFs(Environment.getDataDirectory().path).availableBytes }
                val before = stat()
                val shell = runCatching {
                    AdbProtocolClient.executeEphemeralShell(
                        context = applicationContext,
                        preferredHost = null,
                        preferredPort = 0,
                        shellCommand = "pm trim-caches 999999999999",
                        allowAutoConnectFallback = true
                    )
                }.getOrNull()
                if (shell?.executed == true) {
                    delay(2500)
                    (stat() - before).coerceAtLeast(0L)
                } else {
                    null
                }
            }
            message = if (result == null) {
                "ADB belum tersambung. Aktifkan Debug Nirkabel dan pairing di Pengaturan ADB."
            } else {
                "Cache aplikasi dibersihkan, ${Formatter.formatFileSize(this@CleanerActivity, result)} dibebaskan"
            }
            busy = false
        }
    }

    @Composable
    private fun CleanerContent() {
        var confirm by remember { mutableStateOf(false) }
        val total = groups.filter { it.title in selected }.sumOf { it.bytes }

        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Pembersih Sampah", style = MaterialTheme.typography.headlineSmall)
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            OutlinedButton(onClick = { cleanAllAppCaches() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Bersihkan cache semua aplikasi (ADB)")
            }

            if (!hasAccess) {
                Text("Izinkan akses semua file agar Zero Frame bisa memindai dan menghapus sampah.")
                Button(onClick = { requestAccess() }, modifier = Modifier.fillMaxWidth()) { Text("Beri izin") }
                return@Column
            }

            if (!busy && groups.isEmpty()) Text("Tidak ada sampah ditemukan.")

            LazyColumn(Modifier.weight(1f)) {
                items(groups, key = { it.title }) { group ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                        Checkbox(
                            checked = group.title in selected,
                            enabled = !busy,
                            onCheckedChange = { on ->
                                selected = if (on) selected + group.title else selected - group.title
                            }
                        )
                        Column {
                            Text(
                                "${group.title} (${group.files.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(Formatter.formatFileSize(this@CleanerActivity, group.bytes))
                            Text(
                                group.files.take(5).joinToString("\n") { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { scan() }, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text("Pindai ulang")
                }
                Button(
                    onClick = { confirm = true },
                    enabled = !busy && selected.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Hapus ${Formatter.formatFileSize(this@CleanerActivity, total)}")
                }
            }
        }

        if (confirm) {
            AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text("Hapus permanen?") },
                text = { Text("File pada kategori yang dicentang akan dihapus dan tidak bisa dikembalikan.") },
                confirmButton = {
                    TextButton(onClick = { confirm = false; clean() }) { Text("Hapus") }
                },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal") } }
            )
        }
    }
}
