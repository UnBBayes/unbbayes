# Aprender uma MTheory dos seus dados, sem janela

<!-- #3540. python/mebn-learning/tests/test_tutorial_own_data.py executa os comandos desta página e da inglesa, e compara cada
     saída, linha de tabela e contagem com a execução. Primeira metade: os dados e as colunas. -->

!!! note "Chega no MEBN Learning 0.3.0"
    Esta página descreve uma versão que ainda não foi publicada. Ela cobre os dois primeiros de seis passos, *Dados* e *Colunas*.
    Os outros, de aprender até fazer uma pergunta, entrarão aqui. Os números ainda podem mudar antes da publicação.

Você tem tabelas que apontam umas para as outras, como voos, os aviões que os fizeram e o clima na hora da partida. Este
tutorial prepara essas tabelas para aprender uma **MTheory**: um modelo probabilístico de todas elas juntas, que o UnBBayes abre e
usa para responder perguntas. Você não precisa de um modelo para começar, nem precisa conhecer MEBN.

*In English: [Learn an MTheory from your own data, without a window](../tutorials/mebn-learning-own-data.md).*

A pergunta a que queremos chegar: **um voo vai chegar com 15 minutos de atraso ou mais?**

## O que você precisa

- O [Git](https://git-scm.com/) e o [uv](https://docs.astral.sh/uv/), um instalador gratuito de programas em Python. Esta metade não precisa de Java.
- O repositório do UnBBayes, que tem o programa e as tabelas do exemplo:

```text
git clone --depth 1 https://github.com/UnBBayes/unbbayes.git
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
- **Elas estão quase vazias:** `wind_gust` e o `speed` dos aviões.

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

A escolha usual para um voo cujo avião não está em `planes.csv` é deixar o voo de fora. Isso nos custa 1.061 dos 6.736 voos, e não são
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
| flights | origin | leave out | no | It is a link to another table, so it isn't learned. |
| flights | hour | number | yes | 3 groups: up to 10, 10 to 16, over 16. |
| flights | late | category | yes | 2 different values, and each is a state. Empty in 97 rows, which is the state "missing". |

- **Um número** é cortado em até três grupos com mais ou menos o mesmo número de linhas.
- **Uma categoria com muitos valores** mantém os cinco mais frequentes, e os demais viram *other* (outros). O modelo não distingue os
  valores que estão em *other*.
- **Uma célula vazia** pode ser um valor próprio, *missing* (ausente). Os 97 voos sem valor em `late` não partiram ou não têm
  um atraso de chegada registrado.
- **`origin` não é aprendida,** porque faz parte da ligação com o clima. Se você quer que o modelo use o aeroporto, acrescente ao
  `flights.csv` uma cópia da coluna com outro nome, como `leaves_from`.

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

## O que vem depois

Agora você tem tabelas prontas para o aprendizado e sabe o que o modelo não vai poder dizer. Os próximos passos deste tutorial chegam
com o MEBN Learning 0.3.0:

- aprender o modelo, com o `learn-data`;
- ler como ele prevê os meses seguintes, também se a resposta for *não muito bem*;
- ver o que ele encontrou, deixar de fora o que não faz sentido e abri-lo no UnBBayes;
- perguntar a ele sobre um voo.

Todos os problemas e escolhas estão em
[Check your own tables before learning](https://github.com/UnBBayes/unbbayes/blob/main/python/mebn-learning/docs/own-data.md) (em inglês).
