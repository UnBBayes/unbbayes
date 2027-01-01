# Uma rede com números (UnBBayes 5)

*Usa o UnBBayes 4, ou a janela clássica? Siga [os passos da janela clássica](nos-numericos-na-janela.md).*

*In English: [A network with numbers (UnBBayes 5)](../tutorials/numeric-nodes-5.md).*

Um nó não precisa de uma lista de estados: ele pode ser um número. Em uns quinze minutos você monta o modelo
de uma máquina, em que a carga e a temperatura são números, põe um alarme em 90 °C e pergunta o que quer dizer
uma leitura de 88 °C. Você precisa do [UnBBayes 5 instalado](instalar.md). Vale ler antes
[a sua primeira rede](primeira-rede-5.md).

!!! note "O UnBBayes 5.0 ainda não saiu"
    Esta página é sobre a janela nova do UnBBayes 5.0, que ainda não foi lançado.
    <!-- Retire este quadro antes da tag 5.0.0 (#5136). -->

<!-- tutorial-test: unbbayes.docs.NumericTutorial5PageTest -->

!!! success "Verificado por um teste"
    [`NumericTutorial5PageTest`](../../src/test/java/unbbayes/docs/NumericTutorial5PageTest.java) monta esta rede a cada build e
    recalcula os números das duas tabelas.

## A história

Uma máquina trabalha com uma **carga**, em geral perto de 60 kW. Quanto mais carga, mais ela esquenta. Uma
máquina em dez está com **defeito**, e então fica quente seja qual for a carga. Um **alarme** dispara a 90 °C.

## 1. Faça de Carga um número

1. Aperte **Novo**. Escolha **Probabilidade** acima do desenho e clique no desenho. À direita, digite `Carga`
   em **Nome** e tecle **Enter**.
2. Em **Valores**, escolha **Um número**. Uma pergunta diz o que se perde (os estados e a tabela): aperte
   **Transformar em número**.
3. Aperte **Editar tabela** à direita. Um número não tem tabela para digitar: tem uma **distribuição**. Digite
   `kW` em **Unidade**, `60` em **Média** e `15` em **Desvio**, com **Enter** depois de cada um.

## 2. Acrescente Defeito

Escolha **Probabilidade**, clique no desenho e chame o nó de `Defeito`. Ele fica com os estados *sim* e *não*.
Aperte **Editar tabela**, digite `0,1` para **sim** e `0,9` para **não** e tecle **Enter**.

## 3. Faça a Temperatura depender dos dois

1. Acrescente um terceiro nó, chame-o de `Temperatura`, escolha **Um número** e aperte
   **Transformar em número**.
2. Escolha **Arco** e arraste de `Defeito` até `Temperatura`. Escolha **Arco** de novo e arraste de `Carga`
   até `Temperatura`.
3. Escolha **Seleção**, clique em `Temperatura` e aperte **Editar tabela**. Digite `200` em **Máximo** e `°C`
   em **Unidade**.
4. Clique em **Adicionar um caso**. Aparece uma linha para **Defeito = sim** acima da linha **Senão**. Nela,
   digite `95` em **Média** e `10` em **Desvio**.
5. Na linha **Senão**, digite `40 + 0.5 * Carga` em **Média** e `5` em **Desvio**. Uma fórmula usa o nome curto
   do nó, e ponto antes dos decimais.

![A distribuição da Temperatura: uma linha para a máquina com defeito e outra com a fórmula, cada uma com sua curva](../assets/tutorials/numbers-5-pt/light/2-temperature.png#only-light)
![A distribuição da Temperatura: uma linha para a máquina com defeito e outra com a fórmula, cada uma com sua curva](../assets/tutorials/numbers-5-pt/dark/2-temperature.png#only-dark)

**Como texto** mostra a mesma distribuição na linguagem que os arquivos guardam:

```text
case {
  Defeito = sim ->
    truncate(normal(mean: 95, sd: 10), 0, 200);
  else ->
    truncate(normal(mean: 40 + 0.5 * Carga, sd: 5), 0, 200)
}
```

## 4. Acrescente o alarme

1. Acrescente um nó à direita e chame-o de `Alarme`. Deixe os estados *sim* e *não*.
2. Escolha **Arco** e arraste de `Temperatura` até `Alarme`. Escolha **Seleção**, clique em `Alarme` e aperte
   **Editar tabela**. Como o pai é um número, as chances são dadas por limites.
3. Clique em **Adicionar um limite**. Digite `90` no lugar de `100`. Digite `0` sob **sim** na linha de baixo
   do limite e `100` sob **sim** na linha *de 90 °C para cima*, com **Enter** depois de cada um. O outro estado recebe o resto.

![A tabela do Alarme por limites: desligado abaixo de 90 °C e ligado de 90 °C para cima](../assets/tutorials/numbers-5-pt/light/3-alarm.png#only-light)
![A tabela do Alarme por limites: desligado abaixo de 90 °C e ligado de 90 °C para cima](../assets/tutorials/numbers-5-pt/dark/3-alarm.png#only-dark)

## 5. Pergunte o que um alarme quer dizer

Aperte **Ver crenças**. Carga e Temperatura mostram curvas com suas médias.

![A rede em Crenças: curvas para Carga e Temperatura, e o alarme ligado com 7,8 %](../assets/tutorials/numbers-5-pt/light/4-beliefs.png#only-light)
![A rede em Crenças: curvas para Carga e Temperatura, e o alarme ligado com 7,8 %](../assets/tutorials/numbers-5-pt/dark/4-beliefs.png#only-dark)

Em `Alarme`, clique em **sim**.

![Com o alarme ligado, Defeito é sim com 88,2 % e a curva da Temperatura começa em 90 °C](../assets/tutorials/numbers-5-pt/light/5-alarm-on.png#only-light)
![Com o alarme ligado, Defeito é sim com 88,2 % e a curva da Temperatura começa em 90 °C](../assets/tutorials/numbers-5-pt/dark/5-alarm-on.png#only-dark)

| | Nada observado | O alarme está ligado |
|---|---|---|
| Defeito é sim | 10 % | ≈ 88,2 % |
| Carga, média | 59,8 kW | ≈ 63,1 kW |
| Temperatura, média | ≈ 72,4 °C | ≈ 99,2 °C |
| Alarme é sim | ≈ 7,8 % | 100 % |

O defeito explica a maioria dos alarmes, e a carga só alguns. **≈ quer dizer perto, não exato:** o UnBBayes
calcula um número em passos.

## 6. Diga o que mediu

1. Clique em **Limpar evidências**. Dê um duplo clique em `Temperatura`. À direita, ao lado de **É**, digite
   `88` e tecle **Enter**.

![Temperatura observada em 88 °C: Defeito é sim com 36,9 %](../assets/tutorials/numbers-5-pt/light/6-88.png#only-light)
![Temperatura observada em 88 °C: Defeito é sim com 36,9 %](../assets/tutorials/numbers-5-pt/dark/6-88.png#only-dark)

2. Dê um duplo clique em `Carga`, digite `60` ao lado de **É** e tecle **Enter**.

![Temperatura 88 °C e carga 60 kW: Defeito é sim com 96,6 %](../assets/tutorials/numbers-5-pt/light/7-60.png#only-light)
![Temperatura 88 °C e carga 60 kW: Defeito é sim com 96,6 %](../assets/tutorials/numbers-5-pt/dark/7-60.png#only-dark)

| | A temperatura é 88 °C | E a carga é 60 kW |
|---|---|---|
| Defeito é sim | ≈ 36,9 % | 96,6 % |
| Carga, média | ≈ 75,2 kW | 60 kW |

88 °C pode vir de um defeito ou de uma carga alta. Sabendo que a carga é comum, o que sobra é o defeito.

## 7. Salve e abra de novo

1. Aperte **Salvar**, dê ao arquivo o nome `maquina.net` e aperte **Salvar**.
2. Feche a aba no **×** ao lado do nome. Um arquivo que está aberto não é lido de novo.
3. Aperte **Abrir…** e escolha `maquina.net`. Os números, as unidades e os limites voltam.

![O arquivo salvo, aberto de novo: Carga de 0 a 100 kW e Temperatura de 0 a 200 °C](../assets/tutorials/numbers-5-pt/light/8-reopened.png#only-light)
![O arquivo salvo, aberto de novo: Carga de 0 a 100 kW e Temperatura de 0 a 200 °C](../assets/tutorials/numbers-5-pt/dark/8-reopened.png#only-dark)

`.net` e `.xml` guardam os números e as distribuições; nem todo formato guarda.

## Depois

[Os outros tutoriais](../tutorials/index.md), e [o mesmo tipo de modelo em Java](nos-numericos-api.md).
