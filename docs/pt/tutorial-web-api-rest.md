# Automatize sua rede com a API REST

O Web 1.1.0 traz uma API REST pública e versionada em `/api/v1`: o contrato sobre o qual scripts e o cliente Python
são construídos. Tudo o que o editor faz com uma rede, um script também faz, e um editor com a rede aberta mostra cada
mudança na hora. Este tutorial usa o `curl` no exemplo da clínica do tórax: você importa a rede, faz uma pergunta,
altera a rede com segurança usando um ETag e uma chave de idempotência, roda qualquer ação da camada de ações e
exporta a rede. Leva uns quinze minutos.

*In English: [Script your network with the REST API](../tutorials/web-rest-api.md).*

**Antes de começar**, rode o editor web no seu computador (veja [Inicie](editor-web.md#iniciar)) e abra
<http://localhost:8080/>. A API vem ligada num servidor que você mesmo roda. Na cópia pública em
<https://web.unbbayes.org> ela fica desligada até existir login, então as chamadas abaixo respondem 404 lá. Baixe o
arquivo da clínica do tórax na pasta de onde você roda o `curl`:

```bash
curl -sLO https://raw.githubusercontent.com/UnBBayes/unbbayes/main/examples/bn/net/asia.net
```

O `rest-v1-walkthrough.sh` do kit roda todos os comandos deste tutorial, em ordem.

## 1. O servidor e sua API

```bash
curl -s http://localhost:8080/api/info
```

A resposta diz a versão do web, o núcleo que ele roda (`coreVersion`), o commit de onde foi construído (`commit`), as
versões da API que serve (`"api": {"versions": ["v1"]}`), quantas redes guarda (`networkCount`) e o máximo que guarda
(`networkLimit`, 200 por padrão). Ela não pede login, então um monitor pode consultá-la sempre.

`GET /api/v1/actions` lista as 30 ações que este servidor roda, cada uma com seus argumentos como um JSON schema: os
mesmos nomes e argumentos das ferramentas MCP. A descrição completa da API é o documento OpenAPI em
`/api/v1/openapi.json`; abra <http://localhost:8080/swagger-ui.html> para lê-lo no navegador e testar chamadas por lá.

![O Swagger UI da REST v1, com as chamadas de redes](../assets/tutorials/web-rest-api-pt/1-swagger.png)

## 2. Importe uma rede

```bash
curl -s -X POST http://localhost:8080/api/v1/networks/import -F file=@asia.net
```

O servidor responde `201 Created` com a rede nova: seu `id`, a `version` 1, o resumo
*Imported asia.net: 8 nodes and 8 arcs.*, os nós e um `ownerToken`. O cabeçalho `Location` é o endereço v1 da rede.
Guarde o id; os comandos abaixo o escrevem como `$ID`:

```bash
ID=<o id da resposta>
```

O token só aparece desta vez: é ele que deixa você apagar a rede depois (passo 6). Arquivos `.net`, `.net.gz`, XMLBIF
`.xml` e Netica `.dne` são importados do mesmo jeito.

## 3. Faça uma pergunta

Uma consulta não muda a rede: ela devolve as crenças dada a evidência que você manda.

```bash
curl -s -X POST http://localhost:8080/api/v1/networks/$ID/query -H 'Content-Type: application/json' \
  -d '{"targets": ["L", "T"], "evidence": {"X": "yes"}}'
```

O resumo diz *P(L | X = yes) = yes 0.488711, no 0.511289; P(T | X = yes) = yes 0.092411, no 0.907589.*, os mesmos
48,9% e 9,2% que o editor mostra em [Sua primeira rede no navegador](tutorial-web.md), passo 3. `probabilityOfEvidence`
é 0.110290065.

Erre um nome, por exemplo `"targets": ["Lung"]`, e o servidor responde `400` com um erro que você consegue resolver:

```json
{"code":"unknown_node","message":"no node named Lung","hint":"The nodes are [X, B, D, A, S, L, T, E].","action":"query"}
```

Todo erro tem um `code` (estável, para programas), uma `message` e uma `hint` (para pessoas) e, na v1, a `action` que
falhou e, quando ajuda, `details`. Um `429` ou `503` também manda `Retry-After`.

## 4. Altere a rede com segurança

Uma edição muda a rede para todos que a têm aberta, então a v1 oferece duas proteções.

1. Leia a rede e anote o cabeçalho `ETag`:

    ```bash
    curl -s -D - -o /dev/null http://localhost:8080/api/v1/networks/$ID
    ```

    Ele é `"1.d58b3b73"`: a versão 1, depois uma marca do motor. Pergunte de novo com
    `-H 'If-None-Match: "1.d58b3b73"'` e o servidor responde `304 Not Modified` sem mandar a rede outra vez.

2. Defina a evidência pela ação `set_evidence`, com esse ETag em `If-Match` e um UUID novo em `Idempotency-Key`
   (o `uuidgen` cria um):

    ```bash
    curl -s -X POST http://localhost:8080/api/v1/networks/$ID/actions/set_evidence \
      -H 'Content-Type: application/json' -H 'If-Match: "1.d58b3b73"' -H "Idempotency-Key: $(uuidgen)" \
      -d '{"evidence": {"X": "yes"}}'
    ```

    A resposta é a versão 2, *Evidence now: X = yes.*, com o ETag novo `"2.d58b3b73"`.

3. Abra `http://localhost:8080/?network=$ID` no editor: X está observado e L está em 48,9%. Um editor que já estava
   com a rede aberta mostra a mudança na hora.

    ![O editor mostra a evidência que a chamada REST definiu: X observado, L em 48,9%](../assets/tutorials/web-rest-api-pt/4-evidence-from-rest.png)

4. Mande a mesma edição com o ETag antigo `"1.d58b3b73"`. Ela é recusada com `412` e o código `stale_version`:
   *the network is at version 2, not 1*. Alguém (aqui, você) mudou a rede depois que você a leu; leia de novo e decida.

5. Mande o passo 2 de novo com a **mesma** chave, como um script faria depois de perder a resposta. O servidor não
   aplica duas vezes: responde com o primeiro resultado, a versão 2. Mande uma chave sempre que puder repetir a
   chamada; reusar uma chave para outra chamada é recusado (`422 idempotency_key_reused`).

## 5. Qualquer ação, e um lote

`POST /api/v1/networks/{id}/actions/{action}` roda qualquer ação da lista do passo 1, com os mesmos argumentos da
ferramenta MCP de mesmo nome. Uma ação só de leitura, como `query`, não muda a versão:

```bash
curl -s -X POST http://localhost:8080/api/v1/networks/$ID/actions/query -H 'Content-Type: application/json' \
  -d '{"targets": ["L"]}'
```

Ela responde *P(L | X = yes) = yes 0.488711, no 0.511289.*, com a evidência já definida. `batch` roda várias ações como
um passo só, tudo ou nada, e o Desfazer do editor desfaz todas juntas:

```bash
curl -s -X POST http://localhost:8080/api/v1/networks/$ID/actions/batch -H 'Content-Type: application/json' \
  -d '{"name": "A smoker with dyspnoea", "actions": [{"action": "clear_evidence"},
       {"action": "set_evidence", "args": {"evidence": {"S": "yes", "D": "yes"}}}]}'
```

A resposta é a versão 3, *Ran 2 actions as one step.* Uma consulta de L e B agora diz *P(L | S = yes, D = yes) = yes
0.148334* e *P(B | S = yes, D = yes) = yes 0.880164*. Um lote roda no máximo 200 chamadas.

## 6. Exporte e apague

```bash
curl -s -o asia-from-server.net "http://localhost:8080/api/v1/networks/$ID/export?format=net"
curl -s -X DELETE -H 'X-Owner-Token: <o ownerToken do passo 2>' http://localhost:8080/api/v1/networks/$ID
```

A exportação é a rede como arquivo `.net` (também `net.gz`, `xml` ou `dne`); a exclusão responde `204`. Uma rede
apagada pode ser restaurada por 7 dias (`POST /api/v1/networks/{id}/restore`).

## E agora

- O [guia do editor web](editor-web.md) descreve o editor, seus limites e suas configurações.
- O [projeto da REST v1](../design/rest-v1.md) (em inglês) explica o contrato: versionamento, os códigos de erro, o cache
  de leitura e o que muda quando o login chegar (Web 1.2.0).
- O [README do web](https://github.com/UnBBayes/unbbayes/tree/main/web) (em inglês) lista todas as configurações,
  inclusive `unbbayes.web.api.v1.enabled=false`, que desliga a v1.
