# Heartbeat Guard

A heartbeat check for a home energy monitoring and control system, built on the CDA (Python), GDA (Java) and Ubidots stack from *Programming the Internet of Things*.

A simulated energy device (the CDA) sends power readings and a heartbeat over MQTT. The gateway (the GDA) checks the heartbeats for gaps, repeats and long silences, shows the device's health in Ubidots, and sends a control command back when something looks wrong. A demo-only attack script replays and drops messages to show the checks working.

**Status:** proposal stage. The final project is due December 18, 2026.

## Repository

| Path | What it holds |
| --- | --- |
| `slides/` | Beamer slides for the proposal review, plus `diagrams/` (Mermaid sources and rendered PDFs) |
| `.github/workflows/` | CI that builds the slides |
| `AGENTS.md`, `CLAUDE.md` | Instructions for AI coding agents |
| `.claude/skills/` | Repo-scoped agent skills (building slides, rendering diagrams) |

## Build the slides

Needs a TeX Live install with `xelatex` and `latexmk`.

```bash
make slides
```

The deck uses the Inter font if it is installed and falls back to the default font otherwise.

## License

MIT. See [LICENSE](LICENSE).

## Course

TELE 6530 Connected Devices, Northeastern University. Course exercise code lives in separate repositories.
