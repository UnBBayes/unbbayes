# Plain guessing beside H5's published losses (exploratory, made after the results)

**Exploratory, made after the results.** H5 is inconclusive, and nothing here changes that. No claim rests on these numbers.

Held-out log-loss per attribute value, in nats; lower is better. *Plain guessing* gives every value its column's own
frequencies in the training rows. The losses of the arms are copied from the published report; no arm ran again. A
difference is the arm minus plain guessing: below zero, the arm predicts better than guessing. The differences have no
intervals, because the published report has no loss per cluster.

## The registered rules (exploratory, made after the results)

| exploratory, made after the results | held-out values | plain guessing | A0 − guessing | ONE − guessing | FLAT − guessing | A0-CELL1 − guessing |
|---|---:|---:|---:|---:|---:|---:|
| rel-f1 | 65820 | 1.3325 | -0.5478 | -0.5666 | +0.1037 | -0.5434 |
| rel-stack | 136962 | 0.6983 | -0.0799 | -0.0796 | +0.1874 | -0.0799 |
| rel-salt | 3345762 | 1.0450 | -0.6938 | -0.6938 | +0.6140 | -0.6942 |

### rel-f1, column by column (exploratory, made after the results)

| exploratory, made after the results | held-out values | plain guessing | A0 − guessing | ONE − guessing | FLAT − guessing | A0-CELL1 − guessing |
|---|---:|---:|---:|---:|---:|---:|
| races.year | 221 | 1.1344 | +0.1850 | -0.4101 | -0.6409 | -0.2556 |
| races.round | 221 | 1.1237 | -0.1610 | -0.2597 | +0.1722 | -0.0519 |
| constructor_results.points | 2165 | 1.0703 | -0.1023 | -0.1023 | -0.1023 | -0.1015 |
| constructor_standings.points | 2166 | 1.1010 | -0.3301 | -0.2054 | -0.3855 | -0.3301 |
| constructor_standings.position | 2166 | 1.0905 | -0.3503 | -0.3503 | -0.1645 | -0.3512 |
| constructor_standings.wins | 2166 | 0.5338 | -0.1048 | -0.1048 | +0.0449 | -0.1044 |
| qualifying.position | 4305 | 1.0938 | -0.0858 | -0.1115 | +0.5116 | -0.0869 |
| results.grid | 4321 | 1.0965 | -0.1512 | -0.1331 | +0.8278 | -0.1518 |
| results.position | 4321 | 1.5787 | -0.4097 | -0.4097 | +0.0044 | -0.3055 |
| results.positionOrder | 4321 | 1.0816 | -0.8511 | -0.8474 | -0.8347 | -0.8507 |
| results.points | 4321 | 0.8085 | -0.5038 | -0.5599 | -0.4690 | -0.5072 |
| results.laps | 4321 | 1.0966 | -0.3105 | -0.3105 | +0.7194 | -0.3105 |
| results.milliseconds | 4321 | 1.4320 | -0.4826 | -0.4825 | +0.6849 | -0.4839 |
| results.fastestLap | 4321 | 2.8208 | -1.2893 | -1.4403 | +1.4298 | -1.2896 |
| results.rank | 4321 | 2.9206 | -1.8836 | -1.8814 | -0.7652 | -1.9024 |
| results.statusId | 4321 | 1.5854 | -1.1338 | -1.1337 | -0.9320 | -1.1270 |
| standings.points | 4507 | 1.1485 | -0.2295 | -0.3604 | +0.0165 | -0.2295 |
| standings.position | 4507 | 1.0668 | -0.4123 | -0.4122 | -0.3013 | -0.4132 |
| standings.wins | 4507 | 0.4399 | -0.1256 | -0.0939 | +0.9872 | -0.1252 |

### rel-stack, column by column (exploratory, made after the results)

| exploratory, made after the results | held-out values | plain guessing | A0 − guessing | ONE − guessing | FLAT − guessing | A0-CELL1 − guessing |
|---|---:|---:|---:|---:|---:|---:|
| badges.Class (no learned parent) | 45654 | 0.2074 | 0.0000 | 0.0000 | 0.0000 | 0.0000 |
| badges.Name | 45654 | 1.8828 | -0.2357 | -0.2354 | +0.5424 | -0.2357 |
| badges.TagBased | 45654 | 0.0045 | -0.0039 | -0.0034 | +0.0199 | -0.0038 |

### rel-salt, column by column (exploratory, made after the results)

| exploratory, made after the results | held-out values | plain guessing | A0 − guessing | ONE − guessing | FLAT − guessing | A0-CELL1 − guessing |
|---|---:|---:|---:|---:|---:|---:|
| salesdocument.SALESOFFICE (no learned parent) | 100182 | 0.0116 | 0.0000 | 0.0000 | 0.0000 | 0.0000 |
| salesdocument.SALESGROUP | 100182 | 0.4775 | -0.0001 | -0.0001 | -0.0001 | -0.0001 |
| salesdocument.CUSTOMERPAYMENTTERMS | 100182 | 1.5625 | -0.0591 | -0.0591 | -0.0591 | -0.0590 |
| salesdocument.SHIPPINGCONDITION | 100182 | 1.7034 | -0.1336 | -0.1335 | -0.1336 | -0.1339 |
| salesdocument.SALESDOCUMENTTYPE | 100182 | 0.9672 | -0.6694 | -0.6693 | -0.6694 | -0.6709 |
| salesdocument.SALESORGANIZATION | 100182 | 1.4546 | -0.1718 | -0.1717 | -0.1718 | -0.1722 |
| salesdocument.DISTRIBUTIONCHANNEL | 100182 | 0.0924 | -0.0370 | -0.0370 | -0.0370 | -0.0369 |
| salesdocument.ORGANIZATIONDIVISION (no learned parent) | 100182 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.0000 |
| salesdocument.BILLINGCOMPANYCODE | 100182 | 1.4546 | -1.4541 | -1.4541 | -1.4541 | -1.4542 |
| salesdocument.TRANSACTIONCURRENCY | 100182 | 0.9389 | -0.2902 | -0.2900 | -0.2902 | -0.2932 |
| salesdocument.HEADERINCOTERMSCLASSIFICATION | 100182 | 1.3256 | -0.4290 | -0.4290 | -0.4290 | -0.4304 |
| salesdocumentitem.PLANT | 448752 | 1.1343 | -1.0958 | -1.0956 | -1.0958 | -1.0976 |
| salesdocumentitem.SHIPPINGPOINT | 448752 | 1.2404 | -1.2315 | -1.2315 | -0.7260 | -1.2315 |
| salesdocumentitem.SALESDOCUMENTITEMCATEGORY | 448752 | 1.2367 | -0.6686 | -0.6686 | +8.1153 | -0.6687 |
| salesdocumentitem.PRODUCT | 448752 | 0.6206 | -0.1291 | -0.1291 | +0.2304 | -0.1290 |
| salesdocumentitem.ITEMINCOTERMSCLASSIFICATION | 448752 | 1.3291 | -1.3234 | -1.3234 | -1.2216 | -1.3234 |

## The second rule set (exploratory, made after the results)

| exploratory, made after the results | held-out values | plain guessing | A0 − guessing | ONE − guessing |
|---|---:|---:|---:|---:|
| rel-f1 | 65820 | 1.0361 | -0.4863 | -0.4732 |
| rel-stack | 136962 | 0.4713 | -0.0481 | -0.0562 |
| rel-salt | 3345762 | 0.8816 | -0.5391 | -0.5391 |

### rel-f1, column by column (exploratory, made after the results)

| exploratory, made after the results | held-out values | plain guessing | A0 − guessing | ONE − guessing |
|---|---:|---:|---:|---:|
| races.year | 221 | 0.7208 | -0.4650 | -0.3181 |
| races.round | 221 | 0.6954 | -0.0487 | -0.0487 |
| constructor_results.points | 2165 | 0.7716 | -0.0043 | -0.0043 |
| constructor_standings.points | 2166 | 0.7221 | -0.2493 | -0.1356 |
| constructor_standings.position | 2166 | 0.6768 | -0.2594 | -0.2594 |
| constructor_standings.wins | 2166 | 0.5338 | +0.0029 | -0.0611 |
| qualifying.position | 4305 | 0.6818 | -0.0312 | -0.0606 |
| results.grid | 4321 | 0.6901 | -0.1363 | -0.0693 |
| results.position | 4321 | 1.2482 | -0.1594 | -0.2267 |
| results.positionOrder | 4321 | 0.6789 | -0.3388 | -0.3079 |
| results.points | 4321 | 0.8085 | -0.4649 | -0.4571 |
| results.laps | 4321 | 0.7033 | -0.3208 | -0.3208 |
| results.milliseconds | 4321 | 1.2256 | -0.4304 | -0.4234 |
| results.fastestLap | 4321 | 2.4343 | -1.5057 | -1.4619 |
| results.rank | 4321 | 2.5097 | -1.7774 | -1.7746 |
| results.statusId | 4321 | 1.4422 | -1.0839 | -1.0838 |
| standings.points | 4507 | 0.7226 | -0.3269 | -0.2607 |
| standings.position | 4507 | 0.6919 | -0.4292 | -0.4292 |
| standings.wins | 4507 | 0.4399 | -0.0853 | -0.0509 |

### rel-stack, column by column (exploratory, made after the results)

| exploratory, made after the results | held-out values | plain guessing | A0 − guessing | ONE − guessing |
|---|---:|---:|---:|---:|
| badges.Class (no learned parent) | 45654 | 0.2074 | 0.0000 | 0.0000 |
| badges.Name | 45654 | 1.2019 | -0.1406 | -0.1665 |
| badges.TagBased | 45654 | 0.0045 | -0.0038 | -0.0022 |

### rel-salt, column by column (exploratory, made after the results)

| exploratory, made after the results | held-out values | plain guessing | A0 − guessing | ONE − guessing |
|---|---:|---:|---:|---:|
| salesdocument.SALESOFFICE (no learned parent) | 100182 | 0.0110 | 0.0000 | 0.0000 |
| salesdocument.SALESGROUP | 100182 | 0.3320 | -0.0001 | -0.0001 |
| salesdocument.CUSTOMERPAYMENTTERMS | 100182 | 1.2617 | -0.0287 | -0.0287 |
| salesdocument.SHIPPINGCONDITION | 100182 | 1.3007 | -0.0690 | -0.0690 |
| salesdocument.SALESDOCUMENTTYPE | 100182 | 0.9174 | -0.4685 | -0.4684 |
| salesdocument.SALESORGANIZATION | 100182 | 1.1418 | -0.0795 | -0.0795 |
| salesdocument.DISTRIBUTIONCHANNEL | 100182 | 0.0924 | -0.0340 | -0.0340 |
| salesdocument.ORGANIZATIONDIVISION (no learned parent) | 100182 | 0.0000 | 0.0000 | 0.0000 |
| salesdocument.BILLINGCOMPANYCODE | 100182 | 1.1418 | -1.1414 | -1.1413 |
| salesdocument.TRANSACTIONCURRENCY | 100182 | 0.8115 | -0.1670 | -0.1670 |
| salesdocument.HEADERINCOTERMSCLASSIFICATION | 100182 | 1.1705 | -0.1794 | -0.1794 |
| salesdocumentitem.PLANT | 448752 | 0.9490 | -0.8449 | -0.8448 |
| salesdocumentitem.SHIPPINGPOINT | 448752 | 1.0617 | -0.9583 | -0.9583 |
| salesdocumentitem.SALESDOCUMENTITEMCATEGORY | 448752 | 1.1860 | -0.6110 | -0.6110 |
| salesdocumentitem.PRODUCT | 448752 | 0.4583 | -0.0906 | -0.0906 |
| salesdocumentitem.ITEMINCOTERMSCLASSIFICATION | 448752 | 1.0916 | -1.0306 | -1.0306 |
