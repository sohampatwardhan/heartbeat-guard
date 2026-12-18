# Heartbeat Guard

A heartbeat check for a home energy monitoring and control system, built on the CDA (Python), GDA (Java) and Ubidots stack from *Programming the Internet of Things*.

A simulated energy device (the CDA) sends power readings and a heartbeat over MQTT. The gateway (the GDA) checks the heartbeats for gaps, repeats and long silences, shows the device's health in Ubidots, and sends a control command back when something looks wrong. A demo-only attack script replays and drops messages to show the checks working.

**Status:** proposal stage. The final project is due December 18, 2026.

This is a monorepo. It will hold the CDA (Python) and GDA (Java) implementations, the attack script, the docs and the slides, so the whole project builds and is reviewed in one place.

## Repository

| Path | What it holds |
| --- | --- |
| `cda/` | CDA, the Python constrained device application |
| `gda/` | GDA, the Java gateway device application |
| `attack/` (planned) | Demo-only attack script (replay, drop, block) |
| `docs/labmodule12/` | Lab Module 12 proposal, final write-up, requirement checklists and demo evidence |
| `slides/` | All the decks: Beamer sources (`<deck>.tex`) and PowerPoint builders (`pptx/<deck>.js`), plus `diagrams/` (Mermaid sources with PDF and PNG renders). Today that is the proposal review. The final presentation goes here too. |
| `design-system.lock`, `scripts/` | Pinned version of the shared design system and the script that fetches it |
| `.github/workflows/` | CI, one workflow per component, each limited to its own folder |
| `AGENTS.md`, `CLAUDE.md` | Instructions for AI coding agents |
| `.claude/skills/` | Repo-scoped agent skills (building slides, rendering diagrams) |

## Build the slides

Beamer needs a TeX Live install with `xelatex` and `latexmk`. PowerPoint needs Node 20 or newer and Python 3.

```bash
make slides   # every slides/*.tex to PDF
make pptx     # every slides/pptx/*.js to slides/<deck>.pptx
```

The PowerPoint decks use the same layouts as the PowerPoint template in the design system, so they match the Beamer decks.

The look comes from my [design system](https://github.com/sohampatwardhan/sohampatwardhan/tree/main/design-system) (colors, fonts, a PowerPoint template). `make slides` fetches it at the commit pinned in `design-system.lock`, so nothing is copied into this repo. To move to a newer version, change the commit in that file on purpose.

## License

MIT. See [LICENSE](LICENSE).

## Course

TELE 6530 Connected Devices, Northeastern University. Course exercise code lives in separate repositories.
