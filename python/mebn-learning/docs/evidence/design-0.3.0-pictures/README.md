# The tables and numbers behind the MEBN Learning 0.3.0 pictures

Pictures `08` to `12`, `18` and `19` of [the design](../../../../../docs/design/mebn-learning-0.3.md) show real results. This folder has what is
needed to get them again, and to check the own-data command of 0.3.0 against them (row 3 of the design's plan, #2852). It is design evidence
and is never shipped.

| File | What it is |
|---|---|
| `vehicle-400/` | 60 regions, 400 objects, 400 reports, 2 time steps: the tables of `08`, `10` and `12` |
| `vehicle-60/` | 10 regions, 60 objects, 60 reports, 2 time steps: the tables of `09` and `11` |
| `Report-problems.csv` | `Report.csv` of `vehicle-400`, spoiled by hand for `04`: 12 empty regions, 3 reports that name an object that isn't there (`o999`) and 25 empty image reports. The other tables are the same |
| `make_tables.py` | Makes the tables of `18` (dates, with a made-up change) and `19` (shuffled) from `vehicle-400` |
| `picture_numbers.py` | Computes the gains, ranges, marks, top-10% counts and random halves |
| `factory.py` | Makes the made-up factory tables of `22` to `25` and `27` to `32`, and gives their gains, random halves and answers (`results/22-25.txt`) and the rows of a saved part (`results/31-32.txt`) |
| `ask-o195.json` | The question of `12`: object `o195`, and the rows near it |
| `results/` | What `picture_numbers.py` printed (`.txt`), and the regions, days and objects of every round and half (`.json`) |

## Get the numbers again

From `python/mebn-learning`, with `D=docs/evidence/design-0.3.0-pictures`:

```bash
uv run python $D/make_tables.py /tmp/tables
uv run python $D/picture_numbers.py $D/vehicle-400 region --splits /tmp/08-10.json          # 08 and 10
uv run python $D/picture_numbers.py $D/vehicle-60 region --splits /tmp/09-11.json           # 09 and 11
uv run python $D/picture_numbers.py /tmp/tables/dated-360 day 60 --splits /tmp/18.json      # 18
uv run python $D/picture_numbers.py /tmp/tables/shuffled-120 region --splits /tmp/19.json   # 19
```

Each takes about two seconds, and its output is the same as the file in `results/`. They were made with the learner at `e169fed9a`.

- **The splits** count from 0: the position of a row in `Region.csv` or `Object.csv`, or the day (reports 1 and 2 are day 0). NumPy's
  `default_rng` draws them, with seed 0 for the rounds and 7 for the halves. Use the files if another version draws differently.
- **The dates aren't in the tables.** Two reports are one day and 60 are one month, so a report's number gives its date.

**The factory pictures** (`22` to `25`, `27` to `32`) are made up, so the script draws the tables, with seed 7:

```bash
uv run python $D/factory.py tables /tmp/factory
uv run mebn-learning check-data /tmp/factory /tmp/factory-run                                # groups and links: 24
uv run mebn-learning learn /tmp/factory-run/data --out /tmp/factory-learned --aggregators VALUE,ANY   # supports, tables, cases: 22 and 23
uv run python $D/factory.py numbers /tmp/factory                                             # gains, halves, and the answers of 25 and 29
uv run python $D/factory.py tables /tmp/factory-large 4000
uv run python $D/factory.py parts /tmp/factory-large                                         # the rows of 31 and 32
```

The answers of `25` and `29` come from the learned tables in that script. They weren't asked with `ask`.

**The question in `12`** needs Java and the bridge jar (`mebn-learning setup-java`). Learn and export `vehicle-400`, then ask:

```bash
uv run mebn-learning import $D/vehicle-400 /tmp/imported
uv run mebn-learning learn /tmp/imported --out /tmp/learned
uv run mebn-learning export /tmp/learned/theory.json /tmp/learned.ubf
uv run mebn-learning query /tmp/learned.ubf $D/ask-o195.json --node Object.ObjectType --entity Objectx194 --out /tmp/answer.json \
  --observe Region.TerrainType,Region.Weather,Report.GISReport,Report.ImageTypeReport
```

| Evidence | NonVehicle | Tracked | Wheeled |
|---|---|---|---|
| The four values | 0.0087 | 0.9728 | 0.0185 |
| None (`--observe ""`) | 0.0978 | 0.4788 | 0.4234 |

## Where the tables come from

`mebn-learning e2e` drew them from `examples/mebn/VehicleIdentification/VehicleIdentification.ubf` with seed 7. Every object has a region drawn at
random, and one report. **The seed alone doesn't give these tables:** the links are an input of the draw, so another list of
links gives other tables. That is why the files are here.

## SHA-256

```text
d6f4c20fc2ff1d4ac683eb36d251917271175d616df58f0a425516e08d735eaa  vehicle-400/Object.csv
d88f418ba67871626b09dd6a5f8683be980733b758cfaca170e40723f7398d0d  vehicle-400/Object_TimeStep.csv
916f45088bcb2d9b1aefc4eb4ebebb9ba8a508a14349472679e4847349186e65  vehicle-400/Region.csv
2a13860f8f7d0b132688c463aee424b4a3f22272e168c58eaf177d1f861b6cbf  vehicle-400/Report.csv
1b0b5b3133a8369338a2fa94567eaeadbd4e6dea15f2e3d270fd6a0120a49a9a  vehicle-400/Report_TimeStep.csv
ed799b727bbf03efb97d66be2bc40ddb0b3a72587a05dfcf14784ebefdd4a3f6  vehicle-400/TimeStep.csv
d8a2d4fc60ce80a317f33338bd208d0385e551598072ad24ce4e28e05ef48f2e  vehicle-400/database.json
b5b7bcc564f76b0b98b0149246a22e1026ad8585a78e4f56f146dc41c95f4c37  vehicle-60/Object.csv
73293e22117033f61a8423195bb873508a2879a47463805492b4bdba37d6e15f  vehicle-60/Object_TimeStep.csv
bd7ec3ad9c14c21f09480a46fed08dbfe28e412ac93ae0e97616acab64bb1265  vehicle-60/Region.csv
d88f6c50f8dc111e8a55fd583a0864e8b06b902f19711d755f1516f871e68250  vehicle-60/Report.csv
43fa0b8e9ba410134bd8ecc19c76cdd3cda8b4c9ac6df157d287ab3524f32fb2  vehicle-60/Report_TimeStep.csv
ed799b727bbf03efb97d66be2bc40ddb0b3a72587a05dfcf14784ebefdd4a3f6  vehicle-60/TimeStep.csv
d8a2d4fc60ce80a317f33338bd208d0385e551598072ad24ce4e28e05ef48f2e  vehicle-60/database.json
8d149669a2e37560342e4075eb87ebc7a74045503c8e09e053b8361a7ace6972  Report-problems.csv
7f607e8868af06ed5c8cb37a4771e635a1fc4b0cd0729936d85843dc26e34655  ask-o195.json
3b9aa86a18cc305d2316434c136f7be958f6756bab7c672be8ede69b39c5ec2e  results/08-10.json
591d5d3eb8247c57b1ea6e109bc5dcc89648c60679964b028f8bf1958a9bd837  results/08-10.txt
544f9113d132077119b1f7342070fd14efc8e8606882dc1c2f2aee3191dd5813  results/09-11.json
ca96e3b71b74e818cf76a78fb6eb2555542834022080a02dd2c0804a551210a4  results/09-11.txt
0c7a3c93168253dffc9e041f1753c6b23c2d1bbd68cbe96ba5582f58e8336eb4  results/18.json
9e92dfa593e61011cdbbb671a5ca6fd0d216c4a64ccbd6df47aaa3d1a5f24068  results/18.txt
41c1d185ed519568b8eee5c7e094ce230b1f4f2d429dbe3394d4ef45c204cff7  results/19.json
bb9d0d6eec4b03ebfa9a197399491f9bd94278fbd5615934b04bc7fbaacde689  results/19.txt
```
