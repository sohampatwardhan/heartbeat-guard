---
name: render-diagrams
description: Use when editing the Mermaid diagrams in slides/diagrams/ (or adding new ones). Authoring, validating and rendering them to PDF for Beamer.
---

# Render the diagrams

- Sources are `slides/diagrams/*.mmd`; the slides include the rendered `.pdf` next to each one.
- Validate first with the global `mermaid` skill (its `scripts/check.sh <file>`), then render with `make diagrams` (needs `mmdc`). It writes a `.pdf` (Beamer) and a `.png` (PowerPoint) next to each source.
- The light Mermaid theme (navy lines and text on a light gray panel) comes from the shared design system (`slides/.design-system/design-system/diagrams/mermaid-config.json`, fetched by `make diagrams`). `make diagrams` passes it with `-c` and `-b "#E4E7ED"`; do the same when rendering by hand. The light gray background is baked into the PDF (Beamer); the PNG for PowerPoint is transparent (`-b transparent`) and sits on the Diagram layout's gray panel, so the two match exactly. Do not keep a copy of the theme here.
- Keep sequence-diagram notes short, or span them over two actors (`Note over G,U`); long single-actor notes get clipped.
- `mmdc` already crops the PDF to the diagram. Do not pass `-f` or `--pdfFit`; they do not exist in the installed version.
- Very wide diagrams come out with tiny text on a slide. The system block diagram is drawn natively in TikZ inside `proposal-review.tex` for that reason.
- The block diagram must show the CDA, GDA, the cloud service, and the protocol on every link (MQTT).
