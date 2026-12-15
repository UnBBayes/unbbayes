# Seu primeiro plug-in, nomes traduzidos e ícones

Esta página resume o que mudou no UnBBayes 4.50.0 para quem escreve plug-ins. O guia completo, em inglês, está em
[My first plug-in](../wiki/my-first-plug-in.md): ele mostra o `plugin.xml`, a classe do módulo e como rodar o
plug-in a partir do código.

## O nome do menu em outros idiomas

No `plugin.xml`, `name` e `description` são um texto cada, em um idioma só. A partir do núcleo 4.50.0
([#552](https://github.com/UnBBayes/unbbayes/issues/552)), um plug-in pode traduzi-los: coloque no jar do plug-in
um pacote de recursos chamado `<id do plug-in>.PluginResources`, com as chaves `<id da extensão>.name` (o item de
menu) e `<id da extensão>.description` (a dica). Para o módulo de exemplo, o arquivo
`src/main/resources/unbbayes/plugin/module/stub/PluginResources_pt.properties` fica assim:

```properties
stub.name=Esboço
stub.description=Um módulo de exemplo
```

- O UnBBayes mostra o texto do idioma em que roda e, se o pacote não tiver a chave, o texto do `plugin.xml`.
- Se você criar também o pacote em inglês, mantenha-o igual ao `plugin.xml`: núcleos antigos mostram o `plugin.xml`.
- É uma convenção de nome, não um parâmetro novo do `plugin.xml`, porque o framework de plug-ins rejeita uma
  extensão com um parâmetro que o ponto de extensão não declara. Por isso um plug-in com pacote ainda carrega no
  4.49.0, que mostra o texto do `plugin.xml`.
- Escreva as letras fora do ASCII como escapes `\u`, para o Java 8 também lê-las.

## Ícones que seguem o tema

O parâmetro `icon` pode apontar para um arquivo `.svg`. O UnBBayes o desenha como os ícones da própria barra de
ferramentas: com 16 pixels, nítido em telas HiDPI e na cor do texto, escuro no tema claro e claro no tema escuro.
Desenhe o SVG numa caixa de 24×24, com `stroke="currentColor"` e sem preenchimento, como os ícones
[Lucide](https://lucide.dev) que o núcleo usa.

Para um ícone que o plug-in carrega no próprio código, use `unbbayes.gui.SvgIcons.forPlugin(getClass(),
"icons/svg/minha-acao.svg")` ([#1804](https://github.com/UnBBayes/unbbayes/issues/1804)). O caminho não tem barra
inicial, e o método devolve `null` se o arquivo não existir: nesse caso, mantenha o ícone de bitmap.

## Mudança de API no 4.50.0

`GlobalOptionsDialog.getAlgorithmToOptionMap()` e os métodos protegidos `loadAlgorithmsAsPlugins()` e
`getDefaultAlgorithms()` passam a usar `Map<JRadioButton, InferenceAlgorithmOptionPanel>` em vez de chaves
`JRadioButtonMenuItem` ([#552](https://github.com/UnBBayes/unbbayes/issues/552)). A mudança é incompatível no
código-fonte e no binário: um plug-in de terceiros que chame ou sobrescreva esses métodos precisa trocar o tipo da
chave e ser recompilado com o 4.50.0. Nada mais neste repositório os usa.
