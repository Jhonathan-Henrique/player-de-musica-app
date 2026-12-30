package com.jplayer.musica

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Apaga o arquivo do celular, sempre com confirmação.
 * No Android 11 ou mais novo, quem pergunta é o próprio sistema. Antes disso, o app pergunta.
 */
@Composable
fun lembrarApagador(vm: JPlayerViewModel): (Musica) -> Unit {
    val contexto = LocalContext.current
    val resolver = contexto.contentResolver
    val escopo = rememberCoroutineScope()
    var confirmar by remember { mutableStateOf<Musica?>(null) }
    // Salvo porque o app pode ser recriado enquanto a janela do sistema está aberta.
    var esperando by rememberSaveable { mutableStateOf<Long?>(null) }

    fun apagarArquivo(id: Long, aoPrecisarDeAcesso: (IntentSender) -> Unit) {
        escopo.launch {
            val resultado = withContext(Dispatchers.IO) { runCatching { resolver.delete(uriDaMusica(id), null, null) } }
            val erro = resultado.exceptionOrNull()
            when {
                resultado.getOrDefault(0) > 0 -> vm.musicaApagada(id)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && erro is RecoverableSecurityException ->
                    aoPrecisarDeAcesso(erro.userAction.actionIntent.intentSender)
                else -> vm.avisar("Não consegui apagar esta música")
            }
        }
    }

    val pedirAoSistema = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val id = esperando
        esperando = null
        if (id != null && r.resultCode == Activity.RESULT_OK) {
            // No Android 11+ o sistema já apagou. No 10, ele só liberou o acesso.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) vm.musicaApagada(id)
            else apagarArquivo(id) { vm.avisar("Não consegui apagar esta música") }
        }
    }
    fun abrirPedido(id: Long, pedido: IntentSender) {
        esperando = id
        pedirAoSistema.launch(IntentSenderRequest.Builder(pedido).build())
    }

    val pedirEscrita = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sim ->
        val id = esperando
        esperando = null
        if (id != null) {
            if (sim) apagarArquivo(id) { abrirPedido(id, it) } else vm.avisar("Sem permissão para apagar arquivos")
        }
    }

    confirmar?.let { m ->
        AlertDialog(
            onDismissRequest = { confirmar = null },
            containerColor = Cores.Base,
            title = { Text("Apagar música?") },
            text = { Text("“${m.titulo}” será apagada do celular. Não dá para desfazer.", color = Cores.Suave) },
            confirmButton = {
                TextButton(onClick = {
                    confirmar = null
                    val escrita = Manifest.permission.WRITE_EXTERNAL_STORAGE
                    val precisaPedir = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                        ContextCompat.checkSelfPermission(contexto, escrita) != PackageManager.PERMISSION_GRANTED
                    if (precisaPedir) {
                        esperando = m.id
                        pedirEscrita.launch(escrita)
                    } else {
                        apagarArquivo(m.id) { abrirPedido(m.id, it) }
                    }
                }) { Text("Apagar", color = Cores.CarmimClaro) }
            },
            dismissButton = {
                TextButton(onClick = { confirmar = null }) { Text("Cancelar", color = Cores.Texto) }
            },
        )
    }

    return { m ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            abrirPedido(m.id, MediaStore.createDeleteRequest(resolver, listOf(m.uri)).intentSender)
        } else {
            confirmar = m
        }
    }
}
