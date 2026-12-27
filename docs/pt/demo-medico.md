# Demonstração: "meu exame deu positivo" com o servidor MCP

Um exemplo do [servidor MCP](servidor-mcp.md): a pergunta clássica da taxa de base, respondida com
números de estudos publicados. Um modelo que usa o servidor monta uma rede pequena, entra com os
resultados dos exames e cita o que o UnBBayes calcula. Nada é chutado, e cada número tem fonte.

**Apenas informativo, não é um diagnóstico.** Os números vêm de estudos publicados e dependem das
suposições abaixo. Converse com um profissional de saúde sobre o seu resultado. O servidor roda no
seu computador e não envia nada para lugar nenhum.

## A pergunta

> A mamografia de rastreamento de uma mulher deu positiva. Cerca de 1% das mulheres
> rastreadas têm câncer de mama, a mamografia detecta 80% dos cânceres e 9,6% das mulheres sem
> câncer também dão positivo. Qual a chance de ela ter câncer? E se um segundo exame independente
> também desse positivo?

A maioria das pessoas, e no estudo de Eddy (1982) a maioria dos médicos, responde "cerca de 75%".
A resposta certa é cerca de 8%: de 1.000 mulheres, 10 têm câncer e 8 delas dão positivo, mas das
990 sem câncer cerca de 95 também dão positivo. Ou seja, 8 de uns 103 positivos têm câncer.

## A rede

Três nós: `Disease` (yes, no), com uma seta para `Test1` e outra para `Test2` (positive,
negative). A suposição que a resposta declara: **dada a doença, os exames são independentes.** Dois
exames do mesmo corpo podem não ser, o que deixaria a segunda resposta menor. As ferramentas usadas
são `new_network`, `add_node`, `add_edge`, `set_cpt`, `set_evidence` e `query`.

## O que as entradas publicadas dão

| Fonte | Entradas | Resposta publicada | UnBBayes |
|---|---|---|---|
| Eddy (1982), mamografia | 1%, 80%, 9,6% | cerca de 7,7% | 7,8% (41,2% após um segundo positivo; 4,0% com taxa de base de 0,5%, 14,5% com 2%) |
| Gigerenzer et al. (2007) | 1%, 90%, 9% | cerca de 1 em 10 | 9,2% |
| Mamografia digital do BCSC | sensibilidade 86,9%, especificidade 88,9% | sem resposta publicada única | 3,8% com um risco ilustrativo de 0,5%, 7,3% com 1% |
| Testes rápidos de antígeno, Cochrane (2025) | sensibilidade 55,0%, especificidade 99,5% | cerca de 60% dos positivos são falsos com taxa de base de 0,5% | 64,4% falsos |

Os números publicados são arredondados, então a demonstração confere cada um dentro do
arredondamento da fonte. As taxas de base do BCSC e da Cochrane são ilustrativas: use a taxa da sua
faixa etária (por exemplo do NCI/SEER) ao perguntar. A demonstração mostra o quanto a resposta
muda com a taxa de base, e que um resultado positivo está longe de ser um diagnóstico quando a
doença é rara.

## No Claude Desktop

Esta é a mesma pergunta feita no Claude Desktop com a extensão do UnBBayes, depois de pedir ao Claude que usasse
o UnBBayes. "Used UnBBayes" é a linha a procurar. Sem esse pedido, o Claude pode responder com a própria conta
e sem chamar ferramenta; veja o [tutorial](tutorial-mcp.md#7-garanta-que-o-claude-use-o-unbbayes) para tornar
isso confiável.

![Claude Desktop respondendo à pergunta das duas mamografias com o UnBBayes: 7,76% após um teste positivo, 41,2% após dois](../assets/mcp-tutorial/claude-desktop/mammogram-with-unbbayes.png)

## Rode você mesmo

Precisa de um JDK 21 ou mais novo e do servidor compilado (`mvn -q -DskipTests package` em `mcp/`;
veja o [guia em inglês](../developer/mcp-server.md)). A partir da raiz do repositório:

```sh
python3 mcp/eval/demo_medical.py
```

O script monta cada rede pelas ferramentas MCP, imprime a tabela acima com a fonte de cada entrada
e confere cada resposta com a regra de Bayes escrita à mão e com o número publicado. Ele termina
com erro se alguma conferência falhar. O relatório de uma execução está em
[`demo-medical-scripted.md`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/results/demo-medical-scripted.md)
e a transcrição de um modelo fazendo o mesmo com e sem o servidor está em
[`demo-medical.md`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/results/demo-medical.md).
O teste `MedicalDemoTest` roda os mesmos casos na compilação.

## Limites

- A procedência no relatório é escrita pelo script. Uma ferramenta que guarda a fonte de cada
  entrada das tabelas está planejada (projeto, §6.3).
- Supomos os exames independentes dada a doença; dá para editar a rede e dizer o contrário.
- O que um modelo escreve no chat são palavras dele em volta desses números: confira se ele cita a
  saída da ferramenta, mostra as fontes e recomenda procurar um profissional de saúde.
