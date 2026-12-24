# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da [4.51.0](4.51.0.md). Ele corrige probabilidades erradas, e nada mais
muda. **Se você informa muitas evidências, ou evidências que se contradizem, atualize.** Baixe-o na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](../instalar.md). As versões anteriores têm página própria, na lista de
[Novidades](index.md).

![A janela da {{core}} depois de duas evidências que não podem ser verdadeiras ao mesmo tempo: uma mensagem diz que juntas elas têm probabilidade 0 nesta rede](../../assets/whats-new/{{core}}/after-pt/light/message.png#only-light)
![A janela da {{core}} depois de duas evidências que não podem ser verdadeiras ao mesmo tempo: uma mensagem diz que juntas elas têm probabilidade 0 nesta rede](../../assets/whats-new/{{core}}/after-pt/dark/message.png#only-dark)

*In English: [What's new in {{core}}](../../project/whats-new/{{core}}.md).*

## O que mudou

### Corrigido

- **Evidências que se contradizem têm a resposta certa** (#2923). Num nó de três estados, bastavam 15 observações para
  cada estado para dar uma resposta errada sem nenhum erro: 0%, 50% e 50%, quando o certo é um terço para cada. 100
  observações que concordam mostravam NaN.
- **Evidências que não podem ser todas verdadeiras mostram uma mensagem** (#2923). Antes, todas as probabilidades apareciam
  como 0. Se depois você removia uma das evidências, os números pareciam normais, mas estavam errados. Agora as suas
  evidências ficam, e os outros nós mostram as probabilidades sem elas até você mudar alguma coisa.
- **A probabilidade da evidência sai certa com muitas evidências** (#2916). Ela podia sair grande demais.
- **Uma verossimilhança num diagrama de influência continua sendo verossimilhança** quando você propaga de novo (#3049). Ela
  virava certeza na segunda propagação. Só programas que usam o UnBBayes como biblioteca podem informá-la; a janela recusa.

Quando se perdem dígitos e as evidências são muito improváveis, o UnBBayes repete o cálculo em precisão dupla. Todas as
outras respostas mantêm cada dígito e levam o mesmo tempo de antes.

### Para desenvolvedores

- `IJunctionTree.getLogN()` dá o logaritmo natural da probabilidade da evidência (#2916).
- `JunctionTreeAlgorithm.checkEvidence(...)`, chamado depois de `propagate()`, lança a nova `ImpossibleEvidenceException`
  quando não há resposta para as evidências (#2923). O próprio `propagate()` continua voltando sem aviso.
- `TreeVariable` ganha `isNegativeFinding()` e `getVectorFinding()` (#2923). Tudo são acréscimos.

## Limites conhecidos

- **A {{core}} ainda não está no Maven Central.** O envio espera o limite mensal do Central para versões novas de
  artefatos, até 1º de janeiro de 2027 (UTC). Até lá, use o arquivo para baixar.
- **A janela de MEBN ainda mostra 0 em todos os estados**, sem mensagem, quando as evidências não podem ser todas
  verdadeiras (#3185).
- **O MEBN 1.23.1 sem janela pode mostrar 0 para uma probabilidade abaixo de cerca de 1e-45** com esta versão (#3190).
  Atualize o plug-in para a [1.23.2](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.23.2), que dá o número.
- **Num diagrama de influência, muitas evidências que juntas são muito improváveis podem ficar sem resposta** (#2923). Uma
  mensagem diz que elas são improváveis demais para calcular.
- **Depois de evidências permanentes, essa mensagem é mais frequente que antes** numa rede com tabelas extremas (#2923).
  Isso afeta programas que chamam `setAsPermanentEvidence`. Num teste, 76 de 300 evidências posteriores receberam a
  mensagem; antes, 19. Nenhuma das respostas dadas estava errada; antes, 4 estavam.
- **O plug-in LPE e o MarkovEngine não mostram mensagem** para evidências que não podem ser todas verdadeiras (#2923).
- A {{core}} corrige os quatro problemas com evidências que a [4.51.0](4.51.0.md#limites-conhecidos) lista. Os outros
  limites dela continuam valendo.

## Números de versão

Cada componente do UnBBayes é numerado `maior.funcionalidades.correções`, contando as funcionalidades e as
correções de erros desde a primeira versão dele. Da 4.22.18 à {{core}} o núcleo ganhou **{{features}} funcionalidades**
(números {{feature_first}} a {{feature_last}}) (o número de correção recomeça a cada funcionalidade nova, então as correções não são contadas aqui). A lista completa, com a issue do GitHub de cada item, está no
[`RELEASE.txt`](../../../RELEASE.txt) (em inglês). Cada plug-in tem seu próprio número e seu `RELEASE.txt`. A seção
"Names and versions" do [CONTRIBUTING.md](../../../CONTRIBUTING.md) explica o esquema.

## Requisitos

- **Java 21.** O UnBBayes é compilado e testado com o Java 21.
- O arquivo para baixar é `unbbayes-{{core}}.zip`; o programa dentro dele é `unbbayes.jar`. Os plug-ins são
  ZIPs separados.
- **Os plug-ins que você já tem continuam funcionando e não precisam ser instalados de novo.** Recomendamos uma
  atualização: MEBN {{published_plugin:unbbayes.prs.mebn}}. A
  [página da versão](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}) tem uma tabela com o link da versão mais
  nova de cada plug-in.
  Depois de atualizar, você pode apagar a pasta antiga, por exemplo `unbbayes.prs.mebn-1.23.1`: quando `plugins/` tem
  duas versões de um plug-in, o UnBBayes carrega só a mais nova. **Em `~/.unbbayes/plugins`, apague mesmo a pasta
  antiga:** lá, a versão antiga é que seria carregada (#3421).

## Como informar problemas

Informe problemas nas [issues do GitHub](https://github.com/UnBBayes/unbbayes/issues).
