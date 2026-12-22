<!-- Rascunho para o Rommel. Não foi enviado nem publicado. Publicar só depois que a v{{core}} sair. -->

# Anúncio (português)

## Lista de e-mails / versão longa

**Assunto:** Saiu o UnBBayes {{core}}: arquivos mais robustos, uma galeria de redes e aprendizado a partir de dados na camada de ações

Olá,

Saiu o UnBBayes {{core}}. O UnBBayes é um editor e framework livre, de código aberto, para redes probabilísticas
(redes bayesianas, diagramas de influência e, com plug-ins, MEBN/PR-OWL), criado na Universidade de Brasília.
Vem depois da 4.49.0 (13 de dezembro de 2026).

O que há de novo:

- Arquivo > Abrir da galeria... lista cinco redes do bnlearn (Sachs, CHILD, Insurance, Hailfinder, Win95pts) com
  crédito, fonte e licença, confere cada download com um SHA-256 fixo e o abre.
- `load_data`, `learn_network` e `fit_cpts` trazem o aprendizado a partir de dados para a camada de ações (o
  plug-in Learning 1.16.0 vem depois desta versão).
- Redes MEBN grandes compilam: a maior clique de um estudo cai de 143 milhões para 8 milhões de células.
- O log4j 1.2 foi removido. As probabilidades são normalizadas até 1e-6. Arquivos .dne vazios ou com lixo são
  recusados com um erro. A barra de ferramentas da janela da rede tem nomes para leitores de tela.
- O módulo do servidor REST inicial em Spring Boot foi removido; a substituta, a API REST v1 do servidor web, vem com o Web 1.1.0, a próxima versão.

Ainda não está no Maven Central: o envio espera o limite mensal do Central, até 1º de janeiro de 2027 (UTC).

Download (precisa do Java 21): https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

Limites conhecidos, e o que fazer em cada caso (em inglês): https://unbbayes.org/unbbayes/user-guide/#known-limits

Para onde ir agora:

- Tutoriais: uma tarefa cada, do começo ao fim; um teste repete os verificados a cada build. A lista
  (em inglês) aponta a versão em português de cada um. https://unbbayes.org/unbbayes/tutorials/
- Guia do usuário (em inglês): cada menu, painel e configuração, e onde olhar quando algo surpreender.
  https://unbbayes.org/unbbayes/user-guide/
- Novidades: o que há de novo nesta versão; cada versão tem a sua página.
  https://unbbayes.org/unbbayes/pt/novidades/{{core}}/
- Página da versão: o download, os checksums SHA-256 e as notas completas da versão.
  https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
- Issues: relate um problema ou uma ideia, em português ou em inglês. https://github.com/UnBBayes/unbbayes/issues

Rommel Carvalho

## Post curto (cerca de 280 caracteres)

Saiu o UnBBayes {{core}}: galeria de redes do bnlearn (Arquivo > Abrir da galeria...), aprendizado a partir de dados na camada de ações, compilação MEBN mais rápida, log4j 1.2 removido. Baixe: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

## Post mais longo (LinkedIn e similares)

O UnBBayes, o editor de redes bayesianas de código aberto criado na Universidade de Brasília, tem versão nova:
{{core}}.

[Linha pessoal opcional do Rommel.] Traz uma galeria de cinco redes do bnlearn com crédito, fonte e licença,
aprendizado a partir de dados na camada de ações e compilação mais rápida de redes MEBN grandes. Remove o log4j 1.2,
deixa os números mais precisos e dá nomes à barra de ferramentas da janela da rede, para leitores de tela.

Baixe: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
