# Testar o aprendiz em um modelo que você conhece, na janela do UnBBayes

<!-- #3024 (antes #2583). Figuras e números: tools/docs-screenshots/MebnLearningCheck.java, que aperta os botões da própria janela, com a semente 7. -->

*Você ainda tem a 0.2.0, com o item de menu "Aprender MTheory a partir de dados... (prévia)"? Leia [esta página como era na 0.2.0](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.2.0/docs/pt/mebn-learning-na-janela.md).*

Até onde dá para confiar em um modelo aprendido de dados? Um jeito de descobrir é usar um modelo cujas respostas você conhece. O UnBBayes gera
dados a partir dele, põe o modelo de lado e aprende um novo só com esses dados. Depois você compara os dois.

Este tutorial faz isso com uma **MTheory** sobre a identificação de veículos. A MTheory aprendida é um modelo MEBN comum: você pode editá-la e
fazer perguntas a ela como a qualquer outro.

*In English: [Check the learner on a model you know, in the UnBBayes window](../tutorials/mebn-learning-gui.md).*

Você pode fazer o mesmo com comandos: [Aprender uma MTheory a partir de dados, do começo ao fim, sem janela](mebn-learning-sem-janela.md). Para
aprender com dados que você já tem, leia [Aprender uma MTheory dos seus dados na janela do UnBBayes](mebn-learning-seus-dados-na-janela.md).

## O que você precisa

1. **O UnBBayes** 4.53.0 ou mais novo (mas não 5.0), com o plug-in MEBN [1.26.0](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.26.0) ou mais novo ([Instalar](instalar.md)). Se a pasta
   `plugins` tiver um mais antigo, como `unbbayes.prs.mebn-1.25.0`, descompacte o novo nela e apague a pasta do antigo.
2. **O plug-in MEBN Learning.** Baixe o `unbbayes.learning.mebn-0.5.0-dist.zip` da [página da versão](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-learning-v0.5.0).
   Descompacte-o na pasta `plugins` da sua pasta do UnBBayes e abra o UnBBayes. Se ela já tem uma pasta `unbbayes.learning.mebn-…` de uma versão mais antiga, apague-a antes.
3. **O [uv](https://docs.astral.sh/uv/getting-started/installation/),** um instalador gratuito de programas em Python. Quem aprende é um pequeno
   programa separado, que o UnBBayes instala com ele.
4. **O exemplo.** Crie uma pasta e salve nela estes quatro arquivos. Se o navegador mostrar o texto em vez de salvar, use *Salvar página como* e mantenha o nome.
    - O modelo: [VehicleIdentification.ubf](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/examples/mebn/VehicleIdentification/VehicleIdentification.ubf) e
      [VehicleIdentification.owl](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/examples/mebn/VehicleIdentification/VehicleIdentification.owl). Uma MTheory é sempre esses dois arquivos juntos.
    - Duas **populações**, que dizem para quais coisas gerar dados:
      [uma com 400 objetos](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/modules/unbbayes.learning.mebn/samples/vehicle-identification-400.population.json) e
      [uma com 60](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json).

Neste modelo, cada objeto está em uma região e tem relatos sobre ele. O terreno da região diz algo sobre o tipo do objeto: um veículo de
esteiras (*Tracked*), um de rodas (*Wheeled*) ou nenhum veículo (*NonVehicle*).

## Abra a janela

Escolha **Ferramentas > Aprendizado MEBN...**.

![A página inicial: Aprender dos seus dados e Testar o aprendiz](../assets/tutorials/mebn-learning-own-data-pt/light/01-start.png#only-light)
![A página inicial: Aprender dos seus dados e Testar o aprendiz](../assets/tutorials/mebn-learning-own-data-pt/dark/01-start.png#only-dark)

Na primeira vez, um cartão diz que falta o programa que aprende. Clique em **Instalar** e espere o cartão sumir.
Se você tem um programa mais antigo, como o 0.3.1, o cartão diz *O mebn-learning pode ser atualizado*, e o botão é **Atualizar para o 0.5.0**.

Depois clique em **Escolher uma MTheory…** e escolha `VehicleIdentification.ubf`. Se houver uma MTheory aberta no UnBBayes, a janela propõe essa. Cinco passos
aparecem à esquerda.

## 1. Preparar: quantos dados

Clique em **Escolher um arquivo de população…** e escolha o de 400 objetos. Depois digite `7` como **Semente**. A mesma semente gera os mesmos dados, então os seus
números vão ser os desta página.

![Preparar: o modelo com 7 atributos e 8 arcos, 400 objetos, semente 7](../assets/tutorials/mebn-learning-gui-pt/light/02-setup.png#only-light)
![Preparar: o modelo com 7 atributos e 8 arcos, 400 objetos, semente 7](../assets/tutorials/mebn-learning-gui-pt/dark/02-setup.png#only-dark)

A página já diz o que esperar: o modelo tem 8 arcos, e o aprendiz consegue representar 6 deles. **Quais 2 ele não representa, e por quê?** diz quais são os outros. Por
exemplo, a velocidade de um objeto depende da velocidade dele um instante antes, e o aprendiz não tem arcos de um atributo para ele mesmo.

A execução ganha uma pasta nova ao lado do modelo. Ela nunca grava por cima de outra.

Clique em **Gerar dados e aprender**.

## 2. Aprender: espere um pouco

A página mostra quatro etapas: gerar os dados, aprender, gravar a MTheory e compará-la com a original. Aqui levou pouco mais de um minuto, quase tudo na
comparação. Você pode parar com **Cancelar** e continuar a mesma execução depois.

![Aprender: o teste terminou, 4 de 6 arcos recuperados, com o tempo de cada etapa](../assets/tutorials/mebn-learning-gui-pt/light/03-learn.png#only-light)
![Aprender: o teste terminou, 4 de 6 arcos recuperados, com o tempo de cada etapa](../assets/tutorials/mebn-learning-gui-pt/dark/03-learn.png#only-dark)

Quando termina, o último passo se abre sozinho, porque é ele que tem o resultado. Vamos ler esse primeiro e depois voltar.

## 5. Comparar: quão perto chegou

![Comparar: 4 de 6 arcos recuperados, 3 diferenças](../assets/tutorials/mebn-learning-gui-pt/light/04-compare.png#only-light)
![Comparar: 4 de 6 arcos recuperados, 3 diferenças](../assets/tutorials/mebn-learning-gui-pt/dark/04-compare.png#only-dark)

**4 de 6 arcos recuperados, 3 diferenças.** A tabela diz o que aconteceu com cada arco:

- **Recuperado:** quatro arcos são como no original.
- **Por outro caminho:** o aprendiz descobriu que o terreno conta para o tipo do objeto, mas vai de um ao outro por 2 ligações em vez de 1.
- **Perdido:** `Weather → ImageTypeReport`. Em 400 relatos, o aprendiz não descobriu que o tempo conta.
- **A mais:** `ObjectType → MTI`. No original, `MTI` depende da velocidade. Esse é um dos dois arcos que o aprendiz não representa, então ele usou o tipo do objeto,
  do qual a velocidade depende.

Os cartões resumem o resto. Em média, as probabilidades aprendidas estão a 5% de distância das do original, e as respostas a cinco perguntas têm 7% de diferença. Pare o mouse
sobre um desses números para ver o que ele quer dizer.

**Abrir as duas MTheories** mostra a original e a aprendida no editor MEBN. **Exportar relatório…** salva esta página como página da web ou em Markdown.

## 3. Revisar: veja o que foi recuperado

Clique em **Revisar**, à esquerda. A figura tem o modelo aprendido, com uma marca em cada diferença.

![Revisar: o modelo aprendido em figura, com as marcas das diferenças](../assets/tutorials/mebn-learning-gui-pt/light/05-review.png#only-light)
![Revisar: o modelo aprendido em figura, com as marcas das diferenças](../assets/tutorials/mebn-learning-gui-pt/dark/05-review.png#only-dark)

Clique em um atributo para ler sobre ele à direita. **Lista** tem o mesmo em linhas.

Fique com **ObjectType** e clique em **Perguntar sobre ele**.

## 4. Perguntar: a mesma pergunta aos dois

Um arco que falta parece ruim, mas o que importa é o que o modelo responde. Aqui os dois modelos respondem à mesma pergunta: *o que é o objeto `o1`?*

![Perguntar: as respostas dos dois modelos sobre ObjectType de o1, primeiro sem evidência e depois com ela](../assets/tutorials/mebn-learning-gui-pt/light/06-ask.png#only-light)
![Perguntar: as respostas dos dois modelos sobre ObjectType de o1, primeiro sem evidência e depois com ela](../assets/tutorials/mebn-learning-gui-pt/dark/06-ask.png#only-dark)

1. **Sem nada observado,** o original dá a mesma chance, 45%, a um veículo de esteiras e a um de rodas. O modelo aprendido pende para o de rodas, com 51,9%. As respostas têm
   7% de diferença.
2. Clique em **Perguntar aos dois** e espere de 10 a 15 segundos. A pergunta é feita de novo **com evidência**: os valores que esta execução gerou perto do objeto. O terreno é
   muito acidentado e a imagem mostra um veículo de esteiras. Agora os dois modelos têm quase certeza de que é de esteiras: 97,7% e 96,2%. As respostas têm só 2% de diferença.

Então este modelo aprendido é mais fraco quando sabe pouco, e fica perto do original quando tem evidência.

**Nova pergunta…** pergunta sobre outro atributo ou outra coisa.

!!! tip "Um modelo não deu resposta?"
    A página diz por quê. Se a pergunta é grande demais, mais memória para o Java pode ajudar. Por padrão, o Java usa um quarto da memória do computador. Para deixá-lo usar 4 GB:

    1. Feche o UnBBayes e abra um terminal na pasta do UnBBayes.
    2. No macOS e no Linux, digite `export JAVA_TOOL_OPTIONS=-Xmx4g` e depois `./unbbayes.sh`. No Windows, no PowerShell,
       digite `$env:JAVA_TOOL_OPTIONS = "-Xmx4g"` e depois `.\unbbayes.bat`.

    O ajuste só vale para um UnBBayes iniciado nessa janela do terminal, não pelo ícone.

## Experimente com menos dados

Quanto ajudaram os 400 objetos? Clique em **Preparar**, escolha a população com 60 objetos, mantenha a semente e clique em **Gerar dados e aprender** outra vez. Agora são 5
diferenças. Volte a **Preparar**:

![Preparar: O que mais dados trazem, com 60 objetos e com 400](../assets/tutorials/mebn-learning-gui-pt/light/07-more-data.png#only-light)
![Preparar: O que mais dados trazem, com 60 objetos e com 400](../assets/tutorials/mebn-learning-gui-pt/dark/07-more-data.png#only-dark)

**O que mais dados trazem** lista as suas execuções com este modelo:

| Objetos | Arcos recuperados | Probabilidades |
|---|---|---|
| 60 | 3 de 6 | 13% de distância |
| 400 | 4 de 6 | 5% de distância |

Com mais dados, as probabilidades aprendidas chegam bem mais perto, e mais um arco é recuperado. Uma execução de cada tamanho é uma pista, não uma prova: clique em
**Nova semente** e execute cada tamanho algumas vezes.

## O que levar daqui

1. **Olhe as respostas, não só os arcos.** Um modelo com outra estrutura pode dar quase as mesmas respostas.
2. **Saiba o que o aprendiz não representa.** Nenhuma quantidade de dados traz esses arcos de volta.
3. **Teste antes de confiar.** Um teste com uma população do tamanho das suas tabelas mostra o que esperar dessa quantidade de dados.

**Com um modelo seu,** escolha o `.ubf` dele e uma população para ele. O
[sampling.md](https://github.com/UnBBayes/unbbayes/blob/mebn-learning-v0.5.0/python/mebn-learning/docs/sampling.md), em inglês, diz como escrever uma. Comece com uma pequena.

**Limite conhecido, só com um UnBBayes anterior ao 4.51.1.** Na janela MEBN, muitas evidências fortes que se contradizem podem dar uma
resposta errada, sem erro ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)). Um UnBBayes mais novo não tem esse problema.

Mais sobre os números: [o mesmo com comandos](mebn-learning-sem-janela.md#3-leia-o-relatório) explica cada parte do relatório.
