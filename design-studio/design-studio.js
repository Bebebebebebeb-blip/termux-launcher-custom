/* ============================================================
   Design Studio — Termux Launcher
   Состояние → CSS-переменные макета + JSON-спецификация.
   ============================================================ */
(() => {
  "use strict";

  const STORAGE_KEY = "termux-launcher-design-studio/v1";

  /* ---------- кнопки верхней панели по умолчанию ---------- */
  const DEFAULT_BUTTONS = [
    { id: "back",     label: "Назад",            icon: "‹",  visible: true  },
    { id: "palette",  label: "Палитра команд",   icon: "⌘",  visible: true  },
    { id: "split",    label: "Разделить панель", icon: "◫",  visible: true  },
    { id: "free",     label: "Свободные окна",   icon: "⤢",  visible: true  },
    { id: "float",    label: "Плавающее окно",   icon: "⧉",  visible: false },
    { id: "sessions", label: "Сессии",           icon: "☰",  visible: false }
  ];

  /* ---------- базовое состояние ---------- */
  const DEFAULTS = {
    mode: "hypr_you",
    // форма
    paneRadius: 16, baseRadius: 16, gap: 12, inset: 8,
    // стекло
    blur: 36, opacity: 32, grain: 8, dim: 0, rim: "hairline", opaqueInside: true,
    // цвета
    accent: "#7c9cff", text: "#eef2f8", glassTint: "#10131a",
    wall1: "#16324f", wall2: "#0a1626",
    // виджеты
    showClock: true, showDate: true, showPills: true, showIndicators: true,
    showTabs: true, showStatusLine: true, showNavbar: true,
    // панели
    cols: 2, showRim: true, showBody: true, wallVisible: true, unfocusDim: true,
    // кнопки
    buttons: DEFAULT_BUTTONS.map(b => ({ ...b }))
  };

  /* ---------- пресеты (частичные перекрытия) ---------- */
  const PRESETS = {
    current: { ...DEFAULTS },
    liquid: {
      mode: "liquid",
      paneRadius: 0, baseRadius: 0, gap: 12, inset: 6,
      blur: 17, opacity: 32, grain: 8, dim: 0, rim: "full", opaqueInside: false,
      accent: "#8fb4ff", glassTint: "#141922", wall1: "#1b2a44", wall2: "#0c1420"
    },
    stock: {
      mode: "stock",
      paneRadius: 8, baseRadius: 10, gap: 4, inset: 6,
      blur: 0, opacity: 100, grain: 0, dim: 0, rim: "none", opaqueInside: true,
      accent: "#4f8cff", glassTint: "#14161c", wall1: "#182233", wall2: "#0b1018",
      unfocusDim: true
    },
    minimal: {
      mode: "hypr_you",
      paneRadius: 22, baseRadius: 22, gap: 16, inset: 12,
      blur: 0, opacity: 16, grain: 0, dim: 0, rim: "hairline", opaqueInside: false,
      accent: "#ffffff", text: "#f4f6fa", glassTint: "#0e1117",
      wall1: "#23262e", wall2: "#0c0d11",
      showIndicators: false, showStatusLine: false
    },
    neon: {
      mode: "hypr_you",
      paneRadius: 14, baseRadius: 14, gap: 10, inset: 8,
      blur: 24, opacity: 26, grain: 4, dim: 12, rim: "full", opaqueInside: false,
      accent: "#39ff88", text: "#eafff3", glassTint: "#06120c",
      wall1: "#04160f", wall2: "#010806"
    }
  };

  const MODE_NOTES = {
    hypr_you: "HyprYou: непрозрачный интерьер панели, ясная зона снаружи дуги; обои видны в зазорах.",
    liquid:   "Liquid Glass (stock): blur 17, непрозрачность 32, квадратные углы, зазор 12, полный край.",
    stock:    "Классика: плотные панели, малый радиус, почти без размытия."
  };

  let state = load() || clone(DEFAULTS);

  /* ---------- утилиты ---------- */
  function clone(o) { return JSON.parse(JSON.stringify(o)); }
  function $(s, r = document) { return r.querySelector(s); }
  function $$(s, r = document) { return [...r.querySelectorAll(s)]; }

  const preview = $("#preview");

  /* ---------- загрузка/сохранение ---------- */
  function load() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return null;
      return { ...clone(DEFAULTS), ...JSON.parse(raw) };
    } catch { return null; }
  }
  let saveTimer = null;
  function save() {
    const el = $("#save-status");
    el.textContent = "сохраняю…"; el.classList.add("dirty");
    clearTimeout(saveTimer);
    saveTimer = setTimeout(() => {
      try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
        el.textContent = "сохранено"; el.classList.remove("dirty");
      } catch {
        el.textContent = "не сохранено"; el.classList.add("dirty");
      }
    }, 350);
  }

  /* ---------- применение к макету ---------- */
  function apply() {
    const p = preview;
    const s = state;

    p.dataset.mode = s.mode;
    p.style.setProperty("--pane-radius", s.paneRadius + "px");
    p.style.setProperty("--base-radius", s.baseRadius + "px");
    p.style.setProperty("--gap", s.gap + "px");
    p.style.setProperty("--inset", s.inset + "px");
    p.style.setProperty("--blur", s.blur + "px");
    p.style.setProperty("--opacity", s.opacity);
    p.style.setProperty("--grain", s.grain);
    p.style.setProperty("--dim", s.dim);
    p.style.setProperty("--accent", s.accent);
    p.style.setProperty("--text", s.text);
    p.style.setProperty("--glass-tint", s.glassTint);
    p.style.setProperty("--wall1", s.wall1);
    p.style.setProperty("--wall2", s.wall2);
    p.style.setProperty("--cols", s.cols);

    p.dataset.clock = s.showClock ? "on" : "off";
    p.dataset.date = s.showDate ? "on" : "off";
    p.dataset.pills = s.showPills ? "on" : "off";
    p.dataset.indicators = s.showIndicators ? "on" : "off";
    p.dataset.tabs = s.showTabs ? "on" : "off";
    p.dataset.status = s.showStatusLine ? "on" : "off";
    p.dataset.navbar = s.showNavbar ? "on" : "off";
    p.dataset.rim = s.showRim ? "on" : "off";
    p.dataset.rimStyle = s.rim;
    p.dataset.body = s.showBody ? "on" : "off";
    p.dataset.unfocus = s.unfocusDim ? "on" : "off";
    p.dataset.dim = s.dim > 0 ? "on" : "off";
    p.dataset.opaque = s.opaqueInside ? "on" : "off";

    // обои
    $("#wallpaper").style.display = s.wallVisible ? "" : "none";

    renderButtons();
    $("#mode-note").textContent = MODE_NOTES[s.mode] || "";
    renderSpec();
    save();
  }

  /* ---------- кнопки верхней панели ---------- */
  function renderButtons() {
    const back = $('.tb-btn[data-btn-id="back"]');
    const backDef = state.buttons.find(b => b.id === "back");
    if (back) back.style.display = backDef && backDef.visible ? "" : "none";

    const host = $("#el-actions");
    host.innerHTML = "";
    state.buttons
      .filter(b => b.id !== "back" && b.visible)
      .forEach(b => {
        const el = document.createElement("button");
        el.className = "tb-btn";
        el.textContent = b.icon || "•";
        el.title = b.label;
        el.dataset.btnId = b.id;
        host.appendChild(el);
      });
  }

  function renderButtonList() {
    const ul = $("#btn-list");
    ul.innerHTML = "";
    state.buttons.forEach((b, i) => {
      const li = document.createElement("li");
      if (!b.visible) li.classList.add("off");
      li.innerHTML =
        `<span class="grip">⠿</span>` +
        `<span class="lbl">${escapeHtml(b.icon || "•")} · ${escapeHtml(b.label)}</span>` +
        `<button class="mini" data-act="toggle" data-i="${i}" title="вкл/выкл">${b.visible ? "👁" : "—"}</button>` +
        `<button class="mini" data-act="up" data-i="${i}" title="выше">↑</button>` +
        `<button class="mini" data-act="down" data-i="${i}" title="ниже">↓</button>` +
        `<button class="mini" data-act="del" data-i="${i}" title="удалить">✕</button>`;
      ul.appendChild(li);
    });
  }

  function escapeHtml(s) {
    return String(s).replace(/[&<>"']/g, c =>
      ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  }

  /* ---------- спецификация ---------- */
  function spec() {
    return {
      $comment: "Спецификация Design Studio — перенести в приложение.",
      generatedAt: new Date().toISOString(),
      surface: {
        renderingMode: state.mode,
        cornerRadius: { pane: state.paneRadius, base: state.baseRadius },
        gap: state.gap,
        inset: state.inset,
        glass: {
          blurRadius: state.blur,
          opacityPercent: state.opacity,
          grain: state.grain,
          dimAlpha: Math.round(state.dim * 2.55) / 100,
          rim: state.rim,
          opaqueInterior: state.opaqueInside,
          tint: state.glassTint
        },
        colors: { accent: state.accent, text: state.text },
        wallpaperVisibleInGaps: state.wallVisible
      },
      topBar: {
        buttons: state.buttons.map(b => ({ id: b.id, label: b.label, icon: b.icon, visible: b.visible }))
      },
      widgets: {
        clock: state.showClock, date: state.showDate, sessionPills: state.showPills,
        indicators: state.showIndicators, sessionTabs: state.showTabs,
        statusBar: state.showStatusLine, navigationBar: state.showNavbar
      },
      panes: {
        previewColumns: state.cols, rim: state.showRim, terminalContent: state.showBody,
        unfocusDim: state.unfocusDim
      }
    };
  }

  function renderSpec() {
    $("#spec").value = JSON.stringify(spec(), null, 2);
  }

  /* ---------- синхронизация контролов со state ---------- */
  function syncControls() {
    $$("[data-key]").forEach(el => {
      const k = el.dataset.key;
      if (!(k in state)) return;
      if (el.type === "checkbox") el.checked = !!state[k];
      else el.value = state[k];
      const out = el.parentElement && el.parentElement.querySelector("output");
      if (out) out.textContent = state[k] + (k === "opacity" || k === "dim" ? "%" : "");
    });
    $$("#seg-mode button").forEach(b => b.classList.toggle("on", b.dataset.mode === state.mode));
    $$("#seg-layout button").forEach(b => b.classList.toggle("on", +b.dataset.cols === +state.cols));
    $("#pv-free").checked = !!state._freePreview;
    $("#pv-unfocus").checked = !!state.unfocusDim;
    renderButtonList();
  }

  /* ---------- события контролов ---------- */
  $("#controls").addEventListener("input", e => {
    const el = e.target;
    const k = el.dataset && el.dataset.key;
    if (!k) return;
    state[k] = el.type === "checkbox" ? el.checked
            : el.type === "range" ? +el.value
            : el.value;
    apply(); syncControls();
  });

  $("#seg-mode").addEventListener("click", e => {
    const b = e.target.closest("button"); if (!b) return;
    const preset = PRESETS[b.dataset.mode === "liquid" ? "liquid" : b.dataset.mode === "stock" ? "stock" : "current"];
    // применяем форму/стекло выбранного режима, сохраняя кнопки и виджеты
    state = { ...state, ...clone(preset), buttons: state.buttons };
    apply(); syncControls();
  });

  $("#seg-layout").addEventListener("click", e => {
    const b = e.target.closest("button"); if (!b) return;
    state.cols = +b.dataset.cols; apply(); syncControls();
  });

  $("#pv-free").addEventListener("change", e => {
    state._freePreview = e.target.checked;
    $$(".pane").forEach((p, i) => p.dataset.free = e.target.checked && i === 1 ? "true" : "false");
    save();
  });
  $("#pv-unfocus").addEventListener("change", e => {
    state.unfocusDim = e.target.checked; apply(); syncControls();
  });

  /* ---------- менеджер кнопок ---------- */
  $("#btn-list").addEventListener("click", e => {
    const b = e.target.closest("[data-act]"); if (!b) return;
    const i = +b.dataset.i, act = b.dataset.act;
    if (act === "toggle") state.buttons[i].visible = !state.buttons[i].visible;
    if (act === "del") state.buttons.splice(i, 1);
    if (act === "up" && i > 0) [state.buttons[i - 1], state.buttons[i]] = [state.buttons[i], state.buttons[i - 1]];
    if (act === "down" && i < state.buttons.length - 1) [state.buttons[i + 1], state.buttons[i]] = [state.buttons[i], state.buttons[i + 1]];
    apply(); renderButtonList();
  });

  $("#btn-add").addEventListener("click", () => {
    const label = $("#new-btn-label").value.trim();
    const icon = $("#new-btn-icon").value.trim() || "•";
    if (!label) { $("#new-btn-label").focus(); return; }
    state.buttons.push({ id: "custom_" + Date.now(), label, icon, visible: true });
    $("#new-btn-label").value = ""; $("#new-btn-icon").value = "";
    apply(); renderButtonList();
  });

  /* ---------- пресеты / экспорт / импорт ---------- */
  $("#preset").addEventListener("change", e => {
    const v = e.target.value; if (!v) return;
    state = { ...clone(DEFAULTS), ...clone(PRESETS[v]) };
    apply(); syncControls();
    e.target.value = "";
  });

  function download(name, text, type = "application/json") {
    const url = URL.createObjectURL(new Blob([text], { type }));
    const a = document.createElement("a");
    a.href = url; a.download = name; a.click();
    setTimeout(() => URL.revokeObjectURL(url), 2000);
  }

  $("#btn-export").addEventListener("click", () => {
    download("launcher-design-spec.json", JSON.stringify(spec(), null, 2));
  });

  $("#btn-copy").addEventListener("click", async () => {
    const t = JSON.stringify(spec(), null, 2);
    try { await navigator.clipboard.writeText(t); flashStatus("скопировано"); }
    catch { $("#spec").select(); document.execCommand("copy"); flashStatus("скопировано"); }
  });

  $("#btn-spec-copy").addEventListener("click", () => $("#btn-copy").click());

  $("#btn-import").addEventListener("click", () => $("#file-import").click());
  $("#file-import").addEventListener("change", e => {
    const f = e.target.files[0]; if (!f) return;
    const r = new FileReader();
    r.onload = () => {
      try {
        const data = JSON.parse(r.result);
        applySpec(data);
        flashStatus("импортировано");
      } catch { flashStatus("ошибка JSON"); }
    };
    r.readAsText(f);
    e.target.value = "";
  });

  $("#btn-reset").addEventListener("click", () => {
    state = clone(DEFAULTS); apply(); syncControls(); flashStatus("сброшено");
  });

  function flashStatus(msg) {
    const el = $("#save-status");
    const old = el.textContent;
    el.textContent = msg; el.classList.add("dirty");
    setTimeout(() => { el.textContent = old; el.classList.remove("dirty"); }, 1400);
  }

  /* ---------- импорт из формата спецификации ---------- */
  function applySpec(d) {
    const s = d.surface || {};
    const g = s.glass || {};
    state = {
      ...state,
      mode: s.renderingMode || state.mode,
      paneRadius: s.cornerRadius?.pane ?? state.paneRadius,
      baseRadius: s.cornerRadius?.base ?? state.baseRadius,
      gap: s.gap ?? state.gap,
      inset: s.inset ?? state.inset,
      blur: g.blurRadius ?? state.blur,
      opacity: g.opacityPercent ?? state.opacity,
      grain: g.grain ?? state.grain,
      dim: g.dimAlpha != null ? Math.round(g.dimAlpha * 100 / 2.55) : state.dim,
      rim: g.rim ?? state.rim,
      opaqueInside: g.opaqueInterior ?? state.opaqueInside,
      glassTint: g.tint ?? state.glassTint,
      accent: s.colors?.accent ?? state.accent,
      text: s.colors?.text ?? state.text,
      wallVisible: s.wallpaperVisibleInGaps ?? state.wallVisible,
      buttons: Array.isArray(d.topBar?.buttons) ? d.topBar.buttons.map(b => ({
        id: b.id, label: b.label, icon: b.icon, visible: b.visible !== false
      })) : state.buttons
    };
    const w = d.widgets || {};
    if (d.widgets) Object.assign(state, {
      showClock: w.clock ?? state.showClock,
      showDate: w.date ?? state.showDate,
      showPills: w.sessionPills ?? state.showPills,
      showIndicators: w.indicators ?? state.showIndicators,
      showTabs: w.sessionTabs ?? state.showTabs,
      showStatusLine: w.statusBar ?? state.showStatusLine,
      showNavbar: w.navigationBar ?? state.showNavbar
    });
    const pn = d.panes || {};
    if (d.panes) Object.assign(state, {
      showRim: pn.rim ?? state.showRim,
      showBody: pn.terminalContent ?? state.showBody,
      unfocusDim: pn.unfocusDim ?? state.unfocusDim,
      cols: pn.previewColumns ?? state.cols
    });
    apply(); syncControls();
  }

  /* ---------- клик по макету → подсветка настроек ---------- */
  const GROUP_FOR = {
    clock: "widgets", indicators: "widgets", tabs: "widgets",
    panes: "panes", topbar: "buttons", title: "buttons"
  };
  preview.addEventListener("click", e => {
    const t = e.target.closest("[data-target]") || e.target.closest(".pane");
    let group;
    if (t && t.classList.contains("pane")) group = "panes";
    else if (t) group = GROUP_FOR[t.dataset.target];
    if (!group) return;
    const g = $(`.ctl-group[data-group="${group}"]`);
    if (!g) return;
    $$(".ctl-group").forEach(x => x.classList.remove("highlight"));
    g.classList.add("highlight");
    g.scrollIntoView({ behavior: "smooth", block: "nearest" });
    (t || preview).classList.add("flash");
    setTimeout(() => (t || preview).classList.remove("flash"), 1200);
  });

  /* ---------- старт ---------- */
  apply();
  syncControls();
})();
