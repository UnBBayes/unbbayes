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

Cada zip tem entre 130 e 150 MiB (a compilação recusa um zip acima de 150 MiB). O tamanho exato e o SHA-256 de cada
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
macOS e o Windows perguntam uma vez antes de abrir. É esperado; não significa que o arquivo está danificado.

=== "macOS"

    1. No Finder, clique com o botão direito em `UnBBayes.app`, escolha **Abrir** e, no diálogo, **Abrir** de novo.
    2. Se o diálogo não tiver o botão **Abrir** (macOS 15 e posteriores), tente abrir o aplicativo uma vez, depois
       escolha o menu Apple, **Ajustes do Sistema**, **Privacidade e Segurança**, role até **Segurança** e escolha
       **Abrir Mesmo Assim** ao lado de UnBBayes. Confirme com a sua senha.
    3. Dali em diante, dê dois cliques como de costume.

    Os arquivos do programa e os plug-ins estão dentro do aplicativo: clique com o botão direito em `UnBBayes.app`,
    escolha **Mostrar Conteúdo do Pacote**, depois **Contents** e **app**.

=== "Windows"

    1. Dê dois cliques em `UnBBayes\UnBBayes.exe`.
    2. Se aparecer uma janela azul "O Windows protegeu o computador", escolha **Mais informações** e depois
       **Executar assim mesmo**.
    3. Dali em diante, ele abre sem perguntar.

=== "Linux"

    1. Execute `UnBBayes/bin/UnBBayes` em um terminal ou no gerenciador de arquivos.
    2. Se aparecer permissão negada, execute `chmod +x UnBBayes/bin/UnBBayes` uma vez.

A janela que abre é a descrita em [Instalar e executar](instalar.md); continue com
[Sua primeira rede bayesiana](primeira-rede.md).

## Onde ficam os plug-ins

Os plug-ins que vêm com o aplicativo, os mesmos dezesseis com suporte das notas da versão, estão na pasta
`plugins` do próprio aplicativo. Essa pasta é somente leitura de propósito. Para acrescentar um plug-in seu,
descompacte-o em **`~/.unbbayes/plugins`** (na sua pasta pessoal; o UnBBayes cria a pasta na primeira vez que
inicia), de modo que exista `~/.unbbayes/plugins/<plug-in>/plugin.xml`, e reinicie o UnBBayes ou escolha
**Plugins > Recarregar Plugins**. Um plug-in ali com o mesmo id de um que vem com o aplicativo não é carregado: o
UnBBayes avisa e mantém o incluído. [Plug-ins: visão geral](plugins.md) tem os detalhes.

## Atualizar

Não há atualização automática. Uma versão nova é um novo download: baixe o zip, abra e apague a pasta antiga.
Seus plug-ins em `~/.unbbayes/plugins` continuam onde estão.
