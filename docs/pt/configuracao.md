# Onde o UnBBayes guarda suas configurações

<!-- tutorial-test: unbbayes.docs.ConfigurationPageTest -->

O UnBBayes guarda as configurações de cada usuário fora da própria pasta. Assim você pode trocar o UnBBayes por uma
versão mais nova, ou instalá-lo onde não pode escrever, sem perder suas configurações. Esta página diz onde elas
estão, como mudá-las de lugar e como começar de novo sem elas.

*In English: [Where UnBBayes keeps your settings](../reference/configuration.md).*

!!! success "Conferido por um teste"
    O [`ConfigurationPageTest`](../../src/test/java/unbbayes/docs/ConfigurationPageTest.java) compara as opções e a
    pasta do `config.cfg` desta página com o programa a cada compilação.

## Arquivos na sua pasta pessoal

Eles ficam na pasta `.unbbayes`, dentro da sua pasta pessoal: `~/.unbbayes` no macOS e no Linux,
`%USERPROFILE%\.unbbayes` no Windows.

| Arquivo ou pasta | O que guarda | Quando é gravado |
|---|---|---|
| `config.cfg` | a lista de **Arquivo > Arquivos Recentes**, com até 10 arquivos | quando você sai |
| `plugins/` | os plug-ins que você instala só para você (a partir da versão 4.51.0) | a pasta é criada no primeiro início; você põe os plug-ins |
| `examples/gallery/` | os modelos que você baixa com **Arquivo > Baixar todos os modelos da galeria...**, se não escolher outra pasta | quando você os baixa |
| `lessons/` | as redes das [lições do assistente](assistente.md#aprenda-com-uma-lição), de versões anteriores à 4.52.0, com as suas mudanças, se você as salvou | não é mais gravada; os arquivos que já estão lá ficam como estão |
| `assistant.properties` | o provedor, o modelo e a **chave de API** do assistente | quando você salva a configuração do assistente |
| `mln.properties` | o banco de dados do plug-in de [lógica de Markov](mln.md), com a senha | você mesmo escreve |

Outros plug-ins podem guardar arquivos próprios na mesma pasta, como a lista de execuções do plug-in MEBN Learning,
`mebn-learning-runs.jsonl`.

A partir da versão 4.52.0, a rede de uma lição abre como uma cópia ainda sem arquivo, então **Arquivo > Salvar**
pergunta onde guardá-la. Começar a lição de novo nunca muda o que você salvou.

!!! warning "Dois desses arquivos podem guardar segredos"
    O `assistant.properties` pode ter uma chave de API, e o `mln.properties`, a senha de um banco de dados. Deixe os
    dois de fora quando compartilhar a pasta.

O `config.cfg` não é um arquivo de texto, então não dá para editá-lo. Se você ainda não tem o seu, o UnBBayes lê o
`config.cfg` que estiver ao lado do jar, se houver um, e nunca grava nessa cópia.

## Escolhas guardadas pelo Java

Estas, entre outras, ficam nas preferências do próprio Java, e não em `.unbbayes`:

- o tema (**Exibir > Tema**);
- a grade (**Exibir > Mostrar Grade**);
- a ordem da árvore de evidências (**Exibir > Ordem da Árvore de Evidências**).

O Java as guarda em `~/Library/Preferences/com.apple.java.util.prefs.plist` no macOS, em `~/.java/.userPrefs/` no
Linux e no registro no Windows. No macOS, outros programas Java usam o mesmo arquivo; por isso, não o apague.

O que você escolhe em **Opções Globais** não é guardado quando você sai.

## Opções para um só início

Passe estas opções ao Java antes de `-jar`. Elas não ficam guardadas.

| Opção | Efeito |
|---|---|
| `-Dunbbayes.config.dir=PASTA` | lê e grava o `config.cfg` nesta pasta; os outros arquivos continuam onde estão |
| `-Dunbbayes.user.plugins=PASTA` | usa esta pasta no lugar de `~/.unbbayes/plugins` |
| `-Dunbbayes.theme=light` | o tema: `light` (claro), `dark` (escuro) ou `system` (o do sistema) |
| `-Duser.language=pt` | o idioma: `pt` ou `en` |

Por exemplo, para guardar a lista de arquivos recentes em um pen drive, ao lado do UnBBayes, e começar com o tema
escuro:

```sh
java -Dunbbayes.config.dir=settings -Dunbbayes.theme=dark -jar unbbayes.jar
```

As opções que vêm depois do jar, como `-gui` e `-n`, estão em
[Instalar e executar](instalar.md#opções-de-linha-de-comando).

## Começar de novo sem suas configurações

Para limpar a lista de arquivos recentes, saia do UnBBayes e apague o `config.cfg`. Na próxima vez que você sair, o
UnBBayes grava um novo.

Não apague a pasta `.unbbayes` inteira, a não ser que queira perder tudo o que está nela: seus plug-ins, os modelos
baixados, as redes das lições que você mudou, a chave de API, o banco de dados configurado em `mln.properties` e os
arquivos de outros plug-ins.
