# Aprender uma MTheory a partir de dados, do começo ao fim, sem janela

<!-- #2583 (E4, metade sem janela). Saídas abaixo: uma execução em 2026-12-25 do branch de versão da 0.3.0, com a
     versão 0.3.0 e um jar da ponte feito dele (núcleo 4.50.0, plug-in MEBN 1.23.1), Java 21. Seguido de novo em 2026-12-26 com a
     0.4.0 (plug-in MEBN 1.25.0): os mesmos resultados. -->

Este tutorial faz o ciclo inteiro de aprendizagem MEBN a partir de um terminal, num só comando. Ele parte de uma
MTheory cujas respostas você conhece, sorteia dados a partir dela, aprende uma nova MTheory só com os dados, salva-a
num arquivo que o editor MEBN abre e grava um relatório que compara o que foi aprendido com a MTheory de onde os
dados vieram. Depois faz à MTheory aprendida uma pergunta sua. Nenhuma janela se abre, então os mesmos comandos rodam
num servidor ou num teste.

*In English: [Learn an MTheory from data, end to end, without a window](../tutorials/mebn-learning-headless.md).*

O aprendiz é o `mebn-learning`, um pacote Python no repositório do UnBBayes. O UnBBayes faz as partes que precisam de
uma MTheory: sortear os dados, salvar a MTheory aprendida, montar a rede bayesiana específica da situação (SSBN) para
uma pergunta e respondê-la.

## O que você precisa

- Um clone do repositório do UnBBayes na tag desta versão (o comando está abaixo) e o [uv](https://docs.astral.sh/uv/), que instala o pacote e o seu Python no
  primeiro comando.
- Java 21 no PATH, para o lado do UnBBayes: a versão com que o UnBBayes é construído e testado ([Instalar](instalar.md#1-instale-o-java)).
- Acesso à rede uma vez, para buscar o lado do UnBBayes.

Clone a tag da versão, não a `main`: o `setup-java` baixa o jar da versão que está no seu clone, e só as versões
publicadas têm um. O aviso do Git sobre "detached HEAD" é normal.

```sh
git clone --depth 1 --branch mebn-learning-v0.4.0 https://github.com/UnBBayes/unbbayes.git
cd unbbayes
```

Execute todos os comandos a partir da pasta do aprendiz, `python/mebn-learning/`. Busque o lado do UnBBayes uma vez:
o comando baixa um jar com o núcleo do UnBBayes e o plug-in MEBN publicados, confere o SHA-256 dele e o guarda no
cache do seu usuário.

```sh
cd python/mebn-learning
uv run mebn-learning setup-java
```

## Antes da execução: veja o que há para aprender

O `describe` lê a MTheory e a população e diz o que uma execução poderia aprender com elas. É rápido, não precisa de Java e só mostra o resultado na tela:

```sh
uv run mebn-learning describe ../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population ../../modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json
```

```text title="Output"
7 attributes to learn.
The model has 8 arcs, and the learner can express 6 of them.
  Not MTI(rpt, t) <- Speed(obj, t): tied along 2 chains at once, of [2, 3] steps; a relation given as data excludes what the short path also reaches (A3)
  Not Speed(obj, t) <- Speed(obj, tPrev): on its own instances (A2)
Region: 10, which gives 10 rows
Object: 60, which gives 60 + 120 rows
Report: 60, which gives 60 + 120 rows
TimeStep: 2, which gives 2 rows
```

Ou seja, há 7 atributos a aprender, e dois dos oito arcos da original não podem ser encontrados, por mais dados que haja: o aprendiz não tem como
expressá-los. O relatório do passo 3 compara os outros seis. As linhas (*rows*) são as das tabelas que a execução vai sortear. O
[e2e.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/e2e.md#before-a-run) explica cada motivo (em inglês).

## 1. Execute o ciclo

A MTheory é a *Vehicle Identification*, que vem com o plug-in MEBN: regiões têm um tipo de terreno e um clima, objetos
numa região têm um tipo de objeto, e laudos sobre um objeto dizem o que um sensor viu. O arquivo de população nomeia
10 regiões, 60 objetos, 60 laudos e 2 instantes de tempo, e diz onde fica cada objeto e de que trata cada laudo. A
semente fixa todos os sorteios.

```sh
uv run mebn-learning e2e --mtheory ../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population ../../modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json --seed 7 --out vi-run
```

```text title="Output"
wrote vi-run/report.md: 6 arcs compared (3 in both, 1 by another path, 2 missing, 2 added), 5 questions (0 failed)
```

Leva cerca de 20 segundos. A maior parte são as perguntas do relatório, cada uma feita às duas MTheories por um
processo Java próprio. Execute de novo com a mesma semente noutra pasta e todos os arquivos saem iguais, byte a
byte, menos o `cost.json`, o `events.jsonl` e a pasta `logs/`, que guardam os tempos.

**Parou antes do fim?** Depois de um Ctrl+C, de uma queda ou de reiniciar o computador, dê o mesmo comando de novo com `--continue`:

```sh
uv run mebn-learning e2e --mtheory ../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population ../../modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json --seed 7 --out vi-run --continue
```

Ele mantém os passos que já tinham terminado e segue dali, e os resultados são os mesmos que sem a parada. As entradas, a semente e as opções têm de ser as
mesmas; se não forem, ele diz o que mudou e para ([e2e.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/e2e.md#going-on-after-a-stop), em inglês).

## 2. O que ele gerou

| passo | o que fez | onde |
|---|---|---|
| copy | copiou a MTheory que você passou | `original.ubf`, `.owl`, `.plm` |
| sample | instanciou a MTheory para a população e sorteou um mundo: 620 nós, 440 deles sorteados | `data/` |
| import, learn | leu as tabelas e aprendeu uma MTheory a partir delas | `learned/theory.json`, `learned/report.md` |
| export | salvou-a como uma MTheory que o editor abre | `learned/learned.ubf`, `learned/export-report.json` |
| record | casou os nomes aprendidos com os da original e escolheu as perguntas | `mapping.json`, `queries.json`, `run.json` |
| compare | comparou as duas MTheories | `report.md`, `report.json` |

O aprendiz dá a cada nó aprendido o nome da sua tabela e coluna, então o `TerrainType` da original é
`Region.TerrainType` na MTheory aprendida; o `mapping.json` guarda esse dicionário. O `cost.json` tem o tempo e a
memória de cada passo.

## 3. Leia o relatório

O `vi-run/report.md` tem três partes. Os números abaixo são da execução acima; as perguntas foram respondidas pelo
núcleo 4.50.0 do UnBBayes com o plug-in MEBN 1.25.0, por inferência exata na árvore de junção.

**(a) Estrutura.** Cada arco da original foi encontrado, está faltando ou é alcançado por outro caminho; os arcos que
o aprendiz acrescentou também aparecem:

| filho | pai | situação |
|---|---|---|
| GISReport | TerrainType | nos dois |
| ImageTypeReport | ObjectType | nos dois |
| Speed | ObjectType | nos dois |
| ObjectType | TerrainType | outro caminho (2 passos na MTheory aprendida, 1 na original) |
| ImageTypeReport | Weather | faltando |
| Speed | TerrainType | faltando |
| MTI | ObjectType | a mais |
| Weather | TerrainType | a mais |

O esforço de reparo é de 5 posições, contra 6 para começar do zero.

**(b) Parâmetros.** Para cada atributo, a distância entre as probabilidades aprendidas e as da original em cada nó da
amostra, como variação total (TV; 0 é igual, 1 é o mais distante possível):

| atributo | nós | TV médio |
|---|---|---|
| Weather | 10 | 0,2216 |
| TerrainType | 10 | 0,1667 |
| ImageTypeReport | 60 | 0,1159 |
| ObjectType | 60 | 0,0918 |
| GISReport | 60 | 0,0444 |

`MTI` e `Speed` têm dois argumentos (um objeto e um instante de tempo), e esta parte cobre só nós com um.

**(c) Perguntas.** Cada pergunta é feita às duas MTheories na população amostrada, sem evidências. As duas
recebem as ligações entre as linhas, como a região de cada objeto. Os fatos de
`VehicleIdentification.plm`, a base de conhecimento do próprio exemplo, não são usados: os dados não foram
amostrados a partir deles.

| pergunta | original | aprendida | TV |
|---|---|---|---|
| TerrainType(r1): OffRoad, Road, VeryRough | 0,30; 0,50; 0,20 | 0,21; 0,67; 0,12 | 0,1667 |
| Weather(r1): Clear, Cloudy | 0,75; 0,25 | 0,86; 0,14 | 0,1136 |
| ObjectType(o1): NonVehicle, Tracked, Wheeled | 0,10; 0,45; 0,45 | 0,09; 0,42; 0,49 | 0,0419 |
| GISReport(p1): OffRoad, Road, VeryRough | 0,325; 0,45; 0,225 | 0,24; 0,59; 0,17 | 0,1385 |
| ImageTypeReport(p1): NonVehicle, Tracked, Wheeled | 0,17; 0,40; 0,43 | 0,15; 0,36; 0,48 | 0,0526 |

Uma pergunta que falha é uma linha do relatório com um erro, não uma queda do programa. Aqui nenhuma falhou. Os números aprendidos vêm de um mundo de 60 objetos; mais dados os aproximam.

**Perguntas suas, com evidências.** O `compare` confere cada resposta, também quando muitas evidências fortes se contradizem. Se não consegue
conferir uma, o relatório diz isso e não dá resposta. Na 0.2.0, uma pergunta assim podia receber uma resposta errada, sem erro ([#2926](https://github.com/UnBBayes/unbbayes/issues/2926)).

## 4. Faça uma pergunta sua

Gere um arquivo de evidências a partir dos dados aprendidos e pergunte à MTheory aprendida sobre a região `r1`. O
aprendiz a chama de `Regionx0`, a primeira linha de `learned/data/Region.csv`; o `mapping.json` lista todas as
entidades.

```sh
uv run python -m mebn_learning.roundtrip vi-run/learned/data vi-run/learned/theory.json vi-run/findings.json
uv run mebn-learning query vi-run/learned/learned.ubf vi-run/findings.json --node Region.TerrainType --entity Regionx0 --out vi-run/terrain.json
```

```text title="Output"
wrote vi-run/findings.json (14 queries)
wrote 1 queries to vi-run/terrain.json
```

O `terrain.json` dá OffRoad 21,21 %, Road 66,67 %, VeryRough 12,12 %: a tabela aprendida do `TerrainType`. Agora
acrescente o que os dados dizem do clima (em `r1` ele era Clear):

```sh
uv run mebn-learning query vi-run/learned/learned.ubf vi-run/findings.json --node Region.TerrainType --entity Regionx0 --observe Region.Weather --out vi-run/terrain-weather.json
```

```text title="Output"
wrote 1 queries to vi-run/terrain-weather.json
```

Road sobe para 75,44 %, e OffRoad e VeryRough caem para 12,28 % cada. O aprendiz ligou `Weather` a `TerrainType` (um
arco que a original não tem), então uma evidência num move o outro.

**Faça a mesma pergunta às duas MTheories.** O `ask-both` pergunta à original e à aprendida sobre qualquer objeto, região ou laudo, pelos nomes da
original:

```sh
uv run mebn-learning ask-both vi-run --node ObjectType --entity o1 --out vi-run/both.json
```

```text title="Output"
ObjectType of o1: 4.2% apart with only the links known, 5.9% apart with 4 values known
```

Só com as ligações conhecidas, as respostas diferem em 4,2%: é a pergunta sobre `o1` do passo 3. Depois as duas também recebem quatro valores que a
execução sorteou: o terreno e o clima da região do objeto e as duas coisas que o laudo sobre ele diz. Uma é *Tracked*, e as duas MTheories concordam: 98% na
original, 93% na aprendida. A diferença então é de 5,9%. O `both.json` tem os quatro valores e todas as respostas ([ask-both.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/ask-both.md), em inglês).

Os nomes dos estados no arquivo são os aprendidos (`Region__TerrainType_s0` e assim por diante); o
`learned/data/labels.json` dá os nomes originais deles na mesma ordem.

## 5. A sua própria MTheory

Passe ao `e2e` outra MTheory e uma população para ela. A população nomeia as instâncias de cada tipo de entidade e dá
as relações que os contextos leem; o [sampling.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/sampling.md)
tem as regras, e o [e2e.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.4.0/python/mebn-learning/docs/e2e.md), cada
opção e código de saída (em inglês). Comece com uma população pequena: as perguntas instanciam a MTheory inteira
sobre ela.

## Próximos passos

- [Um primeiro modelo MEBN e uma consulta](mebn.md): o editor MEBN, para abrir o `original.ubf` e o
  `learned/learned.ubf` lado a lado.
- [Um primeiro modelo MEBN e uma consulta com a API](mebn-api.md#consultas-sem-janela-em-poucas-linhas): perguntas a
  partir de Java, com `HeadlessMebn`.
