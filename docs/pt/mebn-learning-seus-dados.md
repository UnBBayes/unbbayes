# Aprender uma MTheory dos seus dados, sem janela

<!-- #3540. python/mebn-learning/tests/test_tutorial_own_data.py executa os comandos desta página e da inglesa, e compara cada
     saída e linha de tabela com a execução. Fora do teste: os 122 em "O que levar daqui", de uma execução sem a escolha para
     flights.dep_delay. -->

Você tem tabelas que apontam umas para as outras, como voos, os aviões que os fizeram e o clima na hora da partida. Este
tutorial aprende uma **MTheory** com essas tabelas: um modelo probabilístico de todas elas juntas, que o UnBBayes abre e
usa para responder perguntas. Você não precisa de um modelo para começar, nem precisa conhecer MEBN.

O mesmo na janela do UnBBayes: [Aprender uma MTheory dos seus dados na janela do UnBBayes](mebn-learning-seus-dados-na-janela.md).

*In English: [Learn an MTheory from your own data, without a window](../tutorials/mebn-learning-own-data.md).*

A pergunta a que queremos chegar: **um voo vai chegar com 15 minutos de atraso ou mais?**

## O que você precisa

- O [Git](https://git-scm.com/) e o [uv](https://docs.astral.sh/uv/), um instalador gratuito de programas em Python. A partir do passo 5, também o Java 8 ou mais novo.
- O repositório do UnBBayes na tag desta versão, que tem o programa e as tabelas do exemplo. O aviso do Git sobre "detached HEAD" é normal:

```text
git clone --depth 1 --branch mebn-learning-v0.5.0 https://github.com/UnBBayes/unbbayes.git
cd unbbayes/python/mebn-learning
```

Execute nessa pasta todos os comandos abaixo. O primeiro demora um pouco mais, porque o uv busca o que o programa precisa. O
programa escreve em inglês.

## 1. As tabelas

A pasta `examples/flights` tem três arquivos CSV. Os dados são reais: voos que saíram dos três aeroportos de Nova York em 2013.

| Arquivo | Uma linha é | Colunas que vamos usar |
|---|---|---|
| `flights.csv` | um voo | a companhia, o destino, a distância e a hora, e se ele atrasou (`late`) |
| `planes.csv` | um avião | o ano, o fabricante, o modelo, os assentos e os motores |
| `weather.csv` | uma hora num aeroporto | temperatura, umidade, vento, chuva, pressão e visibilidade |

??? info "De onde vêm as tabelas"
    Elas são parte do pacote de R [nycflights13](https://cran.r-project.org/package=nycflights13) 1.0.2 (licença CC0): um voo em
    cada 50, com os aviões e as horas de clima que esses voos citam. Acrescentamos duas colunas aos voos: `id`, um número para
    cada voo, e `late`, que é `yes` quando ele chegou com 15 minutos de atraso ou mais. Nada foi consertado, então as tabelas têm
    as falhas que dados reais têm. O `examples/make_flights.py` as gera de novo.

**Para as suas tabelas,** crie uma pasta com um arquivo CSV para cada tipo de coisa:

- a primeira linha tem os nomes das colunas, e o arquivo é salvo em UTF-8 com vírgulas;
- cada tabela tem uma coluna que dá nome às suas linhas, como `id`. Se a sua não tem, crie uma e numere as linhas;
- uma tabela aponta para outra guardando o valor que dá nome à linha da outra, como o `tailnum` de um voo;
- as datas são escritas como `2013-01-31`, com ou sem hora.

## 2. Confira as tabelas

O `check-data` lê as tabelas, lista tudo o que precisa de uma decisão e nunca altera os seus arquivos. O segundo nome é uma pasta
nova para o que ele encontrar.

```sh
uv run mebn-learning check-data examples/flights flights-check
```

```text title="Output"
flights: no key is stated. Proposed key: id. Proposed links: tailnum to planes and origin + time_hour to weather. Choice: to decide.
planes: no key is stated. Proposed key: tailnum. Choice: to decide.
weather: no key is stated. Proposed key: origin + time_hour. Choice: to decide.
flights.tailnum is empty in 59 of 6,736 rows. Counted as empty: NA. Choice: leave-rows-out.
flights.tailnum names a row that isn't in planes in 975 of 6,736 rows (N722MQ, N528MQ, N723MQ, N725MQ, N504MQ, ...). Choice: leave-rows-out.
flights.origin + time_hour names a row that isn't in weather in 33 of 6,736 rows (EWR + 2013-08-22 20:00:00, EWR + 2013-09-02 16:00:00, JFK + 2013-12-30 20:00:00, LGA + 2013-12-31 09:00:00, EWR + 2013-01-01 12:00:00, ...). Choice: leave-rows-out.
flights.dep_time is empty in 168 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.dep_delay is empty in 168 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.arr_time is empty in 176 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.arr_delay is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.air_time is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
flights.late is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
planes.year is empty in 38 of 2,009 rows. Counted as empty: NA. Choice: learn-missing.
planes.speed is empty in 2,000 of 2,009 rows. Counted as empty: NA. Choice: learn-missing.
weather.wind_dir is empty in 157 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
weather.wind_gust is empty in 4,720 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
weather.pressure is empty in 683 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
TO DECIDE We think flights.tailnum names a row of planes. Until you decide, the link isn't used and tailnum isn't learned. Confirm the link, or say that it isn't one to learn tailnum as an ordinary column. If it isn't a link: tailnum is learned with its 5 most frequent values. The 1,998 others become "other".
TO DECIDE We think flights.origin + time_hour names a row of weather. Until you decide, the link isn't used and origin isn't learned. Confirm the link, or say that it isn't one to learn origin as an ordinary column. If it isn't a link: origin is learned with its 3 values. time_hour still isn't learned. A date isn't learned. It can order the rows, to test on later ones.
TO SETTLE flights: no key is stated (id is proposed); choose its key columns or leave the table out
TO SETTLE planes: no key is stated (tailnum is proposed); choose its key columns or leave the table out
TO SETTLE weather: no key is stated (origin + time_hour is proposed); choose its key columns or leave the table out
wrote flights-check (3 tables, 1,061 rows left out); not ready to learn
To confirm the proposed links or give them up: flights-check/import-report.md has the lines for your choices
Next: copy flights-check/choices.json, fill in what is to settle, and check again with --choices and your copy (docs/own-data.md). To accept a proposed key, delete "by": "proposed" from its entry
```

Parece muito, mas só as três linhas com `TO SETTLE` nos impedem de seguir, e as duas com
`TO DECIDE` perguntam sobre ligações. O próximo passo responde a todas as cinco. O programa descobriu sozinho quais colunas dão nome às linhas
(a **chave** de uma tabela) e quais apontam para outra tabela (as suas **ligações**):

- o nome de um voo é o seu `id`, e o de um avião é a sua matrícula, `tailnum`;
- o nome de uma hora de clima são **duas** colunas juntas, o aeroporto e a hora: `origin + time_hour`;
- um voo encontra o seu avião por `tailnum`, e o seu clima por `origin + time_hour`.

São palpites, a partir dos nomes e dos valores. Uma chave ou ligação errada dá um modelo errado, então nada é aprendido até você
confirmar.

## 3. Anote as suas escolhas

As suas respostas vão num pequeno arquivo de texto. O deste exemplo já está pronto, em `examples/flights-choices.json`:

```json title="examples/flights-choices.json"
{"v": 1,
 "choices": [
  {"problem": "no-key", "table": "planes", "columns": [], "choice": "choose-key", "key": ["tailnum"]},
  {"problem": "no-key", "table": "weather", "columns": [], "choice": "choose-key", "key": ["origin", "time_hour"]},
  {"problem": "no-key", "table": "flights", "columns": [], "choice": "choose-key", "key": ["id"],
   "links": [{"columns": ["tailnum"], "references": "planes"},
             {"columns": ["origin", "time_hour"], "references": "weather"}]}
 ],
 "columns": [
  {"table": "flights", "column": "dep_time", "treat": "leave-out"},
  {"table": "flights", "column": "dep_delay", "treat": "leave-out"},
  {"table": "flights", "column": "arr_time", "treat": "leave-out"},
  {"table": "flights", "column": "arr_delay", "treat": "leave-out"},
  {"table": "flights", "column": "air_time", "treat": "leave-out"},
  {"table": "flights", "column": "sched_dep_time", "treat": "leave-out"},
  {"table": "flights", "column": "sched_arr_time", "treat": "leave-out"},
  {"table": "flights", "column": "minute", "treat": "leave-out"},
  {"table": "flights", "column": "flight", "treat": "leave-out"},
  {"table": "flights", "column": "month", "treat": "leave-out"},
  {"table": "flights", "column": "day", "treat": "leave-out"},
  {"table": "weather", "column": "month", "treat": "leave-out"},
  {"table": "weather", "column": "day", "treat": "leave-out"},
  {"table": "weather", "column": "hour", "treat": "leave-out"},
  {"table": "weather", "column": "wind_gust", "treat": "leave-out"},
  {"table": "planes", "column": "speed", "treat": "leave-out"}
 ]}
```

**`choices`** confirma as três chaves e as duas ligações que o programa propôs. Cada problema que você não menciona recebe a escolha
usual, que a saída acima mostra.

**`columns`** diz quais colunas deixar de fora. É a decisão mais importante de todas, e só você pode tomá-la:

- **Elas entregam a resposta.** `dep_time`, `dep_delay`, `arr_time`, `arr_delay` e `air_time` só são conhecidas depois que o avião
  partiu ou pousou. Com elas, o modelo pareceria excelente e seria inútil, porque você quer a resposta antes disso.
- **Elas dizem o mesmo que outra coluna,** ou só numeram algo: `sched_dep_time` e `minute` (ficamos com `hour`),
  `sched_arr_time`, e `flight`, o número do voo.
- **Elas são partes da data:** `month`, `day` e o `hour` do clima. O modelo será testado em meses seguintes, e não pode ter aprendido
  nada sobre um mês que nunca viu.
- **Elas estão vazias na maior parte:** `wind_gust` em 4.720 de 6.178 linhas, e o `speed` dos aviões em quase todas.

**Para as suas tabelas,** copie o `choices.json` da pasta da conferência, porque ele já tem as chaves e ligações propostas. Para
aceitar uma proposta, apague o `"by": "proposed"` dela. Depois acrescente as suas `columns`.

Uma ligação proposta não é usada até você aceitá-la, e as colunas que a formam também não são aprendidas. Então decida cada uma. Nos
`links` de uma tabela, mantenha as ligações que você quer e apague as outras: uma coluna de uma ligação apagada vira uma coluna comum.
A parte *Proposed links* (ligações propostas) do `import-report.md` tem as linhas para copiar se você quer todas as
ligações de uma tabela, ou nenhuma.

## 4. Confira de novo

```sh
uv run mebn-learning check-data examples/flights flights-check --choices examples/flights-choices.json
```

```text title="Output"
flights: no key is stated. Choice: choose-key.
planes: no key is stated. Choice: choose-key.
weather: no key is stated. Choice: choose-key.
flights.tailnum is empty in 59 of 6,736 rows. Counted as empty: NA. Choice: leave-rows-out.
flights.tailnum names a row that isn't in planes in 975 of 6,736 rows (N722MQ, N528MQ, N723MQ, N725MQ, N504MQ, ...). Choice: leave-rows-out.
flights.origin + time_hour names a row that isn't in weather in 33 of 6,736 rows (EWR + 2013-08-22 20:00:00, EWR + 2013-09-02 16:00:00, JFK + 2013-12-30 20:00:00, LGA + 2013-12-31 09:00:00, EWR + 2013-01-01 12:00:00, ...). Choice: leave-rows-out.
flights.dep_time is empty in 168 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.dep_delay is empty in 168 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.arr_time is empty in 176 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.arr_delay is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.air_time is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: you left the column out.
flights.late is empty in 190 of 6,736 rows. Counted as empty: NA. Choice: learn-missing.
planes.year is empty in 38 of 2,009 rows. Counted as empty: NA. Choice: learn-missing.
planes.speed is empty in 2,000 of 2,009 rows. Counted as empty: NA. Choice: you left the column out.
weather.wind_dir is empty in 157 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
weather.wind_gust is empty in 4,720 of 6,178 rows. Counted as empty: NA. Choice: you left the column out.
weather.pressure is empty in 683 of 6,178 rows. Counted as empty: NA. Choice: learn-missing.
wrote flights-check (3 tables, 1,061 rows left out)
Next: mebn-learning learn-data examples/flights NEW_FOLDER --choices examples/flights-choices.json --date COLUMN
COLUMN is the column of dates that orders the rows: flights.time_hour, weather.time_hour. Or none, to test on random rows
```

As tabelas estão prontas para o aprendizado. Antes de seguir, abra o `flights-check/import-report.md` e leia três das suas partes.

### Quem fica de fora

A escolha usual para um voo cujo avião não está em `planes.csv`, ou cujo clima não está em `weather.csv`, é deixar o voo de fora. Isso nos
custa 1.061 dos 6.736 voos: 1.034 não têm avião, e os outros 27 não têm clima. Não são
voos quaisquer:

<!-- from import-report.md -->

| carrier | left out (1,061) | kept (5,675) |
|---|---:|---:|
| B6 | 3% | 19% |
| DL | 1% | 16% |
| EV | 0% | 18% |
| UA | 3% | 21% |
| US | 2% | 7% |
| other | 91% | 18% |

Quase todos estão em *other*, as companhias menores das nossas tabelas. A maioria são voos da Envoy (`MQ`) e da American (`AA`), cujos
aviões quase não aparecem em `planes.csv`: dos 519 voos da Envoy, só 18 ficam. Então **este modelo não pode dizer muito sobre a
Envoy**. Aqui aceitamos isso e não esquecemos.

Se esses voos importassem mais para você do que os aviões, você ficaria com eles e não usaria a ligação com os aviões. Acrescente isto a
`choices`:

```json
{"problem": "unmatched-key", "table": "flights", "columns": ["tailnum"], "references": "planes", "choice": "drop-link"}
```

### Como cada coluna é tratada

O modelo trabalha com poucos valores para cada coluna, não com cada número. A tabela do relatório diz o que acontece com cada coluna.
Algumas das suas linhas:

<!-- from import-report.md -->

| table | column | treated as | learned | why |
|---|---|---|---|---|
| planes | seats | number | yes | 3 groups: up to 140, 140 to 179, over 179. |
| planes | manufacturer | category | yes | Keeps AIRBUS, AIRBUS INDUSTRIE, BOEING, BOMBARDIER INC and EMBRAER. The 22 other values, in 179 rows, become "other". |
| weather | temp | number | yes | 3 groups: up to 46.94, 46.94 to 66.92, over 66.92. |
| weather | precip | number | yes | 2 groups: up to 0, over 0. |
| flights | arr_delay | leave out | no | You chose it. |
| flights | carrier | category | yes | Keeps B6, DL, EV, UA and US. The 10 other values, in 1,024 rows, become "other". |
| flights | origin | leave out | no | It finds the row in weather. It can be learned as weather.origin. |
| flights | hour | number | yes | 3 groups: up to 10, 10 to 16, over 16. |
| flights | late | category | yes | 2 different values, and each is a state. Empty in 97 rows, which is the state "missing". |

- **Um número** é cortado em até três grupos com mais ou menos o mesmo número de linhas.
- **Uma categoria com muitos valores** mantém os cinco mais frequentes, e os demais viram *other* (outros). O modelo não distingue os
  valores que estão em *other*.
- **Uma célula vazia** pode ser um valor próprio, *missing* (ausente). Os 97 voos sem valor em `late` não partiram ou não têm
  um atraso de chegada registrado.
- **`origin` não é aprendida no início,** porque faz parte da ligação com o clima. Se você quer que o modelo use o aeroporto, acrescente
  `{"table": "weather", "column": "origin", "treat": "category"}` às suas `columns`. As colunas de `flights` também podem depender dela.

A ordem também conta: **uma coluna só pode depender das que estão acima dela.** `late` é a última, então pode depender de todas as
outras. É o que queremos.

### As datas

`time_hour` é uma data, então não é aprendida. Ela serve para algo melhor: testar o modelo em voos **posteriores** àqueles com que ele
aprendeu, como no uso real. O relatório diz como o ano seria dividido:

<!-- from import-report.md -->

- flights.time_hour: from 2013-01-01 to 2013-12-30. The test is on the last 4 of 12 months: 1,906 rows on 121 days, from 2013-09 on.
- weather.time_hour: from 2013-01-01 to 2013-12-30. The test is on the last 4 of 12 months: 2,056 rows on 121 days, from 2013-09 on.

O modelo vai aprender de janeiro a agosto e depois ser testado de setembro a dezembro. As duas linhas falam da mesma coluna de datas,
uma para cada tabela que a tem. Para a nossa pergunta, vale a data do próprio voo: `flights.time_hour`.

## 5. Aprenda o modelo

Daqui em diante você precisa do Java 8 ou mais novo, porque o UnBBayes grava o modelo e calcula as respostas. Este comando busca a parte
do UnBBayes uma única vez, cerca de 38 MB:

```sh
uv run mebn-learning setup-java
```

Agora aprenda. O comando é o que a última conferência mostrou. No lugar de `COLUMN`, ponha a coluna de datas que diz o que veio primeiro. Só você
sabe qual é: aqui, a do próprio voo.

```sh
uv run mebn-learning learn-data examples/flights flights-model --choices examples/flights-choices.json --date flights.time_hour
```

```text title="Last lines"
On later months, it predicts 4 of 5 columns better than their overall frequencies.
wrote flights-model (report.md, report.json, learned/learned.ubf)
```

Leva bem menos de um minuto num laptop recente. O programa fez duas coisas diferentes:

1. **Ele testou.** Aprendeu só de janeiro a agosto e previu os voos de setembro a dezembro.
2. **Ele aprendeu de novo com o ano inteiro** e gravou esse modelo em `flights-model/learned/learned.ubf`. Os resultados do teste são a
   melhor estimativa de como ele vai se sair.

**Quanto tempo vão levar as suas tabelas?** Pergunte antes de aprender. O mesmo comando, sem a pasta da execução e com `--estimate-only`, diz isso e não aprende nada:

```sh
uv run mebn-learning learn-data examples/flights --choices examples/flights-choices.json --date flights.time_hour --estimate-only
```

```text title="On one Mac"
With 2 parents: 10,757 sets of parents to check, 4 at a time, less than a minute, about 598 MB of memory
With 3 parents: 131,487 sets of parents to check, 4 at a time, less than a minute, about 657 MB of memory
Nothing was learned or written.
```

São os conjuntos de pais a conferir, o tempo e a memória. Uma coluna pode depender de no máximo 2 outras, os seus *pais* (*parents*), a não ser que você
permita 3 com `--max-parents 3`. O tempo e a memória são os do seu computador. O programa também pergunta antes de aprender quando for levar mais de 10
minutos ou usar mais da metade da memória ([estimate.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/estimate.md), em inglês).

**Parou antes do fim?** Depois de um Ctrl+C, de uma queda ou de reiniciar o computador, dê o mesmo comando de novo com `--continue`:

```sh
uv run mebn-learning learn-data examples/flights flights-model --choices examples/flights-choices.json --date flights.time_hour --continue
```

Ele mantém os passos que já tinham terminado, e os resultados são os mesmos que sem a parada. As tabelas, as escolhas e as opções têm de ser as mesmas; se
não forem, ele diz o que mudou e não altera nada.

## 6. Leia se ele é bom

Abra o `flights-model/report.md`. Leia-o **antes** de olhar o modelo: um modelo pode parecer sensato e mesmo assim prever mal. O título diz:

> On later months, it predicts 4 of 5 columns better than their overall frequencies

(Nos meses posteriores, ele prevê 4 de 5 colunas melhor do que as frequências gerais delas.) Parece bom. Mas a nossa pergunta é sobre uma
coluna, `late`, e algumas linhas abaixo está a frase que importa:

> Don't rely on this model to predict flights.late. For flights.late, the test doesn't show that it does better than the column's overall frequencies.

(Não confie neste modelo para prever `flights.late`: o teste não mostra que ele se sai melhor do que as frequências gerais da coluna.) A
tabela mostra isso coluna por coluna:

<!-- from report.md -->

| Column | Later months | Gain (99% range) | Tested on | Gain on random days |
|---|---|---|---|---|
| flights.carrier | Better | 1.12 (1.07 to 1.16) | 1,906 rows, 121 days | 1.15 |
| flights.distance | Better | 0.41 (0.38 to 0.45) | 1,906 rows, 121 days | 0.42 |
| flights.dest | Better | 0.40 (0.35 to 0.46) | 1,906 rows, 121 days | 0.42 |
| flights.hour | Better | 0.06 (0.03 to 0.09) | 1,906 rows, 121 days | 0.07 |
| flights.late | Not clear | 0.00 (-0.01 to 0.02) | 1,883 rows, 121 days | 0.03 |

- **O ganho** (*gain*) diz quanto o modelo prevê a coluna melhor do que alguém que só sabe com que frequência cada valor aparece. Zero é igual a isso.
- **A faixa** entre parênteses diz quanta certeza há. Para `late` ela vai de abaixo de zero até acima, então o modelo pode ajudar um pouco ou
  nada. Por isso diz *Not clear* (não está claro).
- **Melhor não é o mesmo que útil.** O modelo é bom em prever a companhia (`carrier`), porque conhece o fabricante e o modelo do avião. Mas a
  companhia de um voo você sempre sabe, então ninguém precisa dessa previsão.

Outra tabela mostra o que isso significa se você quisesse escolher os voos que vão atrasar:

<!-- from report.md -->

| Column | Value | Ranked highest | Have the value | At random |
|---|---|---|---|---|
| flights.late | yes | 188 | 56 | about 41.5 |

Dos 188 voos que o modelo acha mais prováveis de atrasar, 56 atrasaram. Se você tivesse escolhido 188 voos ao acaso, seriam cerca de 42. Os
outros 132 não atrasaram.

**Então a resposta à nossa pergunta é: não com estas colunas.** É um resultado de verdade, e comum. Sem o teste nos meses posteriores você não
saberia disso.

Talvez você queira mudar algo e tentar de novo. Pode, mas **um teste só é justo na primeira vez.** Se você muda até o resultado ficar bom, ajustou o
modelo ao teste. O relatório conta quantas vezes as mesmas linhas foram usadas e avisa.

## 7. Veja o que ele encontrou

O relatório lista os **arcos** do modelo: qual coluna ajuda a prever qual. Quatro deles:

<!-- from report.md -->

| Arc | Does it help? | Own gain (99% range) | Found again in |
|---|---|---|---|
| planes.model → flights.carrier, over flights.tailnum | ✓ Helps | 0.31 (0.27 to 0.34) | 20 of 20 random halves of the days to learn from |
| planes.seats → flights.dest, over flights.tailnum | ✓ Helps | 0.08 (0.06 to 0.11) | 16 of 20 random halves of planes |
| flights.hour → flights.late | ? Not clear | 0.01 (-0.01 to 0.02) | 19 of 20 random halves of the days to learn from |
| weather.precip → flights.late, over flights.origin+time_hour | **Not tested**: only the saved model has it | – | 7 of 20 random halves of the days to learn from |

- **✓ Helps** (ajuda): sem este arco, os voos dos meses posteriores são previstos pior. O modelo de um avião diz muito sobre a companhia.
- **? Not clear** (não está claro): o teste não consegue dizer. Aqui é o arco da hora para `late`.
- **Not tested** (não testado): só o modelo do ano inteiro tem o arco. O que foi testado, de janeiro a agosto, não o tinha.
- **Found again in** (encontrado de novo em) diz em quantas de 20 metades sorteadas dos dados o mesmo arco apareceu. Um arco encontrado em 7
  de 20 pode ser acaso.

Abaixo dos arcos, o relatório diz que o valor mais comum não foi tentado em todas as ligações (*the most common value wasn't tried on every link*): aqui um voo tem até 12 outros voos do mesmo avião, demais para uma tabela com um lugar para cada um.
Para que serve esse valor, com um exemplo em que ele ajuda: [Quando importa a maioria das linhas](mebn-learning-seus-dados-na-janela.md#7-quando-importa-a-maioria-das-linhas). Com `--no-most-common`, o aprendiz nem o tenta.

Os dois arcos que chegam a `late` fazem sentido: mais tarde no dia, e na chuva, mais voos atrasam. Um arco diz que uma coluna ajuda a prever outra, e
nunca que é a causa.

Você pode abrir o `learned.ubf` no UnBBayes, com o plug-in de MEBN. Deixe o `learned.owl` ao lado, porque os dois arquivos andam juntos.
Uma coluna de números sem células vazias, como `seats`, tem dois nós ali: `planes__seats` recebe o próprio número, como 149, e
`planes__seats_group`, o grupo dele. Se você só sabe o grupo, use o segundo.

Se você acrescentar uma linha ali à mão, **dê a ela todas as ligações que você sabe.** O que acontece com um voo sem avião:

- **Ninguém sabe qual é o avião,** então o UnBBayes conta todos os aviões possíveis. Contam mais os que explicam melhor as outras evidências. A resposta vem
  com uma mensagem que começa com *Ninguém sabe*.
- **Com muitos aviões, o UnBBayes pode parar** e dizer que uma tabela seria grande demais. Pergunte então uma vez para cada avião possível.
- **Isso não quer dizer que o voo não tem avião.** Para um voo assim o modelo não tem resposta, porque só aprendeu com voos que têm avião.

Isso precisa do plug-in de MEBN 1.26.0 ou posterior. As versões anteriores podiam dar uma resposta errada sem nenhuma mensagem: se você salvou alguma, pergunte de novo. Mais sobre
isso: [Quando ninguém sabe uma ligação no MEBN](mebn-ligacoes-desconhecidas.md).

## 8. Deixe de fora o que não faz sentido

O teste não sabe dizer se um arco faz sentido. Só você sabe. Este recebeu um ✓:

<!-- from report.md -->

| Arc | Does it help? | Own gain (99% range) | Found again in |
|---|---|---|---|
| weather.humid → flights.hour, over flights.origin+time_hour | ✓ Helps | 0.05 (0.02 to 0.08) | 20 of 20 random halves of the days to learn from |

A umidade ajuda mesmo a adivinhar a hora de um voo, porque a noite e a manhã são diferentes. Mas não é o clima que faz a tabela de horários. Se você
prefere não ter arcos assim no seu modelo, retire-os e aprenda de novo.

Copie `examples/flights-choices.json` para um arquivo novo, `my-choices.json`. A última linha dele é ` ]}`. Ponha uma vírgula entre `]` e `}`, e depois estas linhas antes do `}`:

```json title="arcs"
 "arcs": [
  {"child": "flights.hour", "parent": "weather.humid", "links": ["flights.origin+time_hour"], "choice": "remove"},
  {"child": "flights.hour", "parent": "weather.temp", "links": ["flights.origin+time_hour"], "choice": "remove"}
 ]
```

O segundo arco também está aí porque a temperatura não é um motivo melhor para a hora de um voo. O relatório o mostra como *Not tested* (não testado).

`child` é a coluna a que o arco chega, e `links` diz por qual ligação. O relatório mostra os dois. Depois aprenda numa pasta nova:

```sh
uv run mebn-learning learn-data examples/flights flights-model-2 --choices my-choices.json --date flights.time_hour
```

```text title="Last lines, second model"
On later months, it predicts 3 of 5 columns better than their overall frequencies.
wrote flights-model-2 (report.md, report.json, learned/learned.ubf)
```

O novo relatório termina com *Your changes* (as suas mudanças), que lista os dois arcos. Repare em três coisas:

- **`flights.hour` agora é *Not clear*.** Você abriu mão de uma previsão por um modelo que faz mais sentido para você. A decisão é sua, e o programa não a toma.
- **O aprendizado achou outro arco para o lugar deles,** a partir da velocidade do vento. Para afastar todo o clima da hora, você retiraria esse também.
- **O teste não é mais justo,** porque você já tinha visto o resultado. O relatório avisa:

> These rows were used for 2 tests on this computer, each with different choices. The score is no longer independent: choices made after seeing a score can fit these rows, and then it looks better than on new ones. For an independent score, test on rows that weren't used yet.

(Estas linhas foram usadas em 2 testes neste computador, cada um com escolhas diferentes, e o resultado não é mais independente.) As outras colunas são
aprendidas como antes, então as respostas do próximo passo são as mesmas com qualquer dos dois modelos. Seguimos com o primeiro.

## 9. Pergunte sobre um voo

O `ask` responde uma pergunta sobre uma linha das suas tabelas. Você diz a coluna e a chave da linha: qualquer `id` do `flights.csv` que não ficou de fora no passo 4. O voo 33401 deveria sair do JFK às
18h20 de um dia de outubro, e nenhuma chuva foi registrada nessa hora:

```sh
uv run mebn-learning ask flights-model/check/data flights-model/learned/theory.json --node flights.late --key 33401 --out answer.json
```

```text title="Answer"
flights.late of id 33401: no: 0.6462, yes: 0.3348, missing: 0.0189 (calculated exactly from the learned model)
```

O modelo dá a ele 33% de chance de atrasar. O voo 287351 deveria sair do JFK às 18h de um dia de agosto, e chovia:

```sh
uv run mebn-learning ask flights-model/check/data flights-model/learned/theory.json --node flights.late --key 287351 --out answer.json
```

```text title="Answer"
flights.late of id 287351: no: 0.2736, yes: 0.6577, missing: 0.0688 (calculated exactly from the learned model)
```

Agora são 66%. Para a resposta, o valor que você pergunta fica escondido. Mas os dois voos estão entre as linhas com que este modelo aprendeu,
então isto não é um teste. O `answer.json` lista os valores em que a resposta se apoia: aqui, só a hora e a
chuva.

Os dois voos, na verdade, atrasaram: 170 e 119 minutos. Uma chance de 33% não quer dizer *no horário*: quer dizer um em cada três. E
*calculated exactly* (calculado exatamente) fala da conta, não do modelo. Lembre o que o relatório disse: não confie neste modelo para `late`.

**E se tivesse chovido?** Você pode mudar um valor só para uma pergunta. Primeiro liste o que o modelo sabe do voo 33401:

```sh
uv run mebn-learning ask flights-model/check/data flights-model/learned/theory.json --node flights.late --key 33401 --list --out known.json
```

No `known.json`, a chuva é `weather.precip`: `row` 3780 (a linha) da tabela do tempo, com o estado *up to 0* (até 0), cujo `state_number` é 0. O outro
estado, *over 0* (acima de 0), é o número 1. Escreva isso num arquivo novo, `rain.json`, e pergunte de novo com `--known`:

```json title="rain.json"
[{"node": "weather.precip", "row": 3780, "state_number": 1}]
```

```sh
uv run mebn-learning ask flights-model/check/data flights-model/learned/theory.json --node flights.late --key 33401 --known rain.json --out rain-answer.json
```

```text title="Answer"
flights.late of id 33401: no: 0.2736, yes: 0.6577, missing: 0.0688 (calculated exactly from the learned model)
```

Com chuva, a chance de atrasar passa de 33% para 66%. As suas tabelas não mudam. Isto é o que o modelo espera de um voo com chuva, não uma prova de que a
chuva causa o atraso. Com `null` no `state_number`, o modelo responde como se o valor fosse desconhecido
([ask.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/ask.md#what-if), em inglês).

??? info "O aviso sobre o Ask no import-report.md"
    O relatório do passo 4 diz que o Ask talvez não consiga responder perguntas que usam `carrier`, porque um avião tem 13 voos.
    Isso pode acontecer quando não se sabe a companhia de muitos voos do mesmo avião. A nossa pergunta não usa a companhia.

## O que levar daqui

1. **Deixe de fora o que você não saberia a tempo.** Nós testamos: com o atraso da partida nas tabelas,
   122 dos 188 voos atrasaram, não 56. Esse modelo é inútil, porque precisa saber com quanto atraso o avião partiu.
   Pergunte o mesmo sobre o clima: usamos o que foi medido na hora da partida. Na véspera, você só teria uma previsão.
   O relatório também pergunta isso.
2. **Veja quem ficou de fora.** O nosso não sabe quase nada sobre a Envoy.
3. **Leia o teste antes do modelo,** e procure a coluna que importa para você, não o título.
4. **Um resultado fraco é um resultado.** Colunas melhores, como o aeroporto ou o atraso do voo anterior do avião, podem fazer mais do que outra
   tentativa com as mesmas.

Mais sobre cada passo, em inglês:
[as suas tabelas](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/own-data.md),
[o aprendizado e o relatório](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/learn-data.md) e
[as perguntas](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/ask.md).
