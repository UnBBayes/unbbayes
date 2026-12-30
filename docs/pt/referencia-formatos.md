# Formatos de arquivo

<!-- tutorial-test: unbbayes.docs.FileFormatsReferencePageTest -->

Os formatos de arquivo que o UnBBayes lê e grava, a classe que cuida de cada um e o que se perde ao salvar. Para
aprender com um exemplo, siga [Abrir e salvar outros formatos](formatos-de-arquivo.md); para abrir e salvar no editor,
veja [Abrir e salvar](editor.md#abrir-e-salvar).

*In English: [File formats](../reference/file-formats.md).*

!!! success "Conferido por um teste"
    O [`FileFormatsReferencePageTest`](../../src/test/java/unbbayes/docs/FileFormatsReferencePageTest.java) salva redes
    de exemplo em cada formato, abre os arquivos salvos e os compara com os originais. Ele confere todas as células da
    tabela [O que cada formato guarda](#o-que-cada-formato-guarda) e o aviso de exemplo.

## Resumo

| Formato | Extensão | Lido por | Gravado por | Editor | Modo texto |
|---|---|---|---|---|---|
| Hugin NET | `.net` | `NetIO` | `NetIO` | abre e salva | lê (`CountCompatibleNetIO`) |
| NET compactado com GZIP | `.net.gz` | `GZIPNetIO` | `GZIPNetIO` | abre e salva | não |
| XMLBIF do UnBBayes 0.4, 0.5 e 0.6 | `.xml` | `XMLBIFIO` | `XMLBIFIO` (sempre 0.6) | abre e salva | lê |
| Netica DNE | `.dne` | `DneIO` | `DneIO`, só em Java (veja [abaixo](#netica-dne)) | só abre | lê |
| Grafo de fatores do libDAI | `.fg` | nenhum | `LibDAIFactorGraphIO` | só salva | não |
| Estrutura da árvore de junção | `.json` | nenhum | `JSONStructureIO` | não | grava, com `-json` |
| Evidências para o modo texto | qualquer uma, em geral `.txt` | `EvidenceIO` | nenhum | não | lê, com `-i` |

Todas as classes estão no pacote [`unbbayes.io`](../../src/main/java/unbbayes/io/NetIO.java) (`JSONStructureIO` está em
`unbbayes.io.structure`). Elas implementam `BaseIO` (`load(File)`, `save(File, Graph)`).

O editor não chama essas classes diretamente. Ele usa os plug-ins da pasta `plugins/` do download, um para cada um dos
cinco primeiros formatos, e escolhe a classe pela extensão do arquivo. O modo texto
([`TextModeRunner`](../../src/main/java/unbbayes/example/TextModeRunner.java)) tem a sua própria lista: `.net` (com
`CountCompatibleNetIO`), `.dne` e `.xml`. Ele não reconhece um arquivo `.net.gz` passado em `-n`: mostra a ajuda.

Os formatos dos plug-ins (MEBN/PR-OWL, OOBN, MSBN) estão no [fim desta página](#formatos-dos-plug-ins).

## O que cada formato guarda

"Sim" quer dizer que o arquivo salvo, aberto de novo, tem o mesmo que a rede que foi salva. O `.net.gz` é igual ao
`.net`.

| O quê | .net | .xml | .dne |
|---|---|---|---|
| Nós, estados, arcos e tabelas | sim | sim | sim |
| Nós de decisão e de utilidade | sim | sim | sim |
| Nós contínuos | não | sim | não |
| Descrições, também com quebras de linha | sim | sim | sim |
| Nomes de nós com parênteses | sim | sim | não |
| Um nome de rede com espaços | sim | sim | não |
| Posições dos nós | sim | sim | sim |
| Cores dos nós | sim | sim | não |
| O tamanho de um só nó | não | sim | não |
| A anotação *aprendida de um arquivo* | sim | sim | não |

- **Os nós contínuos** nunca somem em silêncio: a gravação é interrompida, com uma mensagem que diz o nome do nó e, no
  `.net`,
  manda usar o XMLBIF.
- **A ordem dos pais de um nó** pode mudar quando você troca de formato, por exemplo de `[B, E]` para `[E, B]` quando a
  `asia.net` é salva como `.xml`. As probabilidades não mudam.
- **A anotação *aprendida de um arquivo*** tem os nomes das colunas de que a rede foi aprendida e um número aleatório, para
  que o UnBBayes possa perguntar a você antes que um modelo on-line veja a rede. Ela nunca tem o nome do arquivo, o número
  de linhas nem um valor. Um formato sem lugar para ela, como o `.dne`, o `.fg` ou o de um plug-in, a guarda ao lado da rede, em
  `<arquivo>.provenance.json`: mantenha os dois arquivos juntos. O UnBBayes guarda a anotação desde a versão 4.53.0. As
  versões anteriores abrem esses arquivos e perdem a anotação ao salvar. **Os nomes das colunas continuam na anotação, mesmo
  depois que você apaga os nós delas.** Antes de compartilhar uma rede, abra o arquivo dela, ou o que fica ao lado, em um
  editor de texto e procure por `FromFile`. Descompacte antes um `.net.gz`.

## Avisos ao abrir um arquivo

Alguns problemas não impedem um arquivo de abrir. O editor então os lista em uma janela com o título *Aberto com
avisos*; em Java, chame `getLoadWarnings()` depois de `load`. Por exemplo,
`examples/mebn/CGU/FraudInPublicProcurement-SSBN.net` abre com este:

> A hierarquia de nós foi gravada por uma versão antiga sem escapes: 16 rótulos foram lidos como pastas e corrigidos

| Formato | Você é avisado quando |
|---|---|
| `.net` | declarações próprias do Hugin (`HR_...`) ficaram de fora; uma tabela está vazia; uma hierarquia ou aspas gravadas por uma versão antiga foram consertadas ou cortadas |
| `.xml` | o arquivo foi lido como uma versão diferente da que ele declara |
| `.dne` | um bloco `user` ou a política de uma decisão já resolvida ficou de fora; um nó não tem tabela, ou só tem uma `equation`, e o UnBBayes torna os seus estados igualmente prováveis; os títulos dos estados não combinam com os estados; um nó tem um `kind` que o UnBBayes não conhece; um nó tem nomes para os estados e também faixas de números (`levels`), e as faixas ficaram de fora; um nó tem `evidence`, ou uma que não pode ser usada |

Preencha a tabela que o aviso diz estar vazia antes de compilar a rede.

## Hugin NET

`.net`, o formato de texto do [Hugin](https://www.hugin.com/). É o formato principal do UnBBayes e o da maioria dos
exemplos. Classe: [`NetIO`](../../src/main/java/unbbayes/io/NetIO.java).

**O que é lido**: o bloco `net` (`name`, `node_size`, `tree`, as cores do UnBBayes), os blocos `node`, `decision`,
`utility` e `continuous node` (`label` como descrição, `position`, `states`, os campos de explicação do UnBBayes) e os
blocos `potential` (`data`, `normal`).

**Limites**

- **Os atributos que o UnBBayes não conhece ficam de fora.** Em um nó, um atributo desconhecido, como `subtype`, mostra
  `This file do not conform with the NET specification. l.10: Unknown statement: subtype` no console, e o arquivo abre
  assim mesmo. Os atributos desconhecidos do bloco `net`, por exemplo o `label`, ficam de fora sem mensagem.
- **Os nós contínuos não podem ser salvos**, como mostra `examples/bn/xml-bif/CN.xml`. Use o XMLBIF.
- **O tamanho de um só nó não é salvo.** Um nó alargado no XMLBIF 0.6 (por exemplo `Sprinkler`, em
  `WetGrass_XMLBIF6.xml`, 101×60) volta com o tamanho de nó da rede.

A anotação *aprendida de um arquivo* é o atributo `UnBBayes_LearnedFromFile` do bloco `net`, com um texto JSON em ASCII.

**As notas** de um nó ou da rede são o atributo `UnBBayes_Notes`, um só texto entre aspas com `\n` para a quebra de linha, no bloco `node`, `decision` ou `utility`, ou no bloco `net`. Um nó de explicação guarda o seu texto em `%descricao`. Sem notas nada é escrito, versões anteriores abrem o arquivo com um aviso para cada nota e a ignoram, e os outros formatos não o guardam.

**As tabelas de contagens** (parâmetros de Dirichlet) são as que o atributo `UnBBayes_Count_Tables` da rede cita, por exemplo
em [`src/test/resources/N1N2N3_counts.net`](../../src/test/resources/N1N2N3_counts.net). Desde o UnBBayes 5.0, o `NetIO` divide
cada coluna pela sua soma ao abrir o arquivo, e uma coluna de zeros passa a ter probabilidades iguais. Assim, o editor mostra
probabilidades.

- **Ao salvar, as contagens são gravadas de novo**, com o atributo, mesmo depois de compilar a rede.
- **Uma tabela que você mudou é salva com as suas probabilidades.** O nó dela sai do atributo.

Antes do UnBBayes 5.0, o editor mostra as próprias contagens até a rede ser compilada, e o arquivo salvo fica sem o atributo.

**O modo texto** lê `.net` com [`CountCompatibleNetIO`](../../src/main/java/unbbayes/io/CountCompatibleNetIO.java), um
`NetIO` que guarda todas as tabelas como contagens se o arquivo não tem esse atributo.

## NET compactado com GZIP

`.net.gz`, um arquivo `.net` compactado com GZIP, para redes grandes. Classe:
[`GZIPNetIO`](../../src/main/java/unbbayes/io/GZIPNetIO.java), um `NetIO`. Guarda e perde exatamente o mesmo que o
`.net`. Nas janelas de arquivo do editor, ele é o **NET in GZIP (.net.gz)**. O modo texto não o lê.

## XMLBIF do UnBBayes

`.xml`. Classe: [`XMLBIFIO`](../../src/main/java/unbbayes/io/XMLBIFIO.java), que passa o trabalho para uma classe por
versão, em `unbbayes.io.xmlbif.version4`, `version5` e `version6`.

!!! warning "Não é o XMLBIF de outras ferramentas"
    Estes são esquemas XML do próprio UnBBayes, não o formato XMLBIF 0.3 de Cozman, usado por ferramentas como o Weka.
    Um arquivo XMLBIF 0.3 (`<BIF VERSION="0.3">`) não abre: o UnBBayes responde `This format is not supported.`

- **Leitura**: o `XMLBIFIO` tenta a versão 0.6, depois a 0.5, depois a 0.4.
- **Imagens**: um arquivo pode trazer imagens (`mmedia`, ou `MMIDIA` na 0.4). O UnBBayes não as mostra nem as grava ao
  salvar. Uma imagem danificada fica de fora, e o resto do arquivo abre
  ([#3119](https://github.com/UnBBayes/unbbayes/issues/3119)).
- **Gravação**: sempre na versão 0.6 (`<XMLBIF version="0.6">`), seja qual for a versão do arquivo.
- **A anotação *aprendida de um arquivo*** é um comentário antes do cabeçalho, `<!-- unbbayes.learnedFromFile {...} -->`. As
  versões anteriores recusam um arquivo com um atributo ou elemento que não conhecem e pulam um comentário.

O XMLBIF 0.6 é o formato mais completo: só ele guarda nós contínuos e o tamanho de um só nó.

## Netica DNE

`.dne`, o formato de texto do [Netica](https://www.norsys.com/). Classe:
[`DneIO`](../../src/main/java/unbbayes/io/DneIO.java). O editor abre esse formato, mas não o oferece para salvar. Em
Java, `DneIO.save` o grava: veja [Abrir e salvar outros formatos com a API](formatos-de-arquivo-api.md).

**O que é lido**: o nome da rede e, de cada `node`, o `title` (como descrição), `states`, `statetitles`, `levels`, `numstates`,
`parents`, `probs`, `functable`, o `center` do bloco `visual` (como posição) e o `kind`, com os nós de decisão e de utilidade.
As linhas de um nó podem estar em qualquer ordem. Um nó feito a partir de um modelo (`define node T {...}` e
`node A (T) {...}`) recebe as linhas do modelo que ele mesmo não tem, também a tabela. O resto fica de fora, por exemplo comentários, fontes e conjuntos de nós.

**Limites**

- **Os nós de título do Netica** (`kind = CONSTANT`, por exemplo `TITLE1` em `coma.dne`) são abertos como nós com um só
  estado, `constant`, e são salvos assim em todos os formatos.
- **As faixas de números** (`levels`) viram os estados de um nó com `discrete = FALSE` sem nomes para os estados, por
  exemplo `0To2`. Se o nó tem nomes, eles são usados e as faixas ficam de fora, com uma mensagem.
- **Estados sem nome**: com `discrete = TRUE`, cada número de `levels` é o nome de um estado, por exemplo `2020`. Um número
  que aparece de novo recebe outro nome, `2020_2`. Só com `numstates`, os nomes são `state0`, `state1` e assim por diante,
  porque o Netica conta os estados a partir de 0. `numstates` pode ser no máximo 10.000.
- **`@imposs`** em uma tabela é um caso que o autor considera impossível. Se um arquivo tem algum, todo nó com mais de um estado
  recebe o estado extra `absurd` para esses casos. **`@undef`** é um caso sem probabilidades: todos os estados são igualmente
  prováveis nele, e uma mensagem diz qual é o nó.
- **Uma tabela com valores de menos ou de mais** não é lida: o arquivo não abre, e a mensagem diz qual é o nó e a linha.
  O mesmo vale para uma tabela com mais de 10 milhões de valores.
- **Um nó sem `probs` e sem `functable`** recebe a mesma probabilidade em todos os estados, como no Netica, e uma mensagem
  diz qual é. O seu `belief` não é usado: é o resultado que o Netica mostrou por último, com a evidência daquele momento.
  Se um nó assim tem uma `equation`, o Netica calcula a tabela a partir dela. O UnBBayes não lê equações, então preencha você
  mesmo essa tabela.
- **A evidência** é inserida na primeira compilação depois de abrir o arquivo, e pelo `open_network` do assistente e do MCP. Depois
  disso, é evidência como qualquer outra: *Desfazer*, *Reiniciar* ou uma nova compilação a retira. Uma mensagem diz quais são os
  nós, e salvar a rede não a guarda. As formas são um estado (`evidence = young`), o número de um estado contado a partir de 0
  (`#0` ou `0` é o primeiro, também em um nó com faixas), uma opção de uma decisão e verossimilhanças (`(0.5, 0.1)`). Um valor
  medido (`value = 5`, ou um número com ponto decimal em `evidence`) vai para a sua faixa, ou para o estado que tem esse valor. No
  limite entre duas faixas, ele vai para a de cima. Se um nó tem `evidence` e `value`, conta a `evidence`.
  Qualquer outra evidência fica de fora, e uma mensagem diz qual é. Um programa em Java a insere com
  [`FileEvidence`](../../src/main/java/unbbayes/io/FileEvidence.java). A versão web a insere quando o
  arquivo é aberto; os outros plug-ins e o modo texto não a inserem.
- **Ao salvar, os nomes têm de ser identificadores do Netica**: letras, dígitos e `_`. Os outros caracteres são
  trocados, e `Chest-clinic` vira `Chest_clinic`.
- **Os nós contínuos não podem ser salvos.**

## Grafo de fatores do libDAI

`.fg`, o formato de grafo de fatores do [libDAI](https://staff.fnwi.uva.nl/j.m.mooij/libDAI/). Classe:
[`LibDAIFactorGraphIO`](../../src/main/java/unbbayes/io/LibDAIFactorGraphIO.java). Só grava: escreve um fator por nó (as
variáveis, o número de estados de cada uma e os valores da tabela). O editor o oferece em **Salvar como...**. Os nós
contínuos não são gravados: para `CN.xml` (quatro nós, três deles contínuos), o arquivo anuncia quatro fatores, mas só
tem o do nó discreto.

## Estrutura da árvore de junção (JSON)

O modo texto com `-json` grava a estrutura que o algoritmo da árvore de junção montou: os nós, os cliques e os
separadores, em um arquivo `structure.json` na pasta atual (ou `SAIDA.structure.json` com `-o SAIDA`). Classe:
[`JSONStructureIO`](../../src/main/java/unbbayes/io/structure/JSONStructureIO.java). O arquivo descreve a rede compilada
e não pode ser aberto como rede.

```sh
java -jar unbbayes.jar -n examples/bn/net/asia.net -json
```

## Arquivos de evidências

O `-i ARQUIVO` do modo texto lê evidências com o [`EvidenceIO`](../../src/main/java/unbbayes/io/EvidenceIO.java): um
`NÓ: ESTADO` por linha, em que `ESTADO` é o nome do estado ou o seu número, a partir de 1. `#` começa um comentário.

- O nome de um estado pode ter espaços: o estado é o resto da linha depois dos dois-pontos, e `C5: no defect` informa o
  estado `no defect`. As aspas em volta do nome são aceitas e retiradas (`C5: "no defect"`).
- Um nó desconhecido, um estado desconhecido, um número fora dos estados do nó ou uma linha que não diz o estado do nó
  é um erro, que diz o
  arquivo e a linha (`evidence.txt, line 3: node C5 has no state "maybe" (its states: no defect, defect).`). Antes da
  versão 4.50.0, um nó desconhecido era ignorado sem aviso.

## Formatos dos plug-ins

Estes formatos são de plug-ins, cujo código está em `modules/`. O que eles perdem ao salvar **não foi conferido** para
esta página.

| Formato | Extensão | Plug-in e classes |
|---|---|---|
| MEBN com PR-OWL | `.ubf` (arquivo do UnBBayes) com uma ontologia `.owl` | plug-in MEBN: `unbbayes.io.mebn.UbfIO`, `PrOwlIO`; PR-OWL 2: `UbfIO2` |
| Rede bayesiana orientada a objetos (OOBN) | `.oobn` | plug-in OOBN: `unbbayes.io.oobn.impl.DefaultOOBNIO` |
| Rede bayesiana multisseccionada (MSBN) | uma pasta de arquivos `.net` | plug-in MSBN: `unbbayes.io.msbn.impl.DefaultMSBNIO` |

Há exemplos em [`examples/mebn/`](../../examples/mebn/Asia/asia3.ubf), `examples/oobn/` e `examples/msbn/`. Para
instalar um plug-in, veja [Plug-ins](plugins.md).
