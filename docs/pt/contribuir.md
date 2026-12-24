# Como contribuir

<!-- tutorial-test: unbbayes.docs.ContributingPageTest -->

Esta página leva você de uma cópia do código até um pull request: compilar, executar os testes (também num computador sem
tela) e refazer as figuras da documentação. As regras completas estão em [CONTRIBUTING.md](../../CONTRIBUTING.md), em
inglês. Issues e pull requests também são escritos em inglês.

*In English: [Contributing](../developer/contributing.md).*

!!! success "Verificado por um teste"
    O `ContributingPageTest` executa o teste do passo 3 e compara o resultado com a saída abaixo. Ele também confere se os
    arquivos, os programas e as figuras citados aqui existem. Os comandos foram executados no macOS com o JDK 21 em
    2026-12-24. O comando para Linux é o mesmo que as verificações do projeto usam.

## 1. Escolha o que fazer

- As issues com a etiqueta [`good first issue`](https://github.com/UnBBayes/unbbayes/labels/good%20first%20issue) são
  pequenas e dizem quando estão prontas. Os [projetos com mentoria](../project/mentored-projects.md) (em inglês) são
  maiores e têm um mentor.
- Comente na issue antes de começar, para que duas pessoas não façam o mesmo trabalho.
- Se você encontrou um problema que ainda não tem issue, abra uma primeiro. Problemas de segurança são a exceção: avise
  em particular, como explica o [SECURITY.md](../../SECURITY.md).

## 2. Baixe o código

Você precisa do [Git](https://git-scm.com/), do JDK 21 e do [Maven](https://maven.apache.org/) 3. Faça um fork
[do repositório](https://github.com/UnBBayes/unbbayes) no GitHub, clone o seu fork e crie um branch:

```sh
git clone https://github.com/<your-user>/unbbayes.git
cd unbbayes
git switch -c fix/123-short-description
```

Troque `<your-user>` pelo seu usuário e `123` pelo número da sua issue. Para compilar e iniciar o UnBBayes, veja
[Compilar a partir do código-fonte](instalar.md#opção-b-compilar-a-partir-do-código-fonte).

## 3. Execute os testes

Comece por uma classe de teste. A primeira execução também baixa as bibliotecas, por isso demora mais.

```sh
mvn -B test -Dtest=FirstNetworkPageTest
```

Perto do fim, o Maven mostra:

```text
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
```

Antes de abrir um pull request, execute todos. Alguns testes abrem janelas do UnBBayes, então o comando depende do seu
computador:

| Seu computador | Comando |
|---|---|
| macOS, Windows ou Linux com tela | `mvn -q test` |
| Linux sem tela (um servidor, um contêiner) | `xvfb-run -a mvn -q test` |

O `xvfb-run` dá aos testes uma tela virtual. No Debian e no Ubuntu, `sudo apt-get install xvfb` o instala. Os testes no
GitHub são executados do mesmo jeito.

Os testes de um plug-in ficam na pasta dele, em `modules/`; o comando está em
[CONTRIBUTING.md](../../CONTRIBUTING.md#build-and-test).

## 4. Abra o pull request

1. **A correção de um defeito começa por um teste** que falha sem a correção. Diga no pull request que ele falhava antes.
2. **Atualize a documentação no mesmo pull request** quando mudar algo que uma página descreve. Veja
   [Contributing to the docs](../project/contributing-docs.md) (em inglês).
3. **Acrescente uma nota de versão** para uma novidade ou uma correção: um arquivo pequeno em `release-notes/`, em inglês,
   como mostra o [README](../../release-notes/README.md) da pasta. Mudanças só em testes, na compilação ou na documentação
   não precisam de nota.
4. **Envie o seu branch e abra o pull request.** Cite a issue nele (`Fixes #123`) e diga o que mudou, por quê e como você
   testou.

Se você não é membro do projeto, o GitHub segura as verificações do seu pull request até um mantenedor liberá-las, então é
normal que nada seja executado no começo. A verificação `PR labels` pede duas etiquetas. Se você não puder pôr etiquetas,
deixe-a em vermelho: um mantenedor as acrescenta. Todo pull request é revisado antes de ser aceito.

## 5. Refaça as figuras da documentação

As figuras da janela do UnBBayes são feitas por programas, então uma mudança na interface não obriga ninguém a refazê-las à
mão. Cada programa em [`tools/docs-screenshots`](../../tools/docs-screenshots/README.md) inicia o UnBBayes, faz os passos de
uma página e desenha a janela num arquivo depois de cada passo. Este faz as figuras de
[Your first Bayesian network](../get-started/first-network.md), a página em inglês:

```sh
tools/docs-screenshots/capture.sh FirstNetworkTutorial examples/bn/net/asia.net docs/assets/tutorials/first-network
```

Ele leva cerca de um minuto e grava as mesmas cinco figuras para o tema claro e para o escuro:

```text
light/01-open.png
light/02-table.png
light/03-compiled.png
light/04-xray.png
light/05-explaining-away.png
```

- Para as figuras de [Sua primeira rede bayesiana](primeira-rede.md), acrescente `pt` no fim e use a pasta
  `docs/assets/tutorials/first-network-pt`.
- O programa apaga antes as pastas `light` e `dark` antigas. Olhe as figuras novas antes de fazer o commit.
- No Linux sem tela, ponha `xvfb-run -a` antes do comando.
- Para uma página sobre um plug-in, o programa precisa de uma pasta do UnBBayes com esse plug-in. O
  [README](../../tools/docs-screenshots/README.md) (em inglês) mostra como.

## Próximos passos

- [Arquitetura](arquitetura.md): onde cada coisa está no código.
- [Plug-ins](plugins.md): escreva um plug-in em vez de mudar o próprio UnBBayes.
- Dúvidas: pergunte no [GitHub Discussions](https://github.com/UnBBayes/unbbayes/discussions), na categoria Q&A.
