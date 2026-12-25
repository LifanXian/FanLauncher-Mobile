// Shim supaya kode Electron PC tetap jalan mulus di Android WebView
(function () {
  const NEWS_URL =
    "https://raw.githubusercontent.com/LifanXian/FanLauncher/main/data/news.json";

  // Jika bukan di Electron, siapkan electronAPI palsu yang aman
  if (!window.electronAPI) {
    window.electronAPI = {
      platform: "android",
      getPlatform: () => "android",
      openExternal: (url) => {
        if (window.AndroidBridge && window.AndroidBridge.openExternal) {
          window.AndroidBridge.openExternal(url);
        } else {
          window.open(url, "_blank");
        }
      },
      fetchNews: async () => {
        const res = await fetch(`${NEWS_URL}?t=${Date.now()}`);
        if (!res.ok) throw new Error("HTTP " + res.status);
        return await res.json();
      },
      // Fungsi dummy agar tidak throw TypeError di HP
      getServers: async () => [],
      pingServer: async () => null,
      launchGame: async () => {
        if (window.AndroidBridge?.showToast) {
          window.AndroidBridge.showToast("Fitur Launch GTA SA-MP sedang disiapkan");
        }
      },
      selectFolder: async () => null,
      checkUpdate: async () => null,
      getAppVersion: async () => "1.0.0-mobile",
    };
  }

  // Fallback otomatis: jika container berita masih kosong setelah 1.5 detik,
  // langsung render dari raw.githubusercontent.com
  window.addEventListener("DOMContentLoaded", () => {
    setTimeout(async () => {
      try {
        const newsList =
          document.querySelector("#news-list, .news-list, .news-grid, #news-container");
        if (!newsList || newsList.children.length > 0) return;

        const res = await fetch(`${NEWS_URL}?t=${Date.now()}`);
        const data = await res.json();
        const items = data.items || [];

        if (!items.length) {
          newsList.innerHTML = `<p style="color:#9ba3b4;padding:12px;">Belum ada berita.</p>`;
          return;
        }

        newsList.innerHTML = items
          .map(
            (item) => `
          <article class="mobile-news-card">
            ${
              item.image
                ? `<img src="${item.image}" alt="${item.title || ""}" loading="lazy" onerror="this.style.display='none'" />`
                : ""
            }
            <div class="mobile-news-body">
              <div class="mobile-news-meta">
                <span>${(item.category || "INFO").toUpperCase()}</span>
                <span>${item.date || ""}</span>
              </div>
              <h3>${item.title || ""}</h3>
              <p>${item.summary || ""}</p>
              ${
                item.url
                  ? `<a href="${item.url}" class="mobile-news-btn">${item.urlLabel || "Buka"}</a>`
                  : ""
              }
            </div>
          </article>
        `
          )
          .join("");
      } catch (err) {
        console.error("Gagal load fallback berita:", err);
      }
    }, 1500);
  });
})();