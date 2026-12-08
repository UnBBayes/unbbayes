# R bnlearn baselines for the UnBBayes learning benchmark (issue #828).
#
# Reads the training files listed in WORK/data/manifest.csv (written by
# `LearningBenchmark sample`), learns a structure from each with bnlearn, and
# writes one result file per run under WORK/external/bnlearn/, in the format
# that unbbayes.learning.bench.ExternalResults reads.
#
# Learners:
#   bnlearn HC (BIC)              hc(), score "bic", default restarts (none)
#   bnlearn PC-stable (x2 0.01)   pc.stable(), test "x2", alpha 0.01; undirected
#                                 edges are listed both ways by arcs(), which the
#                                 Java side reads as undirected
#
# There is no time limit here: bnlearn is fast on these networks. Runs that
# already have a result file are skipped.
# Usage:  Rscript baselines_bnlearn.R WORK

args <- commandArgs(trailingOnly = TRUE)
if (length(args) < 1) stop("usage: Rscript baselines_bnlearn.R WORK")
work <- args[1]
suppressPackageStartupMessages(library(bnlearn))

out_dir <- file.path(work, "external", "bnlearn")
dir.create(out_dir, recursive = TRUE, showWarnings = FALSE)
runs <- read.csv(file.path(work, "data", "manifest.csv"), stringsAsFactors = FALSE)

learners <- list(
  hc = list(name = "bnlearn HC (BIC)", fit = function(d) hc(d, score = "bic")),
  pc = list(name = "bnlearn PC-stable (x2 0.01)", fit = function(d) pc.stable(d, test = "x2", alpha = 0.01))
)

for (i in seq_len(nrow(runs))) {
  run <- runs[i, ]
  data <- read.csv(file.path(work, run$file), colClasses = "character", na.strings = character(0))
  data[] <- lapply(data, factor)
  for (key in names(learners)) {
    target <- file.path(out_dir, sprintf("%s_%s_n%d_s%d.txt", key, run$network, run$size, run$seed))
    if (file.exists(target)) next
    learner <- learners[[key]]
    start <- proc.time()[["elapsed"]]
    result <- tryCatch(learner$fit(data), error = function(e) e)
    seconds <- proc.time()[["elapsed"]] - start
    lines <- c(sprintf("learner=%s", learner$name), sprintf("network=%s", run$network),
               sprintf("size=%d", run$size), sprintf("seed=%d", run$seed))
    if (inherits(result, "error")) {
      lines <- c(lines, "status=error", sprintf("message=%s", gsub("[\r\n]", " ", conditionMessage(result))))
    } else {
      a <- arcs(result)
      lines <- c(lines, "status=ok", sprintf("seconds=%.4f", seconds))
      if (nrow(a) > 0) lines <- c(lines, sprintf("arc=%s,%s", a[, 1], a[, 2]))
    }
    writeLines(lines, target)
    message(sprintf("%s %s n=%d seed=%d", learner$name, run$network, run$size, run$seed))
  }
}
