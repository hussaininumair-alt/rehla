// Rehla landing page: fills in downloads for every platform and the changelog from GitHub Releases.
// Without JavaScript (or if the API is unreachable) the buttons still lead to the releases page,
// so the page never strands a visitor.
//
// How releases are recognised (by asset file name, so any tag scheme works):
//   Android phone/tablet  *.apk without "tv" in the name      e.g. Rehla.apk          (tags v0.2.0)
//   Android TV            *.apk with "tv" in the name         e.g. Rehla-TV.apk       (tags tv-N)
//   Windows               *.exe, x64 and ARM64 builds         e.g. Rehla-Setup-x64.exe (tags windows-N)
(() => {
  const REPO = "hussaininumair-alt/rehla";
  const API = `https://api.github.com/repos/${REPO}/releases?per_page=40`;
  const RELEASES = `https://github.com/${REPO}/releases`;
  const CACHE_KEY = "rehla-releases-v2";
  const CACHE_MS = 10 * 60 * 1000; // stay well inside GitHub's 60 requests/hour for anonymous visitors

  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => root.querySelectorAll(sel);

  // ---------- platforms ----------
  const isTvApk = (n) => /\.apk$/i.test(n) && /(^|[-_. ])tv([-_. ]|$)/i.test(n);
  const PLATFORMS = {
    android: {
      name: "Android",
      needs: "Android 8.0+",
      button: "Download APK",
      pick: (assets) => assets.find((a) => a.name === "Rehla.apk") || assets.find((a) => /\.apk$/i.test(a.name) && !isTvApk(a.name)),
    },
    windows: {
      name: "Windows",
      needs: "Windows 10/11",
      button: "Download for Windows",
      pick: (assets) => assets.find((a) => /\.exe$/i.test(a.name) && /x64/i.test(a.name)) || assets.find((a) => /\.exe$/i.test(a.name) && !/arm/i.test(a.name)),
      alt: (assets) => assets.find((a) => /\.exe$/i.test(a.name) && /arm64/i.test(a.name)),
    },
    tv: {
      name: "Android TV",
      needs: "Android TV 8.0+",
      button: "Download for TV",
      pick: (assets) => assets.find((a) => isTvApk(a.name)),
    },
  };

  const platformOfRelease = (r) => {
    if (PLATFORMS.tv.pick(r.assets) || /^tv[-_]/i.test(r.tag)) return "tv";
    if (PLATFORMS.windows.pick(r.assets) || /^windows[-_]/i.test(r.tag)) return "windows";
    return "android";
  };

  const detectVisitor = () => {
    const ua = navigator.userAgent;
    if (/Android/i.test(ua) && /\b(TV|GoogleTV|AFT\w*|BRAVIA|SMART-TV|SmartTV|AndroidTV)\b/i.test(ua)) return "tv";
    if (/Android/i.test(ua)) return "android";
    if (/Windows/i.test(ua)) return "windows";
    return "other";
  };

  // ---------- helpers ----------
  const escapeHtml = (s) =>
    String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const fmtSize = (bytes) => (bytes >= 1048576 ? `${(bytes / 1048576).toFixed(1)} MB` : `${Math.round(bytes / 1024)} KB`);
  const fmtDate = (iso) => new Date(iso).toLocaleDateString(undefined, { year: "numeric", month: "short", day: "numeric" });
  const versionOf = (r) => {
    const build = r.tag.match(/^(?:windows|tv)[-_](\d+)$/i);
    return build ? `Build ${build[1]}` : r.tag.replace(/^v/, "");
  };
  const shaOf = (release, asset) => {
    if (asset && asset.digest && asset.digest.startsWith("sha256:")) return asset.digest.slice(7);
    const m = (release.body || "").match(/\b[a-f0-9]{64}\b/i);
    return m ? m[0].toLowerCase() : null;
  };

  // Tiny, safe Markdown subset for release notes: headings, bullets, bold, code, links.
  const inline = (s) =>
    escapeHtml(s)
      .replace(/`([^`]+)`/g, "<code>$1</code>")
      .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
      .replace(/\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)/g, '<a href="$2" rel="noopener">$1</a>')
      .replace(/(^|[\s(])(https?:\/\/[^\s<)]+)/g, (m, pre, url) => `${pre}<a href="${url}" rel="noopener">${url.replace(/^https?:\/\/(www\.)?github\.com\//, "")}</a>`);

  const renderNotes = (md) => {
    // Drop the machine-written checksum line; it is shown separately.
    md = (md || "").replace(/<!--[\s\S]*?-->/g, "").replace(/^.*SHA-256.*$/gim, "").trim();
    if (!md) return '<p class="muted">No notes for this version.</p>';
    let html = "", inList = false;
    for (const raw of md.split(/\r?\n/)) {
      const line = raw.trimEnd();
      if (/^\s*(-{3,}|\*{3,})\s*$/.test(line)) continue; // horizontal rules
      const bullet = line.match(/^\s*[-*]\s+(.*)/);
      if (bullet) {
        if (!inList) { html += "<ul>"; inList = true; }
        html += `<li>${inline(bullet[1])}</li>`;
        continue;
      }
      if (inList) { html += "</ul>"; inList = false; }
      const head = line.match(/^#{1,6}\s+(.*)/);
      if (head) html += `<h4>${inline(head[1])}</h4>`;
      else if (line.trim()) html += `<p>${inline(line)}</p>`;
    }
    if (inList) html += "</ul>";
    return html;
  };

  // ---------- data ----------
  async function loadReleases() {
    try {
      const cached = JSON.parse(localStorage.getItem(CACHE_KEY) || "null");
      if (cached && Date.now() - cached.at < CACHE_MS) return cached.data;
    } catch (_) { /* storage blocked: just fetch */ }

    const res = await fetch(API, { headers: { Accept: "application/vnd.github+json" } });
    if (!res.ok) throw new Error(`GitHub API ${res.status}`);
    const data = (await res.json())
      .filter((r) => !r.draft)
      .map((r) => ({
        tag: r.tag_name,
        name: r.name || r.tag_name,
        url: r.html_url,
        date: r.published_at,
        pre: r.prerelease,
        body: r.body,
        assets: r.assets.map((a) => ({ name: a.name, size: a.size, url: a.browser_download_url, digest: a.digest })),
      }));
    try { localStorage.setItem(CACHE_KEY, JSON.stringify({ at: Date.now(), data })); } catch (_) {}
    return data;
  }

  // Newest release per platform that actually has a download. Android prefers a stable release
  // over a beta; Windows and TV builds are published as pre-releases, so any will do.
  function latestPerPlatform(releases) {
    const out = {};
    for (const key of Object.keys(PLATFORMS)) {
      const p = PLATFORMS[key];
      const candidates = releases.filter((r) => platformOfRelease(r) === key && p.pick(r.assets));
      const release = key === "android" ? candidates.find((r) => !r.pre) || candidates[0] : candidates[0];
      if (release) out[key] = { release, asset: p.pick(release.assets), alt: p.alt && p.alt(release.assets) };
    }
    return out;
  }

  // ---------- render ----------
  function renderPlatformCards(latest) {
    for (const card of $$("[data-platform]")) {
      const key = card.dataset.platform;
      const info = latest[key];
      const meta = $("[data-dl-meta]", card);
      if (!info) {
        if (key !== "tv") {
          meta.textContent = "The first release is on its way. Follow the updates below to hear when it's out.";
          $("[data-dl-label]", card).textContent = "Coming soon. Get notified";
          const btn = $("[data-dl]", card);
          btn.href = "#updates";
          btn.classList.replace("btn-primary", "btn-secondary");
        }
        continue; // the TV card's coming-soon text is already in the HTML
      }
      const { release, asset, alt } = info;
      const btn = $("[data-dl]", card);
      btn.href = asset.url;
      btn.setAttribute("download", "");
      btn.classList.replace("btn-secondary", "btn-primary");
      $("[data-dl-label]", card).textContent = key === "windows" ? "Download for Windows (64-bit)" : PLATFORMS[key].button;
      meta.textContent = `${versionOf(release)} · ${fmtDate(release.date)} · ${fmtSize(asset.size)}`;
      if (alt) {
        const p = $("[data-dl-alt]", card);
        p.innerHTML = `On a Snapdragon / ARM laptop? <a class="link" href="${escapeHtml(alt.url)}" download>Get the ARM64 version (${fmtSize(alt.size)})</a>`;
        p.hidden = false;
      }
      const sha = shaOf(release, asset);
      if (sha) {
        const d = $("[data-dl-sha]", card);
        $("code", d).textContent = sha;
        d.hidden = false;
      }
    }
  }

  async function isArmWindows() {
    try {
      const h = await navigator.userAgentData.getHighEntropyValues(["architecture"]);
      return h.architecture === "arm";
    } catch (_) { return false; }
  }

  async function renderHero(latest) {
    const visitor = detectVisitor();
    // Visitors on a Mac, iPhone or Linux get whichever platform has a build, Android first.
    const key = PLATFORMS[visitor] ? visitor : ["android", "windows", "tv"].find((k) => latest[k]) || "android";
    const info = latest[key];
    const label = $("[data-hero-label]");
    const btn = $("[data-hero-download]");
    const hint = $("[data-hero-hint]");
    $("[data-hero-needs]").textContent = PLATFORMS[key].needs;

    if (!info) {
      label.textContent = `${PLATFORMS[key].name}: coming soon`;
      btn.href = "#downloads";
      $("[data-hero-version]").textContent = "Coming soon";
      return;
    }

    let asset = info.asset;
    if (key === "windows" && info.alt && (await isArmWindows())) asset = info.alt;
    btn.href = asset.url;
    btn.setAttribute("download", "");
    label.textContent = `Download for ${PLATFORMS[key].name}`;
    $("[data-hero-version]").textContent = versionOf(info.release);
    $("[data-hero-date]").textContent = fmtDate(info.release.date);
    $("[data-hero-size]").textContent = fmtSize(asset.size);

    if (visitor === "other") {
      hint.textContent = "Rehla runs on Android phones, Android TV and Windows PCs. Pick the one you want below, or open this page on that device.";
      hint.hidden = false;
    }
  }

  function renderChangelog(releases) {
    const box = $("[data-changelog]");
    const shown = releases.filter((r) => r.assets.length).slice(0, 6);
    if (!shown.length) {
      box.innerHTML = `<div class="empty">No releases yet. The first one is on its way. <a class="link" href="#updates">Follow along</a> to hear when it's out.</div>`;
      return;
    }
    const newest = {};
    box.innerHTML = shown
      .map((r) => {
        const key = platformOfRelease(r);
        const asset = PLATFORMS[key].pick(r.assets);
        const isNewest = asset && !newest[key] && (newest[key] = true);
        const badges =
          `<span class="badge plat">${PLATFORMS[key].name}</span>` +
          (isNewest ? '<span class="badge">Latest</span>' : "") +
          (key === "android" && r.pre ? '<span class="badge pre">Beta</span>' : "");
        return `<article class="release">
          <header>
            <h3>${escapeHtml(r.name)}</h3>
            ${badges}
            <time datetime="${escapeHtml(r.date || "")}">${r.date ? fmtDate(r.date) : ""}</time>
            ${asset ? `<a class="get" href="${escapeHtml(asset.url)}" download>Download (${fmtSize(asset.size)})</a>` : `<a class="get" href="${escapeHtml(r.url)}" rel="noopener">View on GitHub</a>`}
          </header>
          <div class="notes">${renderNotes(r.body)}</div>
        </article>`;
      })
      .join("");
  }

  function renderError() {
    $("[data-hero-version]").textContent = "See GitHub";
    $("[data-hero-label]").textContent = "Download";
    $("[data-hero-download]").href = RELEASES;
    $$("[data-platform] [data-dl-meta]").forEach((m) => (m.innerHTML = `Couldn't check the latest version. <a class="link" href="${RELEASES}" rel="noopener">See all downloads on GitHub</a>.`));
    $$("[data-platform]:not([data-platform=tv]) [data-dl]").forEach((a) => (a.href = RELEASES));
    $("[data-changelog]").innerHTML =
      `<div class="empty">Couldn't load release notes right now. <a class="link" href="${RELEASES}" rel="noopener">See them on GitHub</a>.</div>`;
  }

  // ---------- UI bits ----------
  const toast = (msg) => {
    const t = $("[data-toast]");
    t.textContent = msg;
    t.classList.add("show");
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => t.classList.remove("show"), 1800);
  };

  $$("[data-copy]").forEach((btn) =>
    btn.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(btn.dataset.copy);
        toast("Link copied");
      } catch (_) {
        prompt("Copy this link:", btn.dataset.copy);
      }
    })
  );

  // Install instructions: one tab per platform, opened on the visitor's own.
  const tabs = $$("[data-tab]");
  const showTab = (key) => {
    tabs.forEach((t) => t.setAttribute("aria-selected", String(t.dataset.tab === key)));
    $$("[data-panel]").forEach((p) => (p.hidden = p.dataset.panel !== key));
  };
  tabs.forEach((t) => t.addEventListener("click", () => showTab(t.dataset.tab)));
  if (tabs.length) showTab(PLATFORMS[detectVisitor()] ? detectVisitor() : "android");

  const nav = $(".nav");
  const onScroll = () => nav.classList.toggle("scrolled", scrollY > 8);
  addEventListener("scroll", onScroll, { passive: true });
  onScroll();

  loadReleases()
    .then((releases) => {
      const latest = latestPerPlatform(releases);
      renderPlatformCards(latest);
      renderHero(latest);
      renderChangelog(releases);
    })
    .catch(renderError);
})();
