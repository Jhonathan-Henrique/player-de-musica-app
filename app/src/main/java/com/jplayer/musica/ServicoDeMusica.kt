package com.jplayer.musica

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Mantém a música tocando com a tela apagada e mostra os controles na notificação. */
@OptIn(UnstableApi::class)
class ServicoDeMusica : MediaSessionService() {
    private var sessao: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audio, true) // pausa em ligações
            .setHandleAudioBecomingNoisy(true) // pausa ao tirar o fone
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(Contador(player))

        val abrirApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        sessao = MediaSession.Builder(this, player)
            .setSessionActivity(abrirApp)
            .setCallback(MontarItens)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = sessao

    override fun onDestroy() {
        sessao?.run {
            player.release()
            release()
        }
        sessao = null
        super.onDestroy()
    }

    /** Conta cada música uma vez, quando ela começa a tocar de fato. */
    private inner class Contador(private val player: Player) : Player.Listener {
        private var contada = false

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            contada = false
            contar()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) = contar()

        private fun contar() {
            if (contada || !player.isPlaying) return
            val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
            contada = true
            (application as JPlayerApp).dados.registrarUso(id)
        }
    }

    /** O endereço do arquivo não viaja da tela até o serviço: é remontado aqui pelo número da música. */
    private object MontarItens : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val prontos = mediaItems.mapNotNull { item ->
                item.mediaId.toLongOrNull()?.let { item.buildUpon().setUri(uriDaMusica(it)).build() }
            }
            return Futures.immediateFuture(prontos.toMutableList())
        }
    }
}
