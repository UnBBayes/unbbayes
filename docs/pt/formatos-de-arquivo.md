# Abrir e salvar outros formatos

O UnBBayes guarda redes no formato `.net` do Hugin, mas também abre redes feitas no
[Netica](https://www.norsys.com/) (`.dne`) e as salva em mais dois formatos: o seu XMLBIF (`.xml`), o mais
completo, e o `.net` compactado com GZIP (`.net.gz`), para redes grandes. Este tutorial abre uma rede do Netica,
salva-a nos dois formatos, abre os arquivos salvos e confere que as probabilidades não mudaram. Leva uns dez
minutos.

*In English: [Open and save other formats](../tutorials/file-formats-tutorial.md).
Sem o editor, em código Java (em inglês):
[Open and save other formats with the API](../tutorials/file-formats-tutorial-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md), que mostra como abrir uma rede e compilá-la.
Os nomes de menus e botões abaixo são os da interface em português; entre parênteses, os da interface em inglês.

<!-- tutorial-test: unbbayes.docs.FileFormatsPageTest -->
<!-- The test opens release-examples/bn/dne/Threat_Assessment.dne, compiles it, saves it as .xml and .net.gz, opens
     each saved file, compiles it, and checks the table of this page and of docs/tutorials/file-formats-tutorial.md,
     and the belief lines Netica wrote into the file (#412, #443). -->

!!! success "Verificado por um teste"
    Cada número desta página é recalculado a partir de `Threat_Assessment.dne` a cada build por
    [`FileFormatsPageTest`](../../src/test/java/unbbayes/docs/FileFormatsPageTest.java), que salva e reabre a
    rede em cada formato: o que você vê é o que o UnBBayes calcula.

## Nada a instalar

Os leitores e gravadores desses formatos são plug-ins que vêm com o UnBBayes: a pasta `plugins/` da sua pasta do
UnBBayes tem `unbbayes.io.DneIO` (Netica), `unbbayes.io.XMLBIFIO` (XMLBIF) e `unbbayes.io.GZIPNetIO` (NET em
GZIP), ao lado de `unbbayes.io.NetIO` (NET). O editor escolhe um pela extensão do arquivo.

## 1. Abra o arquivo do Netica

Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `examples/bn/dne/Threat_Assessment.dne` da sua pasta do
UnBBayes ([`Threat_Assessment.dne`](../../release-examples/bn/dne/Threat_Assessment.dne) no código-fonte).

![Threat_Assessment.dne aberto: treze nós em volta de IDPlatform, a janela com o título Threat_Assessment_v3](../assets/tutorials/file-formats-pt/light/01-open.png#only-light)
![Threat_Assessment.dne aberto: treze nós em volta de IDPlatform, a janela com o título Threat_Assessment_v3](../assets/tutorials/file-formats-pt/dark/01-open.png#only-dark)

A rede avalia se uma aeronave no radar é uma ameaça. **IDPlatform**, o tipo de aeronave, explica o que os sensores
informam: a resposta do transponder (**IFF**), o reconhecimento do radar (**ATR**), a velocidade (**Speed**), a
altitude (**Altitude**) e os sinais eletrônicos (**ESM**). A ameaça (**Threat**) depende da aeronave, do seu perfil
de ataque (**AttackProfile**) e dos relatórios de inteligência (**Intelligence**). O título da janela mostra o nome
da rede dentro do arquivo, `Threat_Assessment_v3`, e depois o nome do arquivo.

## 2. Compile a rede

Clique em **Compilar árvore de junção** (*Compile Bayesian Network*) na barra de ferramentas.

![Threat_Assessment compilada: as probabilidades de cada nó, Threat High 33,55 %](../assets/tutorials/file-formats-pt/light/02-compiled.png#only-light)
![Threat_Assessment compilada: as probabilidades de cada nó, Threat High 33,55 %](../assets/tutorials/file-formats-pt/dark/02-compiled.png#only-dark)

Antes de qualquer informação dos sensores, uma trilha é uma ameaça com probabilidade 33,55 %. O Netica guarda a
sua própria resposta no arquivo: cada nó tem uma linha `belief` com as probabilidades que o Netica calculou ao
salvar a rede. Para Threat, é `belief = (0.3354952, 0.6645048)`: o UnBBayes lê as tabelas do Netica e chega aos
mesmos números (a tabela do [passo 6](#6-abra-os-arquivos-salvos) os compara).

Os nós de um arquivo do Netica mantêm as posições do Netica. As caixas da vista compilada são maiores que as do
Netica, e algumas se sobrepõem (Speed e Altitude ficam atrás de ATR e IDPlatform aqui): arraste-as se precisar.

## 3. Salve como XMLBIF

1. Escolha **Arquivo > Salvar como...** (*File > Save as...*).
2. Digite o nome `Threat_Assessment.xml` e clique em **Salvar** (*Save*). A extensão escolhe o formato: `.xml` é
   XMLBIF.

![A caixa Salvar: Nome do Arquivo Threat_Assessment.xml; Arquivos do Tipo lista Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz)](../assets/tutorials/file-formats-pt/light/03-save-as.png#only-light)
![A caixa Salvar: Nome do Arquivo Threat_Assessment.xml; Arquivos do Tipo lista Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz)](../assets/tutorials/file-formats-pt/dark/03-save-as.png#only-dark)

O UnBBayes diz **Arquivo salvo com sucesso!** (*File saved*). Clique em **OK**. O título da janela agora traz o
novo arquivo.

![A mensagem Arquivo salvo com sucesso!, sobre a rede compilada](../assets/tutorials/file-formats-pt/light/04-saved.png#only-light)
![A mensagem Arquivo salvo com sucesso!, sobre a rede compilada](../assets/tutorials/file-formats-pt/dark/04-saved.png#only-dark)

Você pode salvar com a rede compilada, como aqui, ou no modo de edição: o arquivo é o mesmo.

## 4. Salve como NET em GZIP

Faça o mesmo com o nome `Threat_Assessment.net.gz`. É o formato `.net` compactado com GZIP, então o arquivo é bem
menor que o `.xml`.

## 5. E salvar no formato do Netica?

O editor abre arquivos `.dne`, mas ainda não os salva. Tente **Arquivo > Salvar como...** com o nome
`Threat_Assessment_copy.dne`: o UnBBayes responde que *não pode tratar este tipo de arquivo* e lista os formatos
que salva. Nenhum arquivo é gravado.

![O erro: Este módulo não pode tratar este tipo de arquivo; Formato esperado: Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz), LibDAI's factor graph (.fg)](../assets/tutorials/file-formats-pt/light/05-dne-refused.png#only-light)
![O erro: Este módulo não pode tratar este tipo de arquivo; Formato esperado: Net (.net), XMLBIF (.xml), NET in GZIP (.net.gz), LibDAI's factor graph (.fg)](../assets/tutorials/file-formats-pt/dark/05-dne-refused.png#only-dark)

O gravador do Netica existe, mas só é oferecido em Java até que os seus arquivos sejam conferidos no Netica:
[Open and save other formats with the API](../tutorials/file-formats-tutorial-api.md) salva um `.dne` e o lê de
volta.

## 6. Abra os arquivos salvos

1. Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `Threat_Assessment.xml`. Clique em **Compilar
   árvore de junção** (*Compile Bayesian Network*).
2. Faça o mesmo com `Threat_Assessment.net.gz`.

![Threat_Assessment.xml aberto e compilado: as mesmas probabilidades](../assets/tutorials/file-formats-pt/light/06-xml.png#only-light)
![Threat_Assessment.xml aberto e compilado: as mesmas probabilidades](../assets/tutorials/file-formats-pt/dark/06-xml.png#only-dark)

![Threat_Assessment.net.gz aberto e compilado: as mesmas probabilidades](../assets/tutorials/file-formats-pt/light/07-gz.png#only-light)
![Threat_Assessment.net.gz aberto e compilado: as mesmas probabilidades](../assets/tutorials/file-formats-pt/dark/07-gz.png#only-dark)

Cada arquivo dá as probabilidades do passo 2, as mesmas do Netica:

| Nó | Estado | No arquivo do Netica | Aberto do .dne | Aberto do .xml | Aberto do .net.gz |
|---|---|---|---|---|---|
| Threat | High | 33,55 % | 33,55 % | 33,55 % | 33,55 % |
| AttackProfile | Aggresive | 26 % | 26 % | 26 % | 26 % |
| IFF | Garbled | 28,85 % | 28,85 % | 28,85 % | 28,85 % |
| IDPlatform | Airliner | 15,37 % | 15,37 % | 15,37 % | 15,37 % |
| Hostility | Hostile | 15 % | 15 % | 15 % | 15 % |

As tabelas, os estados e as posições passaram pelos dois formatos. O que cada formato mantém e perde em outras
redes (por exemplo, o `.net` não guarda nós contínuos; o XMLBIF guarda tudo) está em
[File formats](../reference/file-formats.md) (em inglês).

## Problemas conhecidos

- [#621](https://github.com/UnBBayes/unbbayes/issues/621): um arquivo do Netica com *nós de título* (caixas de
  texto, como o título e o copyright de `coma.dne` ou `Pathfinder.dne` em `examples/bn/dne/` do código-fonte)
  abre e compila, mas não pode ser salvo em nenhum formato; como `.xml`, grava um arquivo que não abre.
  `Threat_Assessment.dne` não tem nenhum.
- [#622](https://github.com/UnBBayes/unbbayes/issues/622): o título da janela mostra o nome do arquivo em
  minúsculas (`threat_assessment.dne`).

## Próximos passos

- [Open and save other formats with the API](../tutorials/file-formats-tutorial-api.md) (em inglês): as mesmas
  conversões em código Java, incluindo o Netica.
- [File formats](../reference/file-formats.md) (em inglês): todos os formatos e o que cada um mantém.
