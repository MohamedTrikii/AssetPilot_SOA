"""Export PDF du rapport (US-034).

    py -m pip install markdown           # une seule fois
    py scripts/rapport/rapport-pdf.py    # docs/rapport/RAPPORT.md -> docs/rapport/RAPPORT.pdf
    py scripts/rapport/rapport-pdf.py docs/soutenance/CAPTURES.md   # -> docs/soutenance/CAPTURES.pdf

Le Markdown est converti en HTML (mise en page A4), puis imprimé en PDF par Chrome ou Edge sans interface.
"""
import pathlib, re, shutil, subprocess, sys, tempfile
import markdown

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = (ROOT / sys.argv[1]).resolve() if len(sys.argv) > 1 else ROOT / "docs" / "rapport" / "RAPPORT.md"
OUT = SRC.with_suffix(".pdf")
css = """
@page { size: A4; margin: 14mm 15mm; }
body { font-family: 'Segoe UI', Calibri, sans-serif; font-size: 10pt; line-height: 1.35; color: #111; }
h1 { font-size: 20pt; margin: 0 0 6pt; } h2 { font-size: 14pt; margin: 14pt 0 6pt; border-bottom: 1px solid #ccc; }
h3 { font-size: 11.5pt; margin: 10pt 0 4pt; }
table { border-collapse: collapse; width: 100%; font-size: 9pt; margin: 6pt 0; page-break-inside: auto; }
th, td { border: 1px solid #bbb; padding: 3pt 5pt; vertical-align: top; } th { background: #f0f0f0; }
code { font-family: Consolas, monospace; font-size: 9pt; } pre { font-size: 7.5pt; line-height: 1.15; background: #f7f7f7; padding: 5pt; overflow: hidden; white-space: pre-wrap; word-break: break-all; }
img { max-width: 100%; max-height: 58mm; display: block; margin: 4pt auto; }
blockquote { color: #444; border-left: 3px solid #ccc; margin: 6pt 0; padding-left: 8pt; }
hr { border: 0; border-top: 1px solid #ddd; }
img.fig, img.fig-medium, img.fig-small { max-height: none; border: 1px solid #ccc; }
img.fig { width: 80%; } img.fig-medium { width: 50%; } img.fig-small { width: 40%; }
img + em, p:has(> img) + p > em:only-child { font-size: 9pt; }
.cover { height: 262mm; display: flex; flex-direction: column; justify-content: space-between; text-align: center;
         break-after: page; border: 2px solid #1f3a5f; padding: 18mm 12mm; box-sizing: border-box; }
.cover p { margin: 2pt 0; } .cover img.cover-logo { width: 60mm; max-height: none; margin: 0 auto 6pt; }
.cover-school { font-size: 13pt; font-weight: 600; color: #1f3a5f; margin-bottom: 12pt !important; } .cover-top { font-size: 12pt; } .cover-module { font-size: 14pt; font-weight: 600; }
.cover-kind { font-size: 13pt; letter-spacing: 3pt; text-transform: uppercase; color: #1f3a5f; }
.cover h1 { font-size: 40pt; margin: 6pt 0 10pt; color: #1f3a5f; border: 0; }
.cover-subtitle { font-size: 14pt; line-height: 1.4; }
.cover-people { font-size: 12pt; } .cover-label { font-size: 10pt; text-transform: uppercase; letter-spacing: 1.5pt; color: #555; margin-top: 10pt !important; }
.cover-bottom { font-size: 10pt; color: #333; }
.figure { break-inside: avoid; page-break-inside: avoid; }
h2, h3, h4 { break-after: avoid; page-break-after: avoid; }
"""

FIGURE = re.compile(r"(<p>\s*<img[^>]*>\s*</p>|<div[^>]*>(?:(?!</div>).)*?<img(?:(?!</div>).)*?</div>)\s*(<p><em>Figure.*?</em></p>)", re.S)

BROWSERS = [
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    "google-chrome", "chromium", "chromium-browser", "microsoft-edge",
]


def main() -> None:
    body = markdown.markdown(SRC.read_text(encoding="utf-8"), extensions=["tables", "fenced_code", "toc", "sane_lists", "md_in_html"])
    # Une image et sa légende « Figure … » restent sur la même page
    body = FIGURE.sub(r'<div class="figure">\1\2</div>', body)
    body = re.sub(r"<p>(\s*<img[^>]*>\s*<em>Figure)", r'<p class="figure">\1', body)
    html = f"<!DOCTYPE html><html lang='fr'><head><meta charset='utf-8'><style>{css}</style></head><body>{body}</body></html>"
    browser = next((b for b in BROWSERS if pathlib.Path(b).exists() or shutil.which(b)), None)
    if browser is None:
        sys.exit("Chrome ou Edge introuvable")
    # Le fichier HTML est écrit à côté du rapport pour que les chemins des captures restent valides
    with tempfile.NamedTemporaryFile("w", suffix=".html", dir=SRC.parent, delete=False, encoding="utf-8") as tmp:
        tmp.write(html)
    # Profil à part : sinon Chrome headless peut rester bloqué quand le Chrome de l'utilisateur est ouvert
    profile = tempfile.mkdtemp(prefix="rapport-pdf-")
    try:
        subprocess.run([browser, "--headless=new", "--disable-gpu", "--no-pdf-header-footer",
                        f"--user-data-dir={profile}", f"--print-to-pdf={OUT}", pathlib.Path(tmp.name).as_uri()],
                       check=True, capture_output=True, timeout=120)
    finally:
        pathlib.Path(tmp.name).unlink()
        shutil.rmtree(profile, ignore_errors=True)
    print(f"PDF écrit : {OUT}")


if __name__ == "__main__":
    main()
