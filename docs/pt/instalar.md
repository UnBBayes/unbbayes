# Instalar e executar

O UnBBayes é um programa Java para desktop. Sem Java próprio? Use o [aplicativo de desktop com Java incluído](aplicativo-desktop.md). Caso contrário, você precisa de um Java instalado e do zip da versão publicada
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

Os plug-ins (MEBN, aprendizagem, amostragem e outros) são adicionados com o UnBBayes já funcionando: veja
[Adicione um plug-in](#4-adicione-um-plug-in).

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

## 4. Adicione um plug-in

!!! note "Observação"
    O UnBBayes 5.0 ainda não saiu. Com o UnBBayes 4, adicione um plug-in [à mão](#à-mão).

Um plug-in acrescenta um tipo de modelo, uma forma de calcular ou uma ferramenta. O UnBBayes 5 instala, atualiza e
remove plug-ins numa janela só: **Plugins > Gerenciar plug-ins…**. Ela precisa da internet.

### Instale um

1. Abra **Plugins > Gerenciar plug-ins…** e escolha **Mais plug-ins**. Para achar um, digite em **Buscar plug-ins…**.
2. Clique em **Instalar** ao lado do nome. Se a linha diz *Instala também* ou *Atualiza também*, esses vêm
   junto. A lista avisa quando os plug-ins são experimentais: eles ainda podem mudar.
3. Clique em **Reiniciar o UnBBayes** quando quiser. O plug-in aparece depois de reiniciar, e até lá **Desfazer**
   volta atrás. O UnBBayes pergunta sobre o trabalho não salvo antes de fechar.

As figuras são exemplos: a sua lista e as versões serão outras.

![O gerenciador de plug-ins em Mais plug-ins: cada plug-in por tema, com uma frase e um botão Instalar](../assets/plugin-manager/light/more-pt.png#only-light)
![O gerenciador de plug-ins em Mais plug-ins: cada plug-in por tema, com uma frase e um botão Instalar](../assets/plugin-manager/dark/more-pt.png#only-dark)

Clique no nome de um plug-in para abrir a página dele: para que serve, onde fica no UnBBayes, do que precisa, o
tutorial e o que há de novo.

![A página da amostragem de Gibbs: versão, tamanho, onde fica, do que precisa, para que serve e o tutorial](../assets/plugin-manager/light/page-pt.png#only-light)
![A página da amostragem de Gibbs: versão, tamanho, onde fica, do que precisa, para que serve e o tutorial](../assets/plugin-manager/dark/page-pt.png#only-dark)

### Atualize ou remova um

**Instalados** mostra o que você tem. Quando há versões novas, a caixa no alto tem **Atualizar todos**, e cada linha
tem **Atualizar**. Seus modelos não mudam. **Remover** fica na página de um plug-in que você instalou; os que vêm
com o UnBBayes ficam. Um plug-in que não está em uso
aparece no alto, em *Precisam de atenção*, com o motivo.

![O gerenciador de plug-ins em Instalados: uma caixa com Atualizar todos, os plug-ins que precisam de atenção e depois cada plug-in por tema](../assets/plugin-manager/light/installed-pt.png#only-light)
![O gerenciador de plug-ins em Instalados: uma caixa com Atualizar todos, os plug-ins que precisam de atenção e depois cada plug-in por tema](../assets/plugin-manager/dark/installed-pt.png#only-dark)

Se você vem do UnBBayes 4, um plug-in que você descompactou dentro da pasta do UnBBayes antigo não é visto pelo
UnBBayes 5: instale-o de novo aqui. [Plug-ins](plugins.md) explica as pastas.

### À mão

Faça assim sem internet, para um plug-in que não está na janela, ou com o UnBBayes 4.

1. Baixe o ZIP do plug-in na página da versão dele no GitHub. As notas da versão dizem quais plug-ins precisam de
   outro.
2. Descompacte-o numa pasta de plug-ins, de modo que exista `plugins/<plug-in>/plugin.xml`:
    - **UnBBayes 5:** `.unbbayes/5/plugins` na sua pasta pessoal. **Abrir minha pasta de plug-ins**, na parte de baixo
      da janela acima, abre essa pasta.
    - **UnBBayes 4:** a pasta `plugins/` da sua pasta do UnBBayes.
3. Abra o UnBBayes de novo. Se o plug-in precisa de um que não está lá, um aviso no início diz o nome dos dois.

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
