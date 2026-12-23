# Aprender uma MTheory a partir de dados, do começo ao fim, sem janela

<!-- RASCUNHO da #2583 (E4, metade sem janela). Só entra depois da E1 (#2580), com cada comando executado de novo na main.
     TODO(E1): refazer em torno de `mebn-learning e2e --mtheory examples/mebn/VehicleIdentification/VehicleIdentification.ubf --population modules/unbbayes.learning.mebn/samples/vehicle-identification.population.json --seed 7 --out DIR` (a execução de resposta conhecida da E1); citar a saída dela; nunca fixar nomes de nós aprendidos (a #2700 os renomeia). -->

*In English: [Learn an MTheory from data, end to end, without a window](../tutorials/mebn-learning-headless.md).*

Este tutorial faz o ciclo inteiro de aprendizagem MEBN a partir de um terminal: gera dados cujo modelo verdadeiro é
conhecido, aprende uma MTheory a partir dos dados, salva-a num arquivo que o editor MEBN abre, faz uma pergunta a ela e
compara o que foi aprendido com o modelo verdadeiro. Nenhuma janela se abre, então os mesmos comandos rodam num
servidor ou num teste.

O aprendiz é o `mebn-learning`, um pacote Python no repositório do UnBBayes. O UnBBayes faz as partes que precisam de
uma MTheory: salvá-la, montar a rede bayesiana específica da situação (SSBN) para uma pergunta e respondê-la.

## O que você precisa

- Um clone do repositório do UnBBayes e o [uv](https://docs.astral.sh/uv/), que instala o pacote e o seu Python no
  primeiro comando.
- Java 8 ou posterior no PATH, para o lado do UnBBayes.
- Acesso à rede uma vez, para buscar o lado do UnBBayes no passo 3.

Execute todos os comandos a partir da pasta do aprendiz, `python/mebn-learning/`:

```sh
cd python/mebn-learning
```

## 1. Gere dados com resposta conhecida

<!-- TODO(E1): o ciclo começa de uma MTheory e de uma população (SampleTables, #1911). Até a E1 entrar, este
     rascunho usa o gerador de teorias plantadas, que já grava o modelo verdadeiro junto com os dados. -->

`generate` sorteia um conjunto de dados relacional a partir de uma teoria plantada e grava a teoria usada,
`truth.json`, junto com as tabelas. A semente é obrigatória, então o mesmo comando dá os mesmos dados em qualquer
máquina:

```sh
uv run mebn-learning generate runs/first --seed 1234 --config G-main --root-entities 10
```

```text title="Output"
wrote G-main (seed 1234) data, truth.json to runs/first
```

A pasta tem uma tabela CSV por tipo de entidade (`T0.csv` a `T3.csv`), o `schema.json` com os tipos, os seus
atributos e as relações entre eles, e o `truth.json`.

## 2. Aprenda a MTheory

```sh
uv run mebn-learning learn runs/first --aggregators VALUE,ANY
```

```text title="Output"
wrote runs/first/learned/theory.json and runs/first/learned/report.md
```

O `theory.json` guarda, para cada atributo, os pais mais prováveis, quão certo o aprendiz está de cada arco e a tabela
de probabilidades ajustada. O `report.md` traz o mesmo para uma pessoa ler. `--aggregators VALUE,ANY` se limita aos
agregadores que o editor MEBN sabe gravar, para que o próximo passo salve a teoria exatamente.

## 3. Salve-a como MTheory

Busque o lado do UnBBayes uma vez. O comando baixa um jar com o código de exportação e de consulta, o núcleo do
UnBBayes publicado e o plug-in MEBN publicado, confere o SHA-256 dele e o guarda no cache do seu usuário:

```sh
uv run mebn-learning setup-java
```

<!-- TODO(release): setup-java responde HTTP 404 até a versão do pacote publicar o seu jar. Colar aqui a saída da
     instalação da versão publicada. -->

Depois gere o arquivo de evidências a partir dos dados e exporte:

```sh
uv run python -m mebn_learning.roundtrip runs/first runs/first/learned/theory.json runs/first/learned/findings.json
uv run mebn-learning export runs/first/learned/theory.json runs/first/learned/learned.ubf --report runs/first/learned/export-report.json
```

```text title="Output"
wrote runs/first/learned/findings.json (26 queries)
exported 13 families to runs/first/learned/learned.ubf; every family exact
```

*Every family exact* quer dizer que cada tabela aprendida entrou na MTheory sem mudança. O `export-report.json` diz
isso família por família; com mais dados, algumas famílias têm entidades com mais instâncias relacionadas do que o
UnBBayes consegue montar numa tabela, e o relatório as marca.

O `learned.ubf` abre no editor MEBN como qualquer MTheory: **Arquivo > Abrir**, e escolha o arquivo.

## 4. Faça uma pergunta a ela

```sh
uv run mebn-learning query runs/first/learned/learned.ubf runs/first/learned/findings.json --node A0 --entity T0x0 --out runs/first/learned/posteriors.json
```

```text title="Output"
wrote 1 queries to runs/first/learned/posteriors.json
```

O UnBBayes montou a SSBN de `A0(T0x0)` com as evidências dos dados e gravou as probabilidades dela:

| estado | probabilidade |
|---|---|
| A0_s0 | 12,12 % |
| A0_s1 | 21,21 % |
| A0_s2 | 66,67 % |

Elas vêm da árvore de junção do UnBBayes, em float32. Uma consulta cuja rede é grande demais para a inferência exata
volta com `"built": false` e o motivo; com `--root-entities 100` em vez de 10, esta volta assim.

## 5. Compare com o modelo verdadeiro

<!-- TODO(E1): `mebn-learning compare RUN_DIR` lê a pasta de execução da E1 (run.json, mapping.json, queries.json,
     data/conditionals.jsonl, learned/data/). Mostrar a execução de resposta conhecida da E1: a tabela de estrutura
     (nos dois, invertido, outro caminho, faltando, a mais, esforço de reparo), as distâncias dos parâmetros e as
     linhas das consultas, cada número tirado da execução mostrada, com o núcleo e o motor nomeados (R47, #2663). -->

## Próximos passos

- [Um primeiro modelo MEBN e uma consulta](mebn.md): o editor MEBN, para abrir o `learned.ubf`.
- [Um primeiro modelo MEBN e uma consulta com a API](mebn-api.md#consultas-sem-janela-em-poucas-linhas): o mesmo
  tipo de consulta a partir de Java, com `HeadlessMebn`.
