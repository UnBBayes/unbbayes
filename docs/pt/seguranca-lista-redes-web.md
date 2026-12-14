# Aviso de segurança da lista de redes do servidor web (#1332)

*In English: [Security note: the web server listed every network](../project/security-web-network-list.md).*

**Resumo.** O servidor web da versão **Web 1.0.0-rc1** (e de qualquer build anterior da `main`) lista todas as
redes que guarda: `GET /api/networks`, a lista "Redes neste servidor" da página inicial e, para clientes MCP com
o token, `resources/list`. O servidor web não tem login, então uma rede é tão privada quanto o seu id, e a lista
entregava todos os ids a quem alcançasse o servidor. Em um servidor que outras pessoas alcançam, como a cópia
pública em <https://web.unbbayes.org> antes de ser atualizada, qualquer pessoa podia achar, abrir e editar as
redes de qualquer outra. A correção sai na **Web 1.0.0-rc3**, com uma configuração que servidores hospedados
devem ligar: `UNBBAYES_WEB_LIST_NETWORKS=gallery`. **Quem opera um servidor que outras pessoas alcançam:
atualize e configure.**

## Quem é afetado

| | |
|---|---|
| Afetado | Um servidor web **1.0.0-rc1 ou mais antigo** que outras pessoas além de você alcançam: roda com `unbbayes.web.allow-remote=true`, ou está atrás de um proxy reverso ou de um serviço de hospedagem. |
| Não afetado | Um servidor que você roda no seu computador e acessa só dele (o jar e o `docker compose` escutam em `127.0.0.1`). O programa desktop e o servidor MCP por stdio. |
| Corrigido em | **Web 1.0.0-rc3.** A configuração é `unbbayes.web.list-networks` (variável de ambiente `UNBBAYES_WEB_LIST_NETWORKS`). |

## O que pode acontecer

Quem alcança o servidor lê a lista de redes (id, nome, datas) e depois abre e edita qualquer uma com o id, ou
exclui uma criada pelo mesmo navegador (excluir exige o token de dono, que só o navegador que criou a rede
tem). Nada mais fica exposto: o servidor não tem contas nem arquivos.

## O que fazer

1. **Atualize** para a Web 1.0.0-rc3 ou posterior, na
   [página de versões](https://github.com/UnBBayes/unbbayes/releases).
2. **Configure `UNBBAYES_WEB_LIST_NETWORKS=gallery`** em todo servidor que outras pessoas alcançam. O padrão,
   `all`, é para o seu computador. Com `gallery` a lista não mostra nada até existirem modelos curados (a partir da rc5; na rc3 e na rc4 ela listava a cópia de exemplo não editada de qualquer visitante, e qualquer pessoa podia abri-la e editá-la: atualize para a rc5 ou use `none`);
   `none` não mostra nada. Um valor desconhecido não lista nada, então um erro de digitação não publica tudo.
3. **Até atualizar**, bloqueie `GET /api/networks` (exatamente esse caminho, não `/api/networks/<id>`) no
   seu proxy reverso. A página inicial fica sem a lista, mas as redes continuam abrindo pelos links.
4. **Considere que as redes que estavam no servidor antes da correção estiveram visíveis.** A correção para de
   listar; não muda os ids. Se uma rede tinha algo privado, copie-a para outro lugar e exclua-a do servidor.

## O que a correção muda

`GET /api/networks`, a página inicial e o `resources/list` do MCP seguem `unbbayes.web.list-networks`. A página
inicial também lista as redes que o seu navegador abriu, guardadas no próprio navegador, então você continua
achando o seu trabalho. Uma rede ainda abre pelo link: isto **não** é controle de acesso. O teste é
`ListNetworksModeRestTest`, em `web/server`.

## Limites conhecidos

- Quem descobre o id de uma rede ainda pode abri-la e editá-la. Não compartilhe links de redes que você quer
  privadas. Controle de acesso de verdade exige login, que o servidor web ainda não tem.
- **Só rc3 e rc4:** `gallery` listava a cópia de exemplo não editada de qualquer visitante, e um estranho podia abrir e editar uma rede que você acabara de abrir a partir de um exemplo (#1882). **A rc5 é a primeira versão em que `gallery` não lista nada.** Num servidor rc3 ou rc4, atualize para a rc5 ou use `UNBBAYES_WEB_LIST_NETWORKS=none`.
