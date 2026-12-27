# Experimentar redes lógicas de Markov

Uma rede lógica de Markov (MLN, *Markov logic network*) é um conjunto de fórmulas lógicas, cada uma com um
peso: quanto maior o peso, menos provável é um mundo que viola a fórmula. O plug-in MLN abre uma rede dessas,
com suas evidências e perguntas, numa janela do UnBBayes, e roda o [Tuffy](https://github.com/HazyResearch/tuffy)
sobre ela. Aqui você carrega o exemplo clássico dos *fumantes*, examina seus predicados, fórmulas e evidências,
prepara o banco de dados PostgreSQL de que o Tuffy precisa, roda a inferência e compara as respostas do Tuffy com
as exatas. Carregar leva uns cinco minutos; preparar o PostgreSQL pela primeira vez, uns quinze.

*In English: [Try Markov logic networks](../tutorials/mln.md).
Sem o editor, em código Java: [Ler uma rede lógica de Markov com a API](mln-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md). Os nomes de menus abaixo são os da interface em
português; entre parênteses, os da interface em inglês. A janela do plug-in MLN também segue o idioma do
UnBBayes.

!!! warning "Experimental"
    O plug-in MLN é experimental: funciona só em parte. A inferência
    (**Inferir**) precisa de um servidor de banco de dados PostgreSQL ([passo 3](#3-prepare-o-postgresql-uma-vez)),
    e as respostas do Tuffy são estimativas grosseiras que mudam a cada execução
    ([passo 5](#5-confira-as-respostas)); veja [Problemas conhecidos](#problemas-conhecidos).

<!-- tutorial-test: unbbayes.docs.MlnPageTest -->
<!-- The test loads the same three files into the MLN window's panel, reads the tree it builds, and checks the
     branches, predicates and formulas tables of this page and of docs/tutorials/mln.md (#503, #443). -->

!!! success "Verificado por um teste"
    Os predicados, fórmulas, pesos e contagens desta página são lidos do exemplo a cada build por
    [`MlnPageTest`](../../modules/unbbayes.prs.mln/src/test/java/unbbayes/docs/MlnPageTest.java), do mesmo jeito
    que a janela do MLN os lê: os números que você vê são os que o UnBBayes mostra. As probabilidades exatas do
    passo 5 são calculadas pelo mesmo teste, e os números do Tuffy são conferidos com dez execuções gravadas do
    **Inferir**
    ([`mln-smoke-infer-runs.txt`](../../modules/unbbayes.prs.mln/src/test/resources/unbbayes/docs/mln-smoke-infer-runs.txt)),
    então o build não precisa de banco de dados.

## Instale o plug-in MLN

Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.prs.mln-<versão>-dist.zip` e descompacte-o na pasta `plugins/` da sua pasta do UnBBayes. Abra o
UnBBayes a partir da pasta dele (entre nela com `cd` e execute o UnBBayes; veja
[Problemas conhecidos](#problemas-conhecidos)). O menu **Ferramentas** (*Tools*) passa a ter **MLN**.

## O exemplo

A pasta do plug-in tem exemplos em `samples/` (`plugins/unbbayes.prs.mln-<versão>/samples/` na sua pasta do
UnBBayes, [`modules/unbbayes.prs.mln/samples/`](../../modules/unbbayes.prs.mln/samples/) no código-fonte).
Esta página usa `samples/smoke`, três arquivos de texto:

- `prog.mln`, o programa: os predicados e as fórmulas com pesos. *Fumar causa câncer* e *amigos fumam igual*
  estão escritas como cláusulas, em que `!` é *não* e `v` é *ou*: `!Smokes(a1) v Cancer(a1)` se lê "a1 não fuma,
  ou a1 tem câncer".
- `evidence.db`, o que se sabe: quem é amigo de quem, e quem fuma.
- `query.db`, a pergunta: `Smokes`, para as pessoas cujo hábito de fumar não se conhece.

## 1. Abra a janela do MLN

Escolha **Ferramentas > MLN** (*Tools > MLN*). Abre-se a janela **MLN**: à esquerda, os arquivos e uma árvore com o
que eles contêm; à direita, o tipo de inferência, o botão **Inferir** (*Infer*) e três abas, **Inferência**
(*Inference*), **MLN** (o texto do programa) e **Parâmetros** (*Parameters*: as configurações do Tuffy, cada uma
com uma dica).

![A janela MLN vazia: Arquivo MLN, Arquivo de evidências e Arquivo de consultas, cada um com botões Abrir e Salvar; Tipo de inferência Dual e o botão Inferir desabilitado](../assets/tutorials/mln-pt/light/01-window.png#only-light)
![A janela MLN vazia: Arquivo MLN, Arquivo de evidências e Arquivo de consultas, cada um com botões Abrir e Salvar; Tipo de inferência Dual e o botão Inferir desabilitado](../assets/tutorials/mln-pt/dark/01-window.png#only-dark)

## 2. Carregue o exemplo

1. Ao lado de **Arquivo MLN** (*MLN file*), clique em **Abrir** (*Load*) e abra `samples/smoke/prog.mln`.
2. Ao lado de **Arquivo de evidências** (*Evidence file*), clique em **Abrir** e abra `samples/smoke/evidence.db`.
3. Ao lado de **Arquivo de consultas** (*Query file*), clique em **Abrir** e abra `samples/smoke/query.db`. O
   botão **Inferir** fica habilitado.
4. A aba **Modelo** (*Model*), à esquerda, lista o que os arquivos contêm (a aba **Texto**, ao lado, mostra-os
   como texto). Dê um clique duplo em **Predicados**, **Fórmulas** e **Evidências** para abri-los. Clique na aba
   **MLN**, à direita, para ver o texto do programa.

![O exemplo carregado: a árvore lista 3 predicados, 3 fórmulas e 8 evidências; a aba MLN mostra prog.mln](../assets/tutorials/mln-pt/light/02-loaded.png#only-light)
![O exemplo carregado: a árvore lista 3 predicados, 3 fórmulas e 8 evidências; a aba MLN mostra prog.mln](../assets/tutorials/mln-pt/dark/02-loaded.png#only-dark)

| Ramo | Itens |
|---|---|
| Predicados (*Predicates*) | 3 |
| Fórmulas (*Formulas*) | 3 |
| Evidências (*Evidence*) | 8 |

Os predicados, cada um com o tipo dos seus argumentos. Um `*` marca um predicado de *mundo fechado*: o que as
evidências não dizem é falso.

| Predicado | Neste exemplo |
|---|---|
| `*Friends(person, person)` | só evidência: quem é amigo de quem |
| `Smokes(person)` | conhecido para algumas pessoas, perguntado para as outras |
| `Cancer(person)` | fora das evidências |

As fórmulas, com seus pesos:

| Peso | Fórmula | Significado |
|---|---|---|
| 0,5 | `!Smokes(a1) v Cancer(a1)` | fumar causa câncer |
| 0,4 | `!Friends(a1,a2) v !Smokes(a1) v Smokes(a2)` | o amigo de um fumante fuma |
| 0,4 | `!Friends(a1,a2) v !Smokes(a2) v Smokes(a1)` | e vice-versa |

As evidências dizem que Anna é amiga de Bob, Edward e Frank, Edward de Frank, e Gary de Helen mas não de Frank;
Anna e Edward fumam. A pergunta é se os outros fumam: Bob e Frank são amigos de fumantes, Gary e Helen não, e as
fórmulas pesam isso.

## 3. Prepare o PostgreSQL (uma vez)

**Inferir** roda o Tuffy, que guarda seu trabalho num banco de dados PostgreSQL. Sem um servidor, **Inferir** só
avisa isso, com o endereço que tentou e o arquivo de configurações a alterar:

![Depois de Inferir sem servidor de banco de dados: "MLN: sem banco de dados. Inferir executa o Tuffy, que precisa de um servidor de banco de dados PostgreSQL. Não foi possível conectar a jdbc:postgresql://localhost:5432/tuffydb como usuário tuffer: Connection to localhost:5432 refused" (a resposta do driver, em inglês), o arquivo de configurações e uma dica para usar o arquivo do usuário](../assets/tutorials/mln-pt/light/03-no-database.png#only-light)
![Depois de Inferir sem servidor de banco de dados: "MLN: sem banco de dados. Inferir executa o Tuffy, que precisa de um servidor de banco de dados PostgreSQL. Não foi possível conectar a jdbc:postgresql://localhost:5432/tuffydb como usuário tuffer: Connection to localhost:5432 refused" (a resposta do driver, em inglês), o arquivo de configurações e uma dica para usar o arquivo do usuário](../assets/tutorials/mln-pt/dark/03-no-database.png#only-dark)

Prepare um servidor no seu próprio computador, só para o Tuffy. Estes comandos foram testados no macOS com o
[Homebrew](https://brew.sh) e o PostgreSQL 17; no Linux, instale o PostgreSQL da sua distribuição e rode os
mesmos comandos `initdb`, `pg_ctl` e `psql`. A pasta de dados aqui é `~/tuffy-db`; qualquer pasta vazia serve.

```sh
brew install postgresql@17
export PATH="$(brew --prefix postgresql@17)/bin:$PATH"
export LC_ALL=en_US.UTF-8   # no macOS o servidor não inicia sem um locale

# um cluster novo: o seu próprio usuário entra neste computador, os outros precisam de senha
initdb -D ~/tuffy-db --auth-local=peer --auth-host=scram-sha-256
pg_ctl -D ~/tuffy-db -l ~/tuffy-db/server.log start

# o usuário e o banco do Tuffy; escolha a sua senha
psql -d postgres -c "CREATE ROLE tuffer LOGIN SUPERUSER PASSWORD 'escolha-uma-senha'" \
    -c "CREATE DATABASE tuffydb OWNER tuffer"
```

Por que essas configurações:

- **Senhas scram-sha-256.** O PostgreSQL guarda as senhas desse jeito por padrão, e `--auth-host=scram-sha-256`
  as pede desse jeito (sem isso, o `initdb` deixa qualquer um no seu computador entrar sem senha). O plug-in entra
  com elas a partir da versão 1.0.6 ([#653](https://github.com/UnBBayes/unbbayes/issues/653)).
- **SUPERUSER.** O Tuffy cria funções na linguagem C no seu banco, o que só um superusuário pode fazer. O
  servidor só escuta no seu próprio computador (`localhost`, o padrão do PostgreSQL).
- **PostgreSQL 14 ou mais novo** precisa do plug-in MLN 1.0.5 ou mais novo
  ([#652](https://github.com/UnBBayes/unbbayes/issues/652)).

Depois diga ao plug-in onde está o servidor. Crie o arquivo `.unbbayes/mln.properties` na sua pasta pessoal
(`~/.unbbayes/mln.properties`), com a senha que você escolheu:

```properties
jdbc=jdbc:postgresql://localhost:5432/tuffydb
user=tuffer
password=escolha-uma-senha
```

O plug-in lê esse arquivo primeiro. Sem ele, lê o `configuration.properties` da sua própria pasta
(`plugins/unbbayes.prs.mln-<versão>/`), que vem sem senha; guardar a sua na pasta pessoal a mantém fora da pasta
do plug-in ([#318](https://github.com/UnBBayes/unbbayes/issues/318)).

Ao terminar, pare o servidor com `pg_ctl -D ~/tuffy-db stop`. Para iniciá-lo de novo depois:

```sh
export PATH="$(brew --prefix postgresql@17)/bin:$PATH"
LC_ALL=en_US.UTF-8 pg_ctl -D ~/tuffy-db -l ~/tuffy-db/server.log start
```

## 4. Inferência

Deixe **Tipo de inferência** (*Inference type*) em **Dual** e clique em **Inferir**. O Tuffy roda duas vezes, e a
aba **Inferência** mostra as duas respostas:

- **MAP Inference**: o *mundo mais provável*, os átomos verdadeiros da atribuição que satisfaz mais peso de
  fórmulas. Aqui: Anna, Bob, Edward e Frank fumam.
- **Marginal**: para cada pessoa em questão, a probabilidade de que fume, estimada por amostras (o MC-SAT do
  Tuffy, 20 amostras por padrão).

![Depois de Inferir com um servidor: a aba Inferência mostra MAP Inference com Smokes de Anna, Bob, Edward e Frank, e Marginal com uma estimativa para Frank e uma para Bob](../assets/tutorials/mln-pt/light/04-infer.png#only-light)
![Depois de Inferir com um servidor: a aba Inferência mostra MAP Inference com Smokes de Anna, Bob, Edward e Frank, e Marginal com uma estimativa para Frank e uma para Bob](../assets/tutorials/mln-pt/dark/04-infer.png#only-dark)

Clique em **Inferir** de novo e as marginais mudam: o Tuffy sorteia amostras, sem semente fixa. Gary e Helen não
aparecem: o Tuffy só trabalha com átomos que alguma fórmula poderia tornar verdadeiros e, sem fumantes entre os
amigos deles, deixa os dois como não fumantes ([#663](https://github.com/UnBBayes/unbbayes/issues/663)).

## 5. Confira as respostas

Este exemplo é pequeno o bastante para o cálculo exato: com Anna e Edward fumantes e `Friends` conhecido, há 10
átomos desconhecidos (`Smokes` de quatro pessoas, `Cancer` de todas as seis), ou seja, 1.024 mundos possíveis. O
peso de cada mundo é *e* elevado à soma dos pesos das fórmulas que ele satisfaz, e uma probabilidade é o peso dos
mundos em que algo vale dividido pelo peso de todos os mundos. O teste desta página faz essa soma.

O mundo mais provável, e quantas de dez execuções gravadas do **Inferir** concordam com ele:

| Pessoa | Mundo mais provável | Execuções que concordam (de 10) |
|---|---|---|
| Anna | fuma (evidência) | 10 |
| Bob | fuma | 9 |
| Edward | fuma (evidência) | 10 |
| Frank | fuma | 10 |
| Gary | não fuma | 10 |
| Helen | não fuma | 10 |

A probabilidade de que cada pessoa em questão fume, exata e nessas dez execuções:

| Pessoa | Exata | Tuffy, menor | Tuffy, maior |
|---|---|---|---|
| Bob | 54,51 % | 30 % | 65 % |
| Frank | 64,13 % | 40 % | 85 % |
| Gary | 43,48 % | não listada | não listada |
| Helen | 43,48 % | não listada | não listada |

Então a resposta MAP acerta na maioria das execuções, e as marginais do Tuffy vêm na ordem certa (Frank, com dois
amigos fumantes, acima de Bob, com um), mas cada execução é só uma estimativa grosseira: 20 amostras não fazem
melhor que uns ±20 pontos. Mais amostras também não eliminam a diferença: o amostrador do Tuffy é só aproximado
([#663](https://github.com/UnBBayes/unbbayes/issues/663)). Gary e Helen, amigos entre si mas de nenhum fumante,
têm um pouco menos chance de fumar que de não fumar (43,48 %): um fumante viola *fumar causa câncer* a menos que
também tenha câncer, então fumar custa peso.

## Problemas conhecidos

- [#663](https://github.com/UnBBayes/unbbayes/issues/663): as respostas do Tuffy são grosseiras: as marginais
  mudam a cada execução e ficam longe das exatas mesmo com muitas amostras; a resposta MAP esquece Bob em cerca de
  uma execução em oito; pessoas que nenhuma fórmula toca não aparecem.
- [#654](https://github.com/UnBBayes/unbbayes/issues/654): no plug-in MLN 1.0.8 e anteriores, o UnBBayes fecha se o
  Tuffy falhar (por exemplo, uma fórmula que usa um predicado não declarado): salve seus outros trabalhos antes de
  **Inferir**. As versões seguintes mostram uma mensagem com o arquivo, a linha e o erro.
- [#509](https://github.com/UnBBayes/unbbayes/issues/509): no plug-in MLN 1.0.8 e anteriores, se o UnBBayes
  não for aberto a partir da pasta dele, **Ferramentas > MLN** e **Arquivo > Abrir** mostram antes *MLN Plugin
  Directory not found! Can't find parameters.txt file.* Clique em **OK**: a janela abre mesmo assim, mas a aba
  **Parâmetros** fica vazia.
- [#318](https://github.com/UnBBayes/unbbayes/issues/318): versões antigas do plug-in traziam
  `configuration.properties` com uma senha de banco de dados; guarde a sua em `~/.unbbayes/mln.properties`.

## Próximos passos

- [Ler uma rede lógica de Markov com a API](mln-api.md): ler o mesmo programa em
  código Java.
- Os outros exemplos em `samples/` (`cse`, `ie`, `class`; veja `samples/USAGE.txt`) são MLNs maiores do projeto
  Alchemy.
