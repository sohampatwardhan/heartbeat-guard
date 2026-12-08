---
name: build-slides
description: Use when building or checking the Beamer slide decks in slides/. Covers the xelatex build, the shared design system it pulls in, and how to check the layout.
---

# Build the slides

- Source: `slides/*.tex` (Beamer, 16:9, xelatex), one file per deck. Diagram PDFs and PNGs live in `slides/diagrams/` and are committed.
- PowerPoint: `slides/pptx/<deck>.js` builds `slides/<deck>.pptx` on the design system's layouts (`make pptx`). Fill placeholders by name and do not set position, size or color on them. Keep it in step with the `.tex` of the same name. A LibreOffice render lacks the fonts and shows a serif fallback, which is expected.
- Build: `make slides` (runs `latexmk -xelatex` in `slides/`). Clean up with `make clean`.
- Design system: colors, fonts and the Beamer style come from the shared design system, fetched at the commit in `design-system.lock` into `slides/.design-system/` (git-ignored) by `make slides`. The deck loads it with `\def\DSroot{.design-system/design-system/}` and `\usepackage{\DSroot dist/sohampatwardhan-beamer}`. Use its color names (`navy`, `navylight`, `paper`, `gold`, `orange`, `panel`) and `\DStitleframe`; do not redefine them in the deck, and do not copy fonts or colors into this repo. To work against a local clone while editing the design system: `DESIGN_SYSTEM_DIR=~/GitRepos/sohampatwardhan bash scripts/fetch-design-system.sh`.
- Look: navy title slide, off-white content slides with a navy title bar and gold stripe, orange bullets, Space Grotesk titles and Inter body text. Diagrams sit on a light gray panel (color `panel`) in navy; the PowerPoint Diagram layout has the same panel.
- After a build, look for `Overfull` warnings in the log and render pages to PNG (`pdftoppm -r 60 -png`) to check the layout.
- Keep slide text plain and in the author's voice: American English, American dates (December 8, 2026), IEEE references.
- Do not commit LaTeX build files (`.aux`, `.nav`, `.snm`, `.xdv`, `.log`). The final PDF is committed.
