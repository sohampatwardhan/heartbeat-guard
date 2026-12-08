---
name: build-slides
description: Use when building or checking the Beamer slide decks in slides/. Covers the xelatex build, the Inter font fallback, and how to check the layout.
---

# Build the slides

- Source: `slides/*.tex` (Beamer, 16:9, xelatex). Diagram PDFs live in `slides/diagrams/` and are committed.
- Build: `make slides` (runs `latexmk -xelatex` in `slides/`). Clean up with `make clean`.
- Fonts: the deck uses Inter if installed and falls back to the default font, so CI builds without it. Do not make the build depend on a font that CI lacks.
- After a build, look for `Overfull` warnings in the log and render pages to PNG (`pdftoppm -r 60 -png`) to check the layout.
- Keep slide text plain and in the author's voice: American English, American dates (December 8, 2026), IEEE references.
- Do not commit LaTeX build files (`.aux`, `.nav`, `.snm`, `.xdv`, `.log`). The final PDF is committed.
