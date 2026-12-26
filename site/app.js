// Emberbyte website: light/dark switch, header state, reveals, the small explainers, copy buttons.
// No libraries, no network, no tracking. Without this file the page is complete and readable.
(function () {
  "use strict";
  var root = document.documentElement;
  var $ = function (s) { return document.querySelector(s); };
  var all = function (s) { return Array.prototype.slice.call(document.querySelectorAll(s)); };
  var calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
  var lightQuery = matchMedia("(prefers-color-scheme: light)");

  // ---- welcome screen: CSS plays it and takes it away; this only holds the page still behind it and lets people skip it ----
  (function () {
    var intro = $(".intro"), lift = 900, page = all("header, .hero"), acts = ["pointerdown", "keydown", "wheel", "touchstart", "scroll"];
    if (!root.classList.contains("opening") || !document.getAnimations) { return; }
    var clock = intro.getAnimations()[0];
    if (!clock || clock.currentTime >= lift) { return; }
    function free() { page.forEach(function (el) { el.inert = false; }); }
    function off() { free(); acts.forEach(function (n) { removeEventListener(n, skip); }); }
    function skip() {
      var ahead = Math.max(0, lift - clock.currentTime);
      off();
      document.getAnimations().forEach(function (a) {
        if (!a.animationName || a.timeline !== document.timeline) { return; }
        a.currentTime += ahead; a.updatePlaybackRate(2);
      });
    }
    // only what is behind the screen: freeing the whole page at once costs a frame just as the screen starts to lift
    page.forEach(function (el) { el.inert = true; });
    intro.addEventListener("animationstart", function (e) { if (e.target === intro && e.animationName === "lift") { free(); } });
    intro.addEventListener("animationend", function (e) { if (e.animationName === "lift") { off(); intro.remove(); } });
    setTimeout(off, 3000);
    acts.forEach(function (n) { addEventListener(n, skip, { passive: true }); });
  })();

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
  var links = all(".links a"), spot = $(".spot"), here;
  function place(a) { // the spark slides between sections, but appears and goes in place
    if (!a) { spot.classList.remove("on"); return; }
    spot.style.transform = "translateX(" + (a.offsetLeft + a.offsetWidth / 2) + "px)";
    void spot.offsetWidth;
    spot.classList.add("on");
  }
  addEventListener("resize", function () { place(here); });
  var spy = new IntersectionObserver(function (entries) {
    entries.forEach(function (e) {
      if (!e.isIntersecting) { return; }
      var name = e.target.getAttribute("data-nav");
      here = null;
      links.forEach(function (a) { if (a.hash === name) { a.setAttribute("aria-current", "true"); here = a; } else { a.removeAttribute("aria-current"); } });
      place(here);
    });
  }, { rootMargin: "-45% 0px -54% 0px" });
  var current = "";
  all("main > section").forEach(function (s) {
    if (s.id) { current = links.some(function (a) { return a.hash === "#" + s.id; }) ? "#" + s.id : ""; }
    s.setAttribute("data-nav", current);
    spy.observe(s);
  });
  all("#menu a").forEach(function (a) { a.addEventListener("click", function () { if ($("#menu").hidePopover) { $("#menu").hidePopover(); } }); });

  // a headline is cut into the lines it wraps to, each line rises out of its own mask, and then the text is put back whole
  function lines(h) {
    var css = getComputedStyle(root), rows = [], kids = Array.prototype.slice.call(h.childNodes), range = document.createRange(), node, m, word = /\S+/g;
    var walk = document.createTreeWalker(h, NodeFilter.SHOW_TEXT);
    while ((node = walk.nextNode())) {
      while ((m = word.exec(node.data))) {
        range.setStart(node, m.index); range.setEnd(node, m.index + m[0].length);
        var y = range.getBoundingClientRect().top, row = rows[rows.length - 1];
        if (!row || Math.abs(y - row.y) > 4) { rows.push(row = { y: y, from: node.parentNode, text: [] }); }
        row.text.push(m[0]);
      }
    }
    h.textContent = "";
    rows.forEach(function (row, i) {
      var mask = h.appendChild(document.createElement("span")), line = mask.appendChild(row.from === h ? document.createElement("span") : row.from.cloneNode(false));
      mask.className = "hl"; line.textContent = row.text.join(" ");
      h.appendChild(document.createTextNode(" "));
      line.animate([{ transform: "translateY(120%)" }, { transform: "none" }], {
        duration: 1000, delay: i * parseFloat(css.getPropertyValue("--step")), easing: css.getPropertyValue("--out").trim(), fill: "backwards"
      }).onfinish = i < rows.length - 1 ? null : function () { h.replaceChildren.apply(h, kids); };
    });
  }

  // ---- reveals: only what is still below the fold is hidden, and each piece shows once ----
  if (!calm) {
    var waiting = all("[data-r]").filter(function (el) { return el.getBoundingClientRect().top > innerHeight; });
    var seen = new IntersectionObserver(function (entries) {
      var last = -1;
      entries.forEach(function (e) { if (e.isIntersecting) { last = Math.max(last, waiting.indexOf(e.target)); } });
      // everything before it too, so a jump down the page never leaves gaps behind
      waiting.splice(0, last + 1).forEach(function (el) { el.classList.remove("pre"); seen.unobserve(el); if (el.tagName === "H2") { lines(el); } });
    }, { rootMargin: "0px 0px -10% 0px" });
    waiting.forEach(function (el) { el.classList.add("pre"); seen.observe(el); });
  }

  // ---- explainers: the page ships each one in its finished state. play() puts it back to its first frame (the w
  // classes mean "waiting for step n") and takes the classes away on a timeline; styles.css owns every curve. ----
  function stop(x) {
    (x.timers || []).forEach(clearTimeout);
    x.timers = [];
    x.run = (x.run || 0) + 1;
    x.classList.remove("w1", "w2", "w3", "w4", "w5", "press");
  }
  function play(x, waits, timeline) {
    stop(x);
    x.classList.add("cut");
    waits.split(" ").forEach(function (w) { x.classList.add(w); });
    void x.offsetWidth; // the first frame, without a transition into it
    x.classList.remove("cut");
    x.start = function () {
      x.timers = timeline.map(function (t) { return setTimeout(t[1], t[0]); });
    };
  }
  function go(x, name) { return function () { x.classList.remove(name); }; }
  // counts a number in step with a bar: even matches --move, otherwise --ui
  function count(x, el, from, to, ms, digits, even) {
    var run = x.run, t0 = performance.now();
    (function frame(now) {
      var t = Math.min(1, Math.max(0, now - t0) / ms), u = 1 - t, e = !even ? 1 - Math.pow(u, 4) : t < .5 ? 8 * Math.pow(t, 4) : 1 - 8 * Math.pow(u, 4);
      if (x.run !== run) { return; }
      el.textContent = (from + (to - from) * e).toFixed(digits || 0) + (el.hasAttribute("data-pct") ? "%" : "");
      if (t < 1) { requestAnimationFrame(frame); }
    })(t0);
  }
  var ready = {};

  // a month of data
  (function () {
    var x = $(".month"), chip = $(".top-up"), again = $(".replay"), pct = x.querySelector("[data-pct]");
    function top(on) {
      x.classList.toggle("dry", !on);
      chip.setAttribute("aria-pressed", on);
      if (calm) { pct.textContent = on ? "41%" : "70%"; } else { count(x, pct, parseFloat(pct.textContent), on ? 41 : 70, 900, 0, true); }
    }
    ready.month = function () {
      play(x, "dry w1 w2 w3", [
        [0, function () { go(x, "w1")(); count(x, pct, 0, 70, 1200, 0, true); }],
        [1100, go(x, "w2")], [1850, go(x, "w3")],
        [3400, function () { x.classList.add("press"); }],
        [3560, function () { x.classList.remove("press"); top(true); }]
      ]);
      chip.setAttribute("aria-pressed", false);
      pct.textContent = "0%";
    };
    chip.disabled = false;
    chip.addEventListener("click", function () { var on = chip.getAttribute("aria-pressed") !== "true"; stop(x); top(on); });
    if (!calm) {
      again.hidden = false;
      again.addEventListener("click", function () { ready.month(); x.start(); });
    }
  })();

  // apps finding their rank
  ready.rank = function () {
    var x = $(".rank"), nums = all(".rank [data-n]");
    play(x, "w1 w2 w3 w4", [
      [0, function () { go(x, "w1")(); nums.forEach(function (n, i) { count(x, n, 0, i ? +n.getAttribute("data-n") : 560, 1100); }); }],
      [500, go(x, "w2")], [1700, go(x, "w3")],
      [2300, function () { go(x, "w4")(); count(x, nums[0], 560, 719, 900); }]
    ]);
    nums.forEach(function (n) { n.textContent = "0"; });
  };

  // the notification
  ready.note = function () {
    var x = $(".note"), today = x.querySelector("[data-today]"), left = x.querySelector("[data-left]");
    play(x, "w1 w2 w3", [
      [0, go(x, "w1")],
      [1100, function () { go(x, "w2")(); count(x, today, 208, 448, 1600); count(x, left, 1.74, 1.5, 1600, 2); }],
      [2100, go(x, "w3")]
    ]);
    today.textContent = "208"; left.textContent = "1.74";
  };

  // the backup file
  ready.backup = function () {
    var x = $(".backup");
    play(x, "w1 w2 w3 w4 w5", [[0, go(x, "w1")], [900, go(x, "w2")], [1700, go(x, "w3")], [2650, go(x, "w4")], [2950, go(x, "w5")]]);
  };

  // live speed: one point a second enters on the right while the line slides left. Runs only on screen, and can be paused.
  (function () {
    var x = $(".speed"), svg = x.querySelector(".spark svg"), num = x.querySelector("[data-speed]"), hold = $(".hold");
    var v = [4.1, 4.6, 5.3, 4.9, 5.8, 6.6, 6.1, 5.2, 4.4, 4.9, 5.9, 6.3, 5.66, 5, 5.5], move, seen = false, held = false;
    function draw() {
      var y = v.map(function (n) { return (60 - n * 7).toFixed(1); });
      var d = "M0 " + y[0] + y.slice(1).map(function (p, i) { return "C" + (i * 20 + 10) + " " + y[i] + " " + (i * 20 + 10) + " " + p + " " + (i * 20 + 20) + " " + p; }).join("");
      svg.querySelector(".line").setAttribute("d", d);
      svg.querySelector(".area").setAttribute("d", d + "V60H0Z");
    }
    function tick() {
      move = svg.animate([{ transform: "none" }, { transform: "translateX(" + -100 / 14 + "%)" }], { duration: 1000 });
      move.onfinish = function () {
        var last = v[14], next = last + (5.5 - last) * .3 + (Math.random() - .5) * 2.4;
        v.shift(); v.push(Math.min(7.6, Math.max(2.4, next)));
        draw(); num.textContent = v[12].toFixed(2); tick();
      };
      sync();
    }
    function sync() { if (move) { if (seen && !held) { move.play(); } else { move.pause(); } } }
    ready.speed = function () {
      play(x, "w1", [[0, function () { go(x, "w1")(); count(x, num, 0, 5.66, 1000, 2, true); }], [1400, function () { hold.hidden = false; tick(); }]]);
      num.textContent = "0.00";
      new IntersectionObserver(function (e) { seen = e[e.length - 1].isIntersecting; sync(); }).observe(x);
    };
    hold.addEventListener("click", function () {
      held = !held; hold.classList.toggle("held", held);
      hold.setAttribute("aria-label", held ? "Resume the live speed" : "Pause the live speed"); sync();
    });
  })();

  // widgets: a shape morphs, a theme spreads out from the middle
  (function () {
    var x = $(".widget"), wg = x.querySelector(".wg"), picks = all(".picks button"), toneB = $(".picks [data-tone]");
    var look = { theme: "ember", tone: "light" };
    function shape(name) {
      wg.style.clipPath = "var(--" + name + ")";
      picks.forEach(function (b) { if (b.hasAttribute("data-shape")) { b.setAttribute("aria-pressed", b.getAttribute("data-shape") === name); } });
    }
    function paint(theme, tone, still) {
      if (theme === look.theme && tone === look.tone) { return; }
      look = { theme: theme, tone: tone };
      var face = wg.lastElementChild.cloneNode(true);
      face.setAttribute("data-theme", theme); face.setAttribute("data-tone", tone);
      wg.appendChild(face);
      var tidy = function () { while (face.previousElementSibling && face.parentNode) { face.previousElementSibling.remove(); } };
      if (still || calm) { tidy(); } else {
        face.animate([{ clipPath: "circle(0% at 50% 50%)" }, { clipPath: "circle(75% at 50% 50%)" }], { duration: 700, easing: "cubic-bezier(.77, 0, .175, 1)" }).onfinish = tidy;
      }
      picks.forEach(function (b) { if (b.hasAttribute("data-theme")) { b.setAttribute("aria-pressed", b.getAttribute("data-theme") === theme); } });
      toneB.setAttribute("aria-pressed", tone === "dark");
    }
    picks.forEach(function (b) {
      b.disabled = false;
      b.addEventListener("click", function () {
        stop(x);
        if (b.hasAttribute("data-shape")) { shape(b.getAttribute("data-shape")); }
        else if (b === toneB) { paint(look.theme, look.tone === "dark" ? "light" : "dark"); }
        else { paint(b.getAttribute("data-theme"), look.tone); }
      });
    });
    ready.widget = function () {
      var end = mode() === "light" ? "dark" : "light", first = end === "light" ? "dark" : "light"; // ends on the one that stands out
      shape("rounded"); paint("dusk", first, true);
      play(x, "w1", [[0, go(x, "w1")]]
        .concat(["pill", "clover", "sunny", "cookie"].map(function (n, i) { return [700 + i * 750, function () { shape(n); }]; }))
        .concat([[3500, function () { paint("ember", first); }], [4350, function () { paint("ember", end); }]]));
    };
  })();

  // someone who pressed a control before the scene began keeps what they chose
  function begin(x) { if (x.start && x.run === 1) { x.start(); } }
  if (!calm) {
    var stage = new IntersectionObserver(function (entries) {
      entries.forEach(function (e) {
        if (e.isIntersecting) { stage.unobserve(e.target); setTimeout(begin, 300, e.target); }
      });
    }, { threshold: .5 });
    all(".x").forEach(function (x) { ready[x.getAttribute("data-x")](); stage.observe(x); });
    addEventListener("beforeprint", function () { all(".x").forEach(stop); });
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
