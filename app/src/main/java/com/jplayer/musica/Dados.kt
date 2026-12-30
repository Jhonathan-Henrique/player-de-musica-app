package com.jplayer.musica

import android.app.Application
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.edit
import java.text.Normalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class JPlayerApp : Application() {
    val dados by lazy { Dados(this) }
}

data class Musica(
    val id: Long,
    val titulo: String,
    val artista: String,
    val album: String,
    val albumId: Long,
    val duracao: Long,
) {
    val uri: Uri get() = uriDaMusica(id)
    val subtitulo: String get() = if (album.isBlank()) artista else "$artista - $album"
}

fun uriDaMusica(id: Long): Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

fun uriDaCapa(albumId: Long): Uri =
    ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)

/** Lê as músicas que já estão no aparelho. Chamar fora da thread principal, com a permissão concedida. */
fun lerMusicas(contexto: Context): List<Musica> {
    val colunas = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION,
    )
    val musicas = mutableListOf<Musica>()
    contexto.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        colunas,
        "${MediaStore.Audio.Media.IS_MUSIC} != 0",
        null,
        "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
    )?.use { c ->
        fun conhecido(coluna: Int) = c.getString(coluna)?.takeIf { it.isNotBlank() && it != MediaStore.UNKNOWN_STRING }
        while (c.moveToNext()) {
            musicas += Musica(
                id = c.getLong(0),
                titulo = conhecido(1) ?: "Sem título",
                artista = conhecido(2) ?: "Artista desconhecido",
                album = conhecido(3).orEmpty(),
                albumId = c.getLong(4),
                duracao = c.getLong(5),
            )
        }
    }
    return musicas
}

data class Uso(val vezes: Int, val ultima: Long)

/** Favoritas e histórico, guardados só neste aparelho. */
class Dados(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("jplayer", Context.MODE_PRIVATE)

    private val _favoritas = MutableStateFlow(
        prefs.getStringSet(FAVORITAS, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    )
    val favoritas: StateFlow<Set<Long>> = _favoritas.asStateFlow()

    // Cada item do histórico é "id:vezes:última".
    private val _usos = MutableStateFlow(
        prefs.getStringSet(USOS, emptySet()).orEmpty().mapNotNull { item ->
            val p = item.split(":").mapNotNull { it.toLongOrNull() }
            if (p.size == 3) p[0] to Uso(p[1].toInt(), p[2]) else null
        }.toMap()
    )
    val usos: StateFlow<Map<Long, Uso>> = _usos.asStateFlow()

    fun alternarFavorita(id: Long) {
        _favoritas.value = _favoritas.value.let { if (id in it) it - id else it + id }
        salvar()
    }

    fun registrarUso(id: Long) {
        val vezes = (_usos.value[id]?.vezes ?: 0) + 1
        _usos.value = _usos.value + (id to Uso(vezes, System.currentTimeMillis()))
        salvar()
    }

    fun esquecer(id: Long) {
        _favoritas.value = _favoritas.value - id
        _usos.value = _usos.value - id
        salvar()
    }

    private fun salvar() = prefs.edit {
        putStringSet(FAVORITAS, _favoritas.value.map { it.toString() }.toSet())
        putStringSet(USOS, _usos.value.map { (k, u) -> "$k:${u.vezes}:${u.ultima}" }.toSet())
    }

    private companion object {
        const val FAVORITAS = "favoritas"
        const val USOS = "usos"
    }
}

enum class Colecao(val nome: String, val vazioTitulo: String, val vazioTexto: String) {
    FAVORITAS("Favoritas", "Nenhuma favorita ainda", "Toque no coração enquanto ouve uma música."),
    TOP("Top 20", "Seu Top 20 está vazio", "Ele se monta sozinho conforme você ouve."),
    RECENTES("De novo", "Nada ouvido ainda", "As últimas músicas que você ouviu aparecem aqui."),
}

private val ACENTOS = Regex("\\p{M}+")
private fun String.simples() = Normalizer.normalize(this, Normalizer.Form.NFD).replace(ACENTOS, "").lowercase()

fun filtrar(
    musicas: List<Musica>,
    colecao: Colecao?,
    busca: String,
    favoritas: Set<Long>,
    usos: Map<Long, Uso>,
): List<Musica> {
    val base = when (colecao) {
        null -> musicas
        Colecao.FAVORITAS -> musicas.filter { it.id in favoritas }
        Colecao.TOP -> musicas.filter { it.id in usos }.sortedByDescending { usos.getValue(it.id).vezes }.take(20)
        Colecao.RECENTES -> musicas.filter { it.id in usos }.sortedByDescending { usos.getValue(it.id).ultima }.take(20)
    }
    val termo = busca.trim().simples()
    return if (termo.isEmpty()) base else base.filter { "${it.titulo} ${it.artista} ${it.album}".simples().contains(termo) }
}

fun formatarTempo(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    return "${(s / 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}"
}
