# O servidor MCP do UnBBayes: guia do usuário

O servidor MCP deixa um assistente de IA usar o UnBBayes. Ele roda no seu computador e o assistente chama as
suas **38 ferramentas** para abrir, montar, editar, salvar e consultar redes bayesianas e diagramas de
influência, e a partir da 1.4.0 mais três para [aprender com dados](#aprender-com-dados). Toda probabilidade de uma resposta vem da inferência exata do UnBBayes, não do modelo de linguagem.
Esta página é a referência de uso; se você está começando, veja o [tutorial](tutorial-mcp.md). A instalação e a
conexão de cada cliente estão na [página de instalação](servidor-mcp.md).

*In English: [The UnBBayes MCP server: user guide](../user-guide/mcp.md).*

Os nomes abaixo são o que o assistente chama, e o que você vê ao clicar em "Used UnBBayes" no Claude Desktop.
Você raramente os digita: pede em palavras e o assistente escolhe as ferramentas. Cada exemplo mostra uma
chamada real e o resumo que o servidor devolveu (encurtado, em inglês).

Toda ferramenta aceita o argumento opcional `network`, o id que `new_network`, `create_network` ou
`open_network` devolve. Sem ele, a ferramenta atua na última rede usada. Até oito redes ficam abertas ao mesmo
tempo.

## Abrir, criar e salvar

| Ferramenta | O que faz |
|---|---|
| `open_network` | abre um arquivo `.net`, `.xml` ou `.ubf` da pasta de redes |
| `save_network` | salva a rede num arquivo da pasta de redes (e um `.provenance.json` ao lado, se o assistente registrou as fontes) |
| `new_network` | uma rede vazia |
| `create_network` | uma rede inteira (nós, pais, tabelas) a partir de uma descrição, com um relatório de verificação |
| `describe_network` | os nós, estados, pais e tabelas |
| `rename_network` | muda o nome da rede |

Exemplo: *"Abra asia.net."* O assistente chama `open_network` `{"path": "asia.net"}` e recebe "Opened asia.net: 8
nodes and 8 arcs. Every table is set: query gives exact probabilities." Os caminhos são relativos à pasta de
redes; um caminho fora dela é recusado (`path_not_allowed`).

## Montar a estrutura

| Ferramenta | O que faz |
|---|---|
| `add_node` | um nó de chance, decisão ou utilidade, com os seus estados |
| `remove_node`, `rename_node` | remove um nó com as suas arestas, ou muda o nome ou o rótulo |
| `set_states` | define os estados de um nó |
| `add_edge`, `remove_edge` | põe ou tira uma seta de um pai para um filho |
| `move_node` | move um nó na tela |
| `layout_network` | organiza a rede inteira em camadas, causas acima dos efeitos; a partir do MCP 1.3.0 ([tutorial, passo 10](tutorial-mcp.md#10-um-desenho-arrumado)) |
| `set_explanation` | faz de um nó um nó de explicação, com texto e frases |
| `set_hierarchy` | agrupa nós de chance em pastas |
| `set_node_color` | colore um nó |

Exemplo: *"Acrescente um nó Cough que depende da bronquite."* `add_node` `{"name": "Cough", "states": ["yes", "no"]}`
e depois `add_edge` `{"from": "B", "to": "Cough"}`: "Added an arc from B to Cough. The table of Cough now has 2
rows (copies of the old one); set it with set_cpt." Um nó novo começa com tabela uniforme, e todo resultado
avisa das tabelas ainda no padrão.

## Tabelas de probabilidade

| Ferramenta | O que faz |
|---|---|
| `get_cpt` | lê uma tabela |
| `set_cpt` | grava uma tabela (linhas ou lista plana); `source`, `reference` e `range` registram de onde vieram os números |
| `suggest_cpt` | confere uma tabela proposta **sem** gravá-la, para o assistente mostrar os números antes de usá-los |
| `set_cpt_noisy_or` | preenche a tabela de um nó de dois estados com um número por causa e um vazamento |
| `set_cpt_from_counts` | monta uma tabela a partir de contagens, por exemplo o resultado de um `GROUP BY` de SQL, com um peso a priori |

Exemplo: *"A tosse é causada pela bronquite (80%) e acontece 10% das vezes sem ela."* `set_cpt_noisy_or`
`{"node": "Cough", "state": "yes", "causes": [{"parent": "B", "state": "yes", "probability": 0.8}], "leak": 0.1}`:
"Set the table of Cough (2 rows) with noisy-OR from 1 cause and a leak." As linhas: B = yes dá 0,8 / 0,2; B = no
dá 0,1 / 0,9.

O assistente não deve inventar números. Quando falta um, ele pergunta a você, e `suggest_cpt` é como ele mostra
uma proposta antes.

## Evidência e perguntas

| Ferramenta | O que faz |
|---|---|
| `compile` | compila a rede numa árvore de junção (as consultas fazem isso quando preciso) |
| `junction_tree` | o registro da compilação, com cliques e separadores |
| `set_evidence`, `clear_evidence` | informa ou remove achados (evidência dura ou suave) |
| `query` | probabilidades posteriores exatas dos nós perguntados, dada a evidência |
| `query_scenarios` | uma consulta por cenário, cada um sozinho, como os cenários CSV do desktop |
| `evidence_impact` | explica por que uma probabilidade mudou: quanto cada achado contribui |
| `bounds` | quando as tabelas têm intervalos (o `range` do `set_cpt`), a menor e a maior probabilidade de cada estado, exata ou um intervalo externo identificado; a partir do MCP 1.3.0 ([tutorial, passo 9](tutorial-mcp.md#9-quão-certa-é-a-resposta-intervalos-e-limites)) |
| `bayes_update` | a pergunta inteira "taxa base, teste, resultado" numa chamada: qual é a probabilidade agora? |

Exemplo: *"O que sabemos sobre tuberculose, câncer de pulmão e bronquite se o raio X for positivo?"* `query`
`{"evidence": {"X": "yes"}, "targets": ["T", "L", "B"]}`: "P(T | X = yes) = yes 0.092411, no 0.907589; P(L | X = yes)
= yes 0.488711, no 0.511289; P(B | X = yes) = yes 0.506326, no 0.493674." Os dados trazem também
`probabilityOfEvidence` (0,110290).

Exemplo: *"Meu exame deu positivo. 1% das mulheres rastreadas têm câncer, o exame acha 80% dos cânceres, e 9,6% das
saudáveis também dão positivo. Qual a chance de câncer? E com um segundo exame positivo?"* `bayes_update`
`{"prior": 0.01, "hypothesis": "Cancer", "results": [{"name": "Mammogram", "sensitivity": 0.8,
"false_positive_rate": 0.096, "result": "positive"}, {"name": "Second", "sensitivity": 0.8,
"false_positive_rate": 0.096, "result": "positive"}]}`: "P(Cancer) starts at 1%; after Mammogram positive: 7.764%;
after Second positive: 41.23%. So P(Cancer | results) = 41.23%, computed by UnBBayes exact inference (junction
tree)." (resumido, em inglês). Todo número é obrigatório (pergunte, não chute), e os testes contam como
independentes dado a hipótese: a resposta diz isso. A ferramenta deixa a rede pequena aberta (o id vem em
`network`), e você pode continuar com `query`, `evidence_impact` ou `save_network`.

Exemplo: *"Compare quem visitou a Ásia com um fumante."* `query_scenarios`
`{"targets": ["T"], "scenarios": [{"A": "yes"}, {"S": "yes"}]}` roda os dois: P(T = yes) é 0,05 e 0,0104.

Exemplo: *"Por que um raio X positivo pesa tanto para o câncer de pulmão?"* `evidence_impact`
`{"target": "L", "state": "yes", "evidence": {"X": "yes", "S": "yes"}}`: "P(L = yes | S = yes, X = yes) = 0.645991
(prior 0.055). Biggest mover: X = yes (without it 0.1, difference 0.545991), via X <- E <- L."

## Aprender com dados

A partir do MCP 1.4.0. Os arquivos para baixar e a extensão do Claude Desktop já trazem o UnBBayes Learning, de que estas três
ferramentas precisam ([tutorial, passo 11](tutorial-mcp.md#11-aprenda-com-dados)).

| Ferramenta | O que faz |
|---|---|
| `load_data` | guarda um conjunto de dados com a rede aberta, de linhas na chamada ou de um arquivo na pasta de redes (um `.csv` com os nomes das colunas na primeira linha, ou o formato de texto de aprendizado do UnBBayes) |
| `learn_network` | aprende os arcos e as tabelas com os dados e abre o resultado no lugar da rede atual; `order`, `required_arcs` e `forbidden_arcs` dizem o que você já sabe |
| `fit_cpts` | mantém os arcos e aprende só as tabelas, também quando faltam valores; um `undo` desfaz |

O `prior_weight` do `fit_cpts` diz quantos casos valem as tabelas atuais. O padrão é 0: os dados decidem. Um peso alto num
modelo errado piora os números, então só o aumente para tabelas em que você confia.

## Raciocinar sobre a estrutura e sobre decisões

| Ferramenta | O que faz |
|---|---|
| `d_separated` | se dois conjuntos de nós são independentes dado um terceiro |
| `expected_utilities` | a utilidade esperada de cada opção de decisão num diagrama de influência |
| `evaluate` | quão bem nós de evidência identificam um alvo: matriz de confusão, PCC e o valor de cada nó |
| `check_network` | lista problemas (tabelas no padrão, probabilidades extremas, nós isolados) com uma correção para cada |

Exemplo: `d_separated` `{"x": ["A"], "y": ["S"], "z": []}`: "[A] and [S] are d-separated." Com `"z": ["X"]`: "[A] and
[S] are not d-separated given [X]." (Visitar a Ásia e fumar são independentes, até você saber o resultado do raio X.)

Exemplo, em `oil-wildcatter.net`: `expected_utilities` `{}` dá "Best option for Test: yes. Best option for Drill: yes."
com as utilidades 22,5 (testar) e 20,0 (não testar). Com `{"evidence": {"Test": "yes", "Seismic": "diffuse"}}` a
melhor opção de Drill é não perfurar (−10 contra −40,49). Enquanto uma decisão está em aberto, leia em `bestPlan` o
que vem depois dela: aqui, perfurar se Seismic for closed ou open e não perfurar se for diffuse, supondo que o teste é
feito. Enquanto uma decisão está em aberto, todas as probabilidades, também a da evidência, são as que você teria se a opção
tivesse sido sorteada, todas com a mesma chance, e você não soubesse qual saiu (#3488).

Uma opção pode ser impossível com a evidência: por exemplo, quem teve reação a um remédio não pode ser alguém que não o
tomou. Ela tem então `null` em vez de um número, a decisão a lista em `impossible`, e ela nunca é a melhor opção.

Enquanto uma decisão está em aberto, evidências que dependem dela podem deixar outra decisão sem números. As opções têm então
`null`, `best` é `null`, e `noUtilities` diz o que decidir, ou qual evidência adicionar ou remover. Para a própria decisão em
aberto, `noBest` diz que os números respondem a um "e se": nenhuma opção é a melhor. Tome primeiro a decisão e depois entre o
que você vê depois dela.

## Desfazer, refazer e lote

| Ferramenta | O que faz |
|---|---|
| `undo`, `redo` | desfaz ou refaz a última mudança numa rede (o histórico do editor desktop) |
| `batch` | roda várias ações como um passo só, que o `undo` desfaz de uma vez |

Exemplo: depois de `add_node` e `add_edge`, `undo` responde "Undid Add Arc." e, de novo, "Undid Add Node." Um
`batch` `{"name": "Add Cough", "actions": [...]}` faz os dois num passo, então um único `undo` desfaz ambos.

## Configurações

| Configuração | Extensão do Claude Desktop | Zip ou Claude Code |
|---|---|---|
| **Pasta de redes** | Settings → Extensions → UnBBayes → *Networks folder*. Padrão `~/Documents/UnBBayes`, criada na primeira vez | `--root PASTA` (repita para várias). A pasta precisa existir, a menos que você acrescente `--create-roots` |
| **Somente leitura** | a chave *Read-only*, no mesmo lugar | `--read-only` |
| **Registro de chamadas** (a partir do MCP 1.4.0) | *Call log file*, no mesmo lugar. Vazio, o padrão, não registra nada | `--call-log ARQUIVO`, ou a variável `UNBBAYES_MCP_CALL_LOG` |
| **Modo HTTP** | não serve para a extensão | `--http PORTA` serve HTTP em fluxo (Streamable HTTP) para o ChatGPT, o claude.ai e outros clientes remotos; é preciso um token (`UNBBAYES_MCP_TOKEN` ou `--token`), e o servidor escuta só neste computador, a menos que você dê `--host`. Veja a [página em inglês](../developer/mcp-server.md#5-over-http-chatgpt-claudeai-and-other-remote-clients) |

**Somente leitura** oferece apenas as ferramentas que não mudam rede nenhuma e não gravam arquivo: abrir,
descrever, consultar e semelhantes. Use quando o assistente nunca deve editar nem salvar.

O **registro de chamadas** anota as ferramentas que o assistente chamou, por exemplo para conferir se uma resposta veio do
UnBBayes. Ele fica desligado até você indicar um arquivo. Cada chamada acrescenta uma linha, e o que já está no arquivo fica:

```json
{"time":"2026-12-24T16:20:05.123Z","tool":"query","status":"ok","ms":12,"args":["evidence","targets"]}
```

- **As respostas nunca entram.** A linha tem a hora (UTC), a ferramenta, *ok* ou *error* (erro), quantos milissegundos levou e
  os nomes dos argumentos. Depois de um erro, `error` traz o código dele. Um nome que a ferramenta não tem é só contado, em
  `unknownArgs`, porque pode ser um nome da sua rede.
- **Os valores dos argumentos ficam de fora,** porque podem ter nomes e números privados. Para incluí-los, inicie o servidor
  com `--call-log-args`. A extensão não oferece isso.
- **Dê o caminho completo,** ou um que comece com `~/`. A pasta precisa existir. Se não for possível gravar o arquivo, o
  servidor avisa no próprio log e funciona sem ele.

O servidor lê e grava só dentro da pasta de redes e não segue link simbólico que saia dela. A extensão também traz
algumas redes de exemplo, só para leitura, que abrem **pelo nome**: `asia.net`, `alarm.net`, `car_buyer.net`,
`oil-wildcatter.net`, `ChestClinic.net` e as cinco da galeria (`child.net`, `hailfinder.net`, `insurance.net`,
`sachs.net`, `win95pts.net`). Qualquer outro arquivo precisa estar na pasta de redes: copie-o para lá. Pedir ao
assistente acesso a outra pasta não adianta, porque o servidor não pode ampliar as suas; se ele não conseguir abrir
um arquivo, o erro lista a pasta de redes e os nomes incluídos. Ele não faz chamadas
de rede e não chama nenhum modelo de linguagem.

## ChatGPT e claude.ai por um túnel

> **Testado ao vivo em 15/12/2026** com o UnBBayes MCP 1.1.0. ChatGPT (Plus, web): a pergunta de triagem voltou
> como 9,1743% da ferramenta do UnBBayes. claude.ai: a mesma pergunta deu "cerca de 9,2%" e o chat mostrou o
> conector como usado. As telas mudam com frequência; se alguma for diferente, procure os nomes de campo acima.

O ChatGPT e o claude.ai se conectam a um endereço **HTTPS** público, não a um programa no seu computador.
Então você inicia o UnBBayes em modo HTTP e coloca um túnel na frente.

1. **Faça uma pasta só com as redes que quer compartilhar** e um token longo e aleatório:

   ```sh
   export UNBBAYES_MCP_TOKEN="$(openssl rand -hex 24)"
   java -Djava.awt.headless=true -jar /caminho/absoluto/para/unbbayes-mcp.jar \
     --root /caminho/absoluto/para/redes-compartilhadas --read-only --http 8765
   ```

   Deixe `--read-only` ligado, a menos que o assistente precise montar ou salvar redes.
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
     conector fica em + → Plugins → Connectors; a resposta mostra "Used <nome do conector>".
   - **ChatGPT:** Plugins → Add → **Add custom MCP server** (visto numa conta Plus em 15/12/2026; a
     [página de ajuda](https://help.openai.com/en/articles/12584461-developer-mode-apps-and-full-mcp-connectors-in-chatgpt-beta)
     da OpenAI o documenta para Business, Enterprise e Edu). O formulário pede nome e descrição, depois uma
     **Connection**: *Server URL* (cole o endereço do passo 2) ou *Tunnel* (o túnel da própria OpenAI, que
     exige um ID de túnel e uma chave de API da OpenAI Platform e o programa `tunnel-client` da OpenAI, então dá
     mais trabalho que a rota da Cloudflare). Depois **Authentication**: *OAuth*, *No authentication* ou *OAuth
     or no authentication*. Não há campo para token fixo nem cabeçalho, e o modo HTTP do UnBBayes ainda não faz
     OAuth, então, para o ChatGPT, inicie o servidor com `--no-auth` em vez de um token e escolha *No
     authentication*. Faça isso só num teste curto, com o modo somente leitura e uma pasta de redes de exemplo, e
     encerre o túnel logo depois: quem souber o endereço pode chamar as ferramentas enquanto ele estiver no ar.
4. **Faça uma pergunta**, como "Um exame de triagem tem 90% de sensibilidade e 91% de especificidade, e a
   condição atinge 1% das pessoas. Se alguém testa positivo, qual a chance de ter a condição?", e procure a
   chamada à ferramenta do UnBBayes na resposta.
   ![O formulário Add custom MCP server do ChatGPT: Server URL, No authentication](../assets/mcp-tunnel/chatgpt-add-custom-mcp-server.png)
   ![O diálogo Add custom connector do claude.ai com o método API key detectado e o campo do token vazio (o endereço mostrado é o de exemplo usado no teste)](../assets/mcp-tunnel/claudeai-add-custom-connector.png)

   O que você deve ver: a resposta do ChatGPT vem com um cartão de resultado do UnBBayes, e a do claude.ai mostra
   "Used <nome do conector>". A pergunta do teste citava o UnBBayes ("Use the screening.net network in UnBBayes"),
   então ela mostra que a conexão funciona e que os números vêm do UnBBayes; se um aplicativo escolhe o UnBBayes
   sozinho é outra pergunta, medida na [avaliação de seleção de ferramentas](https://github.com/UnBBayes/unbbayes/issues/1496).

   ![O ChatGPT respondendo a pergunta de triagem com 9,1743% da ferramenta do UnBBayes](../assets/mcp-tunnel/chatgpt-answer.png)
   ![O claude.ai respondendo "cerca de 9,2% (0,0917)" com a linha da ferramenta do conector](../assets/mcp-tunnel/claudeai-answer.png)

5. **Ao terminar,** aperte Ctrl-C nos dois terminais. O túnel e o token deixam de funcionar.

Quem tiver o endereço e o token abre todas as redes da pasta, então compartilhe só o que quiser. Se o
aplicativo disser que não conecta, veja "`401` ou `403` por HTTP" em Problemas e soluções.

## O assistente usa o UnBBayes sozinho?

Nem sempre, e nós medimos. A **avaliação de seleção de ferramentas** faz 30 perguntas num chat novo com o UnBBayes
conectado, sem nunca dizer "use o UnBBayes": 20 que precisam de uma probabilidade (um exame de triagem, uma
taxa-base, uma decisão sob incerteza) e 10 que não precisam (aritmética, uma definição, um pedido de código). Ela conta
quantas vezes o assistente chama o UnBBayes em cada tipo.

| Cliente (UnBBayes 1.1) | Precisa de probabilidade: chamou o UnBBayes | Não precisa: chamou mesmo assim |
|---|---|---|
| Claude Code, Haiku 5.5 | 59 de 60 execuções (98%) | 0 de 30 |
| Claude Code, Sonnet 5.5 | 60 de 60 execuções (100%) | 0 de 30 |
| Claude Desktop (à mão, 12 das 30 perguntas, com a skill) | 8 de 8 | 0 de 4 |

Nossa meta era pelo menos 80% e no máximo 10%. O que tirar disso:

- **O Claude Desktop precisa da skill.** Sem ela, o Desktop respondeu a pergunta da mamografia à mão, sem chamar
  ferramenta; a skill `unbbayes-probability` (nos downloads da versão) resolve isso. Veja "Configurações" acima.
- **Se um assistente ainda responder à mão,** diga "use o UnBBayes" ou acrescente uma linha às suas preferências.
- **ChatGPT e claude.ai** foram testados com uma pergunta que citava o UnBBayes, então mostram que a conexão
  funciona, não o uso espontâneo.
- **Rode você mesmo** ou leia cada pergunta e resultado:
  [`mcp/eval/tool-selection`](https://github.com/UnBBayes/unbbayes/tree/main/mcp/eval/tool-selection).

## Limites

Eles impedem que um pedido descontrolado trave o computador. Cada um tem uma opção; os padrões:

| Limite | Padrão | Opção |
|---|---|---|
| Maior arquivo que `open_network` lê | 20 MiB | `--max-file-mb` |
| Máximo de nós numa rede | 5.000 | `--max-nodes` |
| Máximo de entradas em todas as tabelas de cliques após compilar | 20.000.000 | `--max-clique-entries` |
| Redes mantidas abertas (a menos usada recentemente fecha) | 8 | `--max-networks` |
| Limite de tempo de cada chamada | 30 segundos | `--timeout-seconds` |
| Limite de tempo do aprendizado em `learn_network` e `fit_cpts` | 120 segundos | `--learn-timeout-seconds` |
| Maior arquivo de dados que `load_data` lê | 64 MiB | `--max-data-file-mb` |
| Máximo de linhas num conjunto de dados | 100.000 | `--max-data-rows` |
| Máximo de células (linhas × colunas) em todos os conjuntos de dados de uma rede | 20.000.000 | `--max-data-cells` |

Os quatro últimos são das ferramentas de aprendizado, que o servidor só oferece com o UnBBayes Learning instalado ao lado.

Uma rede grande demais para compilar dentro dos limites é recusada, com uma mensagem que diz qual limite.

## Problemas e soluções

- **O Claude não usou o UnBBayes** (sem a linha "Used UnBBayes", sem linhas `[tool]`). O Claude decide quando
  chamar uma ferramenta. Numa pergunta conhecida (a mamografia, um exame antidoping) ele pode responder de memória, e
  alguns aplicativos de chat mantêm as ferramentas de uma extensão fora de vista até o modelo pedi-las. A resposta
  costuma estar certa, mas não veio do UnBBayes. **Solução: instale a skill `unbbayes-probability`**
  (`unbbayes-probability-skill.zip`, na página da versão, ao lado do `.mcpb`): no Claude Desktop, Configurações >
  Recursos > Skills > Enviar skill. O Claude sempre vê o nome e a descrição de uma skill, então uma pergunta de
  probabilidade o leva ao UnBBayes, e ele carrega as ferramentas se estiverem ocultas (#1778). Sem a skill, peça
  ("use o UnBBayes para ..."), ou acrescente isto às suas preferências (Configurações > Perfil) ou às instruções de um
  Projeto: *"Quando uma pergunta precisar de uma probabilidade (taxas de base, exames de triagem ou diagnóstico,
  atualizar uma crença com novas evidências, risco de vários fatores, uma decisão sob incerteza), use as ferramentas
  do UnBBayes em vez de calcular você mesmo, e cite os números que elas devolvem. Carregue as ferramentas primeiro se
  ainda não estiverem disponíveis."*
- **O macOS diz que não pode abrir o arquivo porque veio da internet** (os zips ainda não são assinados nem
  notarizados). Execute `xattr -dr com.apple.quarantine <pasta>` uma vez e inicie o lançador de novo. O `.mcpb`
  passa pela verificação do próprio Claude Desktop.
- **A extensão não inicia no Claude Desktop.** Ela precisa do Java 17 ou posterior no seu computador; a extensão
  não traz um. Abra Settings → Extensions → UnBBayes e leia o registro: "no Java 17 or later found" quer dizer
  que você deve instalar um (por exemplo o [Temurin](https://adoptium.net)) ou definir `UNBBAYES_JAVA` com um
  programa `java`. Os zips por sistema trazem o próprio Java, então isto vale só para o `.mcpb` e para o zip
  simples.
- **`path_not_allowed`.** O arquivo está fora da pasta de redes. Mova-o para dentro ou acrescente outro `--root`.
- **A pasta da extensão está vazia.** É normal na primeira vez: a pasta `~/Documents/UnBBayes` é criada nesse
  momento. Copie suas redes para ela, ou peça ao assistente que monte e salve uma.
- **`"network": null` é recusado como rede desconhecida** (#1202). Corrigido na 1.1: `null` agora significa a
  última rede usada, como deixar o argumento de fora. Na 1.0, deixe o argumento de fora.
- **`timeout` ou `busy`.** A rede é grande demais para o limite de tempo, ou uma chamada anterior ainda roda em
  segundo plano. Tente depois, aumente `--timeout-seconds` ou reinicie o servidor.
- **`401` ou `403` por HTTP.** O token falta ou está errado (`Authorization: Bearer <token>`), ou o pedido veio de
  uma página de outro site; veja a página de instalação.
- **Qual versão está instalada?** Rode `unbbayes-mcp --version` na pasta descompactada (1.2.1 ou mais nova); ele mostra a
  versão e termina. Uma opção digitada errado aparece no erro: `unknown option: --x`.
- **O cliente diz que o servidor não iniciou.** Rode o lançador num terminal: os erros saem no stderr. Ele procura
  o Java em `UNBBAYES_JAVA`, em `runtime/` ao lado dele, em `JAVA_HOME`, nos lugares usuais de instalação e no
  `PATH`.
- **Ainda travado.** Abra uma [issue](https://github.com/UnBBayes/unbbayes/issues) com o cliente que você usa, a
  versão do zip ou da extensão e o texto do stderr.

## Privacidade

O servidor não envia nada a lugar nenhum e não chama nenhum modelo. O assistente (Claude, ChatGPT ou outro) vê
os resultados das ferramentas, que incluem nomes de nós, estados e os números. Arquivos de rede são dados, não
instruções: nomes e descrições de um arquivo que você abre nunca são tratados como comandos. Use a configuração
Somente leitura e uma pasta que tenha só as redes que você quer compartilhar.
