# Por que seus números mudaram: precisão e evidência de verossimilhança

*In English: [Why your numbers changed](../project/why-your-numbers-changed.md).*

Se você comparar resultados salvos com o UnBBayes 4.38.64 (ou anterior) com um núcleo 4.4x mais novo, algumas
probabilidades podem diferir. Esta página lista as duas correções que causam isso, quem é afetado e quais eram
os números antes e depois. Todo o resto do novo núcleo dá os mesmos dígitos de antes.

**Em resumo.**

| Você usa | Afetado? | Tamanho da mudança |
|---|---|---|
| Redes pequenas e médias (Asia, Alarm, os tutoriais), evidências "estado = valor" | Não | Só o último dígito de um `float`, cerca de 1e-7 |
| Cliques muito grandes (centenas de milhares de células num clique, até 10^8) | Sim, precisão (#847) | Até 0,034 numa marginal, agora cerca de 4e-7 |
| Evidência de verossimilhança (suave) num nó cuja tabela é um separador, ou num diagrama de influência | Sim, estava errado (#814) | Grande: veja o exemplo abaixo |

## 1. Precisão em cliques grandes (#847, corrigido pelo #880)

**O que estava errado.** Ao normalizar um clique, o UnBBayes somava todas as células numa única soma `float`.
Perto de 1, um `float` anda em passos de cerca de 6e-8; com milhões de células pequenas, cada soma
arredonda, quase sempre no mesmo sentido, e a constante de normalização sai errada. Toda marginal lida desse
clique fica errada pelo mesmo fator.

**O que mudou.** `PotentialTable.normalize()` e `getSum()` agora acumulam em `double`. As células continuam
guardadas como `float`, os tipos de retorno são os mesmos, e a tolerância de 5e-5 para "já normalizado" também.

**Antes e depois**, maior diferença para uma referência toda em `double`, em redes sintéticas do estudo de
desempenho (a página de [medições](../research/performance/inference-performance.md) descreve o ambiente):

| Rede | Antes | Depois |
|---|---|---|
| Cliques de 65.536 células (syn-n400-k2-p3-w12) | 2,62e-6 | 1,79e-6 |
| Cliques de 531.441 células (syn-n200-k3-p3-w10) | 1,18e-4 | 2,98e-7 |
| Cliques de 14,3 milhões de células (syn-n200-k3-p3-w12) | **3,42e-2** | 3,58e-7 |
| Alarm | 7,24e-7 | 6,65e-7 |
| Asia | 1,19e-7 | 1,19e-7 |

Asia e Alarm não mudam na precisão de um `float`, então os resultados dos tutoriais, impressos com três ou
quatro dígitos, continuam os mesmos. Um resultado salvo de uma rede com cliques muito grandes pode ter estado
errado na segunda casa decimal; o novo valor é o correto.

O teste que prova a correção é `PotentialTableNormalizePrecisionTest` (uma tabela de 2^20 células: a soma
`float` antiga dava 1,025 em vez de 1).

## 2. Evidência de verossimilhança (suave) num separador (#814, corrigido pelo #860)

**O que estava errado.** Um vetor de verossimilhança λ (uma evidência que não é simplesmente "estado =
valor", por exemplo (0,8; 0,2) para um exame com 20% de erro) é multiplicado na tabela à qual o nó está
associado. Quando o algoritmo não conseguia usar sua forma usual de incluir a evidência (sempre nos diagramas
de influência, e quando nenhum clique contém o nó com todos os seus nós condicionantes), essa tabela podia
ser um **separador**. Separadores ficam no denominador do invariante de Hugin, e a absorção seguinte aplicava
**1/λ** em vez de λ.

**O que mudou.** Um vetor que não é 0 nem 1 agora entra num clique que contém o nó, nunca num separador.
Evidências firmes (0/1) e negativas continuam indo onde iam, com o mesmo custo.

**Antes e depois**, ambos conferidos com a enumeração exata da conjunta a 1e-6:

| Caso | Antes | Depois (= enumeração) |
|---|---|---|
| Asia, λ = (0,8; 0,2) em `E` pelo caminho alternativo: P(`E` = yes) | 0,017035272 | 0,2170912 |
| Pequeno diagrama de influência A → B → C, decisão D observando C, λ = (0,9; 0,15) em A: P(A = a0) | 0,0667 | 0,72 |

O caminho normal sempre esteve certo (0,21709125 no caso de Asia), então uma rede que nunca usou o caminho
alternativo dá os mesmos números de antes. Os testes que provam a correção estão em
`LikelihoodEvidenceSeparatorTest`.

## O que fazer com seus resultados salvos

- Refaça qualquer resultado que usou **evidência de verossimilhança num diagrama de influência**, ou que veio
  de uma rede com **cliques muito grandes**. O valor antigo estava errado; não tente corrigi-lo à mão.
- Para todo o resto, uma diferença de cerca de 1e-7 entre duas versões é arredondamento de `float`, não
  mudança de significado. Compare com tolerância (1e-5 é seguro), não com `==`.
- Anote a versão do núcleo junto dos resultados que guardar, para que uma
  comparação futura saiba de que lado dessas correções ela está.
