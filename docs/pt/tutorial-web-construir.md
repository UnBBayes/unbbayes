# Monte, organize e compartilhe no navegador

Esta é a segunda parte dos tutoriais do editor web. [Sua primeira rede](tutorial-web.md) monta uma rede, e
[Pergunte mais à sua rede](tutorial-web-evidencias.md) faz mais perguntas a ela. Aqui você usa um diagrama de
influência, organiza uma rede com pastas, cores e uma explicação, copia e cola nós, traz e leva arquivos, abre um
modelo da galeria, abre uma rede grande, vê uma segunda aba acompanhar suas edições, controla um servidor a partir de um assistente de IA, abre
uma rede com nós contínuos e usa o editor no celular. Leva cerca de vinte e cinco minutos.

*In English: [Build, organise and share in the browser](../tutorials/web-build.md).*

Abra <http://localhost:8080/> (ou <https://web.unbbayes.org>).

## 1. Um diagrama de influência

1. Clique em **Oil wildcatter** em **Exemplos**. Ele tem nós de decisão (quadrados roxos: **Test** e **Drill**), nós de
   utilidade (losangos rosa: **Cost** e **Payoff**) e nós de chance (**Oil** e **Seismic**).
2. O cartão de uma decisão mostra a utilidade esperada de cada opção, e a melhor aparece em negrito: testar vale 22,5,
   não testar 20, e perfurar vale 20. Observar uma opção da decisão (clique nela) fixa essa decisão, e os outros nós se
   atualizam. Clique em **yes** em **Test**: **no** agora mostra um traço, porque essa opção não está mais aberta, e perfurar vale 10. Clique em **yes**
   de novo para desfazer.
3. Clique no título de **Drill** para abrir seu inspetor. Um nó de utilidade tem uma tabela com uma linha de valores
   por combinação dos estados dos pais, editada como uma tabela de probabilidades.

Para pôr esses nós na sua rede, use as ferramentas de decisão (D) e de utilidade (U) da barra de ferramentas.

![O oil wildcatter: as utilidades esperadas de Test e Drill](../assets/tutorials/web-build-pt/1-oil.png)

![O inspetor da decisão Drill](../assets/tutorials/web-build-pt/1-decision.png)

## 2. Pastas, cores, explicações e Organizar

Abra **Chest clinic (Asia)** na página inicial e clique no título de **L** para abrir o inspetor.

1. **Pasta.** Digite `Patient / Lungs` e clique em **Mover para a pasta**. Faça o mesmo com **B**. O painel de
   evidências agora agrupa L e B em *Patient* e *Lungs*, e os arquivos `.net` guardam as pastas. Uma pasta sem nós some.
2. **Cor.** O seletor **Cor do nó** define a cor de um nó, e **Cor padrão** a devolve.
3. **Explicação.** Marque **Nó de explicação**, escreva o **Texto da explicação** e clique em **Salvar explicação**: o
   cartão ganha a cor de explicação. Para os outros nós, **Adicionar frase** liga uma frase a cada evidência que
   importa (Gatilho, Necessária, Complementar, Exclusiva ou Não se aplica), como nas propriedades de explicação do desktop.
4. **Organizar.** Pressione ⌘A / Ctrl+A para selecionar todos os nós (ou arraste uma caixa, ou selecione dois ou mais com
   um modificador) e abra **Organizar** na barra superior para alinhá-los (à esquerda, centros, à direita, topo, meios,
   base) ou distribuí-los na horizontal ou na vertical. É um passo de desfazer.

![O painel de evidências agrupa L e B na pasta Patient / Lungs](../assets/tutorials/web-build-pt/2-folder.png)

![As configurações de explicação de um nó](../assets/tutorials/web-build-pt/2-explanation.png)

![O menu Organizar, com todos os nós selecionados](../assets/tutorials/web-build-pt/2-arrange.png)

## 3. Copiar, recortar e colar

Clique no nó **S**, pressione ⌘C / Ctrl+C e depois ⌘V / Ctrl+V. Aparece uma cópia chamada `S_copy`, com os arcos entre os
nós copiados e a tabela. Recortar (⌘X / Ctrl+X) move os nós. Desfazer desfaz a colagem.

![S_copy ao lado de S depois de colar](../assets/tutorials/web-build-pt/3-paste.png)

## 4. Traga arquivos, leve arquivos, imprima

1. Clique em **Exportar** na barra superior. O menu oferece `.net`, `.net.gz`, XMLBIF `.xml` e Netica `.dne` (a rede, sem
   as evidências), a imagem da rede em SVG ou PNG e **Imprimir rede…** (⌘P / Ctrl+P), que imprime a rede inteira em
   branco, ajustada à página. **Imprimir tabela…** na busca imprime a tabela de um nó.
2. Volte à página inicial, clique em **Abrir um arquivo…** (ou solte um arquivo na página) e escolha `asia.net` da pasta
   `examples/bn/net` do repositório. A importação lê os mesmos formatos, e o editor lista os avisos do arquivo.
3. Na página inicial, clique em **Ver a galeria** e depois, abaixo dos exemplos, em **Da galeria ou de uma URL…** (até a 1.2.0, o próprio cartão tem esse
   nome). A lista tem 11 modelos clássicos, cada um com o número de nós, a licença e um link para a
   fonte. Clique em **Asia (chest clinic)**: a página seguinte diz quem fez o modelo e de onde ele vem. **Abrir modelo** abre uma cópia só sua.
   Sete dos modelos vêm com o UnBBayes. Os outros quatro aparecem como **não informada**, porque a fonte não diz a licença: se o seu navegador não conseguir
   baixar o arquivo de lá, a janela pede que você o baixe pela página da fonte e depois o abra. O UnBBayes confere se é o arquivo esperado.
4. Para abrir um arquivo da web, digite o endereço abaixo da lista, por exemplo
   `https://raw.githubusercontent.com/UnBBayes/unbbayes/main/examples/bn/net/asia.net`, e clique em **Abrir**. Ele deve começar com `https://` e terminar em
   `.net`, `.net.gz`, `.dne` ou `.xml`. Ninguém conferiu esse arquivo, então abra só o que for de confiança.

![O menu Exportar](../assets/tutorials/web-build-pt/4-export.png)

![asia.net importado de um arquivo](../assets/tutorials/web-build-pt/4-imported.png)

![Os modelos da galeria e o campo para um endereço](../assets/tutorials/web-build-pt/4-gallery.png)

## 5. Uma rede grande

Abra **Alarm** nos exemplos: 37 nós e 46 arcos. Ela abre de imediato, e a evidência ainda atualiza as crenças enquanto
você clica. Clique em **High** em **HRBP** (o sensor de pressão e frequência cardíaca) e veja as outras crenças se mexerem.
Os cartões encolhem para caber; **Compacta** mostra só os nomes, e o zoom e o ajuste estão na barra de ferramentas. Um
servidor também limita o tamanho dos arquivos e o custo de compilar, como diz a seção
[Limitações conhecidas](editor-web.md#limitações-conhecidas) do guia.

![Alarm, com 37 nós](../assets/tutorials/web-build-pt/5-alarm.png)

![Alarm com HRBP observado como High](../assets/tutorials/web-build-pt/5-alarm-evidence.png)

## 6. Uma segunda aba acompanha você

Abra o exemplo **Sprinkler**, copie o endereço e abra-o numa segunda aba. Clique em **yes** em **Wet** na primeira aba: a
segunda se atualiza na hora, com P(evidência) = 0,6471. Todo editor aberto de uma rede vê cada mudança, então duas pessoas
podem trabalhar na mesma rede.

![A segunda aba depois de Wet = yes na primeira](../assets/tutorials/web-build-pt/6-second-tab.png)

## 7. A partir de um assistente de IA (MCP)

Um servidor pode atender assistentes de IA por MCP (o Model Context Protocol), em `/mcp`. Ele fica desligado a menos que
você defina um token. Inicie o servidor com um e dê ao assistente o mesmo token como token de portador:

```bash
UNBBAYES_WEB_MCP_TOKEN=escolha-uma-chave-longa-e-aleatoria java -jar unbbayes-web-1.3.0.jar
```

O servidor web oferece 31 ferramentas (as mesmas ações do editor: montar uma rede, evidências, `query`,
`expected_utilities` e assim por diante). Para conferir com `curl`, peça ao servidor que monte uma rede de dois nós e a consulte:

```bash
curl -s http://localhost:8080/mcp \
  -H 'Authorization: Bearer escolha-uma-chave-longa-e-aleatoria' \
  -H 'Content-Type: application/json' -H 'Accept: application/json, text/event-stream' \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"create_network","arguments":{"name":"From_MCP","nodes":[{"name":"Rain","states":["yes","no"],"cpt":[0.2,0.8]},{"name":"Wet","states":["yes","no"],"parents":["Rain"],"cpt":[[0.9,0.1],[0.2,0.8]]}]}}}'
```

A resposta traz o `network`, o id da nova rede. Uma segunda chamada à ferramenta `query` com
`{"network":"<id>","evidence":{"Wet":"yes"},"targets":["Rain"]}` responde *P(Rain | Wet = yes) = yes 0.529412, no 0.470588*.
Abra `http://localhost:8080/?network=<id>` no editor para ver a mesma rede. Sem o token, `/mcp` responde 401. Para conectar
um assistente como o Claude ou o ChatGPT, veja [Peça ao Claude probabilidades exatas com o UnBBayes](tutorial-mcp.md).

## 8. Rode o seu próprio servidor e conheça os limites

Um servidor sem login se protege de um cliente que o esgote. Por padrão ele guarda no máximo 200 redes (a cópia pública está configurada para 1000), deixa cada cliente
criar ou apagar dez por minuto, limita o tamanho de um arquivo e se recusa a compilar uma rede cuja árvore de junção
seria grande demais. Você muda qualquer limite ao iniciar o servidor. Para testar, inicie-o com espaço para uma rede só:

```bash
java -jar unbbayes-web-1.3.0.jar --unbbayes.web.limits.networks=1
```

Crie duas redes (**Nova rede** duas vezes). A segunda é recusada, e a página inicial mostra a mensagem do servidor sob os botões (*O serviço recusou: this server already
has 1 networks, the most it keeps Delete some networks.*, a parte depois dos dois-pontos vem do servidor, em inglês). Um script a vê como status `507` com o código `network_limit`; um cliente
rápido demais recebe `429` com o cabeçalho `Retry-After`. O servidor também se recusa a escutar em um endereço público, a
menos que você diga `--unbbayes.web.allow-remote=true`. ![A página inicial depois que o servidor recusou uma segunda rede, iniciado com limite 1](../assets/tutorials/web-build-pt/8-limit.png)

A tabela do operador com todos os limites e seus padrões está em
[Safety limits of the web server](../developer/web-limits.md) (em inglês).

## 9. Uma rede com nós contínuos

Redes com nós contínuos (uma média e uma variância em vez de estados) abrem no editor web, só para leitura.

1. Baixe o [CN.xml](https://raw.githubusercontent.com/UnBBayes/unbbayes/main/examples/bn/xml-bif/CN.xml), uma rede com
   três nós contínuos (C0, C1, C2) e um com estados (C3), e abra-o com **Abrir um arquivo…** na página inicial.
2. Os nós contínuos aparecem como cartões arredondados, sem barras de crença. Uma nota embaixo diz que as crenças de
   uma rede com nós contínuos precisam do aplicativo UnBBayes para computador. Clique no título de **C2**: o inspetor
   diz *Nó contínuo* e, em **Distribuição**, mostra C2 como *k1 \* C0 + k2 \* C1 + N(média, variância)*, com a média, a
   variância e os multiplicadores para cada estado de C3. Uma nota diz que o nó é contínuo e que o editor web o
   mostra, mas ainda não consegue alterá-lo.

![C2 no inspetor: um nó contínuo, sua distribuição e a nota de só leitura](../assets/tutorials/web-build-pt/9-continuous.png)

Para alterar um nó contínuo, ou calcular crenças para uma rede assim, abra o arquivo no programa de desktop.

## 10. No celular

Abra o mesmo endereço no celular, ou deixe a janela do navegador estreita.

1. A rede ocupa a tela. **Mostrar o painel de evidências**, um botão à esquerda, abre o painel embaixo dela, e **Ocultar o painel de evidências**,
   o botão no canto dele, fecha o painel. (Até a 1.2.0, o painel começa aberto e cobre quase tudo.)
2. Aproxime com dois dedos até conseguir ler os nomes e toque no nome de um nó: o painel dele abre embaixo da rede, e o nó continua à vista.
   **Fechar**, na primeira linha do painel, traz de volta o que estava ali antes.
   (Até a 1.2.0, o painel cobre a rede.)
3. A barra superior mantém o nome da rede. O botão com três pontos tem o resto: **Buscar**, **Desfazer**, **Refazer**, **Limpar evidências**, **Organizar**,
   **Arquivo**, **Exportar**, o tema e **Ajuda**.
4. Se você perder a rede de vista, toque em **Ajustar a rede à tela**, o último botão à esquerda. Aproxime um cartão com dois dedos.

![O editor no celular, com o menu aberto](../assets/tutorials/web-build-pt/10-phone.png)

## O que vem depois

- [Automatize sua rede com a API REST](tutorial-web-api-rest.md) faz por um script o que estes tutoriais fazem à mão.
- O [guia do usuário](editor-web.md) descreve cada parte do editor.
- [Tomar uma decisão com um diagrama de influência](diagramas-de-influencia.md) explica, no desktop, os diagramas do passo 1.
