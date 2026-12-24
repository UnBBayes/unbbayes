# Combine what an expert knows with a small table of data

You know what causes what, but your numbers are guesses. You also have a table of past cases, but a short one. This page
puts the two together with the [MCP server](../user-guide/mcp.md): your arcs stay, and the data corrects the numbers.

It needs MCP 1.4.0 or later, with UnBBayes Learning, which its downloads include. It takes five minutes once the server is
[installed](mcp.md#1-install).

*Em português: [Junte o que um especialista sabe com poucos dados](../pt/tutorial-mcp-especialista-dados.md).*

## The network and the data

The example is made up: a small delivery company wants to know why parcels arrive late. Put both files into your networks
folder:

- [expert.net](../assets/mcp-tutorial/expert-data/expert.net): the network of someone who knows the company. Every
  variable is *no* or *yes*. The arcs are right, but the numbers are guesses.
- [deliveries.csv](../assets/mcp-tutorial/expert-data/deliveries.csv): 100 past deliveries, one per line.

```mermaid
flowchart LR
  Storm --> RouteDelayed
  DriverShort --> RouteDelayed
  RouteDelayed --> ParcelLate
  WrongAddress --> ParcelLate
  ParcelLate --> Complaint
```

## Ask the question

> Use UnBBayes. Open expert.net and learn its numbers from deliveries.csv. Count the numbers it has now as 10 deliveries.
> A parcel was late on a stormy day: how likely is it that its address was wrong?

The calls:

```text
[tool] open_network {"path": "expert.net"}
[tool] load_data {"path": "deliveries.csv", "name": "deliveries"}
[tool] fit_cpts {"data": "deliveries", "prior_weight": 10}
[tool] query {"targets": ["WrongAddress"], "evidence": {"ParcelLate": "yes", "Storm": "yes"}}
```

Because the example is made up, the right answer is known. The answer that uses both is the closest:

| Where the answer comes from | P(WrongAddress = yes) |
|---|---:|
| Right answer | 9.4% <!-- checked -->|
| The expert's network alone | 19.7% <!-- checked -->|
| A network learned from the deliveries alone | 27.0% <!-- checked -->|
| **Both: the expert's arcs, with numbers from both** | **14.1%** <!-- checked -->|

`prior_weight` says how many cases the numbers in the network are worth, in every row of every table. With 10, a row that
the data hardly shows, such as a storm on a day without enough drivers, stays close to the expert's guess. A row with many
cases follows the data.

## How much data is enough?

One small table can be lucky or unlucky. So we drew 20 tables of each size and asked eight questions each time. The table
shows how far the answers were from the right ones, on average, in percentage points. Lower is better.

| Deliveries | Expert alone | Data alone | Both |
|---:|---:|---:|---:|
| 50 | 7.5 | 14.2 | **6.9** <!-- checked -->|
| 100 | 7.5 | 7.7 | **5.6** <!-- checked -->|
| 300 | 7.5 | 4.9 | **4.2** <!-- checked -->|
| 1,000 | 7.5 | 2.9 | **2.7** <!-- checked -->|
| 5,000 | 7.5 | 1.2 | **1.2** <!-- checked -->|

- **With little data, use both.** With 50 deliveries, the data alone does worse than the expert.
- **With a lot of data, the guesses no longer matter.** From about 1,000 deliveries on, both ways are almost the same.
- **Data alone had help here:** `learn_network` was told the order of the causes. And with few deliveries it sometimes had no
  answer, because the table had no wrong address, or no complaint. The average leaves those questions out.

## When it goes wrong

`fit_cpts` corrects numbers, never arcs. Suppose the expert forgot that a missing driver delays the route. Even 5,000
deliveries don't repair that:

| The expert's arcs, with 5,000 deliveries | Average error |
|---|---:|
| All arcs are there | 1.2 <!-- checked -->|
| One arc is missing | 4.0 <!-- checked -->|

If you have a lot of data and doubt your arcs, let `learn_network` look for them, as in
[step 11 of the tutorial](mcp.md#11-learn-from-data), and compare. A high `prior_weight` on wrong numbers also makes the
answers worse; the same step shows how much.

These figures belong to this example. With other networks, the sizes at which data is enough will be different.

## Run it yourself

A script makes the same calls and prints every number on this page. It needs Python 3, Java 17 or later, a copy of the
[UnBBayes repository](https://github.com/UnBBayes/unbbayes), and an unzipped download of the server:

```sh
python3 mcp/eval/demo_expert_data.py --server ~/Applications/unbbayes-mcp
```

!!! success "Checked by a script"
    `demo_expert_data.py` runs in UnBBayes's automatic tests. It fails if a call or a number on this page, in English or in
    Portuguese, differs from what the tools return.
