# Flights, planes and weather

The tables of the tutorials Learn an MTheory from your own data [in the UnBBayes window](../../../../docs/tutorials/mebn-learning-own-data-window.md)
and [without a window](../../../../docs/tutorials/mebn-learning-own-data.md).

They come from the R package [nycflights13](https://cran.r-project.org/package=nycflights13) 1.0.2, by Hadley Wickham and RStudio, licence CC0:
every 50th row of its `flights`, and the rows of `planes` and `weather` that those flights name. The package's other two tables,
`airlines` and `airports`, are not used. `id` (the row's number in the package's table) and `late` (`yes` for an arrival 15 minutes late or
more) were added; nothing was repaired. [`make_flights.py`](../make_flights.py) has the rule and makes the files again.
