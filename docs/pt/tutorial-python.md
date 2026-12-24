# Use o UnBBayes a partir do Python

Este tutorial leva você do zero a um código Python que abre uma rede bayesiana, informa evidências e
lê crenças exatas calculadas pelo UnBBayes. Depois, monta uma rede pequena do começo. Leva cerca de
quinze minutos. O pacote é um cliente fino: todo número vem do motor do UnBBayes, que roda no
servidor web do UnBBayes no seu computador. O
[README](https://github.com/UnBBayes/unbbayes/blob/main/python/README.md) do pacote é a referência
(em inglês).

*In English: [Use UnBBayes from Python](../tutorials/python.md).*

!!! note "Como as saídas foram feitas"
    Cada saída abaixo foi copiada de uma execução real do pacote 0.1.0, instalado do seu arquivo de
    código-fonte num ambiente novo de Python 3.11, contra o servidor web gerado do mesmo commit.

## 1. O que você precisa

- **Python 3.11 ou mais novo.**
- **Java 21 ou mais novo**, para o servidor. O [Temurin](https://adoptium.net) é uma boa escolha.
  Confira com `java -version`.
- **O servidor web do UnBBayes**, um arquivo jar: baixe `unbbayes-web-1.1.0.jar` da
  [página de versões](https://github.com/UnBBayes/unbbayes/releases). É preciso a versão 1.1.0 ou mais
  nova: ela serve a API REST (`/api/v1`) que o pacote fala.
- **Duas redes para abrir.** Salve
  [`asia.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/asia.net) e
  [`oil-wildcatter.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/oil-wildcatter.net),
  da pasta `examples/` do repositório, ao lado do seu script.

## 2. Instale o pacote

Primeiro confira se o seu Python é 3.11 ou mais novo:

```sh
python3 --version
```

Se for mais antigo (o `python3` que vem com o macOS é 3.9), instale um mais novo, de
[python.org](https://www.python.org/downloads/) ou com `uv python install 3.12`. Com um Python
mais antigo, o pip pode passar minutos procurando antes de desistir.

Depois crie um ambiente virtual com esse Python e ative-o. Dentro dele, `python` e `pip` são esse
Python, então os comandos abaixo usam ele:

```sh
python3.12 -m venv .venv      # ou python3, se python3 --version mostrou 3.11 ou mais novo
source .venv/bin/activate     # Windows: .venv\Scripts\activate
```

O pacote ainda não está no PyPI (isso vem com a versão 0.2.0). Instale-o a partir do repositório:

```sh
pip install "unbbayes[pandas] @ git+https://github.com/UnBBayes/unbbayes@python-v0.1.0#subdirectory=python"
```

O `[pandas]` é opcional: ele traz o pandas, para que os resultados virem tabelas. Sem ele, o pacote
precisa só do [httpx](https://www.python-httpx.org).

Confira:

```sh
python -c "import unbbayes; print(unbbayes.__version__)"
```

Você deve ver `0.1.0`.

## 3. Inicie um servidor e faça uma pergunta

`unbbayes.server.start()` inicia o jar numa porta livre do seu computador, espera até ele ficar pronto
e o encerra no fim do bloco `with`:

```python
import unbbayes

with unbbayes.server.start(jar="unbbayes-web-1.1.0.jar") as server:
    net = unbbayes.open("asia.net", server.client())
    beliefs = net.observe(X="yes").query(["L", "T"])
    print("P(L=yes | X=yes) =", round(beliefs["L"]["yes"], 4))
    print("P(T=yes | X=yes) =", round(beliefs["T"]["yes"], 4))
    print("P(evidence) =", round(beliefs.probability_of_evidence, 4))
    print(beliefs.to_frame().round(4))
    net.delete()
```

```text
P(L=yes | X=yes) = 0.4887
P(T=yes | X=yes) = 0.0924
P(evidence) = 0.1103
  node state  probability
0    L   yes       0.4887
1    L    no       0.5113
2    T   yes       0.0924
3    T    no       0.9076
```

O que aconteceu:

- `unbbayes.open` enviou `asia.net` ao servidor, que agora guarda a rede. `net` é um identificador
  dela.
- `observe(X="yes")` informou o achado "o raio X deu positivo". `query` pediu as crenças de `L` (câncer
  de pulmão) e `T` (tuberculose) dada essa evidência. São os números publicados da rede Asia.
- `beliefs` é um dict comum, `{nó: {estado: probabilidade}}`, com `probability_of_evidence` a mais.
  `to_frame()` o transforma numa tabela do pandas (precisa do extra `[pandas]`).
- `net.delete()` removeu a rede do servidor. Uma rede que você não remove continua no servidor; um
  servidor que guarda as redes em memória, como este, as esquece ao parar.

!!! tip "Um servidor que já está rodando"
    Se você mesmo roda o servidor (`java -jar unbbayes-web-1.1.0.jar` atende em
    `http://localhost:8080`), defina `UNBBAYES_URL=http://localhost:8080`. Aí `server.start()` não
    inicia nada e usa esse servidor, e `unbbayes.open("asia.net")` funciona sem o argumento do
    cliente. Você também pode definir `UNBBAYES_JAR` com o caminho do jar em vez de passar `jar=`.

## 4. Monte uma rede

A chuva molha a grama. Chove em 20% dos dias. A grama fica molhada em 90% dos dias de chuva e em 10%
dos dias secos. A grama está molhada: qual a chance de ter chovido? Desta vez o servidor fica no ar
nos passos 5 e 6, que continuam com a mesma rede.

```python
server = unbbayes.server.start(jar="unbbayes-web-1.1.0.jar")   # desta vez sem with: fica no ar até server.stop()
rain = unbbayes.new("Rain", server.client())
rain.add_node("Rain", ["yes", "no"]).add_node("Wet", ["yes", "no"]).add_edge("Rain", "Wet")
rain.set_cpt("Rain", [0.2, 0.8])
rain.set_cpt("Wet", [[0.9, 0.1], [0.1, 0.9]])   # uma linha por estado de Rain: yes, depois no
answer = rain.observe(Wet="yes").query("Rain")
print("P(Rain=yes | Wet=yes) =", round(answer["Rain"]["yes"], 4))
```

```text
P(Rain=yes | Wet=yes) = 0.6923
```

Isso é 0,2 × 0,9 / (0,2 × 0,9 + 0,8 × 0,1) = 0,18 / 0,26. Os métodos têm os nomes das ferramentas do
servidor MCP: `add_node`, `add_edge`, `set_cpt`, `observe`, `clear`, `query`, `expected_utilities`,
`describe`. Cada edição devolve a rede, então as edições se encadeiam.

## 5. Qualquer ação, várias de uma vez

A API REST tem mais ações que os métodos acima. `rain.do("nome_da_acao", ...)` roda qualquer uma
delas, e `rain.batch([...])` roda várias como uma só: todas ou nenhuma.

```python
rain.do("rename_node", name="Wet", new_name="WetGrass")
rain.batch([
    {"action": "add_node", "args": {"name": "Sprinkler", "states": ["on", "off"]}},
    {"action": "add_edge", "args": {"from": "Sprinkler", "to": "WetGrass"}},
])
print([node["name"] for node in rain.describe()["nodes"]])
```

```text
['Rain', 'WetGrass', 'Sprinkler']
```

`do` e `batch` usam os nomes de argumento do próprio servidor, que podem diferir dos métodos (o
`parent` e o `child` do método `add_edge` são o `from` e o `to` da ação).
`server.client().actions()` lista cada ação com seus argumentos; um nome errado gera um erro que
lista os certos.

## 6. Tome uma decisão

Uma rede também pode ter decisões e utilidades: um diagrama de influência. `oil-wildcatter.net` é o
clássico do prospector de petróleo: decida se faz um teste sísmico (`Test`, que custa 10) e depois se
perfura (`Drill`); o retorno depende de quanto petróleo há. `expected_utilities()` dá as opções de
cada decisão com a utilidade esperada delas, dada a evidência até ali, ou `None` se a opção é
impossível com essa evidência ou ainda não pode ser calculada. Tome as decisões em ordem e
insira cada escolha como evidência antes de perguntar pela próxima:

```python
oil = unbbayes.open("oil-wildcatter.net", server.client())


def options(decision):
    return {option: round(eu, 2) for option, eu in oil.expected_utilities()[decision].items()}


print("Test:", options("Test"))
oil.observe(Test="yes")
print("Drill, having tested:", options("Drill"))
oil.observe(Seismic="diffuse")
print("Drill, after a diffuse result:", options("Drill"))
oil.delete()
```

```text
Test: {'yes': 22.5, 'no': 20.0}
Drill, having tested: {'yes': 10.0, 'no': -10.0}
Drill, after a diffuse result: {'yes': -40.49, 'no': -10.0}
```

- **Primeiro, teste:** testar vale 22,5, contra 20 sem o teste.
- **Depois de testar,** perfurar vale 10 antes de saber o resultado; não perfurar perde os 10 do teste.
- **Com um resultado difuso,** não perfure: parar perde só os 10 do teste, enquanto perfurar espera
  -40,49.

Antes de inserir `Test`, os números de `Drill` são os de perfurar sem teste (20 contra 0): uma decisão
anterior sem evidência conta como não tomada. Por isso o passo insere `Test="yes"` primeiro.

## 7. Quando algo está errado

Os erros são `unbbayes.UnBBayesError`, com o código, a mensagem e uma dica do servidor. Depois, a
rede e o servidor terminaram:

```python
from unbbayes import UnBBayesError

try:
    rain.observe(Grass="wet")
except UnBBayesError as e:
    print(e.code, "|", e.message, "|", e.hint)

rain.delete()   # pronto: remova a rede e encerre o servidor
server.stop()
```

```text
unknown_node | no node named Grass | The nodes are [Rain, WetGrass, Sprinkler].
```

As mensagens do servidor vêm em inglês. Se o servidor estiver ocupado (`429` ou `503`) ou a conexão
cair, o pacote tenta de novo sozinho. Cada edição leva uma `Idempotency-Key`, então uma edição repetida
é aplicada uma vez só. Criar ou enviar uma rede não leva chave, então depois de um tempo esgotado ela
não é enviada de novo: pode ter dado certo.

## Limites conhecidos da 0.1.0

- **Ainda não há pacote no PyPI:** instale a partir do repositório (passo 2). `pip install unbbayes`
  vem com a 0.2.0.
- **Sem servidor embutido:** você precisa do Java e do jar do servidor web, ou de um servidor rodando.
- **Servidor local, sem login:** o pacote fala com um servidor sem contas (`auth.mode=off`), no seu
  computador ou na integração contínua. Chaves de API vêm depois, com o login do servidor web.

## Próximos passos

- O [README](https://github.com/UnBBayes/unbbayes/blob/main/python/README.md) do pacote: cada método e
  configuração.
- [Peça ao Claude probabilidades exatas com o UnBBayes](tutorial-mcp.md): as mesmas ações, a partir de
  um chat com IA.
- [Sua primeira rede no navegador](tutorial-web.md): o editor do mesmo servidor.
