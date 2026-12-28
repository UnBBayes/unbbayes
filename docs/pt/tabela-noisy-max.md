# Preencher uma tabela com Noisy-MAX

Um nó com muitos pais precisa de uma tabela grande: uma febre com três causas possíveis, cada uma presente ou
não, precisa de uma coluna para cada uma das 2 × 2 × 2 = 8 combinações, e um especialista raramente conhece
todas. O **Noisy-MAX** preenche a tabela inteira a partir de um número por causa: quão provável é o efeito
quando *só* aquela causa está presente. O plug-in *NoisyMax* acrescenta isso, e os parentes Noisy-MIN,
Noisy-XOR e Noisy-ADD, ao editor de tabelas. Leva uns dez minutos.

*In English: [Fill a table with Noisy-MAX](../tutorials/noisy-max.md).
Sem o editor, em código Java:
[Preencher uma tabela com Noisy-MAX com a API](tabela-noisy-max-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md), que mostra como abrir uma rede, compilá-la e inserir evidências.
Os nomes de menus e botões abaixo são os da interface em português; entre parênteses, os da interface em inglês.
As abas e os textos do plug-in aparecem em inglês em qualquer idioma
([#554](https://github.com/UnBBayes/unbbayes/issues/554)).

<!-- tutorial-test: unbbayes.docs.NoisyMaxPageTest -->
<!-- The test types the page's numbers into the table of Fever in the plug-in's Fever.net, fills the table with
     Noisy-MAX, compiles, enters Fever = yes, and checks the tables of this page and of
     docs/tutorials/noisy-max.md (#419, #443). -->

!!! success "Verificado por um teste"
    Cada número desta página é recalculado a partir de `Fever.net` a cada build por
    [`NoisyMaxPageTest`](../../modules/unbbayes.prs.bn.inference.extension.NoisyMax/src/test/java/unbbayes/docs/NoisyMaxPageTest.java):
    o que você vê é o que o UnBBayes calcula.

## Instale o plug-in

Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.prs.bn.inference.extension.NoisyMax-<versão>-dist.zip` e descompacte-o na pasta `plugins/` da sua
pasta do UnBBayes. Inicie o UnBBayes de novo. O plug-in não acrescenta menus: acrescenta abas ao lado da aba
**Tabela** de um nó (passo 1) e um algoritmo de inferência (passo 4).

## 1. Abra o exemplo

1. Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `Fever.net` da pasta `examples/` do plug-in:
   `plugins/unbbayes.prs.bn.inference.extension.NoisyMax-<versão>/examples/Fever.net`
   ([`Fever.net`](../../modules/unbbayes.prs.bn.inference.extension.NoisyMax/examples/Fever.net) no
   código-fonte).
2. Clique no nó **Fever** (febre).

![A rede Fever: Cold, Flu e Malaria apontam para Fever; a tabela de Fever, com todas as colunas em no = 1](../assets/tutorials/noisy-max-pt/light/01-table.png#only-light)
![A rede Fever: Cold, Flu e Malaria apontam para Fever; a tabela de Fever, com todas as colunas em no = 1](../assets/tutorials/noisy-max-pt/dark/01-table.png#only-dark)

Um paciente pode ter um resfriado (**Cold**, 30 % dos pacientes), gripe (**Flu**, 10 %) ou malária
(**Malaria**, 1 %), e qualquer um deles pode dar febre. Cada nó é `no` (não) ou `yes` (sim). A tabela de
**Fever** tem oito colunas, uma para cada combinação das três causas, e ainda está vazia: todas as colunas dizem
*sem febre*. Ao lado da aba **Tabela** (*Table*), o plug-in acrescenta três abas: **Noisy Average**,
**Noisy Min/Max/XOR/Add** e **Noisy OR+/OR-**. Cada aba tem seu próprio ícone. Desde o NoisyMax 0.2.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

## 2. Um número por causa

1. Clique na aba **Noisy Min/Max/XOR/Add**. **Distribution** já está em **NOISY_MAX**.
2. A tabela tem uma coluna por causa (aqui Malaria, Flu, Cold) e uma linha, o estado `yes` de Fever. Em cada
   célula, digite quão provável é uma febre quando *só* aquela causa está presente e tecle Enter:

| Causa | Febre só com esta causa |
|---|---|
| Malaria | 0,9 |
| Flu | 0,8 |
| Cold | 0,4 |

![A aba Noisy Min/Max/XOR/Add, NOISY_MAX, com 0,9, 0,8 e 0,4 digitados sob Malaria, Flu e Cold](../assets/tutorials/noisy-max-pt/light/02-noisy.png#only-light)
![A aba Noisy Min/Max/XOR/Add, NOISY_MAX, com 0,9, 0,8 e 0,4 digitados sob Malaria, Flu e Cold](../assets/tutorials/noisy-max-pt/dark/02-noisy.png#only-dark)

## 3. Preencha a tabela

1. Clique em **Confirmar** (*Confirm*). Isso substitui a tabela inteira de Fever.
2. Clique na aba **Tabela** (*Table*).

![A tabela de Fever depois de Confirmar: as oito colunas preenchidas](../assets/tutorials/noisy-max-pt/light/03-filled.png#only-light)
![A tabela de Fever depois de Confirmar: as oito colunas preenchidas](../assets/tutorials/noisy-max-pt/dark/03-filled.png#only-dark)

As oito colunas estão preenchidas. A linha `yes` diz, coluna por coluna:

| Cold | Flu | Malaria | Fever = yes |
|---|---|---|---|
| no | no | no | 0 |
| no | no | yes | 0,9 |
| no | yes | no | 0,8 |
| no | yes | yes | 0,98 |
| yes | no | no | 0,4 |
| yes | no | yes | 0,94 |
| yes | yes | no | 0,88 |
| yes | yes | yes | 0,988 |

Os três números que você digitou estão nas colunas com uma só causa. Para as outras, o Noisy-MAX supõe que cada
causa presente age sozinha e pode falhar sozinha: a gripe deixa de dar febre 20 % das vezes, a malária 10 %;
com as duas, o paciente escapa da febre só se as duas falharem, 0,2 × 0,1 = 0,02, e a febre tem probabilidade
0,98. Sem nenhuma causa não há febre. (Com dois estados, o Noisy-MAX é o conhecido *noisy-OR*.)

## 4. Compile e pergunte por quê

1. Clique em **Compilar rede bayesiana** (*Compile Bayesian Network*) na barra de ferramentas. Leia a
   probabilidade de febre em **Fever**.
2. O paciente tem febre: na árvore de evidências, sob **Fever**, dê um duplo clique em **yes**.
3. Clique em **Propagar as evidências** (*Propagate evidence*).

![Depois de Fever = yes e Propagar as evidências: Cold, Flu e Malaria com as novas probabilidades](../assets/tutorials/noisy-max-pt/light/04-fever.png#only-light)
![Depois de Fever = yes e Propagar as evidências: Cold, Flu e Malaria com as novas probabilidades](../assets/tutorials/noisy-max-pt/dark/04-fever.png#only-dark)

| Nó (estado yes) | Depois de compilar | Dado Fever = yes |
|---|---|---|
| Fever | 19,77 % | 100 % |
| Cold | 30 % | 68,74 % |
| Flu | 10 % | 41,76 % |
| Malaria | 1 % | 4,65 % |

Cerca de um paciente em cinco tem febre. Dada a febre, o resfriado é a causa mais provável: é uma causa fraca,
mas comum. A malária é a causa mais forte, e mesmo assim improvável, porque é rara.

O plug-in também acrescenta o algoritmo **Junction Tree with ICI** ao diálogo **Opções Globais** (*Global
Option*, o ícone de engrenagem na barra de ferramentas da janela da rede, aba **Algoritmo de Inferência**). Ele
usa a estrutura do Noisy-MAX para compilar mais barato nós com muitos pais. Com a rede compilada, ele mostra os
nós auxiliares que acrescenta (`Leak_Cold`, `Leak_Flu`, `Leak_Malaria`, `Partition_Leak_Flu`); eles somem no modo
de edição, e os quatro nós da rede ficam com as mesmas probabilidades de antes. A opção **Maior diferença do
Noisy-MAX (ε)** diz quão perto uma tabela precisa estar para contar como Noisy-MAX. Deixe-a como está: com um valor
maior, as probabilidades podem ficar erradas, sobretudo as de eventos raros.

## Problemas conhecidos

- [#554](https://github.com/UnBBayes/unbbayes/issues/554): os nomes das abas, os textos e os nomes das
  distribuições (*NOISY_MAX*) do plug-in estão em inglês em qualquer idioma.
- [#553](https://github.com/UnBBayes/unbbayes/issues/553): os pesos da aba **Noisy Average** não aceitam vírgula
  decimal (a aba **Noisy Min/Max/XOR/Add** desta página aceita).

## Próximos passos

- [Preencher uma tabela com Noisy-MAX com a API](tabela-noisy-max-api.md): a mesma tabela em código Java.
