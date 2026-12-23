# Ajuda do Onibi

[English](HELP.md)

- [Primeiros passos](#start)
- [Pasta de armazenamento](#storage)
- [Backup e restauração](#backups)
- [Vindo do Rokku, do Yōkai ou de outro fork](#moving)
- [Títulos pulados na atualização da biblioteca](#skipped)
- [O aviso sobre atualizações e downloads grandes](#bulk)
- [Mudar títulos de fonte](#migration)
- [Fonte local](#local)
- [Rastreamento](#tracking)
- [Problemas comuns](#problems)
- [Cloudflare](#cloudflare)

<a id="start"></a>
## Primeiros passos

O Onibi vem sem nenhum conteúdo. Ele lê de **extensões**, que são aplicativos separados, e de arquivos do seu próprio aparelho.

1. Abra **Navegar** e puxe para cima o painel de extensões.
2. Abra os repositórios pelo menu do painel e adicione o endereço de um repositório em que você confia. O Onibi não recomenda nem mantém nenhum.
3. Instale uma extensão, confie nela quando for pedido e abra a fonte em **Navegar**.
4. Abra um título e adicione à biblioteca.

<a id="storage"></a>
## Pasta de armazenamento

O Onibi guarda downloads, backups, capas e a fonte local em uma pasta escolhida por você. O melhor é uma pasta criada só para ele, como `Onibi`. Para trocar depois, use **Configurações > Dados e armazenamento**.

Se você vem do Tachiyomi 0.14 ou mais antigo, escolha a pasta que já usava nele: os downloads são encontrados se estiverem em uma pasta chamada `downloads`.

<a id="backups"></a>
## Backup e restauração

Em **Configurações > Dados e armazenamento** você cria um backup, restaura um e define de quanto em quanto tempo ele é feito sozinho. O backup é um arquivo `.tachibk` com biblioteca, categorias, capítulos lidos, histórico, rastreamento e, se você quiser, as configurações.

- Ele **não** guarda os capítulos baixados nem as extensões.
- Guarde uma cópia fora do aparelho.
- Depois de restaurar, instale as extensões das fontes que você usa e entre de novo nos rastreadores.

<a id="moving"></a>
## Vindo do Rokku, do Yōkai ou de outro fork

O Onibi é instalado ao lado deles e não mexe nos dados de nenhum.

1. No aplicativo antigo, crie um backup.
2. No Onibi, abra **Configurações > Dados e armazenamento > Restaurar backup** e escolha esse arquivo.
3. Escolha a mesma pasta de armazenamento se quiser que o Onibi encontre os capítulos já baixados.
4. Entre de novo nos rastreadores.
5. Só remova o aplicativo antigo depois de conferir que tudo chegou.

São aceitos backups do Tachiyomi, Mihon, Yōkai e Rokku.

<a id="skipped"></a>
## Títulos pulados na atualização da biblioteca

Para poupar as fontes, a atualização pode pular títulos concluídos, que você ainda não começou, que têm capítulos não lidos ou sem lançamento previsto para o dia. Você escolhe quais em **Configurações > Biblioteca**, em **Atualização inteligente**. Para atualizar um título mesmo assim, abra-o e puxe a tela para baixo.

<a id="bulk"></a>
## O aviso sobre atualizações e downloads grandes

Pedir muita coisa de uma vez à mesma fonte pode sobrecarregá-la e fazer o site bloquear seu endereço. Atualize menos títulos, baixe por partes e espere antes de tentar de novo.

<a id="migration"></a>
## Mudar títulos de fonte

Use quando uma fonte fecha ou para de ser atualizada.

1. Abra **Navegar** e depois a migração.
2. Escolha a fonte antiga e os títulos.
3. Escolha em quais fontes procurar e compare os resultados.
4. Confirme. Capítulos lidos, categorias e rastreamento vão junto se ficarem marcados.

A fonte nova pode numerar os capítulos de outro jeito, então confira o progresso depois.

<a id="local"></a>
## Fonte local

Coloque seus arquivos na pasta `local`, dentro da pasta de armazenamento, com uma pasta para cada título:

```
local/
  Nome do título/
    cover.jpg
    Capítulo 1/
      001.jpg
      002.jpg
    Capítulo 2.cbz
```

Os capítulos podem ser pastas de imagens ou arquivos `.zip`, `.cbz`, `.rar`, `.cbr`, `.7z`, `.cb7`, `.tar`, `.cbt` e `.epub`. Depois abra **Fonte local** em **Navegar**.

<a id="tracking"></a>
## Rastreamento

Esta versão funciona com AniList, MyAnimeList e MangaUpdates. Os vínculos com outros serviços que vierem em um backup são guardados, mas não são atualizados.

Entre em um serviço em **Configurações > Rastreamento**. Depois abra um título, toque no botão de rastreamento e ligue-o ao mesmo título no serviço. A partir daí, seu progresso é enviado enquanto você lê.

O MangaUpdates não tem página de login: digite o usuário e a senha da sua conta de lá. Eles são enviados só ao MangaUpdates.

Os rastreadores usam o título original ou em inglês. Quando um deles não conhece o nome que a sua fonte usa, o Onibi também procura o título original no MangaUpdates, os nomes que estão na descrição e o autor. Se nada aparecer, digite o título original.

Se a página de login voltar para outro aplicativo, é porque ele usa o mesmo endereço de retorno: escolha o Onibi quando o Android perguntar.

<a id="problems"></a>
## Problemas comuns

**Uma fonte não carrega.** Abra-a no WebView pelo menu. Se o site também não abrir ali, o problema é do site. Se abrir, atualize a extensão.

**Uma extensão não atualiza.** Abra o painel de extensões e procure uma atualização pendente ou um aviso de confiança. Extensão assinada com outra chave precisa ser removida e instalada de novo.

**A biblioteca não atualiza sozinha.** Alguns fabricantes param aplicativos em segundo plano. Em **Configurações > Avançado**, desligue a otimização de bateria para o Onibi.

**Os downloads param.** Confira o espaço livre, a pasta de armazenamento e a opção de baixar só no Wi-Fi.

**O aplicativo fechou sozinho.** Em **Configurações > Avançado**, use **Exportar os registros de travamentos** e anexe o arquivo a uma [issue](https://github.com/lhzin0/onibi/issues). O Onibi não envia nada sozinho.

<a id="cloudflare"></a>
## Cloudflare

Alguns sites conferem se você é uma pessoa antes de abrir. Abra a fonte no WebView, espere a verificação ou conclua-a e volte ao aplicativo. Se ela continuar aparecendo:

- atualize o Android System WebView e o Chrome;
- use **Excluir cookies** em **Configurações > Avançado**;
- restaure o user agent padrão em **Configurações > Avançado**;
- tente outra rede ou desligue a VPN.
