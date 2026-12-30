package com.jplayer.musica

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/* ---------- Playlists ---------- */

@Composable
fun TelaPlaylists(
    vm: JPlayerViewModel,
    lista: LazyListState,
    colecao: Colecao?,
    busca: String?,
    aoMudarColecao: (Colecao?) -> Unit,
    aoBuscar: (String?) -> Unit,
    aoAbrirPlayer: () -> Unit,
) {
    val favoritas by vm.dados.favoritas.collectAsStateWithLifecycle()
    val usos by vm.dados.usos.collectAsStateWithLifecycle()
    val todas = vm.musicas
    val visiveis = remember(todas, colecao, busca, favoritas, usos) {
        filtrar(todas.orEmpty(), colecao, busca.orEmpty(), favoritas, usos)
    }
    val inicio = colecao == null && busca.isNullOrBlank()
    val apagar = lembrarApagador(vm)

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            state = lista,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 24.dp),
        ) {
            item(key = "topo") {
                Topo(colecao, busca, aoMudarColecao, aoBuscar)
            }
            if (inicio) {
                item(key = "colecoes") {
                    Colecoes(todas.orEmpty().count { it.id in favoritas }) { aoMudarColecao(it) }
                }
                item(key = "titulo-lista") { Secao("Suas músicas", Modifier.padding(top = 32.dp, bottom = 10.dp)) }
            }
            items(visiveis, key = { it.id }) { m ->
                Faixa(m, atual = m.id == vm.atual?.id, aoApagar = { apagar(m) }) {
                    vm.tocar(visiveis, m)
                    aoAbrirPlayer()
                }
            }
            if (visiveis.isEmpty() && todas != null) {
                item(key = "vazio") {
                    when {
                        !busca.isNullOrBlank() -> Vazio("Nada encontrado", "Nenhuma música com “$busca”.")
                        colecao != null -> Vazio(colecao.vazioTitulo, colecao.vazioTexto)
                        else -> Vazio("Nenhuma música no aparelho", "Copie arquivos de música para o celular e volte aqui.")
                    }
                }
            }
        }
        vm.atual?.let { MiniPlayer(it, vm.tocando, vm::alternar, aoAbrirPlayer) }
    }
}

@Composable
private fun Topo(colecao: Colecao?, busca: String?, aoMudarColecao: (Colecao?) -> Unit, aoBuscar: (String?) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (colecao != null) {
                TeclaIcone(Icones.Voltar, "Voltar às playlists") { aoMudarColecao(null) }
            } else {
                Spacer(Modifier.size(48.dp))
            }
            TeclaIcone(Icones.Busca, if (busca == null) "Buscar" else "Fechar busca", cor = if (busca == null) Cores.Suave else Cores.CarmimClaro) {
                aoBuscar(if (busca == null) "" else null)
            }
        }
        Text(
            colecao?.nome ?: "Playlists",
            Modifier.padding(top = 10.dp, bottom = 18.dp).semantics { heading() },
            color = Cores.Texto, fontSize = 30.sp, fontWeight = FontWeight.Light,
        )
        if (busca != null) CampoDeBusca(busca, aoBuscar)
    }
}

@Composable
private fun CampoDeBusca(texto: String, aoMudar: (String) -> Unit) {
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { foco.requestFocus() }
    BasicTextField(
        value = texto,
        onValueChange = aoMudar,
        singleLine = true,
        textStyle = TextStyle(color = Cores.Texto, fontSize = 16.sp),
        cursorBrush = SolidColor(Cores.Carmim),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp)
            .focusRequester(foco)
            .semantics { contentDescription = "Buscar música, artista ou álbum" },
        decorationBox = { campo ->
            Box(
                Modifier.fillMaxWidth().relevo(14.dp, 3.dp, afundado = true).padding(horizontal = 18.dp, vertical = 15.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (texto.isEmpty()) Rotulo("Música, artista ou álbum", 16.sp, Cores.Suave)
                campo()
            }
        },
    )
}

@Composable
private fun Colecoes(quantasFavoritas: Int, aoAbrir: (Colecao) -> Unit) {
    Column {
        Tecla({ aoAbrir(Colecao.FAVORITAS) }, Modifier.fillMaxWidth().height(150.dp), raio = 18.dp, altura = 5.dp) {
            Icon(Icones.Nota, null, Modifier.align(Alignment.TopEnd).padding(16.dp).size(78.dp), tint = Cores.Apagado)
            Selo(Icones.Coracao, Modifier.align(Alignment.TopStart).padding(16.dp))
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Rotulo("Favoritas", 17.sp)
                    Rotulo("As que você marcou", 13.sp, Cores.Suave)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Rotulo("$quantasFavoritas", 17.sp)
                    Rotulo(if (quantasFavoritas == 1) "música" else "músicas", 13.sp, Cores.Suave)
                }
            }
        }
        Secao("Recomendadas", Modifier.padding(top = 32.dp, bottom = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            CartaoPequeno(Icones.Disco, "Top 20", "Mais tocadas", Modifier.weight(1f)) { aoAbrir(Colecao.TOP) }
            CartaoPequeno(Icones.Relogio, "De novo", "Ouvidas há pouco", Modifier.weight(1f)) { aoAbrir(Colecao.RECENTES) }
        }
    }
}

@Composable
private fun CartaoPequeno(icone: ImageVector, titulo: String, texto: String, modifier: Modifier, aoTocar: () -> Unit) {
    Tecla(aoTocar, modifier.height(150.dp), raio = 18.dp, altura = 5.dp) {
        Selo(icone, Modifier.align(Alignment.TopStart).padding(16.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Rotulo(titulo, 15.sp)
            Rotulo(texto, 13.sp, Cores.Suave)
        }
    }
}

@Composable
private fun Selo(icone: ImageVector, modifier: Modifier) {
    Box(modifier.size(44.dp).relevo(12.dp, 3.dp), contentAlignment = Alignment.Center) {
        Icon(icone, null, Modifier.size(22.dp), tint = Cores.Carmim)
    }
}

/** Um toque toca a música. Segurar mostra a opção de apagar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Faixa(m: Musica, atual: Boolean, aoApagar: () -> Unit, aoTocar: () -> Unit) {
    var menuAberto by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    onClick = aoTocar,
                    onLongClickLabel = "Opções da música",
                    onLongClick = { menuAberto = true },
                )
                .semantics { if (atual) stateDescription = "Selecionada" }
                .padding(vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Capa(m, 160, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f)) {
                Rotulo(m.titulo, 16.sp, if (atual) Cores.CarmimClaro else Cores.Texto)
                Rotulo(m.artista, 13.sp, Cores.Suave)
            }
            Rotulo(formatarTempo(m.duracao), 13.sp, Cores.Suave)
        }
        DropdownMenu(
            expanded = menuAberto,
            onDismissRequest = { menuAberto = false },
            shape = RoundedCornerShape(14.dp),
            containerColor = Cores.Luz,
        ) {
            DropdownMenuItem(
                text = { Rotulo("Apagar do celular", 16.sp) },
                leadingIcon = { Icon(Icones.Lixeira, null, Modifier.size(22.dp), tint = Cores.CarmimClaro) },
                onClick = {
                    menuAberto = false
                    aoApagar()
                },
            )
        }
    }
}

@Composable
private fun MiniPlayer(m: Musica, tocando: Boolean, aoAlternar: () -> Unit, aoAbrir: () -> Unit) {
    Tecla(
        aoAbrir,
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        raio = 16.dp, altura = 5.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(9.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Capa(m, 160, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f)) {
                Rotulo(m.titulo, 15.sp)
                Rotulo(m.subtitulo, 13.sp, Cores.Suave)
            }
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(Cores.Carmim).clickable(onClick = aoAlternar),
                contentAlignment = Alignment.Center,
            ) { IconeTocar(tocando, 18.dp) }
        }
    }
}

@Composable
private fun Vazio(titulo: String, texto: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp).relevo(18.dp, 3.dp, afundado = true).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(titulo, color = Cores.Texto, fontSize = 18.sp)
        Text(texto, color = Cores.Suave, fontSize = 15.sp)
    }
}

/* ---------- Tocando agora ---------- */

@Composable
fun TelaTocando(vm: JPlayerViewModel, aoVoltar: () -> Unit) {
    val m = vm.atual
    val favoritas by vm.dados.favoritas.collectAsStateWithLifecycle()
    val favorita = m != null && m.id in favoritas

    BoxWithConstraints(Modifier.fillMaxSize().background(Cores.Base)) {
        val alturaTotal = maxHeight
        val capa = min(maxWidth * .8f, alturaTotal * .44f)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = alturaTotal)
                .padding(horizontal = 26.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TeclaIcone(Icones.Voltar, "Voltar", aoTocar = aoVoltar)
                Rotulo("Tocando agora", 16.sp)
                TeclaIcone(
                    Icones.Coracao,
                    if (favorita) "Tirar das favoritas" else "Marcar como favorita",
                    cor = if (favorita) Cores.Carmim else Cores.Suave,
                ) { m?.let { vm.dados.alternarFavorita(it.id) } }
            }
            Box(Modifier.padding(vertical = 18.dp).size(capa).relevo(24.dp, 7.dp).padding(9.dp)) {
                Capa(m, 800, Modifier.fillMaxSize().clip(RoundedCornerShape(17.dp)), comTitulo = true)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Rotulo(m?.titulo ?: "Nada tocando", 21.sp)
                Rotulo(m?.subtitulo ?: "Escolha uma música", 15.sp, Cores.Suave)
            }
            Progresso(vm.posicao, vm.duracao, ativo = m != null, aoMudar = vm::irPara)
            Row(
                Modifier.padding(top = 10.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(30.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tecla(vm::anterior, Modifier.size(62.dp), raio = 31.dp, altura = 5.dp) {
                    Icon(Icones.Anterior, "Anterior", Modifier.size(24.dp), tint = Cores.Texto)
                }
                Tecla(vm::alternar, Modifier.size(80.dp), raio = 40.dp, altura = 6.dp, cor = Cores.Carmim) {
                    IconeTocar(vm.tocando, 32.dp)
                }
                Tecla(vm::proxima, Modifier.size(62.dp), raio = 31.dp, altura = 5.dp) {
                    Icon(Icones.Proxima, "Próxima", Modifier.size(24.dp), tint = Cores.Texto)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Progresso(posicao: Long, duracao: Long, ativo: Boolean, aoMudar: (Long) -> Unit) {
    var arrastando by remember { mutableStateOf<Float?>(null) }
    val fracao = arrastando ?: if (duracao > 0) (posicao.toFloat() / duracao).coerceIn(0f, 1f) else 0f
    val mostrado = (fracao * duracao).toLong()
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Rotulo(formatarTempo(mostrado), 13.sp, Cores.Suave)
            Rotulo(formatarTempo(duracao), 13.sp, Cores.Suave)
        }
        Slider(
            value = fracao,
            onValueChange = { arrastando = it },
            onValueChangeFinished = {
                arrastando?.let { aoMudar((it * duracao).toLong()) }
                arrastando = null
            },
            enabled = ativo && duracao > 0,
            modifier = Modifier.semantics {
                contentDescription = "Posição da música"
                stateDescription = "${formatarTempo(mostrado)} de ${formatarTempo(duracao)}"
            },
            thumb = {
                Box(Modifier.size(18.dp).background(Cores.Carmim, CircleShape).padding(2.dp).background(Cores.Base, CircleShape).padding(3.dp).background(Cores.Carmim, CircleShape))
            },
            track = {
                Box(Modifier.fillMaxWidth().height(7.dp).relevo(4.dp, 1.dp, cor = Cores.Fundo)) {
                    Box(Modifier.fillMaxWidth(fracao).height(7.dp).background(Cores.Carmim, CircleShape))
                }
            },
        )
    }
}

/* ---------- Permissão ---------- */

@Composable
fun TelaPermissao(bloqueada: Boolean, aoPermitir: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(90.dp))
        Box(Modifier.size(120.dp).relevo(28.dp, 7.dp), contentAlignment = Alignment.Center) {
            Icon(Icones.Nota, null, Modifier.size(58.dp), tint = Cores.Carmim)
        }
        Text(
            "Suas músicas, aqui",
            Modifier.padding(top = 36.dp, bottom = 10.dp),
            color = Cores.Texto, fontSize = 26.sp, fontWeight = FontWeight.Light, textAlign = TextAlign.Center,
        )
        Text(
            if (bloqueada) "Sem a permissão, o JPlayer não encontra suas músicas."
            else "O JPlayer precisa ver os áudios do aparelho para tocar. Nada é enviado para a internet.",
            Modifier.padding(bottom = 32.dp),
            color = Cores.Suave, fontSize = 16.sp, textAlign = TextAlign.Center,
        )
        Tecla(aoPermitir, Modifier.fillMaxWidth().height(54.dp), raio = 15.dp, cor = Cores.Carmim) {
            Rotulo("Permitir acesso às músicas", 16.sp, Color.White)
        }
    }
}

/* ---------- Peças ---------- */

@Composable
private fun TeclaIcone(icone: ImageVector, descricao: String, cor: Color = Cores.Suave, aoTocar: () -> Unit) {
    Tecla(aoTocar, Modifier.size(48.dp)) { Icon(icone, descricao, Modifier.size(22.dp), tint = cor) }
}

@Composable
private fun IconeTocar(tocando: Boolean, lado: Dp) {
    Icon(if (tocando) Icones.Pausar else Icones.Tocar, if (tocando) "Pausar" else "Tocar", Modifier.size(lado), tint = Color.White)
}

@Composable
private fun Secao(texto: String, modifier: Modifier) {
    Text(texto, modifier.semantics { heading() }, color = Cores.Texto, fontSize = 19.sp)
}

@Composable
private fun Rotulo(texto: String, tamanho: TextUnit, cor: Color = Cores.Texto) {
    Text(texto, color = cor, fontSize = tamanho, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
