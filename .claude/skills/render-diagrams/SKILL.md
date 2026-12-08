---
name: render-diagrams
description: Use when editing the Mermaid diagrams in slides/diagrams/ (or adding new ones). Authoring, validating and rendering them to PDF for Beamer.
---

# Render the diagrams

- Sources are `slides/diagrams/*.mmd`; the slides include the rendered `.pdf` next to each one.
- Validate first with the global `mermaid` skill (its `scripts/check.sh <file>`), then render with `make diagrams` (needs `mmdc`).
- `slides/diagrams/mermaid-config.json` holds the navy theme. `make diagrams` passes it with `-c`; do the same when rendering by hand.
- `mmdc` already crops the PDF to the diagram. Do not pass `-f` or `--pdfFit`; they do not exist in the installed version.
- Very wide diagrams come out with tiny text on a slide. The system block diagram is drawn natively in TikZ inside `proposal-review.tex` for that reason.
- The block diagram must show the CDA, GDA, the cloud service, and the protocol on every link (MQTT).
