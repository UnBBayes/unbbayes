# First-use run

`first-use.sh` is item 9 of the release kit: each plug-in is installed the way a user does (its ZIP, and the ZIPs it
needs, unzipped into `plugins/` of a fresh core download), started from the launcher with an empty user folder, and
one tutorial scenario runs on it with `printAll` screenshots.

Since #1850 it also checks **known answers**, so a plug-in that installs and starts but gives a wrong answer fails the
run. What each scenario prints (`capture.sh` writes it to `SCENARIO_LOG`) is compared by `known_answers.py` with the
values pinned in `expected.txt`, with a stated tolerance, the same way for every plug-in:

| Row | Scenario | What is pinned |
|---|---|---|
| learning | `LearningTutorial` on Chest_Clinic | the 7 learned arcs; every node's probabilities before and after XRay = Abnormal |
| prowl2-protege | `Prowl2ProtegeTutorial` on VehicleIdentification | the SSBN's probabilities, e.g. P(ObjectType__Obj1 = Tracked) = 96.84 % |
| prm | `PrmTutorial` on BloodType_AUX.sql (the classic PRM plug-in) | George Washington's blood type, A 60.94 % and O 39.06 %, and given Mary is O (37.50 / 62.50) |
| prm-ru | `PrmRuTutorial` | XX's blood type (BloodType.db, one dependency on the mother's, the page's table): A, AB, O 10 %, B 70 % (#2384). Fails against PRM - RU 0.3.0, which still has the compiler bug #2384 fixes: check it with 0.3.1 or later |

Every pinned value is what the tutorial page prints, and the page's own test checks it against the API
(`LearningPageTest`, `Prowl2ProtegePageTest`). Change a value only when the page changes with it.

```sh
tools/first-use/first-use.sh <repo> <try-it folder> <scratch> <kit folder>
python3 -m unittest discover tools/checks -p test_known_answers.py   # the checker's own tests
```

Run it with `WINDOW_PLACEMENT_JAR` set to the window-placement agent (the script adds it to every Java it starts); heavy runs go through `heavyrun`.
