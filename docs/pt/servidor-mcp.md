# Usar o UnBBayes a partir de um LLM (servidor MCP)

O servidor MCP do UnBBayes deixa um aplicativo de LLM que fala o
[Model Context Protocol](https://modelcontextprotocol.io) (Claude Code, Claude Desktop,
assistentes de IDE, agentes) criar e consultar redes bayesianas com o UnBBayes. Quando uma
pergunta precisa de uma probabilidade ("deu positivo no exame; qual a chance da doença?"), o
modelo cria ou abre uma rede, entra com as evidências e cita os números que o UnBBayes calcula,
em vez de adivinhá-los.

Ele roda no seu computador, lê e grava arquivos só nas pastas que você indicar e não envia nada
para lugar nenhum. Detalhes técnicos, ferramentas e solução de problemas estão na
[página em inglês](../developer/mcp-server.md).

## 1. Baixe

Cada versão na [página de releases](https://github.com/UnBBayes/unbbayes/releases) tem estes
arquivos zip:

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
```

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
[página em inglês](../developer/mcp-server.md).

Acrescente `--read-only` aos argumentos se o modelo só puder abrir e consultar redes, nunca
editá-las ou salvá-las.

## 4. Pergunte

Algumas ideias:

- "1% das pessoas têm a doença. O exame detecta 90% dos casos e dá falso positivo em 5%. Meu
  exame deu positivo: qual a chance de eu ter a doença? Monte a rede no UnBBayes." (cerca de 15,4%)
- "Abra asia.net. Qual a probabilidade de tuberculose para quem visitou a Ásia?" (5%)
- "Salve a rede como doenca.net." Depois abra o arquivo no editor do UnBBayes.

## Se não funcionar

- **O aplicativo diz que o servidor não iniciou.** Rode o mesmo comando (o lançador com
  `--root ...`) num terminal: os erros (caminho errado, pasta `lib/` faltando, Java antigo)
  aparecem na saída de erro.
- **`no Java 17 or later found`.** Você baixou o zip que precisa de Java: instale um, defina
  `UNBBAYES_JAVA`, ou baixe o zip do seu sistema, que já traz o Java.
- **`path_not_allowed`.** O arquivo está fora das pastas `--root`. Mova-o para dentro ou
  acrescente outro `--root`.
