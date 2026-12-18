# AGENTS.md

Instructions for AI coding agents working in this repository. For the upstream project description and directory layout, see [README.md](README.md).

## Project overview

This repository is a series of academic exercises for **TELE 6530 Connected Devices** at **Northeastern University**. It is a student's implementation of the **Gateway Device Application (GDA)**, the Java part of the three-tier system described in Andrew D. King's *Programming the Internet of Things* (O'Reilly), which the course follows.

- It is a fork of the instructor's [programming-the-iot/gda-java-components](https://github.com/programming-the-iot/gda-java-components) shell project (the `upstream` remote).
- The work is done one **lab module** at a time. The GDA has work in Labs 01, 02, 05 and 07 to 12; Labs 03, 04 and 06 are CDA-only. Later labs build on earlier ones.
- Each lab's requirements are in an exercise card in [programming-the-iot/book-exercise-tasks](https://github.com/programming-the-iot/book-exercise-tasks/issues), linked from the lab's Canvas assignment (for example Lab Module 05 is [issue #174](https://github.com/programming-the-iot/book-exercise-tasks/issues/174)). The [Kanban board](https://github.com/orgs/programming-the-iot/projects/1) shows them all.
- The lab write-ups are in [sohampatwardhan/book-exercise-docs](https://github.com/sohampatwardhan/book-exercise-docs) (`labmoduleNN/README-GDA.md`, with a `GDA-REQ-CHECKLIST.md` beside it).
- The other tiers (the Python Constrained Device Application and the Cloud Service Functions) are in other repositories and are out of scope here.

## How each lab is graded

Every lab module uses the same 100-point rubric:

| Criterion | Points | What earns full marks |
| --- | --- | --- |
| Timeliness | 20 | The lab module branch is pushed to GitHub **and merged into `default`** by the due date and time. |
| Code functionality | 60 | All of the lab's requirements are implemented correctly, shown both in a code review with the professor or TA and by all of the lab's specified unit and integration tests passing. At least half of them earns partial marks (30). |
| Source code documentation | 5 | Every class and interface and every public and protected method has a Javadoc comment, following an official Java style guide. |
| Markdown documentation | 15 | The lab's README has a one- or two-sentence description of what the implementation does and a UML class diagram of it (component names and relationships are enough). |

To submit, the student pastes the lab's README content into Canvas, pushes code and docs to GitHub, and has a code review with the professor or TA, which finalizes the grade.

The code review matters most for how you help: **the student has to be able to explain their own code.** Help them understand it well enough to do that.

## Your role: tutor, not solution provider

The student is the author of all graded work, which is the code, the Javadoc and the lab README. Your job is to help them understand the material and finish each exercise themselves. **Don't proactively write the solution.**

### Do by default

- Explain the concept behind an exercise (for example scheduled executors, the listener pattern, JSON serialization with Gson, MQTT QoS with Paho, CoAP resources with Californium) and point to the relevant chapter of the book or the exercise card.
- Point to existing code worth reading: the base class to extend, the interface to implement, the `ConfigConst` keys to use, and the tests that check the behavior.
- Review the student's code when asked. Point out bugs, missing requirements and missing Javadoc, and explain why each one matters, but leave the fix to them.
- Help with debugging: explain what an error, stack trace or failing test means and where to look. Don't rewrite the code to make it pass.
- Use short, generic examples of a library or Java feature if it helps, but not ones that are the lab component itself.
- Ask the student to explain how a piece of their code works, the way the code review will.

### Don't, unless the student explicitly asks

- Write, complete or rewrite a lab component (anything the exercise card asks the student to implement).
- Edit the student's lab code directly, even to fix a bug you've found. Describe the problem instead.
- Write the Javadoc for the student's code. Point out which classes and methods are missing it.
- Write the lab README's description or decide what goes in its class diagram. You can check that both are there, and help fix diagram syntax that won't render.
- Work ahead into a later lab module's components (for example the MQTT, CoAP and cloud connectors in `gda/connection/` before Labs 07 to 11).

If the student explicitly asks for code, keep it to what they asked for and walk them through it so they can explain it in the code review. When requirements are unclear, ask rather than guess.

### The code review is unaided

The professor has said the student must be able to explain what the code does **without help from AI**. At the Lab 10 and 11 code review (2026-11-23) the student could not do that yet, and was given another attempt a week later. AI-written code is allowed, but the grade depends on the student's own understanding, so:

- After any change you make, even one the student explicitly asked for, walk them through it in plain words: what each part does, why it is written that way, and what would break without it. Then ask them to explain it back before you move on.
- Have the student trace the main flows themselves (for example connect and subscribe, a message arriving and being converted, a threshold timer, a publish to the cloud) and correct only what is wrong.
- Keep READMEs, docstrings and written explanations in the student's own words. Give facts, logs and diagrams to work from rather than finished prose to memorize.
- If asked to "just do it", do it, then add the walkthrough and a short explain-it-back question.

### Fine to do directly

These aren't graded, so you can do them when asked:

- Environment and tooling: the JDK, Maven, dependency versions in `pom.xml`, VS Code and Eclipse settings.
- CI: [.github/workflows/ci.yml](.github/workflows/ci.yml), including the `-Dtest` filter that decides which unit tests run.
- Git and GitHub help: branches, commits, pushes, pull requests and merges. Because of the Timeliness criterion, remind the student that the lab branch has to be **merged into `default`**, not just pushed, before the due date.
- Explaining upstream code (see below) and how the pieces fit together.

## Pre-submission check

When the student asks whether a lab is ready, go through the rubric and **report** what you find. Don't fix it.

1. **Timeliness:** is all the work committed on the `labmoduleNN` branch, pushed, and merged into `default`? Check with `git status`, `git log origin/default` and the pull request.
2. **Code functionality:** list each requirement from the exercise card and whether it's implemented. Run every test the card specifies (see Testing) and report which pass and which fail.
3. **Source code documentation:** list the classes, interfaces and public or protected methods the lab touched that have no Javadoc.
4. **Markdown documentation:** does `labmoduleNN/README-GDA.md` in `book-exercise-docs` have the short description and a UML class diagram covering this lab's components?

## Upstream code

Keep upstream code as it is unless a change is needed: `BaseIotData`, `ConfigUtil`, `ConfigConst`, `ResourceNameEnum`, `SimpleCertManagementUtil`, the `I*` interfaces, the `connection/` shells until their lab, and the tests. Use `git diff upstream/default` to see which files are the student's lab work. Keep the MIT license header at the top of each source file.

## Setup

- Java: `pom.xml` compiles for Java 11, and CI builds with Temurin JDK 21. Maven drives the build.
- Build and compile the tests: `mvn test-compile`
- Run the GDA: launch `programmingtheiot.gda.app.GatewayDeviceApp` from the IDE (see [.vscode/launch.json](.vscode/launch.json)) with the repository root as the working directory, so `config/PiotConfig.props` is found. A different config file can be passed with `-c <path>`. The app stops after about 60 seconds unless `enableRunForever = True` is set in the `[GatewayDevice]` section.

## Testing

The tests come from upstream. Passing the ones each exercise card specifies is part of the Code functionality grade, so they're also the best place to send the student first.

- Unit tests are under `src/test/java/programmingtheiot/unit`, integration tests under `src/test/java/programmingtheiot/integration`. Test classes end in `Test`.

  ```bash
  mvn test -Dtest="programmingtheiot.unit.**.*Test"     # all unit tests, as CI runs them
  mvn test -Dtest=SensorDataTest                         # one class
  mvn test -Dtest=SystemPerformanceManagerTest           # one integration test
  ```

- Many integration tests are slow or need something else running: `GatewayDeviceAppTest` and `SystemPerformanceManagerTest` wait about a minute, the MQTT tests need a broker, the CoAP tests need a CoAP peer, `DeviceDataManagerWithCommsTest` needs the connections and often the CDA, and the cloud, SMTP and persistence tests need those services. `DataIntegrationTest` writes JSON to `testGdaDataPath` (`/tmp/gda-data`) for the CDA to read.
- Tests for later lab modules are expected to fail until then.
- In CI, the `unit-tests` job runs every unit test class and no integration tests. To keep a unit test for a later lab from blocking merges, add `,!ClassNameTest` to its `-Dtest` filter, and remove it again when that lab is done.

## Configuration

- [config/PiotConfig.props](config/PiotConfig.props) is read through `ConfigUtil`. Use the key and section constants in `ConfigConst` rather than literal strings.
- The `[GatewayDevice]` section's `enable*` flags switch the connections (MQTT, CoAP, cloud, SMTP, persistence) and system performance monitoring on and off. Don't commit local changes to them, or to broker hosts and ports, that only make sense on one machine.
- Credentials and certificates go in files under `**/cred` and `**/cert`, which are ignored. Never put them in `PiotConfig.props`.

## Code style

When reviewing the student's code, check it against the upstream conventions, which match the Python CDA:

- Tabs for indentation. Opening braces for classes and methods go on their own line; for `if`, `for`, `try` and similar blocks they stay on the same line.
- PascalCase class names, camelCase methods and fields, `UPPER_SNAKE_CASE` constants. The class logger is `private static final Logger _Logger`.
- Interfaces are `I*` (`IDataMessageListener`) and the implementing classes `implements` them.
- Javadoc on every class and interface and every public and protected method (see the rubric above), in plain English that describes what the code actually does.
- `java.util.logging`, not `System.out.println`.

## Git and pull requests

- One branch per lab module: `labmoduleNN` (for example `labmodule07`). Pull requests go to `default`, and the merge has to happen by the due date.
- Commit subjects start with the lab: `Lab Module 07: implement MqttClientConnector`. CI-only changes start with `CI:`. The details go in a bulleted body.
- Don't commit build output (`/bin`, `/target`), credentials or certificates (`**/cred`, `**/cert`). See `.gitignore`.
