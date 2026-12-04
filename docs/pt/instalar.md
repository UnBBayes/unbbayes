# Instalar e executar

O UnBBayes é um programa Java para desktop. Você precisa de um Java instalado e do zip da versão publicada
ou de uma compilação a partir do código-fonte. Os passos são os mesmos no Windows, no macOS e no Linux.

*In English: [Install and run](../get-started/install.md).*

## 1. Instale o Java

O UnBBayes precisa do **Java 8 ou mais recente** (o código é compilado para Java 1.8, veja o `pom.xml`).
Qualquer Java atual serve, por exemplo o [Eclipse Temurin](https://adoptium.net/) 21. Confira:

```sh
java -version
```

Se o comando não for encontrado, instale um JDK ou JRE e abra um novo terminal.

## 2. Obtenha o UnBBayes

### Opção A: o zip da versão publicada

A última versão publicada é a **4.22.18** (março de 2020), no GitHub Releases:

1. Baixe [`unbbayes-4.22.18-dist.zip`](https://github.com/UnBBayes/unbbayes/releases/download/core-4.22.18/unbbayes-4.22.18-dist.zip)
   da [versão core-4.22.18](https://github.com/UnBBayes/unbbayes/releases/tag/core-4.22.18).
   Todas as versões, os plug-ins e as compilações não oficiais (snapshots) estão em
   [Downloads](../get-started/downloads.md) (em inglês). Os mesmos arquivos estão no
   [espelho do SourceForge](https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/4.22.X/).
2. Descompacte onde quiser. Você terá uma pasta `unbbayes-4.22.18/` com:

    | Arquivo ou pasta | O que é |
    |---|---|
    | `unbbayes-4.22.18.jar` | o programa |
    | `lib/` | as bibliotecas de que ele precisa (mantenha ao lado do jar) |
    | `plugins/` | os plug-ins básicos: formatos `.net`, `.dne` e XMLBIF |
    | `examples/bn/` | redes de exemplo, em `net/`, `dne/` e `xml-bif/` |
    | `unbbayes.bat`, `unbbayes.sh` | lançadores para Windows e Linux/macOS |
    | `LICENSE.txt`, `RELEASE.txt` | licença e notas da versão |

A versão publicada é mais antiga que o `main`: não tem as correções nem o novo visual do editor que estão
sendo integrados no GitHub. Para usar o código atual, compile-o (opção B).

### Opção B: compilar a partir do código-fonte

Você precisa do [Git](https://git-scm.com/), de um JDK 8 ou mais recente e do [Maven](https://maven.apache.org/) 3.

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -DskipTests package assembly:single
```

Isso gera `target/unbbayes-<versão>-dist.zip` (por exemplo `unbbayes-4.22.19-SNAPSHOT-dist.zip`), com a
mesma estrutura do zip publicado. Descompacte-o e siga abaixo.

!!! note "Observação"
    O jar em `target/` sozinho não inicia: ele procura as bibliotecas numa pasta `lib/` ao seu lado, que
    só existe no zip.

## 3. Inicie o UnBBayes

Na pasta descompactada, execute o lançador:

=== "Windows"

    Dê um duplo clique em `unbbayes.bat` ou, num prompt de comando:

    ```bat
    cd unbbayes-4.22.18
    unbbayes.bat
    ```

=== "Linux e macOS"

    ```sh
    cd unbbayes-4.22.18
    sh unbbayes.sh
    ```

    (O `unbbayes.sh` não vem marcado como executável no zip, por isso o `sh`.)

=== "Qualquer sistema"

    ```sh
    cd unbbayes-4.22.18
    java -jar unbbayes-4.22.18.jar
    ```

Os lançadores executam `java -jar` com mais memória (`-Xms128M -Xmx1024M`) e uma configuração de XML usada
ao salvar arquivos XMLBIF. Execute-os a partir da pasta descompactada: eles chamam o jar só pelo nome. Redes
grandes podem precisar de mais memória: aumente o `-Xmx`, por exemplo `java -Xmx4g -jar unbbayes-4.22.18.jar`.

A janela principal abre com os menus **Arquivo**, **Exibir**, **Janela**, **Plugins** e **Ajuda** (em
inglês: File, View, Window, Plugins, Help). Continue em [Sua primeira rede bayesiana](primeira-rede.md).

> *Captura de tela pendente (novo visual): o visual do editor está sendo renovado em pull requests abertos.
> Uma imagem da janela principal será adicionada quando eles forem integrados.*

### Idioma

Menus e mensagens aparecem em português ou em inglês, conforme o idioma do sistema. Para escolher, passe o
idioma ao Java antes do `-jar`:

```sh
java -Duser.language=pt -jar unbbayes-4.22.18.jar   # português
java -Duser.language=en -jar unbbayes-4.22.18.jar   # English
```

## Opções de linha de comando

A tabela completa está em [Command-line options](../get-started/install.md#command-line-options). As mais
usadas:

| Opção | Efeito |
|---|---|
| `-gui -n ARQUIVO` | abre a rede `ARQUIVO` no editor |
| `-n ARQUIVO` | sem `-gui`: modo texto, imprime as probabilidades de cada nó |
| `-i ARQUIVO` | modo texto: arquivo de evidências, uma linha `NÓ: ESTADO` por evidência |
| `-q NÓ` | modo texto: imprime só este nó; repita para mais nós |
| `-d` | modo de depuração: mensagens de diagnóstico no console |
| `-h` | imprime a ajuda do modo texto |

```sh
java -jar unbbayes-4.22.18.jar -gui -n examples/bn/net/asia.net
```

## Problemas comuns

- **Nada acontece ao dar duplo clique no jar ou no `.bat`.** Execute pelo terminal para ver o erro. Se o
  `java` não for encontrado, instale o Java (passo 1).
- **Mensagens no console ao iniciar**, como `log4j:WARN No appenders could be found`,
  `java.io.FileNotFoundException: config.cfg` ou `Error reading base plugin name from application.properties`.
  Elas não impedem o UnBBayes de funcionar e podem ser ignoradas.
