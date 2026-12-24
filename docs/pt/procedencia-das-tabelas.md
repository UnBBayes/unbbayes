# De onde vêm os números: procedência das tabelas no servidor MCP

Quando um modelo de IA monta uma rede pelo servidor MCP do UnBBayes, ele costuma preencher as
tabelas com números de vários tipos: contagens dos seus dados, estudos publicados e o próprio
julgamento. O servidor guarda **de onde veio cada número**, para você ver quais se apoiam em dados,
quais em pesquisa e quais num palpite.

## O que o modelo informa

- `set_cpt` aceita `source` (a fonte: `data` para dados, `literature` para pesquisa publicada,
  `llm` para o julgamento do próprio modelo, `user` para números que você deu), uma `reference`
  opcional (uma consulta, uma citação ou uma URL) e um `range` opcional (`[mínimo, máximo]`, o
  intervalo em que o número deve estar). Valem para a tabela inteira ou para cada linha; uma linha
  com procedência própria substitui a da tabela.
- `set_cpt_from_counts` monta a tabela a partir de contagens, como o resultado de um `GROUP BY` em
  SQL que o modelo rodou por outro conector: `counts: [{given, state, count}]`. Com
  `prior_weight`, a tabela atual vale como esse número de casos fictícios por linha, para que
  poucos casos não apaguem uma estimativa razoável. Ele registra `source: data` com as contagens de
  cada linha e lista as linhas sem nenhuma contagem (`rowsWithoutCounts`), que ficam com os números
  que tinham.

Um `range` de um par só (`[0.85, 0.95]`) vale para a probabilidade do **primeiro** estado do nó;
para dar um intervalo por estado, use uma lista de pares. O número precisa estar dentro do
intervalo, senão o UnBBayes recusa a tabela.

## Onde aparece

- `get_cpt` mostra a procedência da tabela (`provenance`) e a de cada linha que difere dela. Uma
  linha com `"provenance": null` não tem fonte registrada.
- `describe_network` e `check_network` contam, para cada nó, as linhas por fonte, por exemplo
  `{"data": 3, "none": 1}`.
- Números novos sem fonte (um `set_cpt` sem `source`, ou `set_cpt_noisy_or`) apagam a fonte das
  linhas que substituem. Com `partial`, só as linhas dadas mudam de fonte; as outras mantêm a sua.
- Desfazer (`undo`) uma tabela nova traz de volta, num passo só, os números e a procedência
  anterior. Se um arco ou um estado é acrescentado ou removido, as linhas passam a significar
  outra coisa e a procedência deixa de ser mostrada; desfazer essa mudança a traz de volta.

## Salvar e abrir

`save_network` grava a procedência ao lado da rede, num arquivo `<arquivo>.provenance.json` (por
exemplo, `asia.net.provenance.json`). O arquivo `.net` não muda, então outros programas e versões
antigas do UnBBayes o leem como antes. `open_network` lê o arquivo de procedência quando ele existe
e avisa (com o código `provenance`) as partes que não batem mais com a rede. Salvar uma rede sem
nenhuma procedência, e sem tabelas ainda no valor padrão, apaga o arquivo de procedência antigo, que
descreveria números velhos. O arquivo de procedência também lista as tabelas que ninguém definiu ainda
(`defaultTables`), porque o formato `.net` não consegue: ao abrir, esses nós continuam sendo apontados como
padrão, enquanto os números forem os uniformes do momento em que a rede foi salva (#1522). O editor gráfico
ainda não grava esse arquivo; ele só lê os intervalos, para o painel de limites sob a árvore de evidências
(#2589, veja [Veja quão certa é uma resposta](respostas-em-intervalo.md) e o [passo 9 do tutorial do servidor MCP](tutorial-mcp.md#9-quão-certa-é-a-resposta-intervalos-e-limites)).

O arquivo de procedência guarda também os números de cada tabela. Se outro programa (o editor, o
Hugin, um editor de texto) mudou uma linha depois de salvar, `open_network` tira a fonte dessa
linha e avisa: um registro errado é pior do que nenhum. O arquivo precisa ser um arquivo comum
dentro das pastas permitidas; um link simbólico nunca é seguido, então `save_network` o recusa
(`path_not_allowed`, depois de já ter salvado a rede) e `open_network` o ignora com um aviso
`provenance`. Um arquivo de procedência com mais de 8 MiB não é lido. Quando um arco ou um estado
mudou depois de registrada a procedência de uma tabela, `save_network` não a salva e lista esses
nós em `provenanceNotSaved`.

## Experimente

"Monte uma rede para a taxa de cliques por dispositivo. As contagens por dispositivo e clique são:
celular/sim 30, celular/não 970, computador/sim 50, computador/não 950. Use set_cpt_from_counts e
depois me diga de onde veio cada número."

Os detalhes estão na página da [camada de ações](../developer/action-layer.md) (em inglês).
