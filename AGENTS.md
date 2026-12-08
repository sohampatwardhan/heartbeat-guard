# AGENTS.md

Instructions for AI coding agents working in this repository.

## Project overview

**Heartbeat Guard** is a heartbeat and liveness check for a home energy monitoring and control system. It is the semester project for TELE 6530 Connected Devices at Northeastern University, and it builds on the course CDA, GDA and Ubidots integration from *Programming the Internet of Things* (A. King).

- A simulated energy device (the CDA, Python) sends power readings and a heartbeat over MQTT: device id, sequence number, last sequence number, time.
- The gateway (the GDA, Java) checks the heartbeats for gaps, repeats (possible replay) and long silences. A few misses are tolerated, because normal packet loss happens.
- Device health is one of OK, SUSPECT or ALERT. State and readings go to Ubidots over MQTT. On ALERT the GDA sends a control command so the emulated actuator (HVAC or LED) goes to a safe state.
- A demo-only attack script replays, drops or blocks messages to show the checks working.
- Stretch goal: a hash chain over the heartbeats (Proof of Aliveness).

Deadlines: final project and presentation due **December 18, 2026**. The proposal lives in the course docs repo (`book-exercise-docs`, `labmodule12/README-PROJECT-PROPOSAL.md`).

## Layout

- `slides/` Beamer decks (`proposal-review.tex`) and `slides/diagrams/` (Mermaid sources plus rendered PDFs)
- Design system (colors, fonts, PowerPoint template, Mermaid theme) lives in the `sohampatwardhan` repo under `design-system/`, not here. Do not add design-system assets here. The Beamer palette in `slides/proposal-review.tex`, `slides/fonts/` and `slides/diagrams/mermaid-config.json` are the copies this repo needs to build on its own; keep them in step with the design system.
- `.github/workflows/slides.yml` CI: builds the deck with xelatex
- `.claude/skills/` repo skills: `build-slides`, `render-diagrams`
- The CDA and GDA code currently live in the sibling repos `cda-python-components` and `gda-java-components`. Do not change those from here unless asked.

## Working rules

- The author is a student and has to explain every part of this project unaided to the professor. Teach and explain; do not hand over code or prose the author cannot defend. Write text only when asked, and keep it plain and in their voice.
- Use American English and American dates (December 8, 2026). References use IEEE format.
- Ground technical claims in what the CDA, GDA and cloud integration can really do. Ubidots free plan limits: 4,000 dots per day, 1 request per second, 3 devices, 10 variables per device.
- Evaluation: report medians and percentiles and counts of lost messages, not means. Loss is simulated by the attack script (`tc netem` is Linux-only; the CDA runs on macOS).
- This repository is public. Never commit credentials, Ubidots tokens, `PiotConfig.props` with real values, `.env` files, `.DS_Store` or other local tool files.
- Commit messages: short imperative summary, details in a bulleted body. No attribution trailers and no "Generated with Claude" lines.
- Keep CI green. Run `make slides` before pushing slide changes.
