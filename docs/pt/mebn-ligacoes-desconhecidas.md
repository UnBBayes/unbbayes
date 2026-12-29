# Quando ninguém sabe uma ligação no MEBN

No MEBN, uma **ligação** é um nó cujo valor é outra entidade: o destino de um voo, a cidade de uma casa, a zona de uma nave.
Uma condição como `a = Goal(f)` a lê. Esta página diz o que o MEBN responde quando nenhuma evidência diz qual é a ligação.

*In English: [When nobody knows a link in MEBN](../user-guide/mebn-unknown-links.md).*

<!-- tutorial-test: unbbayes.prs.mebn.ssbn.UnknownLinkFindingsTest -->

!!! success "Verificado por um teste"
    As respostas 59 % e 45 % do exemplo são recalculadas a cada build por
    [`UnknownLinkFindingsTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/ssbn/UnknownLinkFindingsTest.java).

!!! note "A partir do MEBN 1.26.0"
    As versões anteriores davam respostas erradas a essas perguntas, sem nenhuma mensagem. Se você salvou alguma, pergunte de novo.

## Todos os valores possíveis contam

Um voo F1 vai para o aeroporto A1 ou A2, e ninguém sabe qual. A tabela de `Goal` diz A1 com 70 %. Em A1 venta, e em A2 não.
Um voo atrasa com 80 % se venta no destino, senão com 10 %.

| `Goal(F1)` | Sua probabilidade | F1 atrasa | Juntos |
|---|---|---|---|
| A1 | 70 % | 80 % | 56 % |
| A2 | 30 % | 10 % | 3 % |
| **Resposta** | | | **59 %** |

As evidências contam nos dois sentidos: se F1 atrasou, A1 fica mais provável. Uma evidência com probabilidades na ligação também conta.

A resposta vem com uma mensagem:

> Ninguém sabe Goal(F1), então todos os valores possíveis contaram.

Se você sabe a ligação, informe-a como evidência. A mensagem então some.

## Se a ligação não tem tabela

**Cada valor possível conta então com a mesma chance.** Isso é uma suposição, e a mensagem diz isso. No exemplo, a resposta
seria 45 %. Se alguns valores são mais prováveis do que outros, dê uma tabela à ligação.

Também é assim em um modelo do MEBN Learning, que não aprende quão provável é cada cidade para uma casa. Nos dados, uma cidade grande tem mais casas.

## Se não há ligação nenhuma

Um voo pode não ter destino, ou uma casa pode não estar em nenhuma cidade. **Na 1.26.0 você não pode dizer isso ao MEBN.** Uma ligação sem evidência
sempre significa que ninguém a sabe.

Um modelo do MEBN Learning não tem resposta para uma linha assim: ele só aprendeu com linhas que têm a ligação.

Para contornar, crie uma entidade que representa *nenhum* e informe-a como evidência. Depois, dê a ela uma probabilidade muito pequena na tabela da
ligação, como 0.000001: senão ela também conta como valor possível de toda ligação desconhecida, e outras respostas mudam. Não use 0: o MEBN
pode então dizer que a evidência é impossível.

## Ligações que são procuradas

Um aeroporto está cheio se algum dos seus voos é grande. Para essa pergunta, o MEBN precisa *procurar*: quais voos vão para lá? **Um voo conta em cada
aeroporto em que poderia estar,** com a probabilidade de ir para lá. Isso também vale se o destino do voo não tem tabela.

A rede tem então um pequeno nó a mais para cada voo desses e cada aeroporto. Ele diz se o voo conta ali. O UnBBayes não mostra esses nós na resposta.

**Se um voo não vai a lugar nenhum,** deixe-o fora das entidades, ou use uma entidade que representa *nenhum*, como acima. Senão, ele conta em todos os lugares em que poderia estar.

### Quando algo ainda fica de fora

Às vezes a rede com todos os voos possíveis é grande demais, ou o MEBN não consegue montá-la. O MEBN usa então só os voos com destino conhecido, e uma mensagem diz isso:

> O MEBN deixou 2 entidades de fora (F1, F2), porque ninguém sabe Goal para elas.
>
> A resposta pode estar errada. Se você souber mais, informe como evidência.

Isso acontece se:

- **a rede ficaria grande demais,** porque muitos voos não têm destino conhecido ou há muitos aeroportos;
- **o script usa o valor de um número** de um voo desses, como em uma soma de pesos;
- **a procura está dentro de *para todo* ou *existe*;**
- **o script pergunta sobre duas coisas ao mesmo tempo, como um voo e sua tripulação,** de um dos modos que a próxima seção lista.

**O que é grande demais depende da memória** que o Java pode usar. A mesma pergunta pode ter o aviso em um computador pequeno e uma resposta completa em um maior.

### Um voo e sua tripulação

*A partir do MEBN 2.0.* Uma tabela pode perguntar sobre duas coisas que uma ligação conecta: há um voo carregado cuja tripulação é experiente? Se ninguém sabe
qual é a tripulação, o MEBN tenta cada tripulação possível para cada voo, com a sua probabilidade. Com a condição `c = Team(f)`, estes funcionam:

```text
any { f, c : Loaded(f) and Senior(c) }
any { f : Loaded(f) and any { c : Senior(c) } }
count { c : Senior(c) } >= 2
```

Se `Team(f)` é desconhecida, estes recebem a mensagem de que entidades ficaram de fora:

| O script | O que ajuda |
|---|---|
| tem a tripulação por fora e o voo por dentro: `any { c : Senior(c) and any { f : Loaded(f) } }` | Para `any`, escreva o voo primeiro, como acima |
| conta as tripulações que têm algo em comum: `count { c : any { f : Loaded(f) } }` | Informe as tripulações como evidência |
| compara a tripulação em um conjunto com o voo: `any { f, c : Loaded(f) and c = C1 }` | Informe as tripulações como evidência |
| usa o valor de um número: `mean { f, c : Hours(c) }` | Informe as tripulações como evidência |
| pergunta sobre dois voos com a mesma tripulação | Informe as tripulações como evidência |

Em alguns modelos, um script assim para a pergunta: uma condição então verifica algo sobre um voo que outra condição já encontrou, e ninguém observou isso.
A mensagem (em inglês) diz qual evidência falta e o que ajuda no script.

Um conjunto só de tripulações pode compará-las: `any { c : c = C1 and Senior(c) }` funciona. E se a tabela tem um pai com os dois, como `Trained(c, f)`, todos
esses scripts funcionam, menos os das duas últimas linhas.

**Perguntar as duas coisas em um script precisa de mais memória.** Se um script pergunta sobre voo e tripulação juntos e também só sobre as tripulações, ou usa
`parent_count`, cabem menos voos. No nosso teste, sem ninguém saber nenhum aeroporto nem tripulação, 3 voos funcionaram com 2 GB de memória e 4 com 3 GB. Sem a
segunda pergunta, 7 voos funcionaram com 2 GB. O teste tinha dois aeroportos e tantas tripulações quanto voos.

Se você receber a mensagem com um script assim, dê mais memória ao Java, ou informe como evidência o que você sabe. No teste com 4 voos e 2 GB, bastou saber o
aeroporto de um voo, ou as tripulações de dois.

## Outras condições que ninguém observou

Uma condição também pode perguntar algo que é verdadeiro ou falso, como `¬ isClosed(a)`. Se ninguém observou isso, há dois casos:

- **É sobre a entidade da sua pergunta, ou sobre um voo que com certeza está lá.** Para a própria entidade, a condição conta como falsa, e vale a distribuição padrão. Para o
  voo, o MEBN para e diz qual evidência falta.
- **É sobre um voo que só talvez esteja lá.** A condição então conta como falsa para esse voo.

## Outros limites

- **Valores possíveis demais.** A tabela de um nó que lê a ligação dobra a cada aeroporto. Com 8 GB de memória, 16 aeroportos funcionam; com
  mais, o MEBN para na hora e diz qual seria o tamanho da tabela.
- **Um círculo.** Se os valores possíveis da ligação fizessem um nó depender de si mesmo, o MEBN para e diz qual é a ligação.
- O **MEDG** (modelos de decisão) também usa a tabela da ligação e mostra a mesma mensagem. O MEDG 0.1.3 e os anteriores param com um erro se uma
  condição precisa procurar essa ligação, como todos os voos para um aeroporto ([#4193](https://github.com/UnBBayes/unbbayes/issues/4193)).
- **Dois algoritmos antigos** param e dizem qual é a ligação: o *Bayes-Ball Algorithm*, que você pode escolher nas opções do MEBN, e o `ExplosiveSSBNGenerator`, que só programas podem usar.
  O *Bayes-Ball Algorithm* também pode dar uma resposta errada com todas as ligações conhecidas. Um alerta avisa em cada resposta ([#4204](https://github.com/UnBBayes/unbbayes/issues/4204)). Use o *Algoritmo Padrão*.
