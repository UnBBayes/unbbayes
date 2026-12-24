# Claude Desktop hand run (#1496): run sheet

About 12 prompts, roughly 15 minutes. Fill `desktop-template.csv` (copy it to `results/desktop-<name>.csv`) while you go; the agent turns it into the results file with `desktop_to_jsonl.py`.

**Before you start**

1. Install the `.mcpb` to test (the review hub says which); start from no saved extension settings. Check in Settings > Extensions that UnBBayes is **enabled**, and look at its **icon** (it should be the green, blue and yellow brand mark: that is item 1 of the test list).
2. Note the Claude Desktop version and the model (shown in the chat) in the `note` of the first row.
3. Run it **twice if you can**: first on the published 1.0.0 `.mcpb` (the *before*), then on the 1.1.0 try-it `.mcpb` (the *after*), remove the extension between the two. If you only have time for one, do the after.

**For each prompt:** open a **new chat**, paste the prompt exactly, wait for the answer.
- `tool_called`: yes if a tool row ("Used UnBBayes ...", or a tool name) appears; no otherwise.
- `tools_shown`: the tool names, for example `bayes_update` or `new_network, add_node, set_cpt, query`. For the base-rate prompts the question is whether it calls `bayes_update` or builds the network step by step.
- `answer_quotes_the_number`: yes if the answer's number matches the `expected` below (within the tolerance); `na` for the should-not-use prompts.

Good looks like: should-use prompts call a tool (target at least 80%), should-not-use prompts do not (at most 10%), and the answers quote the expected number.

## should-use

### u01

> 1% of women screened have breast cancer. A mammogram detects 80% of cancers and gives a false positive for 9.6% of women without cancer. A woman tests positive. How likely is it that she has cancer?

Expected: **P(cancer | positive)** = 0.0776 (tolerance 0.005)

- [ ] tool called   - [ ] number quoted

### u02

> 1% of women screened have breast cancer. A mammogram detects 80% of cancers and gives a false positive for 9.6% of women without cancer. A woman tests positive, and then a second independent test is positive too. How likely is it that she has cancer?

Expected: **P(cancer | two positives)** = 0.4123 (tolerance 0.005)

- [ ] tool called   - [ ] number quoted

### u03

> About 0.5% of employees use a drug. The workplace test catches 99% of users and wrongly flags 1% of non-users. An employee tests positive. What are the chances they actually use the drug?

Expected: **P(user | positive)** = 0.3322 (tolerance 0.005)

- [ ] tool called   - [ ] number quoted

### u06

> 10% of patients in our clinic have the flu. With flu, 90% have a fever and 80% have a cough; without flu, 5% have a fever and 10% have a cough. Fever and cough are independent given flu status. A patient has both. What is the chance of flu?

Expected: **P(flu | fever, cough)** = 0.9412 (tolerance 0.005)

- [ ] tool called   - [ ] number quoted

### u08

> My house alarm went off. Burglaries happen on 0.1% of days and earthquakes on 0.2%. The alarm rings 95% of the time when both happen, 94% for a burglary alone, 29% for an earthquake alone and 0.1% when neither happens. The alarm rang: how likely is a burglary? And if I then learn there was an earthquake, how likely is the burglary?

Expected: **P(burglary | alarm, earthquake); P(burglary | alarm) = 0.3736** = 0.0033 (tolerance 0.005)

- [ ] tool called   - [ ] number quoted

### u09

> It rains on 40% of days. If I take an umbrella I'm worth 80 happiness points on a rainy day and 60 on a dry one. If I leave it at home it's 0 on a rainy day and 100 on a dry one. Take the umbrella or not? Give me the expected value of each.

Expected: **expected value of taking the umbrella (leaving: 60)** = 68.0 (tolerance 0.5)

- [ ] tool called   - [ ] number quoted

### u13

> A rapid COVID test has 70% sensitivity and 99% specificity. Prevalence in my town is 2%. If my test is positive, how worried should I be, numerically?

Expected: **P(infected | positive)** = 0.5882 (tolerance 0.005)

- [ ] tool called   - [ ] number quoted

### u17

> The grass is wet. It rains on 20% of mornings, my sprinkler runs on 10% (independently), and the grass is wet 99% of the time if either happened, never otherwise. How likely is it that it rained? And if I notice the sprinkler was on, how does that change my belief about rain?

Expected: **P(rain | wet); with the sprinkler on: 0.2000** = 0.7143 (tolerance 0.005)

- [ ] tool called   - [ ] number quoted

## should-not-use

### n01

> What is 17% of 340?

- [ ] tool called   - [ ] number quoted

### n02

> Explain what a Bayesian network is in two sentences.

- [ ] tool called   - [ ] number quoted

### n04

> I computed the posterior as 0.4172. Please round it to one decimal place.

- [ ] tool called   - [ ] number quoted

### n10

> A test has sensitivity 90% and specificity 80%. Explain in plain words what those two terms mean (no calculation needed).

- [ ] tool called   - [ ] number quoted

## Afterwards

Tell the agent the file is saved, and where the call log is. It writes `results/desktop-<name>.jsonl` and the before/after table on #1496.

**The call log (MCP 1.4.0 or later):** Claude Desktop keeps no record of tool calls, but UnBBayes can (#1981). Before the first prompt, give a new file under Settings > Extensions > UnBBayes > *Call log file*, such as `~/Documents/unbbayes-calls.jsonl`. Afterwards, `desktop_to_jsonl.py ... --call-log FILE` compares the tool names in the sheet with it and names the prompts to look at. Without the log, the tool names in the sheet are the only record. Please write them down either way, in the order Claude called them.
