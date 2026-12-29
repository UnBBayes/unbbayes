# Aprender uma MTheory dos seus dados na janela do UnBBayes

<!-- #3025. Figuras e números: tools/docs-screenshots/MebnLearningOwnData.java, que aperta os botões da própria janela com os dados de
     python/mebn-learning/examples/flights. O python/mebn-learning/tests/test_tutorial_own_data.py compara os números desta página, e os da inglesa, com uma execução do programa.
     Parte 7: tools/docs-screenshots/MebnLearningMostCommon.java, com python/mebn-learning/examples/towns. -->

Você tem tabelas que apontam umas para as outras, como voos, os aviões que os fizeram e o clima na hora da partida. Este
tutorial aprende uma **MTheory** com essas tabelas: um modelo probabilístico de todas elas juntas, que o UnBBayes abre e
usa para responder perguntas. Você não precisa de um modelo para começar, nem precisa conhecer MEBN.

*In English: [Learn an MTheory from your own data in the UnBBayes window](../tutorials/mebn-learning-own-data-window.md).*

A pergunta a que queremos chegar: **um voo vai chegar com 15 minutos de atraso ou mais?**

Você pode fazer o mesmo com comandos: [Aprender uma MTheory dos seus dados, sem janela](mebn-learning-seus-dados.md). Os dois caminhos dão o mesmo
modelo e os mesmos números.

O botão **Ajuda** trouxe você aqui a partir de *Testar o aprendiz*? Essa parte tem uma página própria: [Testar o aprendiz em um modelo que você conhece](mebn-learning-na-janela.md).

## O que você precisa

1. **O UnBBayes** 4.53.0 ou mais novo (mas não 5.0), com o plug-in MEBN [1.26.0](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.26.0) ou mais novo ([Instalar](instalar.md)). Se a pasta
   `plugins` tiver um mais antigo, como `unbbayes.prs.mebn-1.25.0`, descompacte o novo nela e apague a pasta do antigo.
2. **O plug-in MEBN Learning.** Baixe o `unbbayes.learning.mebn-0.5.0-dist.zip` da [página da versão](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-learning-v0.5.0).
   Descompacte-o na pasta `plugins` da sua pasta do UnBBayes e abra o UnBBayes. Se ela já tem uma pasta `unbbayes.learning.mebn-…` de uma versão mais antiga, apague-a antes.
3. **O [uv](https://docs.astral.sh/uv/getting-started/installation/),** um instalador gratuito de programas em Python. Quem aprende é um pequeno
   programa separado, que o UnBBayes instala com ele.
4. **As tabelas do exemplo.** Crie uma pasta chamada `flights` e salve nela estes três arquivos:
   [flights.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/flights/flights.csv),
   [planes.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/flights/planes.csv) e
   [weather.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/flights/weather.csv).
   Se o navegador mostrar o texto em vez de salvar, use *Salvar página como* e mantenha o nome.

Os dados são reais: voos que saíram dos três aeroportos de Nova York em 2013.

| Arquivo | Uma linha é | Colunas que vamos usar |
|---|---|---|
| `flights.csv` | um voo | a companhia, o destino, a distância e a hora, e se ele atrasou (`late`) |
| `planes.csv` | um avião | o ano, o fabricante, o modelo, os assentos e os motores |
| `weather.csv` | uma hora num aeroporto | temperatura, umidade, vento, chuva, pressão e visibilidade |

??? info "De onde vêm as tabelas"
    Elas são parte do pacote de R [nycflights13](https://cran.r-project.org/package=nycflights13) 1.0.2 (licença CC0): um voo em
    cada 50, com os aviões e as horas de clima que esses voos citam. Acrescentamos duas colunas aos voos: `id`, um número para
    cada voo, e `late`, que é `yes` quando ele chegou com 15 minutos de atraso ou mais. Nada foi consertado, então as tabelas têm
    as falhas que dados reais têm.

**Para as suas tabelas,** crie uma pasta com um arquivo CSV para cada tipo de coisa, ou use um arquivo SQLite. A
[página com os comandos](mebn-learning-seus-dados.md#1-as-tabelas) diz como os arquivos devem ser.

## Abra a janela

Escolha **Ferramentas > Aprendizado MEBN...**.

![A página inicial: Aprender dos seus dados e Testar o aprendiz](../assets/tutorials/mebn-learning-own-data-pt/light/01-start.png#only-light)
![A página inicial: Aprender dos seus dados e Testar o aprendiz](../assets/tutorials/mebn-learning-own-data-pt/dark/01-start.png#only-dark)

Na primeira vez, um cartão diz que falta o programa que aprende. Clique em **Instalar** e espere o cartão sumir.
Se você tem um programa mais antigo, como o 0.3.1, o cartão diz *O mebn-learning pode ser atualizado*, e o botão é **Atualizar para o 0.5.0**.

**Só quer dar uma olhada?** Clique em **Experimentar tabelas de exemplo**. Ele copia um conjunto pequeno de tabelas para a pasta
`.unbbayes/mebn-learning-examples/vehicles`, na sua pasta pessoal, e as abre: 400 objetos, com as regiões onde estão e os laudos sobre eles. Um programa as
gerou a partir do modelo *Vehicle Identification*. Elas não são os voos deste tutorial, então os seus números vão ser diferentes dos que aparecem abaixo.

Depois clique em **Escolher uma pasta de tabelas…** e escolha a sua pasta `flights`. Seis passos aparecem à esquerda. Vamos segui-los em ordem.

## 1. Dados: confira as tabelas

### O que identifica uma linha, e o que aponta para onde

Os arquivos não dizem qual coluna identifica uma linha (a **chave** de uma tabela), nem quais colunas apontam para outra tabela (as suas
**ligações**). O UnBBayes propõe as duas coisas e pergunta sobre uma tabela de cada vez. Uma chave ou ligação errada dá um modelo errado, então olhe
antes de concordar.

Em **flights**, a chave é `id`. Role a página para baixo para ver as ligações:

![As ligações de flights: tailnum com planes, e origin com time_hour com weather](../assets/tutorials/mebn-learning-own-data-pt/light/02-links.png#only-light)
![As ligações de flights: tailnum com planes, e origin com time_hour com weather](../assets/tutorials/mebn-learning-own-data-pt/dark/02-links.png#only-dark)

- um voo encontra o seu avião pela matrícula, `tailnum`;
- um voo encontra o seu clima por **duas** colunas juntas, o aeroporto e a hora: `origin + time_hour`.

As duas estão certas, então clique em **Usar esta chave**. A chave e as ligações ficam confirmadas. Faça o mesmo com **planes** (chave `tailnum`) e
**weather** (chave `origin` e `time_hour`).

Se uma ligação proposta estivesse errada, você clicaria antes em **Remover**, ao lado dela.

### O que não encaixa

![A página Dados: linhas sem avião, e quem fica de fora](../assets/tutorials/mebn-learning-own-data-pt/light/03-data.png#only-light)
![A página Dados: linhas sem avião, e quem fica de fora](../assets/tutorials/mebn-learning-own-data-pt/dark/03-data.png#only-dark)

Tabelas reais têm falhas, e cada cartão trata de uma delas. A escolha usual já está marcada, e ficamos com todas. Um valor vazio, por exemplo, vira um
valor próprio, *missing* (ausente).

Leia, sim, o cartão da direita, **Quem fica de fora de flights**. Um voo fica de fora quando o seu avião não está em `planes.csv` ou o seu clima não
está em `weather.csv`. Isso nos custa 1.061 dos 6.736 voos: 1.034 não têm avião, e os outros 27 não têm clima. Não são voos quaisquer: 91% deles têm a companhia *other* (outras), que reúne as companhias menores das nossas tabelas. A maioria são voos da Envoy (`MQ`) e
da American (`AA`). Então **este modelo não pode dizer muito sobre a Envoy**. Aqui aceitamos isso e não esquecemos.

Clique em **Continuar para Colunas**.

## 2. Colunas: escolha o que aprender

**Primeiro escolha as datas.** Em **Datas a usar**, escolha `flights.time_hour`. O modelo vai então aprender com os primeiros meses e ser testado nos
meses **seguintes**, como no uso real. Duas tabelas têm datas, e para a nossa pergunta vale a data do próprio voo.

**Depois desmarque o que o modelo não deve usar.** É a decisão mais importante de todas, e só você pode tomá-la. Desmarque **Aprender** nestas
16 colunas:

| Tabela | Desmarque | Por quê |
|---|---|---|
| flights | `dep_time`, `dep_delay`, `arr_time`, `arr_delay`, `air_time` | **Elas entregam a resposta.** Só são conhecidas depois que o avião saiu ou pousou |
| flights | `sched_dep_time`, `minute`, `sched_arr_time`, `flight` | Dizem o mesmo que outra coluna (ficamos com `hour`), ou só numeram algo |
| flights | `month`, `day` | Partes da data. O modelo não pode ter aprendido nada sobre um mês que nunca viu |
| weather | `month`, `day`, `hour` | O mesmo |
| weather | `wind_gust` | Vazia na maior parte: 4.720 de 6.178 linhas |
| planes | `speed` | Quase vazia |

Com as cinco primeiras, o modelo pareceria excelente e seria inútil, porque você quer a resposta antes de o avião sair.

![A página Colunas, com as datas escolhidas e 20 colunas a aprender](../assets/tutorials/mebn-learning-own-data-pt/light/04-columns.png#only-light)
![A página Colunas, com as datas escolhidas e 20 colunas a aprender](../assets/tutorials/mebn-learning-own-data-pt/dark/04-columns.png#only-dark)

Embaixo agora aparece *20 colunas a aprender, de 3 tabelas*. Se o seu número for outro, compare as suas marcas com a tabela acima.

- **A ordem conta:** uma coluna só pode depender das que estão acima dela. `late` é a última, então pode depender de todas as outras. É o que
  queremos. Nas suas tabelas, arraste uma linha para mudá-la de lugar.
- **O modelo trabalha com poucos valores para cada coluna,** não com cada número. A linha embaixo de cada coluna diz quais. Um número é cortado em até três
  grupos, e uma categoria com muitos valores mantém os cinco mais frequentes. Os demais viram *other* (outros).
- **Uma coluna de uma chave começa desmarcada.** Role até as primeiras linhas de `weather`. Embaixo de `origin`, o aeroporto, aparece *Faz parte da chave.
  flights.origin aponta para cá.* Com uma marca ali, os voos também poderiam depender do aeroporto. Aqui a deixamos desmarcada, para que os seus números batam com
  os desta página.

### Uma coluna de números

*Novo na versão 0.5.0. O editor MEBN precisa do plug-in MEBN 1.26.0 ou mais novo para ela.*

Clique na linha `seats`. É um número de assentos, de 2 a 400:

![Colunas: os assentos, em três grupos, e a nota de que o modelo aceita qualquer número](../assets/tutorials/mebn-learning-own-data-pt/light/11-number.png#only-light)
![Colunas: os assentos, em três grupos, e a nota de que o modelo aceita qualquer número](../assets/tutorials/mebn-learning-own-data-pt/dark/11-number.png#only-dark)

- **Quais colunas viram números:** as do tipo *Número* que não têm célula vazia. Uma coluna com poucos números diferentes, como `engines`, é uma *Categoria*. Um número com células vazias, como `year`, fica só com os grupos, porque nenhum número representa *missing*.
- **Os grupos:** até três, cortados para que cada um tenha cerca de um terço das linhas: até 140, 140 a 179 e acima de 179.
- **No modelo salvo, uma coluna assim é um nó numérico.** `planes__seats` recebe o próprio número, como 149. Um segundo nó, `planes__seats_group`, guarda o grupo dele, e o resto do modelo lê esse. Se você só sabe o grupo, informe-o ali.
- **As respostas são as dos grupos.** 149 e 170 dão a mesma resposta, porque o aprendiz olhou só os grupos. Assim o modelo não dá um número médio de assentos, e um número além de tudo o que há nas suas tabelas conta no primeiro ou no último grupo.

Clique em **Aprender**.

## 3. Aprender: espere um pouco

A página mostra o que o programa está fazendo. Num laptop recente leva mais ou menos um minuto. Ele faz duas coisas diferentes:

1. **Ele testa.** Aprende só de janeiro a agosto e prevê os voos de setembro a dezembro.
2. **Ele aprende de novo com o ano inteiro** e grava esse modelo. Os resultados do teste são a melhor estimativa de como ele vai se sair.

Tudo é gravado numa pasta nova ao lado das suas tabelas, aqui `flights-learned`. Os seus arquivos nunca são alterados. No fim, a página seguinte se abre sozinha.

## 4. Qualidade: leia se ele é bom

Leia esta página **antes** de olhar o modelo: um modelo pode parecer sensato e mesmo assim prever mal.

![A página Qualidade: 4 de 5 colunas melhor, e late incerto](../assets/tutorials/mebn-learning-own-data-pt/light/06-quality.png#only-light)
![A página Qualidade: 4 de 5 colunas melhor, e late incerto](../assets/tutorials/mebn-learning-own-data-pt/dark/06-quality.png#only-dark)

O título diz que ele prevê 4 de 5 colunas melhor que as frequências gerais delas. Parece bom. Mas a nossa pergunta é sobre uma coluna, `late`, e o cartão
na cor de aviso é o que importa: **Não confie neste modelo para prever late.**

| Coluna | Meses seguintes | Ganho (faixa de 99%) |
|---|---|---|
| carrier | Melhor | 1,12 (1,07 a 1,16) |
| distance | Melhor | 0,41 (0,38 a 0,45) |
| dest | Melhor | 0,40 (0,35 a 0,46) |
| hour | Melhor | 0,06 (0,03 a 0,09) |
| late | Incerto | 0,00 (−0,01 a 0,02) |

- **O ganho** diz quanto o modelo prevê a coluna melhor do que alguém que só sabe com que frequência cada valor aparece. Zero é igual a isso.
- **A faixa** entre parênteses diz quanta certeza há. Para `late` ela vai de abaixo de zero até acima, então o modelo pode ajudar um pouco ou
  nada. Por isso diz *Incerto*.
- **Melhor não é o mesmo que útil.** O modelo é bom em prever a companhia (`carrier`), porque conhece o fabricante e o modelo do avião. Mas a
  companhia de um voo você sempre sabe, então ninguém precisa dessa previsão.

E se você quisesse escolher os voos que vão atrasar? Role até **Ajudaria a escolher?** e escolha `late` e `yes`:

![Ajudaria a escolher: das 188 linhas que ele pôs no topo, 56 tinham yes](../assets/tutorials/mebn-learning-own-data-pt/light/06-quality-pick.png#only-light)
![Ajudaria a escolher: das 188 linhas que ele pôs no topo, 56 tinham yes](../assets/tutorials/mebn-learning-own-data-pt/dark/06-quality-pick.png#only-dark)

Dos 188 voos que o modelo acha mais prováveis de atrasar, 56 atrasaram. Se você tivesse escolhido 188 ao acaso, seriam cerca de 42.

**Então a resposta à nossa pergunta é: não com estas colunas.** É um resultado de verdade, e comum. Sem o teste nos meses seguintes você não
saberia disso.

O cartão **Sem teste nos meses seguintes** também faz uma pergunta: você vai conhecer o clima quando usar o modelo? Usamos o que foi medido na hora da partida.
Na véspera, você só teria uma previsão.

Clique em **Revisar o modelo**.

## 5. Revisar: veja o que ele encontrou

O modelo tem 33 **arcos**. Um arco diz que uma coluna ajuda a prever outra, e nunca que é a causa. Com tantos, a página se abre como lista. O botão **Figura** os
desenha:

![O modelo aprendido como figura, com o arco de model para carrier selecionado](../assets/tutorials/mebn-learning-own-data-pt/light/07-review-picture.png#only-light)
![O modelo aprendido como figura, com o arco de model para carrier selecionado](../assets/tutorials/mebn-learning-own-data-pt/dark/07-review-picture.png#only-dark)

Selecione um arco para ver o que o apoia. Três que vale a pena olhar:

| Arco | Nas linhas escondidas | Achado de novo | O que significa |
|---|---|---|---|
| model → carrier | ✓ Ajuda | 20 de 20 | Sem ele, os voos dos meses seguintes são previstos pior. O modelo de um avião diz muito sobre a companhia |
| hour → late | ? Incerto | 19 de 20 | O teste não consegue dizer se ele ajuda |
| precip → late | ? Não testado | 7 de 20 | Só o modelo do ano inteiro o tem, não o que foi testado |

**Achado de novo** diz em quantas de 20 metades sorteadas dos dados o mesmo arco apareceu. Um arco achado em 7 de 20 pode ser acaso.

![O arco de hour para late: apoio alto, mas não está claro se ajuda](../assets/tutorials/mebn-learning-own-data-pt/light/07-review-not-clear.png#only-light)
![O arco de hour para late: apoio alto, mas não está claro se ajuda](../assets/tutorials/mebn-learning-own-data-pt/dark/07-review-not-clear.png#only-dark)

A tabela da direita mostra o que o modelo aprendeu. Sem chuva, 13% dos voos até as 10 horas atrasaram, e 33% dos voos depois das 16 horas. Isso faz sentido, e
o arco da chuva também. Mas a página diz que **só o apoio alto não basta**, e tem razão: o teste não confirmou.

Abaixo dos arcos, a página diz *O valor mais comum não foi tentado em todas as ligações. Mostrar onde* Clique ali para ver o motivo: aqui um voo tem até 12 outros voos do mesmo avião, demais para uma
tabela com um lugar para cada um. A [parte 7](#7-quando-importa-a-maioria-das-linhas) mostra para que serve esse valor.

![Revisar: a ligação em que o valor mais comum não foi tentado, e por quê](../assets/tutorials/mebn-learning-own-data-pt/light/07-review-not-tried.png#only-light)
![Revisar: a ligação em que o valor mais comum não foi tentado, e por quê](../assets/tutorials/mebn-learning-own-data-pt/dark/07-review-not-tried.png#only-dark)

**Salvar como…** grava o modelo num arquivo `.ubf`, e **Abrir no editor MEBN** o abre no editor do UnBBayes. A [parte 9](#9-leve-as-suas-linhas-para-o-editor-mebn) mostra como levar as suas linhas junto.

??? tip "Remover um arco que não faz sentido"
    O teste não sabe dizer se um arco faz sentido. Só você sabe. *humid → hour* recebeu um ✓, porque a noite e a manhã têm umidades diferentes. Mas não é
    o clima que faz a tabela de horários.

    Para tirar um arco assim, selecione-o, clique em **Remover este arco** e depois em **Aprender de novo**. Três coisas a saber:

    - Outro arco pode tomar o lugar dele, então olhe a lista de novo. Aqui é *dewp → hour*.
    - Você pode abrir mão de uma previsão por um modelo que faz mais sentido para você. Aqui, `hour` também passa a *Incerto*. A decisão é sua.
    - **O teste não é mais justo,** porque você já tinha visto o resultado. A página Qualidade então diz *Teste, usado 2 vezes neste computador*. Se você
      muda até o resultado ficar bom, ajustou o modelo ao teste.

    A primeira execução fica como está. As duas aparecem na página inicial, em **Recentes**.

Clique em **Fazer uma pergunta**.

## 6. Pergunte sobre um voo

O voo 33401 deveria sair do JFK às 18h20 de um dia de outubro, e nenhuma chuva foi registrada nessa hora. Escolha a coluna `late`, digite `33401` em `id`, tecle
Enter e clique em **Perguntar**:

![Perguntar: o voo 33401 atrasa com 33,5%](../assets/tutorials/mebn-learning-own-data-pt/light/08-ask.png#only-light)
![Perguntar: o voo 33401 atrasa com 33,5%](../assets/tutorials/mebn-learning-own-data-pt/dark/08-ask.png#only-dark)

O modelo dá a ele 33,5% de chance de atrasar. Antes de saber qualquer coisa sobre o voo, eram 24,8%.

Agora pergunte o mesmo sobre o voo `287351`. Ele deveria sair do JFK às 18h de um dia de agosto, e chovia. A chance agora é 65,8%.

- **O que se sabe** vem das suas tabelas. Aqui só contam a hora e a chuva. Os valores em cinza não podem mudar a resposta.
- **Experimente um "e se":** mude um valor, ou desmarque-o, e clique em **Perguntar** outra vez.
- **Até onde confiar** diz que os dois voos estão entre as linhas com que o modelo aprendeu, então isto não é um teste.

Os dois voos de fato atrasaram. Uma chance de 33,5% não quer dizer *no horário*: quer dizer um em cada três. E *Calculada exatamente* fala da conta, não do
modelo. O cartão do alto repete o que a Qualidade disse sobre `late`.

**Escreva qualquer número.** *Novo na versão 0.5.0.* Numa coluna de números, você pode escrever um número seu em **Valor**. O modelo acha o grupo dele e responde por esse grupo. Aqui, o voo `1` recebeu a temperatura 120:

![Perguntar: a temperatura 120, maior que todas as que o modelo viu, conta como acima de 66,92](../assets/tutorials/mebn-learning-own-data-pt/light/13-ask-number.png#only-light)
![Perguntar: a temperatura 120, maior que todas as que o modelo viu, conta como acima de 66,92](../assets/tutorials/mebn-learning-own-data-pt/dark/13-ask-number.png#only-dark)

A janela diz que 120 é mais que qualquer temperatura com que o modelo aprendeu (10,94 a 100,04), e o conta como *acima de 66,92*. **Voltar às minhas tabelas** desfaz o que você mudou. A resposta continua em 86,1% aqui: o valor de `temp` está em cinza, então essa coluna não pode mudar esta resposta.

## 7. Quando importa a maioria das linhas

*Novo na versão 0.4.0.*

Um avião tem um fabricante só. Mas uma cidade tem muitas casas, e então "a cor das casas" não é um valor só. O aprendiz tem dois modos de olhar para elas: se **ao menos uma**
casa é azul, e qual é a cor **mais comum**. Um exemplo pequeno mostra a diferença. Crie uma pasta chamada `towns` e salve nela estes dois arquivos:
[town.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/towns/town.csv) (as cidades) e
[house.csv](https://raw.githubusercontent.com/UnBBayes/unbbayes/mebn-learning-v0.5.0/python/mebn-learning/examples/towns/house.csv) (as casas). Eles foram inventados, por isso conhecemos a regra: no clima frio (`cold`), o estilo da cidade
(`style`) é a cor (`paint`) que a maioria das casas tem. No quente (`hot`), é branco (`white`).

1. Clique em **Página inicial** e abra a pasta `towns` em **Aprender dos seus dados**. Duas tabelas precisam de uma chave. Clique em **Usar esta chave** nas duas: `id` está certo, e a ligação de `house` para `town` também.
2. Em **Colunas**, arraste `paint` para o alto. Uma coluna só pode depender das que estão acima dela, e aqui a cor das casas vem antes do estilo da cidade.
3. Clique em **Configurações do aprendizado…**. *Tentar também o valor mais comum das linhas ligadas* já está marcado. Clique em **Cancelar** e depois em **Aprender**.

![As configurações, com o valor mais comum das linhas ligadas marcado](../assets/tutorials/mebn-learning-own-data-pt/light/09-settings.png#only-light)
![As configurações, com o valor mais comum das linhas ligadas marcado](../assets/tutorials/mebn-learning-own-data-pt/dark/09-settings.png#only-dark)

Em **Revisar**, selecione o arco de `paint` para `style`:

![Revisar: o estilo de uma cidade para cada cor mais comum das suas casas](../assets/tutorials/mebn-learning-own-data-pt/light/10-most-common.png#only-light)
![Revisar: o estilo de uma cidade para cada cor mais comum das suas casas](../assets/tutorials/mebn-learning-own-data-pt/dark/10-most-common.png#only-dark)

- **O sinal *+ comum*** diz que este arco usa o valor mais comum de muitas linhas. Um arco que pergunta por *ao menos uma* tem o sinal *≥1*.
- **A tabela tem uma linha para cada cor mais comum.** Numa cidade fria em que a maioria das casas é vermelha (`red`), o estilo é `red` com 94%.
- **A última linha é para uma cidade sem casas.** Estes dados não têm nenhuma, então o modelo não sabe nada sobre elas: 0 casos, e 33% para cada estilo.
- **Se duas cores são igualmente comuns, vale a primeira da tabela.** Em **Perguntar**, escolha `style` e digite `t12`: a cidade tem três casas azuis (`blue`), três brancas e uma vermelha. O modelo usa o azul e diz *blue, 99,8%*.

**Bastaria *ao menos uma*?** Volte a **Colunas**, desmarque a caixa em **Configurações do aprendizado…** e aprenda de novo. O modelo agora pergunta se ao menos uma casa é azul. Quando uma é, uma cidade fria é `blue` com só 69%. Em **Qualidade**, o ganho de
`style` cai de 0,83 para 0,44.

As suas próprias tabelas raramente vêm com uma regra conhecida. Então compare em **Qualidade**, e não espere diferença quando o valor mais comum não importa, como nos nossos voos.

!!! note "Você aprendeu com uma versão anterior?"
    Um modelo novo das mesmas tabelas pode ser diferente do que a versão 0.3 aprendeu, porque o aprendiz agora tem mais opções. Um modelo que você salvou fica como está. Para aprender como antes, desmarque
    *Tentar também o valor mais comum das linhas ligadas*.

!!! note "Quando você abre um modelo assim no editor MEBN"
    - **Ele precisa do plug-in MEBN 1.25.0 ou mais novo.** A versão 1.24.0 abre o arquivo, mas uma pergunta termina com *'if' or '[' expected, but found 'l'*. Nesse caso, atualize o plug-in. Se você der o arquivo a outra pessoa, avise também: *Revisar* diz isso ao lado de **Salvar como…**, e o `report.md` também.
    - **Você pode acrescentar casas a uma cidade, até um limite.** Com 3 cores, o aprendiz usa o valor mais comum para até 11 casas numa cidade. Com algumas a mais, o UnBBayes talvez ainda responda, e certo. Com muitas
      a mais, ele diz logo que a tabela teria células demais (*would have … cells*), e não dá resposta.

## 8. Quando você tem poucos dados: o prior

*Novidade da versão 0.5.0.*

Com poucas linhas, uma tabela tem células com quase nenhum caso. O **prior** decide como o aprendiz as preenche e, por isso, também quais ligações ele aceita. Você o escolhe em **Colunas**, em **Configurações do aprendizado…** ([imagem](#7-quando-importa-a-maioria-das-linhas)):

- **BDeu1 (usual):** mais cauteloso com poucas linhas. Pode deixar de encontrar uma ligação que existe de verdade.
- **CELL1:** muitas vezes aceita uma ligação com menos linhas. Assim pode encontrar mais das ligações reais quando há poucos dados, mas também pode aceitar uma ligação que não existe.

**Várias linhas para cada pessoa, cliente ou paciente? Fique com BDeu1.** O aprendiz conta cada linha como uma evidência separada, embora as linhas de uma mesma pessoa sejam parecidas. `CELL1` pode então
tomar por influência real algo que só distingue as pessoas da sua tabela, como a cor favorita. Para pessoas novas, o modelo pode errar.
`BDeu1` comete esse erro com menos frequência, mas também pode cometê-lo, principalmente quando as linhas de uma mesma pessoa são muito parecidas. Por isso, confira uma ligação que vem de uma coluna sobre a pessoa antes de confiar nela.

**Com muitos dados, e linhas que não são agrupadas por pessoa,** os dois muitas vezes dão quase o mesmo modelo. Se você não tiver certeza, aprenda com os dois e compare em **Qualidade** como cada um prevê as linhas que não viu.
Se os ganhos das duas execuções forem próximos, fique com `BDeu1`. Cada ganho tem uma faixa, mas não há uma para a diferença entre duas execuções.
Use um dos dois e diga no seu relatório que testou ambos. A segunda execução conta como mais um uso das linhas de teste.

**Com várias linhas para cada pessoa, essa comparação só ajuda se pessoas inteiras ficam fora do aprendizado.** Senão, há linhas da mesma pessoa dos dois lados, e um modelo que só conhece
as pessoas parece bom. Olhe em **Qualidade**, em *Testado em*, a linha da coluna que tem várias linhas para cada pessoa, como a nota de uma avaliação. Uma coluna da própria pessoa pode ter outros grupos:

| *Testado em* diz | Pessoas inteiras ficam de fora? |
|---|---|
| grupos **por Person** (a pessoa), ou por uma tabela para a qual só Person aponta, como City (a cidade) | Sim |
| grupos por outra tabela, como Restaurant | Não, uma pessoa avalia vários restaurantes. O teste usa o menor número de grupos que chega a 30, e aqui esses são os restaurantes |
| só as linhas dessa tabela, como *300 linhas de Rating* (a avaliação), porque as pessoas não têm uma tabela própria, ou são menos de 10 | Não. Se as pessoas não têm tabela, crie uma com uma chave, ligue as linhas a ela e olhe aqui de novo |
| dias | Não. O teste usa linhas posteriores, também de pessoas que o modelo conhece. A opção *Nenhuma: testar em linhas sorteadas*, em **Datas a usar**, testa em grupos |

Onde a resposta é *Não*, a comparação não diz qual dos dois é melhor para pessoas novas. Fique com `BDeu1`.

A página inicial e **Qualidade** mostram `CELL1` quando uma execução o usou. Se você remover um arco de uma execução assim e aprender de novo, a nova execução também usa `CELL1`. Um modelo que você aprendeu antes fica como está.

## 9. Leve as suas linhas para o editor MEBN

*Novidade da versão 0.5.0. Para a maioria das tabelas, o editor precisa do plug-in MEBN 1.26.0 ou mais novo.*

O modelo sozinho não conhece nenhuma das suas linhas. **Salvar como…** pode gravá-las num segundo arquivo, e então você pode perguntar sobre elas no editor MEBN. Continuamos com as cidades da parte 7.

**Você testou *ao menos uma* no fim da parte 7?** Aquele modelo dá outra resposta. Volte a **Colunas**, marque de novo *Tentar também o valor mais comum das linhas ligadas* em **Configurações do aprendizado…** e clique em **Aprender**.

1. Em **Revisar**, clique em **Salvar como…** e marque **Salvar também os dados**. Embaixo aparece o que o arquivo recebe: 907 linhas, 160 de `town` e 747 de `house`. Salve como `towns.ubf`. As linhas ficam em `towns.plm`, ao lado dele.

    ![A janela que salva o modelo aprendido, com Salvar também os dados marcado: 907 linhas](../assets/tutorials/mebn-learning-own-data-pt/light/12-save-data.png#only-light)
    ![A janela que salva o modelo aprendido, com Salvar também os dados marcado: 907 linhas](../assets/tutorials/mebn-learning-own-data-pt/dark/12-save-data.png#only-dark)

2. No UnBBayes, abra `towns.ubf`. Na barra do editor, clique em **Carregar Base de Conhecimento** e escolha `towns.plm`.
3. Clique em **Evidências** e selecione `town__style`. A lista embaixo tem o estilo de cada cidade. Selecione `town__style(t12 (town))=blue` e clique em **Remover evidência selecionada**. O seu arquivo fica como está.
4. Clique em **Executar Query**. Selecione `town__style`, clique no botão que segue adiante, escolha `t12` e comece a pergunta.

O editor diz *blue, 99,81%*, o mesmo que **Perguntar** na parte 7. Ele também mostra de onde vem a resposta: as sete casas da cidade, a cor mais comum delas e o clima.

**Por que o passo 3?** O arquivo diz que `t12` é `blue`. Então, sem esse passo, o editor responde *blue, 100%*: para ele, o que foi informado é certo. **Perguntar** deixa o valor de fora sozinho.

!!! warning "São as suas linhas"
    `towns.plm` é um arquivo de texto com as chaves, as ligações e os valores aprendidos de todas as suas linhas. Olhe o arquivo antes de compartilhá-lo. As primeiras linhas dele dizem, em inglês, o que ele tem, e começam com `;`.

??? note "Os voos são linhas demais"
    Com os voos deste tutorial, não dá para marcar a opção: são 13.862 linhas, e o editor MEBN fica lento com mais de umas 10.000. Uma única pergunta pode levar minutos. **Perguntar** funciona também com tabelas maiores, porque usa só as linhas que importam.
    Para gravar o arquivo mesmo assim, use o comando [`save-data`](https://github.com/UnBBayes/unbbayes/blob/main/python/mebn-learning/docs/save-data.md) com `--all-rows`.

## O que levar daqui

1. **Deixe de fora o que você não saberia a tempo.** Com o atraso da partida, o modelo pareceria bom em achar voos atrasados, e seria inútil.
2. **Olhe quem fica de fora.** O nosso não sabe quase nada sobre a Envoy.
3. **Leia Qualidade antes de Revisar,** e procure a coluna que importa para você, não o título.
4. **Um resultado fraco é um resultado.** Colunas melhores, como o aeroporto ou o atraso do voo anterior do avião, podem ajudar mais do que outra tentativa com
   as mesmas. Para o aeroporto, volte a **Colunas**, marque `origin` de `weather` e aprenda de novo.

Mais sobre cada passo: [o mesmo tutorial com comandos](mebn-learning-seus-dados.md) explica os arquivos de uma execução e o relatório dela.
