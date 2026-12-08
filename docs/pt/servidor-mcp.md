# Usar o UnBBayes a partir de um chat com IA (servidor MCP)

O **servidor MCP do UnBBayes** deixa um aplicativo de IA que fala o
[Model Context Protocol](https://modelcontextprotocol.io) (Claude Desktop, Claude Code, assistentes
de IDE) montar e consultar redes bayesianas com o UnBBayes. Como compilar, rodar e registrar o
servidor está no guia em inglês, [UnBBayes MCP server](../developer/mcp-server.md). Esta página
explica as duas ferramentas para montar e conferir uma rede inteira.

## Montar uma rede inteira de uma vez

Um modelo que conhece o assunto consegue desenhar a rede toda de uma vez. A ferramenta
`create_network` recebe a rede numa única especificação, e o modelo não precisa de dezenas de
chamadas a `add_node`, `add_edge` e `set_cpt`:

```json
{"name": "Exame", "nodes": [
  {"name": "Doenca", "states": ["sim", "nao"], "cpt": [{"probabilities": [0.01, 0.99]}]},
  {"name": "Teste", "states": ["positivo", "negativo"], "parents": ["Doenca"],
   "description": "Resultado do exame de triagem",
   "cpt": [{"given": {"Doenca": "sim"}, "probabilities": [0.9, 0.1]},
           {"given": {"Doenca": "nao"}, "probabilities": [0.05, 0.95]}]}]}
```

- Ela começa uma rede nova e devolve o identificador dela em `network`, como `new_network`.
- Os nós, arcos e tabelas são criados pelas mesmas ações usadas uma de cada vez, com as mesmas
  verificações. Se algo na especificação estiver errado (um pai que não é nó da rede, uma linha que
  não soma 1, um estado que o nó não tem), nada é criado e o erro diz em qual nó está, por exemplo
  `nodes[1] (Teste): the row given Doenca=nao sums to 0.95, not 1`. Com `"normalize": true`, cada
  linha é dividida pela própria soma em vez de ser recusada.
- Algumas coisas são relatadas em vez de recusadas, para o modelo saber o que falta:
  - `refusedArcs`: arcos que formariam um ciclo. A tabela do filho fica com o valor padrão.
  - `defaultTables`: nós sem `cpt`. As tabelas deles ficam uniformes.
  - `defaultRows`: tabelas em que algumas linhas foram omitidas. Essas linhas ficam uniformes e
    aparecem na lista.
- O resultado termina com o relatório de `check_network` sobre a rede nova (`check`).
- Um único `undo` desfaz a montagem inteira.

Use só números que você deu ou com que concordou. Quando o relatório listar tabelas ou linhas com
valores padrão, o modelo deve perguntar esses números a você.

## Conferir uma rede

`check_network` pode ser chamada a qualquer momento. Ela não muda nada e lista os problemas, cada
um com uma sugestão de correção:

| Tipo | Significa |
|---|---|
| `default_table` | um nó com pais cuja tabela nunca foi preenchida (ou foi só em parte) |
| `uniform_table` | todas as linhas de uma tabela com pais são uniformes, então os pais não fazem diferença |
| `rows_not_summing` | linhas com um valor negativo ou que não somam 1 |
| `duplicate_rows` | um pai que não faz diferença: todos os estados dele dão as mesmas linhas, como `add_edge` as deixa |
| `extreme_probability` | probabilidades a menos de 0,001 de 0 ou de 1 (0 e 1 exatos são tomados como intencionais) |
| `unnamed_state` | estados chamados "state0", "State 1" e parecidos |
| `isolated_node` | um nó sem arcos |
| `large_table` | cinco pais ou mais, ou mais de 64 linhas |
| `unreachable_nodes` | um grupo de nós separado do resto: evidências de um lado nunca mudam o outro |
| `does_not_compile` | a rede não compila, por um motivo que não está acima |
| `large_clique` | a rede compilada tem um clique com mais de 100.000 entradas, e as consultas ficam lentas |

O Assistente do UnBBayes usa a mesma verificação (#720).

`check_network` também conta, para cada nó, as linhas da tabela por fonte (`provenance`), quando o
modelo registrou de onde vieram os números: veja [De onde vêm os números](procedencia-das-tabelas.md).
