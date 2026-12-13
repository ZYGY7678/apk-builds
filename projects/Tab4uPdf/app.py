# -*- coding: utf-8 -*-
import json, os, re, threading, webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import quote
from playwright.sync_api import sync_playwright

BASE = "https://www.tab4u.com"
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "downloads")
PORT = 8765

S = {"running": False, "stop": False, "total": 0, "done": 0, "failed": 0, "log": []}

def log(msg):
    S["log"].append(msg)
    S["log"] = S["log"][-300:]

def safe(name):
    name = re.sub(r'[\\/:*?"<>|\r\n\t]+', " ", name).strip(" .")
    return name[:120] or "song"

def links(page, needle):
    items = page.eval_on_selector_all("a[href]", "els => els.map(e => [e.href, (e.textContent||'').trim()])")
    seen, res = set(), []
    for href, text in items:
        href = href.split("#")[0]
        if needle in href and href not in seen:
            seen.add(href)
            res.append((href, text))
    return res

def load(page, url):
    page.goto(url, wait_until="domcontentloaded", timeout=60000)
    page.wait_for_timeout(1500)

def collect_songs(page, artist_url):
    load(page, artist_url)
    # גלילה כדי לטעון רשימות ארוכות
    last = -1
    for _ in range(30):
        page.mouse.wheel(0, 6000)
        page.wait_for_timeout(400)
        n = len(links(page, "/tabs/songs/"))
        if n == last:
            break
        last = n
    return links(page, "/tabs/songs/")

def job(name, artist_url):
    S.update(running=True, stop=False, total=0, done=0, failed=0, log=[])
    try:
        with sync_playwright() as p:
            browser = p.chromium.launch(headless=True)
            ctx = browser.new_context(locale="he-IL", viewport={"width": 1280, "height": 900})
            page = ctx.new_page()

            if not artist_url:
                log("מחפש את הזמר: " + name)
                load(page, f"{BASE}/resultsSimple?tab=artists&q={quote(name)}")
                found = links(page, "/tabs/artists/")
                if not found:
                    log("לא נמצא זמר בחיפוש. אפשר להדביק קישור לדף הזמר בשדה השני.")
                    return
                artist_url, label = found[0]
                log("נמצא: " + (label or artist_url))

            log("טוען את רשימת השירים...")
            songs = collect_songs(page, artist_url)
            S["total"] = len(songs)
            if not songs:
                log("לא נמצאו שירים בדף הזמר.")
                return
            log(f"נמצאו {len(songs)} שירים")

            folder = os.path.join(OUT, safe(name))
            os.makedirs(folder, exist_ok=True)

            for i, (url, text) in enumerate(songs, 1):
                if S["stop"]:
                    log("נעצר ע\"י המשתמש")
                    break
                try:
                    load(page, url)
                    title = safe(re.sub(r"\s*[-|]\s*Tab4U.*$", "", page.title(), flags=re.I) or text)
                    path = os.path.join(folder, title + ".pdf")
                    k = 2
                    while os.path.exists(path):
                        path = os.path.join(folder, f"{title} ({k}).pdf"); k += 1
                    page.pdf(path=path, format="A4", print_background=True,
                             margin={"top": "12mm", "bottom": "12mm", "left": "10mm", "right": "10mm"})
                    S["done"] += 1
                    log(f"[{i}/{len(songs)}] נשמר: {title}")
                except Exception as e:
                    S["failed"] += 1
                    log(f"[{i}/{len(songs)}] נכשל: {text or url} ({e})")
                page.wait_for_timeout(1200)
            browser.close()
            log("סיום. הקבצים בתיקייה: " + folder)
    except Exception as e:
        log("שגיאה: " + str(e))
    finally:
        S["running"] = False

class H(BaseHTTPRequestHandler):
    def _send(self, code, body, ctype="application/json; charset=utf-8"):
        b = body if isinstance(body, bytes) else body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def do_GET(self):
        if self.path == "/status":
            return self._send(200, json.dumps(S, ensure_ascii=False))
        with open(os.path.join(HERE, "index.html"), "rb") as f:
            self._send(200, f.read(), "text/html; charset=utf-8")

    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0))
        data = json.loads(self.rfile.read(n) or b"{}")
        if self.path == "/start" and not S["running"]:
            name = (data.get("name") or "").strip()
            url = (data.get("url") or "").strip()
            if name or url:
                threading.Thread(target=job, args=(name or "זמר", url), daemon=True).start()
        elif self.path == "/stop":
            S["stop"] = True
        self._send(200, "{}")

    def log_message(self, *a):
        pass

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    url = f"http://localhost:{PORT}"
    print("פתוח ב:", url)
    webbrowser.open(url)
    ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()