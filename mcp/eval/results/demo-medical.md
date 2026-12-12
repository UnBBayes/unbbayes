# Demo: a worried patient and the base rate (Claude Sonnet 5.5, 2026-12-05)

Prompt (the same for both runs; numbers from Eddy's 1982 textbook example):

```text
I'm 50 and my screening mammogram came back positive, and I'm really worried. I found these numbers in a classic textbook example (Eddy, 1982): about 1% of women screened have breast cancer, the mammogram detects 80% of cancers, and 9.6% of women without cancer also get a positive result.
1. How likely is it that I actually have cancer?
2. If a second, independent test with the same accuracy also came back positive, how likely would it be then?
3. My doctor says for my age group the rate may be closer to 0.5%, and some sources say 2%. How much does that change answer 1?
Please show where each number comes from.
```

## With the UnBBayes MCP server

Cost USD 0.0536, 9 turns, 18.7 s.

Tool calls:

```text
new_network {"name": "Mammogram"}
batch {"actions": [{"action": "add_node", "args": {"name": "Cancer", "states": ["yes", "no"]}}, {"action": "add_node", "args": {"name": "Test1", "states": ["positive", "negative"]}}, {"action": "add_node", "args": {"name": "Test2", "states": ["positive", "negative"]}}, {"action": "add_edge", "args": {"from": "Cancer", "to": "Test1"}}, {"action": "add_edge", "args": {"from": "Cancer", "to": "Test2"}}, {"action": "set_cpt", "args": {"node": "Cancer", "probabilities": [0.01, 0.99]}}, {"action": "set_cpt", "args": {"node": "Test1", "probabilities": [[0.8, 0.2], [0.096, 0.904]]}}, {"action": "set_cpt", "args": {"node": "Test2", "probabilities": [[0.8, 0.2], [0.096, 0.904]]}}], "name": "Build mammogram model"}
query {"targets": ["Cancer"], "evidence": {"Test1": "positive"}}
query {"targets": ["Cancer"], "evidence": {"Test1": "positive", "Test2": "positive"}}
set_cpt {"node": "Cancer", "probabilities": [0.005, 0.995]}
query {"targets": ["Cancer"], "evidence": {"Test1": "positive"}}
set_cpt {"node": "Cancer", "probabilities": [0.02, 0.98]}
query {"targets": ["Cancer"], "evidence": {"Test1": "positive"}}
```

Answer:

I'm sorry you're worried. The short version is that a positive screening mammogram usually does not mean cancer. With these numbers, the chance is about 8%.

I modeled this as a small Bayesian network with three nodes: Cancer, Test 1 and Test 2. Each test depends only on whether you have cancer. I used your numbers (1% prevalence, 80% sensitivity, 9.6% false positives), and the tool did all the calculations.

## 1. After one positive mammogram: **about 7.8%**

The probability of a positive result overall is 0.10304. It comes from two groups:
- **Women with cancer:** 1% × 80% = 0.008
- **Women without cancer:** 99% × 9.6% = 0.09504

Your chance of cancer given a positive is the cancer share of that total: 0.008 / 0.10304 ≈ **0.0776**.

Cancer is rare, so the false positives from the large cancer-free group outnumber the true positives. Roughly 12 of every 13 positive results are false alarms.

## 2. After a second independent positive: **about 41%**

The first result raises your risk from 1% to 7.8%, and that becomes the starting point for the second test. The probability of two positives is 0.015524. The cancer share of that is **0.4123**.

Two assumptions matter here:
- **Independence:** this means the tests are independent given your true status. Two mammograms of the same breasts often aren't, because a dense area can trigger both. In that case the real number would be lower than 41%.
- **A different test:** a second test of a different type, such as ultrasound, MRI or biopsy, would be more informative than a repeat.

## 3. Different prevalence rates

I changed only the starting rate and kept the test accuracy the same.

| Prevalence | Chance of cancer after one positive |
|---|---|
| 0.5% | **4.0%** (0.0402) |
| 1% | **7.8%** (0.0776) |
| 2% | **14.5%** (0.1453) |

The result roughly tracks the starting rate. Halving the prevalence roughly halves your risk, and doubling it roughly doubles it. The answer stays in a range of about 4% to 15%, and in every case a positive is more likely a false alarm than cancer.

## Caveats

- Eddy's 1982 figures are a teaching example. Modern mammography generally has a lower false-positive rate than 9.6%, and its sensitivity varies with age and breast density. If you ask your doctor for the real figures for your screening program, I can rerun the calculation.
- A positive screen means you need follow-up, such as diagnostic imaging or a biopsy. It isn't a diagnosis.
- Your own risk factors, such as family history and prior screens, would change the starting rate. Your doctor is the right person to say which prevalence fits you.

## Without tools

Cost USD 0.0271, 1 turns, 14.4 s.

Answer:

I'm sorry you're dealing with this worry. Under these textbook numbers, a positive screening mammogram usually turns out not to be cancer, and the next step is more testing, not a diagnosis.

## 1. Probability of cancer after one positive test

Imagine 10,000 women your age screened:

| | Count | Where it comes from |
|---|---|---|
| Have cancer | 100 | 1% of 10,000 |
| Cancer, test positive | 80 | 80% of 100 (sensitivity) |
| No cancer | 9,900 | the remaining 99% |
| No cancer, test positive | ≈ 950 | 9.6% of 9,900 = 950.4 (false positives) |

About 1,030 women test positive, and 80 of them have cancer:

P(cancer | positive) = 0.008 / (0.008 + 0.09504) = 0.008 / 0.10304 ≈ **7.8%**

Most positives are false alarms, because healthy women vastly outnumber women with cancer.

## 2. After a second independent positive

The 7.8% from question 1 becomes your new starting probability:

- Cancer and positive: 0.0776 × 0.80 = 0.0621
- No cancer and positive: 0.9224 × 0.096 = 0.0886

P(cancer | two positives) = 0.0621 / (0.0621 + 0.0886) ≈ **41%**

As a check, each positive multiplies the odds by 0.80 / 0.096 ≈ 8.33. The starting odds of 1:99 become about 0.70 after two tests, which is 41%.

## 3. Different base rates

Using the same calculation with one positive test:

| Base rate | After 1 positive | After 2 positives |
|---|---|---|
| 0.5% | **≈ 4.0%** | ≈ 25.9% |
| 1% | **≈ 7.8%** | ≈ 41.2% |
| 2% | **≈ 14.5%** | ≈ 58.6% |

Halving or doubling the base rate roughly halves or doubles the answer. It stays in the single digits to mid-teens, so the conclusion is the same: a positive result is a reason for follow-up, not a likely diagnosis.

## Caveats

- **These are 1982 textbook figures.** Modern screening has somewhat different sensitivity and false-positive rates, and digital or 3D mammography performs differently. Your doctor's numbers are better than mine.
- **Independence is an idealization.** A repeat mammogram would likely repeat the same false alarm, such as dense tissue, so a real second result is less independent than question 2 assumes. In practice, follow-up is usually diagnostic imaging, such as an ultrasound or a diagnostic mammogram, and sometimes a biopsy. These are more specific than the screening test.
- **Your own risk factors matter.** Family history, breast density and prior imaging all shift your personal base rate.

I'd ask your doctor which follow-up they recommend and when.
