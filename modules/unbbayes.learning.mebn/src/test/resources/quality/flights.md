# On later months, it predicts 4 of 5 columns better than their overall frequencies

By flights.time_hour, learned on the first 8 months (2013-01 to 2013-08: 3,769 rows on 243 days) and tested on the last 4 months (2013-09 to 2013-12: 1,906 rows on 121 days).

On random days, it predicts 5 of 5 columns better. Trust the later months: random days have similar days around them that the model has already seen, so they can look better than real use.

Not tested on later months: planes.year, planes.type, planes.manufacturer, planes.model, planes.engines, planes.seats, planes.engine, weather.temp, weather.dewp, weather.humid, weather.wind_dir, weather.wind_speed, weather.precip, weather.pressure, weather.visib. planes and weather have no date in this test. We assume these values were known from the start.

weather has dates too, in weather.time_hour, but a test can use only one column of dates. So the model may have learned from rows of weather that are later than the start of the test, and the scores can look better than in real use. Will you know the values of weather when you use the model? If not, leave its columns out. Order the rows by weather.time_hour only if it says when the things that you want to predict happened: `--date weather.time_hour`.

To test one value, the model may read the other rows of the same months.

Don't rely on this model to predict flights.late. For flights.late, the test doesn't show that it does better than the column's overall frequencies.

1,061 rows of your tables were left out: check/import-report.md says why.

The saved model was learned again on all the rows, with the same choices. The scores come from before that.

## Each column, given everything else that is known

Each column is predicted given everything else that is known about the row and the rows linked to it, on rows the model hadn't seen. The gain is the drop in log-loss against the column's overall frequencies: confident mistakes cost most, and more is better.

The largest gain comes first. 15 columns weren't tested, and are at the end.

| Column | Later months | Gain (99% range) | Tested on | Gain on random days |
|---|---|---|---|---|
| flights.carrier | Better | 1.12 (1.07 to 1.16) | 1,906 rows, 121 days | 1.15 |
| flights.distance | Better | 0.41 (0.38 to 0.45) | 1,906 rows, 121 days | 0.42 |
| flights.dest | Better | 0.40 (0.35 to 0.46) | 1,906 rows, 121 days | 0.42 |
| flights.hour | Better | 0.06 (0.03 to 0.09) | 1,906 rows, 121 days | 0.07 |
| flights.late | Not clear | 0.00 (-0.01 to 0.02) | 1,883 rows, 121 days | 0.03 |
| planes.year | Not tested | – | no rows | – |
| planes.type | Not tested | – | no rows | – |
| planes.manufacturer | Not tested | – | no rows | – |
| planes.model | Not tested | – | no rows | – |
| planes.engines | Not tested | – | no rows | – |
| planes.seats | Not tested | – | no rows | – |
| planes.engine | Not tested | – | no rows | – |
| weather.temp | Not tested | – | no rows | – |
| weather.dewp | Not tested | – | no rows | – |
| weather.humid | Not tested | – | no rows | – |
| weather.wind_dir | Not tested | – | no rows | – |
| weather.wind_speed | Not tested | – | no rows | – |
| weather.precip | Not tested | – | no rows | – |
| weather.pressure | Not tested | – | no rows | – |
| weather.visib | Not tested | – | no rows | – |

*Better* and *Worse* need at least 30 separate days and a range wholly on one side of zero. Below 10 days there is no range. The range resamples whole days, and is wider with more columns.

These rows were used for 1 test on this computer.

## Each column, from its parents only

What the arcs to a column say about it. The one-row method is a simpler one, which looks at one linked row at a time. It reads only parents too.

| Column | From its parents | Gain (99% range) | Over the one-row method |
|---|---|---|---|
| flights.carrier | Better | 1.03 (0.99 to 1.07) | 0.00 (0.00 to 0.00) |
| flights.distance | Better | 0.41 (0.38 to 0.45) | 0.00 (0.00 to 0.00) |
| flights.dest | Better | 0.23 (0.19 to 0.28) | 0.00 (0.00 to 0.00) |
| flights.hour | Better | 0.05 (0.02 to 0.08) | 0.00 (0.00 to 0.00) |
| flights.late | Not clear | 0.00 (-0.01 to 0.02) | -0.02 (-0.03 to -0.01) |
| planes.year | Not tested | – | – |
| planes.type | Not tested | – | – |
| planes.manufacturer | Not tested | – | – |
| planes.model | Not tested | – | – |
| planes.engines | Not tested | – | – |
| planes.seats | Not tested | – | – |
| planes.engine | Not tested | – | – |
| weather.temp | Not tested | – | – |
| weather.dewp | Not tested | – | – |
| weather.humid | Not tested | – | – |
| weather.wind_dir | Not tested | – | – |
| weather.wind_speed | Not tested | – | – |
| weather.precip | Not tested | – | – |
| weather.pressure | Not tested | – | – |
| weather.visib | Not tested | – | – |

## Would it help you pick?

For each value, the tested rows that the model ranks highest, a tenth of them, and how many of those have the value. A group of numbers has the limits of the saved model. Each round of the test cuts the numbers at slightly different points, which makes the ranking a little less sharp. When many rows are equally likely, they share the places.

| Column | Value | Ranked highest | Have the value | At random |
|---|---|---|---|---|
| flights.carrier | B6 | 190 | 181 | about 35.3 |
| flights.carrier | DL | 190 | 112 | about 30.9 |
| flights.carrier | EV | 190 | 190 | about 35.6 |
| flights.carrier | UA | 190 | 146 | about 42.0 |
| flights.carrier | US | 190 | 116 | about 13.4 |
| flights.carrier | other | 190 | 170 | about 32.9 |
| flights.distance | up to 711 | 190 | 172 | about 62.7 |
| flights.distance | 711 to 1,076 | 190 | 177 | about 63.1 |
| flights.distance | over 1,076 | 190 | 190 | about 64.2 |
| flights.dest | ATL | 190 | 48 | about 8.1 |
| flights.dest | BOS | 190 | 84 | about 9.7 |
| flights.dest | LAX | 190 | 55 | about 10.3 |
| flights.dest | MCO | 190 | 43 | about 8.5 |
| flights.dest | SFO | 190 | 47 | about 10.2 |
| flights.dest | other | 190 | 190 | about 143.3 |
| flights.hour | up to 10 | 190 | 115 | about 67.5 |
| flights.hour | 10 to 16 | 190 | 97 | about 67.2 |
| flights.hour | over 16 | 190 | 80 | about 55.3 |
| flights.late | no | 188 | 162 | about 146.5 |
| flights.late | yes | 188 | 56 | about 41.5 |

A number that is exactly a limit belongs to the lower group.

## The arcs of the saved model

25 arcs weren't tested, and are at the end.

| Arc | Does it help? | Own gain (99% range) | Found again in |
|---|---|---|---|
| planes.manufacturer → flights.carrier, over flights.tailnum | ✓ Helps | 0.49 (0.45 to 0.52) | 20 of 20 random halves of the days to learn from |
| planes.model → flights.carrier, over flights.tailnum | ✓ Helps | 0.31 (0.27 to 0.34) | 20 of 20 random halves of the days to learn from |
| flights.dest → flights.distance | ✓ Helps | 0.24 (0.21 to 0.26) | 20 of 20 random halves of the days to learn from |
| flights.carrier → flights.dest | ✓ Helps | 0.15 (0.12 to 0.18) | 20 of 20 random halves of the days to learn from |
| flights.carrier → flights.distance | ✓ Helps | 0.14 (0.12 to 0.17) | 7 of 20 random halves of the days to learn from |
| planes.seats → flights.dest, over flights.tailnum | ✓ Helps | 0.08 (0.06 to 0.11) | 16 of 20 random halves of planes |
| weather.humid → flights.hour, over flights.origin+time_hour | ✓ Helps | 0.05 (0.02 to 0.08) | 20 of 20 random halves of the days to learn from |
| flights.hour → flights.late | ? Not clear | 0.01 (-0.01 to 0.02) | 19 of 20 random halves of the days to learn from |
| planes.year → planes.type | **Not tested**, because planes.type wasn't | – | 15 of 20 random halves of planes |
| planes.type → planes.manufacturer | **Not tested**, because planes.manufacturer wasn't | – | 16 of 20 random halves of planes |
| planes.year → planes.manufacturer | **Not tested**, because planes.manufacturer wasn't | – | 20 of 20 random halves of planes |
| planes.manufacturer → planes.model | **Not tested**, because planes.model wasn't | – | 20 of 20 random halves of planes |
| planes.year → planes.model | **Not tested**, because planes.model wasn't | – | 16 of 20 random halves of planes |
| planes.type → planes.engines | **Not tested**, because planes.engines wasn't | – | 20 of 20 random halves of planes |
| planes.manufacturer → planes.seats | **Not tested**, because planes.seats wasn't | – | 20 of 20 random halves of planes |
| planes.model → planes.seats | **Not tested**, because planes.seats wasn't | – | 20 of 20 random halves of planes |
| planes.manufacturer → planes.engine | **Not tested**, because planes.engine wasn't | – | 19 of 20 random halves of planes |
| planes.model → planes.engine | **Not tested**, because planes.engine wasn't | – | 16 of 20 random halves of planes |
| weather.temp → weather.dewp | **Not tested**, because weather.dewp wasn't | – | 20 of 20 random halves of weather |
| weather.dewp → weather.humid | **Not tested**, because weather.humid wasn't | – | 20 of 20 random halves of weather |
| weather.temp → weather.humid | **Not tested**, because weather.humid wasn't | – | 20 of 20 random halves of weather |
| weather.humid → weather.wind_dir | **Not tested**, because weather.wind_dir wasn't | – | 20 of 20 random halves of weather |
| weather.temp → weather.wind_dir | **Not tested**, because weather.wind_dir wasn't | – | 17 of 20 random halves of weather |
| weather.humid → weather.wind_speed | **Not tested**, because weather.wind_speed wasn't | – | 0 of 20 random halves of weather |
| weather.wind_dir → weather.wind_speed | **Not tested**, because weather.wind_speed wasn't | – | 20 of 20 random halves of weather |
| weather.humid → weather.precip | **Not tested**, because weather.precip wasn't | – | 20 of 20 random halves of weather |
| weather.temp → weather.precip | **Not tested**, because weather.precip wasn't | – | 7 of 20 random halves of weather |
| weather.dewp → weather.pressure | **Not tested**, because weather.pressure wasn't | – | 4 of 20 random halves of weather |
| weather.humid → weather.pressure | **Not tested**, because weather.pressure wasn't | – | 20 of 20 random halves of weather |
| weather.humid → weather.visib | **Not tested**, because weather.visib wasn't | – | 20 of 20 random halves of weather |
| weather.precip → weather.visib | **Not tested**, because weather.visib wasn't | – | 20 of 20 random halves of weather |
| weather.temp → flights.hour, over flights.origin+time_hour | **Not tested**: only the saved model has it | – | 0 of 20 random halves of the days to learn from |
| weather.precip → flights.late, over flights.origin+time_hour | **Not tested**: only the saved model has it | – | 7 of 20 random halves of the days to learn from |

**✓ Helps** means that the arc helps beyond the column's other arcs: the column was learned again from those only, and both were scored on the same hidden rows. It needs at least 30 separate days and a range wholly above zero. **?** means that it isn't clear that the arc adds anything. Another column could sometimes take an arc's place.

**Found again:** the learner ran on 20 random halves of the days to learn from. When an arc goes through a table where many rows share one row, it also ran on halves of that table, and the lowest count is shown.

With the column order reversed, 16 of the 33 still join the same two columns.
