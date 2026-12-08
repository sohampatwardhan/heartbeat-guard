# PowerPoint template

A PowerPoint version of the Heartbeat Guard slide design, for decks that are easier to make in PowerPoint than in Beamer.

| File | What it is |
| --- | --- |
| `heartbeat-guard-template.potx` | The template. Open it in PowerPoint to start a new deck. |
| `heartbeat-guard-template-sample.pptx` | One slide per layout, to check the design at a glance. |
| `build-template.js`, `finish-template.py` | Scripts that generate both files. |

## Design

- Colors (theme): navy `#0B1F4B`, off-white `#F7F8FB`, lighter navy `#16316E`, gold `#FFB400`, orange `#FF7A1A`.
- Fonts (theme): Space Grotesk for titles, Inter for body text. Install both before using the template, or PowerPoint will substitute other fonts. The font files are in `../fonts/`.
- Content slides: off-white background, navy text, full-width navy title bar with a gold stripe, orange bullets.
- Title, section and closing slides: navy background with white text and a gold subtitle.

## Layouts

Title, Section, Title Only, Title and Body, Two Columns, Diagram (a navy panel for diagrams, so they look the same on a light slide), Closing.

## Rebuild

Needs Node with `pptxgenjs` and Python 3. `PPTX_SKILL_DIR` points at the folder that holds the `apply_theme.js` helper.

```bash
NODE_PATH=<folder with node_modules> PPTX_SKILL_DIR=<skill folder> node build-template.js
python3 finish-template.py
```

## Known limits

- The rendering check was done in LibreOffice, which does not have Space Grotesk or Inter loaded here, so it shows a serif fallback font. In PowerPoint with the fonts installed, the text will use the real fonts and may wrap slightly differently.
- The diagram panel has square corners.
