# Experimentar os plug-ins de metáfora

!!! warning "Experimental"
    Os plug-ins de metáfora são experimentais: funcionam, mas suas janelas são antigas, traduzidas só em parte
    e pouco polidas ([#422](https://github.com/UnBBayes/unbbayes/issues/422)). Veja
    [Problemas conhecidos](#problemas-conhecidos).

Uma *metáfora* esconde a rede bayesiana atrás de um formulário. Você marca o que observou numa árvore de
achados, clica num botão e lê uma lista de respostas prováveis e não prováveis, com uma explicação. O UnBBayes
tem duas:

- **Medical Metaphor** (metáfora médica, `unbbayes.metaphor`), feita para diagnosticar cardiopatias
  congênitas: os achados e diagnósticos vêm da rede, e cada diagnóstico tem uma descrição e um laudo escritos;
- **AFIN Metaphor** (`unbbayes.metaphor.afin`), uma variante feita para um projeto de identificação humana,
  que funciona com qualquer rede.

Nesta página, os achados de uma criança apontam, passo a passo, para uma cardiopatia; depois a metáfora AFIN lê
a rede *Asia*. Leva uns cinco minutos.

*In English: [Try the metaphor plug-ins](../tutorials/metaphor.md).
Sem a janela, em código Java (em inglês): [The metaphor plug-ins with the API](../tutorials/metaphor-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md). A parte AFIN usa a rede *Asia* de
[Sua primeira rede bayesiana](primeira-rede.md). Os nomes de menus e botões abaixo são os da interface em
português; entre parênteses, os da interface em inglês. Os itens de menu dos dois plug-ins têm o mesmo nome nas
duas línguas.

<!-- tutorial-test: unbbayes.docs.MetaphorPageTest -->
<!-- MetaphorPageTest (modules/unbbayes.metaphor) checks the diagnoses table and AfinMetaphorPageTest
     (modules/unbbayes.metaphor.afin) the AFIN table, on this page and on docs/tutorials/metaphor.md (#505, #443). -->

!!! success "Verificado por um teste"
    Toda probabilidade desta página é recalculada a cada build: as da metáfora médica por
    [`MetaphorPageTest`](../../modules/unbbayes.metaphor/src/test/java/unbbayes/docs/MetaphorPageTest.java), as
    da metáfora AFIN por
    [`AfinMetaphorPageTest`](../../modules/unbbayes.metaphor.afin/src/test/java/unbbayes/docs/AfinMetaphorPageTest.java),
    com as próprias classes de árvore dos plug-ins. Veja os outros em [Tutoriais](../tutorials/index.md).

## Instalar os plug-ins

Na [versão do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.metaphor-<versão>-dist.zip` e `unbbayes.metaphor.afin-<versão>-dist.zip` e descompacte-os na pasta
`plugins/` da sua pasta do UnBBayes. Inicie o UnBBayes de novo (`unbbayes.sh`, ou `unbbayes.bat` no Windows):
o menu **Ferramentas** (Tools) passa a ter **Medical Metaphor** e **AFIN Metaphor**. Cada plug-in funciona
sozinho.

Para projetos Java, o Medical Metaphor também está no Maven Central, como `org.unbbayes:unbbayes.metaphor` (a
partir da 1.3.0; veja o `README.txt` do módulo para a dependência).

### Encontre os plug-ins

Abra o menu **Ferramentas** (*Tools*): **Medical Metaphor** e **AFIN Metaphor** têm cada um o seu ícone. Desde Medical Metaphor e AFIN Metaphor 1.3.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

![O menu Ferramentas com Medical Metaphor e AFIN Metaphor e seus ícones](../assets/tutorials/metaphor-pt/light/00-menu.png#only-light)
![O menu Ferramentas com Medical Metaphor e AFIN Metaphor e seus ícones](../assets/tutorials/metaphor-pt/dark/00-menu.png#only-dark)

## A rede

O exemplo da metáfora médica é `examples/bn/net/Cardio7Final4.net`, na sua pasta do UnBBayes. Tem 31
*achados*, coisas que um médico observa, cada um com os estados *Sim* e *Não*, agrupados numa árvore: exames
complementares (raio X, ECG), história clínica e exame físico. E tem 8 *diagnósticos*, cardiopatias congênitas,
cada um com uma descrição e, para cada achado que o apoia ou o exclui, uma frase do laudo.

Os achados são os nós de tipo *descrição* da rede, e os diagnósticos os nós de tipo *explicação* (veja as
propriedades de **Explicação** do nó no editor). Qualquer rede com esses nós funciona na metáfora médica.

## 1. Abrir a rede

1. Escolha **Ferramentas > Medical Metaphor** (Tools > Medical Metaphor). Abre-se a janela **Metáfora** (Metaphor).
2. Clique no primeiro botão da barra dela (uma pasta aberta) e abra `examples/bn/net/Cardio7Final4.net`.

A aba **Entrada de evidencias** mostra a árvore de achados, toda aberta. Cada achado tem uma caixa por estado.

![A janela Metaphor: a árvore de achados de Cardio7Final4.net, com Síndrome de Down e seus estados Sim e Não](../assets/tutorials/metaphor-pt/light/01-findings.png#only-light)
![A janela Metaphor: a árvore de achados de Cardio7Final4.net, com Síndrome de Down e seus estados Sim e Não](../assets/tutorials/metaphor-pt/dark/01-findings.png#only-dark)

## 2. Inserir um achado

A criança tem síndrome de Down. Em **História Clinica > Outras Doenças Associadas > Síndrome de Down**, clique
em **Sim**. Ele ganha um visto verde, e o outro estado, **Não**, um X vermelho: o achado é *sim*.

![Síndrome de Down: Sim com visto verde, Não com X vermelho](../assets/tutorials/metaphor-pt/light/02-down.png#only-light)
![Síndrome de Down: Sim com visto verde, Não com X vermelho](../assets/tutorials/metaphor-pt/dark/02-down.png#only-dark)

O clique esquerdo marca um estado como *sim* (e os outros como *não*); o clique direito marca só esse como
*não*; um segundo clique desmarca. Os achados em que você não clica ficam desconhecidos.

## 3. Ler os diagnósticos

Clique no terceiro botão da barra. Abre-se a aba **Laudo** com duas listas: em cima, **Prováveis
Diagnósticos**, os estados de cada diagnóstico com probabilidade de 50 % ou mais; embaixo, **Diagnósticos Não
Prováveis**, os demais.

![A aba Laudo: Defeito do Septo Atrioventricular Sim 30,01% entre os diagnósticos não prováveis](../assets/tutorials/metaphor-pt/light/03-report-down.png#only-light)
![A aba Laudo: Defeito do Septo Atrioventricular Sim 30,01% entre os diagnósticos não prováveis](../assets/tutorials/metaphor-pt/dark/03-report-down.png#only-dark)

A síndrome de Down sozinha eleva o *Defeito do Septo Atrioventricular* de 0,01 % para 30,01 %, ainda não
provável. A tabela abaixo tem todos os diagnósticos; clicar no botão sem nada marcado dá a primeira coluna.

## 4. Acrescentar um segundo achado

Clique de novo na aba **Entrada de evidencias**. Em **Exames Complementares > ECG > ECG com padrão de
hemibloqueio anterior esquerdo**, clique em **Sim**.

![O achado do ECG marcado Sim, junto aos outros achados de ECG](../assets/tutorials/metaphor-pt/light/04-ecg.png#only-light)
![O achado do ECG marcado Sim, junto aos outros achados de ECG](../assets/tutorials/metaphor-pt/dark/04-ecg.png#only-dark)

Clique de novo no terceiro botão. O *Defeito do Septo Atrioventricular* agora é provável: **Sim 95,00%**.

| Diagnóstico | Sem achados | Síndrome de Down | Síndrome de Down e ECG |
|---|---|---|---|
| Defeito do Septo Atrioventricular | 0,01 % | 30,01 % | **95,00 %** |
| Comunicação Interatrial | 0,01 % | 0,01 % | 0,01 % |
| Comunicação Interventricular | 0,01 % | 0,01 % | 0,01 % |
| Persistência do Canal Arterial | 0,01 % | 0,01 % | 0,01 % |
| Tetralogia de Fallot | 0,02 % | 0,02 % | 0,02 % |
| Estenose Aórtica | 0,01 % | 0,01 % | 0,01 % |
| Coarctação da Aorta | 0,03 % | 0,03 % | 0,03 % |
| Estenose Pulmonar | 30,00 % | 30,00 % | 30,00 % |

Os números são a probabilidade do primeiro estado do diagnóstico, o seu *sim* (chamado *Sim*, ou *Estado 0* em
três deles, [#541](https://github.com/UnBBayes/unbbayes/issues/541)). A rede foi escrita como um sistema
especialista: os diagnósticos são filhos dos achados, e suas tabelas dizem quanto cada combinação de achados os
apoia; por isso um diagnóstico sem os seus achados fica perto de zero.

## 5. Ler o laudo

Em **Prováveis Diagnósticos**, clique em **Sim 95,00%** sob *Defeito do Septo Atrioventricular*. À direita
aparece o **Laudo**: as frases escritas para os achados que disparam, são essenciais ou complementam esse
diagnóstico, entre eles os dois que você inseriu. A aba **Descrição do Diagnóstico** tem a descrição da
cardiopatia.

![O laudo do Defeito do Septo Atrioventricular: Frase Trigger, Frase Essencial com o achado do ECG, Frase Complementar com Síndrome de Down](../assets/tutorials/metaphor-pt/light/05-report-ecg.png#only-light)
![O laudo do Defeito do Septo Atrioventricular: Frase Trigger, Frase Essencial com o achado do ECG, Frase Complementar com Síndrome de Down](../assets/tutorials/metaphor-pt/dark/05-report-ecg.png#only-dark)

Num diagnóstico não provável, o laudo se chama **Por que não?** e lista os achados que o excluem. O segundo
botão da barra, que seria para salvar, ainda não faz nada.

## 6. A metáfora AFIN

A metáfora AFIN mostra *todas* as variáveis de uma rede na árvore e lista cada variável com seu estado mais
provável. Sua janela segue a língua do UnBBayes.

1. Escolha **Ferramentas > AFIN Metaphor** e abra `examples/bn/net/asia.net` com o primeiro botão da barra
   (a pasta).
2. Em **Entrada** (Finding entry), clique em **yes** sob **Positive X-ray?** e **yes** sob **Dyspnoea?**.
3. Clique no segundo botão da barra, **Obtém o resultado** (Obtains the result).

![A aba Resultado da AFIN: Ocorrências com maiores probabilidades, Has lung cancer yes 62,13%](../assets/tutorials/metaphor-pt/light/06-afin.png#only-light)
![A aba Resultado da AFIN: Ocorrências com maiores probabilidades, Has lung cancer yes 62,13%](../assets/tutorials/metaphor-pt/dark/06-afin.png#only-dark)

**Ocorrências com maiores probabilidades** lista, para cada variável, os estados com 50 % ou mais:

| Variável | Estado mais provável | Probabilidade |
|---|---|---|
| Positive X-ray? | yes | 100,00 % |
| Has bronchitis | yes | 68,19 % |
| Dyspnoea? | yes | 100,00 % |
| Visit to Asia? | no | 98,60 % |
| Smoker? | yes | 78,56 % |
| Has lung cancer | yes | **62,13 %** |
| Has tuberculosis | no | 88,61 % |
| Tuberculosis or cancer | yes | 72,87 % |

São as probabilidades que o editor dá para os mesmos dois achados. Raio X positivo com falta de ar torna o
câncer de pulmão provável; a bronquite, a outra causa da dispneia, também sobe.

A metáfora AFIN foi feita para `HumanIdentification_eng.net` (em `examples/bn/net/` do código-fonte), que estima
o sexo e a idade de um indivíduo a partir de traços do crânio. Essa rede ainda não funciona nela
([#541](https://github.com/UnBBayes/unbbayes/issues/541)).

## Problemas conhecidos

- [#539](https://github.com/UnBBayes/unbbayes/issues/539): a janela da Medical Metaphor está em português em
  qualquer língua, sua linha de status em inglês em qualquer língua, e os botões da barra não têm dicas.
- [#541](https://github.com/UnBBayes/unbbayes/issues/541): em `Cardio7Final4.net` três diagnósticos chamam seu
  estado *sim* de *Estado 0*; `HumanIdentification_eng.net` não mostra caixas na metáfora AFIN.

## Próximos passos

- [The metaphor plug-ins with the API](../tutorials/metaphor-api.md) (em inglês): os mesmos achados e diagnósticos
  em código Java.
- [Sua primeira rede bayesiana](primeira-rede.md): a rede *Asia* no editor.
