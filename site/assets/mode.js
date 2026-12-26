// Runs before the first paint so a saved light or dark choice never flashes. The rest of the behaviour is in app.js.
(function () {
  try {
    var m = localStorage.getItem("emberbyte-mode");
    if (m === "light" || m === "dark") { document.documentElement.setAttribute("data-mode", m); }
  } catch (e) { /* storage blocked: follow the system */ }
})();
