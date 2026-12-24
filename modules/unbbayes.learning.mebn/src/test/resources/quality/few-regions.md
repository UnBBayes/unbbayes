# There isn't enough data to say how well it predicts

Too few separate groups for a firm answer. A group is a row of Region with every row that points to it. You have 10, and it takes 30.

Your tables have no dates, so the hidden rows were picked at random.

The tested rows lead to only 2 rows of TimeStep, too few to test on others. So the test is on new rows of Region within the same 2 rows of TimeStep. This says nothing about other rows of TimeStep.

Rows in different groups can still point to the same row of another table, so the ranges can be somewhat too narrow.

The saved model was learned again on all the rows, with the same choices. The scores come from before that.

## Each column, given everything else that is known

Each column is predicted given everything else that is known about the row and the rows linked to it, on rows the model hadn't seen. The gain is the drop in log-loss against the column's overall frequencies: confident mistakes cost most, and more is better.

| Column | Prediction | Gain (99.3% range) | Tested on |
|---|---|---|---|
| Region.TerrainType | Not clear | 1.26 (1.13 to 1.35) | 10 rows, 10 groups by Region |
| Report.GISReport | Not clear | 0.48 (0.04 to 0.84) | 60 rows, 10 groups by Region (Report.ReportedObject → Object.Location) |
| Object_TimeStep.Speed | Not clear | 0.19 (-0.11 to 0.50) | 120 rows, 10 groups by Region |
| Object.ObjectType | Not clear | 0.12 (-0.49 to 0.59) | 60 rows, 10 groups by Region |
| Report_TimeStep.MTI | Not clear | 0.02 (-0.27 to 0.30) | 120 rows, 10 groups by Region (Report_TimeStep.Report → Report.ReportedObject → Object.Location) |
| Region.Weather | No better | none | 10 rows, 10 groups by Region |
| Report.ImageTypeReport | Not clear | -0.28 (-0.70 to 0.27) | 60 rows, 10 groups by Region (Report.ReportedObject → Object.Location) |

*Better* and *Worse* need at least 30 separate groups and a range wholly on one side of zero. Below 10 groups there is no range. The range resamples whole groups, and is wider with more columns.

These rows were used for 1 test on this computer.

## Each column, from its parents only

What the arcs to a column say about it. The one-row method is a simpler one, which looks at one linked row at a time. It reads only parents too.

| Column | From its parents | Gain (99.3% range) | Over the one-row method |
|---|---|---|---|
| Region.TerrainType | No better | none | none |
| Report.GISReport | Not clear | 0.56 (0.22 to 0.87) | 0.02 (0.00 to 0.04) |
| Object_TimeStep.Speed | Not clear | 0.19 (-0.11 to 0.50) | -0.07 (-0.27 to 0.03) |
| Object.ObjectType | Not clear | 0.46 (0.03 to 0.75) | 0.02 (-0.03 to 0.07) |
| Report_TimeStep.MTI | Not clear | 0.02 (-0.27 to 0.30) | 0.00 (0.00 to 0.02) |
| Region.Weather | No better | none | none |
| Report.ImageTypeReport | Not clear | -0.18 (-0.65 to 0.30) | -0.15 (-0.61 to 0.04) |

## Would it help you pick?

For each value, the tested rows that the model ranks highest, a tenth of them, and how many of those have the value. A group of numbers has the limits of the saved model. Each round of the test cuts the numbers at slightly different points, which makes the ranking a little less sharp. When many rows are equally likely, they share the places.

| Column | Value | Ranked highest | Have the value | At random |
|---|---|---|---|---|
| Region.TerrainType | OffRoad | 1 | 1 | about 0.3 |
| Region.TerrainType | Road | 1 | 1 | about 0.4 |
| Region.TerrainType | VeryRough | 1 | 1 | about 0.3 |
| Report.GISReport | OffRoad | 6 | 5 | about 1.6 |
| Report.GISReport | Road | 6 | 4 | about 2.1 |
| Report.GISReport | VeryRough | 6 | 5 | about 2.3 |
| Object_TimeStep.Speed | Fast | 12 | 0 | about 0.4 |
| Object_TimeStep.Speed | Medium | 12 | 9 | about 4.2 |
| Object_TimeStep.Speed | Slow | 12 | 8 | about 6.2 |
| Object_TimeStep.Speed | Stationary | 12 | 1 | about 1.0 |
| Object_TimeStep.Speed | VeryFast | 12 | 0 | about 0.2 |
| Object.ObjectType | NonVehicle | 6 | 1 | about 0.5 |
| Object.ObjectType | Tracked | 6 | 6 | about 3.3 |
| Object.ObjectType | Wheeled | 6 | 6 | about 2.2 |
| Report_TimeStep.MTI | Fast | 12 | 0 | about 0.7 |
| Report_TimeStep.MTI | Medium | 12 | 6 | about 4.5 |
| Report_TimeStep.MTI | NoReport | 12 | 1 | about 1.8 |
| Report_TimeStep.MTI | Slow | 12 | 6 | about 5.0 |
| Report.ImageTypeReport | NonVehicle | 6 | 2 | about 1.0 |
| Report.ImageTypeReport | Tracked | 6 | 5 | about 3.2 |
| Report.ImageTypeReport | Wheeled | 6 | 3 | about 1.8 |

## The arcs of the saved model

| Arc | Does it help? | Own gain (99.3% range) | Found again in |
|---|---|---|---|
| Region.TerrainType → Report.GISReport, over Report.ReportedRegion | ? Not clear | 0.56 (0.22 to 0.87) | 19 of 20 random halves of Region |
| Region.TerrainType → Object.ObjectType, over Report.ReportedObject backwards and Report.ReportedRegion | ? Not clear | 0.46 (0.03 to 0.75) | 17 of 20 random halves of Region |
| Object.ObjectType → Object_TimeStep.Speed, over Object_TimeStep.Object | ? Not clear | 0.18 (-0.15 to 0.47) | 15 of 20 random halves of Region |
| Object.ObjectType → Report_TimeStep.MTI, over Report_TimeStep.Report and Report.ReportedObject | ? Not clear | 0.02 (-0.27 to 0.30) | 8 of 20 random halves of Region |
| Region.TerrainType → Report.ImageTypeReport, over Report.ReportedRegion | ? Not clear | -0.13 (-0.58 to 0.14) | 1 of 20 random halves of Region |

**✓ Helps** means that the arc helps beyond the column's other arcs: the column was learned again from those only, and both were scored on the same hidden rows. It needs at least 30 separate groups and a range wholly above zero. **?** means that it isn't clear that the arc adds anything. Another column could sometimes take an arc's place.

**Found again:** the learner ran on 20 random halves of the groups. When an arc goes through a table where many rows share one row, it also ran on halves of that table, and the lowest count is shown.

With the column order reversed, 2 of the 5 still join the same two columns.
