# Uma rede com um número, janela clássica

*Usa a janela nova do UnBBayes 5? Siga [os passos da janela nova](nos-numericos-5.md). Esta página é para o
UnBBayes 4 e para a janela clássica do 5.*

Você monta uma pequena rede sobre uma máquina: a carga e a temperatura dela são números, não estados. Você diz como a temperatura
depende da carga e de um defeito, põe um alarme em 90 °C e pergunta o que significa uma leitura de 88 °C. Leva uns quinze minutos.

*In English: [Build a network with a number in it](../tutorials/numeric-nodes.md).
Em código Java: [Perguntar sobre um número com a API](nos-numericos-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md), versão 4.53.0 ou mais nova, e leia
[Sua primeira rede bayesiana](primeira-rede.md): esta página usa os mesmos botões. Não há plug-in para instalar.
[Nós numéricos](nos-numericos.md) é o guia de tudo o que eles fazem. Os nomes de menus e botões abaixo são os da interface em português.

<!-- tutorial-test: unbbayes.docs.NumericTutorialPageTest -->
!!! success "Verificado por um teste"
    [`NumericTutorialPageTest`](../../src/test/java/unbbayes/docs/NumericTutorialPageTest.java) monta esta rede a cada build e calcula de
    novo os números da seção 8. Ele também calcula os valores exatos dali sem o UnBBayes.

## A história

Uma máquina trabalha com uma **carga**, em geral perto de 60 kW. Quanto mais carga, mais ela esquenta. Uma em cada dez máquinas tem um
**defeito**, e então fica quente com qualquer carga. Um **alarme** dispara a partir de 90 °C.

| Nó | Valores | O que se sabe |
|---|---|---|
| Carga | um número, de 0 a 100 kW | em torno de 60, desvio padrão 15 |
| Defeito | sim, não | 10 % das máquinas |
| Temperatura | um número, de 0 a 200 °C | com defeito: em torno de 95, desvio padrão 10. Senão, 40 mais metade da carga, desvio padrão 5 |
| Alarme | ligado, desligado | ligado de 90 °C para cima |

**A rede pronta vem com o UnBBayes,** se você quiser vê-la antes ou pular a montagem: escolha **Arquivo > Abrir exemplo...**, selecione
*Temperatura de uma máquina* e clique em **Abrir**. Os nomes dos nós ali estão em inglês, como `Load` para a carga. A
[seção 8](#8-pergunte) faz perguntas a ela.

## 1. Faça de Carga um número

1. Escolha **Arquivo > Novo... > BN**. Uma rede vazia abre no modo de edição.
2. Clique em **Inserir variável de probabilidade** na barra de ferramentas e depois na área de desenho.
3. Digite `Carga` em **Nome** e tecle **Enter**.
4. Ao lado do nome, em **Valores**, escolha **Um número**. A aba **Distribuição** fica agora no lugar de **Tabela**, e o nó já funciona:
   ele vai de 0 a 100, com uma distribuição normal de média 50 e desvio padrão 20. Uma frase diz que estes são números iniciais.
5. Digite `kW` em **Unidade**, `60` em **Média** e `15` em **Desvio**.

Cada campo passa a valer quando você sai dele ou tecla **Enter**. Não há nada para confirmar, e **Desfazer** volta uma mudança. Acima dos
campos você lê duas coisas: que nenhum valor fica fora do mínimo e do máximo, e o que o desvio padrão significa aqui.

> ✓ Mantida entre 0 e 100 kW<br>
> Desvio 15: cerca de 2 em cada 3 valores ficam entre 45 e 75.

![Carga é um número de 0 a 100 kW com média 60 e desvio 15, e a curva fica ao lado dos campos](../assets/tutorials/numeric-nodes-pt/light/01-load.png#only-light)
![Carga é um número de 0 a 100 kW com média 60 e desvio 15, e a curva fica ao lado dos campos](../assets/tutorials/numeric-nodes-pt/dark/01-load.png#only-dark)

A figura marca a média em 59,8, e não em 60. A escala corta um pouco mais acima de 100 do que abaixo de 0, por isso a média desce um
pouco.

## 2. Acrescente Defeito

Defeito é um nó comum, com estados.

1. Insira outro nó e dê a ele o nome `Defeito`.
2. Na primeira coluna da tabela, dê um duplo clique em `false`, digite `sim` e tecle **Enter**. Do mesmo modo, troque `true` por `não`.
3. Digite `0,1` para **sim** e `0,9` para **não**.

## 3. Faça de Temperatura um número que depende dos dois

1. Insira um terceiro nó, dê a ele o nome `Temperatura` e escolha **Um número**.
2. Digite `200` em **Máximo** e `°C` em **Unidade**. A média passa a 100 e o desvio a 40, porque ainda são os números iniciais.
3. Clique em **Inserir Arco** e arraste de `Defeito` até `Temperatura`, e depois de `Carga` até `Temperatura`.
4. Selecione `Temperatura`. Abaixo da distribuição está escrito *Ainda sem uso: Defeito, Carga.* Os arcos existem, mas a
   distribuição ainda não menciona esses nós.

## 4. Dê à máquina com defeito uma linha só dela

1. Clique em **Adicionar um caso**. Aparece uma linha acima da primeira, que agora se chama **Senão**. Em **Quando**, a linha nova diz
   **Defeito = sim**.
2. Nessa linha nova, digite `95` em **Média** e `10` em **Desvio**.

**Vale a primeira linha que combina,** e **Senão** é para todo o resto. **Vale para** diz quantas vezes isso acontece: há dois casos, com
ou sem defeito, e cada linha vale para *1 caso*.

Para mudar a condição de uma linha, clique nela em **Quando**. Abre-se uma pequena lista com o nó, *é* ou *não é*, e o estado. Para um
número como Carga, ela oferece *abaixo de*, *de … para cima* e *entre*. **Pronto** fecha a lista.

## 5. Use a carga numa fórmula

1. Na linha **Senão**, digite `40 + 0.5 * Carga` em **Média**. Numa fórmula o sinal decimal é um ponto. Quando você digita o `C`, uma
   lista oferece `Carga`: tecle **Enter** para aceitar, ou continue digitando.
2. Digite `5` em **Desvio**.

A frase *Ainda sem uso* sumiu. A figura ao lado das linhas tem uma curva para cada uma: **Senão** em 70 e **Defeito = sim** em 95.
Uma fórmula não tem uma curva só, por isso a figura usa a carga média e diz isso: *quando Carga é 60 kW*.

![Temperatura tem uma linha para Defeito = sim e a linha Senão com a fórmula 40 + 0.5 * Carga, e uma curva para cada linha](../assets/tutorials/numeric-nodes-pt/light/02-temperature.png#only-light)
![Temperatura tem uma linha para Defeito = sim e a linha Senão com a fórmula 40 + 0.5 * Carga, e uma curva para cada linha](../assets/tutorials/numeric-nodes-pt/dark/02-temperature.png#only-dark)

**Experimente um erro.** Troque `Carga` por `Crga` e saia do campo. O seu texto fica, com um contorno, e a linha de cima diz *Um nome na
fórmula é desconhecido.* A rede continua com a última fórmula que estava certa. Clique em **Usar Carga**, e tudo volta ao normal.

![A fórmula 40 + 0.5 * Crga tem um contorno, e a linha de cima oferece o botão Usar Carga](../assets/tutorials/numeric-nodes-pt/light/03-mistake.png#only-light)
![A fórmula 40 + 0.5 * Crga tem um contorno, e a linha de cima oferece o botão Usar Carga](../assets/tutorials/numeric-nodes-pt/dark/03-mistake.png#only-dark)

## 6. Veja como texto

Clique em **Como texto**. A mesma distribuição aparece na linguagem que os arquivos usam:

```text
case {
  Defeito = sim ->
    truncate(normal(mean: 95, sd: 10), 0, 200);
  else ->
    truncate(normal(mean: 40 + 0.5 * Carga, sd: 5), 0, 200)
}
```

`truncate(…, 0, 200)` é a escala: nada abaixo de 0 nem acima de 200. Você também pode mudar o texto aqui, sempre com ponto decimal.
**Como linhas** volta.

## 7. Acrescente o alarme

Alarme tem estados, e as chances dele mudam em 90 °C.

1. Insira outro nó à direita de `Temperatura` e dê a ele o nome `Alarme`.
2. Clique em **Inserir Arco** e arraste de `Temperatura` até `Alarme`. Depois selecione `Alarme`. Em vez de uma tabela com uma coluna para
   cada passo de cálculo, você vê **Por limites**: as chances de cada estado, abaixo e acima de um valor de Temperatura.
3. Os nomes dos estados ficam acima das chances. Clique em `false`, digite `ligado` e tecle **Enter**. Do mesmo modo, troque `true` por
   `desligado`.
4. Clique em **Adicionar um limite**. A linha vira duas, com as mesmas chances: *abaixo de 100 °C* e *de 100 °C para cima*. Digite `90` no
   lugar de `100`.
5. Na linha *abaixo de 90 °C*, digite `0` em **ligado**. O outro estado fica com o resto: **desligado** é 100 %. Na linha *de 90 °C para
   cima*, **ligado** já é 100 %.

![Alarme por limites: abaixo de 90 °C está desligado, de 90 °C para cima está ligado, e a figura mostra o limite nas curvas de Temperatura](../assets/tutorials/numeric-nodes-pt/light/04-alarm.png#only-light)
![Alarme por limites: abaixo de 90 °C está desligado, de 90 °C para cima está ligado, e a figura mostra o limite nas curvas de Temperatura](../assets/tutorials/numeric-nodes-pt/dark/04-alarm.png#only-dark)

A figura mostra a temperatura antes de qualquer observação, com uma linha no limite e o estado mais provável de cada lado.

## 8. Pergunte

Clique em **Compilar rede bayesiana** na barra de ferramentas. O cartão de um número mostra a curva, com uma marca na média. A lista à
esquerda tem a média e **9 de 10 casos**: a faixa em que o valor fica em nove de cada dez casos.

![A rede compilada: Carga e Temperatura têm curvas com uma média, e o alarme está ligado com 7,84 %](../assets/tutorials/numeric-nodes-pt/light/06-compiled.png#only-light)
![A rede compilada: Carga e Temperatura têm curvas com uma média, e o alarme está ligado com 7,84 %](../assets/tutorials/numeric-nodes-pt/dark/06-compiled.png#only-dark)

**O que significa um alarme?** Na lista, dê um duplo clique em **ligado**, em `Alarme`, e depois clique em **Propagar as evidências**.

| | Nada observado | O alarme está ligado |
|---|---|---|
| Defeito é sim | 10 % | ≈ 88,18 % |
| Carga, média | 59,8 kW | ≈ 63,1 kW |
| Temperatura, média | ≈ 72,4 °C | ≈ 99,2 °C |
| Temperatura, 9 de 10 casos | ≈ 56 a 95 °C | ≈ 91 a 113 °C |
| Alarme está ligado | ≈ 7,84 % | 100 % |

![Com o alarme ligado, Defeito é sim com 88,18 %, e a curva de Temperatura começa em 90 °C](../assets/tutorials/numeric-nodes-pt/light/07-alarm-on.png#only-light)
![Com o alarme ligado, Defeito é sim com 88,18 %, e a curva de Temperatura começa em 90 °C](../assets/tutorials/numeric-nodes-pt/dark/07-alarm-on.png#only-dark)

O defeito explica a maior parte dos alarmes, e a carga, só alguns: a média dela quase não muda. A curva de Temperatura agora começa em
90 °C.

**≈ quer dizer próximo, não exato.** O UnBBayes calcula um número em passos, 32 deles aqui. A fórmula de Temperatura usa o valor de Carga,
que ninguém observou; por isso, dentro de um passo, ele usa uma carga só para o passo inteiro. Os valores exatos são 7,88 % para o alarme e
87,72 % para um defeito quando ele está ligado. Com mais passos, a resposta em geral fica mais próxima: é o campo **Passos**, na aba **Precisão** de
um número. [O guia](nos-numericos.md#precisão) diz mais.

**O que significam 88 °C?** É pouco para um alarme, mas a máquina está bem?

1. Escolha **Editar > Desfazer**. O alarme deixa de estar observado.
2. Dê um duplo clique em `Temperatura`, no cartão ou na lista. Uma pequena janela mostra a curva, a média e a chance de um valor ou mais:
   90 °C ou mais tem 7,8 %. Em **≈ Próximo, não exato** você lê o motivo.
3. Escolha **É**, digite `88` e tecle **Enter**. As respostas mudam na hora.

![A pequena janela sobre Temperatura com 88 °C observados: Defeito é sim com 36,9 %, e a carga média é 75,2 kW](../assets/tutorials/numeric-nodes-pt/light/09-88-degrees.png#only-light)
![A pequena janela sobre Temperatura com 88 °C observados: Defeito é sim com 36,9 %, e a carga média é 75,2 kW](../assets/tutorials/numeric-nodes-pt/dark/09-88-degrees.png#only-dark)

88 °C podem vir de um defeito ou de uma carga alta. Agora olhe a carga: dê um duplo clique em `Carga`, escolha **É**, digite `60` e tecle
**Enter**.

| | A temperatura é 88 °C | A carga também é 60 kW |
|---|---|---|
| Defeito é sim | ≈ 36,9 % | 96,59 % |
| Carga, média | ≈ 75,2 kW | 60 kW |

![Com 88 °C e 60 kW observados, Defeito é sim com 96,59 %, sem o sinal ≈](../assets/tutorials/numeric-nodes-pt/light/10-88-degrees-60-kw.png#only-light)
![Com 88 °C e 60 kW observados, Defeito é sim com 96,59 %, sem o sinal ≈](../assets/tutorials/numeric-nodes-pt/dark/10-88-degrees-60-kw.png#only-dark)

A carga não explica o calor, então um defeito explica. Agora não há **≈**: todo número que uma fórmula usa foi observado, por isso a
resposta é exata. Você pode conferir à mão:

- Com defeito, a média é 95 °C e o desvio padrão, 10. A curva em 88 °C tem altura 0,031225, que vezes 10 % dá 0,0031225.
- Sem defeito, são 70 °C e 5. A curva ali tem altura 0,00012238, que vezes 90 % dá 0,00011014.
- 0,0031225 / (0,0031225 + 0,00011014) = 96,59 %.

## 9. Salve

Escolha **Arquivo > Salvar como...** e digite `maquina.net`. `.net` e `.xml` guardam os números e as distribuições.
[Arquivos](nos-numericos.md#arquivos) diz o que um UnBBayes mais antigo faz com um arquivo assim.

Se algo ainda precisa ser corrigido, como o nome da seção 5, o UnBBayes pergunta antes de salvar e diz o que o arquivo recebe.

## Próximos passos

- [Nós numéricos](nos-numericos.md): tudo o que uma linha pode dizer, como a resposta é calculada e o que não é possível.
- [Perguntar sobre um número com a API](nos-numericos-api.md): um modelo parecido, num programa Java.
