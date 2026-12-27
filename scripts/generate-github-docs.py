#!/usr/bin/env python3
"""Generate the GitHub Pages HTML documents from the maintained Markdown sources."""

from pathlib import Path

import markdown


ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"

STYLE = """
  body { font-family: -apple-system, "Segoe UI", Roboto, Arial, sans-serif; line-height: 1.6; color: #222; max-width: 900px; margin: 0 auto; padding: 24px 16px; background: #fafafa; }
  h1 { font-size: 1.8em; border-bottom: 2px solid #4CAF50; padding-bottom: 8px; color: #1b5e20; }
  h2 { font-size: 1.35em; margin-top: 1.6em; color: #1b5e20; }
  h3 { color: #2e7d32; }
  a { color: #2e7d32; text-decoration: none; }
  a:hover { text-decoration: underline; }
  .nav { margin-bottom: 20px; }
  .languages { margin: 12px 0 24px; }
  .languages a { display: inline-block; background: #e8f5e9; border-radius: 16px; padding: 6px 14px; margin-right: 8px; }
  .note { background: #f1f8e9; border-left: 4px solid #4CAF50; padding: 10px 14px; border-radius: 4px; }
  table { border-collapse: collapse; width: 100%; margin: 16px 0; font-size: 0.92em; }
  th, td { border: 1px solid #d7ded7; padding: 8px; text-align: left; vertical-align: top; }
  th { background: #e8f5e9; }
  code { background: #eef1ee; padding: 2px 4px; border-radius: 3px; overflow-wrap: anywhere; }
  pre { background: #eef1ee; padding: 12px; overflow-x: auto; border-radius: 4px; }
  pre code { padding: 0; }
  section + section { border-top: 1px solid #d7ded7; margin-top: 32px; padding-top: 16px; }
"""


def render_markdown(source: str) -> str:
    return markdown.markdown(source, extensions=["tables", "fenced_code", "sane_lists"])


def page(title: str, language: str, body: str, nav_prefix: str = "") -> str:
    return f"""<!DOCTYPE html>
<html lang="{language}">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>{title} – JAEC</title>
<style>{STYLE}</style>
</head>
<body>
<nav class="nav"><a href="{nav_prefix}index.html">← JAEC Startseite / Home</a></nav>
{body}
</body>
</html>
"""


def cybersecurity_section(source: str, opening: str, closing: str) -> str:
    return source.split(opening, 1)[1].split(closing, 1)[0].strip()


def main() -> None:
    cybersecurity = (ROOT / "cybersecurity.md").read_text(encoding="utf-8")
    features = (ROOT / "FEATURES.md").read_text(encoding="utf-8")
    features_de = (ROOT / "FEATURES_DE.md").read_text(encoding="utf-8")
    german = cybersecurity_section(cybersecurity, "<de-DE>", "</de-DE>")
    english = cybersecurity_section(cybersecurity, "<en-GB>", "</en-GB>")

    # Keep the original combined pages for existing bookmarks and links.
    cybersecurity_body = f"""
<div class="languages"><a href="#de">Deutsch</a><a href="#en">English</a></div>
<section id="de" lang="de">
{render_markdown(german)}
</section>
<section id="en" lang="en">
{render_markdown(english)}
</section>
"""
    (DOCS / "cybersecurity.html").write_text(
        page("Cybersicherheit / Cybersecurity", "de", cybersecurity_body),
        encoding="utf-8",
    )

    features_body = f"""
<section lang="en">
{render_markdown(features)}
</section>
"""
    (DOCS / "features.html").write_text(
        page("Features", "en", features_body),
        encoding="utf-8",
    )

    # The app uses these language-specific pages like the legal documents.
    localized = {
        "de": {
            "cybersecurity": ("Cybersicherheit", german),
            "features": ("Feature-Liste", features_de),
        },
        "en": {
            "cybersecurity": ("Cybersecurity", english),
            "features": ("Features", features),
        },
    }
    for language, documents in localized.items():
        directory = DOCS / language
        directory.mkdir(parents=True, exist_ok=True)
        for name, (title, source) in documents.items():
            body = f"""
<section lang="{language}">
{render_markdown(source)}
</section>
"""
            (directory / f"{name}.html").write_text(
                page(title, language, body, nav_prefix="../"),
                encoding="utf-8",
            )
    print("Generated combined and language-specific GitHub HTML documents")


if __name__ == "__main__":
    main()
