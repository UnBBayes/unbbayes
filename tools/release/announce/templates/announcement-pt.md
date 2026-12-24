<!-- Rascunho para o Rommel. Não foi enviado nem publicado. Publicar só depois que a v{{core}} sair. -->

# Anúncio (português)

## Lista de e-mails / versão longa

**Assunto:** Saiu o UnBBayes {{core}}: probabilidades como intervalos, não só como um número

Olá,

Saiu o UnBBayes {{core}}. O UnBBayes é um editor e framework livre, de código aberto, para redes probabilísticas
(redes bayesianas, diagramas de influência e, com plug-ins, MEBN/PR-OWL), criado na Universidade de Brasília.
Vem depois da 4.50.0 (23 de dezembro de 2026).

O que há de novo:

- Respostas em intervalo: quando os números de uma tabela são conhecidos só como intervalos, o UnBBayes dá a menor e
  a maior probabilidade que eles permitem, no programa e na camada de ações. O servidor MCP recebe isso na versão
  1.3.0, a próxima dele.
- Os plug-ins também são carregados de uma pasta só sua, ~/.unbbayes/plugins.
- Um só aviso na abertura diz quais plug-ins não podem ser usados, e por quê.
- Redes grandes compilam e propagam mais rápido, com os mesmos resultados.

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

Saiu o UnBBayes {{core}}: quando os números do seu modelo são conhecidos só como intervalos, ele dá a menor e a maior probabilidade que eles permitem. Baixe: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

## Post mais longo (LinkedIn e similares)

O UnBBayes, o editor de redes bayesianas de código aberto criado na Universidade de Brasília, tem versão nova:
{{core}}.

[Linha pessoal opcional do Rommel.] Números publicados muitas vezes vêm como intervalos: "sensibilidade entre 0,85 e
0,95". A {{core}} guarda o intervalo com a fonte da tabela, responde com a menor e a maior probabilidade que ele
permite e diz se esse intervalo é exato.

Baixe: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
