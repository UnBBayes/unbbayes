# Junte o que um especialista sabe com poucos dados

Você sabe o que causa o quê, mas os seus números são palpites. Você também tem uma tabela de casos passados, só que curta.
Esta página junta os dois com o [servidor MCP](guia-mcp.md): os seus arcos ficam, e os dados corrigem os números.

Você precisa do MCP 1.4.0 ou mais novo, com o UnBBayes Learning, que já vem nos arquivos para baixar. Leva cinco minutos com
o servidor [instalado](tutorial-mcp.md).

*In English: [Combine what an expert knows with a small table of data](../tutorials/mcp-expert-data.md).*

## A rede e os dados

O exemplo é inventado: uma pequena empresa de entregas quer saber por que as encomendas atrasam. Coloque os dois arquivos na
sua pasta de redes:

- [expert.net](../assets/mcp-tutorial/expert-data/expert.net): a rede de alguém que conhece a empresa. Cada variável é *no*
  (não) ou *yes* (sim). Os arcos estão certos, mas os números são palpites.
- [deliveries.csv](../assets/mcp-tutorial/expert-data/deliveries.csv): 100 entregas passadas, uma por linha.

Os nomes estão em inglês: tempestade (`Storm`), falta de motorista (`DriverShort`), rota atrasada (`RouteDelayed`), endereço
errado (`WrongAddress`), encomenda atrasada (`ParcelLate`) e reclamação (`Complaint`).

```mermaid
flowchart LR
  Storm --> RouteDelayed
  DriverShort --> RouteDelayed
  RouteDelayed --> ParcelLate
  WrongAddress --> ParcelLate
  ParcelLate --> Complaint
```

## Faça a pergunta

> Use o UnBBayes. Abra expert.net e aprenda os números dela com deliveries.csv. Conte os números que ela tem agora como 10
> entregas. Uma encomenda atrasou em um dia de tempestade: qual a chance de o endereço estar errado?

As chamadas:

```text
[tool] open_network {"path": "expert.net"}
[tool] load_data {"path": "deliveries.csv", "name": "deliveries"}
[tool] fit_cpts {"data": "deliveries", "prior_weight": 10}
[tool] query {"targets": ["WrongAddress"], "evidence": {"ParcelLate": "yes", "Storm": "yes"}}
```

Como o exemplo é inventado, sabemos a resposta certa. A resposta que usa os dois é a que chega mais perto:

| De onde vem a resposta | P(WrongAddress = yes) |
|---|---:|
| Resposta certa | 9,4% <!-- checked -->|
| Só a rede do especialista | 19,7% <!-- checked -->|
| Uma rede aprendida só com as entregas | 27,0% <!-- checked -->|
| **Os dois: os arcos do especialista, com números dos dois** | **14,1%** <!-- checked -->|

O `prior_weight` diz quantos casos valem os números que já estão na rede, em cada linha de cada tabela. Com 10, uma linha
que quase não aparece nos dados, como uma tempestade em um dia com falta de motorista, fica perto do palpite do
especialista. Uma linha com muitos casos segue os dados.

## Quantos dados bastam?

Uma tabela pequena pode dar sorte ou azar. Por isso sorteamos 20 tabelas de cada tamanho e fizemos oito perguntas em cada
uma. A tabela mostra a distância média entre as respostas e as certas, em pontos percentuais. Quanto menor, melhor.

| Entregas | Só o especialista | Só os dados | Os dois |
|---:|---:|---:|---:|
| 50 | 7,5 | 14,2 | **6,9** <!-- checked -->|
| 100 | 7,5 | 7,7 | **5,6** <!-- checked -->|
| 300 | 7,5 | 4,9 | **4,2** <!-- checked -->|
| 1.000 | 7,5 | 2,9 | **2,7** <!-- checked -->|
| 5.000 | 7,5 | 1,2 | **1,2** <!-- checked -->|

- **Com poucos dados, use os dois.** Com 50 entregas, os dados sozinhos erram mais que o especialista.
- **Com muitos dados, os palpites deixam de pesar.** A partir de umas 1.000 entregas, os dois jeitos dão quase no mesmo.
- **Aqui os dados sozinhos tiveram ajuda:** o `learn_network` recebeu a ordem das causas. E, com poucas entregas, às vezes ele
  ficou sem resposta, porque a tabela não tinha nenhum endereço errado, ou nenhuma reclamação. A média deixa essas perguntas de fora.

## Quando dá errado

O `fit_cpts` corrige números, nunca arcos. Imagine que o especialista esqueceu que a falta de motorista atrasa a rota. Nem
5.000 entregas consertam isso:

| Os arcos do especialista, com 5.000 entregas | Erro médio |
|---|---:|
| Todos os arcos estão lá | 1,2 <!-- checked -->|
| Falta um arco | 4,0 <!-- checked -->|

Se você tem muitos dados e duvida dos seus arcos, deixe o `learn_network` procurar por eles, como no
[passo 11 do tutorial](tutorial-mcp.md#11-aprenda-com-dados), e compare. Um `prior_weight` alto com números errados também
piora as respostas; o mesmo passo mostra quanto.

Esses valores são deste exemplo. Em outras redes, a quantidade de dados que basta será outra.

## Rode você mesmo

Um script faz as mesmas chamadas e mostra cada número desta página. Ele precisa de Python 3, de Java 17 ou mais novo, de uma
cópia do [repositório do UnBBayes](https://github.com/UnBBayes/unbbayes) e do servidor baixado e descompactado:

```sh
python3 mcp/eval/demo_expert_data.py --server ~/Applications/unbbayes-mcp
```

!!! success "Conferido por um script"
    O `demo_expert_data.py` roda nos testes automáticos do UnBBayes. Ele falha se uma chamada ou um número desta página, em
    inglês ou em português, for diferente do que as ferramentas devolvem.
