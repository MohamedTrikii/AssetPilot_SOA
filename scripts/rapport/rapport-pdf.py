"""Export PDF du rapport (US-034).

    py -m pip install markdown           # une seule fois
    py scripts/rapport/rapport-pdf.py    # docs/rapport/RAPPORT.md -> docs/rapport/RAPPORT.pdf
    py scripts/rapport/rapport-pdf.py docs/soutenance/CAPTURES.md   # -> docs/soutenance/CAPTURES.pdf

Le Markdown est converti en HTML (mise en page A4), puis imprimé en PDF par Chrome ou Edge sans interface.
"""
import pathlib, shutil, subprocess, sys, tempfile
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
img { max-width: 100%; max-height: 70mm; display: block; margin: 4pt auto; }
blockquote { color: #444; border-left: 3px solid #ccc; margin: 6pt 0; padding-left: 8pt; }
hr { border: 0; border-top: 1px solid #ddd; }
img.fig, img.fig-medium, img.fig-small { max-height: none; border: 1px solid #ccc; }
img.fig { width: 100%; } img.fig-medium { width: 50%; } img.fig-small { width: 40%; }
img + em, p:has(> img) + p > em:only-child { font-size: 9pt; }
"""

BROWSERS = [
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    "google-chrome", "chromium", "chromium-browser", "microsoft-edge",
]


def main() -> None:
    body = markdown.markdown(SRC.read_text(encoding="utf-8"), extensions=["tables", "fenced_code", "toc", "sane_lists", "md_in_html"])
    html = f"<!DOCTYPE html><html lang='fr'><head><meta charset='utf-8'><style>{css}</style></head><body>{body}</body></html>"
    browser = next((b for b in BROWSERS if pathlib.Path(b).exists() or shutil.which(b)), None)
    if browser is None:
        sys.exit("Chrome ou Edge introuvable")
    # Le fichier HTML est écrit à côté du rapport pour que les chemins des captures restent valides
    with tempfile.NamedTemporaryFile("w", suffix=".html", dir=SRC.parent, delete=False, encoding="utf-8") as tmp:
        tmp.write(html)
    try:
        subprocess.run([browser, "--headless=new", "--disable-gpu", "--no-pdf-header-footer",
                        f"--print-to-pdf={OUT}", pathlib.Path(tmp.name).as_uri()], check=True, capture_output=True)
    finally:
        pathlib.Path(tmp.name).unlink()
    print(f"PDF écrit : {OUT}")


if __name__ == "__main__":
    main()
