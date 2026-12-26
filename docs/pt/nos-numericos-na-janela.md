# Montar uma rede com um número

Você monta uma pequena rede sobre uma máquina: a carga e a temperatura dela são números, não estados. Você diz como a temperatura
depende da carga e de um defeito, põe um alarme em 90 °C e pergunta o que significa uma leitura de 88 °C. Leva uns quinze minutos.

*In English: [Build a network with a number in it](../tutorials/numeric-nodes.md).
Em código Java: [Perguntar sobre um número com a API](nos-numericos-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md), versão 4.53.0 ou mais nova, e leia
[Sua primeira rede bayesiana](primeira-rede.md): esta página usa os mesmos botões. Não há plug-in para instalar.
[Nós numéricos](nos-numericos.md) é o guia de tudo o que eles fazem. Os nomes de menus e botões abaixo são os da interface em português.

## A história

Uma máquina trabalha com uma **carga**, em geral perto de 60 kW. Quanto mais carga, mais ela esquenta. Uma em cada dez máquinas tem um
**defeito**, e então fica quente com qualquer carga. Um **alarme** dispara a partir de 90 °C.

| Nó | Valores | O que se sabe |
|---|---|---|
| Carga | um número, de 0 a 100 kW | em torno de 60, desvio padrão 15 |
| Defeito | sim, não | 10 % das máquinas |
| Temperatura | um número, de 0 a 200 °C | com defeito: em torno de 95, desvio padrão 10. Senão, 40 mais metade da carga, desvio padrão 5 |
| Alarme | ligado, desligado | ligado de 90 °C para cima |

## 1. Faça de Carga um número

1. Escolha **Arquivo > Novo... > BN**. Uma rede vazia abre no modo de edição.
2. Clique em **Inserir variável de probabilidade** na barra de ferramentas e depois na área de desenho.
3. Digite `Carga` em **Nome** e tecle **Enter**.
4. Ao lado do nome, em **Valores**, escolha **Um número**. A aba **Distribuição** fica agora no lugar de **Tabela**, e o nó já funciona:
   ele vai de 0 a 100, com uma distribuição normal de média 50 e desvio padrão 20. Uma frase diz que estes são números iniciais.
5. Digite `kW` em **Unidade**, `60` em **Média** e `15` em **Desvio**.

Cada campo passa a valer quando você sai dele ou tecla **Enter**. Não há nada para confirmar, e **Desfazer** volta uma mudança. Abaixo dos
campos você lê o que o desvio padrão significa aqui:

> Desvio 15: cerca de 2 em cada 3 valores ficam entre 45 e 75.

A linha de cima diz *✓ Mantida entre 0 e 100 kW*: nenhum valor fica fora do mínimo e do máximo.

!!! failure "Lacuna: figura 1"
    Carga com a distribuição e a curva.

## 2. Acrescente Defeito

Defeito é um nó comum, com estados.

1. Insira outro nó e dê a ele o nome `Defeito`.
2. Na primeira coluna da tabela, dê um duplo clique em `false`, digite `sim` e tecle **Enter**. Do mesmo modo, troque `true` por `não`.
3. Digite `0,1` para **sim** e `0,9` para **não**.

## 3. Faça de Temperatura um número que depende dos dois

1. Insira um terceiro nó, dê a ele o nome `Temperatura` e escolha **Um número**.
2. Digite `200` em **Máximo** e `°C` em **Unidade**. A média passa a 100 e o desvio a 40, porque ainda são os números iniciais.
3. Clique em **Inserir Arco** e arraste de `Defeito` até `Temperatura`, e depois de `Carga` até `Temperatura`.
4. Selecione `Temperatura`. Abaixo da distribuição está escrito *Ainda não são usados: Defeito, Carga.* Os arcos existem, mas a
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

A frase *Ainda não são usados* sumiu. A figura ao lado das linhas tem uma curva para cada uma: **Senão** em 70 e **Defeito = sim** em 95.
Uma fórmula não tem uma curva só, por isso a figura usa a carga média e diz isso: *quando Carga é 60 kW*.

!!! failure "Lacuna: figura 2"
    As duas linhas e as duas curvas.

**Experimente um erro.** Troque `Carga` por `Crga` e saia do campo. O seu texto fica, com um contorno, e a linha de cima diz *Um nome na
fórmula é desconhecido.* A rede continua com a última fórmula que estava certa. Clique em **Usar Carga**, e tudo volta ao normal.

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

!!! failure "Lacuna: espera a parte E2 de #2804"
    Inserir `Alarme` com os estados `ligado` e `desligado`, traçar o arco a partir de Temperatura, escolher **Por limites** e pôr o limite
    em 90: abaixo dele *desligado*, de 90 °C para cima *ligado*. Com uma figura.

## 8. Pergunte

!!! failure "Lacuna: espera as partes A1 e A2 de #4031"
    Compilar e ler a média e *9 de cada 10 casos* de Temperatura. Depois, duas perguntas: a temperatura é 88 °C; e ela é 88 °C com uma
    carga de 60 kW. A segunda resposta é exata, e a conta é conferida aqui à mão. A página também diz o que ≈ significa na primeira. Com
    figuras.

## 9. Salve

Escolha **Arquivo > Salvar como...** e digite `maquina.net`. `.net` e `.xml` guardam os números e as distribuições.
[Arquivos](nos-numericos.md#arquivos) diz o que um UnBBayes mais antigo faz com um arquivo assim.

## Próximos passos

- [Nós numéricos](nos-numericos.md): tudo o que uma linha pode dizer, como a resposta é calculada e o que não é possível.
- [Perguntar sobre um número com a API](nos-numericos-api.md): um modelo parecido, num programa Java.
