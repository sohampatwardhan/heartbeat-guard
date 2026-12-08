---
name: build-slides
description: Use when building or checking the Beamer slide decks in slides/. Covers the xelatex build, the bundled Space Grotesk font, and how to check the layout.
---

# Build the slides

- Source: `slides/*.tex` (Beamer, 16:9, xelatex). Diagram PDFs live in `slides/diagrams/` and are committed.
- Build: `make slides` (runs `latexmk -xelatex` in `slides/`). Clean up with `make clean`.
- Fonts: the deck uses Space Grotesk (the typeface of sohampatwardhan.github.io), loaded from `slides/fonts/` by path, so CI and other machines need no install. Keep `OFL.txt` next to the font files. Only Regular and Bold are bundled; italics are faked.
- After a build, look for `Overfull` warnings in the log and render pages to PNG (`pdftoppm -r 60 -png`) to check the layout.
- Keep slide text plain and in the author's voice: American English, American dates (December 8, 2026), IEEE references.
- Do not commit LaTeX build files (`.aux`, `.nav`, `.snm`, `.xdv`, `.log`). The final PDF is committed.
