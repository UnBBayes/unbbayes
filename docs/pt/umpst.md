# Escrever os requisitos de um modelo com o UMP-ST

!!! warning "Experimental"
    O UMP-ST é um plug-in experimental: funciona nos passos abaixo, mas tem problemas conhecidos (listados no
    fim) e pode mudar. Os plug-ins suportados estão em [Tutorials](../tutorials/index.md).

O UMP-ST (Uncertainty Modeling Process for Semantic Technologies) é a primeira parte da construção de um
modelo MEBN ou PR-OWL: antes de qualquer nó ou probabilidade, você escreve para que serve o modelo. Você parte
de um **objetivo** (*goal*), a pergunta que o modelo deve ajudar a responder, divide-o em **hipóteses**
(*hypotheses*) que o modelo deve saber julgar e lista as **entidades** (*entities*) de que ele trata. Os passos
seguintes acrescentam atributos, relacionamentos, regras e grupos, que viram o modelo MEBN. Neste tutorial
você escreve o começo de um modelo que aponta licitações públicas para auditoria, salva e abre de novo. Leva
uns cinco minutos.

*In English: [Write the requirements of a model with UMP-ST](../tutorials/umpst.md).
Sem a janela, em código Java (em inglês):
[Write the requirements of a model with the API](../tutorials/umpst-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md). Os nomes dos menus do UnBBayes abaixo são os
da interface em português; entre parênteses, os da interface em inglês. A janela do UMP-ST ainda aparece em
inglês em qualquer idioma ([#555](https://github.com/UnBBayes/unbbayes/issues/555)), por isso os nomes dela
estão em inglês.

<!-- tutorial-test: unbbayes.docs.UmpstPageTest -->
<!-- The test builds the project of the table below, saves it as File > Save as does and opens it as
     File > Open does, then checks that the project holds exactly the rows of the table, on this page and on
     docs/tutorials/umpst.md (#506, #443). -->

!!! success "Verificado por um teste"
    O que o projeto contém depois de salvo e aberto de novo (a tabela do passo 4) é verificado a cada build por
    [`UmpstPageTest`](../../modules/unbbayes.pomc/pomcPlugin/src/test/java/unbbayes/docs/UmpstPageTest.java),
    que salva e reabre o mesmo projeto.

## Instale o plug-in UMP-ST

O UMP-ST é um plug-in. Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.model.umpst-<versão>-dist.zip` (versão 1.1.6 ou posterior: os ZIPs anteriores abrem uma janela
vazia, [#510](https://github.com/UnBBayes/unbbayes/issues/510)) e descompacte-o na pasta `plugins/` da sua
pasta do UnBBayes. Abra o UnBBayes de novo: o menu **Ferramentas** (*Tools*) passa a ter **UMPST**.

### Encontre o plug-in

Abra o menu **Ferramentas** (*Tools*): **UMPST** tem seu próprio ícone, uma prancheta com uma lista de verificação. Dentro do UMP-ST, os marcadores de fase, objetivo, hipótese, entidade e regra e os botões de adicionar, editar, buscar e apagar também têm ícones. Desde o UMP-ST 1.2.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

![O menu Ferramentas com UMPST e seu ícone](../assets/tutorials/umpst-pt/light/00-menu.png#only-light)
![O menu Ferramentas com UMPST e seu ícone](../assets/tutorials/umpst-pt/dark/00-menu.png#only-dark)

## 1. Comece um projeto

1. Escolha **Ferramentas > UMPST**. A janela do UMP-ST abre dentro do UnBBayes, com seus próprios menus
   **Arquivo** e **Ajuda**.
2. Nessa janela, escolha **Arquivo > Novo projeto**. Aparecem cinco abas, os passos do processo: **Objetivos**,
   **Entidades**, **Regras**, **Grupos** e **Implementação**.

![A janela do UMP-ST depois de Arquivo > Novo projeto: as cinco abas e a lista de objetivos vazia](../assets/tutorials/umpst-pt/light/01-new-project.png#only-light)
![A janela do UMP-ST depois de Arquivo > Novo projeto: as cinco abas e a lista de objetivos vazia](../assets/tutorials/umpst-pt/dark/01-new-project.png#only-dark)

## 2. Escreva o objetivo e suas hipóteses

1. Na aba **Objetivos**, clique no botão **+** (*Adicionar novo objetivo*) à direita.
2. Em **Descrição**, digite `Identify whether a procurement should be audited` e clique em **Salvar**. O
   formulário, **Detalhes do objetivo**, continua aberto e ganha duas listas embaixo: **Lista de subobjetivos** e
   **Lista de hipóteses**.

![O formulário do objetivo depois de Salvar: a descrição preenchida, a data de hoje e as listas vazias de subobjetivos e hipóteses](../assets/tutorials/umpst-pt/light/02-goal.png#only-light)
![O formulário do objetivo depois de Salvar: a descrição preenchida, a data de hoje e as listas vazias de subobjetivos e hipóteses](../assets/tutorials/umpst-pt/dark/02-goal.png#only-dark)

3. Em **Lista de hipóteses**, clique em **+** (*Adicionar nova hipótese*). Digite
   `Is the winner enterprise run by a front?`, clique em **Salvar** e depois em **Voltar** para voltar ao objetivo.
4. Faça o mesmo com uma segunda hipótese, `Was competition compromised?`.

O formulário do objetivo agora lista as duas hipóteses, numeradas 1 e 2, e a tabela **Rastreabilidade do
objetivo** também as mostra.

![O formulário do objetivo com duas hipóteses na lista e na tabela de rastreabilidade](../assets/tutorials/umpst-pt/light/03-hypotheses.png#only-light)
![O formulário do objetivo com duas hipóteses na lista e na tabela de rastreabilidade](../assets/tutorials/umpst-pt/dark/03-hypotheses.png#only-dark)

Clique em **Voltar** para voltar à lista de objetivos.

## 3. Liste as entidades

1. Abra a aba **Entidades** e clique em **+** (*Adicionar nova entidade*).
2. Digite `Enterprise` (empresa) em **Descrição** e clique em **Salvar**. O formulário, **Detalhes da
   entidade**, ganha listas para os atributos dela (**Lista de atributos**) e para os objetivos e hipóteses a
   que ela remete.

![O formulário da entidade Enterprise, com a lista de atributos vazia](../assets/tutorials/umpst-pt/light/04-entity.png#only-light)
![O formulário da entidade Enterprise, com a lista de atributos vazia](../assets/tutorials/umpst-pt/dark/04-entity.png#only-dark)

3. Clique em **Voltar** e acrescente uma segunda entidade, `Person` (pessoa), do mesmo jeito.

![A aba Entidades com Enterprise (1) e Person (2)](../assets/tutorials/umpst-pt/light/05-entities.png#only-light)
![A aba Entidades com Enterprise (1) e Person (2)](../assets/tutorials/umpst-pt/dark/05-entities.png#only-dark)

## 4. Salve o projeto e abra de novo

1. Na janela do UMP-ST, escolha **Arquivo > Salvar como** e salve o projeto como `procurement.ump`. Uma
   mensagem diz *Arquivo salvo com sucesso.*; clique em **OK**.

![A mensagem "Arquivo salvo com sucesso." sobre a aba Entidades](../assets/tutorials/umpst-pt/light/06-saved.png#only-light)
![A mensagem "Arquivo salvo com sucesso." sobre a aba Entidades](../assets/tutorials/umpst-pt/dark/06-saved.png#only-dark)

2. Feche a janela do UMP-ST. Escolha **Arquivo > Abrir...** (*File > Open...*) no UnBBayes e abra
   `procurement.ump`: o UnBBayes reconhece a extensão `.ump` e abre uma janela do UMP-ST com o nome do arquivo,
   com o objetivo na aba **Objetivos**.

![O projeto aberto de novo: a janela se chama UMP-ST - procurement.ump e lista o objetivo 1](../assets/tutorials/umpst-pt/light/07-reopened.png#only-light)
![O projeto aberto de novo: a janela se chama UMP-ST - procurement.ump e lista o objetivo 1](../assets/tutorials/umpst-pt/dark/07-reopened.png#only-dark)

O projeto contém o que você escreveu, com os números que o UMP-ST deu a cada item:

| Tipo | ID | Descrição |
|---|---|---|
| Objetivo | 1 | Identify whether a procurement should be audited |
| Hipótese do objetivo 1 | 1 | Is the winner enterprise run by a front? |
| Hipótese do objetivo 1 | 2 | Was competition compromised? |
| Entidade | 1 | Enterprise |
| Entidade | 2 | Person |

O arquivo é XML (o formato `.ump`), com um elemento por objetivo, hipótese e entidade, então dá para guardá-lo
em controle de versão e comparar versões.

## Problemas conhecidos

- [#2327](https://github.com/UnBBayes/unbbayes/issues/2327): desde o UMP-ST 1.2.0 ([#2308](https://github.com/UnBBayes/unbbayes/issues/2308)),
  os formulários, botões, menus e mensagens estão em português, mas os rótulos de busca (*Search for a
  entity:*), os títulos de colunas das tabelas (*ID*, *Entity*, *Hypothesis*) e os tipos nas tabelas de
  rastreabilidade (*Hypothesis*, *Entity*) ainda estão em inglês.
- [#559](https://github.com/UnBBayes/unbbayes/issues/559): nenhum projeto de exemplo abre, e o ZIP não traz
  exemplos; por isso este tutorial começa de um projeto vazio.
- **Ajuda > Ajuda** abre a ajuda antiga do plug-in (JavaHelp, em inglês), não este site.

## Próximos passos

- [Write the requirements of a model with the API](../tutorials/umpst-api.md) (em inglês): o mesmo projeto em
  código Java.
- As abas **Regras**, **Grupos** e **Implementação** levam os requisitos até um modelo MEBN; veja
  [MEBN](../wiki/installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) (em inglês)
  para os modelos a que elas levam.
