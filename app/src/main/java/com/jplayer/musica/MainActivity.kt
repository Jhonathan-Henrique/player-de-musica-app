package com.jplayer.musica

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barras = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barras, barras)
        setContent { TemaJPlayer { App() } }
    }
}

private val PERMISSAO =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
private fun App(vm: JPlayerViewModel = viewModel()) {
    val contexto = LocalContext.current
    val atividade = LocalActivity.current
    val ciclo = LocalLifecycleOwner.current
    fun temPermissao() = ContextCompat.checkSelfPermission(contexto, PERMISSAO) == PackageManager.PERMISSION_GRANTED

    var liberado by remember { mutableStateOf(temPermissao()) }
    var negou by rememberSaveable { mutableStateOf(false) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        liberado = it
        negou = !it
    }

    // Enquanto o app está na tela: relê as músicas ao voltar e acompanha o tempo.
    LaunchedEffect(ciclo, liberado) {
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            liberado = temPermissao()
            if (liberado) {
                vm.conectar()
                vm.carregar()
                while (true) {
                    vm.atualizarPosicao()
                    delay(400)
                }
            }
        }
    }

    var playerAberto by rememberSaveable { mutableStateOf(false) }
    var colecao by rememberSaveable { mutableStateOf<Colecao?>(null) }
    var busca by rememberSaveable { mutableStateOf<String?>(null) }
    val lista = rememberLazyListState()

    BackHandler(enabled = playerAberto || busca != null || colecao != null) {
        when {
            playerAberto -> playerAberto = false
            busca != null -> busca = null
            else -> colecao = null
        }
    }
    LaunchedEffect(colecao) { lista.scrollToItem(0) }

    Box(Modifier.fillMaxSize().background(Cores.Base).safeDrawingPadding()) {
        if (!liberado) {
            TelaPermissao(bloqueada = negou) {
                // Depois de duas recusas o Android não mostra mais o pedido: só pelas configurações.
                if (negou && atividade?.shouldShowRequestPermissionRationale(PERMISSAO) == false) {
                    contexto.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))
                    )
                } else {
                    pedir.launch(PERMISSAO)
                }
            }
            return@Box
        }
        AnimatedContent(
            targetState = playerAberto,
            transitionSpec = {
                if (targetState) slideInVertically { it } togetherWith fadeOut()
                else fadeIn() togetherWith slideOutVertically { it }
            },
            label = "tela",
        ) { aberto ->
            if (aberto) {
                TelaTocando(vm, aoVoltar = { playerAberto = false })
            } else {
                TelaPlaylists(
                    vm = vm,
                    lista = lista,
                    colecao = colecao,
                    busca = busca,
                    aoMudarColecao = { colecao = it; busca = null },
                    aoBuscar = { busca = it },
                    aoAbrirPlayer = { playerAberto = true },
                )
            }
        }
    }
}
