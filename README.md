<div align="center">

<img src="docs/icone.svg" width="120" alt="Ícone do JPlayer: letras JP em vermelho com um play dentro do P">

# Player de Música App

**JPlayer: as músicas do seu celular, sem conta e sem internet.**

![Android 8+](https://img.shields.io/badge/Android-8%2B-e4022f?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-26282b?style=flat-square)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-26282b?style=flat-square)
![Media3](https://img.shields.io/badge/Media3-ExoPlayer-26282b?style=flat-square)

<img src="docs/telas.svg" width="760" alt="Tela Tocando agora, com capa e controles, ao lado da tela Playlists">

<sub>Ilustração das telas, com músicas de exemplo.</sub>

</div>

## Sobre

Você já tem as músicas no celular. O JPlayer encontra os arquivos, organiza e toca. Não pede cadastro, e o que você ouve fica só no aparelho.

O visual é escuro e em relevo: os botões parecem saltar da tela e afundam quando você toca. O vermelho aparece só no que importa, como o play, o progresso e as favoritas.

## O que ele faz

- **Encontra suas músicas** e mostra título, artista, álbum e capa
- **Toca com a tela apagada**, com controles na notificação
- **Pausa sozinho** quando você tira o fone ou recebe uma ligação
- **Favoritas**, com um toque no coração
- **Top 20 e De novo**, listas que se montam conforme você ouve
- **Busca** por música, artista ou álbum, com ou sem acento
- **Apaga músicas do celular**: segure a faixa e confirme
- **Desenha uma capa** para as músicas que não têm uma

## Tecnologias

| Tecnologia | Para quê |
| --- | --- |
| [Kotlin](https://kotlinlang.org) | Linguagem do app |
| [Jetpack Compose](https://developer.android.com/compose) e Material 3 | Telas, animações e o efeito de relevo |
| [Media3](https://developer.android.com/media/media3) (ExoPlayer e MediaSession) | Reprodução, segundo plano e notificação |
| MediaStore | Leitura das músicas do aparelho |
| ViewModel, Coroutines e StateFlow | Estado das telas e tarefas em segundo plano |
| SharedPreferences | Favoritas e histórico |
| Gradle com Kotlin DSL | Compilação |

## Como o código está dividido

```
app/src/main/java/com/jplayer/musica/
├── MainActivity.kt       Entrada, permissão e navegação
├── Telas.kt              Playlists e Tocando agora
├── Visual.kt             Cores, relevo, capas e ícones
├── JPlayerViewModel.kt   Liga as telas ao player
├── ServicoDeMusica.kt    Reprodução em segundo plano
├── Apagar.kt             Apagar música, com confirmação
└── Dados.kt              Músicas, favoritas e histórico
```

## Como rodar

1. Clone o repositório e abra a pasta no Android Studio
2. Espere a sincronização do Gradle terminar
3. Conecte um celular com Android 8 ou mais novo e clique em **Run**

## Privacidade

O app não pede acesso à internet. Ele pede permissão para ler os áudios do aparelho e guarda favoritas e histórico localmente.

## Situação

Versão 1.0, em testes. Ainda não está na Play Store.
