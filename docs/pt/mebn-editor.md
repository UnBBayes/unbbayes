# Seu primeiro modelo no novo editor MEBN

Monte um modelo com dois nós, diga o que você viu e faça uma pergunta. Não é preciso conhecer MEBN.

*In English: [Your first model in the new MEBN editor](../tutorials/mebn-editor.md).*

!!! note "Antes de começar: o MEBN 2.0"
    Esta página é sobre o novo editor do MEBN 2.0, que precisa do UnBBayes 5.0. O MEBN 2.0 ainda não saiu: você pode
    experimentar uma versão candidata, quando houver, pela
    [página de versões](https://github.com/UnBBayes/unbbayes/releases). Para usar o MEBN 1.x, siga
    [o início rápido do MEBN](mebn-inicio-rapido.md).

    **Se um modelo se abrir no editor clássico** (sem **Modelo** e **Mapa** no alto à esquerda), clique em **Abrir Opções
    para MEBN** na barra de ferramentas dele, abra a aba **Diversos**, desmarque **Abrir os modelos no editor clássico** e
    clique em **Confirmar**. Depois crie o modelo de novo: a opção vale para os modelos que você abrir ou criar daí em diante.

!!! success "Verificado por um teste"
    Em cada build em que há uma tela, [`MebnEditorTutorialTest`](../../modules/unbbayes.prs.mebn.editor/src/test/java/unbbayes/gui/mebn/editor/MebnEditorTutorialTest.java)
    segue estes passos com as ferramentas do editor e confere os 64 %, os 10 % e os 59,5 %.

<!-- tutorial-test: unbbayes.gui.mebn.editor.MebnEditorTutorialTest -->
<!-- The test follows these steps in the editor, types the two scripts of this page and checks the answer. It also
     paints the pictures: -Dtutorial.pictures=<docs/assets/tutorials/mebn-editor>. -->

O modelo: um paciente pode ter gripe, e a gripe costuma dar febre. Você vê que a Ana tem febre. Qual é a probabilidade de
a Ana ter gripe?

Uma *rede bayesiana multi-entidade* (MEBN) diz isso uma vez só, para qualquer paciente. Um pedaço desse modelo é uma
**MFrag**. Um nó **residente** é algo a que a MFrag dá uma probabilidade, e uma **variável** representa uma entidade, como um
paciente.

## 1. Crie um modelo

No UnBBayes, abra **Arquivo > Novo...** e escolha **MEBN**. A página **Nova MTheory** se abre. Clique em **Adicionar uma MFrag** nela: um modelo novo se abre em
uma aba ao lado da página, com sua primeira MFrag. No painel à direita,
escreva o nome `Gripe` e tecle Enter.

## 2. Crie o tipo Paciente

Abra a aba **Entidades**, à esquerda, e clique em **Adicionar tipo**. Escreva `Paciente` e tecle Enter.

## 3. Crie uma variável e dois nós

Volte à aba **Modelo**. As ferramentas ficam acima do desenho.

1. Clique em **Variável** e depois no desenho. No painel, dê o nome `p` e confira se o **Tipo** é **Paciente**.
2. Clique em **Residente** e depois no desenho. Dê ao nó o nome `TemGripe`. Ao lado de **Argumentos**, clique em **Editar…**,
   escolha `p` e volte pela seta no alto do painel. Os estados já são `false`, `true` e `absurd`.
3. Crie um segundo residente abaixo dele, com o nome `Febre` e o mesmo argumento `p`.
4. Clique em **Arco** e arraste de **TemGripe** até **Febre**.

![A MFrag Gripe com a variável p e os nós TemGripe e Febre, ligados por um arco](../assets/tutorials/mebn-editor/light-pt/1-model.png#only-light)
![A MFrag Gripe com a variável p e os nós TemGripe e Febre, ligados por um arco](../assets/tutorials/mebn-editor/dark-pt/1-model.png#only-dark)

## 4. Diga a probabilidade de cada estado

Clique em **Seleção**, clique em **TemGripe** e em **Editar tabela**. A tabela abre abaixo do desenho. Troque o que está lá por:

```lpd
lpd2
{ true: 0.1, false: 0.9 }
```

Clique em **Aplicar**: um paciente em dez tem gripe. Agora clique em **Febre**, **Editar tabela**, escreva isto e clique em
**Aplicar**:

```lpd
lpd2
case {
  TemGripe(p) -> { true: 0.8, false: 0.2 };
  else -> { true: 0.05, false: 0.95 }
}
```

Um paciente com gripe tem febre em 80 casos de 100, e um sem gripe, em 5. Um estado que você deixa de fora, aqui `absurd`,
recebe 0.

![O script de Febre abaixo do desenho, com as palavras Sem problemas acima dele](../assets/tutorials/mebn-editor/light-pt/2-table.png#only-light)
![O script de Febre abaixo do desenho, com as palavras Sem problemas acima dele](../assets/tutorials/mebn-editor/dark-pt/2-table.png#only-dark)

Clique em **Fechar** e salve o modelo com **Arquivo > Salvar**.

## 5. Diga o que você viu

1. Na aba **Entidades**, clique em **Paciente** e depois em **Adicionar entidade**. Escreva `Ana` e tecle Enter.
2. Abra a aba **Evidências** e clique em **Febre**.
3. No painel, escolha **Ana** para `p` e o valor **true**, e clique em **Adicionar**.

![O painel de Febre com a observação de que a Ana tem febre](../assets/tutorials/mebn-editor/light-pt/3-evidence.png#only-light)
![O painel de Febre com a observação de que a Ana tem febre](../assets/tutorials/mebn-editor/dark-pt/3-evidence.png#only-dark)

## 6. Pergunte

Clique em **Perguntar…**, no alto à direita. Escolha **TemGripe(p)**, escolha **Ana** para `p` e clique em **Perguntar**.

![A resposta: TemGripe(Ana) é true com 64,0 por cento](../assets/tutorials/mebn-editor/light-pt/4-answer.png#only-light)
![A resposta: TemGripe(Ana) é true com 64,0 por cento](../assets/tutorials/mebn-editor/dark-pt/4-answer.png#only-dark)

**A Ana tem gripe com 64,0 %.** Antes de ver a febre eram 10 %. A febre é 16 vezes mais provável com gripe do que sem, por
isso ela aumenta muito a gripe; mas a gripe é rara de saída, então não é certeza.

Para ir além: clique em **Modelo**, no alto à esquerda, crie a paciente `Bia`, não diga nada sobre ela e pergunte. A resposta é 10 %: o que você viu sobre a Ana não diz
nada sobre a Bia.

## 7. Veja o modelo inteiro

Clique em **Mapa**, no alto à esquerda, e depois em **MTheory completa**, na barra do Mapa. Cada MFrag é um quadro com todos
os seus nós e arcos, como os artigos desenham uma MTheory. Este modelo tem um.

![A MTheory completa: o quadro da MFrag Gripe com sua condição e seus dois nós](../assets/tutorials/mebn-editor/light-pt/5-full-mtheory.png#only-light)
![A MTheory completa: o quadro da MFrag Gripe com sua condição e seus dois nós](../assets/tutorials/mebn-editor/dark-pt/5-full-mtheory.png#only-dark)

- **Mostrar** esconde as variáveis e os estados. **Organizar** dispõe os quadros na largura, para uma tela, ou na altura, para
  uma página.
- Arraste um quadro pelo nome para movê-lo, ou selecione-o e aperte Alt (⌥ no Mac) com uma seta. *Salvar* guarda os lugares
  em um arquivo `.ubf`, e **Desfazer** volta atrás.
- Clique duas vezes em um nó para abri-lo em **Modelo**.

Para experimentar um modelo pronto, abra um dos exemplos do MEBN em **Arquivo > Novo...**. A maioria vem com uma pergunta
acima de **Perguntar**: clique nela, e a evidência é carregada e a pergunta é preenchida. Depois clique em **Perguntar**.

Com mais MFrags o desenho mostra como um modelo é feito. Este é o exemplo StarTrek, que tem oito, e depois o menu
**Mostrar** (as imagens são do programa em inglês):

![A MTheory completa do StarTrek: oito quadros](../assets/tutorials/mebn-editor/light/6-star-trek.png#only-light)
![A MTheory completa do StarTrek: oito quadros](../assets/tutorials/mebn-editor/dark/6-star-trek.png#only-dark)

![O menu Mostrar, com Variáveis e Estados](../assets/tutorials/mebn-editor/light/7-star-trek-show.png#only-light)
![O menu Mostrar, com Variáveis e Estados](../assets/tutorials/mebn-editor/dark/7-star-trek-show.png#only-dark)

## 8. Experimente um exemplo com evidências

Até aqui você disse à mão o que viu. Os exemplos também vêm com *evidências*, conjuntos salvos do que foi observado.

1. Escolha **Arquivo > Abrir exemplo…**, clique em **Star Trek** e depois em **Abrir**.
2. Abaixo do desenho, a linha diz *Este exemplo vem com evidências.* Clique ali em **Mostrar**, ou em **Base: vazia**, no
   alto à direita.
3. Em **Evidências deste exemplo**, clique em **Uma nave, distância desconhecida**: a nave ST4 e uma nave amiga estão na
   sua zona.

    ![O menu da base de conhecimento com os conjuntos de evidências do exemplo Star Trek](../assets/tutorials/mebn-editor/light-pt/8-evidence-list.png#only-light)
    ![O menu da base de conhecimento com os conjuntos de evidências do exemplo Star Trek](../assets/tutorials/mebn-editor/dark-pt/8-evidence-list.png#only-dark)

4. Clique em **Perguntar…**, escolha **HarmPotential(st, t)**, escolha **ST4** para `st` e **T1** para `t`, e clique em
   **Perguntar**.

![A resposta sobre HarmPotential de ST4 em T1](../assets/tutorials/mebn-editor/light-pt/9-star-trek-answer.png#only-light)
![A resposta sobre HarmPotential de ST4 em T1](../assets/tutorials/mebn-editor/dark-pt/9-star-trek-answer.png#only-dark)

**A ST4 pode causar dano a você com probabilidade de 59,5 %.**

Para um modelo seu, o mesmo menu lista os arquivos de evidências na pasta do modelo e os usados por último com ele, e
**Carregar evidências…** abre qualquer outro arquivo.
