// Runs before the first paint so a saved light or dark choice never flashes, and so the welcome screen is either there
// from the first frame or never. The rest of the behaviour is in app.js.
(function () {
  var root = document.documentElement;
  try {
    var m = localStorage.getItem("emberbyte-mode");
    if (m === "light" || m === "dark") { root.setAttribute("data-mode", m); }
  } catch (e) { /* storage blocked: follow the system */ }
  try {
    if (document.currentScript.hasAttribute("data-intro")) {
      // once a session, and never on the way to a section, from our own pages, or with reduced motion
      var met = sessionStorage.getItem("emberbyte-intro") || location.hash || document.referrer.indexOf(location.origin + "/") === 0;
      sessionStorage.setItem("emberbyte-intro", "1");
      if (!met && !matchMedia("(prefers-reduced-motion: reduce)").matches) { root.classList.add("opening"); }
    }
  } catch (e) { /* cannot remember that it was shown, so it is not shown */ }
})();
