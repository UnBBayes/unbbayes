<!-- Rascunho para o Rommel. Não foi enviado nem publicado. Publicar só depois que a v{{core}} sair. -->

# Anúncio (português)

## Lista de e-mails / versão longa

**Assunto:** Saiu o UnBBayes {{core}}: Maven Central, Build ID de verdade e correção de evidência permanente

Olá,

Saiu o UnBBayes {{core}}. O UnBBayes é um editor e framework livre, de código aberto, para redes probabilísticas
(redes bayesianas, diagramas de influência e, com plug-ins, MEBN/PR-OWL), criado na Universidade de Brasília.
Ele vem depois da {{published}} (12 de dezembro de 2026).

O que há de novo:

- O núcleo está no Maven Central como `org.unbbayes:unbbayes:{{core}}`, com a dependência do Java Plug-in Framework.
- Apagar um nó com evidência permanente definida não deixa mais probabilidades erradas na propagação seguinte.
- Ajuda > Sobre mostra um Build ID de verdade; o `Pathfinder.net` está no download.
- Acompanham, cada um lançado por conta própria: Learning {{plugin:unbbayes.learning}}, o conjunto P1 dos plug-ins (o PRM (RU) {{plugin:unbbayes.prs.prm2}} corrige um problema de segurança nos parâmetros SQL) e o Assistente {{core}}-alpha2.
- O servidor REST antigo em Spring Boot está obsoleto e será removido na 4.50.0; use a API REST v1 do servidor web.

Notas da versão: https://unbbayes.org/unbbayes/pt/novidades/{{core}}/
Download (precisa do Java 21): https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

Limites conhecidos, e o que fazer em cada caso (em inglês): https://unbbayes.org/unbbayes/user-guide/#known-limits

Para onde ir agora:

- Tutoriais: uma tarefa cada, do começo ao fim; um teste repete os verificados a cada build. A lista
  (em inglês) aponta a versão em português de cada um. https://unbbayes.org/unbbayes/tutorials/
- Guia do usuário (em inglês): cada menu, painel e configuração, e onde olhar quando algo surpreender.
  https://unbbayes.org/unbbayes/user-guide/
- Novidades: cada mudança desde a {{published}}; cada versão tem a sua página.
  https://unbbayes.org/unbbayes/pt/novidades/{{core}}/
- Página da versão: o download, os checksums SHA-256 e as notas completas da versão.
  https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
- Issues: relate um problema ou uma ideia, em português ou em inglês. https://github.com/UnBBayes/unbbayes/issues

Rommel Carvalho

## Post curto (cerca de 280 caracteres)

Saiu o UnBBayes {{core}}: no Maven Central como org.unbbayes:unbbayes, correção de probabilidades erradas depois de apagar um nó com evidência permanente e um Build ID de verdade. Notas: https://unbbayes.org/unbbayes/pt/novidades/{{core}}/

## Post mais longo (LinkedIn e similares)

O UnBBayes, editor livre de redes bayesianas criado na Universidade de Brasília, tem uma versão nova: a {{core}},
pouco depois da {{published}}.

[Frase pessoal opcional do Rommel.] O núcleo agora está no Maven Central, em `org.unbbayes`, e um projeto Java depende dele
com uma linha. A versão também corrige probabilidades erradas depois de apagar um nó com evidência permanente definida, e
vem com o Learning {{plugin:unbbayes.learning}}, o conjunto P1 dos plug-ins e a segunda alfa do Assistente.

Detalhes: https://unbbayes.org/unbbayes/pt/novidades/{{core}}/
Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
