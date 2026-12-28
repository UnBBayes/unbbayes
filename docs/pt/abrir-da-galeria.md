# Abrir um modelo da galeria

!!! note "Chega na 4.50.0"
    Esta página descreve **Arquivo > Abrir da galeria...** e **Arquivo > Baixar todos os modelos da galeria...**, novos na próxima versão do núcleo (issue #1801).

A galeria lista redes bayesianas clássicas (Asia, ALARM, CHILD, Hailfinder e outras) e, a partir da primeira versão do núcleo depois da 4.55.0, 16 modelos do [repositório da BNMA](https://bnma.co/bnrepo/). O UnBBayes **baixa o modelo que você escolhe, no seu computador**, confere se o arquivo é o esperado e o abre.

- **Uma rede clássica** vem da sua própria fonte, o repositório do bnlearn.
- **Um modelo do repositório da BNMA** vem como uma cópia que nós convertemos e conferimos, do repositório do UnBBayes no GitHub. O painel mostra os autores, a página deles, a licença e o que mudamos.

## Abrir um modelo

Escolha **Arquivo > Abrir da galeria...**.

![A janela Abrir da galeria, com Brown trout selecionado](../assets/gallery-desktop/open-from-gallery-pt.png#only-light)
![A janela Abrir da galeria, com Brown trout selecionado](../assets/gallery-desktop/open-from-gallery-pt-dark.png#only-dark)

1. Digite na caixa de busca para reduzir a lista e escolha um modelo. A busca olha o nome, os autores, a linha que diz do que o modelo trata e a palavra *decisões*; acentos e maiúsculas não fazem diferença. O painel à direita mostra quem fez o modelo, como citá-lo, **de onde ele vem e a sua licença**, antes de qualquer download. A marca ao lado do nome é `LGPL` (arquivo do próprio UnBBayes), `CC BY` (os autores escolheram essa licença), um visto (a fonte permite redistribuir) ou um traço (a licença não é declarada); o texto completo está sempre no painel.
2. Clique em **Abrir**. A janela mostra o download e depois abre a rede numa janela nova.

**O que é conferido.** Todo modelo da lista tem um SHA-256 fixado: a impressão digital do arquivo como ele estava quando a galeria foi revisada. Se o arquivo na fonte for outro, o UnBBayes **não abre nada** e avisa (a fonte pode tê-lo alterado, e a galeria precisa ser revisada antes). Outras mensagens: sem conexão com a internet, a fonte não respondeu (com **Tentar de novo**), arquivo acima do limite de tamanho e arquivo que não pode ser lido como rede. Cancelar, Esc ou o botão de fechar interrompem um download.

## Abrir um arquivo de qualquer endereço

Escolha **Um endereço (URL)**, digite um endereço https e clique em **Abrir**. Esse arquivo não tem impressão digital para comparar, então **abre sem conferência**; a janela avisa. Use só com fontes em que você confia.

## Baixar todos os modelos da galeria

Escolha **Arquivo > Baixar todos os modelos da galeria...** para baixar todos de uma vez, por exemplo para trabalhar sem internet.

![A janela Baixar todos os modelos da galeria](../assets/gallery-desktop/get-all-pt.png#only-light)
![A janela Baixar todos os modelos da galeria](../assets/gallery-desktop/get-all-pt-dark.png#only-dark)

- Cada modelo é salvo na sua própria pasta em `~/.unbbayes/examples/gallery/` (use **Alterar...** para outra), como `<id>/<id>.net`, com um `CREDITS.txt` que registra o crédito, a fonte, a licença e o SHA-256.
- Cada linha mostra o estado: aguardando, baixando, salvo, já atualizado (mesma impressão digital, nada é baixado de novo) ou ignorado com o motivo. Um modelo cuja fonte está fora do ar é ignorado e os outros continuam.
- **Cancelar** para depois do modelo atual e mantém o que já foi feito. No fim, **Abrir pasta** mostra os arquivos e **Copiar relatório** copia o que foi ignorado, para um relato de erro.
