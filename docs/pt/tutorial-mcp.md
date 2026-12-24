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
   `unbbayes-mcp-1.0.0-macos-aarch64.zip` (Mac com Apple silicon), `-macos-x64.zip` (Mac Intel),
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
2. Baixe `unbbayes-mcp-1.0.0.mcpb` na página de versões e abra o arquivo (duplo clique). O Claude Desktop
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
UnBBayes", ele usou o servidor.) Duas formas de tornar isso confiável:

- **Peça:** termine a pergunta com "use o UnBBayes".
- **Diga uma vez, para todas as conversas:** acrescente esta linha às suas preferências do Claude, ou às
  instruções de um projeto:

    > Para perguntas de probabilidade, use as ferramentas do UnBBayes.

Confira sempre: a resposta deve mostrar "Used UnBBayes" no Claude Desktop, ou linhas `[tool]` no Claude Code.
A partir do MCP 1.4.0, o servidor também pode manter um [registro de chamadas](guia-mcp.md#configurações). No Claude Desktop,
abra Settings → Extensions → UnBBayes e escreva `~/Documents/unbbayes-calls.jsonl` em *Call log file*. Faça a sua pergunta e
abra esse arquivo: ele tem uma linha para cada ferramenta que o Claude chamou. Um arquivo vazio quer dizer que os números não
são do UnBBayes.

A versão 1.1 vai facilitar a escolha do servidor pelo modelo (uma ferramenta em forma de pergunta, descrições mais
claras e um teste de seleção de ferramentas; issues #1494, #1495 e #1496).

## 8. A partir do ChatGPT e do claude.ai

O Claude Desktop e o Claude Code iniciam o UnBBayes no seu computador. O ChatGPT e o claude.ai se conectam a um
endereço da web, então você roda o servidor em modo HTTP e coloca um túnel na frente. A mesma pergunta, "Um exame de
triagem para uma doença: 1% das pessoas examinadas a têm, o exame pega 90% dos casos e 9% das pessoas saudáveis dão
positivo. Alguém deu positivo. Qual a chance de ter a doença?", deu 9,1743% no ChatGPT (da rede `screening.net`) e
"cerca de 9,2% (0,0917)" no claude.ai, ambos do UnBBayes.

![O ChatGPT respondendo 9,1743% da ferramenta do UnBBayes](../assets/mcp-tunnel/chatgpt-answer.png)
![O claude.ai respondendo cerca de 9,2% com a linha da ferramenta do conector](../assets/mcp-tunnel/claudeai-answer.png)

Os passos, com as telas de cada aplicativo, estão no
[guia do usuário](guia-mcp.md#chatgpt-e-claudeai-por-um-túnel). Use uma pasta só com as redes que quer
compartilhar, mantenha `--read-only` ligado e encerre o túnel ao terminar.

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
cada estado do nó escolhido, com o método, e acompanha os achados que você informa com um clique duplo num estado.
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

## Para onde ir depois

- O [guia do usuário](guia-mcp.md): cada grupo de ferramentas com um exemplo, as configurações, os limites e o
  que fazer quando algo dá errado.
- [Junte o que um especialista sabe com poucos dados](tutorial-mcp-especialista-dados.md): os seus arcos, com números seus e
  dos dados, e quantos dados bastam.
- A [demonstração médica](demo-medico.md): a mesma ideia com números publicados e um script que os confere.
- A [página de instalação](servidor-mcp.md): o modo HTTP para ChatGPT e claude.ai, outros clientes e como os
  downloads são feitos.
