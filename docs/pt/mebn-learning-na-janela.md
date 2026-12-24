# Aprender uma MTheory a partir de dados na janela do UnBBayes

<!-- #2583 (E4, metade com janela). Figuras e números: uma execução com o UnBBayes 4.50.0 e o plug-in MEBN 1.22.0
     publicados, este plug-in construído da main em 41479b95 (E3 #2582 já entrou), o mebn-learning instalado com
     uv tool da mesma árvore, Java 21, pintadas com printAll (tools/docs-screenshots/LearnMTheoryTutorial.java, semente 7).
     Os comandos de instalação e o download do plug-in foram executados contra a versão publicada em 2026-12-23. -->

Este tutorial faz o ciclo de aprendizagem MEBN a partir da janela do UnBBayes. Você escolhe uma MTheory cujas
respostas conhece. O UnBBayes então sorteia dados a partir dela, aprende uma nova MTheory só com esses dados e abre
as duas MTheories lado a lado, com um relatório que as compara. A MTheory aprendida é um modelo MEBN comum: você
pode editá-la e fazer perguntas a ela como a qualquer outro.

*In English: [Learn an MTheory from data in the UnBBayes window](../tutorials/mebn-learning-gui.md).*

O item de menu é uma **prévia**: ele executa o programa `mebn-learning`, um pacote Python do projeto UnBBayes, e
mostra o que ele faz. O mesmo ciclo roda sem janela em
[Aprender uma MTheory a partir de dados, do começo ao fim, sem janela](mebn-learning-sem-janela.md), que também
explica cada parte do relatório.

## O que você precisa

- O UnBBayes 4.50.0 ou mais novo, com o plug-in MEBN 1.22.0 ou mais novo; recomendamos o 1.23.1 ([Instalar](instalar.md)).
- Java 21 no PATH, para o lado do UnBBayes: a versão com que o UnBBayes é construído e testado ([Instalar](instalar.md#1-instale-o-java)).
- O [uv](https://docs.astral.sh/uv/) (ou o pipx), para instalar o programa `mebn-learning`, e a rede uma vez.

**1. Instale o programa.** Ele vai para o seu PATH, onde o item de menu o procura:

```sh
uv tool install "git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning"
mebn-learning setup-java
```

O `setup-java` baixa, uma vez, um jar com o núcleo do UnBBayes e o plug-in MEBN publicados, confere o SHA-256 dele e
o guarda no cache do seu usuário. O programa o usa para sortear dados, salvar MTheories e responder perguntas.

**2. Instale o plug-in.** Baixe o `unbbayes.learning.mebn-0.2.0-dist.zip` da
[versão do mebn-learning](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-learning-v0.2.0), descompacte-o na
pasta `plugins` da sua pasta do UnBBayes e abra o UnBBayes.

**3. Pegue o exemplo.** Ponha a MTheory Vehicle Identification e uma população para ela numa só pasta. A população
diz para quais regiões, objetos e relatos sortear dados: 10 regiões, 60 objetos e 60 relatos. Dê a ela o nome da
MTheory, `VehicleIdentification.population.json`, e o diálogo a preenche para você:

```sh
mkdir mebn-learning-demo && cd mebn-learning-demo
base=https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.2.0
curl -fLO $base/examples/mebn/VehicleIdentification/VehicleIdentification.ubf
curl -fLO $base/examples/mebn/VehicleIdentification/VehicleIdentification.owl
curl -fL -o VehicleIdentification.population.json $base/modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json
```

## 1. Abra o diálogo

Escolha **Ferramentas > Aprender MTheory a partir de dados... (prévia)**.

![O menu Ferramentas aberto, com o item Aprender MTheory a partir de dados... (prévia)](../assets/tutorials/mebn-learning-gui-pt/light/01-tools-menu.png#only-light)
![O menu Ferramentas aberto, com o item Aprender MTheory a partir de dados... (prévia)](../assets/tutorials/mebn-learning-gui-pt/dark/01-tools-menu.png#only-dark)

Se uma janela MEBN estiver selecionada, a MTheory dela já vem preenchida. Senão, clique em **Procurar...** ao lado de
**MTheory original (.ubf)** e escolha `VehicleIdentification.ubf`. A população ao lado dela também é preenchida.

## 2. Preencha a execução

![O diálogo: a MTheory, a população, semente 7, a pasta da execução e o mebn-learning encontrado no PATH](../assets/tutorials/mebn-learning-gui-pt/light/02-dialog.png#only-light)
![O diálogo: a MTheory, a população, semente 7, a pasta da execução e o mebn-learning encontrado no PATH](../assets/tutorials/mebn-learning-gui-pt/dark/02-dialog.png#only-dark)

- **Semente:** digite `7`. A mesma MTheory, a mesma população e a mesma semente dão os mesmos dados, a mesma MTheory
  aprendida e o mesmo relatório, então você pode conferir a sua execução com esta página.
- **Pasta da execução:** o padrão é `VehicleIdentification-learned-seed7`, ao lado da MTheory. Ela não pode existir
  ou deve estar vazia: uma execução nunca sobrescreve outra.
- **Programa mebn-learning:** deixe em branco. A linha abaixo diz onde o programa foi encontrado no PATH. Se ele não
  for encontrado, uma mensagem dá o comando de instalação; você também pode escolher o programa com **Procurar...**.

## 3. Execute

Clique em **Executar**. A saída do programa aparece no diálogo enquanto ele sorteia os dados, aprende, salva a MTheory
aprendida e grava o relatório. **Cancelar** para o programa e tudo o que ele iniciou. Neste exemplo a execução levou
menos de um minuto; a maior parte vai nas cinco perguntas, cada uma feita às duas MTheories.

![O diálogo depois da execução: o comando, a linha wrote .../report.md: 6 arcs compared, e Pronto](../assets/tutorials/mebn-learning-gui-pt/light/03-run.png#only-light)
![O diálogo depois da execução: o comando, a linha wrote .../report.md: 6 arcs compared, e Pronto](../assets/tutorials/mebn-learning-gui-pt/dark/03-run.png#only-dark)

A última linha da saída é o resumo do programa, em inglês:

```text
wrote .../VehicleIdentification-learned-seed7/report.md: 6 arcs compared (3 in both, 1 by another path, 2 missing, 2 added), 5 questions (1 failed)
```

!!! tip "Aparece 3 failed em vez de 1 failed?"
    Isso acontece num computador com menos de 16 GB de memória. Por padrão, o Java usa um quarto da memória, e o UnBBayes
    recusa uma pergunta cujas tabelas talvez não caibam nesse espaço. A MTheory aprendida é a mesma; só as perguntas do
    relatório mudam. Para deixar o Java usar 4 GB:

    1. Feche o UnBBayes e abra um terminal na pasta do UnBBayes.
    2. No macOS e no Linux, digite `export JAVA_TOOL_OPTIONS=-Xmx4g` e depois `./unbbayes.sh`. No Windows, no PowerShell,
       digite `$env:JAVA_TOOL_OPTIONS = "-Xmx4g"` e depois `.\unbbayes.bat`.
    3. Execute o exemplo de novo, com outra pasta da execução.

    O ajuste só vale para um UnBBayes iniciado nessa janela do terminal, não pelo ícone. O `JAVA_OPTS`, que dá mais
    memória à própria janela do UnBBayes, não chega às perguntas. Testamos num computador Linux com 8 GB.

Quando a execução falha, o diálogo diz por quê: a entrada que não conseguiu ler, uma pasta da execução em que não
conseguiu gravar ou a etapa que falhou, com o arquivo de log dessa etapa na saída.

## 4. Compare as duas MTheories

Quando a execução termina, o UnBBayes abre três janelas: a MTheory original (`original.ubf`, uma cópia da sua), a
aprendida (`learned/learned.ubf`) e, abaixo delas, o relatório de comparação. Clique em **Fechar** para tirar o
diálogo da frente.

![A MTheory original e a aprendida lado a lado, e o relatório de comparação abaixo delas](../assets/tutorials/mebn-learning-gui-pt/light/04-results.png#only-light)
![A MTheory original e a aprendida lado a lado, e o relatório de comparação abaixo delas](../assets/tutorials/mebn-learning-gui-pt/dark/04-results.png#only-dark)

A MTheory aprendida tem uma MFrag por atributo aprendido, com o nome da entidade e do atributo
(`Object__Location_MFrag`, por exemplo). A primeira tabela do relatório, em inglês, compara os arcos:

| em ambas (in both) | faltando (missing) | a mais (added) | invertidos (reversed) | por outro caminho (other path) |
|---|---|---|---|---|
| 3 | 2 | 2 | 0 | 1 |

Três arcos da original foram aprendidos como são. `ObjectType ← TerrainType` foi aprendido por outro caminho, dois
faltaram e dois foram acrescentados sem existir na original. Desça para ver as tabelas (o quanto cada tabela
aprendida se afasta da original) e as cinco perguntas feitas às duas MTheories. O seu relatório deve ter estes
mesmos números; [Leia o relatório](mebn-learning-sem-janela.md#3-leia-o-relatório) explica cada parte.

A MTheory aprendida é um modelo como qualquer outro: selecione a janela dela e faça uma pergunta, como em
[Um primeiro modelo MEBN e uma consulta](mebn.md). Todos os arquivos da execução estão na pasta da execução: os dados
sorteados, a teoria aprendida, o relatório em Markdown (`report.md`) e como dados (`report.json`).

**Limite conhecido.** Na janela MEBN, muitas evidências fortes que se contradizem podem dar uma resposta errada, sem
erro, e evidências demais que concordam entre si podem mostrar NaN ou zeros em vez de uma resposta ([#2926](https://github.com/UnBBayes/unbbayes/issues/2926)). As perguntas do relatório não têm evidências.

## Próximos passos

- [Aprender uma MTheory a partir de dados, do começo ao fim, sem janela](mebn-learning-sem-janela.md): a mesma
  execução a partir de um terminal, e perguntas suas com achados.
- A sua própria MTheory: dê ao diálogo outro `.ubf` e uma população para ele. A população nomeia as instâncias de
  cada tipo de entidade e dá as relações que os contextos leem; o
  [sampling.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.2.0/python/mebn-learning/docs/sampling.md)
  tem as regras. Comece com uma população pequena.
