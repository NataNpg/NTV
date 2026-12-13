package app.ntv.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ntv.player.AppContainer
import app.ntv.player.R
import app.ntv.player.ui.components.WORDMARK_RATIO
import app.ntv.player.ui.components.QrImage
import app.ntv.player.core.data.PlaylistReceiver
import app.ntv.player.core.model.PlaylistConfig
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvError
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetupUiState(
    val mode: Int = 0,
    val name: String = "",
    val server: String = "",
    val username: String = "",
    val password: String = "",
    val m3uUrl: String = "",
    val epgUrl: String = "",
    val busy: Boolean = false,
    val error: String? = null,
)

class SetupViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(SetupUiState())
    val state = _state.asStateFlow()

    fun update(transform: (SetupUiState) -> SetupUiState) = _state.update(transform)

    fun connect(onSaved: () -> Unit) {
        val s = _state.value
        if (s.busy) return
        val config: PlaylistConfig = if (s.mode == 0) {
            if (s.server.isBlank() || s.username.isBlank() || s.password.isBlank()) {
                _state.update { it.copy(error = "Preencha servidor, usuário e senha.") }
                return
            }
            PlaylistConfig.Xtream(
                name = s.name.ifBlank { "Xtream" },
                server = s.server.trim(),
                username = s.username.trim(),
                password = s.password.trim(),
            )
        } else {
            if (s.m3uUrl.isBlank()) {
                _state.update { it.copy(error = "Informe a URL da lista M3U.") }
                return
            }
            PlaylistConfig.M3u(
                name = s.name.ifBlank { "Lista M3U" },
                url = s.m3uUrl.trim(),
                epgUrl = s.epgUrl.trim().ifBlank { null },
            )
        }
        connectConfig(config, onSaved)
    }

    fun receive(config: PlaylistConfig, onSaved: () -> Unit) {
        if (_state.value.busy) return
        _state.update {
            when (config) {
                is PlaylistConfig.Xtream -> it.copy(mode = 0, server = config.server, username = config.username, password = config.password)
                is PlaylistConfig.M3u -> it.copy(mode = 1, m3uUrl = config.url)
            }
        }
        connectConfig(config, onSaved)
    }

    private fun connectConfig(config: PlaylistConfig, onSaved: () -> Unit) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                if (config is PlaylistConfig.Xtream) container.xtream.authenticate(config)
                container.catalog.load(config)
                val result = container.catalog.state.value
                if (result is app.ntv.player.core.data.CatalogState.Error) {
                    _state.update { it.copy(busy = false, error = result.message) }
                    return@launch
                }
                container.prefs.setPlaylist(config)
                _state.update { it.copy(busy = false) }
                onSaved()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = e.message ?: "Não foi possível conectar.") }
            }
        }
    }
}

@Composable
fun SetupScreen(onSaved: () -> Unit) {
    val vm: SetupViewModel = ntvViewModel { SetupViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    var receiveUrl by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val receiver = PlaylistReceiver { cfg -> vm.receive(cfg, onSaved) }
        receiveUrl = receiver.start()
        onDispose { receiver.stop() }
    }

    Box(Modifier.fillMaxSize().background(NtvBackground)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(40.dp))
            Image(
                painter = painterResource(R.drawable.ntv_wordmark_cor),
                contentDescription = "NTV",
                modifier = Modifier.height(46.dp).aspectRatio(WORDMARK_RATIO),
            )
            Text("Seu player de TV, filmes e séries", color = NtvTextDim, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(28.dp))
            Column(
                Modifier.fillMaxWidth().widthIn(max = 560.dp).clip(RoundedCornerShape(20.dp)).background(NtvSurface).padding(24.dp),
            ) {
                TabRow(selectedTabIndex = state.mode, containerColor = NtvSurface, contentColor = NtvAccentLight) {
                    Tab(selected = state.mode == 0, onClick = { vm.update { it.copy(mode = 0, error = null) } }) {
                        Text("Xtream Codes", Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
                    }
                    Tab(selected = state.mode == 1, onClick = { vm.update { it.copy(mode = 1, error = null) } }) {
                        Text("Lista M3U", Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { v -> vm.update { it.copy(name = v) } },
                    label = { Text("Nome da lista (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                if (state.mode == 0) {
                    OutlinedTextField(
                        value = state.server,
                        onValueChange = { v -> vm.update { it.copy(server = v) } },
                        label = { Text("Servidor (ex.: http://dns.exemplo.com:80)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = state.username,
                        onValueChange = { v -> vm.update { it.copy(username = v) } },
                        label = { Text("Usuário") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = state.password,
                        onValueChange = { v -> vm.update { it.copy(password = v) } },
                        label = { Text("Senha") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = state.m3uUrl,
                        onValueChange = { v -> vm.update { it.copy(m3uUrl = v) } },
                        label = { Text("URL da lista M3U / M3U8") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = state.epgUrl,
                        onValueChange = { v -> vm.update { it.copy(epgUrl = v) } },
                        label = { Text("URL do guia XMLTV (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.error != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(state.error!!, color = NtvError, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { vm.connect(onSaved) },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NtvAccent),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (state.busy) {
                        CircularProgressIndicator(Modifier.height(22.dp).width(22.dp), color = NtvText, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Conectando…")
                    } else {
                        Text("Conectar", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            receiveUrl?.let { url ->
                Row(
                    Modifier.fillMaxWidth().widthIn(max = 560.dp).clip(RoundedCornerShape(20.dp)).background(NtvSurface).padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    QrImage(
                        url,
                        Modifier.size(132.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).padding(6.dp),
                    )
                    Column {
                        Text("Receber lista do celular", color = NtvText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Escaneie o QR com a câmera do celular, cole o link da lista e envie para esta TV.",
                            color = NtvTextDim,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(url, color = NtvTextDim, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "O NTV é apenas um player: não fornece nem vende conteúdo. As listas e títulos exibidos vêm do serviço contratado por você.",
                color = NtvTextDim,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(bottom = 32.dp),
            )
        }
    }
}