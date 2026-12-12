<!-- Rascunho para o Rommel. Não foi enviado nem publicado. Publicar só depois que a v{{core}} sair. -->

# Anúncio (português)

## Lista de e-mails / versão longa

**Assunto:** Saiu o UnBBayes {{core}}: correção de segurança (arquivos XMLBIF), salvamento atômico e correções de inferência

Olá,

Saiu o UnBBayes {{core}}. O UnBBayes é um editor e framework livre, de código aberto, para redes probabilísticas
(redes bayesianas, diagramas de influência e, com plug-ins, MEBN/PR-OWL), criado na Universidade de Brasília.
Ele vem depois da {{published}} (6 de dezembro de 2026), a primeira versão no GitHub desde a 4.22.18, de 2020.

**Atualize: esta versão corrige um problema de segurança.** Arquivos XMLBIF (.xml) podiam fazer as versões
antigas lerem um arquivo local ou acessarem uma URL (entidades externas de XML, XXE, #752). A {{published}} e todas
as anteriores são afetadas, no aplicativo, no servidor MCP e na importação pela web. Até atualizar, abra
arquivos XMLBIF só de quem você conhece. Detalhes: https://unbbayes.org/unbbayes/pt/seguranca-xmlbif/

O que mais é novo desde a {{published}}:

- Salvar um arquivo .net, .dne ou .xml é atômico: um salvamento que falha não deixa mais um arquivo pela metade.
- Redes que não sobreviviam a salvar e abrir de novo (nomes com espaço, vírgula, aspas ou barra invertida) foram
  corrigidas, e um arquivo .net truncado dá uma mensagem clara.
- Correções na árvore de junção e na evidência: absorção errada de mensagens, tabelas temporárias compartilhadas,
  lentidão depois de tabelas enormes, evidência suave aplicada duas vezes e probabilidades de evidência erradas
  em diagramas de influência.
- A nova marca do UnBBayes na janela, no Dock e na caixa Sobre; novos algoritmos de aprendizagem de estrutura no
  plug-in Aprendizagem; nomes e textos traduzidos nos plug-ins LPE e Noisy-MAX.

Anúncio (em inglês): https://unbbayes.org/news/2026-12-core-stable/
Download (precisa do Java 21): https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

Limites conhecidos, e o que fazer em cada caso (em inglês): https://unbbayes.org/unbbayes/user-guide/#known-limits

Para onde ir agora:

- Tutoriais: uma tarefa cada, do começo ao fim; um teste repete os verificados a cada build. A lista
  (em inglês) aponta a versão em português de cada um. https://unbbayes.org/unbbayes/tutorials/
- Guia do usuário (em inglês): cada menu, painel e configuração, e onde olhar quando algo surpreender.
  https://unbbayes.org/unbbayes/user-guide/
- Novidades: cada recurso, correção e plug-in, primeiro desde a {{published}}, depois desde a {{previous}}.
  https://unbbayes.org/unbbayes/pt/novidades/
- Página da versão: o download, os checksums SHA-256 e as notas completas da versão.
  https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
- Issues: relate um problema ou uma ideia, em português ou em inglês. https://github.com/UnBBayes/unbbayes/issues

Rommel Carvalho

## Post curto (cerca de 280 caracteres)

Saiu o UnBBayes {{core}}, com uma correção de segurança: arquivos XMLBIF podiam fazer as versões antigas lerem
arquivos locais (XXE). Atualize. Também: salvamento atômico, correções de inferência e uma nova marca. Detalhes
(em inglês): https://unbbayes.org/news/2026-12-core-stable/

## Post mais longo (LinkedIn e similares)

O UnBBayes, editor livre de redes bayesianas criado na Universidade de Brasília, tem uma versão nova: a {{core}},
pouco depois da {{published}}.

[Frase pessoal opcional do Rommel.] Ela corrige um problema de segurança nos leitores de XMLBIF (entidades
externas de XML: um arquivo preparado podia ler um arquivo local); atualize. Também salva arquivos de forma
atômica, de modo que um salvamento que falha nunca deixa uma rede pela metade, e corrige erros de árvore de
junção, evidência suave e diagramas de influência encontrados por testes novos.

Detalhes (em inglês): https://unbbayes.org/news/2026-12-core-stable/
Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
