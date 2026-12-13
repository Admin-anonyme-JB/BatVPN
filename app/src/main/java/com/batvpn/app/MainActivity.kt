package com.batvpn.app

import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.StringReader
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream

private val Night = Color(0xFF101426)
private val Panel = Color(0xFF1A2138)
private val Purple = Color(0xFF7C5CFC)
private val Muted = Color(0xFFAAB2CA)

internal data class ServerConfig(
    val fileName: String,
    val displayName: String,
    val countryName: String,
    val flag: String,
    val file: File
)
internal data class ImportSummary(val imported: Int, val rejected: Int)

class MainActivity : ComponentActivity() {
    private val vpnExecutor = Executors.newSingleThreadExecutor()
    private val backend by lazy { GoBackend(applicationContext) }
    private var pendingServer: ServerConfig? = null
    private var statusCallback: ((String, Boolean) -> Unit)? = null
    private lateinit var vpnPermissionLauncher: androidx.activity.result.ActivityResultLauncher<Intent>

    private val tunnel = object : Tunnel {
        override fun getName(): String = "BatVPN"
        override fun onStateChange(newState: Tunnel.State) = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vpnPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val server = pendingServer
            if (result.resultCode == RESULT_OK && server != null) startTunnel(server)
            else statusCallback?.invoke("Autorisation VPN refusée", false)
        }
        setContent { BatVpnApp(this) }
    }

    internal fun requestConnection(server: ServerConfig, callback: (String, Boolean) -> Unit) {
        pendingServer = server
        statusCallback = callback
        val permissionIntent = VpnService.prepare(this)
        if (permissionIntent == null) startTunnel(server) else vpnPermissionLauncher.launch(permissionIntent)
    }

    private fun startTunnel(server: ServerConfig) {
        statusCallback?.invoke("Connexion à \${server.displayName}…", false)
        vpnExecutor.execute {
            try {
                val config = BufferedReader(server.file.reader()).use { Config.parse(it) }
                backend.setState(tunnel, Tunnel.State.UP, config)
                runOnUiThread { statusCallback?.invoke("Connecté à \${server.displayName}", true) }
            } catch (error: Exception) {
                runOnUiThread { statusCallback?.invoke("Échec : \${error.message ?: "configuration invalide"}", false) }
            }
        }
    }

    internal fun disconnect(callback: (String, Boolean) -> Unit) {
        statusCallback = callback
        vpnExecutor.execute {
            try {
                backend.setState(tunnel, Tunnel.State.DOWN, null)
                runOnUiThread { callback("Déconnecté", false) }
            } catch (error: Exception) {
                runOnUiThread { callback("Déconnexion impossible : \${error.message}", true) }
            }
        }
    }

    internal fun importArchive(uri: Uri): ImportSummary {
        val target = File(filesDir, "wireguard").apply { mkdirs() }
        var imported = 0
        var rejected = 0
        var totalBytes = 0L
        contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val baseName = entry.name.substringAfterLast('/')
                        if (baseName.endsWith(".conf", true) || baseName.endsWith(".conf.txt", true)) {
                            try {
                                val bytes = zip.readBounded(96 * 1024)
                                totalBytes += bytes.size
                                require(totalBytes <= 5L * 1024 * 1024) { "Archive trop volumineuse" }
                                val text = bytes.toString(Charsets.UTF_8)
                                BufferedReader(StringReader(text)).use { Config.parse(it) }
                                val safeName = baseName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                File(target, safeName).writeText(text, Charsets.UTF_8)
                                imported++
                            } catch (_: Exception) {
                                rejected++
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: throw IllegalArgumentException("Impossible de lire le fichier sélectionné")
        return ImportSummary(imported, rejected)
    }

    internal fun loadServers(): List<ServerConfig> {
        val directory = File(filesDir, "wireguard")
        return directory.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".conf", true) || it.name.endsWith(".conf.txt", true)) }
            ?.mapNotNull { file ->
                val match = Regex("(?:wg-|wireguard_-)([A-Z]{2})-FREE-([0-9]+)", RegexOption.IGNORE_CASE).find(file.name)
                    ?: return@mapNotNull null
                val info = countryInfo(match.groupValues[1].uppercase())
                ServerConfig(file.name, "\${info.second} \${match.groupValues[2]}", info.second, info.first, file)
            }
            ?.sortedWith(compareBy<ServerConfig> { it.countryName }.thenBy { it.displayName })
            ?: emptyList()
    }

    override fun onDestroy() {
        super.onDestroy()
        vpnExecutor.shutdown()
    }
}

private fun ZipInputStream.readBounded(maxBytes: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        require(output.size() + count <= maxBytes) { "Configuration trop volumineuse" }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

private fun countryInfo(code: String): Pair<String, String> = when (code) {
    "US" -> "🇺🇸" to "États-Unis"
    "NL" -> "🇳🇱" to "Pays-Bas"
    "CA" -> "🇨🇦" to "Canada"
    "SG" -> "🇸🇬" to "Singapour"
    "RO" -> "🇷🇴" to "Roumanie"
    "PL" -> "🇵🇱" to "Pologne"
    "JP" -> "🇯🇵" to "Japon"
    "NO" -> "🇳🇴" to "Norvège"
    "CH" -> "🇨🇭" to "Suisse"
    "MX" -> "🇲🇽" to "Mexique"
    else -> "🌐" to code
}

@Composable
private fun BatVpnApp(activity: MainActivity) {
    var connected by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Aucun tunnel actif") }
    var tab by remember { mutableIntStateOf(0) }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var servers by remember { mutableStateOf(activity.loadServers()) }
    var importing by remember { mutableStateOf(false) }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            try {
                val result = activity.importArchive(uri)
                servers = activity.loadServers()
                message = "\${result.imported} configuration(s) importée(s), \${result.rejected} rejetée(s)"
                Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                message = "Import impossible : \${error.message}"
                Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
            } finally { importing = false }
        }
    }
    val selected = servers.firstOrNull { it.fileName == selectedName } ?: servers.firstOrNull()
    val openZip = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }

    MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Panel, primary = Purple, onBackground = Color.White, onSurface = Color.White)) {
        Scaffold(containerColor = Night, bottomBar = {
            NavigationBar(containerColor = Panel, contentColor = Muted) {
                NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Accueil") })
                NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.Public, null) }, label = { Text("Pays") })
                NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Réglages") })
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Brush.verticalGradient(listOf(Color(0xFF171D35), Night))).padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(Purple, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Shield, null, tint = Color.White, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("BatVPN", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("PRIVATE. FAST. SECURE.", fontSize = 10.sp, color = Muted, letterSpacing = 1.4.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(color = if (connected) Color(0xFF183B35) else Color(0xFF33283A), shape = CircleShape) {
                        Text(if (connected) "● CONNECTÉ" else "● DÉCONNECTÉ", Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            color = if (connected) Color(0xFF65D6A4) else Color(0xFFFFB4AB), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                when (tab) {
                    0 -> {
                        Text("Votre connexion", color = Muted, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(116.dp).background(Color(0xFF29244A), CircleShape), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(88.dp).background(Purple.copy(alpha = .18f), CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Shield, null, tint = Color(0xFFB8A8FF), modifier = Modifier.size(48.dp))
                                    }
                                }
                                Spacer(Modifier.height(18.dp))
                                Text(if (connected) "Connexion active" else "Vous n'êtes pas connecté", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                Text(message, color = Muted, fontSize = 12.sp)
                                Spacer(Modifier.height(16.dp))
                                Text(selected?.let { "Serveur : \${it.flag} \${it.displayName}" } ?: "Importez l'archive de configurations pour commencer",
                                    color = Muted, fontSize = 11.sp)
                                Spacer(Modifier.height(18.dp))
                                Button(onClick = {
                                    if (connected) activity.disconnect { text, state -> message = text; connected = state }
                                    else if (selected != null) activity.requestConnection(selected) { text, state -> message = text; connected = state }
                                    else openZip()
                                }, enabled = !importing, colors = ButtonDefaults.buttonColors(containerColor = if (connected) Color(0xFFB84A55) else Purple),
                                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp)) {
                                    Icon(Icons.Default.Bolt, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (connected) "DÉCONNECTER" else if (selected == null) "IMPORTER LES SERVEURS" else "CONNEXION RAPIDE",
                                        fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Serveurs importés", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("\${servers.size}", color = Color(0xFFB8A8FF), fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = openZip, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.CloudUpload, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Importer Vpn.zip ou une archive WireGuard")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Les clés restent dans le stockage privé de l'application et ne sont pas publiées sur GitHub.", color = Muted, fontSize = 11.sp)
                    }
                    1 -> {
                        Text("Pays et serveurs", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Sélectionnez un serveur importé", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp, bottom = 14.dp))
                        if (servers.isEmpty()) Text("Aucun serveur importé. Utilisez le bouton d'import sur l'accueil.", color = Muted)
                        else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            items(servers, key = { it.fileName }) { server ->
                                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.fillMaxWidth().clickable { selectedName = server.fileName; tab = 0 }.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(server.flag, fontSize = 25.sp)
                                        Spacer(Modifier.width(13.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(server.countryName, fontWeight = FontWeight.SemiBold)
                                            Text(server.displayName, color = Muted, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Text("Réglages", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Protocole : WireGuard", color = Muted, modifier = Modifier.padding(top = 16.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Les profils sont importés dans le stockage privé de BatVPN. Les fichiers contenant des clés privées ne sont pas intégrés au dépôt source.",
                            color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("Version : 0.2.0", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
