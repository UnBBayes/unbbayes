# Faça uma pergunta a uma rede da galeria pelo Claude

A galeria do UnBBayes reúne redes bayesianas reais da literatura. Com o [servidor MCP](guia-mcp.md) conectado,
um assistente de IA abre uma delas, lança o que você sabe e cita a probabilidade que o UnBBayes calcula, em vez de
chutar. Esta página mostra uma pergunta sobre uma rede da galeria, das chamadas do assistente até a conferência do
número. Leva cinco minutos para repetir com o servidor [instalado](tutorial-mcp.md).

*In English: [Ask a gallery network a question](../tutorials/mcp-gallery.md).*

## A rede e a pergunta

**Insurance** é uma rede de 27 nós sobre quem pede um seguro de carro: idade, habilidade ao volante, o carro,
acidentes e o que custam. É o arquivo `examples/gallery/bnlearn/insurance.net` (Binder, Koller, Russell e
Kanazawa, 1997, pelo repositório bnlearn; o `README.md` da galeria traz a atribuição).

> Um motorista adolescente acabou de sofrer um acidente grave. Qual a chance de o conserto do próprio carro
> custar US$ 10.000 ou mais?

A evidência é `Age = Adolescent` e `Accident = Severe`. A resposta é a soma dos três estados de `ThisCarCost` a
partir de US$ 10.000: `TenThou`, `HundredThou` e `Million`.

## No Claude Code

Aponte o servidor para a pasta da galeria e pergunte:

```sh
claude mcp add unbbayes -- ~/Applications/unbbayes-mcp/unbbayes-mcp --read-only --root <sua cópia de examples/gallery/bnlearn>
```

Esta é uma execução real, feita em inglês (o Claude Code sem as próprias ferramentas, de modo que o servidor é o único
caminho até um número). A tabela resume o que o assistente leu do resultado da ferramenta `query`:

| Estado de `ThisCarCost` | UnBBayes | pgmpy 1.1.2 |
|---|---|---|
| Thousand (abaixo de US$ 10 mil) | 7,10% | 7,10% |
| TenThou | 69,47% | 69,47% |
| HundredThou | 23,21% | 23,21% |
| Million | 0,22% | 0,22% |

As chamadas foram `open_network` (`{"path": "insurance.net"}`) e `query` (alvo `ThisCarCost`, evidência
`Age = Adolescent`, `Accident = Severe`). O assistente respondeu **92,9%**: a soma de `TenThou`, `HundredThou` e
`Million`. A transcrição completa, em inglês, está na [versão em inglês](../tutorials/mcp-gallery.md#in-claude-code).

## No Claude Desktop

A mesma pergunta no Claude Desktop, com a extensão do UnBBayes 1.2.2 instalada de um download novo e sem cópia do `insurance.net` na pasta de redes: a extensão traz as redes da galeria, então o Claude abre a rede pelo nome e responde cerca de 92,9%, com os mesmos quatro números.

![O Claude Desktop responde a pergunta do Insurance com o UnBBayes: cerca de 92,9% e as quatro probabilidades de ThisCarCost](../assets/mcp-gallery/claude-desktop-insurance.png)

(A versão 1.2.1 exigia copiar o arquivo para a pasta de redes antes.)

## O número está certo?

Duas conferências, ambas reproduzíveis:

1. **O motor contra outro independente.** `python3 mcp/eval/demo_gallery.py` faz as mesmas três chamadas sem modelo
   e compara cada estado com marginais de referência que o pgmpy 1.1.2 calculou na cópia BIF da rede do bnlearn
   (eliminação exata de variáveis; o UnBBayes lê a cópia `.net` e usa uma árvore de junção). Os quatro estados
   concordam até a quarta casa, e a soma dá **92,90%** nos dois.
2. **O assistente contra o motor.** A resposta cita 92,9%, o número do motor. Um modelo ainda pode citar errado um
   resultado, então olhe o resultado da ferramenta. `python3 mcp/eval/demo_gallery_claude_code.py` repete a execução
   e falha se a resposta não citar o número do motor.

O que o número não é: uma previsão sobre um motorista real. Ele decorre das tabelas da rede, que vêm da literatura, e
de uma única suposição da pergunta (o motorista é adolescente e sofreu um acidente grave, nada mais é sabido).
