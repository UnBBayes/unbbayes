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
