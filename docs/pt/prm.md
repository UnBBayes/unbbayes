# Experimentar os modelos relacionais probabilísticos (PRM)

Um *modelo relacional probabilístico* (PRM) acrescenta probabilidades a um banco de dados relacional. Cada
tabela é uma classe, cada linha um objeto, e um atributo pode depender de atributos de linhas relacionadas,
encontradas pelas chaves estrangeiras. Aqui o tipo sanguíneo de uma pessoa depende dos tipos sanguíneos do pai
e da mãe. Você abre uma pequena árvore genealógica, pergunta o tipo sanguíneo de George Washington, depois
informa ao UnBBayes o da mãe dele e pergunta de novo. Leva uns cinco minutos.

*In English: [Try probabilistic relational models (PRM)](../tutorials/prm.md).
Sem o editor, em código Java: [Experimentar os modelos relacionais probabilísticos com a API](prm-api.md).*

!!! warning "Experimental"
    Os plug-ins de PRM são experimentais (*ALPHA*, nas palavras deles): funcionam para exemplos pequenos como
    este, têm arestas a aparar (veja [Problemas conhecidos](#problemas-conhecidos)) e podem mudar. Antes de
    começar, [instale e execute o UnBBayes](instalar.md) e leia
    [Sua primeira rede bayesiana](primeira-rede.md). Os nomes de menus abaixo são os da interface em
    português, com os da interface em inglês entre parênteses.

<!-- tutorial-test: unbbayes.docs.PrmPageTest -->
<!-- The test opens the same .sql file, compiles it from George Washington's BloodType as the Skeleton tab's
     compile button does, without and with Mary = O, and checks both tables of this page and of
     docs/tutorials/prm.md (#502, #443). -->

!!! success "Verificado por um teste"
    Cada probabilidade desta página é recalculada a partir de `BloodType_AUX.sql` a cada build por
    [`PrmPageTest`](../../modules/unbbayes.prs.prm/src/test/java/unbbayes/docs/PrmPageTest.java): os números
    que você vê são os que o UnBBayes calcula.

## Instale o plug-in de PRM

Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.prs.prm-<versão>-dist.zip` e descompacte-o na pasta `plugins/` da sua pasta do UnBBayes. Abra o
UnBBayes de novo: **Arquivo > Abrir...** (*File > Open...*) passa a abrir também arquivos de PRM (`.sql`), e o
**Arquivo > Novo...** (*File > New...*) ganha **PRM**, que cria um PRM vazio (também um botão na barra de ferramentas).

### Encontre o plug-in

Abra **Arquivo > Novo...** (*File > New...*): **PRM** tem seu próprio ícone, duas tabelas ligadas por uma relação; o mesmo ícone está no seu botão da barra de ferramentas. Desde o PRM 0.2.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

![Arquivo > Novo... com BN e PRM e seus ícones](../assets/tutorials/prm-pt/light/00-menu.png#only-light)
![Arquivo > Novo... com BN e PRM e seus ícones](../assets/tutorials/prm-pt/dark/00-menu.png#only-dark)

## O modelo

A pasta do plug-in tem o exemplo `examples/BloodType_AUX.sql`
(`plugins/unbbayes.prs.prm-<versão>/examples/` na sua pasta do UnBBayes,
[`modules/unbbayes.prs.prm/examples/BloodType_AUX.sql`](../../modules/unbbayes.prs.prm/examples/BloodType_AUX.sql)
no código-fonte). É um script SQL no dialeto próprio do plug-in:

- uma tabela `Person` (pessoa) com as colunas `id`, `Father` (pai), `Mother` (mãe) e `BloodType` (tipo
  sanguíneo), cujos valores são `A`, `B`, `AB` e `O`;
- três pessoas: George Washington, o pai dele, Augustine, e a mãe, Mary. O tipo sanguíneo de ninguém é
  conhecido;
- num comentário sobre a coluna `BloodType`, a dependência: o tipo sanguíneo de uma pessoa depende do do pai
  e do da mãe, com uma tabela de 64 probabilidades (4 tipos para cada um dos 16 pares de tipos dos pais).

O plug-in só aceita uma dependência do mesmo atributo
([#533](https://github.com/UnBBayes/unbbayes/issues/533)); por isso o tipo da mãe passa por uma segunda
tabela, `AuxPerson`, cujo `BloodType` apenas copia o da `Person`. Daí o nome `_AUX`.

## 1. Abra o modelo

1. Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `BloodType_AUX.sql`. A janela de PRM se abre na
   aba **Esquema** (*Schema*): as tabelas (classes) à esquerda.
2. Clique em **Person**: as colunas (atributos) aparecem à direita. `id`, `Father` e `Mother` são
   *obrigatórias* (**Obrigatório**, *Mandatory*): toda linha tem um valor. `BloodType` não é: onde está vazia, é uma variável
   aleatória.

![A janela de PRM na aba Esquema: as classes Person e AuxPerson à esquerda e os atributos de Person, id, Father, Mother e BloodType(A,B,AB,O)](../assets/tutorials/prm-pt/light/01-schema.png#only-light)
![A janela de PRM na aba Esquema: as classes Person e AuxPerson à esquerda e os atributos de Person, id, Father, Mother e BloodType(A,B,AB,O)](../assets/tutorials/prm-pt/dark/01-schema.png#only-dark)

## 2. Pergunte o tipo sanguíneo de George Washington

1. Clique na aba **Esqueleto** (*Skeleton*) e depois em **Person**. A tabela mostra as linhas (os objetos):
   George Washington, cujo pai é Augustine e a mãe é Mary, e os pais dele. A coluna `BloodType` está vazia.
2. Clique na célula vazia de `BloodType` da linha de George Washington.

![A aba Esqueleto: as linhas de Person, George Washington, Augustine e Mary, com o botão de compilar e a caixa Mostrar a RB gerada acima](../assets/tutorials/prm-pt/light/02-skeleton.png#only-light)
![A aba Esqueleto: as linhas de Person, George Washington, Augustine e Mary, com o botão de compilar e a caixa Mostrar a RB gerada acima](../assets/tutorials/prm-pt/dark/02-skeleton.png#only-dark)

3. Deixe **Mostrar a RB gerada** (*Show generated BN*) marcada e clique no botão de compilar, o terceiro da
   barra de ferramentas (*Compilar o PRM a partir da célula selecionada*).

O UnBBayes monta uma rede bayesiana a partir das células relacionadas a essa: um nó por célula, com o nome
`<tabela>_<id>_<coluna>` e as probabilidades da dependência. Ele abre a rede já compilada. Os nós são
posicionados ao acaso ([#536](https://github.com/UnBBayes/unbbayes/issues/536)): arraste-os para onde quiser.

![A rede compilada: os nós do tipo sanguíneo de Augustine e de Mary acima do de George Washington, que é A com 60,94 % e O com 39,06 %](../assets/tutorials/prm-pt/light/03-compiled.png#only-light)
![A rede compilada: os nós do tipo sanguíneo de Augustine e de Mary acima do de George Washington, que é A com 60,94 % e O com 39,06 %](../assets/tutorials/prm-pt/dark/03-compiled.png#only-dark)

| Nó | A | B | AB | O |
|---|---|---|---|---|
| Person_Augustine_BloodType | 75,00 % | 0,00 % | 0,00 % | 25,00 % |
| Person_Mary_BloodType | 75,00 % | 0,00 % | 0,00 % | 25,00 % |
| AuxPerson_Mary_BloodType | 75,00 % | 0,00 % | 0,00 % | 25,00 % |
| Person_George Washington_BloodType | 60,94 % | 0,00 % | 0,00 % | 39,06 % |

Os pais de Augustine e de Mary não estão na tabela, então o plug-in dá a eles a primeira coluna da tabela da
dependência, a de pai e mãe do tipo A: 75 % A e 25 % O, sem chance de B ou AB
([#535](https://github.com/UnBBayes/unbbayes/issues/535)). O tipo de George Washington decorre dos deles.

## 3. Informe o tipo sanguíneo de Mary

1. Feche a janela da rede. Na janela de PRM, ainda em **Esqueleto** e **Person**, dê um duplo clique na célula
   `BloodType` da linha de Mary, digite `O` e tecle Enter. Uma célula com valor é uma evidência.
2. Clique de novo na célula `BloodType` de George Washington e depois no botão de compilar.

![A aba Esqueleto com O na célula BloodType de Mary](../assets/tutorials/prm-pt/light/04-evidence.png#only-light)
![A aba Esqueleto com O na célula BloodType de Mary](../assets/tutorials/prm-pt/dark/04-evidence.png#only-dark)

A nova rede tem o nó de Mary fixado em O, e o tipo sanguíneo de George Washington muda:

![A rede compilada de novo: o nó de Mary é O com 100 %, o de George Washington é A com 37,5 % e O com 62,5 %](../assets/tutorials/prm-pt/light/05-given-mary.png#only-light)
![A rede compilada de novo: o nó de Mary é O com 100 %, o de George Washington é A com 37,5 % e O com 62,5 %](../assets/tutorials/prm-pt/dark/05-given-mary.png#only-dark)

| Tipo sanguíneo | Sem evidência | Dado que o de Mary é O |
|---|---|---|
| A | 60,94 % | 37,50 % |
| B | 0,00 % | 0,00 % |
| AB | 0,00 % | 0,00 % |
| O | 39,06 % | 62,50 % |

Uma mãe do tipo O transmite um gene O, e O passa a ser o tipo mais provável. Digite só A ou O nas células dos
pais: B ou AB têm probabilidade 0 aqui, e a rede mostra então 0 % em tudo, sem mensagem
([#535](https://github.com/UnBBayes/unbbayes/issues/535)).

## O outro plug-in de PRM: PRM - RU

`unbbayes.prs.prm2-<versão>-dist.zip` instala um segundo plug-in de PRM, separado, o *PRM com incerteza de
referência*. Ele lê as tabelas de um banco de dados de verdade, por JDBC, e você desenha as dependências entre
colunas num diagrama. Os exemplos dele são bancos [Derby](https://db.apache.org/derby/), que não precisam de
servidor. Para ver um:

1. Escolha **Arquivo > Novo... > PRM - RU** (*File > New... > PRM - RU*). O ícone mostra as mesmas duas tabelas do PRM, com uma relação tracejada, incerta. Desde o PRM - RU 0.3.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

    ![Arquivo > Novo... com BN e PRM - RU e seus ícones](../assets/tutorials/prm-ru-pt/light/00-menu.png#only-light)
    ![Arquivo > Novo... com BN e PRM - RU e seus ícones](../assets/tutorials/prm-ru-pt/dark/00-menu.png#only-dark)

2. Em **Nova fonte de dados** (*New data source*), troque a URL inteira por
    `jdbc:derby:plugins/unbbayes.prs.prm2-<versão>/examples/bloodType/BloodType.db` (se você abriu o UnBBayes
    a partir de outra pasta, escreva o caminho completo depois de `jdbc:derby:`) e clique em **OK**. O campo começa
    com o formato de uma URL MySQL com `user=` e `password=` vazios: preencha-os só para um servidor de banco de
    dados seu. O BloodType é um banco Derby embutido e não precisa de nenhum dos dois.

    ![A caixa Nova fonte de dados com a URL JDBC do exemplo BloodType](../assets/tutorials/prm-ru-pt/light/06-ru-source.png#only-light)
    ![A caixa Nova fonte de dados com a URL JDBC do exemplo BloodType](../assets/tutorials/prm-ru-pt/dark/06-ru-source.png#only-dark)

A janela mostra a tabela `PERSON` do banco, com as setas das duas chaves estrangeiras, `FATHER` e `MOTHER`,
para o próprio `ID`. O Derby escreve na pasta do banco que abre: use uma cópia se quiser manter o exemplo como
está.

![A janela do PRM - RU: a tabela PERSON com as colunas ID, FATHER, MOTHER, NAME e BLOODTYPE](../assets/tutorials/prm-ru-pt/light/07-ru-schema.png#only-light)
![A janela do PRM - RU: a tabela PERSON com as colunas ID, FATHER, MOTHER, NAME e BLOODTYPE](../assets/tutorials/prm-ru-pt/dark/07-ru-schema.png#only-dark)

### Perguntar o tipo sanguíneo de XX

O banco sabe alguns tipos sanguíneos e outros não. `XX` (id 34) não tem, mas a mãe dela, `baraja` (id 12), é
B. Faça o tipo sanguíneo de uma pessoa depender do da mãe e pergunte o de XX.

1. Na tabela `PERSON` da janela, clique em `BLOODTYPE` (o pai: o da mãe) e depois em `BLOODTYPE` de novo (o
    filho: o da pessoa). O diálogo **Escolha um caminho até o pai** lista os caminhos de um ao outro pelas
    chaves estrangeiras. Escolha `PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE`: do tipo
    sanguíneo da mãe, pelo `ID` dela, até a `MOTHER` do filho. Se os caminhos aparecerem cortados, alargue o
    diálogo até conseguir ler `PERSON.ID PERSON.MOTHER`: o caminho do pai começa com as mesmas palavras. Deixe
    a função de agregação como está (com uma só mãe ela não é usada) e clique em **OK**. Aparece um botão de
    tabela no fim da linha `BLOODTYPE`.

    ![O diálogo Escolha um caminho até o pai com o caminho PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE](../assets/tutorials/prm-ru-pt/light/08-ru-dependency.png#only-light)
    ![O diálogo Escolha um caminho até o pai com o caminho PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE](../assets/tutorials/prm-ru-pt/dark/08-ru-dependency.png#only-dark)

2. Clique nesse botão de tabela. A primeira tabela é para uma pessoa cuja mãe não está no banco: o plug-in a
    preenche com a parcela de cada tipo sanguíneo entre os conhecidos. Clique em **Aceitar**. A segunda tabela é
    o tipo sanguíneo do filho (linhas) dado o da mãe (colunas). Digite nela estes números e clique em
    **Aceitar**:

    | Filho ↓ · mãe → | A | AB | B | O |
    |---|---|---|---|---|
    | A | 0.7 | 0.1 | 0.1 | 0.1 |
    | AB | 0.1 | 0.7 | 0.1 | 0.1 |
    | B | 0.1 | 0.1 | 0.7 | 0.1 |
    | O | 0.1 | 0.1 | 0.1 | 0.7 |

    Eles foram inventados para esta página: o filho tem o tipo da mãe com 70 % e cada outro tipo com 10 %. A
    herança real depende do pai e da mãe, como no exemplo do PRM acima.

    Um pai que não está no banco é desconhecido. Se o atributo depende dele mesmo, como aqui, e a linha não tem pai
    nenhum, ela usa a primeira tabela do passo 2 como está. Se a linha tem um pai por outra dependência, ou se o pai
    que falta é outro atributo, a tabela dos estados conhecidos é ponderada: cada estado do pai que falta pesa o que
    diz a tabela de "sem pai" dele, e todos pesam igual se ele não tem essa tabela.
    Quando várias linhas são pais
    pela mesma dependência (os vários filhos de uma mãe, por exemplo), a função de agregação combina as colunas delas:
    **mean**, **min**, **max** ou **add**. A **subtract** só funciona com um pai, pois as linhas não têm ordem.

    ![A tabela de PERSON.BLOODTYPE dado o da mãe, com 0.7 na diagonal e 0.1 no resto](../assets/tutorials/prm-ru-pt/light/09-ru-table.png#only-light)
    ![A tabela de PERSON.BLOODTYPE dado o da mãe, com 0.7 na diagonal e 0.1 no resto](../assets/tutorials/prm-ru-pt/dark/09-ru-table.png#only-dark)

3. Clique no botão à direita do título `PERSON`: as linhas da tabela aparecem embaixo do diagrama. Clique na
    célula `BLOODTYPE` vazia de XX (linha `34`).

O UnBBayes monta uma rede bayesiana com as linhas ligadas a XX e a abre já compilada: um nó por
pessoa, chamado `PERSON <id> BLOODTYPE`. Os tipos sanguíneos que o banco sabe são evidência: o B de
`baraja` e o O do outro filho dela, `bacteria cabeluda` (id 10).

![A rede compilada: PERSON 12 BLOODTYPE é B e PERSON 10 BLOODTYPE é O (evidência), PERSON 34 BLOODTYPE é B com 70 % e A, AB e O com 10 % cada](../assets/tutorials/prm-ru-pt/light/10-ru-compiled.png#only-light)
![A rede compilada: PERSON 12 BLOODTYPE é B e PERSON 10 BLOODTYPE é O (evidência), PERSON 34 BLOODTYPE é B com 70 % e A, AB e O com 10 % cada](../assets/tutorials/prm-ru-pt/dark/10-ru-compiled.png#only-dark)

| Nó | A | AB | B | O |
|---|---|---|---|---|
| PERSON 12 BLOODTYPE (baraja) | 0.00 % | 0.00 % | 100.00 % | 0.00 % |
| PERSON 10 BLOODTYPE (bacteria cabeluda) | 0.00 % | 0.00 % | 0.00 % | 100.00 % |
| PERSON 34 BLOODTYPE (XX) | 10.00 % | 10.00 % | 70.00 % | 10.00 % |

Com o tipo da mãe conhecido, o de XX é a coluna da tabela para uma mãe do tipo B. O O do irmão não muda nada:
ele só informa sobre a mãe, que já é conhecida. Antes do PRM - RU 0.3.1 esse clique falhava com um erro, porque
`baraja` não tem mãe na tabela ([#2384](https://github.com/UnBBayes/unbbayes/issues/2384)).

Com o PRM - RU instalado, **Arquivo > Abrir...** (*File > Open...*) vai direto para a escolha do arquivo, seja
qual for o arquivo. Antes do PRM - RU 0.3.0, ele mostrava primeiro o diálogo **New data source**
([#2034](https://github.com/UnBBayes/unbbayes/issues/2034)).

## Problemas conhecidos

- [#533](https://github.com/UnBBayes/unbbayes/issues/533): o outro exemplo, `BloodType.sql`, abre, mas não
  compila: o plug-in só aceita uma dependência do mesmo atributo. Use `BloodType_AUX.sql`.
- [#535](https://github.com/UnBBayes/unbbayes/issues/535): uma pessoa de pais desconhecidos recebe a primeira
  coluna da tabela (B e AB impossíveis), e uma evidência impossível dá 0 % em tudo, sem mensagem.
- [#536](https://github.com/UnBBayes/unbbayes/issues/536): a rede compilada posiciona os nós ao acaso.

## Próximos passos

- [Experimentar os modelos relacionais probabilísticos com a API](prm-api.md): as mesmas duas perguntas em
  código Java.
- [Sua primeira rede bayesiana](primeira-rede.md): o que fazer com a rede compilada.
- [Tutoriais](../tutorials/index.md) (em inglês): os outros plug-ins.
