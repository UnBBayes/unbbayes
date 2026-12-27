# Instalar e executar

O UnBBayes é um programa Java para desktop. Você precisa de um Java instalado e do zip da versão publicada
ou de uma compilação a partir do código-fonte. Os passos são os mesmos no Windows, no macOS e no Linux.

*In English: [Install and run](../get-started/install.md).*

## 1. Instale o Java

O UnBBayes precisa do **Java 21 ou mais novo**; as versões antes da 5.0 também funcionavam com versões mais antigas.
Instale um Java 21 (JRE ou JDK), por exemplo o [Eclipse Temurin](https://adoptium.net/) 21. Os pacotes para desktop já
trazem o próprio Java: com um deles, pule este passo. Confira:

```sh
java -version
```

Se o comando não for encontrado, instale um JDK ou JRE e abra um novo terminal.

## 2. Obtenha o UnBBayes

### Opção A: o zip da versão publicada

As versões são publicadas no GitHub. Abaixo, `<versão>` é o número que aparece na página da versão.

1. Baixe `unbbayes-<versão>.zip` da versão atual do núcleo, com link na
   [página de download](https://unbbayes.org/download/#products).
   A mesma página tem os ZIPs dos plug-ins e o `SHA256SUMS.txt`, para conferir os arquivos baixados
   (`shasum -a 256 -c SHA256SUMS.txt` no macOS e no Linux). As mudanças estão em
   [Novidades](novidades/index.md).
2. Descompacte onde quiser. Você terá uma pasta `unbbayes-<versão>/` com:

    | Arquivo ou pasta | O que é |
    |---|---|
    | `unbbayes.jar` | o programa |
    | `lib/` | as bibliotecas de que ele precisa (mantenha ao lado do jar) |
    | `plugins/` | os plug-ins básicos: formatos `.net`, `.dne` e XMLBIF |
    | `examples/bn/` | redes de exemplo, em `net/`, `dne/` e `xml-bif/` |
    | `unbbayes.bat`, `unbbayes.sh` | lançadores para Windows e Linux/macOS |
    | `LICENSE.txt`, `RELEASE.txt` | licença e notas da versão |

3. Opcional: para acrescentar um plug-in (MEBN, aprendizagem, amostragem e outros), baixe o ZIP dele na mesma
   página e descompacte-o dentro da pasta `plugins/`. As notas da versão dizem quais plug-ins precisam de outro.
   Se um plug-in precisa de outro que você não instalou, o UnBBayes mostra um aviso ao iniciar (uma vez por
   sessão) com o nome do plug-in e do que ele precisa: descompacte o ZIP desse outro também e reinicie.
   O UnBBayes 5 não carrega plug-ins feitos para o UnBBayes 4: o aviso diz quais são, e você instala os ZIPs mais novos deles.

Versões antigas, até a 4.22.18 (2020), estão no [SourceForge](https://sourceforge.net/projects/unbbayes/files/).

### Opção B: compilar a partir do código-fonte

Você precisa do [Git](https://git-scm.com/), do JDK 21 e do [Maven](https://maven.apache.org/) 3.

```sh
git clone https://github.com/UnBBayes/unbbayes.git
cd unbbayes
mvn -DskipTests -Dgit.commit="$(git rev-parse --short HEAD)" package assembly:single
```

Isso gera `target/unbbayes-<versão>-dist.zip`, com a mesma estrutura do zip publicado, exceto que o jar
mantém a versão no nome (`unbbayes-<versão>.jar`). Descompacte-o e siga abaixo; os lançadores encontram
qualquer um dos dois nomes.
A parte `-Dgit.commit` coloca o commit curto do git no ID da compilação que Ajuda > Sobre mostra; sem ela, o ID
termina em `unknown`.

!!! note "Observação"
    O jar em `target/` sozinho não inicia: ele procura as bibliotecas numa pasta `lib/` ao seu lado, que
    só existe no zip.

## 3. Inicie o UnBBayes

Na pasta descompactada, execute o lançador:

=== "Windows"

    Dê um duplo clique em `unbbayes.bat` ou, num prompt de comando:

    ```bat
    cd unbbayes-<versão>
    unbbayes.bat
    ```

=== "Linux e macOS"

    ```sh
    cd unbbayes-<versão>
    ./unbbayes.sh
    ```

=== "Qualquer sistema"

    ```sh
    cd unbbayes-<versão>
    java -jar unbbayes.jar
    ```

Os lançadores executam `java -jar` com mais memória (`-Xms128M -Xmx1024M`) e uma configuração de XML usada
ao salvar arquivos XMLBIF, e acham os plug-ins na própria pasta, então funcionam a partir de qualquer pasta.
Redes grandes podem precisar de mais memória: aumente o `-Xmx`, por exemplo `java -Xmx4g -jar unbbayes.jar`
ou `JAVA_OPTS=-Xmx4g ./unbbayes.sh`.

A janela principal abre com os menus **Arquivo**, **Editar**, **Exibir**, **Janela**, **Plugins** e **Ajuda**
(em inglês: File, Edit, View, Window, Plugins, Help). **Ajuda → Guia do usuário** abre este site. Continue em
[Sua primeira rede bayesiana](primeira-rede.md).

![A janela principal com asia.net aberta](../assets/whats-new/4.38.64/after-pt/light/02-edit.png#only-light)
![A janela principal com asia.net aberta](../assets/whats-new/4.38.64/after-pt/dark/02-edit.png#only-dark)

### Idioma

Menus e mensagens aparecem em português ou em inglês, conforme o idioma do sistema. Para escolher, passe o
idioma ao Java antes do `-jar`:

```sh
java -Duser.language=pt -jar unbbayes.jar   # português
java -Duser.language=en -jar unbbayes.jar   # English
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
java -jar unbbayes.jar -gui -n examples/bn/net/asia.net
```

## Problemas comuns

- **Nada acontece ao dar duplo clique no jar ou no `.bat`.** Execute pelo terminal para ver o erro. Se o
  `java` não for encontrado, instale o Java (passo 1).
- **`UnsupportedClassVersionError: unbbayes/Main has been compiled by a more recent version of the Java Runtime`.** O seu
  Java é mais antigo que o 21: instale o Java 21 (passo 1). Se já instalou, `java -version` mostra qual está em uso.
- **Mensagens no console ao iniciar**, como `log4j:WARN No appenders could be found`,
  `java.io.FileNotFoundException: config.cfg` ou `Error reading base plugin name from application.properties`.
  Elas não impedem o UnBBayes de funcionar e podem ser ignoradas.
- **`clique of N cells exceeds the 2^31 table limit` ao compilar uma rede.** A compilação cria uma tabela de
  probabilidade para cada clique da árvore de junção, e uma tabela não pode ter mais de 2^31 - 1 células
  (cerca de 2,1 bilhões). `N` é o tamanho que esta rede exigiria, o produto dos números de estados dos nós do
  seu maior clique. A rede é grande demais para inferência exata, então nenhuma configuração de memória
  resolve: remova ou una nós, reduza o número de estados dos nós com mais estados, remova arcos ou avalie
  com amostragem em vez de inferência exata. Antes do UnBBayes 4.50.0 isso aparecia como
  `java.lang.NegativeArraySizeException`.
