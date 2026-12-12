# Scenario research for the UnBBayes MCP server design doc

Compiled 2026-12-05. Every claim below was checked against the page cited next to it, unless it is marked
**[UNVERIFIED]** or **[SECONDARY]** (seen only on a third-party page, not on the primary source).
Numbers are copied from the cited pages; none were computed here except where marked "(arithmetic, not from source)".
Fetch notes: some primary pages (PubMed, PMC, RSNA, Kaggle, Metaculus terms, NEJM AI) refused automated
fetches (403, cookie wall, captcha or Cloudflare challenge). Where that happened the fallback source is named.

---

## 1. Prediction markets as a source of probabilities for a Bayesian network

### 1a. Prior work

**Market scoring rules and combinatorial markets (Hanson)**

- Hanson, R. (2003). "Combinatorial Information Market Design." *Information Systems Frontiers* 5(1):107-119,
  DOI 10.1023/A:1022058209073. Introduces market scoring rules as a fix for thin markets and irrational
  participation in combinatorial markets. Citation confirmed via the IDEAS/Crossref record surfaced by search;
  full text at https://healy.econ.ohio-state.edu/pubfiles/infomkts/litreview/Hanson%20-%20Combinatorial%20Information%20Market%20Design%2003.pdf
  (I did not open the PDF.)
- Hanson, R. (2007). "Logarithmic Market Scoring Rules for Modular Combinatorial Information Aggregation."
  *Journal of Prediction Markets* 1(1):3-15. Key point for us: only the logarithmic rule preserves conditional
  probabilities and conditional independence when someone trades on one event given another, which is what makes
  an LMSR market representable as a Bayesian network.
  https://ideas.repec.org/a/buc/jpredm/v1y2007i1p3-15.html

**Complexity and Bayesian-network-structured market makers (Chen, Pennock and co-authors)**

- Chen, Fortnow, Lambert, Pennock, Wortman (2008). "Complexity of Combinatorial Market Makers." arXiv:0802.1362
  (also EC 2008 per later citations [UNVERIFIED venue]). LMSR pricing is #P-hard even for restricted betting
  languages. https://arxiv.org/abs/0802.1362
- Chen, Goel, Pennock (2008). "Pricing combinatorial markets for tournaments." STOC 2008, pp. 305-314.
  Models the price distribution as a Bayesian network (a binary tree for a single-elimination tournament) and
  identifies "structure-preserving" securities that keep pricing polynomial.
  https://researchr.org/publication/ChenGP08 ; extended abstract https://www.5harad.com/papers/tournaments.pdf
- Pennock, D. M., Xia, L. (2011). "Price Updating in Combinatorial Prediction Markets with Bayesian Networks."
  UAI 2011, PMLR R9:647-654. Generalises the tournament result; links LMSR markets to probabilistic belief
  aggregation; characterises the structure-preserving securities for decomposable networks.
  https://proceedings.mlr.press/r9/pennock11a.html
- Dudík, Lahaie, Pennock (2012). "A Tractable Combinatorial Market Maker Using Constraint Generation." EC 2012,
  DOI 10.1145/2229012.2229047 (citation confirmed only via a Crossref reference list; I did not reach the paper).
  Used as the pricing engine of the 2013 EC paper "A Combinatorial Prediction Market for the U.S. Elections"
  (Dudík, Lahaie, Pennock, Rothschild). https://www.microsoft.com/en-us/research/?p=164804
- Kroer, Dudík, Lahaie, Balakrishnan (2016). "Arbitrage-Free Combinatorial Market Making via Integer
  Programming." EC 2016, arXiv:1606.02825. States that pricing is NP-hard or #P-hard in the simplest combinatorial
  settings; describes the 2012 market maker as alternating trades with partial arbitrage removal.
  https://arxiv.org/abs/1606.02825

**DAGGRE and SciCast (George Mason University), Bayesian networks with market edits**

- SciCast was run by George Mason University; the January 10, 2014 GMU news item calls it "the first general
  'combinatorial' prediction market", names Charles Twardy (GMU) as principal investigator, and quotes the IARPA
  ForeST programme manager.
  https://cec.gmu.edu/news/2014-01/scicast-crowdsources-forecasts-science-and-technology-events-and-innovations
- SciCast grew out of DAGGRE (Decomposition-Based Elicitation and Aggregation), an IARPA ACE project that
  implemented Hanson's combinatorial market idea; SciCast was on hiatus by January 2016.
  https://en.wikipedia.org/wiki/SciCast
- Sun, Hanson, Laskey, Twardy (2012). "Probability and Asset Updating using Bayesian Networks for Combinatorial
  Prediction Markets." UAI 2012, arXiv:1210.4900. Generalises junction-tree inference to track each trader's
  assets, min-asset state and expected assets. **Direct UnBBayes link (verified in the PDF text):** "currently we
  are developing a Java implementation in UnBBayes (Matsumoto et al., 2011)", and the acknowledgements thank
  "graduate student Shou Matsumoto for coding the Java implementation." https://arxiv.org/abs/1210.4900
- Laskey, Sun, Hanson, Twardy, Matsumoto, Goldfedder (2018). "Graphical Model Market Maker for Combinatorial
  Prediction Markets." *JAIR* 63:421-460. Compares the DAGGRE algorithm, the SciCast block-merge algorithm, and a
  newer one; frames the market as crowdsourcing the structure and parameters of a Bayesian network.
  https://jair.org/index.php/jair/article/view/11249
- Berea, Maxwell, Twardy (AAAI paper) show a Bayesian network decomposing a target question (Greek exit) into
  causes and indicators traded on DAGGRE. https://cdn.aaai.org/ocs/5642/5642-23862-1-PB.pdf (seen via search
  snippet only [SECONDARY]).
- **Local evidence in this workspace (UnBBayes SVN trunk):** module `modules/MarkovEngine` has package
  `edu.gmu.ace.scicast` (`MarkovEngineImpl` authored by Shou Matsumoto, initialises a network named "DAGGRE",
  test fixtures `DAGGRE5p5.net`, `GreekExit.xml`); there is also `modules/edu.gmu.scicast.mebn.questionGenerator`
  and an SVN branch `branches/UnBBayesDAGGRE` (see `docs/project/svn-history.md` in the wt-635 checkout).
  So UnBBayes code was the DAGGRE/SciCast market engine lineage. This is a strong story for the design doc.

**Coherence and arbitrage across related markets**

- Saguillo, Ghafouri, Kiffer, Suarez-Tangil (2025). "Unravelling the Probabilistic Forest: Arbitrage in
  Prediction Markets." AFT 2025 (LIPIcs vol. 354), arXiv:2508.03474. Polymarket markets resolved April 1, 2024 to
  April 1, 2025. Two types: "Market Rebalancing Arbitrage" (within a market) and "Combinatorial Arbitrage"
  (across markets). Abstract: "a realized estimate of 40 million USD of profit extracted." They used an LLM
  (DeepSeek-R1-Distill-Qwen-32B) to infer valid joint outcomes of market pairs; in the U.S.-election group the LLM
  flagged 1,576 pairs as dependent, and after checks 13 pairs met their strict combinatorial-arbitrage
  definition. https://arxiv.org/abs/2508.03474 ; https://arxiv.org/html/2508.03474v1
  - Relevance: the paper shows (i) logically related markets are measurably incoherent and (ii) an LLM can
    propose the logical dependencies, which is exactly the "LLM proposes structure, BN enforces coherence" split.
- arXiv:2605.00864 studies single-market and combinatorial arbitrage in Polymarket NBA markets (75M+ order-book
  snapshots, 173 games) [SECONDARY: from search snippet only; not opened]. https://arxiv.org/html/2605.00864v1
- I did not find a peer-reviewed Kalshi-vs-Polymarket cross-venue arbitrage study. **[UNVERIFIED gap]**

**LLM forecasting with market or crowd data, Brier-score evaluations**

- Halawi, Zhang, Chen (Yueh-Han), Steinhardt. "Approaching Human-Level Forecasting with Language Models."
  NeurIPS 2024 poster (https://nips.cc/virtual/2024/poster/95949), arXiv:2402.18563. Retrieval-augmented system;
  questions from Metaculus, GJOpen, INFER, Polymarket, Manifold; 914 test questions. Quote: "our averaged Brier
  score is .179, while the crowd achieves .149". https://arxiv.org/html/2402.18563v1
- Schoenegger, Tuminauskaite, Park, Tetlock. "Wisdom of the silicon crowd: LLM ensemble prediction capabilities
  rival human crowd accuracy." *Science Advances* 10(45), 2024, DOI 10.1126/sciadv.adp1528. 12 LLMs, 31 binary
  questions, 925 human forecasters; LLM ensemble statistically indistinguishable from the human crowd; showing
  GPT-4 and Claude 2 the human median improved accuracy by 17 to 28%, but simple averaging of human and machine
  forecasts did better. https://researchonline.lse.ac.uk/id/eprint/125626 ; https://arxiv.org/abs/2402.19379
- Karger, Bastani, Chen, Jacobs, Halawi, Zhang, Tetlock. "ForecastBench: A Dynamic Benchmark of AI Forecasting
  Capabilities." ICLR 2025, arXiv:2409.19839. 1,000 auto-generated questions whose answers are unknown at
  submission (prevents leakage); question sources include Manifold, Metaculus, Polymarket, RFI. Abstract: "expert
  forecasters outperform the top-performing LLM" (p < 0.001). In arXiv v4, Table 2 (200-question human subset):
  superforecaster median Brier 0.092 (Section 4.2 gives 0.091), general public median 0.114, best LLM
  (Claude-3.5-Sonnet-20240620) 0.114. Live leaderboard: https://www.forecastbench.org (numbers change; not checked).
  https://arxiv.org/abs/2409.19839 ; https://arxiv.org/html/2409.19839v4

### 1b. Data access (read-only)

Live probe on 2026-12-05: a single unauthenticated GET returned HTTP 200 from each of
`https://gamma-api.polymarket.com/markets?limit=1`, `https://external-api.kalshi.com/trade-api/v2/markets?limit=1`,
`https://api.manifold.markets/v0/markets?limit=1`, `https://www.metaculus.com/api/posts/?limit=1`.
Technical access is not the same as permission: see the terms column, which is the binding constraint.

| Platform | Base URL(s) | Auth for read-only market data | Rate limits | Terms relevant to research |
|---|---|---|---|---|
| Polymarket | Gamma `https://gamma-api.polymarket.com`; CLOB `https://clob.polymarket.com`; Data `https://data-api.polymarket.com` ([API intro](https://docs.polymarket.com/api-reference/introduction.md)) | Gamma and Data described as "fully public — no authentication required"; CLOB mixes public (order book, prices) and authenticated (orders) endpoints ([getting started](https://docs.polymarket.com/getting-started/api.md), via search snippet [SECONDARY]); probe confirms Gamma works without auth | IP-based, per 10 s: Gamma general 4,000, `/markets` 300, `/events` 500; CLOB general 9,000, `/book` 1,500, `/prices-history` 1,000. Exceeding is throttled, not rejected ([rate limits](https://docs.polymarket.com/quickstart/introduction/rate-limits)) | ToS s.4.2 prohibits using "any data mining tools, robots, crawlers, or similar data gathering and extraction tools" to scrape or extract data from the Site, and bars redistributing Data to a "Capital Market Client" without written agreement; s.5.1 grants a "personal, limited, revocable, non-exclusive" licence ([ToS](https://polymarket.com/tos)). **Tension:** the ToS wording targets the Site but also restricts Data "directly or through an API"; ask Polymarket in writing before bulk collection or publishing a dataset. Jurisdiction: US is "Regulatory-Restricted (Close-Only on Frontend and API)" for trading; the geoblock page covers order placement and does not say reading data is blocked ([geoblock](https://docs.polymarket.com/api-reference/geoblock.md)). |
| Kalshi | `https://external-api.kalshi.com/trade-api/v2` per the official quickstart ([quickstart](https://docs.kalshi.com/getting_started/quick_start_market_data)); `api.elections.kalshi.com` appears only in third-party tools [UNVERIFIED] | Quickstart: "Kalshi provides several public endpoints that don't require API keys" (series, markets, events, orderbook) | Basic tier: Predictions Read budget 200 tokens/s, default 10 tokens/request (about 20 reads/s), burst 600 tokens; "Unauthenticated public requests are subject to separate limits" (numbers not published) ([rate limits](https://docs.kalshi.com/getting_started/rate_limits)) | **Most restrictive.** Kalshi Developer Agreement v1.1, s.3: "Use of Kalshi APIs is expressly limited to facilitating a members own trading on the Exchange"; s.3.1 prohibits "Collecting, caching, aggregating, or storing data or content accessed via the API except for purposes of facilitating your own trading", and sharing with third parties without written authorisation; s.3.5 prohibits access "for any other benchmarking or competitive purposes" ([Developer Agreement PDF](https://kalshi-public-docs.s3.amazonaws.com/Kalshi-Developer-Agreement.pdf); text extracted locally). I could not confirm whether v1.1 is still the current version. Research use needs written permission from Kalshi. |
| Manifold | `https://api.manifold.markets` (old `manifold.markets/api` deprecated) | Market endpoints (`GET /v0/markets`, `/v0/market/[id]`, `/v0/search-markets`) "Requires no auth" | "500 requests per minute per IP"; "Please don't use multiple IP addresses to circumvent this limit." | API use "is subject to our Terms of Service"; academic, personal, non-commercial use permitted; "You may not use API data to train AI/ML models for commercial purposes without obtaining a data license from us"; access may be terminated at any time ([API docs](https://docs.manifold.markets/api)). **Most research-friendly**, but Manifold uses play money (mana), so prices are a weaker probability signal [general knowledge; not re-verified today]. |
| Metaculus | `https://www.metaculus.com/api/` (e.g. `/api/posts/`); older `/api2/` paths seen only in third-party clients [UNVERIFIED] ([API page](https://www.metaculus.com/api/), Swagger UI) | Third-party guides say a token (`Authorization: Token <token>`) is required [SECONDARY: https://www.alphascope.app/blog/metaculus-api]; my unauthenticated probe of `/api/posts/?limit=1` returned 200 with data, so at least some reads work without a token. Aggregates moved to `question.aggregations`; community prediction renamed "recency_weighted" ([2024 API notebook](https://metaculus.com/notebooks/28595/updates-to-metaculus-api)) | Not found **[UNVERIFIED]** | Terms page returned 403 to automated fetch. Secondary source says the Terms "restrict commercial use and unauthorized collection" and that API guidance requires "prior written permission for AI/ML training, evaluation or development" [SECONDARY, https://www.alphascope.app/blog/metaculus-api]. Read https://www.metaculus.com/terms-of-use/ in a browser before use. Metaculus is a forecasting aggregator, not a market (no prices, no fees). |

Kalshi is a CFTC-regulated exchange; Polymarket's US activity runs through a separately regulated entity (QCX LLC,
"Polymarket US") per CFTC filings [SECONDARY, via search snippet of cftc.gov filings]. Not needed for read-only
research, but relevant to the regulatory framing in section 4.

### 1c. Suggested evaluation design (proposal, not from a source)

Goal: test whether a coherent Bayesian network built from related markets at time t predicts resolutions better
than (a) each market's own price, (b) an LLM alone, (c) an LLM that builds the network and UnBBayes computes it.

1. **Question clusters.** Pick clusters of 3-8 logically or causally related binary questions that resolve after
   t (e.g. an election winner, state-level results, a policy outcome conditional on the winner). Saguillo et al.
   show LLM-proposed dependencies need checking: of 1,576 LLM-flagged pairs only 13 survived strict checks.
   Freeze the cluster and resolution criteria before t.
2. **Snapshot at t.** Record mid prices (not last trade) and bid-ask spread, volume and open interest for every
   market in the cluster, from one venue per cluster (avoids cross-venue resolution mismatches). Keep the raw JSON.
3. **Build the network.**
   - *Structure:* LLM proposes nodes and edges from the market descriptions; human or rule check; logical
     constraints become deterministic CPTs.
   - *Parameters:* marginals from prices; conditionals from conditional markets where they exist, else from the LLM,
     flagged as elicited. Fit CPTs so the network's marginals match observed prices as closely as possible
     (least-squares or KL to prices), which removes incoherence.
   - Compute all posteriors in UnBBayes (exact junction tree).
4. **Arms.** (A) raw market price per question; (B) coherent BN marginals; (C) LLM-alone probability (same
   model, same information cut-off, no market prices); (D) LLM given the prices (Schoenegger et al. found showing
   the human median helps but averaging helps more, so include (E) simple average of A and C).
5. **Scoring.** Brier score per question and per cluster, with Murphy decomposition (reliability, resolution);
   log score as a secondary; paired bootstrap over clusters (questions inside a cluster are correlated, so the
   cluster is the resampling unit). Pre-register the arms and the metric.
6. **Size.** ForecastBench used 200 questions for the human comparison and found a superforecaster-vs-best-LLM gap of
   0.114 vs 0.092 Brier; expect to need clusters totalling a few hundred questions to see differences of that size [judgement,
   not a power calculation].

**Pitfalls**

- *Thin markets:* wide spreads and low volume make the price a poor probability; filter on spread and volume, and
  weight or drop thin markets. Hanson (2003) frames market scoring rules as a response to thin markets, but
  order-book venues (Polymarket CLOB, Kalshi) do not have an automated market maker for every market.
- *Fees and favourite-longshot effects:* prices inside the fee band are not arbitrageable, so small incoherence
  may be rational. Kalshi's taker fee is reported as round-up(0.07 x contracts x P x (1-P)), peaking at 50c
  [SECONDARY; check https://kalshi.com/docs/kalshi-fee-schedule.pdf]. Polymarket fees not checked
  **[UNVERIFIED]**.
- *Resolution ambiguity:* resolution sources and edge cases differ across venues and even across markets on one
  venue; Polymarket "NegRisk" multi-outcome groups behave differently from single markets (Saguillo et al.).
  Record the resolution text at t.
- *Leakage:* the LLM must not know outcomes. Use only questions resolving after the model's training cut-off
  (ForecastBench's design), freeze retrieval at t (Halawi et al. use retrieval dates), and never feed post-t
  prices.
- *Selection bias:* clusters chosen because they "look incoherent" will favour the BN arm; sample clusters by a
  rule fixed in advance.
- *Terms of use:* Kalshi's Developer Agreement forbids storing API data except for one's own trading; Polymarket's
  ToS restricts data gathering tools; Manifold is the cleanest for a published research dataset (non-commercial),
  Metaculus terms need a human read.

---

## 2. Ads scenario: "why did CTR drop?"

### Public click-log datasets

| Dataset | Size | Columns | Licence / terms |
|---|---|---|---|
| Criteo 1TB Click Logs | 24 files, one per day; Hugging Face viewer shows "train (4.37B rows)"; Criteo PR (2015) says over 4 billion lines and over 1TB | label (click), 13 integer (mostly count) features, 26 categorical features "hashed onto 32 bits for anonymization purposes"; tab-separated; feature semantics undisclosed; clicks and non-clicks subsampled at different rates ([download page](https://ailab.criteo.com/download-criteo-1tb-click-logs-dataset/)) | Hugging Face card (criteo org) lists `cc-by-nc-sa-4.0` ([HF](https://huggingface.co/datasets/criteo/CriteoClickLogs)). Criteo's own "Terms of Use Criteo dataset" page returned 404 to fetch **[UNVERIFIED text]**. |
| Criteo Display Advertising Challenge (Kaggle, 2014) | 45,840,617 records in the RecZoo Criteo_x4 re-split (8:1:1) ([HF Criteo_x4](https://huggingface.co/datasets/reczoo/Criteo_x4/blob/main/README.md)); about a week of traffic [SECONDARY] | 13 numerical + 26 categorical fields (same scheme as above) | Kaggle rules page not fetchable; a Criteo post title says the "Kaggle contest dataset is now available for academic use" and Hivemall docs say one must accept the "CRITEO LABS DATA TERM OF USE" [SECONDARY] **[UNVERIFIED terms]** |
| Avazu CTR (Kaggle, 2014) | 40,428,967 records, about 10 days, 22 feature fields (RecZoo Avazu_x4) ([HF Avazu_x4](https://huggingface.co/datasets/reczoo/Avazu_x4)); 11 days per other write-ups [SECONDARY] | click label, hour (YYMMDDHH), site/app ids and categories, device fields, banner position, anonymised C1, C14-C21 [SECONDARY] | No licence on the HF mirror; Kaggle rules not fetchable **[UNVERIFIED]** |
| Criteo Attribution Modeling for Bidding | 30 days of live traffic, ~16.5M impressions, 45K conversions, 700 campaigns; 623 MB compressed, 2.4 GB raw | 22 columns: timestamp, uid, campaign, conversion, conversion_timestamp, conversion_id, attribution, click, click_pos, click_nb, cost, cpo, time_since_last_click, cat1-cat9 | "Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International Public License"; cite Diemert et al. 2017 ([Criteo AI Lab](https://ailab.criteo.com/?p=649)) |

None of these logs carries ground truth for *why* CTR changed (no labels for tracking outages, demand shifts or
auction changes), and the features are hashed. They are useful for realistic marginals (base CTR, conversion
delay, click-position distributions), not for a causal "why" demo with a known answer.

### Simulators with ground truth

- **AuctionGym** (Amazon; Jeunen, Murphy, Allison). Apache-2.0. "a simulation environment that enables reproducible
  offline evaluation of bandit and reinforcement learning approaches to ad allocation and bidding in online
  advertising auctions"; supports first- and second-price auctions with configurable bidders (truthful,
  bid-shading). AdKDD '22 best paper; KDD 2023 "Off-Policy Learning-to-Bid with AuctionGym".
  https://github.com/amzn/auction-gym ; https://www.amazon.science/publications/learning-to-bid-with-auctiongym
- **RecoGym** (Criteo AI Lab; Rohde, Bonner, Dunlop, Vasile, Karatzoglou, 2018). Apache-2.0, "Copyright CRITEO".
  OpenAI-Gym environment modelling user traffic on e-commerce and responses to recommendations (organic vs bandit
  sessions). Dependencies pinned to about 2019 (Python 3.6, gym 0.14), so maintenance is doubtful.
  https://github.com/criteo-research/reco-gym ; https://arxiv.org/abs/1808.00720
- I found no open simulator that models tracking or measurement failures (pixel outage, consent-rate change)
  alongside demand and auction dynamics. **[gap, searched; not found]**

**Recommendation.** For a "tracking issue vs demand vs auction change" Bayesian network with known ground truth,
write a small generative simulator whose causal graph *is* the ground truth (nodes: tracking health, consent rate,
seasonality/demand, competitor bids or reserve price, our bid, win rate, impressions, true clicks, recorded clicks,
recorded CTR). Inject one cause per scenario, sample observable metrics, and ask the LLM plus UnBBayes to infer the
cause; score diagnosis accuracy. Use AuctionGym (Apache-2.0) for the auction sub-model if a realistic win-rate
response to competition or reserve changes is wanted, and take base rates (CTR, conversion delay) from the Criteo
attribution dataset (CC BY-NC-SA: fine for a non-commercial demo, must credit and share alike). Real logs alone
cannot provide the answer key.

---

## 3. Medical scenario: base-rate examples a demo can cite

Rule for the demo: the MCP server's instructions require that every number shown comes from UnBBayes, so the demo
should *enter* the published inputs below and let UnBBayes compute the posterior, then compare with the published
answer.

### Example A: the classic mammography problem (Eddy 1982)

- Inputs: "a base rate of 1 percent", "a sensitivity of 80 percent", "a false-positive rate of 9.6 percent".
  "Approximately 95 out of 100 physicians wrongly reckoned this probability to be around 75 percent"; "the correct
  answer is 7.7 percent." (APS Observer, describing Eddy 1982)
  https://www.psychologicalscience.org/observer/helping-physicians-understand-screening-tests-will-improve-health-care
- Source: Eddy, D. M. (1982). "Probabilistic reasoning in clinical medicine: Problems and opportunities." In
  Kahneman, Slovic, Tversky (eds.), *Judgment under Uncertainty*, pp. 249-267, Cambridge University Press.
  https://www.cambridge.org/core/books/abs/judgment-under-uncertainty/probabilistic-reasoning-in-clinical-medicine-problems-and-opportunities/661E12D1ECD669EDB5B410407A4BB570
  (I did not see Eddy's original page; the numbers above are from the APS article.)

### Example B: Gigerenzer et al. (2007), 160 gynecologists

- Gigerenzer, Gaissmaier, Kurz-Milcke, Schwartz, Woloshin (2007). "Helping Doctors and Patients Make Sense of
  Health Statistics." *Psychological Science in the Public Interest* 8(2):53-96. Verified in the PDF text, p. 55:
  prevalence "1%", sensitivity "90%", false-positive rate "9%". Natural-frequency version: 10 of 1,000 women have
  cancer, 9 of them test positive, about 89 of the 990 without cancer test positive. Best answer: "Out of 10
  women with a positive mammogram, about 1 has breast cancer." Before training, the share of gynecologists
  choosing it "was slightly less than chance (21%)"; after natural-frequency training, "87%".
  https://www.stat.berkeley.edu/~aldous/157/Papers/health_stats.pdf ; PubMed https://pubmed.ncbi.nlm.nih.gov/26161749/

### Example C: real-world US mammography numbers (BCSC, NCI/SEER, USPSTF)

- **BCSC screening digital mammography 2007-2013** (1,682,504 exams): sensitivity 86.9% (8,529 of 9,812 cancers),
  specificity 88.9% (1,486,553 of 1,672,692 non-cancers), false-negative rate 0.8 per 1,000; cancer = tissue
  diagnosis within 1 year of the exam.
  https://www.bcsc-research.org/statistics/screening-performance-benchmarks-archive/screening-sens-spec-false-negative-archive
  Same cohort published as Lehman et al. (2017), *Radiology* 283(1):49-58 (RSNA and PubMed pages refused fetch;
  figures match the BCSC page). Newer BCSC DBT benchmarks (2011-2018): sensitivity 87.4%, specificity 92.2%
  [SECONDARY: search snippet of the 2023 Radiology update]. Current page:
  https://www.bcsc-research.org/statistics/screening-performance-benchmarks/performance-measures (not opened).
- **Prevalence by age** (NCI, from SEER Cancer Statistics Review 1975-2017): risk of diagnosis in the next 10 years
  for an average US woman: age 40, 1.55% (1 in 65); age 50, 2.40% (1 in 42); age 60, 3.54% (1 in 28); age 70, 4.09%
  (1 in 24). Lifetime 12.9% (about 1 in 8). https://www.cancer.gov/types/breast/risk-fact-sheet
  Caveat for the demo: a 10-year risk is not the prevalence of detectable cancer at one screen. The BCSC cancer
  detection rate (5.1 per 1,000 screens, Lehman 2017, [SECONDARY via search snippet]) is the closer per-screen
  base rate; label which one is used.
- **USPSTF (April 30, 2024):** "The USPSTF recommends biennial screening mammography for women aged 40 to 74
  years." Grade B. Modelling: biennial screening 40-74 "would result in 1376 false-positive results per 1000 women
  screened over a lifetime of screening." https://www.uspreventiveservicestaskforce.org/uspstf/recommendation/breast-cancer-screening

### Example D: infectious disease rapid test (Cochrane, SARS-CoV-2 antigen tests)

- **2022 review** (Dinnes et al., *Cochrane Database Syst Rev* 2022(7):CD013705): symptomatic participants,
  average sensitivity 73.0% (95% CI 69.3% to 76.4%; 109 evaluations), specificity 99.1%; asymptomatic, sensitivity
  54.7% (95% CI 47.7% to 61.6%; 50 evaluations), specificity 99.7%. Source: AAFP summary of the review (Cochrane
  PDF refused fetch). https://www.aafp.org/afp/2023/0400/cochrane-poc-rapid-antigen-tests-for-diagnosis-of-covid-19
- **2025 update** (pub4, 28 November 2025; asymptomatic focus): average sensitivity 55.0% (95% CI 50.9% to 59.0%),
  specificity 99.5% (95% CI 99.5% to 99.6%), 147 evaluations. Worked example, 10,000 people with no known contact,
  50 with COVID-19: "67 people would test positive for COVID-19. Of these, 40 people (60%) would not have COVID-19
  (false positive result)." https://www.cochrane.org/CD013705
  This is a ready-made demo: even at 99.5% specificity, most positives are false at 0.5% prevalence.

### Evidence that people and LLMs neglect base rates

- People: Eddy (1982) and Gigerenzer et al. (2007), above. Manrai et al. (2014), *JAMA Intern Med*
  174(6):991-993, replicated Casscells et al. (1978): prevalence 1/1000, false-positive rate 5%; 61 respondents;
  14 of 61 (23%) answered correctly (about 2%); the most common answer was 95% (27 of 61, 44%).
  https://pmc.ncbi.nlm.nih.gov/articles/PMC4955674
- LLMs, mixed evidence:
  - Binz & Schulz (2023), *PNAS* 120(6):e2218523120: GPT-3 did *not* fall for the base-rate fallacy on the cab
    problem, but responses changed with small vignette edits and the task was likely in training data.
    https://arxiv.org/abs/2206.14576 [abstract-level, via search snippets]
  - Talboy & Fuller (2023), arXiv:2304.01358: report GPT models answering a mammography problem with the incidence
    rate (10%) instead of the PPV (7.7%) [SECONDARY: from search snippet; the arXiv abstract page does not mention
    mammography]. https://arxiv.org/abs/2304.01358
  - Wang & Redelmeier, "Cognitive Biases and Artificial Intelligence," *NEJM AI* (reported Nov 2025): GPT-4 showed
    almost no base-rate neglect (94% and 93% accuracy in high- and low-prevalence scenarios) while showing other
    biases [SECONDARY: PsyPost report; NEJM AI page refused fetch]. https://ai.nejm.org/doi/10.1056/AIcs2400639 ;
    https://www.psypost.org/artificial-intelligence-exhibits-human-like-cognitive-errors-in-medical-reasoning/
  - Macmillan-Scott & Musolesi (2024), *Royal Society Open Science* 11(6), DOI 10.1098/rsos.240255: seven LLMs
    on Kahneman-Tversky style tasks show irrationality that differs from human patterns (base-rate results not
    checked). https://pmc.ncbi.nlm.nih.gov/articles/PMC11295941/
  - Takeaway for the design doc: the honest claim is not "LLMs always neglect base rates" but that LLM answers
    on Bayesian word problems are inconsistent and sensitive to wording, so an exact engine (UnBBayes) that the LLM
    must call gives auditable, reproducible numbers.

---

## 4. Markets scenario: Bayesian networks for macro event to asset move reasoning

**Literature**

- Rebonato, R., Denev, A. (2013/2014). *Portfolio Management under Stress: A Bayesian-Net Approach to Coherent
  Asset Allocation.* Cambridge University Press, ISBN 978-1-107-04811-9. Applies Bayesian nets to asset allocation
  under market distress or a specified scenario (e.g. a euro break-up); favours causal over correlation-based
  modelling. https://www.cambridge.org/core/books/portfolio-management-under-stress/481A8284865AAF4894011413D5E2D487
- Rebonato, R., Denev, A. (2011). "Coherent asset allocation and diversification in the presence of stress
  events." MPRA Paper No. 30534. Bayesian nets keep subjective stress-event probabilities logically consistent;
  allocation by utility maximisation over normal plus exceptional returns. https://mpra.ub.uni-muenchen.de/30534/
- Denev, A. *Probabilistic Graphical Models: A New Way of Thinking in Financial Modelling.* Risk Books; covers
  stress testing, asset allocation and credit risk with Bayesian nets.
  https://www.risk.net/probabilistic-graphical-models/6213121/probabilistic-graphical-models-an-introduction
  [publisher chapter pages seen via search; year not checked]
- Hatipoğlu, F. B., Uyar, U. (2019). "Examining the Dynamics of Macroeconomic Indicators and Banking Stock Returns
  with Bayesian Networks." *Business and Economics Research Journal* 10(4):807-822. BIST-100, oil, inflation,
  FX, interest rates, money supply vs four Turkish bank stocks, 2001-2017. https://ideas.repec.org/a/ris/buecrj/0424.html
- Liu, Feng, Guo (2021). Dynamic Bayesian network linking China's macroeconomy and stock market, *Complexity*,
  DOI 10.1155/2021/2574267; finds the link varies over time and the systems are mostly independent
  [SECONDARY: search snippet; DOAJ page refused fetch].

**Regulatory framing (not investment advice)**

- US Investment Advisers Act, 15 U.S.C. 80b-2(a)(11): an investment adviser is "any person who, for compensation,
  engages in the business of advising others ... as to the value of securities or as to the advisability of
  investing in, purchasing, or selling securities"; exclusion (D) for "the publisher of any bona fide newspaper,
  news magazine or business or financial publication of general and regular circulation."
  https://www.law.cornell.edu/uscode/text/15/80b-2
- *Lowe v. SEC*, 472 U.S. 181 (1985): impersonal advice in bona fide publications falls within the publisher
  exclusion. https://www.law.cornell.edu/supremecourt/text/472/181
- FINRA Regulatory Notice 24-09 (June 27, 2024): FINRA rules are technology neutral and "continue to apply when
  member firms use Gen AI or similar technologies"; no new requirements. https://www.finra.org/rules-guidance/notices/24-09
- SEC withdrew its 2023 predictive-data-analytics conflicts proposal on June 12, 2025 (Federal Register June 17,
  2025, 90 FR No. 115). https://www.govinfo.gov/content/pkg/FR-2025-06-17/html/2025-11110.htm
- Design implications (judgement, not legal advice): keep the markets demo explanatory (what a network implies
  given stated assumptions), not personalised or transactional; no buy/sell recommendations, no portfolio sizing
  for a user; show inputs and their sources; add a standing "educational, not investment advice" notice; never
  connect the server to trading APIs. Note that Claude's own safety rules already forbid executing trades and
  giving personalised investment advice. Have counsel review before any public or commercial release.
