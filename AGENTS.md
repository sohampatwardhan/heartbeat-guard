# AGENTS.md

Instructions for AI coding agents working in this repository.

## Project overview

**Heartbeat Guard** is a monorepo for a heartbeat and liveness check for a home energy monitoring and control system. It is the semester project for TELE 6530 Connected Devices at Northeastern University, and it builds on the course CDA, GDA and Ubidots integration from *Programming the Internet of Things* (A. King).

- A simulated energy device (the CDA, Python) sends power readings and a heartbeat over MQTT: device id, sequence number, last sequence number, time.
- The gateway (the GDA, Java) checks the heartbeats for gaps, repeats (possible replay) and long silences. A few misses are tolerated, because normal packet loss happens.
- Device health is one of OK, SUSPECT or ALERT. State and readings go to Ubidots over MQTT. On ALERT the GDA sends a control command so the emulated actuator (HVAC or LED) goes to a safe state.
- A demo-only attack script replays, drops or blocks messages to show the checks working.
- Stretch goal: a hash chain over the heartbeats (Proof of Aliveness).

Deadlines: final project and presentation due **December 18, 2026**. The proposal and final write-up live in `docs/labmodule12/` (`README-PROJECT-PROPOSAL.md`, `README-PROJECT-FINAL.md`), imported with their history from the course docs repo `book-exercise-docs`.

## Monorepo rules

- The repo is meant to hold everything: the CDA (Python), the GDA (Java), the attack script, docs and slides. Each component lives in its own top-level folder (`cda/`, `gda/`, `attack/`, `slides/`) with its own README and its own build.
- `cda/`, `gda/`, `docs/labmodule12/` and `slides/` exist; `attack/` does not yet. The CDA and GDA were imported for Lab Module 12 from the `labmodule12-implementation` branches of `cda-python-components` and `gda-java-components`, with their full history rewritten under `cda/` and `gda/`. Make new CDA and GDA changes here, not in the course forks.
- What stays out: credentials (`cred/`, `cert/`, private keys, `.props` files with real hosts or tokens), raw run logs, PID files and other local run output, and private course material. This is a public portfolio.
- One CI workflow per component, with `paths:` filters so it only runs for its own folder, like `.github/workflows/slides.yml`.
- Shared things go at the root: `design-system.lock`, `scripts/`, `LICENSE`, this file.

## Layout

- `slides/` all the decks. One Beamer file per deck (`slides/<deck>.tex`, today `proposal-review.tex`; the final presentation gets its own) and, when a PowerPoint version is wanted, `slides/pptx/<deck>.js` that builds `slides/<deck>.pptx`. Keep the two versions of a deck in step. `slides/diagrams/` holds Mermaid sources with PDF (Beamer) and PNG (PowerPoint) renders; regenerate both with `make diagrams`.
- The design system (colors, fonts, Beamer style, Mermaid theme, PowerPoint template) lives in the `sohampatwardhan` repo under `design-system/` and is shared across projects. It is fetched at build time at the commit in `design-system.lock` (`make design-system`, or `bash scripts/fetch-design-system.sh`) into `slides/.design-system/`, which is git-ignored. Never copy design-system files into this repo. To change colors or fonts, change the design system, then bump the pin.
- `.github/workflows/slides.yml` CI: builds every Beamer deck with xelatex and every PowerPoint deck with Node, path-filtered to `slides/`
- `.github/workflows/cda.yml` and `gda.yml` CI: the course unit, emulator and MQTT test jobs, run inside `cda/` or `gda/` and path-filtered to their folder
- `.claude/skills/` repo skills: `build-slides`, `render-diagrams`
- `cda/` the Python CDA and `gda/` the Java GDA, each with its own README, AGENTS.md and LICENSE (MIT, Andrew D. King, kept as required). `gda/demo/node-red/` holds the FlowFuse dashboard export.
- `docs/labmodule12/` the proposal, final write-up, CDA/GDA/CSF requirement checklists and `evidence/`

## Working rules

- The author is a student and has to explain every part of this project unaided to the professor. Teach and explain; do not hand over code or prose the author cannot defend. Write text only when asked, and keep it plain and in their voice.
- Use American English and American dates (December 8, 2026). References use IEEE format.
- Ground technical claims in what the CDA, GDA and cloud integration can really do. Ubidots free plan limits: 4,000 dots per day, 1 request per second, 3 devices, 10 variables per device.
- Evaluation: report medians and percentiles and counts of lost messages, not means. Loss is simulated by the attack script (`tc netem` is Linux-only; the CDA runs on macOS).
- This repository is public. Never commit credentials, Ubidots tokens, `PiotConfig.props` with real values, `.env` files, `.DS_Store` or other local tool files.
- Commit messages: short imperative summary, details in a bulleted body. No attribution trailers and no "Generated with Claude" lines.
- Keep CI green. Run `make slides` before pushing slide changes.
