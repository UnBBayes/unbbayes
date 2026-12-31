# Primeira rede, janela clássica

*Usa a janela nova do UnBBayes 5? Siga [os passos da janela nova](primeira-rede-5.md). Esta página é para o
UnBBayes 4 e para a janela clássica do 5.*

Este tutorial usa a *Asia*, a clássica rede da clínica de doenças do tórax de Lauritzen e Spiegelhalter
(1988). Você abre a rede nos exemplos, examina os nós, os estados e as tabelas de probabilidade, compila,
insere evidências e lê as probabilidades atualizadas. Leva uns dez minutos. A última parte mostra como
montar uma rede como essa do zero.

*In English: [Your first Bayesian network](../get-started/first-network.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md). Os nomes de menus e botões abaixo são os da
interface em português; entre parênteses, os da interface em inglês.

As capturas de tela seguem o visual claro ou escuro deste site; troque no botão no topo da página. O
UnBBayes também tem os dois temas: os botões de sol (**Tema claro**) e de lua (**Tema escuro**) da barra de
ferramentas.

<!-- tutorial-test: unbbayes.docs.FirstNetworkPageTest -->
<!-- The test reads the tables of sections 3 and 4 and the command-line output from this page and from
     docs/get-started/first-network.md, and checks every number against UnBBayes (#152, #410). -->

!!! success "Verificado por um teste"
    Cada probabilidade desta página é recalculada a partir de `examples/bn/net/asia.net` a cada build por
    [`FirstNetworkPageTest`](../../src/test/java/unbbayes/docs/FirstNetworkPageTest.java): os números que
    você vê são os que o UnBBayes calcula.

## A história

> Um paciente chega a uma clínica de doenças do tórax com falta de ar (*dispneia*). A dispneia pode ser
> causada por tuberculose, câncer de pulmão ou bronquite, ou por nenhuma delas. Uma viagem recente à Ásia
> aumenta a chance de tuberculose; fumar aumenta a chance de câncer de pulmão e de bronquite. Um raio X do
> tórax não distingue tuberculose de câncer de pulmão.

A rede tem oito nós, cada um com os estados `yes` (sim) e `no` (não). Os nomes e descrições estão em inglês
no arquivo:

| Nó | Descrição | Significado | Pais |
|---|---|---|---|
| A | Visit to Asia? | Visitou a Ásia? | |
| S | Smoker? | Fumante? | |
| T | Has tuberculosis | Tem tuberculose | A |
| L | Has lung cancer | Tem câncer de pulmão | S |
| B | Has bronchitis | Tem bronquite | S |
| E | Tuberculosis or cancer | Tuberculose ou câncer | T, L |
| X | Positive X-ray? | Raio X positivo? | E |
| D | Dyspnoea? | Dispneia? | B, E |

Um arco (seta) vai de cada pai ao seu filho: `A → T`, `S → L`, `S → B`, `T → E`, `L → E`, `E → X`,
`B → D` e `E → D`.

## 1. Abra o exemplo

Se a sua versão tem **Arquivo > Abrir exemplo...** (*File > Open Example...*), escolha essa opção, selecione *Clínica
torácica* e clique em **Abrir**. Enquanto nenhuma rede está aberta, um clique em *Clínica torácica* no meio da janela faz
o mesmo. O exemplo abre como cópia: ao salvar, o UnBBayes pergunta onde guardar.

![A janela principal sem nenhuma rede aberta: criar uma rede, abrir uma ou experimentar Clínica torácica, Prospecção de petróleo ou Compra de carro](../assets/open-example/1-start-pt-light.png#only-light)
![A janela principal sem nenhuma rede aberta: criar uma rede, abrir uma ou experimentar Clínica torácica, Prospecção de petróleo ou Compra de carro](../assets/open-example/1-start-pt-dark.png#only-dark)

Em uma versão mais antiga, abra o arquivo:

1. Escolha **Arquivo > Abrir...** (*File > Open...*).
2. Vá à pasta `examples/bn/net/` da pasta do UnBBayes e abra `asia.net`.

Ou inicie o UnBBayes já com o arquivo: `java -jar unbbayes.jar -gui -n examples/bn/net/asia.net`.

A mesma rede está em [`examples/bn/net/asia.net`](../../examples/bn/net/asia.net) no código-fonte, e no
formato XMLBIF em `examples/bn/xml-bif/asia.xml`.

**Ou abra pela galeria.** Escolha **Arquivo > Abrir da galeria...** (*File > Open from Gallery...*), selecione *Asia (chest clinic)* na lista e clique em **Abrir**. O UnBBayes mostra antes o crédito, a fonte e a licença do modelo, baixa o arquivo da fonte no seu computador, confere com o SHA-256 fixado e o abre. Veja [Abrir um modelo da galeria](abrir-da-galeria.md) (disponível a partir do UnBBayes 4.50.0).

![A janela Abrir da galeria com Asia selecionado: crédito, fonte e licença à direita](../assets/gallery-desktop/open-from-gallery-pt.png#only-light)
![A janela Abrir da galeria com Asia selecionado: crédito, fonte e licença à direita](../assets/gallery-desktop/open-from-gallery-pt-dark.png#only-dark)

**Ou baixe pela galeria.** Em [Baixar um modelo da galeria](galeria-baixar.md), clique em **Baixar .net** no item *Asia (chest clinic)*. Depois escolha **Arquivo > Abrir...** (*File > Open...*), vá à sua pasta de downloads e abra `asia.net`. Abre também em versões antigas: conferido até o UnBBayes 4.22. É a mesma rede; o arquivo também traz o crédito dos autores e a fonte nas propriedades da rede.

![O item Asia na página de download da galeria: tamanho, os botões Baixar .net e Fonte, e o crédito](../assets/tutorials/first-network-gallery-pt/light/gallery-download.png#only-light)
![O item Asia na página de download da galeria: tamanho, os botões Baixar .net e Fonte, e o crédito](../assets/tutorials/first-network-gallery-pt/dark/gallery-download.png#only-dark)

![Arquivo > Abrir... com asia.net selecionado na pasta de downloads](../assets/tutorials/first-network-gallery-pt/light/gallery-download-open.png#only-light)
![Arquivo > Abrir... com asia.net selecionado na pasta de downloads](../assets/tutorials/first-network-gallery-pt/dark/gallery-download-open.png#only-dark)

![A rede Asia aberta no modo de edição: oito nós, A, S, T, L, B, E, X e D, ligados por setas](../assets/tutorials/first-network-pt/light/01-open.png#only-light)
![A rede Asia aberta no modo de edição: oito nós, A, S, T, L, B, E, X e D, ligados por setas](../assets/tutorials/first-network-pt/dark/01-open.png#only-dark)

Abre-se uma janela **Chest-clinic [asia.net]** no *modo de edição*: os nós aparecem como elipses com seus
nomes, e os arcos como setas.

## 2. Nós, estados e tabelas de probabilidade

Clique num nó para selecioná-lo. O nome e a descrição aparecem nos campos **Nome** e **Descrição**, e a
*tabela de probabilidades condicionais* (TPC, ou CPT em inglês) aparece na aba **Tabela** acima do desenho.
Se um nó não estiver visível (`X` e `D` ficam embaixo), role a área de desenho ou maximize a janela.

![O nó D selecionado: nome e descrição no topo e sua tabela de probabilidades, com uma coluna para cada combinação de B e E](../assets/tutorials/first-network-pt/light/02-table.png#only-light)
![O nó D selecionado: nome e descrição no topo e sua tabela de probabilidades, com uma coluna para cada combinação de B e E](../assets/tutorials/first-network-pt/dark/02-table.png#only-dark)

- Um nó sem pais tem uma única linha: suas probabilidades *a priori*. `A` (visitou a Ásia?) é `yes` com
  probabilidade 0,01; `S` (fumante?) é `yes` com 0,5.
- Um nó com pais tem uma coluna para cada combinação dos estados dos pais. Cada coluna soma 1. A tabela de
  `D` (dispneia?), cujos pais são `B` e `E`:

    | D | B = yes, E = yes | B = yes, E = no | B = no, E = yes | B = no, E = no |
    |---|---|---|---|---|
    | yes | 0,9 | 0,8 | 0,7 | 0,1 |
    | no | 0,1 | 0,2 | 0,3 | 0,9 |

  Leia a primeira coluna assim: *se o paciente tem bronquite e tem tuberculose ou câncer, a probabilidade
  de dispneia é 0,9*.
- `E` (tuberculose ou câncer) é um OU lógico: é `yes` com probabilidade 1 quando `T` ou `L` é `yes`, e 0
  caso contrário.

As demais tabelas:

| Nó | Probabilidade de `yes` |
|---|---|
| T | 0,05 se A = yes; 0,01 se A = no |
| L | 0,1 se S = yes; 0,01 se S = no |
| B | 0,6 se S = yes; 0,3 se S = no |
| X | 0,98 se E = yes; 0,05 se E = no |

Para mudar uma probabilidade, dê um duplo clique na célula, digite o novo valor e tecle **Enter**. Os
botões **+** (Adicionar estado) e **−** (Remover estado), ao lado do campo Nome, acrescentam e removem
estados do nó selecionado.

## 3. Compile

Clique no botão **Compilar rede bayesiana** (*Compile Bayesian Network*) da barra de ferramentas da janela
(passe o mouse sobre os botões para ver seus nomes). O UnBBayes monta uma *árvore de junção*, a estrutura que
usa para calcular as probabilidades, e passa ao *modo compilado*:

- à esquerda, a *árvore de evidências* lista cada nó pelo nome (`X`, `B`, ...) com a probabilidade de
  cada estado em porcentagem e uma barra (`yes 11,03%`);
- à direita, a rede, com cada nó desenhado como uma caixa com seus estados, probabilidades e barras.

![Modo compilado: a árvore de evidências à esquerda e a rede à direita, cada nó com as probabilidades de yes e no](../assets/tutorials/first-network-pt/light/03-compiled.png#only-light)
![Modo compilado: a árvore de evidências à esquerda e a rede à direita, cada nó com as probabilidades de yes e no](../assets/tutorials/first-network-pt/dark/03-compiled.png#only-dark)


Antes de qualquer evidência, estas são as probabilidades a priori de `yes`:

| Nó | P(yes) |
|---|---|
| A Visitou a Ásia? | 1,00 % |
| S Fumante? | 50,00 % |
| T Tem tuberculose | 1,04 % |
| L Tem câncer de pulmão | 5,50 % |
| B Tem bronquite | 45,00 % |
| E Tuberculose ou câncer | 6,48 % |
| X Raio X positivo? | 11,03 % |
| D Dispneia? | 43,60 % |

Para voltar a editar a rede, clique em **Retornar ao modo de edição** (*Return to edit mode*).

## 4. Insira evidências e leia as probabilidades a posteriori

O raio X do paciente deu positivo.

1. Na árvore de evidências, sob **X**, dê um duplo clique no estado **yes**. Ele passa a `yes 100%`, e `X` ganha
   uma marca de verificação e uma borda verde: tem uma evidência (um *achado*, *finding*). Os outros nós ainda não mudam.
2. Clique em **Propagar as evidências** (*Propagate evidence*), ou tecle Ctrl + P.

Todas as probabilidades são atualizadas dada a evidência: são as probabilidades *a posteriori*.

| Nó | P(yes) antes | P(yes \| X = yes) |
|---|---|---|
| T Tem tuberculose | 1,04 % | **9,24 %** |
| L Tem câncer de pulmão | 5,50 % | **48,87 %** |
| B Tem bronquite | 45,00 % | **50,63 %** |
| E Tuberculose ou câncer | 6,48 % | 57,60 % |
| S Fumante? | 50,00 % | 68,78 % |
| D Dispneia? | 43,60 % | 64,08 % |
| A Visitou a Ásia? | 1,00 % | 1,32 % |

![Depois de X = yes e Propagar as evidências: T fica em 9,24%, L em 48,87% e B em 50,63%](../assets/tutorials/first-network-pt/light/04-xray.png#only-light)
![Depois de X = yes e Propagar as evidências: T fica em 9,24%, L em 48,87% e B em 50,63%](../assets/tutorials/first-network-pt/dark/04-xray.png#only-dark)

O raio X positivo torna o câncer de pulmão cerca de nove vezes mais provável e também aumenta a
tuberculose. A bronquite muda menos: o raio X não depende dela, só do fumo, que o raio X torna mais
provável.

Acrescente outras evidências do mesmo modo. O paciente também tem dispneia (`D = yes`) e depois conta que
visitou a Ásia recentemente (`A = yes`):

| Nó | X = yes | X = yes, D = yes | X = yes, D = yes, A = yes |
|---|---|---|---|
| T Tem tuberculose | 9,24 % | 11,39 % | **39,17 %** |
| L Tem câncer de pulmão | 48,87 % | 62,13 % | **44,43 %** |
| B Tem bronquite | 50,63 % | 68,19 % | 62,88 % |
| E Tuberculose ou câncer | 57,60 % | 72,87 % | 81,38 % |
| S Fumante? | 68,78 % | 78,56 % | 70,20 % |

A viagem à Ásia torna a tuberculose muito mais provável e o câncer de pulmão *menos* provável, embora nada
tenha sido dito sobre o fumo: a tuberculose agora *explica* o raio X (em inglês, *explaining away*). Esse
raciocínio nos dois sentidos, das causas aos efeitos e de volta, é o que uma rede bayesiana faz.

![Com X, D e A iguais a yes: T sobe para 39,17% e L cai para 44,43%](../assets/tutorials/first-network-pt/light/05-explaining-away.png#only-light)
![Com X, D e A iguais a yes: T sobe para 39,17% e L cai para 44,43%](../assets/tutorials/first-network-pt/dark/05-explaining-away.png#only-dark)

Para recomeçar, clique em **Reiniciar as crenças** (*Reset beliefs*, Ctrl + R), que remove todas as
evidências. Para remover a evidência de um só nó, clique no nome dele na árvore de evidências e depois em
**Remove evidência do nó selecionado** (*Remove evidence of selected node*, Ctrl + Shift + R); as
probabilidades são atualizadas na hora.

## 5. Monte a rede você mesmo

Para criar a rede do zero:

1. **Arquivo > Novo... > BN** (*File > New... > BN*) abre uma rede vazia no modo de edição.
2. Clique em **Inserir variável de probabilidade** (*Insert probabilistic variable*) na barra de
   ferramentas e depois na área de desenho para colocar um nó. Um nó novo recebe o nome `C` seguido de um
   número e os estados `false` e `true`.
3. Com o nó selecionado, digite o nome (por exemplo `A`) em **Nome** e tecle **Enter**; depois a
   descrição (`Visit to Asia?`) em **Descrição** e tecle **Enter**. Para renomear um estado, dê um duplo
   clique nele na primeira coluna da tabela, digite `yes` (ou `no`) e tecle **Enter**; use **+** e **−**
   para ter mais ou menos estados.
4. Clique em **Inserir Arco** (*Insert edge*) e arraste de um pai até o filho (por exemplo de `A` até `T`).
   A tabela do filho ganha uma coluna para cada estado do novo pai.
5. Preencha cada tabela com os números acima. Cada coluna deve somar 1. A tabela de um nó novo começa
   com `false` = 1 e `true` = 0.
6. Compile e compare suas probabilidades com as desta página.
7. Salve com **Arquivo > Salvar como...** (*File > Save as...*) e um nome de arquivo terminado em `.net`.
   O formato `.net` (Hugin) guarda nós, estados, tabelas e posições; o XMLBIF (`.xml`) e o `.net.gz` também
   estão disponíveis. O que cada formato guarda está em [Formatos de arquivo](referencia-formatos.md).
8. Feche a janela da rede. Se você mudou algo depois de salvar, o UnBBayes pergunta antes: **Salvar**, **Não
   salvar** ou **Cancelar**. Compilar e informar evidências não são mudanças, porque o arquivo não as guarda.

![Salvar as mudanças em asia.net? Cancelar, Não salvar, Salvar](../assets/unsaved-changes/close-pt-light.png#only-light)
![Salvar as mudanças em asia.net? Cancelar, Não salvar, Salvar](../assets/unsaved-changes/close-pt-dark.png#only-dark)

Ao sair, o UnBBayes pergunta uma única vez sobre todas as redes com mudanças. Deixe **Salvar** marcado nas que
você quer guardar.

![Sair do UnBBayes? asia.net e ChestClinic.net têm mudanças que não foram salvas, cada uma com Salvar marcado. Continuar trabalhando, Salvar e sair](../assets/unsaved-changes/quit-pt-light.png#only-light)
![Sair do UnBBayes? asia.net e ChestClinic.net têm mudanças que não foram salvas, cada uma com Salvar marcado. Continuar trabalhando, Salvar e sair](../assets/unsaved-changes/quit-pt-dark.png#only-dark)

## 6. Experimente um modelo maior

A Asia tem oito nós. O UnBBayes também traz cinco modelos maiores da [galeria](galeria.md), em
`examples/gallery/bnlearn/`. O *Insurance* tem 27 nós e 52 arcos. Ele estima os custos de um sinistro de
seguro de carro a partir do motorista, do carro e de onde ele fica guardado (modelo de J. Binder,
D. Koller, S. Russell e K. Kanazawa, 1997).

1. Escolha **Arquivo > Abrir...** (*File > Open...*), vá a `examples/gallery/bnlearn/` e abra `insurance.net`.
2. Compile.
3. Na árvore de evidências, abra **Age** e dê um duplo clique em **Adolescent**; depois clique em
   **Propagar as evidências**.
4. Abra **Accident** e compare seus estados com os de antes do achado:

| Accident | Antes | Age = Adolescent |
|---|---:|---:|
| None | 71,59 % | 58,09 % |
| Mild | 8,85 % | 12,59 % |
| Moderate | 8,03 % | 11,80 % |
| Severe | 11,53 % | 17,52 % |

Nada foi informado sobre como o adolescente dirige, mas a chance de nenhum acidente cai mais de 13
pontos. Neste modelo, a idade define a aversão a risco e a habilidade do motorista, estas definem a
qualidade da direção, e a qualidade da direção é uma das causas de Accident.

![Insurance compilado, com Age = Adolescent: a árvore de evidências à esquerda mostra as crenças de Accident](../assets/tutorials/first-network-bigger-pt/light/06-insurance.png#only-light)
![Insurance compilado, com Age = Adolescent: a árvore de evidências à esquerda mostra as crenças de Accident](../assets/tutorials/first-network-bigger-pt/dark/06-insurance.png#only-dark)

Os outros quatro são Sachs, CHILD, Hailfinder e Win95pts. A [lista da galeria](galeria.md) traz as
fontes e os créditos de cada um.

## Confira pela linha de comando

O UnBBayes também roda sem o editor. Escreva as evidências num arquivo de texto, uma linha `NÓ: ESTADO` por
evidência:

```text title="evidencias.txt"
# o raio X deu positivo
X: yes
```

Depois execute, na pasta do UnBBayes (veja as [opções de linha de comando](instalar.md#opções-de-linha-de-comando)):

```sh
java -jar unbbayes.jar -n examples/bn/net/asia.net -i evidencias.txt -q T -q L -q B
```

```text
T=0.092410885,0.9075892
L=0.48871142,0.51128864
B=0.5063262,0.49367386
```

Cada linha dá as probabilidades dos estados `yes` e `no`: P(T = yes | X = yes) = 0,0924,
P(L = yes | X = yes) = 0,4887, P(B = yes | X = yes) = 0,5063, os números do passo 4. Essa saída foi gerada
pelo código atual, conferido a cada compilação, e a 4.22.18 (2020) dá os mesmos números.

## Próximos passos

- Abra os outros exemplos em `examples/bn/`, por exemplo `alarm.net` em `net/` ou `WetGrass.xml` em
  `xml-bif/`.
- [The Bayesian network editor](../user-guide/editor.md) (em inglês): todos os menus, botões e atalhos.
- [Modelling](../modelling/index.md) (em inglês): MEBN/PR-OWL, aprendizagem e amostragem.
- [Developer](../developer/index.md) (em inglês): fazer o mesmo em Java com
  [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md).

## Referência

S. L. Lauritzen e D. J. Spiegelhalter (1988). Local computations with probabilities on graphical structures
and their application to expert systems. *Journal of the Royal Statistical Society, Series B*, 50(2),
157–224.
