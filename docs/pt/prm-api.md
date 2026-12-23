# Experimentar os modelos relacionais probabilísticos com a API

Esta é a página [Experimentar os modelos relacionais probabilísticos (PRM)](prm.md) sem o editor: um programa
Java que abre a mesma árvore genealógica, pergunta o tipo sanguíneo de George Washington, depois informa o tipo
sanguíneo de Mary como evidência e pergunta de novo. Use-o para consultar PRMs a partir dos seus próprios
programas. Um segundo programa, no fim, abre o banco de dados do outro plug-in de PRM,
[PRM - RU](#o-outro-plug-in-de-prm-prm---ru).

*In English: [Try PRM with the API](../tutorials/prm-api.md).*

!!! warning "Experimental"
    O plug-in de PRM é experimental: as suas classes e o seu formato de arquivo podem mudar. Veja os
    [problemas conhecidos](prm.md#problemas-conhecidos) da página do editor.

<!-- api-tutorial: plugin=unbbayes.prs.prm main=PrmQuery args=modules/unbbayes.prs.prm/examples/BloodType_AUX.sql -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed PRM ZIP,
     runs it and compares its output with the Output block, on every build (#502, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in de PRM num download novo do UnBBayes, compila o programa desta página com ele, executa o programa e
    confere que ele imprime exatamente a saída mostrada aqui; o mesmo para o programa do PRM - RU, com o ZIP
    dele. Veja os outros em [Tutorials](../tutorials/index.md) (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in de PRM, `unbbayes.prs.prm-<version>-dist.zip` da mesma release, descompactado na pasta `plugins/`
  ([Instale o plug-in de PRM](prm.md#instale-o-plug-in-de-prm)). O seu jar,
  `plugins/unbbayes.prs.prm-<version>/unbbayes.prs.prm-<version>.jar`, tem as classes de PRM, e a sua pasta
  `examples/` tem o modelo, `BloodType_AUX.sql` (descrito em [O modelo](prm.md#o-modelo)).

## O programa

Salve-o como `PrmQuery.java` na sua pasta do UnBBayes.

```java title="PrmQuery.java"
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import unbbayes.io.prm.DefaultSQLPRMIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.prm.IAttributeValue;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMClass;
import unbbayes.prs.prm.IPRMObject;
import unbbayes.prs.prm.compiler.PRMToBNCompiler;

/** Opens the blood type PRM and asks for George Washington's blood type, without and with evidence. */
public class PrmQuery {

    public static void main(String[] args) throws Exception {
        File file = new File(args.length > 0 ? args[0] : "BloodType_AUX.sql");

        // 1. Without evidence: compile from George Washington's BloodType cell
        IPRM prm = (IPRM) new DefaultSQLPRMIO().load(file);
        print("No evidence", compile(prm));

        // 2. Mary's blood type is O: give her cell a value, then compile again
        prm = (IPRM) new DefaultSQLPRMIO().load(file);
        bloodType(prm, "Mary").setValue("O");
        print("Given Mary's blood type is O", compile(prm));
    }

    /** Builds the Bayesian network of every cell related to George Washington's BloodType, compiled. */
    private static ProbabilisticNetwork compile(IPRM prm) {
        return (ProbabilisticNetwork) PRMToBNCompiler.newInstance().compile(null, prm,
                Collections.singleton(bloodType(prm, "George Washington")));
    }

    /** The BloodType cell of the Person whose id is given. */
    private static IAttributeValue bloodType(IPRM prm, String id) {
        IPRMClass person = prm.findPRMClassByName("Person");
        for (IPRMObject row : person.getPRMObjects()) {
            if (id.equals(row.getAttributeValueMap().get(person.findAttributeDescriptorByName("id")).getValue())) {
                return row.getAttributeValueMap().get(person.findAttributeDescriptorByName("BloodType"));
            }
        }
        throw new IllegalArgumentException("No Person " + id);
    }

    private static void print(String title, ProbabilisticNetwork net) {
        System.out.println(title + ": " + net.getNodeCount() + " nodes");
        System.out.println(String.format("  %-36s %7s %7s %7s %7s", "Node", "A", "B", "AB", "O"));
        // the compiler adds the nodes in no fixed order: sort them by name
        List<Node> nodes = new ArrayList<Node>(net.getNodes());
        nodes.sort(Comparator.comparing(Node::getName));
        for (Node node : nodes) {
            TreeVariable variable = (TreeVariable) node;
            StringBuilder line = new StringBuilder(String.format("  %-36s", node.getName()));
            for (int s = 0; s < variable.getStatesSize(); s++) {
                line.append(String.format(Locale.ROOT, " %6.2f%%", 100 * variable.getMarginalAt(s)));
            }
            System.out.println(line);
        }
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão do plug-in (o nome da pasta dele em `plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.prs.prm-<version>/*" PrmQuery.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.prs.prm-<version>/*" PrmQuery \
    plugins/unbbayes.prs.prm-<version>/examples/BloodType_AUX.sql
```

No Windows, separe o class path com `;` em vez de `:`. O programa imprime primeiro algumas linhas `log4j:WARN`
na saída de erro; elas são inofensivas.

```text title="Output"
No evidence: 4 nodes
  Node                                       A       B      AB       O
  AuxPerson_Mary_BloodType              75.00%   0.00%   0.00%  25.00%
  Person_Augustine_BloodType            75.00%   0.00%   0.00%  25.00%
  Person_George Washington_BloodType    60.94%   0.00%   0.00%  39.06%
  Person_Mary_BloodType                 75.00%   0.00%   0.00%  25.00%
Given Mary's blood type is O: 4 nodes
  Node                                       A       B      AB       O
  AuxPerson_Mary_BloodType               0.00%   0.00%   0.00% 100.00%
  Person_Augustine_BloodType            75.00%   0.00%   0.00%  25.00%
  Person_George Washington_BloodType    37.50%   0.00%   0.00%  62.50%
  Person_Mary_BloodType                  0.00%   0.00%   0.00% 100.00%
```

São os números dos passos 2 e 3 do [tutorial com o editor](prm.md).

## Como funciona

1. **Abrir o modelo.** `DefaultSQLPRMIO` lê o dialeto SQL do plug-in num `IPRM`: um `IPRMClass` por tabela, um
   `IPRMObject` por linha e, em cada linha, um `IAttributeValue` (uma célula) por coluna. As dependências vêm
   dos comentários sobre as colunas.
2. **Encontrar uma célula.** `findPRMClassByName` e `findAttributeDescriptorByName` encontram a tabela e a
   coluna; `getAttributeValueMap()` dá as células de uma linha. Uma célula cujo `getValue()` é null é uma
   variável aleatória.
3. **Compilar.** `PRMToBNCompiler.compile(null, prm, query)` monta um `ProbabilisticNetwork` a partir das
   células relacionadas à célula da consulta, um nó por célula com o nome `<table>_<id>_<column>`, compila a
   rede com o algoritmo da árvore de junção e propaga a evidência. O primeiro argumento, um controlador de banco
   de dados, não é usado por este compilador. A consulta deve ser exatamente uma célula.
4. **Informar a evidência.** `setValue("O")` numa célula a torna uma evidência, como digitar O na aba
   **Esqueleto** (*Skeleton*). O programa carrega o arquivo de novo para que a primeira consulta continue sem
   evidência.
5. **Ler o resultado.** Cada nó é um `TreeVariable`: `getMarginalAt(state)` é a probabilidade de um estado. O
   compilador acrescenta os nós sem uma ordem fixa, então o programa os ordena pelo nome.

## O outro plug-in de PRM: PRM - RU

Esta é a seção [O outro plug-in de PRM: PRM - RU](prm.md#o-outro-plug-in-de-prm-prm---ru) sem a janela: um
programa que abre o banco de dados de exemplo do plug-in, `BloodType.db`, e imprime o que a janela do PRM - RU
desenha, a tabela `PERSON` com as suas colunas e as suas duas chaves estrangeiras, e as linhas. Como a página do
editor, ele para no esquema.

<!-- api-tutorial: plugin=unbbayes.prs.prm2 main=PrmRuSchema args=modules/unbbayes.prs.prm.ru/examples/bloodType/BloodType.db -->
<!-- run-api-tutorials.sh runs this program on the installed PRM - RU ZIP (#691). -->

Você precisa do plug-in PRM - RU, `unbbayes.prs.prm2-<version>-dist.zip`, descompactado em `plugins/`. A pasta
dele tem as classes em `unbbayes.prs.prm2-<version>.jar`, as bibliotecas de que elas precisam (Derby,
DdlUtils...) em `lib/` e o banco de dados de exemplo, uma pasta do [Derby](https://db.apache.org/derby/), em
`examples/bloodType/BloodType.db/`. Salve o programa como `PrmRuSchema.java`.

```java title="PrmRuSchema.java"
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.stream.Stream;

import org.apache.commons.beanutils.DynaBean;
import org.apache.ddlutils.model.Column;
import org.apache.ddlutils.model.ForeignKey;
import org.apache.ddlutils.model.Reference;
import org.apache.ddlutils.model.Table;

import unbbayes.prm.controller.dao.IDBController;
import unbbayes.prm.controller.dao.imp.DBControllerImp;

/** Opens the BloodType Derby database with the PRM - RU plug-in and prints its schema and its rows. */
public class PrmRuSchema {

    public static void main(String[] args) throws Exception {
        // 1. Derby writes into the database it opens: work on a copy, in a temporary folder
        Path copy = Files.createTempDirectory("prm-ru").resolve("BloodType.db");
        copyFolder(new File(args[0]).toPath(), copy);
        System.setProperty("derby.stream.error.file", copy.getParent().resolve("derby.log").toString());

        // 2. Connect, as the New data source dialog does with its JDBC URL
        IDBController db = new DBControllerImp();
        db.init("jdbc:derby:" + copy);
        try {
            // 3. The schema the window draws: tables, columns and foreign keys
            for (Table table : db.getRelSchema().getTables()) {
                System.out.println("Table " + table.getName() + ":");
                for (Column column : table.getColumns()) {
                    System.out.println("  " + column.getName() + " " + column.getType()
                            + (column.isPrimaryKey() ? " (primary key)" : ""));
                }
                for (ForeignKey key : table.getForeignKeys()) {
                    for (Reference reference : key.getReferences()) {
                        System.out.println("  " + reference.getLocalColumnName() + " -> "
                                + key.getForeignTableName() + "." + reference.getForeignColumnName());
                    }
                }
                // 4. The rows
                System.out.println("  Rows:");
                for (Iterator<DynaBean> rows = db.getTableValues(table); rows.hasNext();) {
                    DynaBean row = rows.next();
                    StringBuilder line = new StringBuilder("   ");
                    for (Column column : table.getColumns()) {
                        line.append(' ').append(column.getName()).append('=').append(row.get(column.getName()));
                    }
                    System.out.println(line);
                }
            }
        } finally {
            db.end();
        }
    }

    private static void copyFolder(Path from, Path to) throws IOException {
        try (Stream<Path> paths = Files.walk(from)) {
            for (Path path : (Iterable<Path>) paths::iterator) {
                Files.copy(path, to.resolve(from.relativize(path).toString()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
```

Compile e execute na sua pasta do UnBBayes:

```sh
P=plugins/unbbayes.prs.prm2-<version>
javac -cp "unbbayes.jar:lib/*:$P/*:$P/lib/*" PrmRuSchema.java
java -cp ".:unbbayes.jar:lib/*:$P/*:$P/lib/*" PrmRuSchema $P/examples/bloodType/BloodType.db
```

```text title="Output"
Table PERSON:
  ID INTEGER (primary key)
  FATHER INTEGER
  MOTHER INTEGER
  NAME VARCHAR
  BLOODTYPE VARCHAR
  MOTHER -> PERSON.ID
  FATHER -> PERSON.ID
  Rows:
    ID=1 FATHER=null MOTHER=null NAME=Pedro BLOODTYPE=null
    ID=2 FATHER=null MOTHER=null NAME=Vilma BLOODTYPE=null
    ID=3 FATHER=1 MOTHER=2 NAME=Pebles BLOODTYPE=null
    ID=10 FATHER=11 MOTHER=12 NAME=bacteria cabeluda BLOODTYPE=O
    ID=11 FATHER=null MOTHER=null NAME=bicho BLOODTYPE=A
    ID=12 FATHER=null MOTHER=null NAME=baraja BLOODTYPE=B
    ID=13 FATHER=12 MOTHER=14 NAME=uruguaya BLOODTYPE=AB
    ID=14 FATHER=null MOTHER=null NAME=samara BLOODTYPE=O
    ID=34 FATHER=null MOTHER=12 NAME=XX BLOODTYPE=null
```

A tabela é a da última imagem da [página do editor](prm.md#o-outro-plug-in-de-prm-prm---ru).

1. **Uma cópia.** O Derby escreve na pasta do banco de dados que abre (o seu log, os seus arquivos de
   transação), então o programa primeiro copia a pasta para uma pasta temporária e manda para lá também o log do
   Derby, `derby.log`.
2. **Conectar.** `DBControllerImp.init(url)` abre uma URL JDBC, como faz o diálogo **Nova fonte de dados**
   (*New data source*). Ele aceita URLs do Derby e do MySQL: `jdbc:derby:<folder>` abre um banco Derby
   embutido, sem servidor; `jdbc:mysql://<host>:<port>/<database>?user=...`, um banco MySQL. `end()` o fecha.
3. **O esquema.** `getRelSchema()` lê as tabelas do banco num `Database` do Apache DdlUtils: cada `Table` tem
   as suas `Column`s e as suas `ForeignKey`s. A janela desenha uma chave estrangeira como uma seta da coluna
   para a coluna que ela referencia.
4. **As linhas.** `getTableValues(table)` lê as linhas de uma tabela como `DynaBean`s, um valor por nome de
   coluna. Uma célula vazia (`null`) é o que o PRM estimaria.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir
  de Java; o PRM compilado é uma rede comum.
- [Tutoriais](../tutorials/index.md) (em inglês): os outros plug-ins.
