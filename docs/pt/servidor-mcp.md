# Usar o UnBBayes a partir de um chat com IA (servidor MCP)

O **servidor MCP do UnBBayes** deixa um aplicativo de IA que fala o
[Model Context Protocol](https://modelcontextprotocol.io) (Claude Desktop, Claude Code, ChatGPT,
claude.ai, assistentes de IDE) montar e consultar redes bayesianas com o UnBBayes. Quando uma
pergunta precisa de uma probabilidade ("deu positivo no exame; qual a chance de eu ter a doença?"),
o modelo abre ou monta uma rede, informa as evidências e cita o número que o UnBBayes calcula, em
vez de adivinhar.

O servidor roda no seu computador, só lê e grava arquivos nas pastas que você indicar e não envia
nada a lugar nenhum.

## 1. Compilar

Você precisa do Java 17 ou mais novo (o 21 é o recomendado), do Maven e de um clone do repositório:

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -q -DskipTests install
cd mcp
mvn -q -DskipTests package
```

Isso gera `mcp/target/unbbayes-mcp.jar` e as bibliotecas em `mcp/target/lib/`. Mantenha os dois
juntos.

## 2. Escolher uma pasta para as redes

O servidor só abre e salva arquivos dentro das pastas dadas com `--root`. Crie uma e, se quiser,
copie alguns exemplos:

```sh
mkdir -p ~/redes-bayesianas
cp ../examples/bn/net/asia.net ../examples/bn/net/car_buyer.net ~/redes-bayesianas/
```

## 3. Registrar no aplicativo

**Claude Code.** Use o comando `claude mcp add` (veja `claude mcp add --help` na sua versão), com
caminhos absolutos:

```sh
claude mcp add unbbayes -- java -Djava.awt.headless=true \
  -jar /caminho/absoluto/unbbayes/mcp/target/unbbayes-mcp.jar \
  --root /caminho/absoluto/redes-bayesianas
```

**Claude Desktop e outros aplicativos** aceitam uma entrada JSON como esta no arquivo de
configuração de MCP (veja na documentação do aplicativo onde fica o arquivo):

```json
{
  "mcpServers": {
    "unbbayes": {
      "command": "java",
      "args": [
        "-Djava.awt.headless=true",
        "-jar", "/caminho/absoluto/unbbayes/mcp/target/unbbayes-mcp.jar",
        "--root", "/caminho/absoluto/redes-bayesianas"
      ]
    }
  }
}
```

O Claude Desktop usa o plano do Claude em que você entrou: não precisa de chave de API. Acrescente
`--read-only` aos argumentos se o modelo só deve abrir e consultar redes, nunca editar nem salvar.

## 4. Perguntar

Algumas ideias:

- "1% das pessoas tem a doença. O exame detecta a doença em 90% dos casos e dá falso positivo em
  5%. Meu exame deu positivo: qual a chance de eu ter a doença? Monte a rede no UnBBayes." O modelo
  chama `new_network`, `add_node`, `add_edge`, `set_cpt` e `query`, e deve responder cerca de
  15,4%, o número que o UnBBayes devolve.
- "Abra asia.net. Qual a probabilidade de tuberculose para quem visitou a Ásia?" (5%)
- "Em car_buyer.net, qual teste devo fazer primeiro?" (`expected_utilities`)
- "Fumar e visitar a Ásia são independentes em asia.net? E se soubermos o resultado do raio X?"
  (`d_separated`)
- "Salve a rede como doenca.net." Depois abra no editor do UnBBayes.

As descrições das ferramentas pedem ao modelo que use os números do UnBBayes e que pergunte a você
as probabilidades que não tem. Uma tabela que ainda está com os valores padrão aparece marcada em
cada resultado ("still defaults").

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

## 5. Por HTTP: ChatGPT, claude.ai e outros aplicativos remotos

Alguns aplicativos não iniciam um programa no seu computador: eles se conectam a um endereço. O
ChatGPT ("Add custom MCP server") e os conectores personalizados do claude.ai funcionam assim.
Para eles, inicie o servidor com `--http`: ele passa a atender o transporte Streamable HTTP do MCP
em `http://127.0.0.1:PORTA/mcp`, em vez do stdio.

```sh
export UNBBAYES_MCP_TOKEN="$(openssl rand -hex 24)"   # um token longo e aleatório; guarde em segredo
java -Djava.awt.headless=true -jar /caminho/absoluto/unbbayes-mcp.jar \
  --root /caminho/absoluto/redes-bayesianas --http 8765
```

O servidor mostra o endereço na saída de erro (stderr). Toda requisição precisa do cabeçalho
`Authorization: Bearer <token>`. Sem `UNBBAYES_MCP_TOKEN` nem `--token`, o servidor cria um token e
o mostra. Ele só aceita conexões deste computador (`127.0.0.1`), a menos que você use `--host`.

O **Claude Code** pode usá-lo diretamente:

```sh
claude mcp add --transport http unbbayes http://127.0.0.1:8765/mcp \
  --header "Authorization: Bearer $UNBBAYES_MCP_TOKEN"
```

O **ChatGPT** não inicia um servidor local ("Not directly. ChatGPT connects to remote MCP
servers", [OpenAI](https://help.openai.com/en/articles/12584461-developer-mode-apps-and-full-mcp-connectors-in-chatgpt-beta)).
Se o seu workspace oferecer, o caminho mais simples é o
[Secure MCP Tunnel](https://developers.openai.com/api/docs/guides/secure-mcp-tunnels) da OpenAI:
o `tunnel-client` roda no seu computador e inicia o servidor stdio
(`--mcp-command "java -Djava.awt.headless=true -jar ... --root ..."`), sem `--http` nem endereço
público.

O **claude.ai**, e o ChatGPT sem o túnel, acessam o servidor a partir dos computadores deles,
então ele precisa de um endereço **HTTPS** público. Coloque um túnel na frente (por exemplo Cloudflare Tunnel,
ngrok ou Tailscale Funnel; o ChatGPT também oferece um túnel próprio) e informe ao aplicativo o
endereço do túnel terminado em `/mcp` e o token. Antes disso:

- Use como `--root` uma pasta só com as redes que você quer compartilhar: quem tiver o endereço e o
  token pode abrir qualquer rede dela.
- Acrescente `--read-only`, a menos que o modelo precise montar ou salvar redes.
- Pare o servidor (Ctrl-C) quando terminar.

| Opção | Padrão | Significado |
|---|---|---|
| `--http PORTA` | desligado (stdio) | atende Streamable HTTP nesta porta; `0` escolhe uma livre |
| `--host HOST` | `127.0.0.1` | endereço em que escuta; `0.0.0.0` deixa outros computadores conectarem |
| `--token TOKEN` | `UNBBAYES_MCP_TOKEN`, senão um novo | token de acesso, com pelo menos 16 caracteres |
| `--no-auth` | desligado | sem token; só permitido com um endereço de loopback. Nunca use com um túnel: o túnel encaminha para `127.0.0.1`, e qualquer pessoa com o endereço dele poderia usar o servidor |
| `--allow-origin ORIGEM` | só origens de loopback | uma origem de navegador a aceitar (repetível); as outras recebem 403 |

## Problemas comuns

- **O aplicativo diz que o servidor não iniciou.** Rode o comando `java ... --root ...` num
  terminal: os erros (caminho errado, pasta `lib/` ausente, Java antigo) aparecem no stderr.
- **`path_not_allowed`.** O arquivo está fora das pastas `--root`. Mova o arquivo ou acrescente
  outra `--root`.
- **`401` por HTTP.** O token falta ou está errado: o cabeçalho deve ser exatamente
  `Authorization: Bearer <token>`.
- **`403` por HTTP.** A requisição veio de uma página de outro site (cabeçalho `Origin`). Acrescente
  essa origem com `--allow-origin` se confiar nela.
- **`timeout`.** A rede é grande demais para o limite de tempo (`--timeout-seconds`, 30 por padrão).

Mais detalhes, a lista de ferramentas e as opções de limite estão na
[página em inglês](../developer/mcp-server.md).
