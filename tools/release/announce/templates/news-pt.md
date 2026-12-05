# UnBBayes {{core}}: um editor novo

*Dezembro de 2026. In English: [UnBBayes {{core}}: a new editor](../news/2026-12-new-editor.md).*

O UnBBayes é um editor e framework livre, de código aberto, para redes probabilísticas: redes bayesianas,
diagramas de influência e, com plug-ins, redes bayesianas multientidade (MEBN/PR-OWL), aprendizagem e
amostragem. Ele nasceu na Universidade de Brasília (UnB), e a última versão, a 4.22.18, saiu em março de 2020.

**Saiu o UnBBayes {{core}}**, a primeira versão em quase sete anos e a primeira no GitHub. Ela traz um editor
novo, um menu Editar com desfazer, inferência que não trava mais a janela, correções em formatos de arquivo,
inferência e aprendizagem, e todos os plug-ins recompilados e verificados com o núcleo atual. Esta notícia
mostra o editor antes e depois, com o mesmo exemplo e a janela do mesmo tamanho. Cada imagem tem duas abas: o
editor de agora, no tema do site (troque o site entre claro e escuro para ver os dois temas do editor), e o
mesmo passo na 4.22.18.

## Um visual novo, claro e escuro

O editor agora usa o FlatLaf, com temas claro, escuro e do sistema (os botões de sol, lua e tela na barra de
ferramentas). Os nós têm cores e formas mais suaves, os arcos são mais finos e os ícones são SVG, nítidos em
telas de alta resolução. Esta é a clássica rede "Asia" da clínica de tórax (`examples/bn/net/asia.net`):

=== "Agora ({{core}})"

    ![asia.net no editor da {{core}}](../assets/news/2026-12-new-editor/after-pt/light/02-edit.png#only-light)
    ![asia.net no editor da {{core}}](../assets/news/2026-12-new-editor/after-pt/dark/02-edit.png#only-dark)

=== "Antes (4.22.18)"

    ![asia.net no editor da 4.22.18](../assets/news/2026-12-new-editor/before-pt/light/02-edit.png)

## Tabelas de probabilidade no mesmo estilo

Clique num nó e a tabela dele aparece acima do desenho. O editor de tabelas também segue o tema, e os estados
dos pais aparecem como cabeçalhos em vez de células azuis e amarelas saturadas.

=== "Agora ({{core}})"

    ![A tabela do nó D na {{core}}](../assets/news/2026-12-new-editor/after-pt/light/03-table.png#only-light)
    ![A tabela do nó D na {{core}}](../assets/news/2026-12-new-editor/after-pt/dark/03-table.png#only-dark)

=== "Antes (4.22.18)"

    ![A tabela do nó D na 4.22.18](../assets/news/2026-12-new-editor/before-pt/light/03-table.png)

## Evidências e probabilidades a posteriori

Compile a rede e dê um duplo clique nos estados da árvore de evidências. Abaixo, um raio X positivo, falta de
ar e uma visita à Ásia: a tuberculose (T) sobe para 39% e *explica* o raio X, então o câncer de pulmão (L) cai.
A árvore de evidências agora tem o mesmo estilo da área de desenho e pode ser ordenada por posição no grafo,
em ordem alfabética, com as evidências primeiro ou na ordem do arquivo. A compilação roda em segundo plano e
pode ser cancelada.

=== "Agora ({{core}})"

    ![Evidências na {{core}}](../assets/news/2026-12-new-editor/after-pt/light/04-evidence.png#only-light)
    ![Evidências na {{core}}](../assets/news/2026-12-new-editor/after-pt/dark/04-evidence.png#only-dark)

=== "Antes (4.22.18)"

    ![Evidências na 4.22.18](../assets/news/2026-12-new-editor/before-pt/light/04-evidence.png)

Os números são os mesmos nas duas versões: o tutorial [Sua primeira rede bayesiana](primeira-rede.md) explica
cada um, e um teste confere todos os números daquela página a cada compilação.

## Um menu Editar, com desfazer

A 4.22.18 não tinha menu Editar. A {{core}} tem Desfazer, Refazer, Recortar, Copiar, Colar, Excluir e
Selecionar tudo, com atalhos ⌘ no macOS e Ctrl nos outros sistemas. Toda edição pode ser desfeita: criar,
excluir, mover e redimensionar nós, arcos, nomes, estados e células da tabela. Copiar e colar mantêm os arcos
entre os nós copiados e as tabelas deles.

![O menu Editar depois de recortar, com Desfazer habilitado](../assets/news/2026-12-new-editor/after-pt/light/06-edit-menu.png#only-light)
![O menu Editar depois de recortar, com Desfazer habilitado](../assets/news/2026-12-new-editor/after-pt/dark/06-edit-menu.png#only-dark)

A área de desenho também tem zoom e deslocamento (pinça no trackpad do Mac), e Exibir → Mostrar Grade desenha
uma grade.

## A ajuda aponta para este site

A antiga ajuda embutida (JavaHelp) estava desatualizada havia anos. **Ajuda → Guia do usuário** agora abre este
site de documentação, em português quando a interface está em português.

=== "Agora ({{core}})"

    ![O menu Ajuda na {{core}}](../assets/news/2026-12-new-editor/after-pt/light/05-help-menu.png#only-light)
    ![O menu Ajuda na {{core}}](../assets/news/2026-12-new-editor/after-pt/dark/05-help-menu.png#only-dark)

=== "Antes (4.22.18)"

    ![O menu Ajuda na 4.22.18](../assets/news/2026-12-new-editor/before-pt/light/05-help-menu.png)

## Uma prévia: o Assistente UnBBayes

O menu Ajuda também tem um item novo, **Assistente UnBBayes...**. Ele abre um painel de conversa ao lado do
editor, onde você pode perguntar sobre a rede aberta ("Qual a chance de câncer de pulmão se o raio X está
alterado?") ou sobre o próprio UnBBayes. É uma prévia: precisa de um modelo de linguagem, no seu computador
(Ollama) ou de um serviço na nuvem, e as respostas podem ter erros. O UnBBayes continua calculando todos os
números, e o assistente mostra o que executou; um número que nenhuma ferramenta do UnBBayes produziu aparece
em vermelho. A rede só muda quando você clica em **Aplicar**, e **Editar → Desfazer** desfaz a mudança inteira.
Veja [O Assistente UnBBayes](assistente.md) e conte como foi.

![Uma conversa sobre o asia.net com uma mudança proposta](../assets/user-guide/assistant-chat-pt-light.png)

## Por dentro

Boa parte do trabalho não aparece numa imagem:

- O UnBBayes é compilado com **Java 21 e Maven**, e o GitHub Actions roda cerca de 850 testes, sem tela, a cada
  mudança.
- **Formatos de arquivo**: `.dne` do Netica para diagramas de influência e muitas correções em `.net`, `.dne` e
  XMLBIF, com testes de ida e volta para todos os formatos. Problemas que não impedem um arquivo de abrir são
  listados depois de abri-lo, com o número da linha.
- **Inferência**: as avaliações por Monte Carlo e ponderação de verossimilhança usam probabilidades exatas e
  dão estimativas de erro reais; as evidências de verossimilhança foram corrigidas.
- **Plug-ins**: MEBN/PR-OWL, aprendizagem, amostragem, OOBN, MSBN e outros são compilados num só repositório com
  o núcleo atual. A integração contínua instala o ZIP de cada plug-in numa cópia nova e confere que ele carrega,
  e cada plug-in suportado tem um [tutorial](../tutorials/index.md) testado (em inglês).
- A **documentação** saiu da wiki do SourceForge e veio para este site, em inglês, com páginas em português.

A lista completa está em [Novidades da versão {{core}}](novidades.md).

## Experimente

1. Instale o Java 21.
2. Baixe `unbbayes-{{core}}.zip` da [página da versão](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}),
   descompacte e execute `unbbayes.sh` (macOS, Linux) ou `unbbayes.bat` (Windows).
3. Siga [Sua primeira rede bayesiana](primeira-rede.md).

Os detalhes estão em [Instalar e executar](instalar.md). Achou um problema ou sente falta de algo? Abra uma
[issue no GitHub](https://github.com/UnBBayes/unbbayes/issues) (em português ou em inglês).

## O que vem por aí

Mais tutoriais, renovados a cada uma ou duas semanas; trabalho na aprendizagem de redes bayesianas a partir de
dados; e um estudo de como modelos de linguagem podem ajudar a construir e explicar redes. Acompanhe no
[GitHub](https://github.com/UnBBayes/unbbayes).

??? note "Como estas imagens foram feitas"
    Todas as imagens desta página foram geradas a partir do código, não à mão: um pequeno programa
    (`tools/docs-screenshots/NewsPostShots.java`) abre o `asia.net`, faz cada passo pelo editor e desenha a
    janela numa imagem com o dobro do tamanho. As imagens de "antes" vêm do código importado do SVN (commit
    `eeaad58b0`, versão 4.22.18), compilado com Java 21 no macOS, por isso mostram o visual antigo daquela
    versão no macOS. Veja `tools/docs-screenshots/README.md` para gerá-las de novo.
