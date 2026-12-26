// Emberbyte website: light/dark switch, header state, reveals, one count-up, phone tilt, copy buttons.
// No libraries, no network, no tracking. Without this file the page is complete and readable.
(function () {
  "use strict";
  var root = document.documentElement;
  var $ = function (s) { return document.querySelector(s); };
  var all = function (s) { return Array.prototype.slice.call(document.querySelectorAll(s)); };
  var calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
  var lightQuery = matchMedia("(prefers-color-scheme: light)");

  // ---- light and dark ----
  function mode() { return root.getAttribute("data-mode") || (lightQuery.matches ? "light" : "dark"); }
  function label() {
    var light = mode() === "light";
    $('meta[name="theme-color"]').setAttribute("content", light ? "#FAFAFA" : "#0E0D10");
    $("#mode").setAttribute("aria-label", light ? "Switch to dark mode" : "Switch to light mode");
  }
  $("#mode").hidden = false;
  $("#mode").addEventListener("click", function () {
    var next = mode() === "light" ? "dark" : "light";
    var set = function () { root.setAttribute("data-mode", next); label(); };
    try { localStorage.setItem("emberbyte-mode", next); } catch (e) { /* not saved, still switches */ }
    if (document.startViewTransition && !calm) { document.startViewTransition(set); } else { set(); }
  });
  lightQuery.addEventListener("change", label);
  label();

  // ---- header: condenses once the page has moved, and marks the section being read ----
  new IntersectionObserver(function (e) { $("#nav").classList.toggle("min", !e[0].isIntersecting); }).observe($(".sentinel"));
  var links = all(".links a");
  var spy = new IntersectionObserver(function (entries) {
    entries.forEach(function (e) {
      if (!e.isIntersecting) { return; }
      var name = e.target.getAttribute("data-nav");
      links.forEach(function (a) { if (a.hash === name) { a.setAttribute("aria-current", "true"); } else { a.removeAttribute("aria-current"); } });
    });
  }, { rootMargin: "-45% 0px -54% 0px" });
  var current = "";
  all("main > section").forEach(function (s) {
    if (s.id) { current = links.some(function (a) { return a.hash === "#" + s.id; }) ? "#" + s.id : ""; }
    s.setAttribute("data-nav", current);
    spy.observe(s);
  });
  all("#menu a").forEach(function (a) { a.addEventListener("click", function () { if ($("#menu").hidePopover) { $("#menu").hidePopover(); } }); });

  // ---- reveals: only what is still below the fold is hidden, and each piece shows once ----
  if (!calm) {
    var waiting = all("[data-r]").filter(function (el) { return el.getBoundingClientRect().top > innerHeight; });
    var seen = new IntersectionObserver(function (entries) {
      var last = -1;
      entries.forEach(function (e) { if (e.isIntersecting) { last = Math.max(last, waiting.indexOf(e.target)); } });
      // everything before it too, so a jump down the page never leaves gaps behind
      waiting.splice(0, last + 1).forEach(function (el) { el.classList.remove("pre"); seen.unobserve(el); });
    }, { rootMargin: "0px 0px -10% 0px" });
    waiting.forEach(function (el) { el.classList.add("pre"); seen.observe(el); });

    // the counted figure counts; the sent figure beside it stays at 0
    var n = $("[data-count]"), to = parseFloat(n.getAttribute("data-count"));
    var count = new IntersectionObserver(function (e) {
      if (!e[0].isIntersecting) { return; }
      count.disconnect();
      n.style.cssText = "display:inline-block;min-width:" + n.offsetWidth + "px"; // so the unit beside it stays put
      var start = performance.now();
      (function tick(now) {
        var t = Math.min(1, Math.max(0, now - start) / 1400), v = to * (1 - Math.pow(1 - t, 4));
        n.textContent = t < 1 ? v.toFixed(2) : n.getAttribute("data-count");
        if (t < 1) { requestAnimationFrame(tick); } else { n.style.cssText = ""; }
      })(start);
    }, { threshold: 0.6 });
    count.observe(n);
  }

  // ---- the hero phones lean towards the pointer, on a spring, and rest when it leaves ----
  var stage = $("#stage"), rig = $(".rig");
  if (!calm && matchMedia("(hover: hover) and (pointer: fine)").matches) {
    var x = 0, y = 0, vx = 0, vy = 0, tx = 0, ty = 0, last = 0, running = false;
    var step = function (now) {
      var dt = Math.min(0.032, (now - last) / 1000 || 0.016); last = now;
      vx += ((tx - x) * 90 - vx * 17) * dt; vy += ((ty - y) * 90 - vy * 17) * dt;
      x += vx * dt; y += vy * dt;
      rig.style.transform = "rotateX(" + (-y * 5).toFixed(3) + "deg) rotateY(" + (x * 7).toFixed(3) + "deg)";
      running = Math.abs(tx - x) + Math.abs(ty - y) + Math.abs(vx) + Math.abs(vy) > 0.002;
      if (running) { requestAnimationFrame(step); }
    };
    var go = function () { if (!running) { running = true; last = performance.now(); requestAnimationFrame(step); } };
    stage.addEventListener("pointermove", function (e) {
      var r = stage.getBoundingClientRect();
      tx = (e.clientX - r.left) / r.width * 2 - 1; ty = (e.clientY - r.top) / r.height * 2 - 1; go();
    });
    stage.addEventListener("pointerleave", function () { tx = ty = 0; go(); });
  }

  // ---- copy buttons ----
  if (navigator.clipboard) {
    all("[data-copy]").forEach(function (b) {
      var text = b.textContent, timer;
      b.hidden = false;
      b.setAttribute("aria-live", "polite");
      b.addEventListener("click", function () {
        navigator.clipboard.writeText(document.getElementById(b.getAttribute("data-copy")).textContent.trim()).then(function () {
          b.textContent = "Copied"; clearTimeout(timer); timer = setTimeout(function () { b.textContent = text; }, 1600);
        });
      });
    });
  }
})();
