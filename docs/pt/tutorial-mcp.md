# Peça ao Claude probabilidades exatas com o UnBBayes

Este tutorial leva você do zero a uma instalação em que um assistente de IA (Claude Desktop ou Claude
Code) monta, abre, salva e consulta redes bayesianas com o UnBBayes e cita os números que o UnBBayes
calcula, em vez de chutá-los. Leva cerca de trinta minutos. O [guia do usuário](guia-mcp.md) descreve cada
ferramenta, configuração e limite; a [página de instalação](servidor-mcp.md) tem a referência completa.

*In English: [Ask Claude for exact probabilities with UnBBayes](../tutorials/mcp.md).*

!!! note "Como as imagens foram feitas"
    As duas imagens do Claude Desktop são conversas reais. As transcrições do Claude Code são execuções
    reais do servidor 1.0.0 (respostas longas foram encurtadas; nada mais foi editado). As imagens do
    UnBBayes são as redes salvas abertas no editor desktop.

## 1. Instale

O servidor roda no seu computador e lê e grava arquivos só numa pasta. Escolha **uma** das três formas
abaixo. Cada uma termina com uma verificação que você enxerga.

### A. O zip com Java dentro (qualquer assistente que fale MCP)

1. Abra a [página de versões](https://github.com/UnBBayes/unbbayes/releases) e baixe o zip do seu sistema:
   `unbbayes-mcp-<versão>-macos-aarch64.zip` (Mac com Apple silicon), `-macos-x64.zip` (Mac Intel),
   `-linux-x64.zip` ou `-windows-x64.zip`. Eles trazem o próprio Java.
2. Descompacte numa pasta que vai ficar, por exemplo `~/Applications/unbbayes-mcp`.
3. No Mac, se o sistema se recusar a rodá-lo porque veio da internet, execute uma vez:

    ```sh
    xattr -dr com.apple.quarantine ~/Applications/unbbayes-mcp
    ```

4. Confira que ele inicia:

    ```sh
    ~/Applications/unbbayes-mcp/unbbayes-mcp --help
    ```

    Você deve ver o texto de uso, começando por `usage: java -Djava.awt.headless=true -jar unbbayes-mcp.jar --root DIR`.

### B. A extensão do Claude Desktop (um clique)

1. Instale o **Java 17 ou posterior** (o [Temurin](https://adoptium.net) é uma boa escolha). A extensão não
   traz Java.
2. Baixe `unbbayes-mcp-<versão>.mcpb` na página de versões e abra o arquivo (duplo clique). O Claude Desktop
   mostra uma janela de instalação com o nome, o ícone e a versão do UnBBayes; confirme.
3. Não há pasta para escolher. A extensão usa **`~/Documents/UnBBayes`** e a cria na primeira vez que
   inicia, de modo que o assistente enxerga só essa pasta, e não o resto de Documentos. Para mudar, abra
   Settings → Extensions → UnBBayes → **Networks folder**. A chave **Read-only**, ao lado, impede o assistente
   de alterar ou salvar qualquer rede.
4. Comece uma conversa nova. O UnBBayes deve aparecer entre as ferramentas da conversa.

### C. Claude Code

Com o zip de A descompactado, registre o lançador e dê a ele uma pasta para as suas redes:

```sh
mkdir -p ~/Documents/UnBBayes
claude mcp add unbbayes -- ~/Applications/unbbayes-mcp/unbbayes-mcp --root ~/Documents/UnBBayes
```

Inicie o `claude` e digite `/mcp`: o `unbbayes` deve aparecer como conectado.

!!! tip "Alguns exemplos para abrir"
    Copie [`asia.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/asia.net) e
    [`oil-wildcatter.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/oil-wildcatter.net)
    da pasta `examples/` do repositório para a sua pasta de redes. Os passos 3 e 6 os usam.

## 2. Sua primeira pergunta

Faça uma pergunta de probabilidade e peça o UnBBayes pelo nome. (Por que pelo nome? Veja o
[passo 7](#7-garanta-que-o-claude-use-o-unbbayes).)

> 1% das mulheres rastreadas têm câncer de mama. A mamografia detecta 80% dos cânceres e dá falso
> positivo em 9,6% das mulheres sem câncer. Uma mulher tem resultado positivo. Qual a chance de ela ter
> câncer? Use o UnBBayes.

Esta é uma resposta real do Claude Code (a conversa foi em inglês). As linhas com `[tool]` são as chamadas
ao UnBBayes:

```text
[tool] create_network {"name": "Mammography", "nodes": [{"name": "Cancer", "states": ["yes", "no"], ...}, {"name": "Mammogram", ...}]}
[tool] query {"evidence": {"Mammogram": "positive"}, "targets": ["Cancer"]}

There's about a 7.8% chance she has cancer. UnBBayes gives P(Cancer = yes | Mammogram = positive) = 0.0776.

I built a two-node network in UnBBayes (Cancer → Mammogram) from your numbers. It passed the
network check with no problems.

  Cancer = yes: 0.07764 (about 7.8%)    Cancer = no: 0.92236
  P(positive mammogram) = 0.10304

The test is fairly accurate, but the result is still low because cancer is rare. Out of 1,000
women, about 8 of the 10 with cancer test positive. About 95 of the 990 without cancer also test
positive, so roughly 92% of positive results are false alarms.
```

(Em português: "cerca de 7,8% de chance de ter câncer"; das mil mulheres, 8 das 10 com câncer dão positivo e
cerca de 95 das 990 sem câncer também; ou seja, uns 92% dos positivos são alarmes falsos.)

A maioria das pessoas responde "uns 80%" ou "uns 75%". A resposta exata é 7,8%. É essa a ideia do servidor:
a conta é feita por inferência exata (o algoritmo da árvore de junção), não pelo modelo de linguagem.

No Claude Desktop a mesma conversa é assim. "Used UnBBayes" é a linha a procurar: significa que os números
vieram do servidor. Clique nela para ver as chamadas.

![Claude Desktop respondendo à pergunta das duas mamografias com o UnBBayes: 7,76% após um teste positivo, 41,2% após dois](../assets/mcp-tutorial/claude-desktop/mammogram-with-unbbayes.png)

### Um segundo resultado, e um do qual você não tem certeza

Para este tipo de pergunta há um caminho mais curto do que montar uma rede: `bayes_update` (a partir do MCP 1.1.0) recebe a taxa
base e uma entrada para cada resultado de exame. Continue na mesma conversa:

> Uma segunda mamografia também deu positivo. Qual a chance de câncer agora? Depois, suponha que a segunda imagem é difícil de
> ler, e que temos só 70% de certeza de que ela é positiva. Use o UnBBayes.

As chamadas para as duas partes:

```text
[tool] bayes_update {"prior": 0.01, "hypothesis": "Cancer", "results": [{"name": "Mammogram", "sensitivity": 0.8, "false_positive_rate": 0.096, "result": "positive"}, {"name": "Second", "sensitivity": 0.8, "false_positive_rate": 0.096, "result": "positive"}]}
[tool] set_evidence {"evidence": {"Second": {"soft": [0.7, 0.3]}}}
[tool] query {"targets": ["Cancer"]}
```

`bayes_update` responde com a chance depois de cada resultado:

| O que sabemos | Chance de câncer |
|---|---:|
| A taxa base | 1% |
| A primeira mamografia deu positivo | 7,764% |
| A segunda também deu positivo | 41,23% |
| Temos 70% de certeza de que a segunda deu positivo | 29,41% |

A última linha vem de `set_evidence` e `query`. `soft` dá a probabilidade com que um achado deve ficar, aqui 70% positivo e 30%
negativo (regra de Jeffrey). Na rede que `bayes_update` monta, um resultado positivo é o estado `yes`. Com vários nós assim,
cada um fica com os seus números, e o resto da rede muda o mínimo possível. As outras evidências são usadas primeiro. Se isso levar mais de 20 segundos em uma
rede grande, a chamada para com `timeout` e não muda nada.

- **Dê você mesmo todos os números:** a taxa base e, de cada exame, a sensibilidade e a taxa de falsos positivos. Se faltar
  algum, o assistente deve perguntar.
- **A resposta diz o que supõe:** os dois exames são independentes, dado que ela tem câncer ou não.

!!! success "Conferido por um teste"
    O `McpTutorialBayesUpdateStepTest` executa as chamadas acima e compara os resultados com a tabela, em inglês e em
    português.

## 3. Abra uma rede existente

Pergunte sobre uma rede que você já tem (ela precisa estar dentro da sua pasta de redes):

> Use o UnBBayes: abra asia.net. Qual a probabilidade de tuberculose para quem visitou a Ásia, e como ela
> muda se o raio X também der positivo?

```text
[tool] open_network {"path": "asia.net"}
[tool] query {"targets": ["T"]}
[tool] query {"targets": ["T"], "evidence": {"A": "yes"}}
[tool] query {"targets": ["T"], "evidence": {"A": "yes", "X": "yes"}}

  Evidence                       P(Tuberculosis = yes)
  None (baseline)                1.04%
  Visited Asia                   5.0%
  Visited Asia + positive X-ray  33.8%
```

Visitar a Ásia torna a tuberculose uns 5 vezes mais provável que a linha de base; um raio X positivo a
multiplica por mais 7, para cerca de 34%. Ela fica bem abaixo de 50% porque o câncer de pulmão também explica
um raio X positivo.

Para ver a mesma rede você mesmo, abra `asia.net` no [editor do UnBBayes](../get-started/install.md), compile e
informe *Visit to Asia = yes* e *Positive X-ray? = yes* na árvore de evidências. Os números batem com a tabela
(a imagem informa só o raio X, `X = yes`, então a tuberculose aparece com 9,2%).

![asia.net no UnBBayes: a rede compilada com X = yes informado](../assets/mcp-tutorial-pt/asia/light/03-evidence.png#only-light)
![asia.net no UnBBayes: a rede compilada com X = yes informado](../assets/mcp-tutorial-pt/asia/dark/03-evidence.png#only-dark)

## 4. Monte uma rede

Você não precisa de um arquivo para começar. Descreva a situação e dê os seus números. O assistente usa
`new_network`, `add_node`, `add_edge` e `set_cpt` (ou `create_network`, que faz tudo numa chamada), depois
compila e consulta. Esta é a mesma pergunta da mamografia, com dois testes, como chamadas de ferramenta:

| Passo | Ferramenta | O que faz |
|---|---|---|
| 1 | `new_network` `{"name": "Mammogram_Screening"}` | uma rede vazia |
| 2 | `add_node` ×3 | `Cancer` (yes, no), `Mammogram1` e `Mammogram2` (positive, negative) |
| 3 | `add_edge` ×2 | `Cancer → Mammogram1`, `Cancer → Mammogram2` |
| 4 | `set_cpt` ×3 | o prior de 1% e a tabela 80% / 9,6% de cada teste |
| 5 | `move_node` ×3 (opcional) | arruma os nós na tela |
| 6 | `compile` | "Compiled Mammogram_Screening: 3 nodes in 2 cliques." |
| 7 | `set_evidence` + `query` | `P(Cancer \| Mammogram1 = positive) = yes 0.07764`; com os dois: `yes 0.412269` |

A rede declara uma hipótese: dado o câncer, os dois testes são independentes. Se dois exames do mesmo corpo
não forem, a segunda resposta é menor. Um bom assistente diz isso, e o Claude disse na conversa acima (ofereceu
uma causa comum, como a densidade da mama).

!!! warning "Números que você não deu"
    O assistente deve pedir as probabilidades que não tem. Uma tabela que ele deixou no padrão é sinalizada em
    toda resposta ("still defaults"), então você sabe quando os números ainda não são seus.

## 5. Salve e abra de novo

> Salve para uso futuro.

O assistente chama `save_network` e o arquivo vai para a sua pasta de redes (na extensão,
`~/Documents/UnBBayes`). Depois, numa conversa nova ou mais tarde:

> Pode abrir a partir do arquivo e testar de novo?

![Claude Desktop salvando Mammogram_Screening.net e reabrindo com as mesmas respostas](../assets/mcp-tutorial/claude-desktop/save-and-reopen.png)

O arquivo é um `.net` comum do Hugin. Abra-o no editor desktop do UnBBayes, com a evidência
`Mammogram1 = positive` e `Mammogram2 = positive`, e você vê os mesmos 41,2%:

![A rede Mammogram_Screening salva, no UnBBayes, compilada, com os dois testes positivos](../assets/mcp-tutorial-pt/mammogram/light/03-evidence.png#only-light)
![A rede Mammogram_Screening salva, no UnBBayes, compilada, com os dois testes positivos](../assets/mcp-tutorial-pt/mammogram/dark/03-evidence.png#only-dark)

Se você pedir ao assistente que registre de onde vieram os números, ele salva um arquivo `.provenance.json` ao
lado da rede.

## 6. Uma decisão: o petroleiro

Um diagrama de influência tem decisões e utilidades além de chances. Abra `oil-wildcatter.net` e pergunte o
que fazer:

> Use o UnBBayes: abra oil-wildcatter.net. O petroleiro deve pagar o teste sísmico e, se o resultado for uma
> estrutura difusa, o que ele deve fazer?

```text
[tool] open_network {"path": "oil-wildcatter.net"}
[tool] expected_utilities {}
[tool] expected_utilities {"evidence": {"Test": "yes", "Seismic": "diffuse"}}

  Test?   Expected utility            Drill, after a diffuse result   Expected utility
  Yes     22.5                        Yes                             -40.49
  No      20.0                        No                              -10.00
```

Sim, vale pagar o teste: ele sai 2,5 na frente, já descontado o custo de 10. Se o resultado for difuso, ele não
deve perfurar: perfurar perde cerca de 30,5 a mais, em média, do que desistir.

No editor desktop a mesma rede mostra os nós de decisão e de utilidade. Informe *Test = yes* e
*Seismic = diffuse* e as utilidades esperadas da decisão Drill são as de cima.

![oil-wildcatter.net no UnBBayes com Test = yes e Seismic = diffuse](../assets/mcp-tutorial-pt/oil/light/03-evidence.png#only-light)
![oil-wildcatter.net no UnBBayes com Test = yes e Seismic = diffuse](../assets/mcp-tutorial-pt/oil/dark/03-evidence.png#only-dark)

Uma observação: enquanto uma decisão está em aberto, todas as probabilidades são as que você teria se a opção tivesse
sido sorteada, todas com a mesma chance, e você não soubesse qual saiu. A resposta avisa isso.

## 7. Garanta que o Claude use o UnBBayes

O Claude decide quando chamar uma ferramenta. Numa pergunta que ele acha que sabe responder, ele pode
responder de cabeça e **não** chamar nada, e então os números não são do UnBBayes. (Num teste da extensão no
Claude Desktop, o Claude respondeu a pergunta da mamografia com a própria conta e sem chamadas; ao pedir "with
UnBBayes", ele usou o servidor.) Três formas de tornar isso confiável:

- **Instale a skill** (abaixo). É a melhor forma no Claude Desktop.
- **Peça:** termine a pergunta com "use o UnBBayes".
- **Diga uma vez, para todas as conversas:** acrescente esta linha às suas preferências do Claude, ou às
  instruções de um projeto:

    > Para perguntas de probabilidade, use as ferramentas do UnBBayes.

Confira sempre: a resposta deve mostrar "Used UnBBayes" no Claude Desktop, ou linhas `[tool]` no Claude Code.
A partir do MCP 1.4.0, o servidor também pode manter um [registro de chamadas](guia-mcp.md#configurações). No Claude Desktop,
abra Settings → Extensions → UnBBayes e escreva `~/Documents/unbbayes-calls.jsonl` em *Call log file*. Faça a sua pergunta e
abra esse arquivo: ele tem uma linha para cada ferramenta que o Claude chamou. Um arquivo vazio quer dizer que os números não
são do UnBBayes.

### Instale a skill

Uma skill é um pequeno conjunto de instruções que o Claude carrega quando uma pergunta combina com ela. A `unbbayes-probability`
leva ao UnBBayes as perguntas sobre taxas base, exames, riscos e decisões, mesmo quando você não o cita.

1. Baixe `unbbayes-probability-skill.zip` na [página de versões](https://github.com/UnBBayes/unbbayes/releases). Ele fica ao lado
   da extensão.
2. No Claude Desktop, abra Configurações → Recursos → Skills → **Enviar skill** e escolha o zip.
3. Comece uma conversa nova e faça a pergunta do passo 2 sem as palavras "Use o UnBBayes". A resposta deve mostrar "Used UnBBayes".

No nosso teste do UnBBayes 1.1 com a skill, o Claude Desktop chamou o UnBBayes nas 8 perguntas que precisavam de uma
probabilidade e em nenhuma das 4 que não precisavam. Os resultados estão no
[guia do usuário](guia-mcp.md#o-assistente-usa-o-unbbayes-sozinho).

### Comece por um pedido pronto

O servidor também oferece três prompts: pedidos já escritos, em que você só preenche as lacunas. Eles mandam o assistente tirar
todos os números do UnBBayes e perguntar a você os que faltarem. O texto deles é em inglês; você pode preencher em português.

| Prompt | O que você dá | O que você recebe |
|---|---|---|
| `build_network` | uma descrição da situação | as variáveis e os arcos para corrigir primeiro, depois a rede e a resposta |
| `explain_belief` | uma rede e um nó | qual achado mudou a probabilidade do nó, e quanto |
| `compare_decisions` | uma rede com uma decisão e, se houver, evidências | as escolhas, da melhor para a pior, com e sem as evidências |

- **Claude Desktop:** eles ficam no menu **+** da conversa, em UnBBayes.
- **Claude Code:** digite `/mcp__unbbayes__` e escolha um. Para a rede do [passo 6](#6-uma-decisão-o-petroleiro):

    ```text
    /mcp__unbbayes__compare_decisions oil-wildcatter.net
    ```

    A resposta deve ordenar as escolhas pelas utilidades esperadas do passo 6: 22,5 com o teste sísmico e 20,0 sem ele.

## 8. A partir do ChatGPT e do claude.ai

O Claude Desktop e o Claude Code iniciam o UnBBayes no seu computador. O ChatGPT e o claude.ai se conectam a um
endereço da web, então você roda o servidor em modo HTTP e coloca um túnel na frente. A mesma pergunta, "Um exame de
triagem para uma doença: 1% das pessoas examinadas a têm, o exame pega 90% dos casos e 9% das pessoas saudáveis dão
positivo. Alguém deu positivo. Qual a chance de ter a doença?", deu 9,1743% no ChatGPT (da rede `screening.net`) e
"cerca de 9,2% (0,0917)" no claude.ai, ambos do UnBBayes.

![O ChatGPT respondendo 9,1743% da ferramenta do UnBBayes](../assets/mcp-tunnel/chatgpt-answer.png)
![O claude.ai respondendo cerca de 9,2% com a linha da ferramenta do conector](../assets/mcp-tunnel/claudeai-answer.png)

Os dois foram testados ao vivo em 15/12/2026, com o UnBBayes MCP 1.1.0. As telas dos aplicativos mudam com frequência: se
alguma for diferente, procure os nomes de campo abaixo.

1. **Faça uma pasta só com as redes que quer compartilhar** e um token longo e aleatório:

    ```sh
    export UNBBAYES_MCP_TOKEN="$(openssl rand -hex 24)"
    mkdir -p ~/Documents/UnBBayes-compartilhado
    ~/Applications/unbbayes-mcp/unbbayes-mcp \
      --root ~/Documents/UnBBayes-compartilhado --read-only --http 8765
    ```

    Este é o lançador do zip do [passo 1](#1-instale). Deixe `--read-only` ligado, a menos que o assistente precise montar ou salvar redes.

2. **Inicie um túnel** para a porta 8765, em outro terminal. Qualquer um serve:

    ```sh
    cloudflared tunnel --url http://127.0.0.1:8765     # Cloudflare: mostra https://<aleatório>.trycloudflare.com
    ngrok http 8765                                    # ngrok: mostra https://<aleatório>.ngrok-free.app
    ```

    O endereço do seu servidor é a URL mostrada seguida de `/mcp`. Se o `cloudflared` responder `status 429`, os
    túneis rápidos gratuitos estão limitados por ora: espere, ou use uma conta gratuita da Cloudflare e um túnel
    nomeado (`cloudflared tunnel login`, `cloudflared tunnel create NOME`, depois
    `cloudflared tunnel run --url http://127.0.0.1:8765 NOME`, com um nome DNS no seu domínio).

3. **Adicione no aplicativo**, com o endereço do passo 2 e o token do passo 1:

    - **claude.ai:** Settings → Connectors → Add custom connector (você mesmo faz isso no aplicativo). Cole o
      endereço. O claude.ai detecta sozinho o método de entrada **API key**: cole só o token no campo *API key*
      (*Send as* já vem como `Authorization: Bearer`; nenhum cabeçalho extra). O Claude não deixa mudar a
      autenticação de um conector depois: para mudar, remova o conector e adicione de novo. Num chat novo, o
      conector fica em + → Plugins → Connectors; a resposta mostra "Used" e o nome do conector.

      ![O diálogo Add custom connector do claude.ai com o método API key detectado e o campo do token vazio (o endereço mostrado é o de exemplo usado no teste)](../assets/mcp-tunnel/claudeai-add-custom-connector.png)

    - **ChatGPT:** Plugins → Add → **Add custom MCP server** (visto numa conta Plus em 15/12/2026; a
      [página de ajuda](https://help.openai.com/en/articles/12584461-developer-mode-apps-and-full-mcp-connectors-in-chatgpt-beta)
      da OpenAI o documenta para Business, Enterprise e Edu). O formulário pede nome e descrição, depois uma
      **Connection**: *Server URL* (cole o endereço do passo 2) ou *Tunnel* (o túnel da própria OpenAI, que
      exige um ID de túnel e uma chave de API da OpenAI Platform e o programa `tunnel-client` da OpenAI, então dá
      mais trabalho que a rota da Cloudflare). Depois **Authentication**: *OAuth*, *No authentication* ou *OAuth
      or no authentication*. Não há campo para token fixo nem cabeçalho, e o modo HTTP do UnBBayes ainda não faz
      OAuth, então, para o ChatGPT, inicie o servidor sem o token (deixe de fora a linha do `export` e
      acrescente `--no-auth` ao comando) e escolha *No authentication*. Faça isso só num teste curto, com o modo somente leitura e uma pasta de redes de exemplo, e
      encerre o túnel logo depois: quem souber o endereço pode chamar as ferramentas enquanto ele estiver no ar.

      ![O formulário Add custom MCP server do ChatGPT: Server URL, No authentication](../assets/mcp-tunnel/chatgpt-add-custom-mcp-server.png)

4. **Faça uma pergunta**, como "Um exame de triagem tem 90% de sensibilidade e 91% de especificidade, e a
    condição atinge 1% das pessoas. Se alguém testa positivo, qual a chance de ter a condição?", e procure a
    chamada à ferramenta do UnBBayes na resposta.

    O que você deve ver: a resposta do ChatGPT vem com um cartão de resultado do UnBBayes, e a do claude.ai mostra
    "Used" e o nome do conector. A pergunta do teste citava o UnBBayes ("Use the screening.net network in UnBBayes"),
    então ela mostra que a conexão funciona e que os números vêm do UnBBayes; se um aplicativo escolhe o UnBBayes
    sozinho é outra pergunta, medida na [avaliação de seleção de ferramentas](https://github.com/UnBBayes/unbbayes/issues/1496).

5. **Ao terminar,** aperte Ctrl-C nos dois terminais. O túnel e o token deixam de funcionar.

Quem tiver o endereço e o token abre todas as redes da pasta, então compartilhe só o que quiser. Se o
aplicativo disser que não conecta, veja "`401` ou `403` por HTTP" em
[Problemas e soluções](guia-mcp.md#problemas-e-soluções), no guia do usuário.

## 9. Quão certa é a resposta? Intervalos e limites

Este passo precisa do MCP 1.3.0 ou mais novo. Os arquivos para baixar já trazem o núcleo do UnBBayes de que `bounds`
precisa (4.51.0).

Um número publicado muitas vezes vem como intervalo: "a sensibilidade fica entre 0,85 e 0,95". Quando o Claude
preenche uma tabela com `set_cpt`, ele pode registrar esse intervalo junto do número (`range`, com `source` e
`reference`), e `bounds` responde então com a menor e a maior probabilidade, sobre todas as escolhas de números
dentro dos intervalos. A pergunta:

> Use o UnBBayes. Uma doença atinge entre 0,5% e 2% das pessoas. O exame encontra entre 85% e 95% dos casos, e
> entre 3% e 8% das pessoas saudáveis dão positivo. Alguém deu positivo. Qual a chance de ter a doença, e quão
> certa é essa resposta?

As chamadas, e os números que o servidor devolve (o teste deste passo roda exatamente estas chamadas):

```text
[tool] new_network {"name": "DiseaseTest"}
[tool] add_node {"name": "Disease", "states": ["yes", "no"]}
[tool] add_node {"name": "Test", "states": ["positive", "negative"]}
[tool] add_edge {"from": "Disease", "to": "Test"}
[tool] set_cpt {"node": "Disease", "probabilities": [0.01, 0.99], "source": "literature", "reference": "prevalence study", "range": [0.005, 0.02]}
[tool] set_cpt {"node": "Test", "source": "literature", "reference": "test accuracy study", "rows": [{"given": {"Disease": "yes"}, "probabilities": [0.9, 0.1], "range": [0.85, 0.95]}, {"given": {"Disease": "no"}, "probabilities": [0.05, 0.95], "range": [0.03, 0.08]}]}
[tool] set_evidence {"evidence": {"Test": "positive"}}
[tool] bounds {"node": "Disease"}
```

`bounds` responde "Disease = yes: between 0.0507 and 0.393 given Test = positive (exact; 2 tables' ranges used)"
(o servidor escreve em inglês):

| Disease | Menor | Maior |
|---|---|---|
| yes | 0,050686 | 0,392562 |
| no | 0,607438 | 0,949314 |

Só com os números do meio, `query` dá 0,1538; os intervalos dizem que o valor verdadeiro pode estar em qualquer
ponto entre cerca de 5% e 39%. As duas pontas são a regra de Bayes num canto dos intervalos: a menor com
prevalência 0,005, sensibilidade 0,85 e taxa de falsos positivos 0,08; a maior com 0,02, 0,95 e 0,03. A resposta
diz também:

- **`method`**: `exact` quer dizer que todos os cantos dos intervalos foram testados (aqui 2 × 2 × 2 = 8, em
  `vertexCombinations`). Acima de 4.096 cantos o método é `outer`: um intervalo que com certeza contém o
  verdadeiro, mas pode ser mais largo. Cite a palavra junto com os números.
- **Quais tabelas usou** (`tablesUsed`), quais tinham intervalo mas não mudam esta resposta (`tablesNotNeeded`)
  e quais foram lidas como números simples (`tablesAsPoints`, com o motivo: nenhum intervalo dado, ou a tabela
  mudou depois que o intervalo foi registrado).
- **Só achados do tipo "o nó está no estado S".** Um achado suave ou de verossimilhança é recusado
  (`bounds_finding_not_hard`), nunca ignorado, porque deixá-lo de fora responderia outra pergunta.

Os intervalos são salvos com a rede, em `DiseaseTest.net.provenance.json` ao lado do arquivo `.net`, então
`bounds` dá a mesma resposta depois de `save_network` e `open_network`. A matemática e os limites estão na
[nota de projeto](../design/interval-answers.md) (em inglês).

O editor do desktop mostra a mesma resposta, a partir do UnBBayes 4.51.0. Salve a rede
(`save_network`), abra o arquivo `.net` no UnBBayes e compile: sob a árvore de evidências, **Limites pelos intervalos das tabelas** dá a menor e a maior probabilidade de
cada estado do nó escolhido, com o método. Para vê-los com uma evidência, dê um
duplo clique num estado e clique em **Propagar as evidências**.
Ele lê os intervalos do arquivo de procedência e só aparece para uma rede salva com intervalos. (A figura mostra a
interface em inglês.)

![O painel de limites sob a árvore de evidências: Disease = yes entre 5,07% e 39,26% dado Test = positive](../assets/mcp-tutorial/bounds/bounds-panel.png)

!!! success "Conferido por um teste"
    `McpTutorialBoundsStepTest` roda as chamadas acima e compara o resultado com a tabela, em inglês e em
    português.

## 10. Um desenho arrumado

Numa rede que o Claude monta nó por nó, os nós ficam na ordem em que foram criados, não na ordem de causa e efeito.
`layout_network` organiza o desenho inteiro num passo, o que faz diferença quando você abre o arquivo salvo no UnBBayes.
A pergunta:

> Use o UnBBayes. Monte uma rede para o alarme de uma casa, nó por nó: Mary liga, o alarme, John liga, um roubo, um
> terremoto. Um roubo ou um terremoto dispara o alarme, e o alarme faz John e Mary ligarem. Depois arrume o desenho.

As chamadas (este passo precisa do MCP 1.3.0 ou mais novo):

```text
[tool] new_network {"name": "House alarm"}
[tool] add_node {"name": "MaryCalls", "states": ["yes", "no"]}
[tool] add_node {"name": "Alarm", "states": ["on", "off"]}
[tool] add_node {"name": "JohnCalls", "states": ["yes", "no"]}
[tool] add_node {"name": "Burglary", "states": ["yes", "no"]}
[tool] add_node {"name": "Earthquake", "states": ["yes", "no"]}
[tool] add_edge {"from": "Burglary", "to": "Alarm"}
[tool] add_edge {"from": "Earthquake", "to": "Alarm"}
[tool] add_edge {"from": "Alarm", "to": "JohnCalls"}
[tool] add_edge {"from": "Alarm", "to": "MaryCalls"}
[tool] layout_network {}
```

`layout_network` responde "Arranged 5 nodes in 3 layers, causes above effects." (o servidor escreve em inglês): Burglary e
Earthquake no alto, Alarm abaixo deles, JohnCalls e MaryCalls embaixo. Só as posições mudam, e `undo` devolve cada nó ao
seu lugar. Uma rede feita numa chamada só, com `create_network`, já sai arrumada assim.

!!! success "Conferido por um teste"
    `McpTutorialLayoutStepTest` roda as chamadas acima e confere as três camadas e o `undo`, em inglês e em português.

## 11. Aprenda com dados

Este passo precisa do MCP 1.4.0 ou mais novo, com o UnBBayes Learning, que já vem nos arquivos para baixar. Até aqui você deu
cada número. Com uma tabela de casos passados, o UnBBayes aprende os números, e os arcos também. Baixe
[trains.csv](../assets/mcp-tutorial/learning/trains.csv) para a sua pasta de redes: 1.000 manhãs inventadas, uma por linha,
que dizem se nevou (`Snow`), se o trem atrasou (`TrainLate`) e se uma reunião foi perdida (`MeetingMissed`). A pergunta:

> Use o UnBBayes. Aprenda uma rede com o trains.csv. A neve vem primeiro, depois o trem, depois a reunião. Perdi uma
> reunião: qual a chance de ter nevado?

As chamadas:

```text
[tool] new_network {"name": "Trains"}
[tool] load_data {"path": "trains.csv", "name": "trains"}
[tool] learn_network {"data": "trains", "order": ["Snow", "TrainLate", "MeetingMissed"], "name": "Trains"}
[tool] query {"targets": ["Snow"], "evidence": {"MeetingMissed": "yes"}}
```

`learn_network` acha dois arcos, Snow → TrainLate → MeetingMissed, e `query` responde "P(Snow | MeetingMissed = yes) = no
0.484688, yes 0.515312" (o servidor escreve em inglês). Nevou em 20% das manhãs, então uma reunião perdida torna a neve bem
mais provável: 52%.

- **A ordem quem dá é você.** Os dados mostram que duas coisas andam juntas, não qual causa a outra. `order` diz o que vem
  primeiro, e assim nenhum arco volta no tempo. Sem ela, confira a direção de cada arco.
- **Leva no máximo 120 segundos** (`--learn-timeout-seconds`). Se o tempo da busca acabar, você recebe a melhor rede achada
  até ali, e a resposta avisa (`stopped_early`).
- **Os dados ficam no seu computador, mas o assistente vê as respostas.** Elas listam o nome e os valores de cada coluna, não
  as linhas. A primeira linha do arquivo precisa ter os nomes das colunas.

### Fique com a sua rede e aprenda só os números

`fit_cpts` mantém os arcos e aprende as tabelas. O `prior_weight` diz quantos casos valem os seus números atuais. Teste com um
número errado: 50% de chance de neve, quando os dados dizem 20%.

```text
[tool] set_cpt {"node": "Snow", "probabilities": [0.5, 0.5], "source": "user"}
[tool] fit_cpts {"data": "trains", "prior_weight": 100}
[tool] get_cpt {"node": "Snow"}
[tool] undo {}
[tool] fit_cpts {"data": "trains", "prior_weight": 10000}
[tool] get_cpt {"node": "Snow"}
```

| `prior_weight` | P(Snow = yes) depois do `fit_cpts` |
|---|---|
| 0 (o padrão): os dados decidem | 0,2006 |
| 100: o seu número vale 100 manhãs | 0,2273 |
| 10.000: o seu número vale 10.000 manhãs | 0,4727 |

Ou seja, um peso alto num número errado piora o resultado: com 10.000, mil manhãs quase não o mudam. Deixe em 0, a menos que
você confie nos números que tem; nesse caso, escolha o peso por quantos casos eles representam.

!!! success "Conferido por um teste"
    `LearningIT` roda as chamadas acima com o plug-in Learning publicado e compara os números, em inglês e em português.

## 12. Um número: o forno está com defeito?

Este passo precisa do MCP 1.4.0 ou mais novo. Até aqui toda variável tinha estados, como sim e não. Uma temperatura tem um valor. A
partir desta versão, um nó pode ser um [número](nos-numericos.md) com uma distribuição. A pergunta:

> Use o UnBBayes. 5% dos nossos fornos têm defeito. Um forno bom fica em torno de 60 °C, 5 para mais ou para menos; um com defeito, em
> torno de 85, 10 para mais ou para menos. Um alarme toca a partir de 80. O termômetro marca 75: qual a chance de o forno estar com
> defeito? E se eu só souber que o alarme tocou?

As chamadas (`Faulty` é "com defeito"):

```text
[tool] new_network {"name": "Oven"}
[tool] add_node {"name": "Faulty", "states": ["yes", "no"]}
[tool] add_node {"name": "Temperature", "states": ["low", "high"]}
[tool] add_node {"name": "Alarm", "states": ["on", "off"]}
[tool] add_edge {"from": "Faulty", "to": "Temperature"}
[tool] add_edge {"from": "Temperature", "to": "Alarm"}
[tool] set_cpt {"node": "Faulty", "probabilities": [0.05, 0.95], "source": "user"}
[tool] set_distribution {"node": "Temperature", "type": "Real", "unit": "°C", "distribution": "case { Faulty = yes -> normal(85, 10); else -> normal(60, 5) }"}
[tool] set_distribution {"node": "Alarm", "distribution": "case { Temperature >= 80 -> on; else -> off }"}
[tool] query {"targets": ["Faulty"], "evidence": {"Temperature": {"value": 75}}}
[tool] query {"targets": ["Faulty"], "evidence": {"Alarm": "on"}}
```

A 75 °C, o forno está com defeito com 58,96%, e com o alarme tocando, com 99,91%. As duas respostas trazem `"precision": "exact"`
(exata).

- **`type` faz do nó um número.** Os dois estados, low e high, dão lugar a 32 intervalos com que o UnBBayes calcula.
- **Alarm continua com os seus estados,** e a tabela é calculada a partir do limite de 80. Ninguém digita uma tabela de 32 linhas.
- **Um valor ou um intervalo** é a evidência: `{"value": 75}` ou `{"range": [70, 80]}`.
- **Algumas respostas são aproximadas,** e dizem por quê. [Respostas exatas e aproximadas](nos-numericos.md#respostas-exatas-e-aproximadas)
  explica quando.

!!! success "Conferido por um teste"
    `McpTutorialNumberStepTest` roda as chamadas acima e compara os números, em inglês e em português.

## Para onde ir depois

- O [guia do usuário](guia-mcp.md): cada grupo de ferramentas com um exemplo, as configurações, os limites e o
  que fazer quando algo dá errado.
- [Junte o que um especialista sabe com poucos dados](tutorial-mcp-especialista-dados.md): os seus arcos, com números seus e
  dos dados, e quantos dados bastam.
- A [demonstração médica](demo-medico.md): a mesma ideia com números publicados e um script que os confere.
- A [página de instalação](servidor-mcp.md): o modo HTTP para ChatGPT e claude.ai, outros clientes e como os
  downloads são feitos.
