// Roadmap page: draw the tables again from the newest roadmap.json on the main branch.
// The page already holds the tables that tools/mkdocs/roadmap.py rendered at build time
// from the copy of docs/roadmap/roadmap.json in the release. This script fetches the file
// named in #roadmap-tables' data-src (raw.githubusercontent.com, no server of ours) and,
// if it loads and passes the same checks, replaces the tables and the "Updated" line.
// On any error it does nothing, so the built copy stays. Keep in step with roadmap.py.
(function () {
  var REPO = "https://github.com/UnBBayes/unbbayes";
  var COLUMNS = ["Now", "Next", "Later", "Shipped"];
  var RELEASE_FIELDS = ["id", "project", "name", "column", "tracking", "milestone", "latest_by", "shipped"];
  var MONTH = /^(January|February|March|April|May|June|July|August|September|October|November|December) \d{4}$/;
  var DATE = /^\d{4}-\d{2}-\d{2}$/;

  function e(text) {
    return String(text).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;").replace(/'/g, "&#x27;");
  }

  function valid(data) {
    if (!data || typeof data.updated !== "string" || !DATE.test(data.updated)) return false;
    if (!Array.isArray(data.projects) || !Array.isArray(data.releases)) return false;
    var names = {};
    data.projects.forEach(function (p) { if (p && typeof p.name === "string") names[p.id] = p.name; });
    return data.releases.every(function (r) {
      if (!r || typeof r.id !== "string" || typeof r.name !== "string" || !(r.project in names)) return false;
      if (COLUMNS.indexOf(r.column) < 0) return false;
      if (Object.keys(r).some(function (k) { return RELEASE_FIELDS.indexOf(k) < 0; })) return false;
      if ("tracking" in r && !(Number.isInteger(r.tracking) && r.tracking > 0)) return false;
      if ("latest_by" in r && !MONTH.test(r.latest_by)) return false;
      if (r.column === "Shipped" && !MONTH.test(r.shipped)) return false;
      return true;
    });
  }

  function link(r) {
    if ("tracking" in r) return '<a href="' + REPO + "/issues/" + r.tracking + '">#' + r.tracking + "</a>";
    if ("milestone" in r) {
      var q = encodeURIComponent('milestone:"' + r.milestone + '"');
      return '<a href="' + REPO + "/issues?q=" + e(q) + '">milestone ' + e(r.milestone) + "</a>";
    }
    return "";
  }

  function summary(data) {
    var now = data.releases.filter(function (r) { return r.column === "Now"; });
    var count = function (p) { return now.filter(function (r) { return r.project === p.id; }).length; };
    var projects = data.projects.filter(function (p) { return count(p) > 0; });
    var text = "Being built now: " + now.length + " releases in " + projects.length + " projects.";
    var several = projects.filter(function (p) { return count(p) > 1; })
      .map(function (p) { return p.name + " (" + count(p) + ")"; });
    if (several.length) text += " Building more than one release at once: " + several.join(", ") + ".";
    return '<p id="roadmap-summary">' + e(text) + "</p>";
  }

  function render(data, src) {
    var out = ['<div id="roadmap-tables" data-src="' + e(src) + '">', summary(data)];
    data.projects.forEach(function (p) {
      var rows = data.releases.filter(function (r) { return r.project === p.id && r.column !== "Shipped"; });
      if (!rows.length) return;
      rows = rows.map(function (r, i) { return [COLUMNS.indexOf(r.column), i, r]; })
        .sort(function (a, b) { return a[0] - b[0] || a[1] - b[1]; })
        .map(function (x) { return x[2]; });
      out.push('<h2 id="roadmap-' + e(p.id) + '">' + e(p.name) + "</h2>");
      out.push("<table><thead><tr><th>When</th><th>Release</th><th>Issue</th><th>Latest by</th></tr></thead><tbody>");
      rows.forEach(function (r) {
        out.push('<tr data-id="' + e(r.id) + '"><td>' + r.column + "</td><td>" + e(r.name) + "</td><td>" +
          link(r) + "</td><td>" + e(r.latest_by || "") + "</td></tr>");
      });
      out.push("</tbody></table>");
    });
    var shipped = data.releases.filter(function (r) { return r.column === "Shipped"; });
    if (shipped.length) {
      var names = {};
      data.projects.forEach(function (p) { names[p.id] = p.name; });
      out.push('<h2 id="roadmap-shipped">Recently shipped</h2>');
      out.push("<table><thead><tr><th>Release</th><th>Project</th><th>Issue</th><th>Shipped</th></tr></thead><tbody>");
      shipped.forEach(function (r) {
        out.push('<tr data-id="' + e(r.id) + '"><td>' + e(r.name) + "</td><td>" + e(names[r.project]) +
          "</td><td>" + link(r) + "</td><td>" + e(r.shipped) + "</td></tr>");
      });
      out.push("</tbody></table>");
    }
    out.push("</div>");
    return out.join("\n");
  }

  function refresh() {
    var box = document.getElementById("roadmap-tables");
    if (!box || !window.fetch) return;
    var src = box.getAttribute("data-src");
    if (!src) return;
    fetch(src, { cache: "no-cache" })
      .then(function (resp) { if (!resp.ok) throw new Error(resp.status); return resp.json(); })
      .then(function (data) {
        if (!valid(data)) return;
        box.outerHTML = render(data, src);
        var updated = document.getElementById("roadmap-updated");
        if (updated) updated.textContent = "Updated " + data.updated;
      })
      .catch(function () { /* keep the copy rendered at build time */ });
  }

  if (window.document$ && typeof window.document$.subscribe === "function") {
    window.document$.subscribe(refresh);   // Material's instant navigation, if it is turned on
  } else if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", refresh);
  } else {
    refresh();
  }
})();
