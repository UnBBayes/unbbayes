# Início rápido do MEBN: do download à primeira consulta

O caminho mais curto do zero até uma resposta de uma *rede bayesiana multi-entidade* (MEBN): baixar o UnBBayes e
o plug-in MEBN, abrir o exemplo *Starship*, carregar uma situação e perguntar quanto perigo a nossa nave corre.
São sete passos, cada um com uma coisa a fazer. A [última seção](#quanto-tempo-leva) diz quanto tempo eles levam.

*In English: [MEBN quick start](../get-started/mebn-quick-start.md).
Para entender cada parte do modelo, e para acrescentar uma evidência e perguntar de novo, siga depois
[Um primeiro modelo MEBN e uma consulta](mebn.md).*

<!-- tutorial-test: unbbayes.docs.MebnQuickStartPageTest -->
<!-- MebnQuickStartPageTest checks the answer table of this page and of docs/get-started/mebn-quick-start.md
     against the query, and that the example's files are where the page says. The timings are measured by
     tools/docs-screenshots/time-mebn-quick-start.sh (issue #1212). -->

!!! success "Verificado por um teste"
    A resposta no fim desta página é recalculada a partir de `StarTrek.ubf` a cada build por
    [`MebnQuickStartPageTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/docs/MebnQuickStartPageTest.java).

Você precisa do **Java 21**: `java -version` num terminal diz qual Java você tem
([Instalar e executar](instalar.md) explica como obtê-lo). Os nomes de menus e botões abaixo são os da interface
em português; entre parênteses, os da interface em inglês.

## 1. Baixe o UnBBayes

Na versão do núcleo no GitHub, por exemplo [v4.54.1](https://github.com/UnBBayes/unbbayes/releases/tag/v4.54.1),
baixe `unbbayes-<versão>.zip` (`unbbayes-4.54.1.zip`, 20 MB).

## 2. Baixe o plug-in MEBN

Na versão mais recente do **MEBN**, por exemplo
[mebn-v1.26.0](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.26.0), baixe
`unbbayes.prs.mebn-<versão>-dist.zip` (`unbbayes.prs.mebn-1.26.0-dist.zip`, 17 MB).

!!! tip "Pegue o mais novo"
    A versão do núcleo também tem um ZIP do MEBN, o que era o atual quando o núcleo saiu. Os dois servem para esta página, mas um
    mais antigo dá uma resposta um pouco diferente, e a versão do MEBN tem o mais novo.

!!! note "Qual núcleo"
    O MEBN 1.26.0 precisa do UnBBayes 4.53.0 ou mais novo. Num UnBBayes mais antigo, fique com o MEBN 1.25.0.

## 3. Descompacte os dois

Descompacte `unbbayes-<versão>.zip` onde quiser. Depois descompacte o ZIP do MEBN na pasta `plugins/` da pasta
criada. Num terminal:

```sh
unzip unbbayes-4.54.1.zip
unzip unbbayes.prs.mebn-1.26.0-dist.zip -d unbbayes-4.54.1/plugins
```

## 4. Abra o UnBBayes

Na pasta `unbbayes-<versão>/`, dê um duplo clique em `unbbayes.bat` (Windows) ou rode `./unbbayes.sh` (Linux e
macOS). A janela principal se abre.

## 5. Abra a MTheory Starship

Escolha **Arquivo > Abrir...** (*File > Open...*) e abra, dentro da pasta do UnBBayes,
`plugins/unbbayes.prs.mebn-<versão>/examples/mebn/StarTrek/StarTrek.ubf`. O editor MEBN se abre. (A imagem mostra
uma das suas MFrags, **DangerToSelf_MFrag**, que aparece com um duplo clique nela na árvore à esquerda; não é
preciso.)

![O editor MEBN com a MTheory Starship aberta](../assets/tutorials/mebn-pt/light/01-mtheory.png#only-light)
![O editor MEBN com a MTheory Starship aberta](../assets/tutorials/mebn-pt/dark/01-mtheory.png#only-dark)

## 6. Carregue a situação

O primeiro botão à direita de **KB: Default** é **Carregar Base de Conhecimento** (*Load Knowledge Base*).
Clique nele e abra `examples/mebn/StarTrek/KnowledgeBase_Situation1.plm`, na mesma pasta. Clique em **OK** na
mensagem de que ela foi carregada.

![A mensagem "Base de conhecimento carregado com sucesso" sobre o editor MEBN](../assets/tutorials/mebn-pt/light/02-kb-loaded.png#only-light)
![A mensagem "Base de conhecimento carregado com sucesso" sobre o editor MEBN](../assets/tutorials/mebn-pt/dark/02-kb-loaded.png#only-dark)

## 7. Faça a pergunta

Clique no primeiro botão da barra de ferramentas, **Executar Query** (*Execute Query*). Selecione
**DangerToSelf(s, t)** e clique na seta verde. Escolha **ST0** (a nossa nave) e **T0** (o primeiro instante) e
clique em **Executar Query**.

![A janela de consulta: DangerToSelf(s, t) selecionado](../assets/tutorials/mebn-pt/light/04-query-node.png#only-light)
![A janela de consulta: DangerToSelf(s, t) selecionado](../assets/tutorials/mebn-pt/dark/04-query-node.png#only-dark)

![A janela de consulta: Starship_label ST0 e TimeStep_label T0](../assets/tutorials/mebn-pt/light/05-query-arguments.png#only-light)
![A janela de consulta: Starship_label ST0 e TimeStep_label T0](../assets/tutorials/mebn-pt/dark/05-query-arguments.png#only-dark)

O UnBBayes monta a *rede bayesiana específica da situação* (SSBN) para a pergunta e a compila. A resposta é o
último nó da árvore à esquerda, **DangerToSelf__ST0_T0**:

![A SSBN compilada; a árvore à esquerda termina com DangerToSelf__ST0_T0, Un 74,43%](../assets/tutorials/mebn-pt/light/06-ssbn.png#only-light)
![A SSBN compilada; a árvore à esquerda termina com DangerToSelf__ST0_T0, Un 74,43%](../assets/tutorials/mebn-pt/dark/06-ssbn.png#only-dark)

| Nó | Estado | Probabilidade |
|---|---|---|
| DangerToSelf__ST0_T0 | Un | 74,43 % |
| DangerToSelf__ST0_T0 | Hi | 13,75 % |
| DangerToSelf__ST0_T0 | Medium | 7,05 % |
| DangerToSelf__ST0_T0 | Low | 4,76 % |

O perigo para a nossa nave é *Un* (inaceitável) com 74,43 %. [Um primeiro modelo MEBN e uma consulta](mebn.md)
explica por quê, e o que muda quando chega um novo relatório de sensor.

!!! note "74,51 % ou 74,58 % em vez de 74,43 %?"
    Você tem uma versão anterior do MEBN: a 1.23.3 responde 74,51 %, e a 1.23.2 e as mais antigas respondem 74,58 %. O
    modelo de exemplo delas tem um erro de digitação no script de `SRDistance`, e por isso um relatório de sensor não diz nada
    sobre a distância de uma nave ([#3149](https://github.com/UnBBayes/unbbayes/issues/3149)). As versões anteriores à 1.23.3 também
    mudam a ordem dos passos de tempo quando carregam a situação ([#3311](https://github.com/UnBBayes/unbbayes/issues/3311)). O MEBN
    1.24.0 e as versões seguintes não têm nenhuma das duas falhas.

## Quanto tempo leva

Esta página é a linha de base para as consultas MEBN sem interface gráfica da
[#358](https://github.com/UnBBayes/unbbayes/issues/358), cuja meta é uma primeira consulta em dez minutos ou menos
([#1212](https://github.com/UnBBayes/unbbayes/issues/1212)). O tempo tem duas partes: o que o programa faz e o
que você faz.

**O programa** leva cerca de 3 segundos no caminho todo, medidos no UnBBayes 4.49.0 com o MEBN 1.21.0
(os ZIPs publicados, conferidos pelo SHA-256), mediana de cinco execuções num computador Apple M5 Max (macOS, Java 21.0.13), por
[`time-mebn-quick-start.sh`](../../tools/docs-screenshots/time-mebn-quick-start.sh). O script descompacta os dois
arquivos, faz os passos 4 a 7 pelos mesmos menus e botões e para o relógio quando cada resultado aparece na tela:

| Passo | Tempo do programa (s) |
|---|---|
| 3. Descompactar o UnBBayes | 0,11 |
| 3. Descompactar o plug-in MEBN | 0,11 |
| 4. Abrir o UnBBayes, até a janela principal aparecer | 0,62 |
| 5. Abrir a MTheory | 0,33 |
| 6. Carregar a situação | 0,06 |
| 7. Fazer a pergunta: montar e compilar a SSBN | 1,65 |
| **Total** | **2,88** |

**Você** faz o resto, e isso é quase todo o tempo. Cada passo abaixo tem seus cliques (um duplo clique conta como
um), os caracteres que você digita e as vezes em que você precisa procurar algo. O *piso* é o que um usuário
experiente gasta com isso, pelo modelo de nível de teclas (Card, Moran e Newell, 1980: 1,3 s para apontar e
clicar, 0,28 s por caractere, 1,35 s para achar ou decidir). Ele não conta a leitura desta página nem os
downloads. Cada linha está arredondada ao segundo; o total, não.

| Passo | Cliques | Caracteres digitados | Coisas a achar | Piso (s) |
|---|---|---|---|---|
| 1. Baixe o UnBBayes | 2 | 0 | 1: o ZIP entre os arquivos da versão | 4 |
| 2. Baixe o plug-in MEBN | 2 | 0 | 2: a versão de plug-ins, depois o ZIP do MEBN entre 16 | 5 |
| 3. Descompacte os dois | 0 (num gerenciador de arquivos: 3) | 93 (os dois comandos `unzip` e Enter) | 1: a pasta `plugins/` | 27 |
| 4. Abra o UnBBayes | 0 (Windows: 1) | 36 (`cd unbbayes-4.49.0 && ./unbbayes.sh` e Enter) | 1 | 11 |
| 5. Abra a MTheory | 8 (Arquivo, Abrir..., cinco pastas, o arquivo) | 0 | 1: o arquivo, cinco pastas abaixo | 12 |
| 6. Carregue a situação | 3 (o botão, o arquivo, OK) | 0 | 1: um botão com ícone e sem texto | 5 |
| 7. Faça a pergunta | 9 (o botão, o nó, a seta, duas listas de dois cliques, Executar, a resposta na árvore) | 0 | 2: um botão sem texto, depois os argumentos | 14 |
| **Total** | **24** | **129** | **9** | **79** |

Um usuário experiente precisa então de cerca de 80 s com os comandos de terminal do passo 3, ou cerca de 57 s
descompactando num gerenciador de arquivos (3 cliques em vez de 93 caracteres), mais os downloads (36 MB: uns 6 s a 50 Mbit/s, 30 s a
10 Mbit/s). Quem faz pela primeira vez leva mais, e quanto mais é o que uma pessoa com um cronômetro precisa
medir. Ler a página em inglês do passo 1 até a resposta (270 palavras), a 200 palavras por minuto, acrescenta
cerca de 1,4 minuto.

Os passos mais lentos, e o que a #358 pode tirar:

- **Passo 2, achar o plug-in.** Ele está numa versão diferente da do núcleo, que também traz um ZIP do MEBN mais
  antigo. Quem começa precisa saber que o MEBN é um plug-in e qual dos dois ZIPs pegar.
- **Passo 5, abrir a MTheory.** O exemplo fica cinco pastas abaixo da pasta do plug-in, e o caminho tem a versão
  do plug-in.
- **Passos 6 e 7, achar os botões.** **Carregar Base de Conhecimento** e **Executar Query** têm ícone e não
  têm texto; esta página e o tutorial os indicam pela posição na barra de ferramentas.
- **O passo 7 é também o mais lento para o programa** (1,65 s), porque monta e compila a SSBN. Os
  passos anteriores levam 1,23 s juntos.

Para medir de novo, em outra versão ou outro computador:

```sh
tools/docs-screenshots/time-mebn-quick-start.sh unbbayes-4.49.0.zip unbbayes.prs.mebn-1.21.0-dist.zip 5
```
