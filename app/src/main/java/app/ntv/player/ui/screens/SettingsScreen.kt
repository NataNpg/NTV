package app.ntv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ntv.player.AppContainer
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import app.ntv.player.R
import app.ntv.player.core.data.XtreamApi
import app.ntv.player.core.data.providerApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.first
import app.ntv.player.core.model.AspectMode
import app.ntv.player.core.model.PlaylistConfig
import app.ntv.player.core.model.Settings
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.components.TopBar
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvError
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val settings = container.prefs.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())
    val playlist = container.prefs.playlist.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _testResults = MutableStateFlow<List<Pair<String, Boolean>>?>(null)
    val testResults = _testResults.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private val _account = MutableStateFlow<XtreamApi.Account?>(null)
    val account = _account.asStateFlow()
    private val _accountReady = MutableStateFlow(false)
    val accountReady = _accountReady.asStateFlow()

    init {
        viewModelScope.launch {
            val cfg = container.prefs.playlist.first()?.providerApi()
            if (cfg != null) _account.value = runCatching { container.xtream.account(cfg) }.getOrNull()
            _accountReady.value = true
        }
    }

    fun update(transform: (Settings) -> Settings) {
        viewModelScope.launch { container.prefs.setSettings(transform(settings.value)) }
    }

    fun testConnection() {
        viewModelScope.launch {
            _busy.value = true
            _testResults.value = container.catalog.connectionTest()
            _busy.value = false
        }
    }

    fun dismissTest() { _testResults.value = null }

    fun removePlaylist(onDone: () -> Unit) {
        viewModelScope.launch {
            container.prefs.setPlaylist(null)
            container.prefs.setActiveProfile(null)
            onDone()
        }
    }

    fun clearProfileData() {
        viewModelScope.launch { container.library.clearAll() }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onPlaylistRemoved: () -> Unit) {
    val vm: SettingsViewModel = ntvViewModel { SettingsViewModel(it) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playlist by vm.playlist.collectAsStateWithLifecycle()
    val testResults by vm.testResults.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val accountReady by vm.accountReady.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showPinDialog by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(NtvBackground).verticalScroll(rememberScrollState())) {
        TopBar("Configurações", onBack)
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Section("Reprodução") {
                Text("Formato da imagem", color = NtvText, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.aspect == mode,
                            onClick = { vm.update { it.copy(aspect = mode) } },
                            label = { Text(when (mode) { AspectMode.ORIGINAL -> "Original"; AspectMode.PREENCHER -> "Preencher"; AspectMode.ESTICAR -> "Esticar" }) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NtvAccent, selectedLabelColor = NtvText),
                        )
                    }
                }
                Text(
                    "Original mostra a imagem inteira (com faixas pretas), Preencher amplia cortando as bordas e Esticar ocupa a tela.",
                    color = NtvTextDim, style = MaterialTheme.typography.bodySmall,
                )
                SwitchRow("Avançar para o próximo episódio automaticamente", settings.autoNext) { v -> vm.update { it.copy(autoNext = v) } }
            }
            Section("Tela") {
                Text("Tamanho das letras", color = NtvText, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.9f to "Pequena", 1f to "Padrão", 1.2f to "Grande").forEach { (scale, label) ->
                        FilterChip(
                            selected = settings.fontScale == scale,
                            onClick = { vm.update { it.copy(fontScale = scale) } },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NtvAccent, selectedLabelColor = NtvText),
                        )
                    }
                }
            }
            Section("Proteção") {
                SwitchRow("Proteger categorias adultas com senha", settings.parentalEnabled) { v -> vm.update { it.copy(parentalEnabled = v) } }
                Text(
                    "Protege as categorias adultas de Ao Vivo, Filmes e Séries com uma senha numérica. A senha padrão é 0000.",
                    color = NtvTextDim, style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { showPinDialog = true }) { Text("Trocar senha", color = NtvAccentLight) }
            }
            Section("Lista") {
                val p = playlist
                if (p == null) {
                    Text("Nenhuma lista configurada.", color = NtvTextDim)
                } else {
                    Text(p.name, color = NtvText, fontWeight = FontWeight.Bold)
                    Text(
                        when (p) {
                            is PlaylistConfig.Xtream -> "Xtream Codes · ${p.server}"
                            is PlaylistConfig.M3u -> "M3U · ${p.url}"
                        },
                        color = NtvTextDim, style = MaterialTheme.typography.bodySmall,
                    )
                }
                val exp = account?.expDate
                val expired = exp != null && exp * 1000 < System.currentTimeMillis()
                Text(
                    when {
                        !accountReady -> "Validade: consultando o provedor…"
                        exp == null -> "Validade: não informada pelo provedor"
                        else -> {
                            val days = ((exp * 1000 - System.currentTimeMillis()) / 86_400_000L).toInt()
                            val date = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(exp * 1000))
                            "Validade: $date · " + if (days < 0) "vencida há ${-days} dia(s)" else "faltam $days dia(s)"
                        }
                    },
                    color = if (expired) NtvError else NtvAccentLight,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Image(
                        painter = painterResource(R.drawable.qr_lista),
                        contentDescription = "QR code para renovar ou solicitar a lista",
                        modifier = Modifier.size(132.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).padding(6.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Renovar ou solicitar lista", color = NtvText, fontWeight = FontWeight.Bold)
                        Text(
                            "Aponte a câmera do celular para o QR code e fale com a gente no WhatsApp (42) 99804-0495.",
                            color = NtvTextDim, style = MaterialTheme.typography.bodySmall,
                        )
                        Button(
                            onClick = { openWhatsApp(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = NtvAccent),
                        ) { Text("Abrir WhatsApp") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = vm::testConnection,
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = NtvAccent),
                    ) { Text(if (busy) "Testando…" else "Testar conexão") }
                    Button(
                        onClick = { showRemoveConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NtvSurface),
                    ) { Text("Remover lista", color = NtvError) }
                }
                Text(
                    "O teste confere a lista configurada, a autenticação no provedor e o catálogo carregado.",
                    color = NtvTextDim, style = MaterialTheme.typography.bodySmall,
                )
            }
            Section("TMDB · sinopse e capas") {
                var key by remember(settings.tmdbKey) { mutableStateOf(settings.tmdbKey) }
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("Chave da API TMDB (v3)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { vm.update { it.copy(tmdbKey = key.trim()) } },
                        colors = ButtonDefaults.buttonColors(containerColor = NtvAccent),
                    ) { Text("Salvar chave") }
                    if (settings.tmdbKey.isNotBlank()) {
                        TextButton(onClick = { vm.update { it.copy(tmdbKey = "") } }) { Text("Remover", color = NtvError) }
                    }
                }
                Text(
                    if (settings.tmdbKey.isNotBlank()) {
                        "Chave ativa: ao abrir um título, o NTV busca sinopse, capa original e nota no TMDB pelo nome."
                    } else {
                        "Sem chave, o NTV usa a sinopse e a capa do seu provedor. Para usar o TMDB, crie uma chave gratuita em themoviedb.org → Configurações → API e cole a chave (v3) aqui."
                    },
                    color = NtvTextDim, style = MaterialTheme.typography.bodySmall,
                )
            }
            Section("Dados") {
                TextButton(onClick = vm::clearProfileData) {
                    Text("Apagar favoritos, Continuar assistindo e histórico deste perfil", color = NtvError)
                }
            }
            Section("Sobre") {
                Text("NTV · Versão 1.10 (12)", color = NtvText, fontWeight = FontWeight.Bold)
                Text(
                    "O NTV é um reprodutor: não fornece nem vende conteúdo. Os canais e títulos exibidos vêm do serviço contratado por você.",
                    color = NtvTextDim, style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showPinDialog) {
        var current by remember { mutableStateOf("") }
        var new1 by remember { mutableStateOf("") }
        var new2 by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        Dialog(onDismissRequest = { showPinDialog = false }) {
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(NtvSurface).padding(24.dp).width(360.dp)) {
                Text("Trocar senha de proteção", color = NtvText, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(current, { current = it }, label = { Text("Senha atual") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(new1, { new1 = it }, label = { Text("Nova senha (4 a 6 números)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(new2, { new2 = it }, label = { Text("Repita a nova senha") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = NtvError, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { showPinDialog = false }) { Text("Cancelar", color = NtvTextDim) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            when {
                                current != settings.parentalPin -> error = "Senha atual incorreta."
                                new1.length !in 4..6 || !new1.all(Char::isDigit) -> error = "A senha deve ter de 4 a 6 números."
                                new1 != new2 -> error = "As senhas não conferem. Digite a nova senha de novo."
                                else -> { vm.update { it.copy(parentalPin = new1) }; showPinDialog = false }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NtvAccent),
                    ) { Text("Salvar") }
                }
            }
        }
    }

    if (showRemoveConfirm) {
        Dialog(onDismissRequest = { showRemoveConfirm = false }) {
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(NtvSurface).padding(24.dp).width(360.dp)) {
                Text("Remover lista?", color = NtvText, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Text("O catálogo sai do aparelho e você volta para a tela de conexão. Seus perfis e favoritos são mantidos.", color = NtvTextDim)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { showRemoveConfirm = false }) { Text("Cancelar", color = NtvTextDim) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { showRemoveConfirm = false; vm.removePlaylist(onPlaylistRemoved) },
                        colors = ButtonDefaults.buttonColors(containerColor = NtvError),
                    ) { Text("Remover") }
                }
            }
        }
    }

    testResults?.let { results ->
        Dialog(onDismissRequest = vm::dismissTest) {
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(NtvSurface).padding(24.dp).width(360.dp)) {
                Text("Teste de conexão", color = NtvText, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                results.forEach { (label, ok) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(if (ok) "✓" else "✗", color = if (ok) NtvAccentLight else NtvError, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(10.dp))
                        Text(label, color = NtvText)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = vm::dismissTest, colors = ButtonDefaults.buttonColors(containerColor = NtvAccent), modifier = Modifier.fillMaxWidth()) {
                    Text("Fechar")
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(NtvSurface).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = NtvAccentLight, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = NtvText, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private const val WHATSAPP_URL =
    "https://wa.me/5542998040495?text=Ol%C3%A1!%20Quero%20renovar%20ou%20solicitar%20minha%20lista%20NTV."

private fun openWhatsApp(context: android.content.Context) {
    val opened = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(WHATSAPP_URL))) }.isSuccess
    if (!opened) Toast.makeText(context, "WhatsApp não encontrado neste aparelho. Use o QR code no celular.", Toast.LENGTH_LONG).show()
}