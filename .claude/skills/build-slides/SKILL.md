---
name: build-slides
description: Use when building or checking the Beamer slide decks in slides/. Covers the xelatex build, the bundled fonts, and how to check the layout.
---

# Build the slides

- Source: `slides/*.tex` (Beamer, 16:9, xelatex). Diagram PDFs live in `slides/diagrams/` and are committed.
- Build: `make slides` (runs `latexmk -xelatex` in `slides/`). Clean up with `make clean`.
- Fonts: titles use Space Grotesk (the typeface of sohampatwardhan.github.io) and body text uses Inter. Both load from `slides/fonts/` by path, so CI and other machines need no install. Keep the two OFL license files next to the font files. Space Grotesk is for titles and heavy text only; do not use it for running body text.
- Colors: the title slide is navy with white text; content slides are off-white `#F7F8FB` with navy text, a full-width navy title bar and a gold stripe. Navy `#0B1F4B`, lighter navy `#16316E` (diagram box fills), gold `#FFB400` (stripe, box outlines, subtitle), orange `#FF7A1A` (bullets, the attack script). They are defined at the top of the `.tex` file; reuse them for new slides.
- Diagrams carry their own opaque navy background (a TikZ background panel, or `-b "#0B1F4B"` for Mermaid) so they look the same on light or dark slides.
- After a build, look for `Overfull` warnings in the log and render pages to PNG (`pdftoppm -r 60 -png`) to check the layout.
- Keep slide text plain and in the author's voice: American English, American dates (December 8, 2026), IEEE references.
- Do not commit LaTeX build files (`.aux`, `.nav`, `.snm`, `.xdv`, `.log`). The final PDF is committed.
