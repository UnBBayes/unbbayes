# Aprender uma rede a partir de dados

Você entrega ao UnBBayes uma tabela com 1.000 pacientes de uma clínica de doenças do tórax e ele aprende uma
rede bayesiana a partir dela: primeiro quais variáveis dependem de quais (a *estrutura*), depois as tabelas
de probabilidade. Em seguida você usa a rede aprendida como qualquer outra: insere evidências e lê as
probabilidades atualizadas. Leva uns dez minutos.

*In English: [Learn a network from data](../tutorials/learning.md).
Sem o editor, em código Java: [Aprender uma rede a partir de dados com a API](aprendizagem-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md): os dados vêm da mesma rede *Asia*. Os nomes de menus e
botões abaixo são os da interface em português; entre parênteses, os da interface em inglês.

<!-- tutorial-test: unbbayes.docs.LearningPageTest -->
<!-- The test learns from the same file with the dialog's default settings (LearnerDefaults), then reads the
     edges table and the probabilities table from this page and from docs/tutorials/learning.md and checks them
     (#414, #443, #1086, #1906). -->

!!! success "Verificado por um teste"
    As arestas aprendidas e cada probabilidade desta página são recalculados a partir de `Chest_Clinic.txt` a
    cada build por
    [`LearningPageTest`](../../modules/unbbayes.learning/src/test/java/unbbayes/docs/LearningPageTest.java):
    os números que você vê são os que o UnBBayes calcula.

## Instale o plug-in de aprendizagem

A aprendizagem é um plug-in. Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases),
baixe `unbbayes.learning-<versão>-dist.zip` e descompacte-o na pasta `plugins/` da sua pasta do UnBBayes.
Abra o UnBBayes de novo: o menu **Ferramentas** (*Tools*) passa a ter **Aprendizagem** (*Learning*),
**TAN**, **BAN** e **Virtual Evidence Learning**.

- **Arquivo > Abrir** (*File > Open*) de uma rede continua abrindo-a no editor de redes, sem perguntar qual
  leitor usar. Antes da versão 1.15.0, o plug-in perguntava "NET ou NET (Dirichlet dist.)" para todo arquivo
  `.net` ([#1852](https://github.com/UnBBayes/unbbayes/issues/1852)). O leitor Dirichlet agora só aceita os
  arquivos `.net` que têm tabelas de contagens.
- As janelas da aprendizagem seguem o idioma do UnBBayes, português ou inglês, e abrem centradas na janela do
  UnBBayes, que é a dona delas ([#492](https://github.com/UnBBayes/unbbayes/issues/492)). As figuras desta página
  estão em português; o [tutorial em inglês](../tutorials/learning.md) mostra as mesmas janelas em inglês.
- Desde a versão 1.16.0 os quatro itens do menu têm ícones desenhados em SVG
  ([#1806](https://github.com/UnBBayes/unbbayes/issues/1806)): ficam nítidos em qualquer escala da tela e seguem
  o tema claro ou escuro, como os ícones do próprio UnBBayes.

![O menu Ferramentas com os quatro itens da aprendizagem, Virtual Evidence Learning, BAN, TAN e Aprendizagem, cada um com o seu ícone](../assets/tutorials/learning-menu-pt/light/tools-menu.png#only-light)
![O menu Ferramentas com os quatro itens da aprendizagem, Virtual Evidence Learning, BAN, TAN e Aprendizagem, cada um com o seu ícone](../assets/tutorials/learning-menu-pt/dark/tools-menu.png#only-dark)

## Os dados

A pasta do plug-in tem o exemplo `examples/Chest_Clinic.txt`
(`plugins/unbbayes.learning-<versão>/examples/` na sua pasta do UnBBayes,
[`modules/unbbayes.learning/examples/Chest_Clinic.txt`](../../modules/unbbayes.learning/examples/Chest_Clinic.txt)
no código-fonte). É um arquivo de texto com um paciente por linha e uma coluna por variável, separadas por
espaços ou tabulações; a primeira linha tem os nomes das variáveis:

```text
Asia      Tuberculose  Fumante        Cance          TbOrca         XRay           Bronquite      Dispneia
No_Visit    Absent     Smoker         Absent         False          Normal         Present        Present
No_Visit    Absent     Smoker         Absent         False          Normal         Absent         Absent
...
```

O plug-in também lê **CSV com linha de cabeçalho** (`.csv`, ou qualquer arquivo cuja primeira linha tenha
vírgulas), como uma planilha o salva. Uma célula vazia é um valor ausente, e espaços dentro de um valor viram
`_`, então o estado `No visit` é lido como `No_visit`. Um código como `-99` para "desconhecido" é lido como um
estado, não como ausente: apague-o antes, ou, em Java, declare-o com `CsvDataSet.read(reader, "?", Set.of("-99"))`,
que também conta os valores ausentes de cada coluna ([#1308](https://github.com/UnBBayes/unbbayes/issues/1308)).

Um valor é lido como está escrito, com o sinal de mais: `+1` e `-1` são dois estados, `+1` e `-1`. Antes da
versão 1.15.0, `+1` era lido como um estado chamado `0.0`, e o resto da linha passava uma coluna para a frente
([#1539](https://github.com/UnBBayes/unbbayes/issues/1539)).

| Coluna | Variável da *Asia* | Estados |
|---|---|---|
| Asia | A, visitou a Ásia | `No_Visit`, `Visit` |
| Tuberculose | T, tuberculose | `Absent`, `Present` |
| Fumante | S, fumante | `Smoker`, `NonSmoker` |
| Cance | L, câncer de pulmão | `Absent`, `Present` |
| TbOrca | E, tuberculose ou câncer | `False`, `True` |
| XRay | X, raio X | `Normal`, `Abnormal` |
| Bronquite | B, bronquite | `Present`, `Absent` |
| Dispneia | D, dispneia | `Present`, `Absent` |

As variáveis são as da rede *Asia*, então dá para comparar o que o UnBBayes aprende com essa rede. Os estados
de cada variável são os valores encontrados na sua coluna.

## 1. Escolha os dados e as variáveis

1. Escolha **Ferramentas > Aprendizagem** (*Tools > Learning*).
2. Na janela de arquivos, abra `Chest_Clinic.txt`.
3. A primeira janela pergunta *Este é um arquivo compactado (uma coluna conta quantas vezes cada linha
   ocorre)?* (*Is this a compacted file...?*). Este arquivo não tem essa coluna: clique em **Não** (No). (Para
   um arquivo compactado, clique em **Sim** e escolha a coluna de contagem; uma coluna chamada `tot` ou `count`
   já vem escolhida. Essa coluna não aparece depois na lista de variáveis.)

![A pergunta "Este é um arquivo compactado?" com os botões Sim e Não](../assets/tutorials/learning-pt/light/01-compacted.png#only-light)
![A pergunta "Este é um arquivo compactado?" com os botões Sim e Não](../assets/tutorials/learning-pt/dark/01-compacted.png#only-dark)

4. A janela seguinte lista as colunas, todas marcadas: cada coluna marcada vira um nó. Deixe todas e clique em
   **OK**.

![A janela UnBBayes - Aprendizagem: as oito colunas de Chest_Clinic.txt, todas marcadas, e um botão OK](../assets/tutorials/learning-pt/light/02-variables.png#only-light)
![A janela UnBBayes - Aprendizagem: as oito colunas de Chest_Clinic.txt, todas marcadas, e um botão OK](../assets/tutorials/learning-pt/dark/02-variables.png#only-dark)

## 2. Escolha o algoritmo

A janela seguinte define como a estrutura é aprendida.

![A janela do algoritmo: a ordem das variáveis à esquerda; Scoring, GES e BIC à direita; botões Subir, Descer, Relações e Continuar; embaixo, desabilitados, o limite do PC-stable com a opção "Sem limite (pode ser lento)" e as opções de bootstrap](../assets/tutorials/learning-pt/light/03-algorithm.png#only-light)
![A janela do algoritmo: a ordem das variáveis à esquerda; Scoring, GES e BIC à direita; botões Subir, Descer, Relações e Continuar; embaixo, desabilitados, o limite do PC-stable com a opção "Sem limite (pode ser lento)" e as opções de bootstrap](../assets/tutorials/learning-pt/dark/03-algorithm.png#only-dark)

- **Paradigma** (Paradigm): *Scoring* procura a estrutura com a melhor pontuação; *IC* usa testes de
  independência condicional (algoritmos PC-stable e PC-stable-DAG; veja [PC-stable](#pc-stable) abaixo). Os
  antigos CBL-A e CBL-B não estão mais nesta lista; continuam na [API](aprendizagem-api.md).
- **Algoritmo** (Algorithm): o *GES*, o padrão, procura entre classes de equivalência em vez de redes e não
  precisa de ordem das variáveis; o *GES_DAG* faz a mesma busca e escolhe uma rede da classe (veja
  [GES](#ges) abaixo). O *K2* acrescenta pais a cada variável, uma de cada vez, enquanto a pontuação
  melhora; o *B* acrescenta, a cada passo, o melhor arco em qualquer lugar da rede. O *HillClimbing* também
  apaga e inverte arcos e não precisa de ordem; o *Tabu* continua depois do ponto em que o hill climbing
  para, aceitando alguns passos piores para achar uma rede melhor. O *MMHC* primeiro descobre, com testes
  de independência, quais variáveis estão ligadas, e depois faz o hill climbing só entre essas ligações
  (veja [MMHC](#mmhc) abaixo).
- **Métrica** (Metric): a pontuação. *MDL* (comprimento mínimo de descrição) premia o ajuste aos dados e
  penaliza tabelas complexas; *GH* e *GHS* são pontuações bayesianas. *BIC*, o padrão, é o MDL em logaritmos naturais,
  *AIC* penaliza menos e mantém mais arcos, *BDEU* é uma pontuação bayesiana que dá a mesma pontuação a
  redes equivalentes, e *K2* é o GH em logaritmos naturais. O algoritmo K2 só mantém um pai se ele aumenta
  a pontuação em mais de 10 elevado ao seu parâmetro (1 por padrão). As pontuações em logaritmos naturais
  valem 2,3 vezes as de base 10, então o mesmo limiar é mais fácil de passar e o K2 pode manter mais arcos
  com elas do que com o MDL ou o GH.
- **Ordem das variáveis** (a lista à esquerda): o K2 só deixa uma variável ter pais que vêm
  antes dela nesta lista. Selecione uma variável e clique em **Subir** (Up) ou **Descer** (Down) para movê-la.
  **Relações** (Relations) permite exigir arcos. O K2 é o algoritmo a escolher quando você conhece essa ordem,
  causas antes dos efeitos. Se você escolher o K2 sem mover nenhuma variável, o UnBBayes avisa que o K2 vai
  usar a ordem das colunas do arquivo, que você não escolheu, e oferece **Usar GES com BIC** (Use GES with BIC),
  **Rodar o K2 assim mesmo** (Run K2 anyway) ou **Definir a ordem** (Set the order).
- **Média sobre reamostras bootstrap** (Average over bootstrap resamples; só *Tabu* e *HillClimbing*): aprende a
  estrutura muitas vezes, em reamostras dos dados, e mantém os arcos em que a maioria concorda. Veja
  [Bootstrap na janela do algoritmo](#bootstrap-na-janela-do-algoritmo) abaixo.

O GES não precisa da ordem, então você pode deixar a lista como está. Mantenha o padrão, **Scoring**, **GES**
e **BIC**, e clique em **Continuar** (Continue).

Desde a versão 1.16.0 ([#883](https://github.com/UnBBayes/unbbayes/issues/883)), o *HillClimbing*, o *Tabu* e o
*GES* escolhem numa ordem fixa entre dois movimentos cujas pontuações diferem por menos de 1e-9; assim o ruído de
arredondamento nunca decide entre redes que se ajustam igualmente bem aos dados, e os mesmos dados dão a mesma rede
em qualquer computador. Em dados com esses quase-empates a rede pode ser diferente da que a versão 1.15.0
aprendia.

## 3. Confira a estrutura aprendida

O UnBBayes aprende a estrutura e a mostra na janela **Edição da Rede de Aprendizagem** (*Edit the Learned
Network*). Ainda dá para acrescentar arcos aqui com o primeiro botão da barra. Desde o UnBBayes 4.50.0 a janela
abre larga o bastante para a rede inteira ([#491](https://github.com/UnBBayes/unbbayes/issues/491)).

![A janela Edição da Rede de Aprendizagem: os nós aprendidos, todos os arcos com seta, dois deles tracejados, e dois botões na barra](../assets/tutorials/learning-pt/light/04-structure.png#only-light)
![A janela Edição da Rede de Aprendizagem: os nós aprendidos, todos os arcos com seta, dois deles tracejados, e dois botões na barra](../assets/tutorials/learning-pt/dark/04-structure.png#only-dark)

O arco Cance → Dispneia passa por trás de XRay: o único arco que chega a XRay ou sai dela é TbOrca → XRay. Arraste
XRay para baixo para ver o arco sozinho ([#2484](https://github.com/UnBBayes/unbbayes/issues/2484)).

As arestas aprendidas:

| De | Para | Aprendida como |
|---|---|---|
| Cance | TbOrca | arco |
| Tuberculose | TbOrca | arco |
| TbOrca | XRay | arco |
| Bronquite | Dispneia | arco |
| Cance | Dispneia | arco |
| Cance | Fumante | arco tracejado |
| Fumante | Bronquite | arco tracejado |

**Arcos tracejados.** O GES devolve uma *classe de equivalência*: as redes que se ajustam igualmente bem a
quaisquer dados. Os cinco arcos contínuos apontam para o mesmo lado em todas as redes da classe. Cance–Fumante
e Fumante–Bronquite não: os dados não dizem para que lado eles apontam. As tabelas de probabilidade precisam
de uma direção para cada arco, então o UnBBayes escolhe uma rede da classe, a mesma que ele dá em Java:
Cance → Fumante → Bronquite. Ele desenha esses dois arcos tracejados, e deixar o mouse sobre um deles diz por
quê. Você não precisa fazer nada com eles.

Você pode inverter um arco tracejado com um clique. Clique em Cance → Fumante, por exemplo, e ele vira
Fumante → Cance: o fumo passa então a causar o câncer e a bronquite, como na rede *Asia*, e a rede continua na
classe, então se ajusta aos dados exatamente tão bem. A única coisa que os dados descartam é apontar os dois
arcos tracejados para Fumante, o que faria do fumo um efeito comum do câncer e da bronquite; se os seus
cliques tirarem a rede da classe assim, o UnBBayes avisa quando você continua, e aprende as tabelas mesmo
assim ([#1906](https://github.com/UnBBayes/unbbayes/issues/1906)). O resto desta página mantém a rede como
ela vem. Inverter Cance → Fumante muda um pouco as probabilidades da seção 4: as tabelas são aprendidas com uma pequena contagem a priori, que soma
de outro jeito quando o arco aponta para o outro lado.

Compare as arestas com a rede *Asia*, `A → T`, `S → L`, `S → B`, `T → E`, `L → E`, `E → X`, `B → D` e
`E → D`:

- seis dos seus oito arcos foram encontrados, dois deles como arestas sem direção;
- falta `Asia → Tuberculose`: só 11 dos 1.000 pacientes visitaram a Ásia, poucos demais para mostrar que a
  visita importa;
- `Cance → Dispneia` ocupa o lugar de `TbOrca → Dispneia`: a tuberculose é tão rara nos dados que
  "tuberculose ou câncer" é quase sempre o mesmo que "câncer", e os dados não distinguem os dois.

Mais dados, ou uma restrição em **Relações**, corrigem os dois. A aprendizagem acha o que os dados
sustentam, não necessariamente as causas verdadeiras.

Se você conhece uma ordem, como aqui (as colunas já vão das causas aos efeitos: visita à Ásia, tuberculose,
fumo, câncer e depois os seus efeitos), o K2 é o outro caminho: escolha **K2** e **MDL**, responda **Rodar o
K2 assim mesmo** ao aviso, e o K2 aprende as mesmas sete ligações, cada uma com seta: os arcos contínuos como
acima, e os dois tracejados saindo de Fumante, a outra rede da classe citada acima.

## 4. Aprenda as probabilidades e use a rede

Clique no segundo botão da barra, **Remontar a estrutura da rede e voltar para o modo de edição** (*Rebuild net
structure and return to edit mode*). O UnBBayes aprende cada tabela de probabilidade com as contagens dos
dados e abre a rede, chamada **learned net**, já compilada: a árvore de evidências à esquerda, os nós com as
suas probabilidades à direita.

![A janela learned net, compilada: cada nó com as probabilidades dos seus estados](../assets/tutorials/learning-pt/light/05-learned.png#only-light)
![A janela learned net, compilada: cada nó com as probabilidades dos seus estados](../assets/tutorials/learning-pt/dark/05-learned.png#only-dark)

Agora o raio X de um paciente é anormal. Na árvore de evidências, em **XRay**, clique duas vezes em
**Abnormal** e depois em **Propagar as evidências** (*Propagate evidence*).

![Depois de XRay = Abnormal e Propagar as evidências: Cance fica Present com 46,17%](../assets/tutorials/learning-pt/light/06-xray.png#only-light)
![Depois de XRay = Abnormal e Propagar as evidências: Cance fica Present com 46,17%](../assets/tutorials/learning-pt/dark/06-xray.png#only-dark)

| Nó | Estado | Antes | Dado XRay = Abnormal |
|---|---|---|---|
| Asia | Visit | 1,10 % | 1,10 % |
| Tuberculose | Present | 0,70 % | 4,81 % |
| Fumante | Smoker | 48,67 % | 62,80 % |
| Cance | Present | 5,89 % | **46,17 %** |
| TbOrca | True | 6,45 % | 51,50 % |
| XRay | Abnormal | 12,13 % | 100,00 % |
| Bronquite | Present | 43,92 % | 47,98 % |
| Dispneia | Present | 41,63 % | 58,20 % |

A rede aprendida dá respostas próximas às da rede *Asia* de
[Sua primeira rede bayesiana](primeira-rede.md#4-insira-evidências-e-leia-as-probabilidades-a-posteriori),
que dá 48,87 % para câncer de pulmão depois de um raio X positivo. Já a visita à Ásia não muda: sem o arco
`Asia → Tuberculose`, a rede aprendida não consegue raciocinar da tuberculose de volta para a visita.

Para guardar a rede, escolha **Arquivo > Salvar como...** (*File > Save as...*) e salve-a como `.net`.

**A anotação *aprendida de um arquivo*.** Desde a versão 1.18.0 do plug-in, a rede tem uma anotação com os nomes das
colunas que você usou e um número aleatório. Ela não tem o nome do arquivo, o número de linhas nem nenhum valor. Com
ela, uma versão posterior do Assistente poderá perguntar a você antes que um modelo on-line veja uma rede aprendida dos
seus dados. **O Assistente ainda não pergunta.** O UnBBayes 4.52 também não salva a anotação, então ela some quando você
abre a rede de novo. Uma versão posterior a salva com a rede. Os nomes das colunas então continuam na anotação, mesmo
depois que você apaga os nós delas. Antes de compartilhar uma rede, abra o arquivo dela em um editor de texto e procure
por `FromFile`.

**Valores faltantes.** Um arquivo de dados marca um valor faltante com `?` (a pasta `examples` do plug-in tem
`contact-lenses_missing.txt`). As tabelas de probabilidade são então aprendidas com EM sobre a rede inteira:
cada rodada propaga cada linha incompleta pela rede e conta o que os seus valores conhecidos tornam provável,
até que as tabelas parem de mudar. Assim uma linha com um pai desconhecido ainda conta, pelo que os outros
valores dizem sobre esse pai. É o EM do `ParameterFitter` (veja a API em
[Aprender uma rede a partir de dados com a API](aprendizagem-api.md)); Ferramentas > Aprendizagem o usa desde a
versão 1.14.10 do plug-in (issue [#803](https://github.com/UnBBayes/unbbayes/issues/803)). A busca da
estrutura ainda preenche os valores faltantes uma família de cada vez. O `Chest_Clinic.txt` não tem valores
faltantes, então os números acima não mudam.

## PC-stable

O *PC-stable* (paradigma *IC*) remove o arco entre duas variáveis quando um teste G-quadrado as acha
independentes dados alguns dos seus vizinhos; depois orienta os arcos só onde os dados decidem a direção
(estruturas em V e regras de Meek). A caixa **Parâmetro** (Parameter) é o nível de significância: deixe-a
vazia para 0,05, ou digite um valor menor, como 0.01 (com ponto decimal), para manter mais arcos. O resultado é a
*classe de equivalência*: um arco cuja direção os dados não decidem aparece tracejado, apontando para o lado de
uma rede da classe, e você pode invertê-lo ([seção 3](#3-confira-a-estrutura-aprendida)). O *PC-stable-DAG*
também escolhe uma rede da classe, e desenha todos os seus arcos contínuos. O resultado não depende da ordem das variáveis. O PC-stable precisa de mais dados que as pontuações:
neste exemplo da Ásia ele só acha a estrutura verdadeira a partir de cerca de 100.000 linhas, porque a visita
à Ásia muda pouco a tuberculose, e a tuberculose muda pouco o "either". Um teste precisa de pelo menos 5 linhas para cada
grau de liberdade antes de poder manter um arco; assim, em dados largos e com poucas linhas, o PC-stable
descarta os arcos para os quais tem dados de menos, e termina em segundos onde poderia levar mais de meia hora.
A janela mostra esse limite abaixo da lista de algoritmos; marque **Sem limite (pode ser lento)** para testar
todos os pares mesmo assim, ou digite `0.01, rows=10` na caixa **Parâmetro** para outro limite (`rows=0` é o
mesmo que sem limite).

![A janela do algoritmo com o paradigma IC e o PC-stable escolhidos: abaixo da lista de algoritmos, o limite do PC-stable, 5 linhas por grau de liberdade, e a opção "Sem limite (pode ser lento)" estão habilitados](../assets/tutorials/learning-pt/light/07-pcstable.png#only-light)
![A janela do algoritmo com o paradigma IC e o PC-stable escolhidos: abaixo da lista de algoritmos, o limite do PC-stable, 5 linhas por grau de liberdade, e a opção "Sem limite (pode ser lento)" estão habilitados](../assets/tutorials/learning-pt/dark/07-pcstable.png#only-dark)

## GES

O *GES* (busca gulosa por equivalência, paradigma *Scoring*) acrescenta arcos enquanto a pontuação sobe e
depois os remove enquanto a pontuação sobe, mas anda entre *classes de equivalência*, os conjuntos de redes
que se ajustam igualmente bem a quaisquer dados, em vez de entre redes isoladas. Como o PC-stable, ele
devolve a classe: um arco cuja direção os dados não decidem recebe uma direção que não cria nova estrutura em V,
a mesma na janela e em Java ([#1672](https://github.com/UnBBayes/unbbayes/issues/1672),
[#1906](https://github.com/UnBBayes/unbbayes/issues/1906)), e a janela o desenha tracejado para que você possa
invertê-lo. O *GES_DAG* também escolhe uma rede da classe, e desenha todos os seus arcos contínuos. O GES é o
padrão da janela desde a versão 1.15.0 do plug-in ([#1083](https://github.com/UnBBayes/unbbayes/issues/1083));
a [seção 3](#3-confira-a-estrutura-aprendida) mostra os seus arcos tracejados nos dados deste tutorial. Use uma pontuação que dê a mesma
pontuação a redes equivalentes: *BIC*, *MDL*, *AIC* ou *BDEU* (não *GH* nem *K2*). A caixa **Parâmetro** (Parameter)
pode ter `maxMoves=N` para parar depois de N passos, e `turning=0` para deixar de fora a fase de inversão;
senão, deixe-a vazia. Desde a versão 1.16.0 do plug-in ([#1091](https://github.com/UnBBayes/unbbayes/issues/1091)),
depois de acrescentar e remover arestas o GES também tenta inverter cada arco que a classe obriga, e repete as
três fases enquanto alguma melhora a pontuação; assim ele sai de classes em que só acrescentar e remover arestas
ficaria preso. Ele também só pontua de novo os movimentos perto da última mudança, o que o torna várias vezes
mais rápido em redes do tamanho da Alarm. A ordem das variáveis não importa,
e os arcos obrigatórios e proibidos do botão **Relações** são mantidos. Em dados amostrados da rede Ásia, o
GES com BIC acha a classe verdadeira a partir de cerca de 50.000 linhas; na rede Alarm, de 37 variáveis, ele
acha 44 dos 46 arcos com 10.000 linhas, em uma fração de segundo.

## MMHC

O *MMHC* (max-min hill climbing, paradigma *Scoring*, [#832](https://github.com/UnBBayes/unbbayes/issues/832))
junta as duas abordagens. Primeiro, para cada
variável, testes G-quadrado acham seus vizinhos candidatos: as variáveis que continuam dependentes dela
qualquer que seja o subconjunto das outras mantido fixo. Duas variáveis só podem ser ligadas se cada uma é
candidata da outra. Depois o hill climbing com a **Métrica** (Metric) escolhida acrescenta, apaga e inverte arcos,
mas só entre variáveis ligadas. A busca fica muito menor e, com poucos dados, em geral mais precisa: com
2.000 casos da rede Alarm, de 37 variáveis, ela acha uma estrutura a 22 mudanças de arco da verdadeira com
BDEU, enquanto o hill climbing sobre todos os arcos fica a 63 mudanças. Os arcos exigidos e proibidos
(**Relações**) continuam valendo; um arco exigido é mantido mesmo se os testes não ligaram suas variáveis.

A caixa **Parâmetro** (Parameter) recebe opções separadas por vírgulas: `alpha=0.01` define o nível de significância
dos testes (0.05 por padrão; menor mantém menos ligações), `maxCond=3` limita quantas variáveis um teste pode
manter fixas, e `tabu=10` usa a busca tabu em vez do hill climbing. Deixe-a vazia para os padrões.

## Quão certos estão os dados sobre cada arco? (bootstrap)

Uma aprendizagem dá uma rede, mas não diz quanto cada arco depende dos casos que calharam de estar no arquivo.
O *bootstrap* responde a isso ([#833](https://github.com/UnBBayes/unbbayes/issues/833)): sorteia muitas
reamostras dos dados (com reposição, do mesmo tamanho do arquivo), aprende uma estrutura de cada uma e conta com
que frequência cada par de variáveis fica ligado (a *força*) e, quando fica, para que lado aponta o arco (a
*direção*). A *rede média* guarda as ligações que aparecem em mais da metade das redes. A janela do algoritmo
aprende a rede média ([Bootstrap na janela do algoritmo](#bootstrap-na-janela-do-algoritmo), abaixo); a força e a direção de
cada arco, por enquanto, só pela API, em Java: veja
[Quão certos estão os dados sobre cada arco?](aprendizagem-api.md#quão-certos-estão-os-dados-sobre-cada-arco-força-dos-arcos-por-bootstrap).

Com os 1.000 pacientes deste exemplo, o K2 e o MDL em 200 reamostras:

| Arco | Força | Direção |
|---|---:|---:|
| Bronquite → Dispneia | 1,00 | 1,00 |
| Cance → TbOrca | 1,00 | 0,99 |
| TbOrca → XRay | 1,00 | 0,99 |
| Fumante → Bronquite | 1,00 | 0,51 |
| Cance — Fumante | 0,99 | 0,50 |
| Tuberculose → TbOrca | 0,98 | 1,00 |
| Cance → Dispneia | 0,56 | 1,00 |
| TbOrca → Dispneia | 0,43 | 1,00 |

- Força 1,00: todas as 200 redes têm a ligação; os dados têm certeza dela.
- `Asia → Tuberculose` não aparece (menos de 10 % das redes): 11 visitas à Ásia são poucas demais.
- O segundo pai de Dispneia é incerto: `Cance → Dispneia` e `TbOrca → Dispneia` dividem as redes entre si. Uma
  aprendizagem só mostraria um dos dois arcos e esconderia a dúvida.
- A direção é contada na classe de equivalência de cada rede, então diz o que os *dados* decidem. O K2 sempre põe
  `Fumante → Bronquite`, porque Fumante vem antes no arquivo, mas a direção 0,51 mostra que os dados não
  distinguem esse arco de `Bronquite → Fumante`.

### Bootstrap na janela do algoritmo

Marque **Média sobre reamostras bootstrap** (Average over bootstrap resamples) na janela do algoritmo
([#1863](https://github.com/UnBBayes/unbbayes/issues/1863)). Ela é oferecida para o *Tabu* e o *HillClimbing*,
com a **Métrica** e o **Parâmetro** escolhidos, e fica desabilitada para os outros algoritmos. A janela aprende
uma estrutura de cada reamostra e passa adiante a rede média: cada arco aponta para o lado que a maioria das
redes aponta; um arco que os dados não conseguem orientar recebe uma direção que não cria nova estrutura em V,
e você ainda pode invertê-lo na janela seguinte. Três opções:

- **Reamostras** (Resamples; padrão 50): quantas redes aprender. Mais reamostras dão resultados mais estáveis e
  demoram mais.
- **Limiar de força do arco** (Arc-strength threshold; padrão 0,5): a fração das redes em que uma ligação
  precisa aparecer para ficar, de 0 até 1 (sem incluir o 1). 0,5 mantém as ligações achadas em mais da metade;
  um valor maior mantém menos arcos, aqueles de que os dados têm mais certeza.
- **Semente** (Seed; padrão 1): a semente dos sorteios. Os mesmos dados, opções e semente dão sempre a mesma
  rede; mude-a para ver quanto o resultado depende dos sorteios.

Custa cerca de *reamostras* vezes uma execução: a barra de progresso conta as reamostras, e **Cancelar
execução** (Cancel run) interrompe e volta para a janela, sem nada aprendido. Um arquivo compactado conta cada
linha tantas vezes quanto diz sua coluna de contagem, então dá a mesma rede que os mesmos dados escritos por
extenso. A média bootstrap precisa de dados completos: com valores ausentes (`?`), desmarque-a.

No [benchmark de aprendizagem](../developer/learning-benchmark.md) de 28 de dezembro de 2026 (em inglês), com 10.000 casos, a busca tabu
com BIC e média bootstrap sobre 50 reamostras (limiar 0,5, os padrões daqui) chegou um pouco mais perto da rede verdadeira do que a
busca tabu rodada uma vez na maior rede, a Alarm (37 variáveis): a 20,7 mudanças de arco, contra 23,0. Na Insurance (27 variáveis) as
duas ficaram iguais (28,3 e 28,7), e na Sachs (11 variáveis) a média ficou mais longe (17,3 contra 6,3). O GES com BIC, o algoritmo
padrão, ficou mais perto do que as duas na Alarm (9,0) e na Insurance (27,3). Cada número é a média de 3 sementes
([resultados](../developer/learning-benchmark-results.md), em inglês). Na Alarm, a média levou 6,5 segundos em vez de 0,1.

## Treinar uma rede com pistas incertas

**Ferramentas > Virtual Evidence Learning** preenche as tabelas de uma rede que você já tem, a partir de registros em que cada
pista é um número em vez de um estado: a chance, de 0 a 1, de a pista ser verdadeira. Esses números vêm, por exemplo, de um
detector. A rede precisa de um arco da classe para cada pista. O arquivo CSV tem a classe na primeira coluna:

```text
Tipo,Rapido,Grande
carro,0.9,0.2
carro,0.7,0.1
caminhao,0.2,0.95
```

Cada registro é um caso próprio. Para um estado da classe com *n* registros, a probabilidade aprendida de uma pista ser verdadeira
é (1 + a soma dos seus números) / (2 + *n*); aqui, P(Rapido é verdadeiro | Tipo = carro) = (1 + 0,9 + 0,7) / (2 + 2) = 0,65. As
tabelas que a rede tinha antes não contam.

**Qual estado conta como verdadeiro.** O estado cujo nome inteiro é *true*, *t*, *yes*, *1*, *verdadeiro*, *sim*, *present*
ou *presente*, se a pista tiver exatamente um estado assim; maiúsculas não importam. *1* só conta ao lado de *0*, e *t* só ao
lado de *f*, quando a pista tem apenas esses dois estados. Caso contrário, por exemplo com *baixo* e
*alto*, a janela pergunta uma vez, antes de mudar qualquer tabela, e cita cada pista nessa situação com o estado para o qual os
seus números vão contar: o primeiro estado que tem *true* no
nome ou se chama *T* ou *yes*, senão o último. Se esse não for o estado certo, escolha *Cancelar* e
mude o nome do certo para *true* ([#4532](https://github.com/UnBBayes/unbbayes/issues/4532)). Um programa em Java recebe um
aviso no lugar da pergunta, e pode indicar o estado com `setTrueState`. Uma célula vazia, ou um valor que não é um número de 0 a
1, é ignorada e listada em uma mensagem.

**O item do menu funciona a partir da versão 1.18.1.** Em todas as versões anteriores, ele parava com um erro logo depois da
escolha da rede ([#4521](https://github.com/UnBBayes/unbbayes/issues/4521)). **Se você treinou uma rede a partir de um programa
em Java** com uma versão anterior à 1.18.1, treine-a de novo: os números de todos os registros de uma classe eram
multiplicados, o que dava tabelas erradas sem nenhum aviso ([#4238](https://github.com/UnBBayes/unbbayes/issues/4238)).

## Aprender a partir de um programa ou de um assistente

Desde a versão 1.16.0 ([#1088](https://github.com/UnBBayes/unbbayes/issues/1088)) a mesma aprendizagem também
são três ações da camada de ações do UnBBayes, as chamadas que o servidor MCP, o Assistente e os programas Java
compartilham: `load_data` lê o arquivo deste tutorial (ou um arquivo CSV), `learn_network` aprende a estrutura e
as tabelas, como esta janela, e `fit_cpts` aprende só as tabelas de uma rede que você já tem, como uma que você
desenhou. Sem *a priori*, o `fit_cpts` soma um caso a cada célula da tabela, como esta janela; o parâmetro
`pseudocount` define outro número, como `1e-6`, para ter quase as frequências simples dos dados
([#2451](https://github.com/UnBBayes/unbbayes/issues/2451)). O
[tutorial da API](aprendizagem-api.md#aprenda-pela-camada-de-ações) roda as três ações
no `Chest_Clinic.txt`.

## Próximos passos

- [Aprender uma rede a partir de dados com a API](aprendizagem-api.md): os mesmos passos em
  código Java, e como acrescentar o que você sabe: arcos obrigatórios e proibidos, uma ordem das variáveis,
  probabilidades *a priori* tiradas de uma rede, tabelas a partir de contagens e valores ausentes (EM).
- [Learning](../wiki/unbbayes-learning.md) (em inglês): os outros algoritmos, TAN e BAN, valores ausentes e
  arquivos compactados.
