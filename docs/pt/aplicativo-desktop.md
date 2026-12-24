# O aplicativo de desktop, com Java incluído

Este é o UnBBayes em um zip por sistema, com o Java dentro: descompacte, abra, nada mais a instalar. Se preferir
usar o seu Java, [Instalar e executar](instalar.md) tem o zip clássico.

*In English: [The desktop app with its own Java](../get-started/desktop-app.md).*

## Qual arquivo baixar

Cada versão do aplicativo de desktop tem quatro arquivos. Baixe o do seu sistema:

| Sistema | Arquivo | Abra |
|---|---|---|
| macOS, Apple silicon (M1 e posteriores) | `unbbayes-<versão>-macos-aarch64.zip` | `UnBBayes.app` |
| macOS, Intel | `unbbayes-<versão>-macos-x64.zip` | `UnBBayes.app` |
| Linux, 64 bits | `unbbayes-<versão>-linux-x64.zip` | `UnBBayes/bin/UnBBayes` |
| Windows, 64 bits | `unbbayes-<versão>-windows-x64.zip` | `UnBBayes\UnBBayes.exe` |

Cada zip tem até 150 MiB (a compilação recusa um maior). O tamanho exato e o SHA-256 de cada
arquivo estão na página da versão, no `SHA256SUMS.txt`, junto dos arquivos: os números são gerados quando a
versão é compilada, por isso não são copiados aqui. [Downloads](../get-started/downloads.md) (em inglês) explica
como achar a versão atual e conferir um arquivo.

Não sabe qual Mac você tem? No menu Apple, escolha **Sobre Este Mac**: um chip chamado M1, M2 ou posterior é Apple
silicon; uma linha com Intel é Intel.

## Confira o download

Compare o SHA-256 do zip com a sua linha no `SHA256SUMS.txt`:

=== "macOS e Linux"

    ```sh
    shasum -a 256 -c SHA256SUMS.txt --ignore-missing
    ```

=== "Windows"

    ```bat
    certutil -hashfile unbbayes-<versão>-windows-x64.zip SHA256
    ```

## Abra pela primeira vez

Descompacte o arquivo em qualquer pasta onde você possa gravar. O aplicativo **ainda não é assinado**, por isso o
macOS e o Windows o barram na primeira vez e você precisa permitir uma vez. É esperado; não significa que o arquivo está danificado.

=== "macOS"

    No macOS 15 e posteriores (as imagens são do macOS 27, em inglês):

    1. Dê dois cliques em `UnBBayes.app`. O macOS avisa que o UnBBayes não foi aberto. Feche o aviso com o botão de
       baixo (**Done**, em inglês), e não com o que move o aplicativo para o Lixo (**Move to Trash**).

        ![O aviso do macOS de que o UnBBayes não foi aberto, com os botões Move to Trash e Done](../assets/desktop-first-open/macos-1-not-opened.png)

    2. Escolha o menu Apple, **Ajustes do Sistema**, **Privacidade e Segurança** e role até **Segurança**. Ao lado do
       aviso de que o UnBBayes foi bloqueado, escolha **Abrir Mesmo Assim** (**Open Anyway**). O botão fica ali por
       cerca de uma hora depois do passo 1; se ele sumiu, repita o passo 1.

        ![A seção Segurança de Privacidade e Segurança, com o botão Open Anyway ao lado da linha do UnBBayes](../assets/desktop-first-open/macos-2-privacy-security.png)

    3. O macOS pergunta se você quer abrir o UnBBayes. Escolha **Abrir Mesmo Assim** (**Open Anyway**). Atenção: o
       botão em destaque é o que move o aplicativo para o Lixo (**Move to Trash**), e não o que abre.

        ![A pergunta do macOS sobre abrir o UnBBayes, com Move to Trash em destaque acima de Open Anyway e Done](../assets/desktop-first-open/macos-3-open-anyway.png)

    4. Confirme com o Touch ID, ou escolha usar a senha (**Use Password...**) e digite o nome e a senha de um
       administrador.

        ![O pedido de Touch ID ou da senha de um administrador, com os botões Use Password e Cancel](../assets/desktop-first-open/macos-4-touch-id.png)

    Dali em diante, dê dois cliques como de costume.

    No macOS 14 e anteriores há um caminho mais curto: clique com o botão direito em `UnBBayes.app`, escolha
    **Abrir** e, no diálogo, **Abrir** de novo. A Apple
    [retirou esse caminho no macOS 15](https://developer.apple.com/news/?id=saqachfa).

    Os arquivos do programa, os plug-ins e os exemplos estão dentro do aplicativo: clique com o botão direito em `UnBBayes.app`,
    escolha **Mostrar Conteúdo do Pacote**, depois **Contents** e **app**.

=== "Windows"

    1. Dê dois cliques em `UnBBayes\UnBBayes.exe`.
    2. Se aparecer uma janela azul "O Windows protegeu o computador", escolha **Mais informações** e depois
       **Executar assim mesmo**.
    3. Dali em diante, ele abre sem perguntar.

=== "Linux"

    1. Execute `UnBBayes/bin/UnBBayes` em um terminal ou no gerenciador de arquivos.
    2. Se aparecer permissão negada, execute `chmod +x UnBBayes/bin/UnBBayes` uma vez.

A janela que abre é a descrita em [Instalar e executar](instalar.md).

## Abra um exemplo

O aplicativo já vem com os exemplos. Enquanto nada está aberto, clique em um deles no meio da janela; **Todos os
exemplos...**, ali mesmo, ou **Arquivo > Abrir exemplo...**, a qualquer momento, mostra todos, inclusive os dos plug-ins.
O exemplo abre como cópia e, ao salvar, o UnBBayes pergunta onde guardar.

![A janela principal sem nenhuma rede aberta: criar uma rede, abrir uma ou experimentar Clínica torácica, Prospecção de petróleo ou Compra de carro](../assets/open-example/1-start-pt-light.png#only-light)
![A janela principal sem nenhuma rede aberta: criar uma rede, abrir uma ou experimentar Clínica torácica, Prospecção de petróleo ou Compra de carro](../assets/open-example/1-start-pt-dark.png#only-dark)

Escolha *Clínica torácica* e continue com [Sua primeira rede bayesiana](primeira-rede.md).

## Onde ficam os plug-ins

Os plug-ins que vêm com o aplicativo, os com suporte citados nas notas da versão, estão na pasta
`plugins` do próprio aplicativo. Essa pasta é somente leitura de propósito. Para acrescentar um plug-in seu,
descompacte-o em **`~/.unbbayes/plugins`** (na sua pasta pessoal; o UnBBayes cria a pasta na primeira vez que
inicia), de modo que exista `~/.unbbayes/plugins/<plug-in>/plugin.xml`, e reinicie o UnBBayes ou escolha
**Plugins > Recarregar Plugins**. Um plug-in ali com o mesmo id de um que vem com o aplicativo não é carregado: o
UnBBayes avisa e mantém o incluído. [Plug-ins: visão geral](plugins.md) tem os detalhes.

## Atualizar

Não há atualização automática. Uma versão nova é um novo download: baixe o zip, abra e apague a pasta antiga.
Seus plug-ins em `~/.unbbayes/plugins` continuam onde estão.
