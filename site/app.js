// Rehla landing page: fills in the download button and changelog from GitHub Releases.
// Without JavaScript (or if the API is unreachable) every download link still points at
// the latest release, so the page never strands a visitor.
(() => {
  const REPO = "hussaininumair-alt/rehla";
  const API = `https://api.github.com/repos/${REPO}/releases?per_page=15`;
  const RELEASES = `https://github.com/${REPO}/releases`;
  const CACHE_KEY = "rehla-releases-v1";
  const CACHE_MS = 10 * 60 * 1000; // stay well inside GitHub's 60 requests/hour for anonymous visitors

  const $ = (sel) => document.querySelector(sel);
  const $$ = (sel) => document.querySelectorAll(sel);

  // ---------- helpers ----------
  const escapeHtml = (s) =>
    s.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));

  const fmtSize = (bytes) => (bytes >= 1048576 ? `${(bytes / 1048576).toFixed(1)} MB` : `${Math.round(bytes / 1024)} KB`);

  const fmtDate = (iso) =>
    new Date(iso).toLocaleDateString(undefined, { year: "numeric", month: "short", day: "numeric" });

  const apkOf = (release) =>
    release.assets.find((a) => a.name === "Rehla.apk") || release.assets.find((a) => a.name.endsWith(".apk"));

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
    // Drop the machine-written checksum block; it is shown separately.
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

  // ---------- render ----------
  function renderLatest(releases) {
    const withApk = releases.filter((r) => apkOf(r));
    const latest = withApk.find((r) => !r.pre) || withApk[0];

    if (!latest) {
      $("[data-version]").textContent = "Coming soon";
      $$("[data-download-label]").forEach((el) => (el.textContent = "First release coming soon"));
      $$("[data-download]").forEach((a) => (a.href = "#updates"));
      return;
    }

    const apk = apkOf(latest);
    $$("[data-download]").forEach((a) => {
      a.href = apk.url;
      a.setAttribute("download", "");
    });
    $("[data-download-label]").textContent = `Download APK · ${latest.tag}`;
    $("[data-version]").textContent = latest.tag.replace(/^v/, "") + (latest.pre ? " (beta)" : "");
    $("[data-date]").textContent = fmtDate(latest.date);
    $("[data-size]").textContent = fmtSize(apk.size);

    const sha = shaOf(latest, apk);
    if (sha) {
      $("[data-sha]").textContent = sha;
      $("[data-checksum]").hidden = false;
    }
  }

  function renderChangelog(releases) {
    const box = $("[data-changelog]");
    if (!releases.length) {
      box.innerHTML = `<div class="empty">No releases yet. The first one is on its way. <a class="link" href="#updates">Follow along</a> to hear when it's out.</div>`;
      return;
    }
    const latestStable = releases.find((r) => !r.pre && apkOf(r));
    box.innerHTML = releases
      .slice(0, 6)
      .map((r) => {
        const apk = apkOf(r);
        const badge = r === latestStable ? '<span class="badge">Latest</span>' : r.pre ? '<span class="badge pre">Beta</span>' : "";
        return `<article class="release">
          <header>
            <h3>${escapeHtml(r.name)}</h3>
            ${badge}
            <time datetime="${escapeHtml(r.date || "")}">${r.date ? fmtDate(r.date) : ""}</time>
            ${apk ? `<a class="get" href="${escapeHtml(apk.url)}" download>Download ${escapeHtml(r.tag)} (${fmtSize(apk.size)})</a>` : ""}
          </header>
          <div class="notes">${renderNotes(r.body)}</div>
        </article>`;
      })
      .join("");
  }

  function renderError() {
    $("[data-version]").textContent = "See GitHub";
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

  const nav = $(".nav");
  const onScroll = () => nav.classList.toggle("scrolled", scrollY > 8);
  addEventListener("scroll", onScroll, { passive: true });
  onScroll();

  if (!/android/i.test(navigator.userAgent)) $("[data-device-hint]").hidden = false;

  loadReleases()
    .then((releases) => {
      renderLatest(releases);
      renderChangelog(releases);
    })
    .catch(renderError);
})();
