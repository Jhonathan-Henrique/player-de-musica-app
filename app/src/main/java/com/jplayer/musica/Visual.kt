package com.jplayer.musica

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Path as CaminhoAndroid
import androidx.compose.ui.geometry.Size as Medida

object Cores {
    val Base = Color(0xFF26282B)
    val Luz = Color(0xFF383B40)
    val Sombra = Color(0xFF131416)
    val Fundo = Color(0xFF1A1B1E)
    val Carmim = Color(0xFFE4022F)
    val CarmimClaro = Color(0xFFFF5A78)
    val Texto = Color(0xFFF2F2F3)
    val Suave = Color(0xFFA0A3A9)
    val Apagado = Color(0xFF45484E)
}

@Composable
fun TemaJPlayer(conteudo: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Cores.Carmim, onPrimary = Color.White,
        background = Cores.Base, onBackground = Cores.Texto,
        surface = Cores.Base, onSurface = Cores.Texto,
    ),
    content = conteudo,
)

/** Relevo da referência: luz em cima à esquerda, sombra embaixo à direita. Afundado, a sombra vai para dentro. */
fun Modifier.relevo(raio: Dp, altura: Dp = 5.dp, afundado: Boolean = false, cor: Color = Cores.Base): Modifier =
    drawWithCache {
        val r = raio.toPx().coerceAtMost(size.minDimension / 2)
        val d = altura.toPx()
        fun tinta(sombra: Color, passo: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cor.toArgb()
            setShadowLayer(d * 1.8f, passo, passo, sombra.toArgb())
        }
        val escura = tinta(Cores.Sombra, d)
        val clara = tinta(Cores.Luz, -d * .7f)
        val plana = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor.toArgb() }
        val borda = d * 3
        val recorte = CaminhoAndroid().apply {
            addRoundRect(0f, 0f, size.width, size.height, r, r, CaminhoAndroid.Direction.CW)
        }
        if (afundado) {
            // Um anel do lado de fora projeta a sombra para dentro do recorte.
            for (p in listOf(escura, clara)) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = borda
            }
        }
        onDrawBehind {
            drawIntoCanvas {
                val tela = it.nativeCanvas
                if (afundado) {
                    val m = borda / 2
                    tela.drawPath(recorte, plana)
                    tela.save()
                    tela.clipPath(recorte)
                    tela.drawRoundRect(-m, -m, size.width + m, size.height + m, r + m, r + m, escura)
                    tela.drawRoundRect(-m, -m, size.width + m, size.height + m, r + m, r + m, clara)
                    tela.restore()
                } else {
                    tela.drawRoundRect(0f, 0f, size.width, size.height, r, r, escura)
                    tela.drawRoundRect(0f, 0f, size.width, size.height, r, r, clara)
                }
            }
        }
    }

/** Botão ou cartão em relevo, que afunda ao toque. */
@Composable
fun Tecla(
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
    raio: Dp = 13.dp,
    altura: Dp = 4.dp,
    cor: Color = Cores.Base,
    alinhamento: Alignment = Alignment.Center,
    conteudo: @Composable BoxScope.() -> Unit,
) {
    val toque = remember { MutableInteractionSource() }
    val apertado by toque.collectIsPressedAsState()
    Box(
        modifier = modifier
            .relevo(raio, altura, apertado, cor)
            .clip(RoundedCornerShape(raio))
            .clickable(
                interactionSource = toque,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = aoTocar,
            ),
        contentAlignment = alinhamento,
        content = conteudo,
    )
}

/* ---------- Capas ---------- */

private object CacheDeCapas : LruCache<String, ImageBitmap>(24 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024 + 1
}

private fun lerCapa(contexto: Context, musica: Musica, lado: Int): ImageBitmap? = try {
    val resolver = contexto.contentResolver
    val imagem: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        resolver.loadThumbnail(musica.uri, Size(lado, lado), null)
    } else {
        resolver.openInputStream(uriDaCapa(musica.albumId))?.use { BitmapFactory.decodeStream(it) }
    }
    imagem?.asImageBitmap()
} catch (_: Exception) {
    null // Sem capa no arquivo: a tela desenha uma.
}

@Composable
fun Capa(musica: Musica?, lado: Int, modifier: Modifier = Modifier, comTitulo: Boolean = false) {
    val contexto = LocalContext.current.applicationContext
    val chave = "${musica?.id}-$lado"
    val imagem by produceState<ImageBitmap?>(CacheDeCapas.get(chave), chave) {
        value = CacheDeCapas.get(chave)
        if (value == null && musica != null) {
            value = withContext(Dispatchers.IO) { lerCapa(contexto, musica, lado) }?.also { CacheDeCapas.put(chave, it) }
        }
    }
    val pronta = imagem
    if (pronta != null) {
        Image(pronta, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        CapaDesenhada(musica, modifier, comTitulo)
    }
}

/** Capa vermelha e roxa, sempre igual para a mesma música. */
@Composable
private fun CapaDesenhada(musica: Musica?, modifier: Modifier, comTitulo: Boolean) {
    val alturas = remember(musica?.id) {
        val sorte = Random(musica?.id ?: 7L)
        List(16) { .12f + sorte.nextFloat() * .45f }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Cores.Carmim, Color(0xFF4A0F5C))))
            drawCircle(Color.White.copy(alpha = .1f), radius = size.minDimension * .24f, center = Offset(size.width / 2, size.height * .4f))
            val vao = size.width / alturas.size
            alturas.forEachIndexed { i, a ->
                drawRoundRect(
                    color = Color(0xFF1D0A2E).copy(alpha = .62f),
                    topLeft = Offset(i * vao + vao * .15f, size.height * (1 - a)),
                    size = Medida(vao * .7f, size.height * (a + .1f)),
                    cornerRadius = CornerRadius(vao * .25f),
                )
            }
        }
        if (comTitulo && musica != null) {
            Text(
                musica.titulo.uppercase(),
                color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/* ---------- Ícones ---------- */

object Icones {
    val Coracao = icone("M12,21C5,15.5 2,12.3 2,8.5C2,5.4 4.4,3 7.5,3C9.3,3 11,3.9 12,5.3C13,3.9 14.7,3 16.5,3C19.6,3 22,5.4 22,8.5C22,12.3 19,15.5 12,21Z")
    val Busca = icone("M10,3A7,7 0 1,0 14.3,15.5L19.4,20.6L20.8,19.2L15.7,14.1A7,7 0 0,0 10,3ZM10,5A5,5 0 1,1 10,15A5,5 0 0,1 10,5Z")
    val Voltar = icone("M11,5L4,12L11,19L12.4,17.6L7.8,13H20V11H7.8L12.4,6.4Z")
    val Tocar = icone("M7,4L21,12L7,20Z")
    val Pausar = icone("M6,4H10V20H6ZM14,4H18V20H14Z")
    val Proxima = icone("M3,5L12,12L3,19ZM12,5L21,12L12,19Z")
    val Anterior = icone("M21,5L12,12L21,19ZM12,5L3,12L12,19Z")
    val Nota = icone("M9,4L20,2V15.5A3,3 0 1,1 18,12.7V6.4L11,7.7V18.5A3,3 0 1,1 9,15.7Z")
    val Disco = icone("M12,2A10,10 0 1,0 12,22A10,10 0 0,0 12,2ZM12,4A8,8 0 1,1 12,20A8,8 0 0,1 12,4ZM12,8A4,4 0 1,0 12,16A4,4 0 0,0 12,8ZM12,11A1,1 0 1,1 12,13A1,1 0 0,1 12,11Z")
    val Relogio = icone("M12,2A10,10 0 1,0 12,22A10,10 0 0,0 12,2ZM12,4A8,8 0 1,1 12,20A8,8 0 0,1 12,4ZM11,7V13L16,16L17,14.3L13,12V7Z")

    val Lixeira = icone("M9,3H15V5H20V7H4V5H9ZM6,8H18L17,21H7ZM9,10V19H11V10ZM13,10V19H15V10Z")

    private fun icone(caminho: String): ImageVector =
        ImageVector.Builder(name = "icone", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(addPathNodes(caminho), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.White))
            .build()
}
