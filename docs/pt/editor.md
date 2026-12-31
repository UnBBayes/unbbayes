# O editor de redes bayesianas

<!-- tutorial-test: unbbayes.docs.EditorPageTest -->

O editor para desktop: a janela, os menus e as barras de ferramentas, e como montar uma rede, compilá-la, informar
evidências e salvá-la. Para um primeiro passeio guiado, comece por
[Sua primeira rede bayesiana](primeira-rede.md).

*In English: [The Bayesian network editor](../user-guide/editor.md).*

!!! success "Conferido por um teste"
    O [`EditorPageTest`](../../src/test/java/unbbayes/docs/EditorPageTest.java) confere a cada compilação se todos os
    itens de menu e botões das tabelas abaixo têm esse nome no programa.

Os botões das barras mostram só um ícone: passe o mouse sobre um botão para ver o nome usado aqui. No macOS, use ⌘
onde esta página diz Ctrl. Para mudar o idioma, veja [Idioma](instalar.md#idioma).

## A janela principal

A janela principal tem os menus, as barras de ferramentas e uma área em que cada rede abre na sua própria janela.
Várias redes podem ficar abertas ao mesmo tempo.

### Menus

| Menu | Itens |
|---|---|
| **Arquivo** | **Novo...** > **BN** (Ctrl+N), **Abrir...** (Ctrl+O), **Abrir exemplo...** (a partir da versão 4.52.0), **Abrir da galeria...**, **Baixar todos os modelos da galeria...**, **Salvar** (Ctrl+S), **Salvar como...** (Ctrl+Shift+S), **Arquivos Recentes**, **Sair** |
| **Editar** | **Desfazer** (Ctrl+Z), **Refazer** (Ctrl+Shift+Z), **Recortar** (Ctrl+X), **Copiar** (Ctrl+C), **Colar** (Ctrl+V), **Excluir**, **Selecionar tudo** (Ctrl+A) |
| **Exibir** | **Barras de Ferramentas** (quais barras mostrar), **Mostrar Grade** (Ctrl+'), **Ordem da Árvore de Evidências**, **Ampliar** (Ctrl+=), **Reduzir** (Ctrl+-), **Tamanho Real** (Ctrl+0), **Ajustar à Janela** (Ctrl+Shift+1), **Tema** (**Claro**, **Escuro**, **Igual ao sistema**) |
| **Janela** | **Em cascata**, **Organizar de cima para baixo**, **Organizar lado a lado** |
| **Plugins** | **Recarregar Plugins** |
| **Ajuda** | **Guia do usuário** (F1; ⇧⌘/ no macOS) abre este site no navegador, em português quando a interface está em português; **Sobre o UnBBayes** |

![A janela principal com a asia.net aberta no modo de edição; a imagem mostra a interface em inglês](../assets/whats-new/4.38.64/after/light/02-edit.png#only-light)
![A janela principal com a asia.net aberta no modo de edição; a imagem mostra a interface em inglês](../assets/whats-new/4.38.64/after/dark/02-edit.png#only-dark)

*As imagens desta página mostram a interface em inglês.*

**Abrir da galeria...** e **Baixar todos os modelos da galeria...** baixam redes conhecidas das fontes delas: veja
[Abrir um modelo da galeria](abrir-da-galeria.md). O UnBBayes se lembra da grade, do tema e da ordem da árvore de
evidências: veja [Onde o UnBBayes guarda suas configurações](configuracao.md).

O programa também tem os menus **Ferramentas** e **Amostragem**, que não aparecem porque o programa, sem plug-ins, não
tem itens para eles. Os plug-ins podem acrescentar itens a eles e a **Novo...**.

### Barra de ferramentas principal

Da esquerda para a direita: **Nova rede**, **Abrir rede**, **Salvar rede**; **Tema claro**, **Tema escuro**, **Usar
tema local** (o tema do sistema); **Organizar as janelas em cascata**, **Organizar as janelas de cima para baixo**,
**Organizar as janelas lado a lado**; **Abrir o guia do usuário do UnBBayes (site)**. A barra tem ainda os botões
**Ferramentas** e **Plugins**, escondidos enquanto nenhum plug-in acrescenta itens a eles.

## A janela da rede no modo de edição

**Arquivo > Novo... > BN** abre uma janela vazia com o título **Nova BN**. **Arquivo > Abrir...** abre um arquivo em uma
janela com o nome da rede e o do arquivo no título, por exemplo **Chest-clinic [asia.net]**. A janela começa no *modo
de edição*. De cima para baixo, ela tem:

1. Uma barra de ferramentas (descrita abaixo).
2. **Nome:**, os botões **+** e **−**, e **Descrição:** do nó selecionado.
3. A aba **Tabela**, com a tabela de probabilidades do nó selecionado.
4. A área de desenho, com barras de rolagem.
5. Uma barra de status (**Pronto**), com o nível de zoom na ponta direita.

### Navegar pela área de desenho

- **Zoom**: Ctrl e a roda do mouse, ou o menu **Exibir**. No trackpad de um Mac, o gesto de pinça também funciona.
  Clique no nível de zoom, na barra de status, para voltar a 100%.
- **Ver a rede inteira**: **Exibir > Ajustar à Janela**.
- **Rolar**: a roda do mouse; com Shift, ela rola para os lados.
- **Arrastar o desenho**: use o botão do meio, ou segure a barra de espaço e arraste com o botão esquerdo.

### Barra do modo de edição

| Botão | O que faz |
|---|---|
| **Imprimir o grafo**, **Visualizar a impressão do grafo**, **Salvar o grafo como imagem** | Imprimem ou exportam o desenho. |
| **Imprimir tabela**, **Visualizar impressão da tabela**, **Salvar a tabela como imagem** | Imprimem ou exportam a tabela do nó selecionado. |
| **Resetar** | Volta ao ponteiro de seleção. |
| **Inserir variável de probabilidade** | Clique na área de desenho para criar um nó de chance (de probabilidade). |
| **Inserir variável de decisão**, **Inserir variável de utilidade** | Criam os nós de um diagrama de influência. |
| **Inserir um nó de um tipo fornecido por um plug-in** | Só aparece quando um plug-in traz tipos de nó. |
| **Inserir Arco** | Arraste do pai até o filho para criar um arco. |
| **Deletar Item** | Exclui o nó selecionado, com os arcos dele. |
| **Compilar rede bayesiana** | Compila e passa para o [modo compilado](#modo-compilado). |
| **Avaliar rede probabilística** | Abre o [painel de avaliação](avaliacao.md). |
| **Opções Globais** | Abre a [janela de opções](#opções-globais). |
| **Definição de hierarquia** | Edita a hierarquia dos nós (pastas de nós). |
| **Buscar nó (Ctrl + F)** | Abre uma janela para achar um nó pelo nome. |
| **Filtrar nó (Ctrl + L)** | Mostra só os nós que atendem a um filtro. |
| **Aumentar tamanho da tela de pintura** | Aumenta a área de desenho. |
| **Adicionar estado**, **Remover estado** | Os botões **+** e **−** ao lado de **Nome:**. |

## Montar uma rede

### Nós

1. Clique em **Inserir variável de probabilidade** e depois no lugar da área de desenho em que o nó deve ficar.
2. O nó novo se chama `C` mais um número (`C1`, `C2`, ...), a descrição dele é o mesmo texto, e ele tem dois estados,
  `false` e `true`. A tabela começa com `false` = 1 e `true` = 0.

Para mudar o nome de um nó, selecione-o, digite o nome novo em **Nome:** e tecle **Enter**. A **Descrição:** muda do
mesmo jeito. O nome identifica o nó nos arquivos e na linha de comando; a descrição é um texto livre.
A partir do UnBBayes 5.0, uma descrição que ainda é o nome antigo do nó muda junto com ele.

Para excluir um nó, selecione-o e tecle **Delete**, ou use **Deletar Item**.

Clique em um nó com o botão direito para ver mais comandos: ajustar o tamanho ao texto, mudar a cor, alinhar e
distribuir os nós, mostrar a barra de crença e abrir as **Propriedades...**. A janela nova do UnBBayes 5.0 não tem **Propriedades...**: o texto de
explicação do nó fica em **Notas**, no painel à direita, e só um nó de explicação tem **Frases da explicação…** neste menu.

Na janela nova do UnBBayes 5.0, um nó pode aparecer maior do que foi salvo, para mostrar o nome inteiro. Se você mudar o tamanho
dele, o tamanho que você vê passa a ser o do nó; por isso, um pequeno arrasto pode ser um grande passo para o nó.

### Arcos

Clique em **Inserir Arco** e arraste do nó pai até o nó filho. A tabela do filho ganha uma coluna para cada estado do
novo pai. O UnBBayes não cria um arco que formaria um ciclo, nem um segundo arco entre os mesmos dois nós, e diz o motivo.
Para remover um arco, selecione-o e tecle **Delete**. Clique em um arco com o botão direito para mudar o
estilo da linha ou para **Inverter arco**, que faz do filho o pai. **Desfazer** devolve o arco e os números das duas
tabelas. O UnBBayes não inverte um arco se isso formar um ciclo ou se o filho não puder ser pai: um nó de utilidade não tem
filhos. Com a rede compilada, o comando fica desativado.

### Estados

Com um nó selecionado:

- **+** (**Adicionar estado**) acrescenta um estado chamado `Estado` mais o índice, por exemplo `Estado 2`.
- **−** (**Remover estado**) remove o último estado.
- Nas tabelas dos nós abaixo dele, cada coluna que continua existindo mantém seus números. As colunas de um estado novo
  recebem a média das outras: confira-as e digite os números certos.
- Para mudar o nome de um estado, dê um duplo clique no nome, na primeira coluna da tabela, digite o novo e tecle
  **Enter**.

### Tabelas de probabilidade

Selecione um nó para ver a tabela dele na aba **Tabela**. Um nó sem pais tem uma coluna de probabilidades, com uma
linha por estado. Um nó com pais tem uma coluna para cada combinação dos estados dos pais, e esses estados formam o
cabeçalho da tabela. Cada coluna deve somar 1. A coluna que não soma 1 fica marcada em laranja.

Para mudar um valor, dê um duplo clique na célula, digite o número e tecle **Enter**.

**Como os números são lidos.** A vírgula e o ponto servem como sinal decimal. A partir do UnBBayes 4.54.2:

- Um número grande aparece sem separador de milhar, por exemplo 250000 em uma utilidade. Você pode copiá-lo e colá-lo de volta.
- Os separadores de milhar de uma planilha funcionam quando só há uma leitura possível: *1.234,50* é 1234,5, e *1.250.000* é
  1250000.
- Com o português como idioma, *250.000* pode significar 250000 ou 250. O UnBBayes não usa esse texto: digite 250000. Se houver um
  número assim no que você cola, nada é colado.
- Uma célula mostra quatro casas decimais. Ao copiá-la, você leva todas.

A lista à esquerda da tabela aplica uma função à tabela inteira quando você clica em **Aplicar**:

- **Criar distribuição uniforme**: todos os estados ficam com a mesma probabilidade.
- **Normalizar tabela**: cada coluna é dividida pela sua soma, para somar 1 (0,5 e 0,1 viram 0,8333 e 0,1667).
- **Completar células de valor zero usando distribuição uniforme**.

**Para compilar, as colunas precisam somar 1.** Desde o UnBBayes 5.0, **Compilar rede bayesiana** recusa uma rede com uma
coluna que não soma 1. A mensagem diz qual é a coluna e oferece dois caminhos:

- **Mostrar a tabela** seleciona o nó e vai até a coluna, para você corrigir o número.
- **Fazer somar 1 e compilar** divide cada coluna marcada pelo seu total. Uma coluna de zeros fica com a mesma probabilidade
  para todos os estados. Um só **Desfazer** traz todos os seus números de volta.

Quando uma célula tem um número negativo, só você pode corrigi-lo. Por isso, a mensagem não tem o segundo botão.

Números arredondados são aceitos: 0,333 três vezes compila, e 0,33 três vezes não. O limite é de 0,0005 para cada estado do
nó, e nunca mais que 0,01. Antes do UnBBayes 5.0, qualquer coluna era dividida pelo seu total sem mensagem, e um arquivo salvo
depois disso ficava com os números mudados.

### Copiar, colar e desfazer

Os comandos estão no menu **Editar**. Copiar `A` e colar dá um nó `A_1`. Excluir, recortar e colar também mudam as
tabelas dos nós vizinhos: veja [O que editar faz com as tabelas](editar-tabelas.md). **Editar > Desfazer** (Ctrl+Z)
devolve a rede como estava, com todas as tabelas.

### O que o Desfazer cobre

No modo de edição, cada mudança na rede é um passo de **Desfazer** (Ctrl+Z), e **Refazer** (Ctrl+Shift+Z) a faz de
novo: incluir, excluir, colar e mover nós e arcos, mudar o tamanho, alinhar e distribuir os nós, a cor, as
propriedades e frases de explicação, as tabelas, as notas e o que você faz em **Grupos de nós**.

O Desfazer não cobre o modo como a rede é mostrada, como a espessura e o estilo das linhas, nem as **Opções globais**.

### Opções globais

**Opções Globais** abre uma janela com duas abas e os botões **Confirmar**, **Repor** e **Cancelar**:

- **Algoritmo de Inferência**: a lista **Algoritmos disponíveis** tem **Árvore de junção**, e mais opções se você
  instalar plug-ins (veja [Algoritmos de inferência e de aprendizagem](algoritmos.md)).
- **Diversos**: **Gerar Log**, agrupar os cabeçalhos das tabelas, manter a primeira coluna visível, usar a descrição
  como rótulo dos nós e dividir as tabelas em páginas.

## Modo compilado

Clique em **Compilar rede bayesiana**. O UnBBayes monta uma árvore de junção, e a janela passa para o *modo compilado*:

- à esquerda, a *árvore de evidências*: todos os nós, pelo nome, com a probabilidade de cada estado em porcentagem
  (`yes 11,03%`) e uma barra. Os números usam a vírgula decimal em português e o ponto em inglês;
- à direita, a rede, com cada nó desenhado como uma caixa com os estados, as probabilidades e as barras;
- a barra de status mostra quanto tempo a compilação levou.

### Barra do modo compilado

| Botão | O que faz |
|---|---|
| **Imprimir o grafo**, **Visualizar a impressão do grafo**, **Salvar o grafo como imagem** | Como no modo de edição. |
| **Contrair a árvore de evidências**, **Expandir a árvore de evidências** | Escondem ou mostram os estados de todos os nós da árvore. |
| **Ordem da Árvore de Evidências** | A ordem dos nós na árvore: [veja abaixo](#ordenar-a-árvore-de-evidências). |
| **Propagar as evidências (Ctrl + P)** | Atualiza todas as probabilidades com as evidências informadas. |
| **Retornar ao modo de edição** | Volta à edição. As evidências se perdem: a próxima compilação começa das probabilidades a priori. |
| **Informações sobre a compilação (Log)** | Abre a janela **Log do sistema**. |
| **Reiniciar as crenças (Ctrl + R)** | Remove todas as evidências e mostra de novo as probabilidades a priori. |
| **Remover a evidência do nó selecionado (Ctrl + Shift + R)** | Remove só a evidência do nó selecionado. |
| **Filtrar nó (Ctrl + L)** | Como no modo de edição. |

![A rede compilada com evidências, e a árvore de evidências à esquerda; a imagem mostra a interface em inglês](../assets/whats-new/4.38.64/after/light/04-evidence.png#only-light)
![A rede compilada com evidências, e a árvore de evidências à esquerda; a imagem mostra a interface em inglês](../assets/whats-new/4.38.64/after/dark/04-evidence.png#only-dark)

### Ordenar a árvore de evidências

Escolha a ordem na lista da barra de ferramentas ou em **Exibir > Ordem da Árvore de Evidências**. O UnBBayes se lembra
dela.

| Ordem | O que faz |
|---|---|
| **Posição no Grafo** | como os nós estão na área de desenho; é o padrão |
| **Alfabética** | pelo rótulo do nó |
| **Evidências Primeiro** | os nós com evidência no alto |
| **Ordem do Arquivo** | como no arquivo da rede |

### Informar evidências

Na árvore de evidências:

- **Dê um duplo clique em um estado** para informar uma *evidência certa*: esse estado passa a ter probabilidade 100%,
  e o nó
  ganha uma moldura verde e uma marca no desenho. Os outros nós só mudam quando você propaga.
- **Ctrl e duplo clique em um estado** para informar uma *evidência negativa*: esse estado passa a ser impossível (0%).
- **Clique com o botão direito em um nó ou estado** para informar uma *evidência de verossimilhança*. Uma janela com a
  descrição e o nome do nó pede um valor para cada estado. Em **Condições:** você pode fazer a verossimilhança depender
  de outros nós do mesmo clique da árvore de junção (um grupo de nós ligados entre si). **Confirmar** a aplica. Com a
  opção **Use soft evidence instead of likelihood
  evidence** das [Opções Globais](#opções-globais), esses valores viram evidência suave (*soft*): as probabilidades que o
  nó deve ter no fim (regra de Jeffrey). A opção é da árvore de junção. Desde o UnBBayes 5.0, a janela sempre pede o que o
  algoritmo escolhido entende, então com uma amostragem ela volta a pedir verossimilhanças. Antes, ela podia continuar pedindo
  novas probabilidades, que contavam como verossimilhanças. Com vários nós assim, cada um fica com os seus números, e o resto da rede muda o
  mínimo possível. As outras evidências são usadas primeiro. Probabilidades que dependem de outro nó só funcionam quando
  nenhum outro nó tem novas probabilidades. Desde o UnBBayes 4.53.0, os seus números também valem quando você inclui, muda ou
  remove outra evidência depois.
  Quando você propaga, o desenho ganha um nó para essa evidência. O nome dele começa com `V_`. Desde o UnBBayes 4.53.0, ele
  some quando você volta ao modo de edição, e os arquivos salvos nunca o têm.
- **Clique no nome de um nó** para selecioná-lo no desenho.

Depois clique em **Propagar as evidências** (ou tecle Ctrl + P). Para informar mais evidências, repita e propague de
novo.

Num diagrama de influência, uma decisão mostra o valor esperado de cada opção, também chamado de utilidade esperada.
Numa decisão que vem depois de outra ainda em aberto, o número de uma opção é o maior valor esperado que você ainda
pode alcançar se ficar com essa opção desde já, não importa o que descubra antes, e escolher a melhor opção em todas as
outras decisões. Tome as decisões na ordem delas, e cada uma mostra o que escolher naquele momento.

Algumas opções aparecem sem número:

- **impossível**: a opção não pode ser verdadeira junto com as evidências e por isso não tem valor esperado. A linha
  de status também avisa.
- **–**: você escolheu outra opção dessa decisão.
- **?**: o número ainda não pode ser calculado, porque parte das evidências depende de outra decisão ainda em aberto. A
  dica e a linha de status dizem o que fazer.

Se parte das evidências depende de uma decisão ainda em aberto, tome essa decisão primeiro. Até lá, os números dela
respondem a um "e se" e não dizem qual opção escolher. Cada número conta só os casos que terminam com esta evidência. Uma
opção pode parecer boa porque os casos ruins dela ficam de fora.

Enquanto uma decisão está em aberto, as probabilidades são as que você teria se a opção tivesse sido sorteada, todas com a
mesma chance, e você não soubesse qual saiu. Isso vale para os outros nós e para a probabilidade da evidência. Para ver as
probabilidades com uma opção, escolha essa opção.

### Limites a partir dos intervalos das tabelas

Se a rede foi salva com intervalos, uma caixa abaixo da árvore de evidências mostra a menor e a maior probabilidade de
cada estado do nó escolhido (a partir da versão 4.51.0). Esses limites mudam com **Propagar as evidências**, como as
probabilidades. Veja
[Veja quão certa é uma resposta](respostas-em-intervalo.md).

### Remover evidências

- **Reiniciar as crenças (Ctrl + R)** remove todas.
- Para remover a de um só nó, clique no nome dele na árvore de evidências e depois em **Remover a evidência do nó
  selecionado** (Ctrl + Shift + R). As probabilidades são propagadas de novo.

## Avaliar uma rede

**Avaliar rede probabilística** mede com que frequência os nós de evidência classificam corretamente um nó alvo. Os
passos e os números
estão em [Avaliar uma rede](avaliacao.md).

## Abrir e salvar

- **Arquivo > Abrir...** (Ctrl+O) abre uma rede: `.net`, `.net.gz`, `.xml` (XMLBIF) ou `.dne` (Netica).
- **Arquivo > Abrir exemplo...** lista as redes que vêm com o UnBBayes e com cada plug-in instalado, com uma busca. Enquanto
  nenhuma rede está aberta, a janela principal oferece três delas. Um exemplo abre como cópia: **Salvar** pergunta onde
  guardá-lo, e o próprio exemplo nunca muda.
- **Arquivo > Salvar** (Ctrl+S) grava no arquivo de onde a rede veio. Para uma rede nova, ou um formato que o editor não
  grava (`.dne`), ele pede antes um nome.
- **Arquivo > Salvar como...** (Ctrl+Shift+S) pede um nome. A extensão que você digita define o formato: `.net`, `.xml`,
  `.net.gz` ou `.fg`. O UnBBayes salva um arquivo `.fg`, mas não o abre: guarde também uma cópia em outro formato.
- **Quando o arquivo já existe**, o UnBBayes pergunta se você quer substituí-lo antes de gravar.
- **Quando o arquivo tem problemas que não impedem de abri-lo**, uma janela com o título *Aberto com avisos* os lista. A
  rede já está aberta, e você pode deixar a janela na tela enquanto confere cada um.
- **Arquivo > Arquivos Recentes** lista os arquivos abertos antes.
- **Fechar uma rede com mudanças não salvas** pergunta *Salvar as mudanças em asia.net?*, com **Salvar**, **Não salvar** e
  **Cancelar**. O que vale é o conteúdo: mudar algo e voltar atrás não conta, nem compilar ou informar evidências.
- **Quando um formato não guarda uma mudança**, a pergunta volta depois de salvar e diz o que falta. Um arquivo `.net`,
  por exemplo, não guarda o tamanho de um só nó; **Salvar como...** com `.xml` guarda.
- **As notas ficam num arquivo `.net`** (também `.net.gz`). Salvar como `.xml` ou `.fg` deixa de fora as notas da rede
  e dos nós (a explicação de um nó de explanação é guardada no `.xml`): uma linha abaixo da rede avisa, e ao fechar a
  janela o programa pergunta, citando as notas, mesmo que você não tenha mudado nada.
- **Sair** faz uma só pergunta, com a lista das redes que têm mudanças, cada uma com a opção **Salvar** marcada. O
  botão diz **Salvar e sair**, ou **Sair sem
  salvar** se nenhuma estiver marcada; **Continuar trabalhando** volta.

O que cada formato guarda e perde está em [Formatos de arquivo](referencia-formatos.md). Também dá para abrir
uma rede pela linha de comando: `java -jar unbbayes.jar -gui -n ARQUIVO` (veja as
[opções de linha de comando](instalar.md#opções-de-linha-de-comando)).

## Atalhos de teclado

| Teclas | Onde | Ação |
|---|---|---|
| Ctrl+N, Ctrl+O, Ctrl+S, Ctrl+Shift+S | em qualquer lugar | Nova rede, abrir, salvar, salvar como |
| F1 (⇧⌘/ no macOS) | em qualquer lugar | Guia do usuário (este site) |
| Ctrl+Z, Ctrl+Shift+Z | modo de edição | Desfazer, refazer |
| Ctrl+=, Ctrl+-, Ctrl+0, Ctrl+Shift+1 | janela da rede | Ampliar, reduzir, 100%, ajustar à janela |
| Ctrl+' | em qualquer lugar | Mostrar ou esconder a grade |
| Ctrl+C, Ctrl+X, Ctrl+V, Ctrl+A | área de desenho, modo de edição | Copiar, recortar, colar, selecionar tudo |
| Delete | área de desenho, modo de edição | Excluir a seleção |
| Ctrl+F, Ctrl+L | janela da rede | Buscar um nó, filtrar os nós |
| Enter | nome, descrição, célula da tabela | Aplicar o texto digitado |
| Ctrl+P | modo compilado | Propagar as evidências |
| Ctrl+R | modo compilado | Reiniciar as crenças (todas as evidências) |
| Ctrl+Shift+R | modo compilado | Remover a evidência do nó selecionado |

No macOS, use ⌘ no lugar de Ctrl.
