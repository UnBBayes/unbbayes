# Usar o UnBBayes a partir de um chat com IA (servidor MCP)

O **servidor MCP do UnBBayes** deixa um aplicativo de IA que fala o
[Model Context Protocol](https://modelcontextprotocol.io) (Claude Desktop, Claude Code, assistentes
de IDE, agentes) montar e consultar redes bayesianas com o UnBBayes. Quando uma pergunta precisa de
uma probabilidade ("deu positivo no exame; qual a chance da doença?"), o modelo cria ou abre uma
rede, entra com as evidências e cita os números que o UnBBayes calcula, em vez de adivinhá-los.

Ele roda no seu computador, lê e grava arquivos só nas pastas que você indicar e não envia nada
para lugar nenhum. Esta página mostra como instalar e registrar o servidor e explica as duas
ferramentas para montar e conferir uma rede inteira. Compilar a partir do código, as outras
ferramentas e mais soluções de problemas estão no guia em inglês,
[UnBBayes MCP server](../developer/mcp-server.md).

**Novo por aqui?** O [tutorial](tutorial-mcp.md) vai da instalação à sua primeira pergunta, e o
[guia do usuário](guia-mcp.md) cobre cada ferramenta, configuração e limite. Esta página é a de instalação e
referência.

## Novidades da 1.3.0

Duas ferramentas novas (38 ao todo), e o núcleo 4.51.0 do UnBBayes dentro dos arquivos para baixar.

- **`bounds`: quão certa é a resposta?** Quando os números de uma tabela foram informados com intervalos ("entre 0,85
  e 0,95"), ela dá a menor e a maior probabilidade de cada estado, e diz se são exatas ou um intervalo externo. O
  [passo 9 do tutorial](tutorial-mcp.md#9-quão-certa-é-a-resposta-intervalos-e-limites) tem um exemplo.
- **`layout_network`: um desenho arrumado num passo.** Organiza a rede em camadas, causas acima dos efeitos, para o
  arquivo ficar legível quando você o abre na janela do UnBBayes. `undo` devolve cada nó ao seu lugar
  ([passo 10](tutorial-mcp.md#10-um-desenho-arrumado)).
- **Uma tabela que ninguém preencheu não é mais esquecida.** Depois de salvar e reabrir uma rede, a 1.2.3 dizia que todas as
  tabelas estavam preenchidas e dava os números padrão, meio a meio, sem aviso. Agora `open_network` cita essas tabelas e
  `query` avisa.
- **Os nomes de rede podem ter espaços e acentos,** como "Triagem do câncer", em `new_network` e `create_network`.
- **`set_cpt` e `suggest_cpt` aceitam uma lista única de números,** linha após linha. Antes, uma tabela com pais
  precisava de uma lista por linha, e a chamada falhava sem isso.
- **Cabem redes maiores.** Uma ordem de eliminação melhor faz tabelas menores: uma grade de 15 por 15, que a 1.2.3 recusava
  por ser grande demais, agora compila em cerca de meio segundo.
- **Arquivos:** arquivos `.net` com números como `0.000e+00` abrem, e um arquivo `.dne` que não é uma rede é recusado com o
  motivo, em vez de abrir como uma rede vazia.

## Novidades da 1.2.3

Uma correção: as ferramentas do servidor são as mesmas da 1.2.2 (36).

- **Os nós que o servidor posiciona por padrão não se sobrepõem mais.** `add_node` sem `x` e `y`, `create_network` e
  `bayes_update` agora afastam os nós 300 px na horizontal e 254 px na vertical, o bastante para um cartão de
  crença (250 px de largura) depois de compilar a rede. Antes eram 160 px e o cartão de um segundo teste cobria o
  do primeiro. As posições dadas com `x` e `y` não mudam. O próprio servidor posiciona os nós, então a correção não espera uma versão nova do núcleo.

## Novidades da 1.2.2

Uma correção: as ferramentas do servidor são as mesmas da 1.2.1 (36).

- **`create_network` funciona no Claude Desktop.** O resultado dele não falha mais no esquema de saída que o Claude
  Desktop confere: `defaultTables` volta a listar os nomes dos nós, como o esquema diz, e o novo
  `defaultTableReasons` diz por que cada tabela ficou no padrão. Um `create_network` que falha deixa a rede aberta
  como estava.
- **As redes da galeria abrem pelo nome na extensão.** `child`, `hailfinder`, `insurance`, `sachs` e `win95pts`
  vêm junto, só para leitura, com a atribuição, e abrem pelo nome, com ou sem `.net` (`insurance` basta). Quando um arquivo não abre, o erro cita a pasta de redes e as redes
  incluídas e diz para copiar o arquivo para a pasta de redes.
- **O job de publicação roda numa tag de versão.** A condição dele não pula mais tags no estilo `mcp-v1.2.1`.

## Novidades da 1.2.1

Uma versão pequena: as ferramentas do servidor são as mesmas da 1.2.0 (36).

- **`unbbayes-mcp --version`** mostra a versão do servidor e termina, e uma opção digitada errado é citada no erro
  (`unknown option: --x`) em vez de "missing value after".
- **Todos os downloads estão na página da versão.** Os zips com Java próprio para Linux, Windows e macOS com Intel
  foram anexados, com o `SHA256SUMS`, como o de Apple silicon. Faltavam na página da 1.2.0 e foram acrescentados lá
  também (`SHA256SUMS-platforms`).
- **Uma demonstração com uma rede da galeria.** [Faça uma pergunta a uma rede da galeria pelo Claude](../pt/tutorial-mcp-galeria.md)
  abre a rede Insurance, lança o acidente grave de um adolescente e confere a resposta com o pgmpy.
- **Listagem em registros, preparada.** A entrada do registro oficial de servidores MCP está no repositório; nada é
  listado até o dono aprovar.

## Novidades da 1.2.0

O UnBBayes agora funciona também no ChatGPT e no claude.ai. O comportamento do servidor é o mesmo da 1.1.0.

- **Clientes remotos, testados ao vivo.** A [seção 5 do guia em inglês](../developer/mcp-server.md#5-over-http-chatgpt-claudeai-and-other-remote-clients)
  diz o que cada aplicativo pede. O claude.ai reconhece o login por *chave de API* e envia o seu token como
  `Authorization: Bearer`; o formulário de servidor MCP personalizado do ChatGPT oferece só *Sem autenticação* ou OAuth.
  O [guia do usuário](guia-mcp.md) tem os passos e as telas.
- **O teste de escolha de ferramenta terminou.** Com a 1.1.0 publicada, o Claude Code chama o UnBBayes em 119 de 120
  execuções em que deveria e em nenhuma das 60 em que não deveria; à mão, no Claude Desktop, 8 de 8 e 0 de 4
  (`mcp/eval/tool-selection/results/SUMMARY.md`).

## Novidades da 1.1.0

Um assistente agora recorre ao UnBBayes por conta própria, e diz o que usou.

- **Ele escolhe o UnBBayes para perguntas de probabilidade.** A descrição de cada ferramenta começa dizendo quando usá-la,
  e as instruções do servidor apontam o caminho mais curto. Uma ferramenta nova, `bayes_update`, responde à pergunta
  "taxa base, teste, resultado" em uma chamada (agora são 36 ferramentas).
- **Pontos de partida prontos.** Clientes que mostram os prompts do MCP (o menu "+" do Claude Desktop) oferecem
  *build_network*, *explain_belief* e *compare_decisions*.
- **Resultados com formato declarado.** Toda ferramenta lista um `outputSchema`, e uma evidência pode ser uma meta da
  regra de Jeffrey, `{"soft": [0.7, 0.3]}`.
- **Menos jeitos de travar.** Um agente Java em `JAVA_TOOL_OPTIONS` não aparece mais como "sem Java 17"; `"network": null`
  vale como a última rede; a extensão do Claude Desktop tem o ícone do UnBBayes; os tokens de `--http` são conferidos
  (ao menos 8 caracteres diferentes, ASCII imprimível).
- **Testado com um modelo local.** `mcp/eval/ollama-e2e/` roda o zip com um modelo do Ollama (veja abaixo).

Cada mudança, com a sua issue: [histórico de mudanças](https://github.com/UnBBayes/unbbayes/blob/main/mcp/CHANGELOG.md) (em inglês).

## 1. Baixe

A versão `mcp-v1.0.0` e as seguintes, na [página de releases](https://github.com/UnBBayes/unbbayes/releases),
têm estes arquivos zip:

> **Situação (12/12/2026):** a `mcp-v1.0.0` está publicada com estes arquivos, conferidos com o `SHA256SUMS`.

| Arquivo | Para | Precisa de Java? |
|---|---|---|
| `unbbayes-mcp-<versão>-macos-aarch64.zip` | Mac com Apple silicon (M1 em diante) | não, o Java vem junto |
| `unbbayes-mcp-<versão>-macos-x64.zip` | Mac com Intel | não |
| `unbbayes-mcp-<versão>-linux-x64.zip` | Linux, 64 bits Intel/AMD | não |
| `unbbayes-mcp-<versão>-windows-x64.zip` | Windows, 64 bits | não |
| `unbbayes-mcp-<versão>.zip` | qualquer sistema com Java 17 ou mais novo | sim |

Descompacte numa pasta que vai ficar (por exemplo `~/Applications/unbbayes-mcp` ou
`C:\Program Files\unbbayes-mcp`). A pasta tem o lançador (`unbbayes-mcp` no macOS e no Linux,
`unbbayes-mcp.cmd` no Windows), o servidor (`unbbayes-mcp.jar` e `lib/`), um `README.txt` e,
nos zips de cada sistema, `runtime/`, o Java em que o servidor roda. Confira se ele inicia:

```sh
~/Applications/unbbayes-mcp/unbbayes-mcp --help
~/Applications/unbbayes-mcp/unbbayes-mcp --version   # mostra a versão (1.2.1 ou mais nova), por exemplo "unbbayes-mcp 1.2.1"
```

Uma opção digitada errado aparece no erro (`unknown option: --x`), seguida do mesmo texto de ajuda.

No macOS, se o sistema recusar executar o lançador porque ele veio da internet, rode uma vez
`xattr -dr com.apple.quarantine ~/Applications/unbbayes-mcp`.

Para usar o zip que precisa de Java, instale o Java 17 ou mais novo (por exemplo o
[Temurin](https://adoptium.net)). O lançador procura o Java em `UNBBAYES_JAVA`, na pasta
`runtime/` ao lado dele, em `JAVA_HOME`, nos lugares de instalação comuns e no `PATH`, nessa ordem.

## 2. Escolha uma pasta para as redes

O servidor só abre e salva arquivos dentro das pastas que você indicar com `--root`. Crie uma,
por exemplo `~/redes-bayesianas`, e copie para ela as redes que quiser usar.

## 3. Registre o servidor no seu aplicativo

**Claude Code.** Use caminhos absolutos:

```sh
claude mcp add unbbayes -- ~/Applications/unbbayes-mcp/unbbayes-mcp --root ~/redes-bayesianas
```

No Windows: `claude mcp add unbbayes -- C:\caminho\para\unbbayes-mcp\unbbayes-mcp.cmd --root C:\Users\voce\redes-bayesianas`.

**Claude Desktop.** Abra **Settings → Developer → Edit Config**, que abre o arquivo
`claude_desktop_config.json`, e acrescente:

```json
{
  "mcpServers": {
    "unbbayes": {
      "command": "/Users/voce/Applications/unbbayes-mcp/unbbayes-mcp",
      "args": ["--root", "/Users/voce/redes-bayesianas"]
    }
  }
}
```

No Windows, `"command"` é o arquivo `.cmd`, com as barras invertidas dobradas no JSON
(`"C:\\Program Files\\unbbayes-mcp\\unbbayes-mcp.cmd"`). Depois, reinicie o Claude Desktop.

O Claude Desktop também instala o servidor como extensão (arquivo `.mcpb`), com um clique; veja a
[página em inglês](../developer/mcp-server.md). A extensão usa por padrão a pasta
`~/Documents/UnBBayes` (o servidor a cria na primeira vez), e não toda a pasta Documentos. Para
mudar, vá em Configurações → Extensões → UnBBayes → **Networks folder**. Ao lado há a chave
**Read-only**.

Acrescente `--read-only` aos argumentos se o modelo só puder abrir e consultar redes, nunca
editá-las ou salvá-las.

**Ollama (modelos no seu computador).** O Ollama em si não é um cliente MCP: escolha um que seja (por
exemplo o `ollmcp`, de código aberto, ou o Open WebUI; veja a documentação deles para o ajuste que
adiciona um servidor) e dê a ele o mesmo comando acima; não testamos esses aplicativos, só o script abaixo. O modelo precisa aceitar chamada de
ferramentas. Conferimos o download com um script pequeno, `mcp/eval/ollama-e2e/run_ollama.py` no
código: ele inicia o servidor descompactado, oferece as ferramentas a um modelo do Ollama, executa as
chamadas que o modelo pede e confere se a resposta cita os 5% que o UnBBayes calcula para
P(T = yes | A = yes) em `asia.net`:

```bash
python3 mcp/eval/ollama-e2e/run_ollama.py --server /caminho/para/unbbayes-mcp-1.0.0/unbbayes-mcp --model qwen3:8b
```

O que vimos (Ollama num Mac, temperatura 0; `qwen3:8b` duas vezes, os outros uma): `qwen3:8b` e `gpt-oss:20b` abrem a
rede, fazem a consulta e citam 0,05. O `llama3.2` (3B) abriu a rede, mas pulou a consulta e respondeu
0,5, que está errado: modelos pequenos costumam pular as ferramentas; para números que importam use um
modelo maior, ou procure a chamada `query` no registro de ferramentas do aplicativo.

## 4. Pergunte

O Claude decide quando chamar uma ferramenta e pode responder uma pergunta de probabilidade só com
o que ele sabe, sem usar o UnBBayes. Para que ele use o UnBBayes, peça ("use o UnBBayes"), ou
acrescente esta linha às suas preferências do Claude ou às instruções de um projeto: *Para perguntas
de probabilidade, use as ferramentas do UnBBayes.*

Algumas ideias:

- "1% das pessoas têm a doença. O exame detecta 90% dos casos e dá falso positivo em 5%. Meu
  exame deu positivo: qual a chance de eu ter a doença? Monte a rede no UnBBayes." (cerca de 15,4%)
- "Abra asia.net. Qual a probabilidade de tuberculose para quem visitou a Ásia?" (5%)
- "Salve a rede como doenca.net." Depois abra o arquivo no editor do UnBBayes.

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
  - `defaultTables`: os nomes dos nós sem `cpt` (ou cuja tabela não pôde ser ligada aos pais); as tabelas deles ficam
    uniformes. `defaultTableReasons` diz o porquê, nó a nó.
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

## 5. Por HTTP: ChatGPT, claude.ai e outros aplicativos remotos

Alguns aplicativos não iniciam um programa no seu computador: eles se conectam a um endereço. O
ChatGPT ("Add custom MCP server") e os conectores personalizados do claude.ai funcionam assim.
Para eles, inicie o servidor com `--http`: ele passa a atender o transporte Streamable HTTP do MCP
em `http://127.0.0.1:PORTA/mcp`, em vez do stdio.

```sh
export UNBBAYES_MCP_TOKEN="$(openssl rand -hex 24)"   # um token longo e aleatório; guarde em segredo
~/Applications/unbbayes-mcp/unbbayes-mcp --root ~/redes-bayesianas --http 8765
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

## Aprender com dados

`load_data`, `learn_network` e `fit_cpts` precisam do plug-in UnBBayes Learning. O servidor as oferece quando o jar dele está no
class path. Sem ele, elas não aparecem na lista de ferramentas, e as instruções do servidor dizem o motivo ao assistente.

**Os arquivos para baixar já o trazem a partir da 1.4.0:** cada zip e a extensão do Claude Desktop têm o
`lib/unbbayes.learning.jar`, e não há nada a configurar. Um servidor compilado do código-fonte não o tem. Acrescente-o à pasta
`lib` da compilação (o comando baixa o plug-in publicado e confere o SHA-256) e inicie o servidor como sempre:

```sh
tools/release/mcp/add-learning.sh mcp/target/lib
```

À mão, pegue `unbbayes.learning-1.17.0-dist.zip` na
[página da versão](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v1.17.0) e salve o
`unbbayes.learning-1.17.0.jar` dele como `unbbayes.learning.jar` na pasta `lib` ao lado do `unbbayes-mcp.jar`. O nome
importa: o `unbbayes-mcp.jar` procura esse arquivo. Para ficar sem as ferramentas de aprendizado, apague-o.

O [passo 11 do tutorial](tutorial-mcp.md#11-aprenda-com-dados) tem um exemplo.

## Se não funcionar

- **O aplicativo diz que o servidor não iniciou.** Rode o mesmo comando (o lançador com
  `--root ...`) num terminal: os erros (caminho errado, pasta `lib/` faltando, Java antigo)
  aparecem na saída de erro.
- **`no Java 17 or later found`.** Você baixou o zip que precisa de Java: instale um, defina
  `UNBBAYES_JAVA`, ou baixe o zip do seu sistema, que já traz o Java.
- **`path_not_allowed`.** O arquivo está fora das pastas `--root`. Mova-o para dentro ou
  acrescente outro `--root`.
- **`401` por HTTP.** O token falta ou está errado: o cabeçalho deve ser exatamente
  `Authorization: Bearer <token>`.
- **`403` por HTTP.** A requisição veio de uma página de outro site (cabeçalho `Origin`).
  Acrescente essa origem com `--allow-origin` se confiar nela.
- **`timeout`.** A rede é grande demais para o limite de tempo (`--timeout-seconds`, 30 por padrão).
  `learn_network` e `fit_cpts` (oferecidas quando o aprendizado está instalado) têm limite próprio,
  `--learn-timeout-seconds` (120 por padrão); passado o limite, a rede continua aberta e sem mudanças.
