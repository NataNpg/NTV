package app.ntv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ntv.player.AppContainer
import app.ntv.player.core.model.Profile
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.components.AvatarCircle
import app.ntv.player.ui.components.tvFocus
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import app.ntv.player.ui.theme.ProfileColors
import kotlinx.coroutines.launch

class ProfilesViewModel(private val container: AppContainer) : ViewModel() {
    val profiles = container.library.profiles

    fun select(profile: Profile, onDone: () -> Unit) {
        viewModelScope.launch {
            container.library.setActiveProfile(profile.id)
            container.prefs.setActiveProfile(profile.id)
            onDone()
        }
    }

    fun add(name: String, kids: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch { container.library.addProfile(name.trim(), kids) }
    }

    fun remove(id: String) {
        viewModelScope.launch { container.library.removeProfile(id) }
    }
}

@Composable
fun ProfilesScreen(onSelected: () -> Unit) {
    val vm: ProfilesViewModel = ntvViewModel { ProfilesViewModel(it) }
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(NtvBackground), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text("Quem está assistindo?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = NtvText)
            Spacer(Modifier.height(8.dp))
            Text("Cada perfil tem seus próprios favoritos, Continuar assistindo e histórico.", color = NtvTextDim, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(36.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 140.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.width(720.dp),
            ) {
                items(profiles, key = { it.id }) { profile ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .tvFocus(RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { vm.select(profile, onSelected) }
                            .padding(12.dp),
                    ) {
                        AvatarCircle(profile.name, ProfileColors[profile.colorIndex % ProfileColors.size], 96)
                        Spacer(Modifier.height(10.dp))
                        Text(profile.name, color = NtvText, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        if (profile.kids) {
                            Text("Kids", color = NtvTextDim, style = MaterialTheme.typography.labelSmall)
                        }
                        if (profiles.size > 1 && profile.id != "main") {
                            IconButton(onClick = { vm.remove(profile.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Filled.Delete, "Excluir perfil", tint = NtvTextDim, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .tvFocus(RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showAdd = true }
                            .padding(12.dp),
                    ) {
                        Box(
                            Modifier.size(96.dp).clip(CircleShape).background(NtvSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Add, "Adicionar perfil", tint = NtvTextDim, modifier = Modifier.size(40.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Adicionar", color = NtvTextDim)
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var kids by remember { mutableStateOf(false) }
        Dialog(onDismissRequest = { showAdd = false }) {
            Column(
                Modifier.clip(RoundedCornerShape(20.dp)).background(NtvSurface).padding(24.dp).width(340.dp),
            ) {
                Text("Novo perfil", style = MaterialTheme.typography.titleMedium, color = NtvText, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = kids, onCheckedChange = { kids = it })
                    Text("Perfil Kids (só conteúdo infantil)", color = NtvText)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxSize()) {
                    TextButton(onClick = { showAdd = false }) { Text("Cancelar", color = NtvTextDim) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { vm.add(name, kids); showAdd = false },
                        colors = ButtonDefaults.buttonColors(containerColor = NtvAccent),
                    ) { Text("Criar") }
                }
            }
        }
    }
}