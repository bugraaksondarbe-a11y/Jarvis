package com.jarvis.assistant

import android.os.Bundle
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val ComponentActivity.dataStore by preferencesDataStore(name = "jarvis_settings")
private val KEY_URL = stringPreferencesKey("server_url")
private val KEY_TOKEN = stringPreferencesKey("client_token")
private val KEY_RULES = stringPreferencesKey("user_rules")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JarvisApp() }
    }
}

data class ChatLine(val who: String, val text: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisApp() {
    val context = androidx.compose.ui.platform.LocalContext.current as ComponentActivity
    val scope = rememberCoroutineScope()
    val client = remember {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    var serverUrl by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var rules by remember { mutableStateOf("Türkçe konuş. Açık ve anlaşılır cevap ver. Bilmediğin bilgileri uydurma. Önemli işlemlerden önce benden izin iste.") }
    var message by remember { mutableStateOf("") }
    var imagePrompt by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Sunucu adresini Ayarlar bölümüne gir.") }
    var generatedImage by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val lines = remember { mutableStateListOf<ChatLine>() }

    LaunchedEffect(Unit) {
        context.dataStore.data.collect { prefs ->
            serverUrl = prefs[KEY_URL] ?: ""
            token = prefs[KEY_TOKEN] ?: ""
            rules = prefs[KEY_RULES] ?: rules
        }
    }

    suspend fun post(path: String, payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val base = serverUrl.trim().trimEnd('/')
        require(base.startsWith("https://")) { "Sunucu adresi https:// ile başlamalı." }
        require(token.isNotBlank()) { "JARVIS istemci token'ı Ayarlar bölümünde boş." }
        val body = payload.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("$base$path")
            .addHeader("Content-Type", "application/json")
            .addHeader("X-Jarvis-Client-Token", token)
            .post(body)
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw Exception("Sunucu ${response.code}: $text")
            JSONObject(text)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("JARVIS", fontWeight = FontWeight.Bold)
                            Text("Kişisel yapay zekâ asistanın", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    actions = {
                        IconButton(onClick = { tab = 2 }) { Icon(Icons.Default.Settings, "Ayarlar") }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Chat, null) }, label = { Text("Sohbet") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Image, null) }, label = { Text("Görsel") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Ayarlar") })
                }
            }
        ) { padding ->
            when (tab) {
                0 -> Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                    Text(status, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(lines) { line ->
                            Card {
                                Column(Modifier.padding(12.dp)) {
                                    Text(line.who, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(line.text)
                                }
                            }
                        }
                    }
                    OutlinedTextField(message, { message = it }, Modifier.fillMaxWidth(), label = { Text("JARVIS'e mesaj yaz") })
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val sent = message.trim()
                            if (sent.isNotEmpty() && !busy) {
                                message = ""
                                lines.add(ChatLine("Sen", sent))
                                busy = true
                                scope.launch {
                                    try {
                                        val result = post("/chat", JSONObject().put("message", sent).put("rules", rules))
                                        lines.add(ChatLine("JARVIS", result.optString("reply", "Boş yanıt.")))
                                        status = "Bağlantı başarılı"
                                    } catch (e: Exception) { status = e.message ?: "Bağlantı hatası" }
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { if (busy) CircularProgressIndicator(Modifier.size(18.dp)) else Text("Gönder") }
                }
                1 -> Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
                    Text("Görsel oluştur", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(imagePrompt, { imagePrompt = it }, Modifier.fillMaxWidth(), label = { Text("Nasıl bir görsel istiyorsun?") }, minLines = 3)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (imagePrompt.isNotBlank() && !busy) {
                                busy = true
                                generatedImage = null
                                scope.launch {
                                    try {
                                        val result = post("/image", JSONObject().put("prompt", imagePrompt).put("size", "1024x1024"))
                                        val bytes = Base64.decode(result.getString("image_base64"), Base64.DEFAULT)
                                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        generatedImage = bitmap.asImageBitmap()
                                        status = "Görsel oluşturuldu"
                                    } catch (e: Exception) { status = e.message ?: "Görsel üretim hatası" }
                                    busy = false
                                }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth()
                    ) { if (busy) CircularProgressIndicator(Modifier.size(18.dp)) else Text("Görsel oluştur") }
                    generatedImage?.let { Image(bitmap = it, contentDescription = "JARVIS tarafından oluşturulan görsel", modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
                else -> Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
                    Text("JARVIS ayarları", style = MaterialTheme.typography.titleLarge)
                    Text("Sunucu adresi ve istemci token'ı backend yöneticisinden alınır. OpenAI API anahtarını buraya yazma.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(serverUrl, { serverUrl = it }, Modifier.fillMaxWidth(), label = { Text("Backend HTTPS adresi") }, placeholder = { Text("https://jarvis-sunucun.example") })
                    OutlinedTextField(token, { token = it }, Modifier.fillMaxWidth(), label = { Text("JARVIS istemci token'ı") })
                    Spacer(Modifier.height(12.dp))
                    Text("Kendi kuralların", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(rules, { rules = it }, Modifier.fillMaxWidth(), minLines = 6, label = { Text("JARVIS nasıl davransın?") })
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = {
                        scope.launch {
                            context.dataStore.edit { prefs ->
                                prefs[KEY_URL] = serverUrl.trim()
                                prefs[KEY_TOKEN] = token
                                prefs[KEY_RULES] = rules
                            }
                            status = "Ayarlar telefona kaydedildi."
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Ayarları kaydet") }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
