# O editor web

O editor web é o editor de redes do UnBBayes no navegador. Ele usa o mesmo núcleo do programa de
desktop, então os números são os mesmos. As versões para baixar rodam no seu próprio computador e só aceitam conexões
dele, sem login, a não ser que você o ligue. Há também uma cópia pública, abaixo. In English: [The web editor](../user-guide/web-editor.md).
Começando? Veja o tutorial [Sua primeira rede no navegador](tutorial-web.md).

!!! tip "Experimente online"
    Uma cópia pública roda em <https://web.unbbayes.org>, sem instalar nada. Se a barra superior tem o botão **Entrar**, as suas
    redes são privadas: [Visitantes e contas](#visitantes-e-contas) diz o que dá para fazer com e sem uma conta. Se não tem,
    qualquer pessoa com o link de uma rede pode abri-la e editá-la, então não coloque nada privado ali, e excluir está desligado.
    A lista de redes nunca mostra as de outros visitantes (#1332). Esta cópia conta visitas
    com o GoatCounter, que não usa cookies: envia só o nome fixo de uma página, nunca o link, o nome ou o conteúdo de uma
    rede. A hospedagem define um cookie técnico, `GAESA` (afinidade de sessão), por 30 dias, e o editor guarda
    as suas redes recentes e quais são suas no armazenamento local deste navegador. As cópias que você roda por conta própria não enviam nada.

## Novidades da 1.3.0

Ainda não publicada. Ela corrige os [limites conhecidos da 1.2.0](#limites-conhecidos-da-120).

- **Exclua a sua conta sem tirar dos outros uma rede compartilhada** (#3825): passe a rede para alguém que possa editá-la, ou exclua-a para todos.
  **Baixar meus dados** salva tudo o que a conta guarda em um arquivo. [Exclua a sua conta](#exclua-a-sua-conta) tem os passos.
- **Arquivos do Netica:** a evidência salva no arquivo conta nas respostas, e a página mostra os avisos da leitura do arquivo, por exemplo
  que um nó não tem tabela de probabilidades. Até a 1.2.0, ela abria esses arquivos sem dizer nada (#4185).
- **Diagramas de influência:** uma opção que a evidência exclui aparece como **impossível** (#3490) e, com várias
  decisões, cada uma mostra a melhor utilidade esperada que você ainda pode alcançar (#3531).
  Um **?** marca uma decisão cujos valores ainda não dá para dizer, porque uma evidência depende de outra decisão aberta (#3528).
- **Números corrigidos em diagramas de influência** (#3488, #3491): até a 1.2.0, P(evidência) e as probabilidades dos nós de chance ficavam erradas enquanto uma
  decisão estava em aberto e a evidência dependia dela (um estado observado podia mostrar 50%), e uma utilidade sem ligação com a decisão não era contada.
  Se você usou esses números da 1.2.0 ou de uma versão anterior, abra a rede de novo e confira.
- **Você pode descartar uma opção de uma decisão** (#3675), e as outras continuam em aberto.
- **Novas probabilidades em vários nós** (#3494): cada nó fica com os números que você deu. Antes, eles podiam ficar longe deles.
- **Mostre uma rede a uma turma** (#3888): o dono pode deixar os outros só assistirem e, depois, trabalharem na mesma rede.
  [Com uma turma](#com-uma-turma) tem os passos.
- **Ver a galeria** (#4042), na página inicial, está sempre lá, também quando você já tem redes suas. **De uma URL…**, abaixo dos cartões, abre um arquivo de qualquer endereço.
- **No celular, a rede vem primeiro** (#3658): o painel de evidências começa fechado. **Mostrar o painel de evidências**, um botão à esquerda, abre o painel.
- **No celular ou no tablet, escolher um nó não esconde mais a rede** (#3745): [um painel por vez](#no-celular-ou-no-tablet) abre embaixo da rede ou ao lado dela.
- **Avaliação** (#3803): um estado do alvo que não pode acontecer não reduz mais a PCC, e o método exato funciona com ele.

## Novidades da 1.2.1

- **Mover nós com as teclas de seta** (#4038) fica salvo, como mover com o mouse.
- **As suas últimas alterações sobrevivem a recarregar a página** (#3809), também sem conta, e a barra de status diz quando uma alteração ainda não foi salva:
  [Quando uma alteração ainda não foi salva](#quando-uma-alteração-ainda-não-foi-salva).

### Limites conhecidos da 1.2.1

Os [limites da 1.2.0](#limites-conhecidos-da-120) continuam, menos os dois que a 1.2.1 corrige (mover um nó com as teclas de seta e perder alterações ao recarregar). Além disso:

- Uma conexão travada só é percebida quando o navegador avisa ou quando você recarrega a página. Até lá, as suas alterações esperam no navegador.
- Uma aba que estava sem conexão quando a sua conta foi excluída não avisa disso (#3848). Feche-a.

## Novidades da 1.2.0

- **Entre na sua conta, e as suas redes são suas** (#1347, #1349). Em um servidor com login, a rede pertence à conta que a criou, e ninguém
  mais a abre até você compartilhá-la. Você entra com Google, GitHub ou o que mais o servidor oferecer. O UnBBayes não recebe nenhuma senha e não
  guarda o seu e-mail. O [passo 11 do tutorial](tutorial-web.md#11-entre-na-sua-conta-e-compartilhe-a-rede) mostra como entrar, e
  [Visitantes e contas](#visitantes-e-contas) tem o resto.
- **Experimente sem conta** (#1348). Um visitante tem até 3 redes, cada uma guardada por 7 dias depois da última edição, e pode mantê-las entrando em uma conta.
- **Compartilhe uma rede** (#1349) com um link para ver ou para editar, com ou sem data de fim. Quem entra em uma conta pode participar. Você vê quem são,
  muda o que cada pessoa pode fazer ou a remove. Quem só pode ver abre uma cópia própria para testar evidências.
- **Minhas redes, Compartilhadas comigo e Galeria** (#1349) são abas da página inicial. Uma rede excluída pode ser restaurada por 7 dias.
- **Exclua a sua conta** (#3824) você mesmo, com todas as redes dela, na [página da conta](#exclua-a-sua-conta).
- **Tokens de API** (#1352) deixam um script ou o cliente Python trabalhar com as suas redes, só para ler ou também para escrever:
  [passo 7 do tutorial da API REST](tutorial-web-api-rest.md#7-num-servidor-com-login-use-um-token).
- **As suas edições sobrevivem ao fim da sessão** (#3075, #3376): ficam no navegador por 30 dias e são feitas quando você entra de novo, mas
  nunca por cima do que outra pessoa mudou nesse meio-tempo.
- **No celular** (#3645), o editor não rola mais para o lado, e o menu **⋯** tem os comandos que não cabem na barra superior:
  [experimente](tutorial-web-construir.md#10-no-celular). **Ajustar a rede à tela** (#3638) mostra todos os nós, com uma margem em volta.
- **Mais pessoas na mesma conexão de internet** (#3592): os limites contam cada pessoa, e um editor que não encontra lugar avisa e se conecta sozinho depois.
- **Abra um modelo da galeria ou um arquivo da web** (#1800): **Da galeria ou de uma URL…**, na página inicial e no menu **Arquivo**. Cada modelo mostra antes a
  licença e a fonte. O [passo 4 do tutorial](tutorial-web-construir.md#4-traga-arquivos-leve-arquivos-imprima) abre um.
- **Diagramas de influência:** uma decisão já tomada diz qual opção foi escolhida (#3521) e, com várias decisões, uma utilidade fica de fora com menos frequência (#3531).
  Esses números podem mudar em relação à 1.1.0. [Limites conhecidos](#limites-conhecidos-da-120) diz quando eles ainda podem estar errados.
- **Para quem opera servidores:** o login fica desligado até você [ligá-lo](web-hosting.md#login-no-seu-próprio-servidor) e, com ele desligado,
  o servidor funciona como antes. A atualização cria tabelas no banco de dados, então faça uma cópia de segurança antes.

### Limites conhecidos da 1.2.0

A Web 1.1.0 também tem estes limites. A versão 1.3.0 os corrige.

- **Novas probabilidades em vários nós.** Se os nós dependem uns dos outros, eles podem ficar longe dos números que você digitou (#3494). Um só nó assim fica com os números dele.
- **Evidência com uma decisão em aberto.** Se a evidência depende da decisão, a probabilidade dela e as dos outros nós podem estar erradas (#3488). Tome a decisão primeiro.
- **Uma opção que a evidência exclui** mostra utilidade esperada 0 e pode ser marcada como a melhor (#3490). Confira se a opção é possível com as suas evidências.
- **Várias decisões em aberto.** As utilidades esperadas podem estar erradas, com evidência (#3528) e às vezes sem (#3531). Tome as decisões na ordem delas e informe o que já se sabe em cada momento.
- **Descartar uma opção de uma decisão** é recusado, com a mensagem de que a evidência é improvável demais (#3675), embora restem outras opções. Nenhum número errado aparece. Em vez disso, escolha uma opção.
- **Uma utilidade sem ligação com uma decisão** não é contada (#3491). A melhor opção continua a mesma.
- **Avaliação:** um estado do alvo que não pode acontecer conta como nunca reconhecido, então a PCC fica baixa demais, e o método exato falha (#3803). Remova esse estado antes.
- **Mover um nó com as teclas de seta** não fica salvo (#4038): as outras pessoas o veem no lugar antigo, e você também depois da próxima alteração ou de recarregar a página. Depois de usar as teclas, arraste um pouco o nó com o mouse, e o novo lugar fica salvo.
- **Uma conexão travada** (#3809). A página pode continuar dizendo *Conectado* embora as suas últimas alterações ainda estejam esperando nela. Elas são enviadas quando a conexão volta a funcionar, mas recarregar ou fechar a página antes disso as perde. Se *Atualizando crenças…* continuar na barra de status depois de uma alteração, espere até sumir.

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
  ou um arquivo XMLBIF `.xml`. Se um arquivo do Netica foi salvo com evidência, ela é inserida e conta nas respostas. Uma
  mensagem diz quais são os nós, e **Limpar evidências** a retira.

  ![A mensagem depois de abrir um arquivo do Netica com evidência](../assets/user-guide/web-pt/netica-evidence.png)

- **Ver a galeria** mostra redes prontas: um clique abre uma cópia só sua. Abaixo delas, **Da galeria ou de uma URL…** abre um de 11 modelos clássicos,
  com autores, licença e fonte, ou um arquivo em qualquer endereço `https`. Quem baixa é o seu navegador, nunca o servidor. **De uma URL…**, abaixo dos
  cartões, e o menu **Arquivo** do editor abrem a mesma janela. Até a 1.2.0, o próprio cartão se chama **Da galeria ou de uma URL…**.
- **Exemplos** abre uma cópia da Clínica de tórax (Asia), do Irrigador, da Prospecção de petróleo ou de Alarm.
  Cada visitante recebe uma cópia só sua: o que você informa ou muda nunca aparece para outro visitante
  que abra o mesmo exemplo. Abrir o mesmo exemplo de novo neste navegador reabre a sua cópia enquanto você
  não a editar, para a lista não se encher de cópias. Onde não há contas, quem receber o link de uma rede
  abre a mesma rede, porque o id no link é a chave. Onde há, os exemplos ficam na aba **Galeria**, e você
  [compartilha uma rede](#compartilhar-uma-rede) com um link feito para isso.
- A lista abaixo mostra as suas redes recentes, das mais novas para as mais antigas, para você
  encontrar uma rede de novo. Em um servidor público ela traz só as redes que este navegador abriu (o título
  diz "Suas redes recentes (neste navegador)"): outro navegador ou aparelho não as mostra. Um servidor que
  lista as suas redes, como um no seu computador, mostra todas em "Redes neste servidor". Onde é possível entrar
  em uma conta, a lista tem [abas](#suas-redes).
- **Excluir** apaga uma rede que você criou neste navegador, depois de confirmar. A linha passa a
  oferecer **Restaurar** por alguns dias (7 por padrão). Uma cópia de exemplo que ninguém editou não pode
  ser excluída, porque outras pessoas podem estar com ela aberta.
- Abaixo da linha de conexão, a página inicial mostra as versões do editor web e do núcleo do UnBBayes
  em que ele roda. Inclua-as ao relatar um problema.

![A linha de uma rede excluída oferece Restaurar](../assets/user-guide/web-pt/delete.png)

## O editor

![Asia com X observado como yes e A descartado como yes](../assets/user-guide/web-pt/editor.png)

- **Barra superior:** o logo e o nome do UnBBayes, que levam de volta à página inicial; o nome da rede:
  clique nele, ou tecle F2, para renomear a rede (Enter mantém o novo nome, Esc cancela); **Buscar**
  (⌘K / Ctrl+K), **Desfazer** e **Refazer**, **Limpar evidências**, **Arquivo** (Nova rede, Abrir um
  arquivo…), **Exportar**, o tema claro ou escuro, e a ajuda. Passe o mouse sobre um botão, ou chegue a
  ele com Tab, para ver o que ele faz e o seu atalho. Em uma janela estreita, a barra mantém o nome
  da rede, **Desfazer** e **Refazer**, e o botão com três pontos (**Mais**) traz os outros comandos. No celular,
  **Desfazer** e **Refazer** também ficam ali.
- **Barra de ferramentas** (à esquerda): selecionar (V), nó de chance (N), nó de decisão (D), nó
  de utilidade (U); mostrar o painel de evidências, o painel de análise e a lista de nós; zoom e ajustar
  a rede à tela.
  O navegador lembra se o painel de evidências estava aberto. No celular ele sempre começa fechado, para você ver primeiro a
  rede toda, e o que você faz ali não muda o que encontra em uma tela larga.
- **Canvas:** cada nó é um cartão com seus estados e barras de crença, nas cores do desktop. As barras têm uma
  cor só, com o estado mais provável em azul. Verde quer dizer apenas que você observou algo, e a evidência
  incerta tem contorno verde tracejado e *≈ evidência suave*. (Até a versão 1.2.0, as barras vão do azul ao verde.)
  **Crenças** e **Compacta** alternam entre cartões completos e só os nomes.
- **Barra de status:** a conexão, o tamanho da rede, P(evidência) e uma dica da ferramenta atual.

![Renomeando a rede pelo título na barra superior](../assets/user-guide/web-pt/rename.png)

![A dica do botão de nó de chance](../assets/user-guide/web-pt/tooltip.png)

Para construir uma rede, escolha uma ferramenta de nó e clique no canvas, ou clique duas vezes no
canvas. Arraste da parte de baixo de um nó até o topo de outro para adicionar um arco. Selecione um nó ou
um arco e pressione Delete para removê-lo. **Organizar automaticamente** (L) arruma a rede.

Arraste um nó para movê-lo. As teclas de seta também movem os nós selecionados, em passos pequenos, ou maiores com Shift.
Vários toques seguidos são um só passo para **Desfazer**.

Toda edição pode ser desfeita com **Desfazer** (⌘Z / Ctrl+Z) e refeita com **Refazer** (⇧⌘Z / Ctrl+Y).
Se você abrir a mesma rede em duas abas, as duas veem cada mudança.

Uma rede grande pode levar alguns minutos para abrir em uma conexão lenta. O que outras pessoas mudam enquanto isso já aparece quando ela abre.

Em uma rede muito grande, uma edição pode ser grande demais para desfazer de uma vez. Antes de remover ou recortar
tanto assim, o editor pergunta, e você pode cancelar e exportar a rede antes. Depois de qualquer outra edição desse
tipo, ele avisa que o desfazer recomeça. Uma alteração que é ela mesma grande demais não é feita, e o editor avisa:
faça-a em partes menores ou use o aplicativo para computador. As alterações seguintes são salvas normalmente.

Se o servidor recusar uma edição, só ela se perde: **Desfazer** ainda desfaz as anteriores.

### No celular ou no tablet

Em uma janela com menos de 960 pixels de largura, o painel de evidências, a análise e o painel do nó escolhido aparecem um por vez, para a
rede manter o seu espaço: ao lado dela, ou embaixo dela em uma janela com menos de 600 pixels.

- **Escolha um nó** pelo nome no canvas, no painel de evidências ou com **Buscar**: o painel dele abre, e o nó continua à vista.
  No canvas, aproxime com dois dedos até conseguir ler os nomes antes de tocar em um.
- **O último painel que você abriu fica à vista.** Os outros esperam: **Fechar**, ou um toque no canvas vazio, traz de volta o painel de evidências como você o
  deixou, com a mesma aba, o mesmo lugar na lista e o que você digitou.
- **Os botões da barra de ferramentas** trazem um painel de volta ou ocultam o que está à vista.

### Quando uma alteração ainda não foi salva

Cada alteração é salva no servidor na hora, e a barra de status diz **Conectado**. Se isso demora mais de 2 segundos, ela diz
**Salvando alterações…**, ou **Conectando… alterações ainda não salvas** enquanto não há conexão. Até lá, ninguém mais vê a alteração.

- **Você pode recarregar a página ou sair dela.** As alterações que ainda não foram salvas ficam neste navegador e são feitas quando você abre a rede
  aqui de novo. Se uma delas esperou mais de 2 segundos, o navegador pergunta antes se você quer sair.
- **Uma alteração só é feita se aquilo que ela muda continua como estava.** Caso contrário, uma lista diz quais alterações não puderam ser feitas e por quê.
- **De quem são as alterações:** as que você fez com a conta aberta esperam pela sua conta. As que foram feitas sem conta esperam por este navegador.
- **Depois de 30 dias** elas são apagadas. Se o navegador não consegue guardar nada, ele pergunta antes de você sair, porque as alterações se perderiam.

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
Se duas opções são igualmente boas, as duas ficam em negrito.

Numa decisão que vem depois de outra ainda em aberto, o número de uma opção é a maior utilidade esperada que você ainda
pode alcançar se ficar com essa opção desde já, não importa o que descubra antes, e escolher a melhor opção em todas as
outras decisões. Tome as decisões na ordem delas, e cada uma mostra o que escolher naquele momento.

Uma opção que mostra **impossível** não pode ser verdadeira junto com as evidências e por isso não tem utilidade esperada.
Depois de observar uma das opções, as outras mostram **–**: nada é calculado para uma opção que não foi escolhida.
A opção que você escolheu fica então marcada como observada, como um estado de qualquer outro nó. Ela não é mais marcada como a melhor, porque nada mais é comparado.
Opções que mostram **?** ainda não têm número, porque parte das evidências depende de outra decisão ainda em aberto. A barra
de status diz o que fazer.

Se parte das evidências depende de uma decisão ainda em aberto, tome essa decisão primeiro. Até lá, os números dela
respondem a um "e se" e não dizem qual opção escolher. Cada número conta só os casos que terminam com esta evidência. Uma
opção pode parecer boa porque os casos ruins dela ficam de fora. Por isso nenhuma opção fica em negrito nem tem barra, e a barra de status diz por quê.

Enquanto uma decisão está em aberto, as probabilidades são as que você teria se a opção tivesse sido sorteada, todas com a
mesma chance, e você não soubesse qual saiu. Isso vale para os outros nós e para a probabilidade da evidência. Para ver as
probabilidades com uma opção, escolha essa opção.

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
  Com vários nós assim, cada um fica com os seus números, e o resto da rede muda o mínimo possível. As outras evidências são
  usadas primeiro.
  Em uma rede grande, isso pode demorar demais: depois de 20 segundos o servidor para, avisa e mantém as evidências como estavam.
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

## Visitantes e contas

Esta parte trata dos servidores em que é possível entrar em uma conta: a barra superior tem o botão **Entrar** na ponta direita. O caminho passo a passo está no
[passo 11 do tutorial](tutorial-web.md#11-entre-na-sua-conta-e-compartilhe-a-rede). Um servidor que você mesmo roda só tem contas se você
[ligar o login](web-hosting.md#login-no-seu-próprio-servidor).
Em web.unbbayes.org, é preciso ter pelo menos 17 anos para criar uma conta.

### Usar como visitante

Você pode usar o editor sem entrar. Só o navegador que criou a rede de um visitante consegue abri-la: o endereço dela não
funciona em nenhum outro lugar. Estes são os limites, a não ser que quem opera o servidor os tenha mudado:

| | Como visitante | Com uma conta |
|---|---|---|
| Redes ao mesmo tempo | 3 | 200 |
| Nós em uma rede | 50 | 1000 |
| Tamanho de um arquivo que você abre | 256 KB | 5 MB |
| Tamanho das tabelas quando a rede é compilada | 1 milhão de células | 10 milhões de células |
| Por quanto tempo uma rede fica guardada | 7 dias depois da última edição | até você excluí-la |
| Compartilhar, e tokens de API | não | sim |

Quando você chega a um limite, uma janela diz qual foi, e nada muda na sua rede. Uma rede excluída não conta, então você pode excluir uma
para abrir espaço. Se você apagar os cookies do navegador, ou fechar uma janela anônima, não será mais possível abrir as redes que criou ali como visitante.

![A janela depois que um visitante abriu um arquivo grande demais](../assets/user-guide/web-pt/guest-limit.png#only-light)
![A janela depois que um visitante abriu um arquivo grande demais](../assets/user-guide/web-pt/guest-limit-dark.png#only-dark)

### Entrar e sair

Clique em **Entrar** e escolha Google, GitHub ou o que mais o servidor oferecer. O UnBBayes guarda o seu nome e um identificador de lá, sem o seu
e-mail e sem nenhuma senha. Se você criou redes como visitante, uma janela pergunta quais **manter**. Essas passam para a sua conta.
As outras ficam para trás: você não consegue abri-las com a conta aberta, e elas são excluídas 7 dias depois da última edição. **Manter…**, na
página inicial, pergunta de novo.

O botão com o seu nome abre o menu da conta, com **Sair** no fim. Sua conta fica aberta por até 90 dias, ou até você passar 14 dias sem
usar o editor. Se a sessão terminar enquanto você edita, o editor avisa. As alterações que ainda não tinham sido salvas ficam naquele navegador por 30 dias
e são salvas quando você entra com a mesma conta e abre a rede. O resto está em [Quando uma alteração ainda não foi salva](#quando-uma-alteração-ainda-não-foi-salva).

### Suas redes

A página inicial tem três abas:

- **Minhas redes** tem as redes que são suas. Digite em **Buscar nas minhas redes** para achar uma pelo nome. **Compartilhar** e **Excluir** ficam na linha
  dela. Uma rede excluída continua na lista com **Restaurar** e o dia em que some, por padrão 7 dias depois. Enquanto está excluída, as pessoas com quem
  você a compartilhou não conseguem abri-la.
- **Compartilhadas comigo** tem as redes de outras pessoas em que você participa, com o nome do dono e o que você pode fazer.
- **Galeria** tem os exemplos.

Abaixo das suas redes, **Abertas neste navegador** lista as redes que você abriu por um link sem participar. Só aquele navegador conhece essa
lista, e **Limpar lista…** a esvazia.

### Compartilhar uma rede

Uma rede da sua conta é privada até você compartilhá-la. Só o dono pode fazer isso. Clique em **Compartilhar** na barra superior do editor, ou na
linha da rede na página inicial.

![A janela Compartilhar: um link, e Bruno, que participa](../assets/user-guide/web-pt/share.png#only-light)
![A janela Compartilhar: um link, e Bruno, que participa](../assets/user-guide/web-pt/share-dark.png#only-dark)

- **Links.** Escolha **Pode ver** ou **Pode editar** e quando o link termina, e clique em **Novo link**. Copie-o na hora, porque ele só aparece desta
  vez. Quem tiver o link abre a rede sem entrar em uma conta, então mande-o só para quem deve ver. Uma rede pode ter 20 links.
- **Pessoas.** Quem abriu um link e entrou em uma conta pode clicar em **Participar**. A pessoa passa a aparecer aqui, e a rede continua
  aberta para ela quando o link termina. Você pode mudar o que cada pessoa pode fazer, ou usar **Remover**.
- **Para impedir que alguém volte,** revogue os links que a pessoa possa ter *e* remova-a em **Pessoas**. **Revogar** para o link na hora, para todos
  que o abriram, mas quem participa continua. Alguém que você removeu pode voltar com um link que ainda funciona.
- **Só leitura.** Quem só pode ver enxerga as crenças e as tabelas, mas não pode informar evidências. **Só leitura**, na barra superior, tem **Abrir
  uma cópia**: a cópia é da pessoa, sem as evidências, e a original fica como está.
- **Versões anteriores** (#3885). O servidor guarda todas as edições, inclusive as do que foi removido depois. Você e quem pode editar podem ler as versões
  anteriores, por exemplo pela [API REST](tutorial-web-api-rest.md). Quem só pode ver recebe a rede como ela está agora. Para deixar alguém editar sem as
  versões anteriores, [exporte a rede](#copiar-colar-exportar-e-imprimir), abra o arquivo como uma rede nova e compartilhe essa.

Todos que estão com a rede aberta veem cada mudança na hora, inclusive as evidências.

#### Com uma turma

Desde a 1.3.0, você pode primeiro mostrar uma rede e depois deixar a turma trabalhar nela (#3888). O tutorial
[Mostre uma rede à sua turma](tutorial-web-turma.md) passa por isso com imagens. Um link basta:

1. Clique em **Compartilhar** e ligue **Os outros só assistem**. Agora só você pode mudar a rede.
2. Crie um link com **Pode editar** que termine depois da aula e mande-o para todos. Eles veem na hora o que você faz, inclusive as evidências, e não precisam de conta.
3. Quando for a vez deles, clique em **Os outros só assistem**, ao lado do nome da rede, e depois em **Desligar**. Todos trabalham na mesma rede.
   Para voltar a mostrar, ligue de novo.
4. Depois da aula, use **Revogar** no link, se ele ainda não tiver terminado.

Bom saber:

- **A chave só tira.** Os links e os papéis ficam como estão. Quando você desliga, cada pessoa pode fazer o que podia antes, e nada mais.
- **A chave fica ligada até você desligar,** mesmo que você feche o navegador. **Buscar** (⌘K / Ctrl+K) também tem os comandos: **Deixar os outros só assistirem** e **Liberar a edição**.
- **O que alguém estava fazendo** não é salvo por cima do seu trabalho. Uma alteração que o servidor ainda não tinha aparece em uma lista na página da pessoa. O que ela digitou
  no painel do nó continua lá, e ela pode aplicar quando puder editar de novo.
- **Para testar algo por conta própria,** o aluno clica em **Só leitura** e em **Abrir uma cópia**. A cópia é dele.
- **Uma turma grande atrás de uma só conexão de internet:** no máximo 60 editores podem ficar abertos ali ao mesmo tempo, e as pessoas sem conta podem fazer, juntas, 100 edições
  por segundo. Quem mantém o servidor pode [mudar esses limites](#limites-de-segurança).

### Sua conta

**Conta e formas de entrar**, no menu da conta, tem cinco partes:

![A página da conta](../assets/user-guide/web-pt/account.png#only-light)
![A página da conta](../assets/user-guide/web-pt/account-dark.png#only-dark)

- **Nome:** o que as pessoas com quem você compartilha veem.
- **Formas de entrar:** vincule uma segunda. Se você perder a conta do Google ou do GitHub e não tiver outra forma de entrar, ninguém poderá abrir a
  sua conta do UnBBayes para você.
- **Sessões:** **Sair de todos os lugares** encerra a sessão neste navegador e em todos os outros. Os tokens de API continuam funcionando até você revogá-los.
- **Seus dados:** **Baixar meus dados** (#3825) salva um arquivo ZIP. O `data.json` tem o seu nome, as suas formas de entrar, os seus tokens de API (sem os
  segredos), as suas redes com os links de compartilhamento e as pessoas, as redes excluídas que ainda podem ser restauradas e as redes compartilhadas com
  você. Cada rede sua é um arquivo `.net` em `networks/`, que o UnBBayes abre. O `.net` não guarda evidências nem a origem dos números das tabelas (fonte,
  referência, intervalo, contagens), por isso o `data.json` traz os dois com a rede. As redes que outras pessoas compartilharam com você aparecem
  na lista, mas não vêm no arquivo, com a data em que você entrou nelas. O `data.json` também traz as suas sessões abertas (quando você
  entrou e quando as usou pela última vez). As suas próprias edições ficam em `edits.json`, rede por rede, com os horários. Ele não diz quem mais
  editou nem o que fez.
- **Excluir conta** (#3824): veja abaixo.

#### Exclua a sua conta

**Excluir conta…** não pode ser desfeito. Uma janela diz antes o que vai junto com a conta, e você digita o seu nome de exibição para confirmar. Se você
entrou há mais de 10 minutos, ela pede que você entre de novo.

- **Para guardar uma cópia,** clique antes em **Baixar meus dados** na janela, ou [exporte uma rede](#copiar-colar-exportar-e-imprimir).
- **Uma rede que você compartilhou** (#3825) tem uma linha na janela. Se alguém **pode editar** essa rede, você escolhe: passar a rede para essa pessoa ou
  excluí-la para todos. Nada vem escolhido, e o botão só funciona quando todas as linhas têm uma escolha. Se ninguém pode editá-la, ela é excluída. Para
  passá-la adiante, dê antes **Pode editar** a alguém em **Compartilhar**. A pessoa escolhida não é consultada antes.
- **Uma rede que você passa adiante** continua como está, com as pessoas, os links de compartilhamento e o histórico. A nova dona vê uma linha que diz isso,
  e **Passada para você** em **Minhas redes**, até fechar a linha. Quem abre a rede vê o nome da nova dona.
- **Na hora,** são excluídos o seu nome, os IDs dos provedores com que você entra, os seus links de compartilhamento (exceto os das redes que você passar para alguém) e os seus tokens de API. Você sai das redes que
  outras pessoas compartilharam com você; o que você mudou nelas continua lá.
- **As suas redes** fecham na hora e não podem ser restauradas. O servidor as exclui de vez depois do número de dias que a janela diz, 7 na cópia pública.
- **Você pode entrar de novo** depois com a mesma conta do Google ou do GitHub. Aí você recebe uma conta nova, vazia.
- **Outro navegador** que estava sem conexão nesse momento pode ainda ter alterações que não foram salvas. Não é mais possível salvá-las, e esse navegador as esquece
  depois de 30 dias, quando o UnBBayes for aberto ali de novo. Para removê-las na hora, exclua os dados deste site nesse navegador.

![Excluindo uma conta: uma rede compartilhada vai para alguém que pode editá-la](../assets/user-guide/web-pt/delete-account.png#only-light)
![Excluindo uma conta: uma rede compartilhada vai para alguém que pode editá-la](../assets/user-guide/web-pt/delete-account-dark.png#only-dark)


### Tokens de API

Com um token, um script ou o cliente Python trabalha com as suas redes em seu nome, sem o seu navegador. Escolha **Tokens de API** no menu da conta, dê um
nome ao token, escolha o que ele pode fazer (**read**, ou também **write**) e quando expira, e clique em **Criar token**. Ele só aparece uma vez.

![Criando um token](../assets/user-guide/web-pt/tokens.png#only-light)
![Criando um token](../assets/user-guide/web-pt/tokens-dark.png#only-dark)

Guarde-o como uma senha: ponha-o na variável de ambiente `UNBBAYES_TOKEN`, nunca em um notebook ou em um arquivo que você compartilha. Um script o envia como
`Authorization: Bearer <token>` para `/api/v1`. **Revogar** encerra um token na hora. Uma conta pode ter 20, cada um por no máximo um ano.

### Redes de antes das contas

As redes que um servidor já tinha antes de ter contas ainda não são de ninguém. Quem tiver o link pode abri-las e editá-las até a data que aparece na linha
acima do canvas. A cópia pública dá 90 dias.

- **Você a criou, neste navegador:** entre e clique em **Reivindicar**. A rede passa a ser privada e sua, e o link antigo deixa de funcionar para os outros.
- **Você só tem o link:** entre e clique em **Salvar uma cópia na minha conta**. A cópia não tem as evidências.

Depois da data o link para de funcionar, e uma rede que ninguém reivindicou é excluída 7 dias depois.

## Privacidade

O que a cópia pública em <https://web.unbbayes.org> conta e guarda (a página inicial aponta para cá). As cópias que você roda por conta própria não enviam nada.

- **Contagem de visitas.** O GoatCounter conta visualizações de página. O GoatCounter não define cookie e recebe só o nome fixo de uma página: nunca o link, o nome ou o conteúdo de uma rede.
- **Um cookie técnico.** A hospedagem (Google Cloud Run) define o `GAESA`, para afinidade de sessão, por cerca de 30 dias. Ele não carrega informação sobre você.
- **O armazenamento do seu navegador.** Suas redes recentes, as chaves para editar as que você criou, as suas cópias dos exemplos, as suas preferências de exibição (tema, painéis) e as alterações que não tinham sido salvas quando você saiu da página (por no máximo 30 dias) ficam guardadas só no armazenamento local deste navegador; o seu nome de autor do histórico de edições fica no armazenamento de sessão da aba. Nada disso é enviado para outro lugar; as alterações vão para o servidor quando você abre a rede de novo.
- **Onde é possível entrar em uma conta,** o servidor também define os cookies de que precisa para manter a sua conta aberta, abrir as suas redes de visitante e proteger formulários. O que uma conta guarda, e por quanto
  tempo, está no **Aviso de privacidade** do site. A janela para entrar e o menu da conta apontam para ele.

## Limitações conhecidas

- **Nós contínuos são só para leitura:** uma rede com nós contínuos abre e mostra a distribuição de cada nó, mas o
  editor web ainda não altera esses nós nem calcula crenças para essa rede; use o programa de desktop. Também não dá
  para remover um pai de um nó contínuo nem mudar os estados dele, nem criar ou remover um arco de um nó contínuo: o
  editor diz por quê, e nada muda. (Até a 1.2.0, a mensagem vem em inglês e **Desfazer** pode perder as alterações anteriores.)
- **Até a 1.2.0, excluir a sua conta exclui também as redes que você compartilhou.** Nela não dá para passá-las a outra pessoa nem para baixar tudo de uma vez (#3825).
- **API REST v1 na cópia pública:** só enquanto o login estiver ligado lá, com um [token de API](#tokens-de-api). Em um servidor sem
  login, todo chamador REST é o mesmo autor anônimo, `rest`.
- **Ainda não está no editor web:** aprendizagem a partir de dados e os plug-ins (MEBN, OOBN, MSBN, PRM e
  outros) só existem no programa de desktop. O plano da primeira versão, e o que ainda falta em relação ao
  desktop, está na [issue #974](https://github.com/UnBBayes/unbbayes/issues/974).
- **Servidores sem login e limites de segurança:** veja abaixo.

## Limites de segurança

Um servidor sem login (o padrão) deve rodar no seu próprio computador, ou em uma rede privada em que você confie: quem alcança o
servidor pode ler e alterar todas as redes. Para deixar outras pessoas entrarem, [ligue o login](web-hosting.md#login-no-seu-próprio-servidor). O jar e o arquivo compose só escutam em `127.0.0.1`.
A exceção é a cópia pública (**Experimente online**, no começo desta página): enquanto ela não tem login,
qualquer pessoa com o link de uma rede pode abri-la e editá-la, e excluir está desligado lá. Cada
conexão de internet tem no máximo 60 editores abertos e 60 redes novas em seguida, depois 10 por minuto. A lista de redes mostra só modelos
selecionados da galeria, nenhum ainda (`UNBBAYES_WEB_LIST_NETWORKS=gallery`, desde a Web 1.0.0-rc5): ninguém acha as suas
redes pela lista, mas o link ainda abre a rede. Se você opera um servidor que outras pessoas alcançam, configure
isso também: veja o [aviso de segurança](seguranca-lista-redes-web.md). Por isso o servidor também se protege contra um
cliente que o esgote. Os limites (com o padrão) são propriedades `unbbayes.web.limits.*`, que se mudam em
`application.properties`, com `--unbbayes.web.limits.<nome>=<valor>` ou por variável de ambiente
(`UNBBAYES_WEB_LIMITS_NETWORKS=100`); o servidor registra os limites ao iniciar.

| Propriedade | Padrão | Ao exceder |
|---|---|---|
| `networks` | 200 | criar ou importar é recusado (`507`, `network_limit`): apague redes |
| `create-per-minute` | 10 | por conta, e por endereço para quem não tem conta: `429` com `Retry-After` |
| `address.create-burst` | 60 | quantas redes as pessoas sem conta atrás de um endereço podem criar ou importar em seguida, para uma turma entrar de uma vez; depois vale `create-per-minute` (desde a Web 1.2.0) |
| `edits-per-second` / `edit-burst` | 20 / 50 | por pessoa, no WebSocket: resposta `busy` com `retryAfterMs`; o editor envia a edição de novo sozinho. Com o login ligado, uma chamada à API REST que edita, renomeia, consulta ou executa uma ação com `POST` conta no mesmo limite e recebe `429` com `Retry-After` (desde a Web 1.2.0). Um lote conta como uma |
| `address.edits-per-second` / `address.edit-burst` | 100 / 300 | a mesma resposta, para todas as pessoas sem conta atrás de um endereço, juntas (desde a Web 1.2.0) |
| `connections-per-client` | 10 | editores abertos por pessoa: a conexão é fechada (4429) com o motivo |
| `connections-per-address` | 60 | editores abertos de todas as pessoas atrás de um endereço, juntas, com ou sem conta: fechada com 4430 (desde a Web 1.2.0) |
| `connections` | 180 | editores abertos no servidor inteiro: fechada com 4431 (desde a Web 1.2.0). Se a hospedagem limita quantas requisições entram ao mesmo tempo, deixe este número abaixo do dela, porque cada editor aberto é uma: assim as páginas ainda abrem quando não há lugar para mais um editor |
| `ops-per-network` | 20 000 | a edição é recusada (`op_limit`): exporte e importe como nova rede |
| `storage-bytes` | 1 GB | criar e editar são recusados (`storage_limit`) |
| `body-bytes` | 1 MB | `413`; o envio de arquivo continua em 5 MB |
| `compile-cells` | 10 milhões | a compilação é recusada antes de alocar, nomeando a maior clique |
| `open-networks` / `idle-minutes` | 150 / 30 | transparente: a rede menos usada é descarregada e recarregada do registro no próximo uso |

"Pessoa" é a conta, em todos os aparelhos; sem conta, é o navegador (pelo cookie de visitante ou de quem abriu um link de
compartilhamento). Assim, uma turma atrás de um só endereço não divide um único limite. Quem não tem nada disso, e todos
quando o login está desligado, contam só pelo endereço. Um editor sem lugar diz o motivo e se conecta sozinho quando
houver lugar.

"Cliente" é o endereço remoto da conexão; atrás de um proxy, defina `unbbayes.web.trust-proxy=true` para
usar o último endereço do `X-Forwarded-For` (o que o proxy acrescentou; os anteriores vêm do cliente e
podem ser forjados). Isso supõe um único proxy confiável na frente. O servidor só escuta em `127.0.0.1` e se recusa a iniciar em outro endereço sem
`unbbayes.web.allow-remote=true` (a imagem Docker já define isso, e o `compose.yaml` publica a porta só em
`127.0.0.1`). Detalhes em inglês: `docs/developer/web-limits.md`.

**Excluir redes** (#1261, #1283). Sem login, só o navegador que criou uma rede pode excluí-la, e
uma rede excluída pode ser restaurada por 7 dias (`unbbayes.web.delete.retention`); depois disso some de
vez. Uma cópia de exemplo que ninguém editou não pode ser excluída.

