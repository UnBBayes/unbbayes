# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da [{{published}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{published}}),
publicada em 12 de dezembro de 2026. Baixe a {{core}} na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](../instalar.md). As versões anteriores têm página própria, na lista de
[Novidades](index.md); a da {{published}} é [esta]({{published}}.md).

*In English: [What's new in {{core}}](../../project/whats-new/{{core}}.md).*

A {{core}} é a primeira versão numerada pela regra nova: versões semânticas simples (`maior.menor.correção`),
descritas em [Versionamento](../../design/versioning.md) (em inglês). As contagens antigas `maior.funcionalidades.correções` do núcleo
terminam na {{published}}; as correções desta versão continuam listadas em [`RELEASE.txt`](../../../RELEASE.txt) (em inglês). O download do
Desktop reúne quatro versões, cada uma com suas notas: o núcleo, o **Learning {{plugin:unbbayes.learning}}**, o **conjunto P1 dos plug-ins**
e o **Assistente {{core}}-alpha2**.

## Núcleo

### Correções

- **Depois de apagar um nó com evidência permanente definida, a propagação seguinte dava probabilidades erradas** (#1224):
  ela partia das tabelas de antes da evidência. As tabelas das cliques e dos separadores agora também são atualizadas nesse caso.
- **Ajuda > Sobre mostra um Build ID de verdade** (#1402): a hora UTC da compilação e o commit do git, marcados quando a
  compilação roda, em vez de `20211106-01` em todas as compilações.
- **`Pathfinder.net` está no download** (#1404): os tutoriais da árvore de junção incremental abrem
  `examples/bn/net/Pathfinder.net`; agora um teste falha quando um tutorial abre uma rede que o download não tem.

### Para desenvolvedores

- **Novas coordenadas Maven** (#1474): o groupId é `org.unbbayes` em todos os POMs (era `br.unb.cic`, e `edu.gmu.*`
  em alguns plug-ins), com a descrição, URL, licença, desenvolvedores e SCM que o Maven Central exige. O núcleo está
  no Maven Central como `org.unbbayes:unbbayes:{{core}}`. Se você depende do núcleo, troque o groupId; a 4.48.85 e as
  anteriores continuam em `br.unb.cic`.
- **O Java Plug-in Framework é `org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1`** (#1475): o mesmo jar, renomeado, com seus
  fontes e o texto da LGPL, publicado no Maven Central, de modo que o núcleo depende só de versões publicadas.
- O plug-in Noisy-MAX exige o núcleo 4.48.85 ou posterior (#1250).

### Obsoleto

- **O servidor REST antigo em Spring Boot está obsoleto.** `modules/unbbayes.server.springframework.boot` (3 dos seus 19
  endpoints funcionavam) está obsoleto na {{core}}. Ele ainda vem nesta versão e será **removido na 4.50.0**. Use a
  **API REST v1** do servidor web (`/api/networks`, incluindo `/query` e `/export`). O código antigo fica no histórico do git.

## Versões que acompanham

Cada uma saiu por conta própria em 14 de dezembro de 2026 (UTC), fixada no núcleo {{core}} do Maven Central, e suas notas dizem o que mudou:

- **Assistente {{core}}-alpha2**: mais ferramentas para o modelo, "abrir uma nova rede" abre uma nova janela, uma opção de
  raciocínio do modelo, respostas sempre depois dos cartões do turno, desfazer e refazer exatos e a probabilidade da
  evidência em diagramas de influência. [Notas](https://github.com/UnBBayes/unbbayes/releases/tag/assistant-v{{core}}-alpha2).
- **Learning {{plugin:unbbayes.learning}}**: arquivos de dados compactados, o módulo Virtual Evidence Learning não reivindica mais arquivos `.net` (#565; com o Learning instalado, Arquivo > Abrir ainda pergunta qual leitor NET usar, #1852), o algoritmo B
  aprende a mesma rede no macOS e no Linux, valores como `2-4` são lidos como um valor e o PC-stable nunca devolve um
  ciclo dirigido. A 1.14.11 foi publicada antes, com trabalho alheio dentro, e foi substituída: use a {{plugin:unbbayes.learning}}. [Notas](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v{{plugin:unbbayes.learning}}).
- **Plug-ins P1**: PRM (RU) {{plugin:unbbayes.prs.prm2}} (**segurança**: parâmetros SQL; o MySQL 5.7 deixa de ser suportado, use 8.0 ou
  posterior), PR-OWL 2 (Protégé) {{plugin:unbbayes.gui.mebn.ontology.protege}} (exemplos desatualizados removidos).
  O SBN 0.2.0 (Monte Carlo reproduzível com `setSeed`) não faz parte do P1: ele sai como um ZIP experimental com a versão do núcleo. [Notas](https://github.com/UnBBayes/unbbayes/releases/tag/plugins-v{{core}}-p1).

## Requisitos

- **Java 21.** O UnBBayes é compilado e testado com o Java 21.
- O arquivo para baixar é `unbbayes-{{core}}.zip`; o programa dentro dele é `unbbayes.jar`. Os plug-ins são
  ZIPs separados, na mesma página.

## Limites conhecidos

- O módulo `unbbayes.io.xmlbif.version7` tem o mesmo padrão XXE dos leitores corrigidos na 4.48.85 e não está nos
  ZIPs desta versão ([nota de segurança](../seguranca-xmlbif.md)).
- Com o plug-in Learning instalado, Arquivo > Abrir num arquivo `.net` ainda pergunta qual leitor NET usar (#1852): o plug-in traz um segundo leitor.
- O PRM (RU) não suporta mais o MySQL 5.7.
- Cada versão que acompanha lista seus próprios limites conhecidos nas notas.

## Como informar problemas

Informe problemas nas [issues do GitHub](https://github.com/UnBBayes/unbbayes/issues).
