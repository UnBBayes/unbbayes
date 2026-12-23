# Novidades: versão {{core}}

O UnBBayes {{core}} (dezembro de 2026) vem depois da 4.49.0 (13 de dezembro de 2026). Baixe-a na
[página da versão {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
e siga [Instalar e executar](../instalar.md). As versões anteriores têm página própria, na lista de
[Novidades](index.md).

![Arquivo > Abrir da galeria... na versão {{core}} do programa: os modelos da galeria com crédito, fonte e licença](../../assets/whats-new/{{core}}/after-pt/light/open-from-gallery.png#only-light)
![Arquivo > Abrir da galeria... na versão {{core}} do programa: os modelos da galeria com crédito, fonte e licença](../../assets/whats-new/{{core}}/after-pt/dark/open-from-gallery.png#only-dark)

*In English: [What's new in {{core}}](../../project/whats-new/{{core}}.md).*

## O que mudou

A {{core}} trata de arquivos robustos e números honestos: arquivos ruins falham com uma mensagem clara, os números
são mais precisos e o programa fica mais fácil de usar com leitor de tela. Traz o aprendizado a partir de dados
para a camada de ações, uma galeria de redes e a compilação mais rápida de redes MEBN grandes.

### Novo

- **Uma galeria de redes** (#1894, #1801). Cinco redes do bnlearn (Sachs, CHILD, Insurance, Hailfinder e Win95pts)
  estão em `examples/gallery/bnlearn/` no repositório, com a origem de cada tabela, e suas crenças coincidem com as
  do pgmpy até 1e-5. **Arquivo > Abrir da galeria...** lista cada modelo com crédito, fonte e licença, baixa-o da
  fonte, confere-o com um SHA-256 fixo e o abre. As redes estão no repositório, não no ZIP do programa.
- **Aprendizado a partir de dados na camada de ações** (#1088, #1089). `load_data` guarda um conjunto de dados na
  sessão (um arquivo CSV com linha de cabeçalho ou o formato de texto do aprendizado), `learn_network` aprende uma
  rede com ele e `fit_cpts` aprende as tabelas da rede aberta. Aparecem quando há um aprendiz instalado: o plug-in
  Learning 1.16.0, que vem depois desta versão.
- **Redes MEBN grandes compilam** (#2109, #2069). A árvore de junção é triangulada com a regra min-fill e
  reinícios com semente; na rede de um estudo MEBN, a maior clique cai de 143.327.232 para 8.388.608 células. As
  probabilidades a posteriori não mudam.
- **Uma MEBN de demonstração**, `examples/mebn/ProcurementRedFlags` (#1983): sinais de alerta em compras públicas,
  com variáveis ocultas e tabelas noisy-or. Está no repositório; toda probabilidade é ilustrativa. Veja
  [Uma ontologia PR-OWL 2 no editor MEBN](../prowl2.md#um-segundo-exemplo-sinais-de-alerta-em-compras-públicas).
- **Plug-ins podem traduzir seus menus** (#552): um pacote de recursos `<id do plug-in>.PluginResources` dá os
  nomes dos itens de menu e as dicas em cada idioma.
- **Documentação** (#151): cinco páginas novas, em inglês e português: Avaliar uma rede, Usar o UnBBayes como
  biblioteca, Arquitetura, Plug-ins: visão geral e História.

### Corrigido

- **O log4j 1.2 foi removido** (#1735): chegou ao fim da vida em 2015 e tem CVEs abertas. O registro passa pelo
  SLF4J com o Log4j 2, e o `log4j2.xml`, ao lado dos lançadores, define os níveis. Um arquivo `log4j.properties`
  não é mais lido.
- **A normalização é mais precisa** (#2091): uma probabilidade a posteriori podia somar 0,9999646; a tolerância
  agora é 1e-6.
- **Arquivos corrompidos**: um arquivo `.dne` vazio ou com lixo é recusado com um erro, não carregado como rede
  vazia (#1200); uma clique de mais de 2^31 células dá um erro claro, não `NegativeArraySizeException` (#2194).
- **Decisões e diagramas de influência**: Avaliar num diagrama de influência diz que a avaliação vale só para redes
  bayesianas (#306), e clicar com o botão direito num estado de nó de decisão na árvore de evidências não mostra
  mais um erro (#291).
- **Arquivos de evidência em modo texto** (`-i ARQUIVO`) aceitam nomes de estado com espaços, e um nó ou estado
  desconhecido é informado com o número da linha (#292).
- **Consultas MEBN terminam** quando todos os filhos de um nó central são pais de um mesmo nó (#2069).
- **Acessibilidade e temas**: os botões da barra de ferramentas da janela da rede têm nome (#1853); Ajuda > Sobre
  é legível no tema escuro, com contraste de pelo menos 4,5:1 (#1854).
- Um plug-in cujo plug-in pré-requisito falta agora recebe um aviso no console em vez de sumir (#2367); a janela de
  conflito de E/S em português lê-se corretamente (#2368); as redes do bnlearn abrem organizadas, não empilhadas
  num só ponto (#2467); a janela Editar a rede aprendida abre no tamanho da rede (#491); o registro da compilação
  não compete mais com a construção (#998); o exemplo ALARM não tem nós sobrepostos (#1777).
- Correções do **Assistente do UnBBayes (alfa)**: veja as notas de versão do próprio Assistente.

### Para desenvolvedores

- **O servidor REST inicial em Spring Boot foi removido na 4.50.0** (#1564): o módulo `modules/unbbayes.server.springframework.boot`
  e seus endpoints `/api/networks`, obsoletos desde a 4.49.0 (#1329). Use a API REST v1 do servidor web.
- O mapa de algoritmos de `GlobalOptionsDialog` agora tem chaves `JRadioButton` (#552): um plug-in que o
  sobrescreve deve mudar o tipo da chave e ser recompilado. Tipos públicos novos: `DataLearner`, `DataTable` e
  `LearningActions`; o resto são acréscimos. O núcleo é compilado com um só nível de Java, `--release 8` (#1440).

## Limites conhecidos

- **A {{core}} ainda não está no Maven Central.** O envio espera o limite mensal do Central para versões novas de
  artefatos, até 1º de janeiro de 2027 (UTC). Até lá, use o arquivo para baixar.
- **O aprendizado a partir de dados precisa do plug-in Learning 1.16.0**, que exige o núcleo {{core}} e vem depois
  desta versão.
- Compilar uma rede com clique acima de 2^20 células pode levar alguns segundos a mais (até 150 triangulações
  extras). As redes que acompanham o programa não são afetadas.
- Uma URL digitada em **Arquivo > Abrir da galeria...** abre sem a conferência do SHA-256, e a janela avisa.
- Com os plug-ins de amostragem instalados (Gibbs Sampling, Logic Sampling, Likelihood Weighting Sampling), abrir uma rede pergunta qual módulo deve tratá-la. Escolha **Probabilistic Network** para abrir no editor com inferência exata (árvore de junção), como nos tutoriais ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- Com o plug-in PR-OWL 2 RL instalado, abrir um arquivo `.ubf` pergunta o formato do arquivo. Escolha **Arquivo UnBBayes com PR-OWL 2.0** para modelos PR-OWL 2 ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- O Assistente é alfa.

## Números de versão

Cada componente do UnBBayes é numerado `maior.funcionalidades.correções`, contando as funcionalidades e as
correções de erros desde a primeira versão dele. Da 4.22.18 à {{core}} o núcleo ganhou **{{features}} funcionalidades**
(números {{feature_first}} a {{feature_last}}) (o número de correção recomeça a cada funcionalidade nova, então as correções não são contadas aqui). A lista completa, com a issue do GitHub de cada item, está no
[`RELEASE.txt`](../../../RELEASE.txt) (em inglês). Cada plug-in tem seu próprio número e seu `RELEASE.txt`. A seção
"Names and versions" do [CONTRIBUTING.md](../../../CONTRIBUTING.md) explica o esquema.

## Requisitos

- **Java 21.** O UnBBayes é compilado e testado com o Java 21.
- O arquivo para baixar é `unbbayes-{{core}}.zip`; o programa dentro dele é `unbbayes.jar`. Os plug-ins são
  ZIPs separados, na mesma página.

## Como informar problemas

Informe problemas nas [issues do GitHub](https://github.com/UnBBayes/unbbayes/issues).
