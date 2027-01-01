# Sua primeira rede bayesiana (UnBBayes 5)

*Usa o UnBBayes 4, ou a janela clássica? Siga [os passos da janela clássica](primeira-rede.md).*

*In English: [Your first Bayesian network (UnBBayes 5)](../get-started/first-network-5.md).*

Em uns dez minutos você abre uma pequena rede médica, diz o que observou, vê as probabilidades mudarem e
monta uma rede sua. Você precisa do [UnBBayes 5 instalado](instalar.md). Ele abre com a janela nova. Os
nomes dos nós e dos estados deste exemplo estão em inglês.

!!! note "O UnBBayes 5.0 ainda não saiu"
    Esta página é sobre a janela nova do UnBBayes 5.0, que ainda não foi lançado.
    <!-- Retire este quadro antes da tag 5.0.0 (#5136). -->

<!-- tutorial-test: unbbayes.docs.FirstNetwork5PageTest -->

!!! success "Verificado por um teste"
    Cada probabilidade desta página é recalculada a partir de `examples/bn/net/asia.net` a cada build por
    [`FirstNetwork5PageTest`](../../src/test/java/unbbayes/docs/FirstNetwork5PageTest.java).

## A história

Um paciente chega a uma clínica de doenças do tórax com falta de ar (*dispneia*). Ela pode vir de
tuberculose, câncer de pulmão ou bronquite. Uma viagem à Ásia torna a tuberculose mais provável; fumar torna
o câncer de pulmão e a bronquite mais prováveis. Um raio X do tórax não separa tuberculose de câncer.

## 1. Abra o exemplo

Na página **Início**, em **Experimente um exemplo**, clique em **Clínica torácica**. Ele abre como uma cópia,
em **Crenças**: cada nó já mostra a probabilidade de cada estado.

![A rede da clínica em Crenças: oito nós, cada um com uma barra para yes e no](../assets/tutorials/first-network-5-pt/light/1-beliefs.png#only-light)
![A rede da clínica em Crenças: oito nós, cada um com uma barra para yes e no](../assets/tutorials/first-network-5-pt/dark/1-beliefs.png#only-dark)

## 2. Diga o que observou

Clique em um estado de um nó para dizer que o observou. Os outros números mudam na hora.

1. Em **Positive X-ray?** (raio X positivo), clique em **yes**.

![Raio X observado como yes: o câncer de pulmão sobe para 48,9 %](../assets/tutorials/first-network-5-pt/light/2-x-ray.png#only-light)
![Raio X observado como yes: o câncer de pulmão sobe para 48,9 %](../assets/tutorials/first-network-5-pt/dark/2-x-ray.png#only-dark)

2. Em **Dyspnoea?**, clique em **yes**.
3. Em **Visit to Asia?** (visita à Ásia), clique em **yes**.

![Três observações, listadas à esquerda: tuberculose 39,2 %, câncer 44,4 %](../assets/tutorials/first-network-5-pt/light/3-three-observations.png#only-light)
![Três observações, listadas à esquerda: tuberculose 39,2 %, câncer 44,4 %](../assets/tutorials/first-network-5-pt/dark/3-three-observations.png#only-dark)

A probabilidade de *yes* depois de cada passo:

| Nó | Nada observado | Raio X | + Dispneia | + Visita à Ásia |
|---|---:|---:|---:|---:|
| Visit to Asia? | 1.0 % | 1.3 % | 1.4 % | observado |
| Smoker? | 50.0 % | 68.8 % | 78.6 % | 70.2 % |
| Has tuberculosis | 1.0 % | 9.2 % | 11.4 % | **39.2 %** |
| Has lung cancer | 5.5 % | **48.9 %** | 62.1 % | **44.4 %** |
| Has bronchitis | 45.0 % | 50.6 % | 68.2 % | 62.9 % |
| Tuberculosis or cancer | 6.5 % | 57.6 % | 72.9 % | 81.4 % |
| Positive X-ray? | 11.0 % | observado | observado | observado |
| Dyspnoea? | 43.6 % | 64.1 % | observado | observado |

O último passo é o *explaining away*: a viagem à Ásia faz da tuberculose uma boa explicação para o raio X, e
o câncer de pulmão cai, de 62,1 % para 44,4 %.

Cada observação aparece em **Evidências**, à esquerda, com um **×** que a retira. **Limpar evidências** retira
todas.

## 3. Veja a rede por dentro

Clique em **Modelo**, no alto à esquerda. É ali que se edita a rede. Clique em um nó para ver o nome e os
estados à direita, e aperte **Editar tabela** para ver os números abaixo do desenho.

![A mesma rede em Modelo: o desenho e as ferramentas de edição](../assets/tutorials/first-network-5-pt/light/4-model.png#only-light)
![A mesma rede em Modelo: o desenho e as ferramentas de edição](../assets/tutorials/first-network-5-pt/dark/4-model.png#only-dark)

## 4. Monte uma rede sua

Bastam dois nós: fumar e câncer de pulmão.

1. Aperte **Novo**, no alto.
2. Escolha **Probabilidade** acima do desenho e clique no desenho. À direita, digite `Fumante` em **Nome** e
   aperte **Enter**.
3. Escolha **Probabilidade** de novo, clique mais abaixo, digite `Câncer de pulmão` em **Nome** e aperte
   **Enter**.
4. Escolha **Arco** e arraste de *Fumante* até *Câncer de pulmão*.
5. Escolha **Seleção**, clique em *Câncer de pulmão* e aperte **Editar tabela**. Digite estes números; cada
   coluna deve somar 1. Tecle **Enter** depois do último.

| Câncer de pulmão | Fumante: sim | Fumante: não |
|---|---:|---:|
| sim | 0,1 | 0,01 |
| não | 0,9 | 0,99 |

![A tabela do segundo nó, com uma coluna para cada estado do primeiro](../assets/tutorials/first-network-5-pt/light/5-table.png#only-light)
![A tabela do segundo nó, com uma coluna para cada estado do primeiro](../assets/tutorials/first-network-5-pt/dark/5-table.png#only-dark)

6. Aperte **Ver crenças**. Com *Fumante* em 50 % e 50 %, **Câncer de pulmão** mostra sim 5,5 %, o mesmo da
   rede da clínica.

![Os dois nós em Crenças: sim 5,5 %](../assets/tutorials/first-network-5-pt/light/6-built.png#only-light)
![Os dois nós em Crenças: sim 5,5 %](../assets/tutorials/first-network-5-pt/dark/6-built.png#only-dark)

7. Aperte **Salvar** e dê ao arquivo um nome terminado em `.net`.

## Depois

[Tomar uma decisão com um diagrama de influência](diagramas-de-influencia.md) e os outros
[tutoriais](../tutorials/index.md).
