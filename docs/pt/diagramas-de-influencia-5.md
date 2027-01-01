# Tomar uma decisão (UnBBayes 5)

*Usa o UnBBayes 4, ou a janela clássica? Siga [os passos da janela clássica](diagramas-de-influencia.md).*

*In English: [Make a decision (UnBBayes 5)](../tutorials/influence-diagrams-5.md).*

Vale a pena pagar por um teste antes de perfurar um poço de petróleo? Em uns cinco minutos você abre um modelo
dessa escolha, vê qual é a melhor opção, diz o que o teste mostrou e muda o preço dele. Você precisa do
[UnBBayes 5 instalado](instalar.md). Vale ler antes [a sua primeira rede](primeira-rede-5.md). Os nomes dos
nós e dos estados deste exemplo estão em inglês.

!!! note "O UnBBayes 5.0 ainda não saiu"
    Esta página é sobre a janela nova do UnBBayes 5.0, que ainda não foi lançado.
    <!-- Retire este quadro antes da tag 5.0.0 (#5136). -->

<!-- tutorial-test: unbbayes.docs.InfluenceDiagram5PageTest -->

!!! success "Verificado por um teste"
    Os valores esperados desta página são recalculados a partir de `examples/bn/net/oil-wildcatter.net` a cada
    build por [`InfluenceDiagram5PageTest`](../../src/test/java/unbbayes/docs/InfluenceDiagram5PageTest.java).

## A história

Um prospector de petróleo precisa decidir se perfura. O terreno pode estar seco (*dry*), úmido (*wet*) ou
encharcado (*soaking*) de petróleo. Antes disso, dá para pagar por um **teste sísmico**, que diz se a estrutura
do subsolo é fechada (*closed*, um bom sinal), aberta (*open*) ou difusa (*diffuse*, um mau sinal). O dinheiro
está em milhares.

O modelo de uma escolha se chama **diagrama de influência**. Além dos nós de probabilidade de uma rede, ele
tem **decisões** (retângulos: o que você escolhe) e **utilidades** (losangos: o que você ganha ou paga).

## 1. Abra o exemplo

Na página **Início**, em **Experimente um exemplo**, clique em **Prospecção de petróleo**. Ele abre em
**Crenças**, já resolvido.

![O exemplo em Crenças: Seismic test mostra 22,5 para yes, marcado como melhor escolha, e 20,0 para no](../assets/tutorials/decision-5-pt/light/1-open.png#only-light)
![O exemplo em Crenças: Seismic test mostra 22,5 para yes, marcado como melhor escolha, e 20,0 para no](../assets/tutorials/decision-5-pt/dark/1-open.png#only-dark)

Cada decisão mostra o **valor esperado** de cada opção: o ganho médio se você a escolher e depois fizer o
melhor possível. A **melhor escolha** vem marcada.

| Seismic test? (fazer o teste?) | Valor esperado |
|---|---:|
| yes | 22,5 |
| no | 20,0 |

Então faça o teste. **Drill?** (perfurar?) já diz o que fazer depois de cada resultado possível.

## 2. Diga o que decidiu

Em **Seismic test?**, clique em **yes**. Uma decisão tomada aparece em **Evidências**, como uma observação.

![Depois de escolher yes em Seismic test](../assets/tutorials/decision-5-pt/light/2-test.png#only-light)
![Depois de escolher yes em Seismic test](../assets/tutorials/decision-5-pt/dark/2-test.png#only-dark)

## 3. Diga o que o teste mostrou

Em **Seismic structure** (estrutura sísmica), clique em **closed**. **Drill?** agora compara as duas opções
para esse terreno.

![Estrutura closed: perfurar é a melhor escolha e vale 77,5](../assets/tutorials/decision-5-pt/light/3-closed.png#only-light)
![Estrutura closed: perfurar é a melhor escolha e vale 77,5](../assets/tutorials/decision-5-pt/dark/3-closed.png#only-dark)

Clique em **Limpar evidências**, depois em **yes** em **Seismic test?** e em **diffuse** em
**Seismic structure**. Agora é melhor não perfurar.

![Estrutura diffuse: não perfurar é a melhor escolha](../assets/tutorials/decision-5-pt/light/4-diffuse.png#only-light)
![Estrutura diffuse: não perfurar é a melhor escolha](../assets/tutorials/decision-5-pt/dark/4-diffuse.png#only-dark)

| Seismic structure | Drill: yes | Drill: no | Melhor escolha |
|---|---:|---:|---|
| closed | 77,5 | -10,0 | yes |
| open | 22,9 | -10,0 | yes |
| diffuse | -40,5 | -10,0 | no |

O -10 de não perfurar é o preço do teste, já pago.

## 4. Mude o preço do teste

Quanto vale o teste? Clique em **Limpar evidências** e depois em **Modelo**, no alto à esquerda. Clique no
losango **Cost of the test** (custo do teste), aperte **Editar tabela** à direita, digite `-15` sob **yes** e tecle **Enter**.

![A tabela de Cost of the test, com -15 em yes](../assets/tutorials/decision-5-pt/light/5-cost.png#only-light)
![A tabela de Cost of the test, com -15 em yes](../assets/tutorials/decision-5-pt/dark/5-cost.png#only-dark)

Aperte **Ver crenças**. Por 15, o teste custa mais do que rende, e a melhor escolha é **no**.

![Seismic test mostra agora 17,5 para yes e 20,0 para no, a melhor escolha](../assets/tutorials/decision-5-pt/light/6-no-test.png#only-light)
![Seismic test mostra agora 17,5 para yes e 20,0 para no, a melhor escolha](../assets/tutorials/decision-5-pt/dark/6-no-test.png#only-dark)

| Preço do teste | Teste: yes | Teste: no | Melhor escolha |
|---|---:|---:|---|
| 10 | 22,5 | 20,0 | yes |
| 15 | 17,5 | 20,0 | no |

O exemplo abriu como uma cópia: feche sem salvar, e ele continua como era.

## Depois

[Os outros tutoriais](../tutorials/index.md), e
[a mesma decisão em código Java](diagramas-de-influencia-api.md).
