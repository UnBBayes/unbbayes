# O editor web

O editor web é o editor de redes do UnBBayes no navegador. Ele usa o mesmo núcleo do programa de
desktop, então os números são os mesmos. As versões para baixar rodam no seu próprio computador; ainda não há
login, por isso só aceitam conexões desse computador. A única exceção é a cópia pública abaixo. In English: [The web editor](../user-guide/web-editor.md).
Começando? Veja o tutorial [Sua primeira rede no navegador](tutorial-web.md).

!!! tip "Experimente online"
    Uma cópia pública roda em <https://web.unbbayes.org>, sem instalar nada. Duas diferenças: qualquer pessoa com o link de
    uma rede pode abri-la e editá-la, então não coloque nada privado ali, e excluir está desligado.
    A lista de redes mostra só a galeria, mais as redes que o seu navegador abriu (#1332). Esta cópia conta visitas
    com o GoatCounter, que não usa cookies: envia só o nome fixo de uma página, nunca o link, o nome ou o conteúdo de uma
    rede. A hospedagem define um cookie técnico, `GAESA` (afinidade de sessão), por 30 dias, e o editor guarda
    as suas redes recentes e quais são suas no armazenamento local deste navegador. As cópias que você roda por conta própria não enviam nada.

## Novidades da 1.1.0

- **Uma API REST para scripts** (#1315, #1463 a #1467). `/api/v1` é o contrato público e versionado sobre o qual
  scripts e o cliente Python são construídos: as chamadas de redes e mais `POST /api/v1/networks/{id}/actions/{action}`
  para cada ação do editor e das ferramentas MCP. Os erros dizem o que fazer (`code`, `message`, `hint`), as leituras
  mandam um `ETag` e as edições aceitam `If-Match` e uma `Idempotency-Key`, então repetir uma chamada nunca aplica a
  edição duas vezes. O tutorial [Automatize sua rede com a API REST](tutorial-web-api-rest.md) mostra o caminho. A v1
  vem ligada num servidor que você mesmo roda e desligada na cópia pública até existir login.
- **Redes com nós contínuos abrem** (#1206 a #1208), só para leitura: o editor as desenha e o inspetor mostra a
  distribuição de cada nó contínuo. Para editá-las, use o programa de desktop
  ([Monte, organize e compartilhe](tutorial-web-construir.md#9-uma-rede-com-nós-contínuos), passo 9).
- **Desfazer devolve a rede como estava** (#1209, #1210, #1395), também para um lote de edições: apagar um arco,
  definir uma tabela, mudar estados ou apagar um nó.
- **Macs com Apple silicon e servidores Arm** rodam a imagem do contêiner nativamente (#2180): ela é publicada para
  linux/amd64 e linux/arm64.
- **Correções:** voltar do editor não deixa mais a página inicial presa em "Working…" (#2162); um instantâneo lembra
  quais tabelas são padrão (#1225); `create_network` e `new_network` aceitam os mesmos nomes que `rename_network`
  (#1296); o jar e o contêiner iniciam sem avisos que você não causou (#2103, #2181).
- **Para quem opera servidores:** `GET /api/info` mostra o commit de onde o servidor foi construído (#1392) e quantas
  redes ele guarda em relação ao limite (#2154); as ações de aprendizagem só aparecem com `UNBBAYES_WEB_LEARNING=on`
  (#2188); a página inicial da cópia pública aponta para a seção Privacidade abaixo (#2137).
- **Só versões publicadas.** A Web 1.1.0 usa o núcleo 4.50.0 e o módulo MCP 1.2.2.

## Novidades da 1.0.0

A 1.0.0 é a primeira versão final do editor web. Ela traz tudo o que os candidatos a versão já tinham, descrito
mais abaixo, e estas mudanças desde o primeiro candidato (rc1):

- **Seu trabalho é privado na cópia pública.** A página inicial não lista mais as redes de outros visitantes
  (#1332, #1882), e abrir um exemplo dá a cada visitante uma cópia só sua, então ninguém vê as suas evidências ou
  edições (#1879). A lista da página inicial diz o que ela contém: num servidor público aparece "Suas redes recentes
  (este navegador)", e uma lista vazia avisa que outro navegador ou aparelho não vai mostrá-las (#1918).
  Quem opera servidores públicos: leia a [nota de segurança](seguranca-lista-redes-web.md).
- **Uma rede nova começa em silêncio.** Uma rede sem nós não mostra alerta sobre crenças, porque ainda não tem
  nenhuma (#1881).
- **A cópia hospedada abre redes atrás de um proxy.** O canal ao vivo funciona atrás do TLS do Cloud Run, e o
  servidor lista a própria origem como permitida (#1866).
- **Assistentes de IA** (ChatGPT, Claude) podem usar um servidor por MCP em `/mcp`, com um token de acesso (#851).
- **Contagem de visitas** na cópia pública: a contagem de visitas não usa cookies próprios e nunca vê o link, o nome ou o conteúdo de uma rede (#1398).
- **Só versões publicadas.** A versão usa o núcleo 4.48.85 e o módulo MCP 1.0.0, e `GET /api/info` mostra a
  versão do núcleo.

A lista completa, linha por linha, é o [histórico de mudanças da web](https://github.com/UnBBayes/unbbayes/blob/main/web/CHANGELOG.md).

## Iniciar

Com Docker (Docker Desktop, ou Docker Engine com Compose), a partir de uma cópia do repositório:

```sh
cd web
docker compose up --build
```

Depois abra <http://localhost:8080/>. As redes ficam guardadas entre execuções; `docker compose down -v`
apaga todas.

!!! warning "Macs com Apple silicon (M1 e posteriores), só na Web 1.0.0"
    A imagem de contêiner da 1.0.0 foi gerada só para linux/amd64, então `docker compose up` com o arquivo compose da
    versão para com "no matching manifest for linux/arm64/v8". Acrescente `platform: linux/amd64` sob o serviço em
    `compose.yaml` (ou passe `--platform linux/amd64` ao `docker run`); o Docker a executa então sob emulação, um pouco
    mais devagar. O jar roda nativamente. A Web 1.1.0 e as seguintes publicam uma imagem para linux/amd64 e linux/arm64 (#2180); ali esse passo não é necessário.

Sem Docker, com Java 21 ou mais novo, gere o jar uma vez e execute-o:

```sh
mvn -q -DskipTests install                          # o núcleo, na raiz do repositório
cd web/server && mvn -q -DskipTests -Pclient package
java -jar target/unbbayes-web-server-*.jar          # http://localhost:8080/
```

Assim, as redes ficam na memória até você parar o programa. O [README do web](https://github.com/UnBBayes/unbbayes/tree/main/web)
tem os detalhes, inclusive as configurações (por exemplo `unbbayes.web.max-nodes`, o máximo de nós de uma
rede, 1000 por padrão).

## A página inicial

![A página inicial: nova rede, abrir um arquivo, exemplos e as redes deste servidor](../assets/user-guide/web-pt/home.png)

- **Nova rede** começa uma rede vazia.
- **Abrir um arquivo…** (ou soltar um arquivo na página) importa um `.net` do Hugin, um `.dne` do Netica
  ou um arquivo XMLBIF `.xml`.
- **Da galeria ou de uma URL…** abre um modelo clássico ou um arquivo na web
  ([veja abaixo](#abrir-um-modelo-da-galeria-ou-um-arquivo-na-web)).
- **Exemplos** abre uma cópia da Clínica de tórax (Asia), do Irrigador, da Prospecção de petróleo ou de Alarm.
  Cada visitante recebe uma cópia só sua: o que você informa ou muda nunca aparece para outro visitante
  que abra o mesmo exemplo. Abrir o mesmo exemplo de novo neste navegador reabre a sua cópia enquanto você
  não a editar, para a lista não se encher de cópias. O link de uma rede continua compartilhado de
  propósito: quem receber o link abre a mesma rede, porque o id no link é a chave.
- A lista abaixo mostra as suas redes recentes, das mais novas para as mais antigas, para você
  encontrar uma rede de novo. Em um servidor público ela traz só as redes que este navegador abriu (o título
  diz "Suas redes recentes (neste navegador)"): outro navegador ou aparelho não as mostra. Um servidor que
  lista as suas redes, como um no seu computador, mostra todas em "Redes neste servidor".
- **Excluir** apaga uma rede que você criou neste navegador, depois de confirmar. A linha passa a
  oferecer **Restaurar** por alguns dias (7 por padrão). Uma cópia de exemplo que ninguém editou não pode
  ser excluída, porque outras pessoas podem estar com ela aberta.
- Abaixo da linha de conexão, a página inicial mostra as versões do editor web e do núcleo do UnBBayes
  em que ele roda. Inclua-as ao relatar um problema.

![A linha de uma rede excluída oferece Restaurar](../assets/user-guide/web-pt/delete.png)

### Abrir um modelo da galeria ou um arquivo na web

Escolha **Da galeria ou de uma URL…** na página inicial ou no menu **Arquivo**. **Abrir no UnBBayes**, na
[página da galeria](galeria-baixar.md), vai direto para um modelo.

1. **Escolha um modelo.** Busque por nome ou autor. A lista mostra o tamanho, a licença e a fonte de cada modelo.
2. **Leia a licença e o crédito** e escolha **Abrir modelo**. Cite o modelo se usá-lo no seu trabalho.
3. **Para Water, Mildew, ANDES e HEPAR II, baixe você o arquivo.** Só podemos indicar o link desses quatro, e a fonte
   deles não deixa outro site abrir os seus arquivos. Escolha **Página da fonte**, baixe o arquivo lá e escolha
   **Abrir um arquivo…**. O editor confere se é o arquivo esperado. Se não for, você ainda pode abri-lo, sem o crédito do modelo.

Em um servidor com login, um visitante pode abrir redes de até 50 nós e arquivos de até 256 KB. Entre na sua conta para
abrir Win95pts, Hailfinder, ANDES e HEPAR II, e também Mildew, se o navegador descompactou o arquivo baixado.

Para abrir qualquer outro arquivo, digite o endereço dele em **URL**. O endereço deve começar com `https://` e terminar em
`.net`, `.net.gz`, `.dne` ou `.xml`. O editor não tem como conferir o que é esse arquivo. Se o site recusar, baixe o
arquivo e use **Abrir um arquivo…**.

## O editor

![Asia com X observado como yes e A descartado como yes](../assets/user-guide/web-pt/editor.png)

- **Barra superior:** o logo e o nome do UnBBayes, que levam de volta à página inicial; o nome da rede:
  clique nele, ou tecle F2, para renomear a rede (Enter mantém o novo nome, Esc cancela); **Buscar**
  (⌘K / Ctrl+K), **Desfazer** e **Refazer**, **Limpar evidências**, **Arquivo** (Nova rede, Abrir um
  arquivo…), **Exportar**, o tema claro ou escuro, e a ajuda. Passe o mouse sobre um botão, ou chegue a
  ele com Tab, para ver o que ele faz e o seu atalho.
- **Barra de ferramentas** (à esquerda): selecionar (V), nó de chance (N), nó de decisão (D), nó
  de utilidade (U); mostrar o painel de evidências, o painel de análise e a lista de nós; zoom e ajustar
  a rede à tela.
- **Canvas:** cada nó é um cartão com seus estados e barras de crença, nas cores do desktop.
  **Crenças** e **Compacta** alternam entre cartões completos e só os nomes.
- **Barra de status:** a conexão, o tamanho da rede, P(evidência) e uma dica da ferramenta atual.

![Renomeando a rede pelo título na barra superior](../assets/user-guide/web-pt/rename.png)

![A dica do botão de nó de chance](../assets/user-guide/web-pt/tooltip.png)

Para construir uma rede, escolha uma ferramenta de nó e clique no canvas, ou clique duas vezes no
canvas. Arraste da parte de baixo de um nó até o topo de outro para adicionar um arco. Selecione um nó ou
um arco e pressione Delete para removê-lo. **Organizar automaticamente** (L) arruma a rede.

Toda edição pode ser desfeita com **Desfazer** (⌘Z / Ctrl+Z) e refeita com **Refazer** (⇧⌘Z / Ctrl+Y).
Se você abrir a mesma rede em duas abas, as duas veem cada mudança.

## Evidências

- Clique num estado para observá-lo; clique de novo para limpar.
- Alt+clique num estado para descartá-lo (evidência negativa); o estado aparece riscado.
- **Evidência suave…** (no medidor do nó no painel de evidências, no inspetor do nó ou em Buscar) dá um
  peso a cada estado: quão provável é o que você viu se o nó estiver nesse estado. Só as proporções
  importam.
- **Limpar evidências** (⌘R / Ctrl+R) limpa todas.

A aba **Evidências** lista as crenças de todos os nós, com os observados primeiro. Digite em **Filtrar
nós** (⌘L / Ctrl+L) para achar um nó pelo nome ou pela descrição.

![A janela de evidência suave de S](../assets/user-guide/web-pt/soft-evidence.png)

## O inspetor de um nó

Clique no nome de um nó para abrir o inspetor à direita.

![O inspetor de D: nome, descrição, estados, evidência e tabela de probabilidades](../assets/user-guide/web-pt/inspector.png)

- **Nome** e **Descrição**, gravados com **Salvar**.
- **Estados:** adicione, remova, renomeie e arraste para reordenar, depois **Aplicar estados**. As tabelas
  do nó e dos filhos acompanham.
- **Tabela de probabilidades**, na orientação do desktop (**Estados nas linhas**) ou virada (**Estados nas
  colunas**): uma linha de cabeçalho por pai, uma coluna por combinação de estados dos pais. Cada coluna
  deve somar 1. **Uniforme**, **Normalizar tabela** e **Zeros → uniforme** funcionam como no desktop.
  **Aplicar tabela** envia a tabela; **Desfazer** volta à tabela da rede.
- **Pasta** (nós de probabilidade): a pasta da hierarquia do desktop em que o nó está. Escolha uma, ou
  digite um caminho novo como `Paciente / Corpo`, e use **Mover para a pasta**; deixe vazio para o nível
  principal. Uma pasta sem nenhum nó desaparece. O painel de evidências agrupa os nós por pasta (um
  filtro os lista sem pastas), e os arquivos `.net` guardam as pastas.
- **Explicação** (nós de probabilidade): marque **Nó de explicação** para torná-lo um nó de explicação,
  como nas propriedades de explicação do desktop. Escreva o **Texto da explicação** e use **Adicionar
  frase** para cada outro nó de probabilidade cuja evidência importa: escolha o nó, o tipo de evidência
  (**Gatilho**, **Necessária**, **Complementar**, **Exclusiva** ou **Não se aplica**) e a frase. **Salvar
  explicação** envia; o cartão passa à cor de explicação. Texto e frases ficam nos arquivos `.net`.

## Diagramas de influência

Nós de decisão (D) e de utilidade (U) formam diagramas de influência. O cartão de uma decisão mostra a
utilidade esperada de cada opção, com a melhor em negrito. Um nó de utilidade tem uma linha de valores por
combinação de estados dos pais, editada no inspetor. Observar uma opção de uma decisão fixa essa decisão.

![A prospecção de petróleo: utilidades esperadas de Test e Drill](../assets/user-guide/web-pt/influence-diagram.png)

## Buscar e a paleta de comandos

**Buscar** (⌘K / Ctrl+K, ou ⌘F / Ctrl+F) acha um nó pelo nome ou pela descrição e lista o que dá para
fazer com ele: ir até ele, editar a tabela, entrar evidência suave, limpar a evidência, explicá-lo. Sem
nada digitado, lista os comandos do editor com seus atalhos. Pressione **?** para ver a lista de atalhos.

![A paleta de comandos](../assets/user-guide/web-pt/palette.png)

## Análise

O painel de análise (na barra de ferramentas) tem três abas:

- **Impacto da evidência** explica por que uma probabilidade mudou: a parte de cada achado na mudança, e
  os caminhos que ela percorre.
- **Independência** lista os nós d-separados de um nó, dadas as evidências.
- **Verificar** procura problemas: tabelas nunca preenchidas, colunas que não somam 1, uma rede que não
  compila.

Os nós de que um resultado trata ficam destacados no canvas.

![A aba de impacto das evidências](../assets/user-guide/web-pt/analysis.png)

## Mais ferramentas para evidências e nós

- **Arquivos de evidência.** Na aba **Evidências**, **Salvar evidências** grava os achados em um arquivo e
  **Carregar evidências…** lê um de volta. Só estados observados cabem em um arquivo de evidência; o diálogo diz o
  que ficou de fora. **Ordem** lista os nós pela posição no grafo, em ordem alfabética, evidências primeiro ou na
  ordem do arquivo.
- **Verossimilhança condicional…** (no menu de um nó em Buscar ou no inspetor) dá evidência que depende de
  outros nós: escolha os nós de que ela depende e um peso para cada estado em cada combinação dos estados deles.
  Esses nós precisam compartilhar uma clique com o nó, como os pais dele.
- **Evidência suave pela regra de Jeffrey.** No diálogo de evidência suave, escolha o *Tipo de evidência suave* e
  dê a cada estado a probabilidade que ele deve ter, dadas as outras evidências.
- **Abas de análise.** *Árvore de junção* compila a rede e mostra suas cliques e o log de compilação (clique em
  uma clique para destacar seus nós). *Cenários* carrega um CSV de casos, roda cada linha separadamente e deixa
  baixar as probabilidades em CSV. *Avaliação* é o Avaliar rede do desktop: quão bem observar alguns nós
  identifica o estado verdadeiro de um alvo (PCC, informação mútua e custo), exata ou por amostragem.
- **Pastas, cores e explicações dos nós.** O inspetor tem **Pasta** (digite `Pasta / Subpasta` para criar uma),
  **Cor do nó** e a chave **Nó de explicação** com o texto e as frases, como no desktop. **Organizar** alinha ou
  distribui dois ou mais nós selecionados em um só passo de desfazer.
- A barra inferior do editor mostra as versões do serviço web e do núcleo com que foi compilado: inclua-as em um
  relato de erro.

## Copiar, colar, exportar e imprimir

- ⌘C / Ctrl+C, ⌘X / Ctrl+X e ⌘V / Ctrl+V copiam, recortam e colam os nós selecionados com os arcos
  entre eles e suas tabelas. Os nós colados ganham nomes novos (por exemplo `S_copy`).
- **Exportar** baixa a rede como `.net`, `.net.gz`, XMLBIF `.xml` ou Netica `.dne` (sem as evidências), ou a
  imagem da rede como SVG ou PNG. A importação lê os mesmos formatos.
- **Imprimir rede…** (⌘P / Ctrl+P) imprime a rede inteira em fundo branco, ajustada à página; **Imprimir
  tabela…** em Buscar imprime a tabela de um nó.

## Privacidade

O que a cópia pública em <https://web.unbbayes.org> conta e guarda (a página inicial aponta para cá). As cópias que você roda por conta própria não enviam nada.

- **Contagem de visitas.** O GoatCounter conta visualizações de página. O GoatCounter não define cookie e recebe só o nome fixo de uma página: nunca o link, o nome ou o conteúdo de uma rede.
- **Um cookie técnico.** A hospedagem (Google Cloud Run) define o `GAESA`, para afinidade de sessão, por cerca de 30 dias. Ele não carrega informação sobre você.
- **O armazenamento do seu navegador.** Suas redes recentes, as chaves para editar as que você criou, as suas cópias dos exemplos e as suas preferências de exibição (tema, painéis) ficam guardadas só no armazenamento local deste navegador; o seu nome de autor do histórico de edições fica no armazenamento de sessão da aba. Nada disso é enviado para outro lugar.
- **Arquivos que você abre da web.** O seu navegador pede o arquivo direto ao site dele, sem cookies, e esse site vê o seu endereço IP, como em qualquer download. O nosso servidor não busca o arquivo, mas recebe e guarda a rede que você abre, como acontece com qualquer arquivo.

## Limitações conhecidas

- **Nós contínuos são só para leitura:** uma rede com nós contínuos abre e mostra a distribuição de cada nó, mas o
  editor web ainda não altera esses nós nem calcula crenças para essa rede; use o programa de desktop.
- **API REST v1 na cópia pública:** desligada até existir login (Web 1.2.0). Rode o seu próprio servidor para usá-la;
  até lá, todo chamador REST é o mesmo autor anônimo, `rest`.
- **Ainda não está no editor web:** aprendizagem a partir de dados e os plug-ins (MEBN, OOBN, MSBN, PRM e
  outros) só existem no programa de desktop. O plano da primeira versão, e o que ainda falta em relação ao
  desktop, está na [issue #974](https://github.com/UnBBayes/unbbayes/issues/974).
- **Sem login e limites de segurança:** veja abaixo.

## Limites de segurança

Não há login. Rode no seu próprio computador, ou em uma rede privada em que você confie: quem alcança o
servidor pode ler, alterar e apagar todas as redes. O jar e o arquivo compose só escutam em `127.0.0.1`.
A exceção é a cópia pública (**Experimente online**, no começo desta página): também sem login,
qualquer pessoa com o link de uma rede pode abri-la e editá-la; lá, excluir está desligado e cada
cliente tem no máximo 10 conexões e 10 redes novas por minuto. A lista de redes mostra só modelos
selecionados da galeria, nenhum ainda (`UNBBAYES_WEB_LIST_NETWORKS=gallery`, desde a Web 1.0.0-rc5): ninguém acha as suas
redes pela lista, mas o link ainda abre a rede. Se você opera um servidor que outras pessoas alcançam, configure
isso também: veja o [aviso de segurança](seguranca-lista-redes-web.md). Por isso o servidor também se protege contra um
cliente que o esgote. Os limites (com o padrão) são propriedades `unbbayes.web.limits.*`, que se mudam em
`application.properties`, com `--unbbayes.web.limits.<nome>=<valor>` ou por variável de ambiente
(`UNBBAYES_WEB_LIMITS_NETWORKS=100`); o servidor registra os limites ao iniciar.

| Propriedade | Padrão | Ao exceder |
|---|---|---|
| `networks` | 200 | criar ou importar é recusado (`507`, `network_limit`): apague redes |
| `create-per-minute` | 10 | por cliente: `429` com `Retry-After` |
| `edits-per-second` / `edit-burst` | 20 / 50 | por cliente, no WebSocket: resposta `busy` com `retryAfterMs` |
| `connections-per-client` | 10 | a conexão é fechada com o motivo |
| `ops-per-network` | 20 000 | a edição é recusada (`op_limit`): exporte e importe como nova rede |
| `storage-bytes` | 1 GB | criar e editar são recusados (`storage_limit`) |
| `body-bytes` | 1 MB | `413`; o envio de arquivo continua em 5 MB |
| `compile-cells` | 10 milhões | a compilação é recusada antes de alocar, nomeando a maior clique |
| `open-networks` / `idle-minutes` | 50 / 30 | transparente: a rede menos usada é descarregada e recarregada do registro no próximo uso |

"Cliente" é o endereço remoto da conexão; atrás de um proxy, defina `unbbayes.web.trust-proxy=true` para
usar o último endereço do `X-Forwarded-For` (o que o proxy acrescentou; os anteriores vêm do cliente e
podem ser forjados). Isso supõe um único proxy confiável na frente. O servidor só escuta em `127.0.0.1` e se recusa a iniciar em outro endereço sem
`unbbayes.web.allow-remote=true` (a imagem Docker já define isso, e o `compose.yaml` publica a porta só em
`127.0.0.1`). Detalhes em inglês: `docs/developer/web-limits.md`.

**Excluir redes** (#1261, #1283). Ainda não há login: só o navegador que criou uma rede pode excluí-la, e
uma rede excluída pode ser restaurada por 7 dias (`unbbayes.web.delete.retention`); depois disso some de
vez. Uma cópia de exemplo que ninguém editou não pode ser excluída.

