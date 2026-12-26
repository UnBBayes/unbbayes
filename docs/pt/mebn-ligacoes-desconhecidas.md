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

## Quando algo fica de fora

Algumas condições teriam de *procurar* ligações. Um aeroporto está cheio se algum dos seus voos é grande: quais voos vão para lá? O MEBN encontra os
voos que têm evidência para `Goal` e **ainda deixa os outros de fora**
([#4183](https://github.com/UnBBayes/unbbayes/issues/4183)). Uma mensagem diz isso:

> O MEBN deixou 2 entidades de fora (F1, F2), porque ninguém sabe Goal para elas.
>
> A resposta pode estar errada. Se você souber mais, informe como evidência.

A mensagem é cautelosa: às vezes a resposta está certa mesmo assim. No [exemplo de Star Trek](mebn.md) ela aparece já na primeira pergunta, porque a
situação não diz em que zona está a nossa própria nave ST0. Aquela resposta está certa.

## Outros limites

- **Valores possíveis demais.** A tabela de um nó que lê a ligação dobra a cada aeroporto. Com 8 GB de memória, 16 aeroportos funcionam; com
  mais, o MEBN para na hora e diz qual seria o tamanho da tabela.
- **Um círculo.** Se os valores possíveis da ligação fizessem um nó depender de si mesmo, o MEBN para e diz qual é a ligação.
- O **MEDG** (modelos de decisão) ainda dá a resposta antiga, sem mensagem
  ([#4193](https://github.com/UnBBayes/unbbayes/issues/4193)).
- **Dois algoritmos antigos**, `BayesBallSSBNGenerator` e `ExplosiveSSBNGenerator`, que só programas podem usar, param e dizem qual é a ligação.
