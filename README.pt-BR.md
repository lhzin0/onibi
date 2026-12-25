<p align="center">
  <img src=".github/readme-images/banner-pt.webp" alt="Onibi, leitor de mangá para Android" width="100%">
</p>

<p align="center">
  <a href="README.md">English</a> · <b>Português</b>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licen%C3%A7a-Apache%202.0-3f88ff?style=flat-square&labelColor=0b0e22" alt="Licença: Apache 2.0"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3f88ff?style=flat-square&labelColor=0b0e22" alt="Android 8.0 ou mais novo">
  <img src="https://img.shields.io/badge/Kotlin-Views%20%2B%20Compose-3f88ff?style=flat-square&labelColor=0b0e22" alt="Kotlin, com Views e Compose">
  <img src="https://img.shields.io/badge/estado-em%20desenvolvimento-ffb347?style=flat-square&labelColor=0b0e22" alt="Estado: em desenvolvimento">
</p>

**Onibi** (鬼火, o fogo-fátuo azul do folclore japonês) é um leitor de mangá para Android, livre e de código aberto. Ele parte da base sólida do [Rokku](https://github.com/rokku-app/rokku), do [Yōkai](https://github.com/null2264/yokai), do TachiyomiJ2K e do Tachiyomi, e traz um visual novo: barras flutuantes de vidro, páginas que tomam a cor de cada capa e menos passos até o próximo capítulo.

> [!NOTE]
> O Onibi está se preparando para a versão 1.0.0. Ainda não há versão pública: por enquanto, [compile a partir do código](#compile-você-mesmo).

<p align="center">
  <a href="#veja-em-movimento">Veja em movimento</a> ·
  <a href="#o-que-ele-faz">O que ele faz</a> ·
  <a href="#desempenho">Desempenho</a> ·
  <a href="#privado-desde-o-início">Privacidade</a> ·
  <a href="#compile-você-mesmo">Compilar</a> ·
  <a href="docs/HELP.pt-BR.md">Ajuda</a>
</p>

## Veja em movimento

<table>
  <tr>
    <th width="33%">Recentes</th>
    <th width="33%">Página do mangá</th>
    <th width="33%">Leitor</th>
  </tr>
  <tr>
    <td><img src=".github/readme-images/recents.gif" alt="Os capítulos novos de um título se abrem dentro da lista, e depois a aba muda para Atualizações"></td>
    <td><img src=".github/readme-images/manga.gif" alt="A página do mangá rola, com botões e fundo na cor da capa"></td>
    <td><img src=".github/readme-images/reader.gif" alt="A barra do leitor é arrastada para cima e vira a lista de capítulos"></td>
  </tr>
  <tr>
    <td>Os capítulos novos vêm agrupados por título. Abra o grupo para ler, baixar ou marcar cada um.</td>
    <td>Os botões e o fundo tiram a cor da capa.</td>
    <td>Arraste a barra para cima e ela vira a lista de capítulos, sem sair da página.</td>
  </tr>
</table>

## Escuro, claro ou a sua cor

<img src=".github/readme-images/dark-light-pt.webp" alt="Recentes e a página do mangá em preto puro e no tema claro" width="100%">

<table>
  <tr>
    <td width="33%"><img src=".github/readme-images/themes.gif" alt="A mesma tela em seis temas"></td>
    <td>
      <h3>Um visual, vários climas</h3>
      <ul>
        <li>Escolha qualquer cor e o app monta uma paleta completa com ela.</li>
        <li>Temas claros e escuros prontos, e Material You no Android 12 ou mais novo.</li>
        <li>Preto puro para telas AMOLED.</li>
        <li>Vidro de desligado a forte, em todas as barras e painéis flutuantes.</li>
        <li>Doze ícones para o app.</li>
        <li>Prévias vivas do app e do leitor acompanham cada escolha, dentro das configurações.</li>
      </ul>
    </td>
  </tr>
</table>

## O que ele faz

<img src=".github/readme-images/screens-pt.webp" alt="Biblioteca, leitor e configurações de aparência" width="100%">

| Encontrar | Ler | Guardar |
|---|---|---|
| Biblioteca com categorias, filtros e grupos dinâmicos | Leitor por páginas e em webtoon, com rolagem automática | Backups, na hora ou agendados, conferidos antes de apagar os antigos |
| Recentes em três abas: tudo, histórico e atualizações | Duas páginas lado a lado em telas grandes | Restauração que mostra o que falta e pode deixar de fora o que você não usa |
| Busca em todas as suas fontes de uma vez | Lista de capítulos e página de fim de capítulo dentro do leitor | Notas em cada título, salvas nos backups |
| Migração de títulos entre fontes, um a um ou em lote | Downloads que continuam de onde pararam, e os próximos capítulos adiantados | Estatísticas de leitura com resumo da semana |
| Títulos que falham ao atualizar ficam numa lista que diz o motivo, prontos para tentar de novo, migrar ou excluir | Capítulos ordenados e filtrados com um toque | Categorias trancadas com a digital |
| Arquivos locais, com suporte a ComicInfo | Widget "Continuar lendo" na tela inicial | Progresso enviado ao MyAnimeList, ao AniList e ao MangaUpdates |

<img src=".github/readme-images/panels-pt.webp" alt="Classificar e filtrar capítulos, configurações do leitor com as prévias e a lista de títulos com problema" width="100%">

O Onibi não tem conteúdo próprio. Ele abre arquivos do seu aparelho e funciona com extensões de repositórios que você escolhe adicionar.

### Atualizações que não desistem

Uma fonte lenta não custa a sua atualização. O Onibi espera por ela, tenta cada título até três vezes, com pausas cada vez maiores, e deixa uma última rodada para o fim. O que ainda falhar aparece com o motivo e pode ser tentado de novo à parte.

## Desempenho

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/readme-images/performance-pt-dark.svg">
  <img src=".github/readme-images/performance-pt-light.svg" alt="Milissegundos da linha principal, no Rokku e depois no Onibi. Abrir o app: 595, 629. Rolar a Biblioteca: 315, 251. Rolar as Atualizações: 552, 205. Trocar de aba em Recentes 6 vezes: 530, 294. Trocar de tela 6 vezes: 1.009, 722. Abrir um título e voltar 3 vezes: 677, 422." width="100%">
</picture>

Medido no emulador do Android, com os mesmos passos e a mesma biblioteca de 841 títulos e 75.399 capítulos nos dois aplicativos. É o tempo de processador da linha principal, mediana de três rodadas. Abrir o app é um empate: a diferença é menor que a de uma rodada para outra.

O gráfico deixa de fora as linhas que desenham a imagem: no emulador, os números delas mudam demais de uma rodada para outra para comparar. O vidro acrescenta trabalho ali, e pode ser desligado na aparência. Um celular dá outros números, e as telas dos dois não são iguais.

## Privado desde o início

Sem anúncios, sem contas, sem estatísticas de uso e sem relatórios de erro. O aplicativo só conversa com as fontes, os repositórios e os rastreadores que você escolhe, e com o GitHub para procurar versão nova. Detalhes em [Privacidade](docs/PRIVACY.pt-BR.md).

Vem do Rokku, Yōkai, Mihon ou Tachiyomi? Seu backup funciona aqui: veja [como mudar](docs/HELP.pt-BR.md#moving). Para o resto, há a [página de ajuda](docs/HELP.pt-BR.md).

## Compile você mesmo

Você precisa do JDK 21 e do Android SDK (o Android Studio traz os dois).

```bash
./gradlew :app:assembleStandardDebug
```

Os APKs ficam em `app/build/outputs/apk/standard/debug`. O app de teste se instala ao lado de outras versões, com dados próprios.

## De onde ele vem

O Onibi existe porque cada um destes projetos manteve o código aberto.

```mermaid
flowchart LR
    T["<b>Tachiyomi</b><br/>Javier Tomás · 2015"] --> J["<b>TachiyomiJ2K</b><br/>Jays2Kings · 2019"]
    J --> Y["<b>Yōkai</b><br/>null2264 · 2024"]
    Y --> R["<b>Rokku</b><br/>Thiago Rocha · 2026"]
    R --> O["<b>Onibi</b><br/>2026"]
```

| Projeto | O que o Onibi deve a ele |
|---|---|
| Tachiyomi, de Javier Tomás e colaboradores | O leitor, a biblioteca, o sistema de extensões e os rastreadores. O repositório original não está mais no ar. |
| [TachiyomiJ2K](https://github.com/Jays2Kings/tachiyomiJ2K), de Jays2Kings | A biblioteca redesenhada, Recentes, a capa que colore a página e boa parte do leitor. |
| [Yōkai](https://github.com/null2264/yokai), de null2264 | Anos de manutenção, repositórios de extensões e telas novas em Compose. |
| [Rokku](https://github.com/rokku-app/rokku), de Thiago Rocha | A base direta: extensões atuais, downloads que continuam e a lista de erros de atualização. |

Há também código ou ideias do [Mihon](https://github.com/mihonapp/mihon), [TachiyomiSY](https://github.com/jobobby04/TachiyomiSY), [TachiyomiEH](https://github.com/NerdNumber9/TachiyomiEH), [Komikku](https://github.com/komikku-app/komikku) e [Neko](https://github.com/nekomangaorg/Neko). Os mesmos créditos estão no app, em **Configurações → Sobre → Créditos**, e em [NOTICE](NOTICE).

O Onibi é um projeto independente. Nenhum dos projetos acima o mantém ou endossa: relate os problemas do Onibi aqui, e não a eles.

## Como contribuir

Relatos de erro e ideias são bem-vindos nas issues. Antes de um pull request, leia o [CONTRIBUTING.md](CONTRIBUTING.md) (em inglês).

## Aviso

Os desenvolvedores deste app não têm ligação com os provedores de conteúdo disponíveis, e o app não hospeda conteúdo. Os títulos, capas e páginas das imagens acima são fictícios e foram desenhados para esta página.

## Licença

Apache License 2.0. Veja [LICENSE](LICENSE) e [NOTICE](NOTICE).
