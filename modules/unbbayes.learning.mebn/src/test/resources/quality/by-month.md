# On later months, it predicts 2 of 3 columns better than their overall frequencies

By Report.Day, learned on the first 4 months (2024-01 to 2024-04: 240 rows on 119 days) and tested on the last 2 months (2024-05 and 2024-06: 120 rows on 60 days).

On random days, it predicts 3 of 3 columns better. Trust the later months: random days have similar days around them that the model has already seen, so they can look better than real use.

Better on random days and worse on the later months: Report.ImageTypeReport. Find out what changed after 2024-04 before you use it.

Not tested on later months: Region.TerrainType, Region.Weather, Object.ObjectType, Object_TimeStep.Speed. Region and Object and Object_TimeStep have no date in this test. We assume these values were known from the start.

To test one value, the model may read the other rows of the same months.

Don't rely on this model to predict Report.ImageTypeReport.

On these months, the model did worse than the overall frequencies: Report.ImageTypeReport.

The saved model was learned again on all the rows, with the same choices. The scores come from before that.

## Each column, given everything else that is known

Each column is predicted given everything else that is known about the row and the rows linked to it, on rows the model hadn't seen. The gain is the drop in log-loss against the column's overall frequencies: confident mistakes cost most, and more is better.

The largest gain comes first. 4 columns weren't tested, and are at the end.

| Column | Later months | Gain (98.3% range) | Tested on | Gain on random days |
|---|---|---|---|---|
| Report.GISReport | Better | 0.57 (0.38 to 0.74) | 120 rows, 60 days | 0.60 |
| Report_TimeStep.MTI | Better | 0.17 (0.08 to 0.25) | 240 rows, 60 days | 0.17 |
| Report.ImageTypeReport | Worse | -0.59 (-0.80 to -0.36) | 120 rows, 60 days | 0.14 |
| Region.TerrainType | Not tested | – | no rows | – |
| Region.Weather | Not tested | – | no rows | – |
| Object.ObjectType | Not tested | – | no rows | – |
| Object_TimeStep.Speed | Not tested | – | no rows | – |

*Better* and *Worse* need at least 30 separate days and a range wholly on one side of zero. Below 10 days there is no range. The range resamples whole days, and is wider with more columns.

These rows were used for 1 test on this computer.

## Each column, from its parents only

What the arcs to a column say about it. The one-row method is a simpler one, which looks at one linked row at a time. It reads only parents too.

| Column | From its parents | Gain (98.3% range) | Over the one-row method |
|---|---|---|---|
| Report.GISReport | Better | 0.57 (0.38 to 0.74) | 0.00 (0.00 to 0.00) |
| Report_TimeStep.MTI | Better | 0.17 (0.08 to 0.25) | 0.00 (0.00 to 0.00) |
| Report.ImageTypeReport | Worse | -0.59 (-0.80 to -0.36) | 0.00 (0.00 to 0.00) |
| Region.TerrainType | Not tested | – | – |
| Region.Weather | Not tested | – | – |
| Object.ObjectType | Not tested | – | – |
| Object_TimeStep.Speed | Not tested | – | – |

## Would it help you pick?

For each value, the tested rows that the model ranks highest, a tenth of them, and how many of those have the value. A group of numbers has the limits of the saved model. Each round of the test cuts the numbers at slightly different points, which makes the ranking a little less sharp. When many rows are equally likely, they share the places.

| Column | Value | Ranked highest | Have the value | At random |
|---|---|---|---|---|
| Report.GISReport | OffRoad | 12 | 10 | about 4.2 |
| Report.GISReport | Road | 12 | 11 | about 5.2 |
| Report.GISReport | VeryRough | 12 | 10 | about 2.6 |
| Report_TimeStep.MTI | Fast | 24 | 5 | about 2.7 |
| Report_TimeStep.MTI | Medium | 24 | 14 | about 9.1 |
| Report_TimeStep.MTI | NoReport | 24 | 5 | about 3.7 |
| Report_TimeStep.MTI | Slow | 24 | 14 | about 8.5 |
| Report.ImageTypeReport | NonVehicle | 12 | 11 | about 1.9 |
| Report.ImageTypeReport | Tracked | 12 | 2 | about 4.6 |
| Report.ImageTypeReport | Wheeled | 12 | 2 | about 5.5 |

## The arcs of the saved model

3 arcs weren't tested, and are at the end.

| Arc | Does it help? | Own gain (98.3% range) | Found again in |
|---|---|---|---|
| Region.TerrainType → Report.GISReport, over Report.ReportedRegion | ✓ Helps | 0.57 (0.38 to 0.74) | 20 of 20 random halves of the days to learn from |
| Object.ObjectType → Report_TimeStep.MTI, over Report_TimeStep.Report and Report.ReportedObject | ✓ Helps | 0.17 (0.08 to 0.25) | 20 of 20 random halves of the days to learn from |
| Object.ObjectType → Report.ImageTypeReport, over Report.ReportedObject | ? Not clear | -0.59 (-0.80 to -0.36) | 20 of 20 random halves of the days to learn from |
| Region.TerrainType → Object.ObjectType, over Report.ReportedObject backwards and Report.ReportedRegion | **Not tested**, because Object.ObjectType wasn't | – | 20 of 20 random halves of Region |
| Object.ObjectType → Object_TimeStep.Speed, over Object_TimeStep.Object | **Not tested**, because Object_TimeStep.Speed wasn't | – | 20 of 20 random halves of Region |
| Region.TerrainType → Object_TimeStep.Speed, over Object_TimeStep.Object and Object.Location | **Not tested**, because Object_TimeStep.Speed wasn't | – | 13 of 20 random halves of Object |

**✓ Helps** means that the arc helps beyond the column's other arcs: the column was learned again from those only, and both were scored on the same hidden rows. It needs at least 30 separate days and a range wholly above zero. **?** means that it isn't clear that the arc adds anything. Another column could sometimes take an arc's place.

**Found again:** the learner ran on 20 random halves of the days to learn from. When an arc goes through a table where many rows share one row, it also ran on halves of that table, and the lowest count is shown.

With the column order reversed, 3 of the 6 still join the same two columns.
