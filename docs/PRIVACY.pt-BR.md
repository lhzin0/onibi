# Privacidade

[English](PRIVACY.md)

O Onibi não tem anúncios, contas, estatísticas de uso nem envio de relatórios de erro. Quem desenvolve o aplicativo não recebe nada do seu aparelho.

## O que fica no aparelho

Sua biblioteca, histórico, categorias, notas, estatísticas, configurações, downloads e os logins dos rastreadores. Os backups vão para a pasta que você escolhe; se ela for de um serviço de nuvem, esse serviço recebe os arquivos.

Se o backup do próprio Android estiver ligado, o sistema também salva a biblioteca do aplicativo na sua conta Google. Você pode desligá-lo nas configurações do Android.

## Com quem o aplicativo se conecta

Como em qualquer site que você visita, cada um destes serviços vê seu endereço IP e o que você pede a ele. Valem as regras de privacidade de cada um.

| Serviço | Quando | O que recebe |
|---|---|---|
| Fontes e suas extensões | Quando você navega, pesquisa, lê, baixa ou atualiza a biblioteca | O que o site precisa para responder. Uma extensão é um programa feito por outras pessoas e pode se conectar a outros endereços |
| Repositórios de extensões | Quando o aplicativo lista extensões ou procura atualizações delas, só nos endereços que você adicionou | O pedido da lista e dos arquivos |
| Rastreadores (AniList, MyAnimeList e MangaUpdates) | Só depois que você entra em um ou pesquisa nele | Seu login, e o progresso, a nota e as datas dos títulos que você ligou |
| MangaUpdates, mesmo sem login | Quando você liga um título a um rastreador e ele não conhece o nome | O nome do título, para descobrir o original |
| GitHub | Quando o aplicativo procura versão nova, no máximo uma vez por dia sozinho | O pedido da última versão |
| Provedor de DNS sobre HTTPS | Só se você escolher um nas configurações avançadas | Os nomes dos sites que o aplicativo abre |

## Registros de travamentos

Se o aplicativo fechar por um erro, os detalhes ficam no aparelho. Só saem dele se você exportar e compartilhar o arquivo. Leia antes de publicar: ele tem o modelo do aparelho, a versão do Android e a lista de extensões.

## Permissões

- **Instalar e remover pacotes, ver aplicativos instalados**: para instalar as extensões e encontrá-las.
- **Notificações, serviço em primeiro plano, iniciar com o aparelho, ignorar otimização de bateria**: para downloads, atualização da biblioteca e backups automáticos.
- **Estado da rede e do Wi-Fi**: para respeitar as opções que limitam downloads ao Wi-Fi.

## Dúvidas

Abra uma [issue](https://github.com/lhzin0/onibi/issues). Não coloque dados pessoais nela.
