# Modelos da galeria: os dezenove primeiros

Esta página lista os dezenove primeiros modelos da galeria do UnBBayes. Para cada modelo ela diz:

- de onde o modelo vem e como citá-lo;
- o que sabemos da sua licença, e com que evidência;
- se **distribuímos** uma cópia ou só pomos um **link** para a fonte. **Nenhum modelo é distribuído ainda:** nenhuma licença permite claramente a redistribuição, então cada entrada aponta para a sua fonte.

**A regra:** um modelo sem licença clara para redistribuição recebe um link, não é distribuído.

As licenças foram verificadas em **13/12/2026**. As fontes foram:

- as páginas do repositório do bnlearn, <https://www.bnlearn.com/bnrepository/>, e as suas quatro páginas `discrete-*.html`;
- o pacote bnRep no CRAN, <https://cran.r-project.org/package=bnRep>, e o seu repositório no GitHub, <https://github.com/manueleleonelli/bnRep>;
- o registro de cada DOI na Crossref, em `api.crossref.org/works/<doi>`.

Todo DOI desta página resolve em doi.org, e a Crossref mostra o título que citamos. Só damos DOI quando ele existe.

## O que as duas fontes dizem sobre licenças

**Repositório de redes bayesianas do bnlearn** (Marco Scutari)

- Toda página tem o mesmo rodapé, que licencia o conteúdo da página sob Creative Commons Atribuição-CompartilhaIgual, com link para a CC BY-SA 3.0.
- As páginas não dizem nada sobre os arquivos de rede para baixar. Esses arquivos codificam modelos dos artigos citados.
- **Nossa leitura:** a licença dos *arquivos* não está declarada com clareza, então eles recebem **link** e não são distribuídos.
- Se um dia os arquivos fossem distribuídos sob a CC BY-SA 3.0, valeriam os seus dois termos: **atribuição** (a citação de cada arquivo e a sua fonte no bnlearn vão junto) e **compartilha-igual** (os `.net` convertidos e a sua procedência continuam sob a CC BY-SA 3.0).

**bnRep** (Manuele Leonelli)

- O pacote R é MIT: o `DESCRIPTION` diz "MIT + file LICENSE", e o arquivo LICENSE nomeia "bnRep authors", 2024.
- Ele não diz que licença as redes têm. Cada rede vem de um artigo publicado (as probabilidades foram dadas no artigo de referência).
- A licença MIT cobre o código do pacote. Ela não resolve os direitos sobre os números de cada artigo.
- Por isso as redes do bnRep recebem **link**. Uma rede cujo artigo de origem é de acesso aberto sob CC BY é candidata a ser distribuída mais tarde.
- Cite o próprio bnRep assim: M. Leonelli, "bnRep: A repository of Bayesian networks from the academic literature", *Neurocomputing* 624 (2025) 129502, doi:[10.1016/j.neucom.2025.129502](https://doi.org/10.1016/j.neucom.2025.129502).

**Livros-texto** (Darwiche; Korb & Nicholson)

- Os seus exemplos são **só citados, com link**. Não distribuímos cópias de modelos de livros-texto.

## O UnBBayes já consegue abri-los?

Verificamos em 13/12/2026 com o servidor MCP 1.0.0 do UnBBayes, usando `open_network` e depois `query` sem evidência. Os arquivos foram os `.net.gz` baixados do bnlearn; os seus SHA-256 estão em `tools/gallery/catalogue.py`.

- **14 das 16 redes do bnlearn** que verificamos abrem e dão marginais exatas. (As 16 são as 15 desta lista mais a Win95pts, que não está na lista porque nenhuma fonte dá uma citação primária para ela.)
- **A Pathfinder não abre.** O leitor de NET do núcleo rejeita números em notação científica (`0.000e+00`, linha 462). É um bug conhecido ([#1684](https://github.com/UnBBayes/unbbayes/issues/1684)); quando ele for corrigido, a Pathfinder pode ser importada como as outras.
- **A Barley abre, mas o `query` a recusa.** A sua árvore de junção tem 25.948.259 entradas nas tabelas dos cliques, e o limite do servidor MCP é 20.000.000. Por isso a Barley está listada como **só no desktop: grande demais para o limite de consultas da web**.

## Créditos dos valores de teste

Os testes da galeria comparam o UnBBayes com marginais de referência calculadas com o pgmpy 1.1.2 a partir dos arquivos BIF do [Repositório de Redes Bayesianas do bnlearn](https://www.bnlearn.com/bnrepository/) (páginas licenciadas sob CC BY-SA 3.0) para a Asia (Lauritzen & Spiegelhalter 1988), a ALARM (Beinlich et al. 1989), a CHILD (Spiegelhalter & Cowell 1992) e o Câncer (Korb & Nicholson 2010). São números derivados, não cópias das redes; detalhes em `tools/gallery/tests/fixtures/README.md`.

## A lista

Cada linha dá o tamanho da rede em nós / arcos, com o número de parâmetros quando a página de origem o informa. **Fonte** abre a página onde o modelo é publicado: a sua entrada no bnlearn ou no bnRep, ou o livro, nos exemplos de livros-texto.

**Distribuir / link** quer dizer:

- **distribuir** significaria que a galeria redistribui uma cópia. Nenhuma entrada está marcada assim: nenhuma licença permite isso com clareza;
- **link** quer dizer um link para a fonte; nada é redistribuído;
- **link → importar** quer dizer link agora, e importação por `tools/gallery/import_bnlearn.py` (#1317) se um dia uma licença permitir claramente a distribuição; até lá, só para uma pasta local.

### Clássicos

| # | Id | Modelo | Domínio | Tamanho | Fonte e citação | Licença (evidência) | Distribuir / link |
|---|---|---|---|---|---|---|---|
| 1 | `asia` | Asia (clínica do tórax) | Medicina (ensino) | 8 / 8, 18 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-small.html#asia)** · bnlearn `asia`. S. L. Lauritzen, D. J. Spiegelhalter, "Local computations with probabilities on graphical structures and their application to expert systems", *JRSS B* 50(2), 1988. doi:[10.1111/j.2517-6161.1988.tb01721.x](https://doi.org/10.1111/j.2517-6161.1988.tb01721.x) | arquivos do bnlearn: não declarada | link → importar (o UnBBayes já tem uma cópia mais antiga em `examples/bn/net/asia.net`) |
| 2 | `alarm` | ALARM | Medicina (monitoramento de pacientes) | 37 / 46, 509 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-medium.html#alarm)** · bnlearn `alarm`. I. A. Beinlich, H. J. Suermondt, R. M. Chavez, G. F. Cooper, "The ALARM monitoring system…", AIME 1989, Springer. doi:[10.1007/978-3-642-93437-7_28](https://doi.org/10.1007/978-3-642-93437-7_28) | arquivos do bnlearn: não declarada | link → importar (o UnBBayes já tem uma cópia mais antiga em `examples/bn/net/alarm.net`) |
| 3 | `sachs` | Sinalização de proteínas de Sachs | Biologia | 11 / 17, 178 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-small.html#sachs)** · bnlearn `sachs`. K. Sachs, O. Perez, D. Pe'er, D. A. Lauffenburger, G. P. Nolan, "Causal protein-signaling networks derived from multiparameter single-cell data", *Science* 308, 2005. doi:[10.1126/science.1105809](https://doi.org/10.1126/science.1105809) | arquivos do bnlearn: não declarada | link → importar |
| 4 | `child` | CHILD | Medicina (diagnóstico neonatal) | 20 / 25, 230 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-medium.html#child)** · bnlearn `child`. D. J. Spiegelhalter, R. G. Cowell, "Learning in probabilistic expert systems", *Bayesian Statistics 4*, Clarendon Press, 1992 (sem DOI) | arquivos do bnlearn: não declarada | link → importar |

1. **Asia.** É a primeira rede clássica: uma visita à Ásia, o hábito de fumar e três doenças pulmonares por trás de um raio X e de um sintoma. É pequena o bastante para ler todas as tabelas e mostra o efeito de explicação (um raio X positivo aumenta tanto a tuberculose quanto o câncer). É a primeira parada natural da galeria.
2. **ALARM.** É um modelo de monitoramento em anestesia e o benchmark padrão de tamanho médio para inferência e aprendizagem de estrutura. Na galeria, mostra uma rede de diagnóstico realista, com muitos alarmes observáveis e poucas causas ocultas.
3. **Sachs.** A sua estrutura foi aprendida de dados de citometria de fluxo de 11 proteínas e conferida com vias de sinalização conhecidas. É o exemplo usual de rede aprendida de dados e comparada com o conhecimento do domínio, uma ponte para o módulo de aprendizagem.
4. **CHILD.** Diagnostica cardiopatias congênitas em recém-nascidos ("bebês azuis") a partir de achados clínicos. Com 20 nós e até 6 estados por nó, é um bom passo intermediário entre a Asia e a ALARM.

### Exemplos de livros-texto (só citação e link)

| # | Id | Modelo | Domínio | Tamanho | Fonte e citação | Licença (evidência) | Distribuir / link |
|---|---|---|---|---|---|---|---|
| 5 | `darwiche-exam-grade` | Nota da prova ("Tirei A?") | Ensino | 8 nós | **[Fonte](https://doi.org/10.1017/CBO9780511811357)** · A. Darwiche, *Modeling and Reasoning with Bayesian Networks*, Cambridge University Press, 2009, Figura 1.3. doi:[10.1017/CBO9780511811357](https://doi.org/10.1017/CBO9780511811357). **Conferido** em 13/12/2026 no trecho gratuito da editora ([PDF](https://assets.cambridge.org/97805218/84389/excerpt/9780521884389_excerpt.pdf), páginas 8–9). | Livro: © Cambridge University Press (termos da editora) | só link |
| 6 | `kn-cancer` | Câncer | Ensino | 5 / 4, 10 parâmetros | **[Fonte](https://doi.org/10.1201/b10391)** · K. B. Korb, A. E. Nicholson, *Bayesian Artificial Intelligence*, 2ª ed., CRC Press, 2010, §2.2.2. doi:[10.1201/b10391](https://doi.org/10.1201/b10391). Também bnlearn `cancer` | Livro: © CRC Press; arquivo do bnlearn: não declarada | só link |
| 7 | `kn-earthquake` | Terremoto | Ensino | 5 / 4, 10 parâmetros | **[Fonte](https://doi.org/10.1201/b10391)** · Korb & Nicholson 2010, §2.5.1, mesmo DOI. Também bnlearn `earthquake` | Livro: © CRC Press; arquivo do bnlearn: não declarada | só link |

5. **Nota da prova.** É o exemplo de abertura do livro. Um estudante espera um A mas recebe um B e pesa as causas possíveis: uma questão não corrigida, uma resposta errada, um erro de lançamento, uma leitura errada. A resposta de um colega é a evidência. Mostra várias explicações concorrentes e como a evidência decide entre elas. Os 8 nós são binários. A figura mostra só três das suas tabelas, então a entrada aponta para o livro e não reconstrói o modelo.
6. **Câncer.** Poluição e fumo causam câncer, e o câncer causa um resultado de raio X e dispneia. É o exemplo que o livro usa do começo ao fim para o raciocínio preditivo, diagnóstico e intercausal.
7. **Terremoto.** A versão de Korb & Nicholson da história do alarme contra ladrões, com dois vizinhos que telefonam. Tem link com o número da seção, para o leitor acompanhar as consultas resolvidas no livro.

### Risco em engenharia (bnRep: só link)

| # | Id | Modelo | Domínio | Tamanho | Fonte e citação | Licença (evidência) | Distribuir / link |
|---|---|---|---|---|---|---|---|
| 8 | `bnrep-earthquake` | Atrasos no transporte marítimo costeiro após um terremoto | Risco em transporte | 40 nós | **[Fonte](https://github.com/manueleleonelli/bnRep/blob/master/man/earthquake.Rd)** · bnRep `earthquake`. F. Goerlandt, S. Islam, "A Bayesian network risk model for estimating coastal maritime transportation delays following an earthquake in British Columbia", *Reliability Engineering & System Safety* 214, 2021, 107708. doi:[10.1016/j.ress.2021.107708](https://doi.org/10.1016/j.ress.2021.107708) | bnRep: MIT (código do pacote); rede: não declarada; artigo: licença de usuário TDM da Elsevier (Crossref) | só link |
| 9 | `bnrep-accidents` | Acidentes no transporte marítimo | Risco em transporte | 17 nós | **[Fonte](https://github.com/manueleleonelli/bnRep/blob/master/man/accidents.Rd)** · bnRep `accidents`. S. Fan, Z. Yang, E. Blanco-Davis, J. Zhang, X. Yan, "Analysis of maritime transport accidents using Bayesian networks", *Proc. IMechE Part O: J. Risk and Reliability* 234(3), 2020. *DOI não encontrado na Crossref; a confirmar.* | bnRep: MIT (código do pacote); rede: não declarada | só link |

8. **Atrasos no transporte marítimo costeiro após um terremoto.** Estima os atrasos na navegação costeira depois de um grande terremoto, a partir dos danos nos portos, do estado das rotas e da resposta de emergência. É um modelo de risco moderno, de tamanho moderado, e mostra redes bayesianas na resiliência de infraestrutura.
9. **Acidentes no transporte marítimo.** Liga fatores humanos, do navio, do ambiente e da gestão ao tipo de acidente. É um modelo típico de fatores de risco, do tipo que engenheiros de segurança constroem a partir de registros de acidentes.

### Medicina

| # | Id | Modelo | Domínio | Tamanho | Fonte e citação | Licença (evidência) | Distribuir / link |
|---|---|---|---|---|---|---|---|
| 10 | `hepar2` | HEPAR II | Medicina (doenças do fígado) | 70 / 123, 1.453 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-large.html#hepar2)** · bnlearn `hepar2`. A. Oniśko, *Probabilistic Causal Models in Medicine: Application to Diagnosis of Liver Disorders*, tese de doutorado, Academia Polonesa de Ciências, 2003 (sem DOI) | arquivos do bnlearn: não declarada | link → importar |
| 11 | `pathfinder` | Pathfinder | Medicina (patologia de linfonodos) | 109 / 195, 72.079 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-verylarge.html#pathfinder)** · bnlearn `pathfinder`. D. Heckerman, E. Horvitz, B. Nathwani, "Toward normative expert systems: Part I. The Pathfinder project", *Methods of Information in Medicine* 31, 1992. doi:[10.1055/s-0038-1634867](https://doi.org/10.1055/s-0038-1634867) | arquivos do bnlearn: não declarada | só link: **o núcleo ainda não lê o arquivo do bnlearn** (notação científica) |

10. **HEPAR II.** Diagnostica doenças do fígado a partir de fatores de risco, sintomas e exames de laboratório, e os seus números foram aprendidos de uma base de dados clínica. É um modelo de diagnóstico de tamanho real que ainda roda na hora.
11. **Pathfinder.** Foi um dos primeiros sistemas especialistas a usar uma rede bayesiana, para diagnosticar doenças dos linfonodos. Tem importância histórica. O UnBBayes já traz uma cópia própria (`examples/bn/net/Pathfinder.net`), mas a procedência dessa cópia não está registrada, então esta entrada aponta para a fonte no bnlearn até o bug do leitor ser corrigido.

### Meio ambiente

| # | Id | Modelo | Domínio | Tamanho | Fonte e citação | Licença (evidência) | Distribuir / link |
|---|---|---|---|---|---|---|---|
| 12 | `mildew` | Mildew (MIDAS) | Agricultura | 35 / 46, 540.150 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-medium.html#mildew)** · bnlearn `mildew`. A. L. Jensen, F. V. Jensen, "MIDAS: an influence diagram for management of mildew in winter wheat", UAI 1996 (nenhum DOI encontrado) | arquivos do bnlearn: não declarada | link → importar |
| 13 | `hailfinder` | Hailfinder | Previsão do tempo | 56 / 66, 2.656 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-large.html#hailfinder)** · bnlearn `hailfinder`. B. Abramson, J. Brown, W. Edwards, A. Murphy, R. L. Winkler, "Hailfinder: a Bayesian system for forecasting severe weather", *Int. J. Forecasting* 12(1), 1996. doi:[10.1016/0169-2070(95)00664-8](https://doi.org/10.1016/0169-2070(95)00664-8) | arquivos do bnlearn: não declarada | link → importar |

12. **Mildew.** É a parte de chance do MIDAS, que aconselha o uso de fungicida no trigo de inverno a partir do tempo, da lavoura e do míldio. As suas tabelas são grandes (mais de meio milhão de parâmetros), mas a estrutura é fácil de ler, então ela mostra até onde uma tabela de probabilidades pode crescer.
13. **Hailfinder.** Prevê granizo forte de verão no nordeste do Colorado, combinando observações meteorológicas com o julgamento de especialistas. É um exemplo clássico de modelo elicitado de especialistas.

### Mais quatro clássicos, e dois para completar o conjunto

| # | Id | Modelo | Domínio | Tamanho | Fonte e citação | Licença (evidência) | Distribuir / link |
|---|---|---|---|---|---|---|---|
| 14 | `survey` | Survey (meio de transporte) | Ciências sociais (ensino) | 6 / 6, 21 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-small.html#survey)** · bnlearn `survey`. M. Scutari, J.-B. Denis, *Bayesian Networks with Examples in R*, 2ª ed., Chapman & Hall, 2021. doi:[10.1201/9780429347436](https://doi.org/10.1201/9780429347436) | Exemplo de livro: só link (regra dos livros-texto) | só link |
| 15 | `insurance` | Insurance | Risco de seguro de automóvel | 27 / 52, 1.008 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-medium.html#insurance)** · bnlearn `insurance`. J. Binder, D. Koller, S. Russell, K. Kanazawa, "Adaptive probabilistic networks with hidden variables", *Machine Learning* 29, 1997. doi:[10.1023/A:1007421730016](https://doi.org/10.1023/A:1007421730016) | arquivos do bnlearn: não declarada | link → importar |
| 16 | `water` | Water (tratamento de esgoto) | Engenharia (controle de processos) | 32 / 66, 10.083 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-medium.html#water)** · bnlearn `water`. F. V. Jensen, U. Kjærulff, K. G. Olesen, J. Pedersen, relatório técnico (em dinamarquês), Judex Datasystemer, Aalborg, 1989 (sem DOI) | arquivos do bnlearn: não declarada | link → importar |
| 17 | `andes` | ANDES (tutor de física) | Educação (modelagem do estudante) | 223 / 338, 1.157 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-verylarge.html#andes)** · bnlearn `andes`. C. Conati, A. S. Gertner, K. VanLehn, M. J. Druzdzel, "On-line student modeling for coached problem solving using Bayesian networks", *User Modeling (UM97)*, Springer, 1997. doi:[10.1007/978-3-7091-2670-7_24](https://doi.org/10.1007/978-3-7091-2670-7_24) | arquivos do bnlearn: não declarada | link → importar |
| 18 | `barley` | Barley | Agricultura | 48 / 84, 114.005 parâmetros | **[Fonte](https://www.bnlearn.com/bnrepository/discrete-medium.html#barley)** · bnlearn `barley`: um modelo preliminar do projeto dinamarquês de cevada cervejeira cultivada sem pesticidas (K. Kristensen, I. A. Rasmussen e outros; a página não dá ano nem veículo) | arquivos do bnlearn: não declarada | só link; **só no desktop: grande demais para o limite de consultas da web** |
| 19 | `bnrep-estuary` | Saúde ecológica de estuários | Meio ambiente | 30 nós | **[Fonte](https://github.com/manueleleonelli/bnRep/blob/master/man/estuary.Rd)** · bnRep `estuary`. J. R. Zeldis, D. R. Plew, "Predicting and scoring estuary ecological health using a Bayesian belief network", *Frontiers in Marine Science* 9, 2022, 898992. doi:[10.3389/fmars.2022.898992](https://doi.org/10.3389/fmars.2022.898992) | **Artigo: CC BY 4.0** (registro de licença na Crossref). bnRep: MIT; rede: não declarada | link agora; candidata a **distribuir**, porque o artigo é CC BY |

14. **Survey.** Um modelo de seis nós de como idade, sexo, escolaridade, ocupação e residência se relacionam com a escolha do meio de transporte. É o primeiro exemplo resolvido do livro do bnlearn, então serve a quem chega ao UnBBayes vindo do R.
15. **Insurance.** Estima os custos esperados de sinistros de um segurado de automóvel, e tem variáveis ocultas. É um benchmark padrão com muitos pais por nó.
16. **Water.** Modela os processos biológicos de uma estação de tratamento de esgoto ao longo de fatias de tempo. É uma rede em fatias de tempo com tabelas grandes, um bom contraste de engenharia com os modelos médicos.
17. **ANDES.** É o modelo do estudante do tutor de física Andes: acompanha quais regras de física um estudante sabe a partir dos passos que ele dá ao resolver problemas. Com 223 nós, é o maior modelo que a galeria da web consegue rodar, e mostra redes bayesianas fora da medicina e da engenharia.
18. **Barley.** Apoia decisões sobre o cultivo de cevada cervejeira sem pesticidas. Tem a maior árvore de junção da lista e mostra quando a inferência exata fica cara. Roda no UnBBayes Desktop, mas passa do limite de consultas da web, então a galeria a lista como só no desktop.
19. **Saúde ecológica de estuários.** Dá uma nota à saúde ecológica de um estuário a partir da carga de nutrientes, da renovação da água e de outros fatores de estresse. O artigo de origem é de acesso aberto sob CC BY 4.0, o que a torna a melhor candidata para a primeira importação distribuída do bnRep (trabalho futuro).

## Totais

- **Distribuídos:** nenhum. A licença dos arquivos do bnlearn não está declarada, então cada entrada aponta para a sua fonte.
- **Link → importar (localmente; distribuído só se uma licença permitir claramente):** 10. Asia, ALARM, Sachs, CHILD, HEPAR II, Mildew, Hailfinder, ANDES, Insurance e Water. O `tools/gallery/catalogue.py` lista exatamente esses, e o importador já converte os dez para uma pasta local que não vai para o repositório.
- **Só link:** 9. São os exemplos de livros-texto (a nota da prova de Darwiche, os dois de Korb & Nicholson e o Survey), os modelos do bnRep (os dois de risco em engenharia e o de estuários), a Pathfinder (até o bug do leitor, #1684, ser corrigido) e a Barley (só no desktop).

Versão em inglês: [Gallery models](../gallery/list.md).
