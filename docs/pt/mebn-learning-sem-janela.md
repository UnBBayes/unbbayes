# Aprender uma MTheory a partir de dados, do começo ao fim, sem janela

<!-- #2583 (E4, metade sem janela). Saídas abaixo: uma execução na main em f9f8b97f (E1 #2715 já entrou) com esta página,
     núcleo 4.50.0 e plug-in MEBN 1.23.0 no jar da ponte, Java 21. Executada de novo a partir de um clone da tag
     mebn-learning-v0.2.0 com o jar publicado em 2026-12-23: as mesmas respostas. -->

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
git clone --depth 1 --branch mebn-learning-v0.2.0 https://github.com/UnBBayes/unbbayes.git
cd unbbayes
```

Execute todos os comandos a partir da pasta do aprendiz, `python/mebn-learning/`. Busque o lado do UnBBayes uma vez:
o comando baixa um jar com o núcleo do UnBBayes e o plug-in MEBN publicados, confere o SHA-256 dele e o guarda no
cache do seu usuário.

```sh
cd python/mebn-learning
uv run mebn-learning setup-java
```

## 1. Execute o ciclo

A MTheory é a *Vehicle Identification*, que vem com o plug-in MEBN: regiões têm um tipo de terreno e um clima, objetos
numa região têm um tipo de objeto, e laudos sobre um objeto dizem o que um sensor viu. O arquivo de população nomeia
10 regiões, 60 objetos, 60 laudos e 2 instantes de tempo, e diz onde fica cada objeto e de que trata cada laudo. A
semente fixa todos os sorteios.

```sh
uv run mebn-learning e2e --mtheory ../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population ../../modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json --seed 7 --out vi-run
```

```text title="Output"
wrote vi-run/report.md: 6 arcs compared (3 in both, 1 by another path, 2 missing, 2 added), 5 questions (1 failed)
```

Leva cerca de 20 segundos. A maior parte são as perguntas do relatório, cada uma feita às duas MTheories por um
processo Java próprio. Execute de novo com a mesma semente noutra pasta e todos os arquivos, menos o `cost.json` e a
`logs/`, saem iguais, byte a byte.

!!! tip "Aparece 3 failed em vez de 1 failed?"
    Isso acontece num computador com menos de 16 GB de memória. Por padrão, o Java usa um quarto da memória, e o UnBBayes
    recusa uma pergunta cujas tabelas talvez não caibam nesse espaço. A MTheory aprendida é a mesma; só as perguntas do
    relatório mudam. Deixe o Java usar 4 GB, apague a pasta `vi-run` e execute o comando de novo na mesma janela do
    terminal:

    - macOS e Linux: `export JAVA_TOOL_OPTIONS=-Xmx4g`
    - Windows (PowerShell): `$env:JAVA_TOOL_OPTIONS = "-Xmx4g"`

    O ajuste só vale nessa janela do terminal. O Java pode mostrar uma linha que começa com
    `Picked up JAVA_TOOL_OPTIONS`; isso é normal. Testamos num computador Linux com 8 GB, onde a execução usou menos de
    1 GB.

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
núcleo 4.50.0 do UnBBayes com o plug-in MEBN 1.23.0, por inferência exata na árvore de junção.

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

**(c) Perguntas.** Cada pergunta é feita às duas MTheories na população amostrada, sem evidências. Os fatos de
`VehicleIdentification.plm`, a base de conhecimento do próprio exemplo, não são usados: os dados não foram
amostrados a partir deles.

| pergunta | original | aprendida | TV |
|---|---|---|---|
| TerrainType(r1): OffRoad, Road, VeryRough | 0,30; 0,50; 0,20 | 0,21; 0,67; 0,12 | 0,1667 |
| Weather(r1): Clear, Cloudy | 0,75; 0,25 | 0,86; 0,14 | 0,1136 |
| ObjectType(o1): NonVehicle, Tracked, Wheeled | 0,10; 0,45; 0,45 | 0,12; 0,87; 0,01 | 0,4410 |
| GISReport(p1): OffRoad, Road, VeryRough | 0,325; 0,45; 0,225 | 0,24; 0,59; 0,17 | 0,1385 |
| ImageTypeReport(p1) | 0,70; 0,15; 0,15 | CELL_CAP_EXCEEDED | - |

Uma pergunta que falha é uma linha do relatório, não uma queda do programa. Aqui a rede da MTheory aprendida para
`ImageTypeReport(p1)` precisa de uma tabela maior do que a inferência exata consegue montar; o `report.json` traz a
mensagem do UnBBayes, com o tamanho. Os números aprendidos vêm de um mundo de 60 objetos; mais dados os aproximam.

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

Os nomes dos estados no arquivo são os aprendidos (`Region__TerrainType_s0` e assim por diante); o
`learned/data/labels.json` dá os nomes originais deles na mesma ordem.

## 5. A sua própria MTheory

Passe ao `e2e` outra MTheory e uma população para ela. A população nomeia as instâncias de cada tipo de entidade e dá
as relações que os contextos leem; o [sampling.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.2.0/python/mebn-learning/docs/sampling.md)
tem as regras, e o [e2e.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.2.0/python/mebn-learning/docs/e2e.md), cada
opção e código de saída (em inglês). Comece com uma população pequena: as perguntas instanciam a MTheory inteira
sobre ela.

## Próximos passos

- [Um primeiro modelo MEBN e uma consulta](mebn.md): o editor MEBN, para abrir o `original.ubf` e o
  `learned/learned.ubf` lado a lado.
- [Um primeiro modelo MEBN e uma consulta com a API](mebn-api.md#consultas-sem-janela-em-poucas-linhas): perguntas a
  partir de Java, com `HeadlessMebn`.
