# Uma ontologia PR-OWL 2 no editor MEBN

Em [Um primeiro modelo MEBN e uma consulta](mebn.md) a MTheory (o modelo MEBN) e a situação são dois arquivos:
uma ontologia PR-OWL e uma base de conhecimento do PowerLoom. O *PR-OWL 2* junta os dois numa só ontologia
OWL 2: as variáveis aleatórias da MTheory ficam ligadas às classes e propriedades da ontologia, e a situação
são os próprios indivíduos e fatos da ontologia, de modo que um raciocinador OWL responde às perguntas que a
MEBN faz sobre ela. Neste tutorial você abre a ontologia *Vehicle identification* (identificação de veículos)
no editor MEBN, escolhe a base de conhecimento PR-OWL 2 e pergunta que tipo de objeto um sensor viu. Leva uns
quinze minutos.

*In English: [A PR-OWL 2 ontology in the MEBN editor](../tutorials/prowl2.md).
Sem o editor, em código Java ou com um comando:
[Uma ontologia PR-OWL 2 com a API](prowl2-api.md).*

Antes de começar, faça [Um primeiro modelo MEBN e uma consulta](mebn.md): esta página usa o mesmo editor, o
mesmo diálogo Query e o mesmo tipo de SSBN. Os nomes de menus e botões abaixo são os da interface em
português; entre parênteses, os da interface em inglês. Os nomes do modelo (nós, estados, entidades) ficam em
inglês, como no arquivo.

<!-- tutorial-test: unbbayes.docs.Prowl2PageTest -->
<!-- Prowl2PageTest (text-mode module) runs the same query with the text-mode plug-in's knowledge base and checks
     the table of results of this page, of docs/tutorials/prowl2.md and of prowl2-api.md (#421, #443).
     Prowl2ProtegePageTest (Protégé module) runs it with the Protégé knowledge base and checks the Protégé table.
     The screenshots come from tools/docs-screenshots/Prowl2Tutorial.java, Prowl2ProtegeTutorial.java and
     Prowl2RlTutorial.java, which drive the editor. -->

!!! success "Verificado por um teste"
    A cada build,
    [`Prowl2PageTest`](../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/java/unbbayes/docs/Prowl2PageTest.java)
    roda a consulta de novo, com a base de conhecimento que esta página escolhe, e confere a tabela de
    resultados;
    [`Prowl2ProtegePageTest`](../../modules/unbbayes.gui.mebn.ontology.protege/src/test/java/unbbayes/docs/Prowl2ProtegePageTest.java)
    faz o mesmo com a base de conhecimento do Protégé: os números que você vê são os que o UnBBayes calcula.

## Instale os plug-ins

Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe dois plug-ins e
descompacte-os na pasta `plugins/` da sua pasta do UnBBayes:

- o plug-in MEBN, `unbbayes.prs.mebn-<versão>-dist.zip`;
- o plug-in PR-OWL 2 em modo texto, `unbbayes.prs.mebn.ontology.prowl2.textmode-<versão>-dist.zip`. Apesar do
  nome, ele também traz o PR-OWL 2 para o editor: um leitor de arquivos, uma base de conhecimento apoiada num
  raciocinador OWL (HermiT) e duas abas.

Abra o UnBBayes de novo.

## A ontologia

A pasta do plug-in em modo texto tem o exemplo `resources/VehicleIdentification/`
(`plugins/unbbayes.prs.mebn.ontology.prowl2.textmode-<versão>/resources/VehicleIdentification/` na sua pasta
do UnBBayes). É um pequeno problema de vigilância. Um relatório de sensor diz que tipo de objeto viu e a que
velocidade ele se movia; o terreno e o tempo da região mudam o quanto se pode confiar no relatório.

- `VehicleIdentification.owl`: a ontologia. A MTheory, *VehiclesIdentification_MTheory*, tem 6 MFrags e 12
  variáveis aleatórias, como **ObjectType(obj)** (veículo de esteiras, veículo de rodas ou não veículo),
  **ImageTypeReport(rpt)**, **MTI(rpt, t)** (a velocidade que um indicador de alvo móvel informa) e
  **TerrainType(rgn)**. A situação tem dois objetos, duas regiões e quatro relatórios; entre eles, o relatório **Rpt1** é
  sobre o objeto **Obj1** na região **Rgn1**, a imagem diz *Tracked* (de esteiras), a velocidade em T1 é *Slow*
  (lenta) e o terreno é *VeryRough* (muito acidentado).
- `VehicleIdentification.ubf`: o desenho da MTheory no editor. Abra este.
- `catalog-v001.xml`: faz a importação da ontologia superior do PR-OWL 2 apontar para a cópia local
  `../pr-owl2.owl`, para que nada seja baixado.

Mantenha os três arquivos juntos.

## 1. Abra a ontologia

Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `VehicleIdentification.ubf`. O arquivo diz na primeira
linha que é um arquivo PR-OWL 2 (`Version=2.0`), então o UnBBayes o abre com o leitor do plug-in,
**UnBBayes File with PR-OWL 2 and structural reasoner**, sem perguntar. O leitor do próprio plug-in MEBN,
*UnBBayes File*, é o do PR-OWL 1 de [Um primeiro modelo MEBN e uma consulta](mebn.md); ele só abre arquivos PR-OWL 1.
Com um plug-in MEBN anterior ao 1.23.1, o UnBBayes pergunta qual leitor usar: escolha
**UnBBayes File with PR-OWL 2 and structural reasoner** e clique em **OK**.

## 2. Veja a MTheory

O editor MEBN abre com duas abas a mais que no tutorial de MEBN: **Property2Node**, que liga variáveis
aleatórias às propriedades da ontologia, e **Imports**, as ontologias que esta importa. Na árvore da MTheory,
clique duas vezes em **Object_MFrag**.

![O editor MEBN com as abas MTheory, Property2Node e Imports; Object_MFrag aberto: os nós de contexto isA(obj, Object), isA(rgn, Region) e rgn = Location(obj), o nó de entrada TerrainType(rgn) e o nó residente ObjectType(obj); a barra de ferramentas diz KB: Default](../assets/tutorials/prowl2-pt/light/02-mtheory.png#only-light)
![O editor MEBN com as abas MTheory, Property2Node e Imports; Object_MFrag aberto: os nós de contexto isA(obj, Object), isA(rgn, Region) e rgn = Location(obj), o nó de entrada TerrainType(rgn) e o nó residente ObjectType(obj); a barra de ferramentas diz KB: Default](../assets/tutorials/prowl2-pt/dark/02-mtheory.png#only-dark)

**ObjectType(obj)** é definida aqui. Os nós de contexto dizem o que são *obj* e *rgn*: um *Object*, uma
*Region* e a região onde o objeto está (**rgn = Location(obj)**). Com o PR-OWL 2, o raciocinador OWL responde a
essas perguntas a partir das classes e propriedades da ontologia; não há arquivo do PowerLoom para carregar.

Ao lado de **MTheory**, o plug-in PR-OWL 2 acrescenta as abas **Property2Node** e **Imports**, cada uma com seu ícone. Desde o PR-OWL 2 text mode 1.1.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

## 3. Escolha a base de conhecimento PR-OWL 2

A barra de ferramentas diz **KB: Default**: a base de conhecimento do PowerLoom do tutorial de MEBN, que não
sabe nada dos indivíduos desta ontologia. Clique no botão de engrenagem da barra de ferramentas,
**Abrir Opções para MEBN** (*Open MEBN Options*). Na aba **Base de Conhecimento** (*Knowledge Base*),
selecione **PR-OWL 2 adaptive reasoner** e clique em **Confirmar** (*Confirm*).

![Opções para MEBN, aba Base de Conhecimento: Padrão e PR-OWL 2 adaptive reasoner, este selecionado; abaixo, os parâmetros do raciocinador; botões Confirmar e Cancelar](../assets/tutorials/prowl2-pt/light/03-knowledge-base.png#only-light)
![Opções para MEBN, aba Base de Conhecimento: Padrão e PR-OWL 2 adaptive reasoner, este selecionado; abaixo, os parâmetros do raciocinador; botões Confirmar e Cancelar](../assets/tutorials/prowl2-pt/dark/03-knowledge-base.png#only-dark)

A barra de ferramentas agora diz **KB: PR-OWL 2 adaptive reasoner**. Deixe os parâmetros do raciocinador como
estão: as evidências vêm da mesma ontologia.

## 4. Pergunte que tipo de objeto é Obj1

Clique no primeiro botão da barra de ferramentas, **Executar Query** (*Execute Query*). Selecione
**ObjectType(obj)** e clique na seta verde. Escolha **Obj1 (Object)** para o objeto (argumento 0); ele é o
primeiro da lista. Clique no último botão, **Executar Query**.

![O diálogo Query: "Selecione os valores dos argumentos:", Object_label Obj1 (Object); botões Voltar, Fechar e Executar Query; a barra de ferramentas diz KB: PR-OWL 2 adaptive reasoner](../assets/tutorials/prowl2-pt/light/04-query.png#only-light)
![O diálogo Query: "Selecione os valores dos argumentos:", Object_label Obj1 (Object); botões Voltar, Fechar e Executar Query; a barra de ferramentas diz KB: PR-OWL 2 adaptive reasoner](../assets/tutorials/prowl2-pt/dark/04-query.png#only-dark)

O UnBBayes pergunta ao raciocinador OWL quais indivíduos e fatos a consulta precisa, monta a SSBN (a rede
bayesiana específica da situação), insere os fatos como evidências (um visto verde) e a compila.

![A SSBN compilada: 7 nós; TerrainType__Rgn1 VeryRough, ImageTypeReport__Rpt1 Tracked e MTI__Rpt1_T1 Slow com um visto verde a 100%; ObjectType__Obj1 Tracked 96,84%](../assets/tutorials/prowl2-pt/light/05-ssbn.png#only-light)
![A SSBN compilada: 7 nós; TerrainType__Rgn1 VeryRough, ImageTypeReport__Rpt1 Tracked e MTI__Rpt1_T1 Slow com um visto verde a 100%; ObjectType__Obj1 Tracked 96,84%](../assets/tutorials/prowl2-pt/dark/05-ssbn.png#only-dark)

Obj1 é um veículo de esteiras, com 96,84 %:

| Nó | Estado mais provável | Probabilidade |
|---|---|---|
| ObjectType__Obj1 | Tracked | **96,84 %** |
| ImageTypeReport__Rpt1 | Tracked | 100,00 % |
| MTI__Rpt1_T1 | Slow | 100,00 % |
| TerrainType__Rgn1 | VeryRough | 100,00 % |
| Speed__Obj1_T1 | Slow | 72,08 % |
| Speed__Obj1_T0 | Medium | 50,38 % |
| Weather__Rgn1 | Clear | 79,25 % |

Os três nós a 100 % são as evidências, lidas da ontologia. O relatório de uma imagem de veículo de esteiras,
de um objeto que se move devagar num terreno muito acidentado, é o que torna *Tracked* provável. São os
números da [página do modo texto](prowl2-api.md): o editor e a API usam a mesma base de
conhecimento.

## O editor Protégé

O plug-in **PR-OWL 2 Protégé** (`unbbayes.gui.mebn.ontology.protege-<versão>-dist.zip`) embute o editor de
ontologias Protégé 4.1 no editor MEBN, para você editar as classes e os indivíduos da ontologia ao lado da
MTheory. Ele traz o próprio leitor e a própria base de conhecimento, com uma escolha de raciocinadores OWL.
Descompacte-o em `plugins/`, ao lado do plug-in MEBN, e abra o UnBBayes de novo. A pasta dele,
`plugins/unbbayes.gui.mebn.ontology.protege-<versão>/`, tem o mesmo exemplo em `examples/VehicleIdentification/`.

Abra `VehicleIdentification.ubf` dessa pasta. Com este plug-in e o do passo 1 instalados, dois leitores abrem
arquivos PR-OWL 2, então o UnBBayes pergunta qual usar: escolha **Arquivo UnBBayes com PR-OWL 2.0** e clique em **OK**.

![A pergunta "Conflito de extensão de E/S", com Arquivo UnBBayes com PR-OWL 2.0 escolhido](../assets/tutorials/prowl2-protege-pt/light/01-reader.png#only-light)
![A pergunta "Conflito de extensão de E/S", com Arquivo UnBBayes com PR-OWL 2.0 escolhido](../assets/tutorials/prowl2-protege-pt/dark/01-reader.png#only-dark)

A janela MEBN tem mais uma aba, **OWL2Entities**: as vistas do Protégé das classes, propriedades e indivíduos
da ontologia. Em **Opções para MEBN > Base de Conhecimento** (*MEBN Options > Knowledge Base*), selecione
**Protégé reasoners (for PR-OWL 2)**. Os parâmetros dela mostram o raciocinador atual, HermiT; mantenha-o e
clique em **Confirmar** (*Confirm*).

![Opções para MEBN, aba Base de Conhecimento: Protégé reasoners (for PR-OWL 2) selecionado; abaixo, o raciocinador atual HermiT e os raciocinadores à escolha, HermiT 1.3.1 e None](../assets/tutorials/prowl2-protege-pt/light/02-knowledge-base.png#only-light)
![Opções para MEBN, aba Base de Conhecimento: Protégé reasoners (for PR-OWL 2) selecionado; abaixo, o raciocinador atual HermiT e os raciocinadores à escolha, HermiT 1.3.1 e None](../assets/tutorials/prowl2-protege-pt/dark/02-knowledge-base.png#only-dark)

Faça a mesma consulta, **ObjectType(Obj1)**. A SSBN é a mesma do plug-in em modo texto: os mesmos 7 nós, as
mesmas evidências e as mesmas probabilidades.

![A SSBN compilada: os mesmos 7 nós; ObjectType__Obj1 Tracked 96,84%; a janela tem as abas MTheory, OWL2Entities, Imports e Property2Node](../assets/tutorials/prowl2-protege-pt/light/03-ssbn.png#only-light)
![A SSBN compilada: os mesmos 7 nós; ObjectType__Obj1 Tracked 96,84%; a janela tem as abas MTheory, OWL2Entities, Imports e Property2Node](../assets/tutorials/prowl2-protege-pt/dark/03-ssbn.png#only-dark)

| Base de conhecimento | Nós da SSBN | P(ObjectType__Obj1 = Tracked) |
|---|---|---|
| Protégé reasoners (for PR-OWL 2) | 7 | 96,84 % |

## PR-OWL 2 RL

O plug-in **PR-OWL 2 RL** (`unbbayes.gui.mebn.prowl2rl-<versão>-dist.zip`) é para ontologias no perfil OWL 2
RL, uma parte do OWL 2 sobre a qual motores de regras raciocinam em grande escala. Ele guarda a situação num
repositório de triplas RDF, o GraphDB, e pergunta a ele os indivíduos e os fatos com consultas SPARQL. Instale-o
ao lado dos plug-ins MEBN e Protégé: ele se apoia nos dois. Esta seção leva uns vinte minutos, a maior parte
para instalar o GraphDB.

<!-- Prowl2RlPageTest (em modules/unbbayes.prs.mebn.softprwol) roda a consulta sobre os mesmos três arquivos
     num repositório em memória e confere as duas tabelas desta seção, aqui e em docs/tutorials/prowl2.md (#606). -->

### Inicie o GraphDB

O GraphDB Free roda num contêiner. No Mac, o [Colima](https://github.com/abiosoft/colima) roda contêineres
sem o Docker Desktop; no Linux, use o próprio Docker. Com o [Homebrew](https://brew.sh/):

```sh
brew install colima docker
colima start --cpu 2 --memory 4
docker run -d --name graphdb -p 127.0.0.1:7200:7200 ontotext/graphdb:10.8.5
```

Quando ele terminar de iniciar, o Workbench do GraphDB responde em <http://localhost:7200/>. A edição gratuita
não pede chave de licença nem cadastro. Ao terminar, `docker stop graphdb` e `colima stop` o param, e
`colima start` e `docker start graphdb` o iniciam de novo, com os mesmos dados.

### Carregue os dados do exemplo

O exemplo é um modelo para detectar fraudes em licitações públicas. Ele precisa de um repositório com o
conjunto de regras OWL 2 RL e de três arquivos: as definições do PR-OWL 2 RL, a ontologia do exemplo e uma
pequena situação, `FraudInPublicProcurement-data.ttl`. Essa situação foi escrita para este tutorial: o conjunto
de dados com que o exemplo foi feito não está no repositório. Nela, enterprise1 e enterprise2 participam de
procurement1; person1 é responsável por enterprise1 e por enterprise3, que está suspensa; person2 é responsável
por enterprise2; member1 é da comissão da licitação.

Da pasta do plug-in, `plugins/unbbayes.gui.mebn.prowl2rl-<versão>/`, crie o repositório `procurement` e
carregue os arquivos:

```sh
curl -X POST -F config=@examples/FraudInPublicProcurement-graphdb.ttl http://localhost:7200/rest/repositories
curl -X POST -H 'Content-Type: application/rdf+xml' --data-binary @pr-owl/pr-owl2rl.owl \
     http://localhost:7200/repositories/procurement/statements
curl -X POST -H 'Content-Type: application/rdf+xml' --data-binary @examples/FraudInPublicProcurement.owl \
     http://localhost:7200/repositories/procurement/statements
curl -X POST -H 'Content-Type: text/turtle' --data-binary @examples/FraudInPublicProcurement-data.ttl \
     http://localhost:7200/repositories/procurement/statements
```

Depois, `curl http://localhost:7200/repositories/procurement/size` mostra o número de triplas, 2713 com as
inferências do conjunto de regras.

### Abra o modelo

Abra `plugins/unbbayes.gui.mebn.prowl2rl-<versão>/examples/FraudInPublicProcurement.ubf`. O arquivo diz que é um
arquivo PR-OWL 2 RL (`Version=2.5`), então o UnBBayes o abre com **UnBBayes File with PR-OWL 2 RL** sem perguntar.
Com um plug-in MEBN anterior ao 1.23.1 ou um plug-in PR-OWL 2 anterior ao 1.2.15, o UnBBayes pergunta qual leitor
usar: escolha **UnBBayes File with PR-OWL 2 RL** e clique em **OK**.

A MTheory *FraudPreventionAndDetectionInPublicProcurements_MTheory* abre. Em **SuspiciousProcurement_MFrag**,
se uma licitação é suspeita, **isSuspiciousProcurement(procurement)**, depende de a concorrência ter sido
comprometida, de um responsável por uma empresa participante ser dono de uma empresa suspensa e de a comissão
ser suspeita.

![O editor MEBN com SuspiciousProcurement_MFrag aberto: nós de contexto isA(procurement, Procurement), isA(person, Person), isA(enterprise, Enterprise), isParticipantIn e isResponsibleFor; nós de entrada isCompetitionCompromised, ownsSuspendedEnterprise e hasSuspiciousCommittee; o nó residente isSuspiciousProcurement(procurement)](../assets/tutorials/prowl2-rl-pt/light/02-mtheory.png#only-light)
![O editor MEBN com SuspiciousProcurement_MFrag aberto: nós de contexto isA(procurement, Procurement), isA(person, Person), isA(enterprise, Enterprise), isParticipantIn e isResponsibleFor; nós de entrada isCompetitionCompromised, ownsSuspendedEnterprise e hasSuspiciousCommittee; o nó residente isSuspiciousProcurement(procurement)](../assets/tutorials/prowl2-rl-pt/dark/02-mtheory.png#only-dark)

### Conecte

Clique no botão de engrenagem da barra de ferramentas, **Abrir Opções para MEBN** (*Open MEBN Options*). Na aba
**Base de Conhecimento** (*Knowledge Base*), selecione **Triplestore Reasoner**. Logo abaixo,
informe a URL do banco de dados (*Database URL*), `http://localhost:7200/`, e o nome do repositório (*Repository
name*), `procurement`, e clique em **Conectar** (*Connect*). Uma mensagem diz "Conexão feita com sucesso.", e o
estado ao lado do botão também mostra a conexão. Clique em **Confirmar** (*Confirm*).

![Opções para MEBN, aba Base de Conhecimento: Triplestore Reasoner selecionado; abaixo, Connection Configuration com Database URL http://localhost:7200/, Repository Name procurement, um botão Connect e um estado ON em verde](../assets/tutorials/prowl2-rl-pt/light/03-knowledge-base.png#only-light)
![Opções para MEBN, aba Base de Conhecimento: Triplestore Reasoner selecionado; abaixo, Connection Configuration com Database URL http://localhost:7200/, Repository Name procurement, um botão Connect e um estado ON em verde](../assets/tutorials/prowl2-rl-pt/dark/03-knowledge-base.png#only-dark)

A barra de ferramentas agora mostra **KB: Triplestore Reasoner**, ON, e o endereço do repositório. Se você
rodar uma consulta antes de conectar, uma mensagem diz como conectar.

### Pergunte se procurement1 é suspeita

Clique no primeiro botão da barra de ferramentas, **Executar Query** (*Execute Query*). Selecione
**isSuspiciousProcurement(procurement)** e clique na seta verde. Escolha **procurement1 (Procurement)**
(argumento 0): a lista mostra as licitações que o repositório conhece. Clique no último botão,
**Executar Query**.

![O diálogo Query de isSuspiciousProcurement: argumento 0, Procurement_label, com procurement1 (Procurement)](../assets/tutorials/prowl2-rl-pt/light/04-query.png#only-light)
![O diálogo Query de isSuspiciousProcurement: argumento 0, Procurement_label, com procurement1 (Procurement)](../assets/tutorials/prowl2-rl-pt/dark/04-query.png#only-dark)

A base de conhecimento encontra as duas participantes, os responsáveis por elas e o membro da comissão, e uma
evidência: enterprise3 está suspensa.

| Consulta | Nós da SSBN | P(isSuspiciousProcurement__procurement1 = true) |
|---|---|---|
| isSuspiciousProcurement(procurement1) | 26 | **70,12 %** |

![A SSBN de isSuspiciousProcurement(procurement1): isSuspended__enterprise3 é uma evidência (true, 100 %), ownsSuspendedEnterprise de person1 é true com 100 % e isSuspiciousProcurement__procurement1 é true com 70,12 %](../assets/tutorials/prowl2-rl-pt/light/05-ssbn.png#only-light)
![A SSBN de isSuspiciousProcurement(procurement1): isSuspended__enterprise3 é uma evidência (true, 100 %), ownsSuspendedEnterprise de person1 é true com 100 % e isSuspiciousProcurement__procurement1 é true com 70,12 %](../assets/tutorials/prowl2-rl-pt/dark/05-ssbn.png#only-dark)

A empresa suspensa decide a resposta: person1, responsável por uma participante, é dono dela. Os outros motivos
de suspeita continuam improváveis, porque os dados não dizem nada sobre eles:

| Nó | P(true) |
|---|---|
| ownsSuspendedEnterprise__person1 | 100,00 % |
| isCompetitionCompromised__procurement1 | 0,28 % |
| hasSuspiciousCommittee__procurement1 | 0,87 % |
| hasRelatedParticipants__procurement1 | 0,22 % |
| hasMemberRelatedToParticipant__procurement1 | 0,22 % |

## Um segundo exemplo: sinais de alerta em compras públicas

O repositório também tem um exemplo PR-OWL 2 maior, `examples/mebn/ProcurementRedFlags/` (#1983): sinais de alerta
em compras públicas (cartel de licitantes, comprador que direciona adjudicações, empresas relacionadas, propostas
de cobertura) como uma MTheory de 20 MFrags, com variáveis ocultas e tabelas noisy-or. Está no repositório, não no
ZIP do plug-in. **Toda probabilidade nele é ilustrativa: não é um modelo de nenhuma organização real.** Copie a
pasta (`ProcurementRedFlags.ubf`, `ProcurementRedFlags.owl` e `ProcurementRedFlags-Scene.plm`, juntos) para o seu
computador.

Abra-o como no [passo 1](#1-abra-a-ontologia): **Arquivo > Abrir...** e depois `ProcurementRedFlags.ubf`.

O editor MEBN abre com a árvore da MTheory. Clique duas vezes em **Rigging_MF**: o nó residente **Collusion(l)** é
um noisy-or de três causas, um cartel ativo no mercado do lote, um comprador que direciona adjudicações e duas
licitantes relacionadas; são os nós de entrada da MFrag. A descrição do modelo (selecione a MTheory) lista as
variáveis ocultas e a origem dos números.

![O editor MEBN com Rigging_MF selecionada na árvore da MTheory e a MFrag aberta; os nós ficam no canto superior esquerdo da área de desenho](../assets/tutorials/prowl2-procurement-pt/light/02-collusion.png#only-light)
![O editor MEBN com Rigging_MF selecionada na árvore da MTheory e a MFrag aberta; os nós ficam no canto superior esquerdo da área de desenho](../assets/tutorials/prowl2-procurement-pt/dark/02-collusion.png#only-dark)

O arquivo não guarda posições dos nós, então os nós de cada MFrag começam num canto: arraste-os.

O modelo não tem indivíduos próprios: nenhum mercado, lote ou organização. Uma pequena cena inventada vem em outro
arquivo. Deixe **KB: Default** na barra de ferramentas, clique no primeiro botão à direita, **Carregar Base de
Conhecimento** (*Load Knowledge Base*), abra `ProcurementRedFlags-Scene.plm` e clique em **OK** quando o UnBBayes
avisar que carregou. A cena tem um lote L1, que o comprador B1 licita no mercado M1 no terceiro período, Q3; as duas
licitantes, O1 e O2; e uma pessoa, H1, que pode controlar as duas.

Há conluio no lote? Clique em **Executar Query**, o primeiro botão da barra de ferramentas, selecione
**Collusion(l)**, clique na seta verde, escolha **L1** e clique no último botão, **Executar Query**.

![O diálogo Query: "Selecione os valores dos argumentos:", com L1 (Lot) escolhido para Lot_label, sobre o editor MEBN](../assets/tutorials/prowl2-procurement-pt/light/03-query.png#only-light)
![O diálogo Query: "Selecione os valores dos argumentos:", com L1 (Lot) escolhido para Lot_label, sobre o editor MEBN](../assets/tutorials/prowl2-procurement-pt/dark/03-query.png#only-dark)

O UnBBayes monta uma rede a partir da cena: o cartel ao longo dos três períodos, o comprador e quem controla as duas
empresas. O último nó, **Collusion__L1**, é a resposta.

![A rede da consulta: CartelActive de M1 nos períodos Q1, Q2 e Q3, Controls e Related das duas empresas e, na lista à esquerda, Collusion__L1 com true em 17,02%](../assets/tutorials/prowl2-procurement-pt/light/04-ssbn.png#only-light)
![A rede da consulta: CartelActive de M1 nos períodos Q1, Q2 e Q3, Controls e Related das duas empresas e, na lista à esquerda, Collusion__L1 com true em 17,02%](../assets/tutorials/prowl2-procurement-pt/dark/04-ssbn.png#only-dark)

| Nó | P(true) |
|---|---|
| CartelActive__m1_q3 | 15,92 % |
| Collusion__L1 | 17,02 % |

Nada suspeito foi observado ainda, então 17 % é o que o modelo espera antes de qualquer sinal de alerta: o noisy-or
do cartel, do comprador que direciona e das licitantes relacionadas. Um teste,
[`ProcurementRedFlagsTest`](../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/java/unbbayes/prs/mebn/prowl2/procurement/ProcurementRedFlagsTest.java),
carrega o mesmo arquivo de cena, confere os dois números e os compara com um cálculo à mão.

## Problemas conhecidos

- **Algumas condições ainda não podem ser salvas num formato PR-OWL 2:** ∀, ∃, uma comparação com verdadeiro, falso ou absurdo e,
  menos no modo texto, uma comparação com uma entidade. O salvamento para, uma mensagem mostra a condição, e os arquivos antigos ficam
  como estavam. Salve como `.ubf` do próprio UnBBayes, que as guarda a partir do MEBN 1.24.0
  ([#3564](https://github.com/UnBBayes/unbbayes/issues/3564)).
- **Uma pergunta pode parar numa condição.** A base de conhecimento do PR-OWL 2 verifica um nó de sim ou não, uma comparação com `=`
  entre uma variável, um estado ou uma entidade e outra variável ou outro nó, e ¬ antes disso. O Triplestore Reasoner também verifica
  ∧ e ∨ entre eles. Com qualquer outra condição, como uma com →, ∀ ou ∃, a pergunta para, e uma mensagem mostra a condição e a MFrag
  dela ([#3583](https://github.com/UnBBayes/unbbayes/issues/3583)). Em vez de *A* ∧ *B*, você pode usar dois nós de contexto, *A* e *B*.
- [#602](https://github.com/UnBBayes/unbbayes/issues/602): na interface em português, o leitor, a base de
  conhecimento e as abas do PR-OWL 2 continuam com os nomes em inglês; no tema escuro, os parâmetros do
  raciocinador em Opções para MEBN ficam num painel branco.
- Os botões do MEBN têm ícones e não têm texto; pare o mouse sobre um botão para ver o nome dele.

## Próximos passos

- [Uma ontologia PR-OWL 2 com a API](prowl2-api.md): a mesma consulta em código Java
  ou com um comando.
- [Um primeiro modelo MEBN e uma consulta](mebn.md): MEBN com uma MTheory PR-OWL 1 e uma situação do
  PowerLoom.
- [PR-OWL](https://www.pr-owl.org/): a linguagem e a ontologia superior do PR-OWL 2.
