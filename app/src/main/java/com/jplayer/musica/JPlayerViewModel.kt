package com.jplayer.musica

import android.app.Application
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class JPlayerViewModel(private val app: Application) : AndroidViewModel(app) {
    val dados = (app as JPlayerApp).dados

    /** Nulo enquanto a primeira leitura não termina. */
    var musicas by mutableStateOf<List<Musica>?>(null)
        private set
    var atual by mutableStateOf<Musica?>(null)
        private set
    var tocando by mutableStateOf(false)
        private set
    var posicao by mutableLongStateOf(0L)
        private set
    var duracao by mutableLongStateOf(0L)
        private set

    private var futuro: ListenableFuture<MediaController>? = null
    private var controle: MediaController? = null

    fun carregar() {
        viewModelScope.launch {
            musicas = withContext(Dispatchers.IO) { runCatching { lerMusicas(app) }.getOrDefault(emptyList()) }
            sincronizar()
        }
    }

    fun conectar() {
        if (futuro != null) return
        val token = SessionToken(app, ComponentName(app, ServicoDeMusica::class.java))
        val novo = MediaController.Builder(app, token).setListener(Queda()).buildAsync()
        futuro = novo
        novo.addListener({
            if (futuro !== novo) return@addListener
            val c = runCatching { novo.get() }.getOrNull()
            if (c == null) {
                futuro = null
            } else {
                controle = c
                c.addListener(Ouvinte())
                sincronizar()
            }
        }, ContextCompat.getMainExecutor(app))
    }

    fun tocar(lista: List<Musica>, musica: Musica) {
        val c = controle ?: return avisar("O player ainda está abrindo. Tente de novo.")
        if (c.currentMediaItem?.mediaId != musica.id.toString()) {
            c.setMediaItems(lista.map(::item), lista.indexOf(musica).coerceAtLeast(0), 0L)
        }
        retomar(c)
    }

    fun alternar() {
        val c = controle ?: return
        when {
            c.mediaItemCount == 0 -> musicas?.firstOrNull()?.let { tocar(musicas.orEmpty(), it) }
            tocando -> c.pause()
            else -> retomar(c)
        }
    }

    fun proxima() {
        val c = controle ?: return
        if (c.hasNextMediaItem()) c.seekToNextMediaItem() else if (c.mediaItemCount > 0) c.seekToDefaultPosition(0)
    }

    fun anterior() {
        controle?.seekToPrevious()
    }

    fun irPara(ms: Long) {
        posicao = ms
        controle?.seekTo(ms)
    }

    fun atualizarPosicao() {
        val c = controle ?: return
        posicao = c.currentPosition.coerceAtLeast(0)
        duracao = c.duration.takeIf { it > 0 } ?: atual?.duracao ?: 0L
    }

    private fun retomar(c: MediaController) {
        if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition()
        c.prepare()
        c.play()
    }

    private fun item(m: Musica) = MediaItem.Builder()
        .setMediaId(m.id.toString())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(m.titulo)
                .setArtist(m.artista)
                .setAlbumTitle(m.album)
                .setArtworkUri(uriDaCapa(m.albumId))
                .build()
        )
        .build()

    private fun sincronizar() {
        val c = controle ?: return
        val id = c.currentMediaItem?.mediaId?.toLongOrNull()
        atual = musicas?.firstOrNull { it.id == id }
        tocando = c.playWhenReady && (c.playbackState == Player.STATE_READY || c.playbackState == Player.STATE_BUFFERING)
        atualizarPosicao()
    }

    /** Tira da lista, da fila e do histórico uma música cujo arquivo já foi apagado. */
    fun musicaApagada(id: Long) {
        musicas = musicas?.filter { it.id != id }
        dados.esquecer(id)
        controle?.let { c ->
            for (i in c.mediaItemCount - 1 downTo 0) {
                if (c.getMediaItemAt(i).mediaId == id.toString()) c.removeMediaItem(i)
            }
        }
        sincronizar()
        avisar("Música apagada")
    }

    fun avisar(texto: String) =Toast.makeText(app, texto, Toast.LENGTH_SHORT).show()

    override fun onCleared() {
        futuro?.let(MediaController::releaseFuture)
    }

    private inner class Ouvinte : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sincronizar()
        override fun onPlayerError(error: PlaybackException) = avisar("Não consegui tocar esta música")
    }

    private inner class Queda : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            controle = null
            futuro = null
            tocando = false
        }
    }
}
