# História

Como o UnBBayes surgiu e como passou do SourceForge para o GitHub. Todo fato desta página vem do repositório: o
histórico de commits, o [`paper.md`](../../paper.md), a [página inicial do wiki](../wiki/home.md) e as issues e pull
requests citados.

*In English: [History](../project/history.md).*

## Origens

O UnBBayes começou na **Universidade de Brasília (UnB)**, que lhe dá o nome. Seus autores, segundo o
[`paper.md`](../../paper.md) (2016), são pesquisadores da UnB e da **George Mason University (GMU)**: Marcelo Ladeira,
Rommel Carvalho, Shou Matsumoto, Laecio Santos, Michael Onishi, Paulo Costa, Danilo Silva, Emerson Machado, Diego
Marques e Guilherme Torres.

O que o histórico de commits mostra:

- **2002.** O repositório começa em 25 de fevereiro de 2002 ("New repository initialized by cvs2svn": era um
  repositório CVS, convertido depois para SVN). Os primeiros arquivos do núcleo são de março e abril de 2002. O
  `paper.md` cita a página do projeto no SourceForge a partir de 2002. As primeiras tags do SVN são de 2002 (`V10` em
  março, `Version_BN_ID_L` em agosto, `Version08` em setembro).
- **2006–2009.** O ano mais movimentado do núcleo é 2007. Boa parte do trabalho desses anos está no branch SVN
  `UnBBayesOntologyMaven` (567 revisões, última alteração em setembro de 2009). Dele saíram as tags de MEBN
  `UnBBayes_MEBN_PrePseudocodeOptimization` e `UnBBayesMEBNBeforeNewGUI` e as tags de versão
  `Release-3-3-29-20080520-01` e `Release-3-52-7-20090911-01`. Os artigos de 2008–2010 do `paper.md` descrevem MEBN e
  ontologias probabilísticas no UnBBayes.
- **A partir de 2010.** Os plug-ins aparecem no `trunk` do SVN ao lado do núcleo, cada um como projeto próprio: os
  históricos de `unbbayes.prs.mebn`, `unbbayes.prs.oobn`, `unbbayes.prs.msbn` e `unbbayes.learning` começam em
  fevereiro de 2010. A maioria dos commits dos anos 2010 está nos plug-ins. A última versão do núcleo no SourceForge é
  a 4.22.18 (março de 2020).
- **2022–2025.** Menos commits a cada ano. O último commit no SVN, r4715, é de 25 de novembro de 2025.

O histórico lista os desenvolvedores pelo nome de usuário do SVN ou pelo nome completo; `git shortlog -sn` os mostra.

## Artigos

As referências do [`paper.md`](../../paper.md):

- Ladeira, M., Carvalho, R., Santos, L., Matsumoto, S. (2002). UnBBayes Web Site (SourceForge.net).
  <https://sourceforge.net/projects/unbbayes/>
- Costa, P. C., Ladeira, M., Carvalho, R. N., Laskey, K. B., Santos, L. L., & Matsumoto, S. (2008). A first-order
  Bayesian tool for probabilistic ontologies. In *Proceedings of the Twenty-First International Florida Artificial
  Intelligence Research Society Conference* (pp. 631–636).
- Carvalho, R. N., Ladeira, M., Santos, L. L., Matsumoto, S., & Costa, P. C. G. (2009). A GUI tool for plausible
  reasoning in the semantic web using MEBN. In *Innovative Applications in Data Mining* (pp. 17–45). Springer Berlin
  Heidelberg.
- Carvalho, R., Laskey, K., Santos, L., Ladeira, M., Costa, P., & Matsumoto, S. (2010). *UnBBayes: modeling
  uncertainty for plausible reasoning in the semantic web*. INTECH Open Access Publisher.
- Matsumoto, S., Carvalho, R. N., Ladeira, M., Costa, P. C. G., Santos, L. L., Silva, D., Onishi, M., Machado, E.
  (2011). UnBBayes: a java framework for probabilistic models in AI. *Java in Academia and Research*.

A [página inicial do wiki](../wiki/home.md) lista projetos relacionados que publicam plug-ins do UnBBayes.

## Do SourceForge para o GitHub

O projeto cresceu no [SourceForge](https://sourceforge.net/projects/unbbayes/): código no SVN, um wiki, listas de
tickets, fóruns e os arquivos das versões. Em dezembro de 2026 tudo passou para o GitHub, onde o desenvolvimento
acontece agora. A [issue #187](https://github.com/UnBBayes/unbbayes/issues/187) acompanhou a mudança; todas as linhas
abaixo estão concluídas.

| O quê | Para onde foi | Issue / PR |
|---|---|---|
| O núcleo (`trunk/UnBBayes` do SVN, r7–r4715) | a raiz deste repositório, branch `main`, com o histórico completo. Cada commit mantém sua linha `git-svn-id:` com a revisão do SVN. | [#1](https://github.com/UnBBayes/unbbayes/issues/1) |
| O resto do `trunk`: 38 projetos (plug-ins, módulos, servidores) | `modules/<nome-no-svn>/`, com seu histórico (2.368 commits), ligado ao `main` por um commit de merge | [#140](https://github.com/UnBBayes/unbbayes/issues/140), [PR #144](https://github.com/UnBBayes/unbbayes/pull/144) |
| 6 branches e 25 tags do SVN | branches `svn-branches/<nome>` e tags `svn/tags/<nome>`, cada um ligado ao commit do trunk de onde foi copiado | [#184](https://github.com/UnBBayes/unbbayes/issues/184), [PR #185](https://github.com/UnBBayes/unbbayes/pull/185) |
| O wiki (16 páginas) | `docs/wiki/`, atualizado para git e Maven, agora parte deste site | [#145](https://github.com/UnBBayes/unbbayes/issues/145), [#150](https://github.com/UnBBayes/unbbayes/issues/150) |
| Tickets | um [arquivo](../project/sourceforge/index.md) somente leitura neste site; os abertos continuam como issues do GitHub com o rótulo `from-sourceforge` | [#188](https://github.com/UnBBayes/unbbayes/issues/188) |
| Fóruns e notícias | arquivados neste site | [#189](https://github.com/UnBBayes/unbbayes/issues/189) |
| Arquivos das versões | GitHub Releases | [#190](https://github.com/UnBBayes/unbbayes/issues/190) |

[SVN branches and tags in Git](../project/svn-history.md) (em inglês) explica como os branches e as tags foram
importados e como o trunk está organizado. Para achar a revisão do SVN de um commit, leia sua linha `git-svn-id:`:

```sh
git log -1 --format=%B <commit> | grep git-svn-id
```

Duas senhas de banco de dados nos módulos de MLN foram trocadas por `REDACTED` em todas as revisões importadas.
