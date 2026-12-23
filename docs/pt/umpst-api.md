# Escrever os requisitos de um modelo com a API

!!! warning "Experimental"
    O UMP-ST é um plug-in experimental: as suas classes podem mudar. Os plug-ins suportados estão em
    [Tutorials](../tutorials/index.md).

Este é o tutorial [Escrever os requisitos de um modelo com o UMP-ST](umpst.md) sem a janela: um programa Java
que escreve o mesmo objetivo, as mesmas hipóteses e as mesmas entidades, salva-os num arquivo `.ump` e abre o
arquivo de novo. Use-o para criar ou conferir projetos UMP-ST a partir dos seus próprios programas, por exemplo
para listar os requisitos de muitos projetos.

*In English: [Write the requirements of a model with the API](../tutorials/umpst-api.md).*

<!-- api-tutorial: plugin=unbbayes.model.umpst main=ModelRequirements args=target/api-tutorials/procurement.ump -->
<!-- tools/plugin-check/run-api-tutorials.sh compiles the program below against the installed UMP-ST ZIP,
     runs it and compares its output with the Output block, on every build (#506, #443). -->

!!! success "Verificado por um teste"
    A cada build, [`run-api-tutorials.sh`](../../tools/plugin-check/run-api-tutorials.sh) instala o ZIP do
    plug-in UMP-ST num download novo do UnBBayes, compila o programa desta página com ele, executa-o e verifica
    que ele imprime exatamente a saída mostrada aqui. Os outros estão em [Tutorials](../tutorials/index.md)
    (em inglês).

## O que você precisa

- Java 21 e um JDK (`javac`).
- O download do UnBBayes da [release no GitHub](https://github.com/UnBBayes/unbbayes/releases), descompactado:
  `unbbayes.jar` e a pasta `lib/`.
- O plug-in UMP-ST, `unbbayes.model.umpst-<version>-dist.zip` (1.1.6 ou posterior) da mesma release,
  descompactado na pasta `plugins/` ([Instale o plug-in UMP-ST](umpst.md#instale-o-plug-in-ump-st)).
  O seu jar, `plugins/unbbayes.model.umpst-<version>/unbbayes.model.umpst-<version>.jar`, tem as classes do
  UMP-ST.

## O programa

Salve-o como `ModelRequirements.java` na sua pasta do UnBBayes.

```java title="ModelRequirements.java"
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;

import unbbayes.io.umpst.FileSave;
import unbbayes.io.umpst.UmpIO;
import unbbayes.model.umpst.entity.EntityModel;
import unbbayes.model.umpst.goal.GoalModel;
import unbbayes.model.umpst.goal.HypothesisModel;
import unbbayes.model.umpst.project.UMPSTProject;

/** Writes the requirements of a procurement-fraud model with UMP-ST, saves them and reads them back. */
public class ModelRequirements {

    public static void main(String[] args) throws Exception {
        // 1. A project with one goal: what the model must answer
        UMPSTProject project = new UMPSTProject();
        project.setAuthorModel("");      // the file's header needs an author and a date, even empty
        project.setDate("");
        GoalModel goal = new GoalModel("1", "Identify whether a procurement should be audited", "", "", "", null);
        project.getMapGoal().put(goal.getId(), goal);

        // 2. Two hypotheses of that goal: what the model must be able to tell
        addHypothesis(project, goal, "1", "Is the winner enterprise run by a front?");
        addHypothesis(project, goal, "2", "Was competition compromised?");

        // 3. Two entities: the things the model talks about
        for (String name : new String[] { "Enterprise", "Person" }) {
            String id = String.valueOf(project.getMapEntity().size() + 1);
            project.getMapEntity().put(id, new EntityModel(id, name, "", "", ""));
        }

        // 4. Save the project in the .ump format of File > Save as, then open it as File > Open does
        File file = new File(args.length > 0 ? args[0] : "procurement.ump");
        new FileSave().saveAsNewFormat(file, project);
        UMPSTProject read = (UMPSTProject) new UmpIO().load(file);

        // 5. What the file holds
        System.out.println("Project " + read.getModelName() + ": " + read.getMapGoal().size() + " goal, "
                + read.getMapHypothesis().size() + " hypotheses, " + read.getMapEntity().size() + " entities");
        for (GoalModel g : new TreeMap<String, GoalModel>(read.getMapGoal()).values()) {
            System.out.println("Goal " + g.getId() + ": " + g.getName());
            for (HypothesisModel h : new TreeMap<String, HypothesisModel>(g.getMapHypothesis()).values()) {
                System.out.println("  Hypothesis " + h.getId() + ": " + h.getName());
            }
        }
        for (EntityModel e : new TreeMap<String, EntityModel>(read.getMapEntity()).values()) {
            System.out.println("Entity " + e.getId() + ": " + e.getName());
        }
    }

    /** Adds a hypothesis to a goal, linked both ways, as the hypothesis form's Save button does. */
    private static void addHypothesis(UMPSTProject project, GoalModel goal, String id, String text) {
        Set<GoalModel> goals = new HashSet<GoalModel>();
        goals.add(goal);
        HypothesisModel hypothesis = new HypothesisModel(id, text, "", "", "", goals, null, null);
        goal.getMapHypothesis().put(id, hypothesis);
        project.getMapHypothesis().put(id, hypothesis);
    }
}
```

## Compile e execute

Na sua pasta do UnBBayes, com `<version>` trocado pela versão do plug-in (o nome da pasta dele em
`plugins/`):

```sh
javac -cp "unbbayes.jar:lib/*:plugins/unbbayes.model.umpst-<version>/*" ModelRequirements.java
java -cp ".:unbbayes.jar:lib/*:plugins/unbbayes.model.umpst-<version>/*" ModelRequirements procurement.ump
```

No Windows, separe o class path com `;` em vez de `:`. O programa escreve `procurement.ump` (o argumento) e
imprime:

```text title="Output"
Project procurement: 1 goal, 2 hypotheses, 2 entities
Goal 1: Identify whether a procurement should be audited
  Hypothesis 1: Is the winner enterprise run by a front?
  Hypothesis 2: Was competition compromised?
Entity 1: Enterprise
Entity 2: Person
```

Estas são as linhas da tabela do passo 4 do
[tutorial com a janela](umpst.md#4-salve-o-projeto-e-abra-de-novo).

## Como funciona

1. **Um projeto e um objetivo.** `UMPSTProject` é o projeto inteiro, o modelo da janela do UMP-ST. Ele guarda
   objetivos, hipóteses, entidades, atributos, relacionamentos, regras e grupos em mapas por ID. A janela
   numera os itens 1, 2, ... na ordem em que você os acrescenta; o programa faz o mesmo. O cabeçalho do arquivo
   precisa de um autor e de uma data, então o programa define os dois, vazios: `FileSave` falha num projeto sem
   eles.
2. **Hipóteses.** Uma hipótese conhece os seus objetivos (`goalRelated`), e o objetivo a lista em
   `getMapHypothesis()`. O próprio `getMapHypothesis()` do projeto guarda todas as hipóteses. `addHypothesis`
   define as três coisas, como faz o botão **Salvar** (*Save*) do formulário da hipótese.
3. **Entidades.** `EntityModel` recebe um ID, uma descrição, comentários, um autor e uma data. Atributos e
   relacionamentos vão nos mapas dela e nos do projeto, do mesmo jeito.
4. **Salvar e abrir.** `FileSave.saveAsNewFormat` escreve o formato XML de **Arquivo > Salvar como** (*File >
   Save as*); ele dá ao modelo o nome do arquivo (`procurement`). `UmpIO` é o leitor que o **Arquivo >
   Abrir...** (*File > Open...*) principal usa; ele também avisa quando um arquivo está no antigo formato de
   texto que o UMP-ST não consegue mais ler.
5. **Imprimir.** Os mapas são hash maps, então o programa os ordena por ID (`TreeMap`) para imprimir em ordem.

## Próximos passos

- [Using UnBBayes as API](../wiki/using-unbbayes-as-api.md) (em inglês): abrir, editar e salvar redes a partir
  de Java.
