<!-- Written by the PM (2026-12-12) from the approved growth plan. Dates are initial estimates. -->

# Release sequence, December 2026 – May 2027

The plan follows three rules:

1. **What a first visitor sees.** A link from a post, a registry or a course must land on something that works right away: the editor with a model gallery, `pip install unbbayes`, or an MCP listing. The launch post waits until all three exist.
2. **Dependencies.** The gallery needs saved networks and share links (Web 1.2). The Python package needs the versioned REST API. The JOSS paper needs released software that reviewers can install.
3. **Effort against effect.** Small, cheap steps come first: listings, citation, community. Larger work comes later: causal queries, dynamic networks, collaborative editing.

## Timeline

One lane per project. The dates are initial estimates.

```mermaid
gantt
    title UnBBayes releases, Dec 2026 to May 2027 (initial estimates)
    dateFormat YYYY-MM-DD
    axisFormat %b %d
    section Web
    web-1.0.0 (rc1 live)            :w10, 2026-12-11, 2026-12-22
    web-1.1.0                       :w11, 2026-12-22, 2027-01-12
    web-1.2.0 saved networks, gallery, copy links, REST v1 :w12, 2027-01-05, 2027-02-07
    web-1.3.0 agents on the web     :w13, 2027-04-01, 2027-05-31
    section MCP
    mcp-1.0.0                       :m10, 2026-12-11, 2026-12-24
    registry listings and demo      :m10r, after m10, 14d
    mcp-1.1.0 evidence levels       :m11, 2026-12-28, 2027-01-25
    mcp-1.3.0 explanation and do_query :m13, 2027-04-15, 2027-05-31
    section Python
    python-0.1.0 REST client        :p01, 2027-01-12, 2027-02-07
    python-0.2.0 wheels, notebooks  :p02, 2027-01-26, 2027-02-14
    section Docs, community, infra
    community-2027.01               :c1, 2026-12-11, 2027-01-15
    docs-gallery-1                  :g1, 2027-01-05, 2027-01-31
    Launch post                     :milestone, launch, 2027-02-16, 0d
    docs-teach-1 teaching kit       :t1, 2027-02-01, 2027-03-01
    sourceforge-exit                :sf, 2027-02-09, 2027-03-06
    section Core and desktop
    core-4.4x-stable-cut            :k0, 2026-12-11, 2026-12-20
    core-desktop-next               :k1, 2026-12-20, 2027-03-15
    core-robust-edges               :k2, 2027-03-01, 2027-04-10
    core-java-21                    :k3, 2027-03-15, 2027-04-30
    core-new-queries (do)           :k4, 2027-04-01, 2027-05-15
    core-dbn-1                      :k5, 2027-05-01, 2027-05-31
    section Assistant and learning
    assistant-alpha2 + learning-1.14.14 (in desktop next) :a2, 2026-12-20, 2027-03-15
    assistant-beta1                 :a3, 2027-03-15, 2027-04-30
    learning-1.16.16                :l2, 2027-03-15, 2027-04-30
    section Plug-ins
    plugins-p1 (in desktop next)    :x1, 2026-12-20, 2027-03-15
    plugins-p12 PR-OWL modernisation :x12, 2027-04-01, 2027-05-31
    section Research
    N1 memorization note            :n1, 2026-12-12, 2026-12-24
    R1 study and preprint           :r1, 2027-01-05, 2027-04-30
    R1 to ECSQARU 2027              :milestone, ecs, 2027-05-10, 0d
    R2 JOSS submission              :r2, 2027-02-16, 2027-03-01
```

## What depends on what

Only the dependencies that set the order are shown.

```mermaid
flowchart LR
    m10["mcp-1.0.0"] --> reg["Registry listings"] --> demo["Agent demo"]
    m10 --> m11["mcp-1.1.0<br/>evidence levels"]
    w11["web-1.1.0"] --> w12["web-1.2.0<br/>saved networks, gallery,<br/>copy links, read cache"]
    adr["REST v1 ADR"] --> w12
    adr --> p01["python-0.1.0"] --> p02["python-0.2.0<br/>wheels, notebooks"]
    w12 --> gal["docs-gallery-1"]
    c1["community-2027.01<br/>analytics, citation"] --> launch(("Launch post"))
    gal --> launch
    reg --> launch
    p02 --> launch
    launch --> joss["R2 JOSS paper"]
    w12 --> teach["docs-teach-1"] --> r5["R5 teaching study"]
    m11 --> r1["R1 study"] --> ecs(("ECSQARU 2027"))
    k1["core-desktop-next"] --> k3["core-java-21"]
    k1 --> k4["core-new-queries<br/>do()"] --> w13["web-1.3.0"]
    k4 --> causal["core-causal-1"] --> r4["R4 interval answers"]
    x7["plugins-p7<br/>headless MEBN"] --> x12["plugins-p12<br/>PR-OWL modernisation"] --> k3
    gal --> r3["R3 reuse fidelity"]
    uai["core-io-uai"] --> r3
    p01 --> r3
```

## Next two weeks

- **Ship:** web-1.0.0, mcp-1.0.0 and the core stable cut.
- **Start community-2027.01:** site analytics, `CITATION.cff`, CONTRIBUTING and code of conduct, and the LGPL line.
- **Then:** list the MCP server in the registries and record the agent demo.
- **Design:** the REST v1 contract, which heads the longest chain to the launch.
- **Content:** curate the gallery list of 20 models, with licences checked.
- **Research:** the memorization note (N1) and the R1 pre-registration.
