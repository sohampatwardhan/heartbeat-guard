# Requirements traceability

Maps the Lab Module 12 requirements (the PIOT issues on `programming-the-iot/book-exercise-tasks`) and the Dec 8 proposal review feedback to the Heartbeat Guard design. Status is against the Dec 8 proposal, not the code.

Sources: [PIOT-INF-12-001 (#195)](https://github.com/programming-the-iot/book-exercise-tasks/issues/195), [PIOT-CDA-12-001 (#125)](https://github.com/programming-the-iot/book-exercise-tasks/issues/125), [PIOT-GDA-12-001 (#126)](https://github.com/programming-the-iot/book-exercise-tasks/issues/126), [PIOT-CSF-12-001 (#124)](https://github.com/programming-the-iot/book-exercise-tasks/issues/124), and the `README-PROJECT-FINAL.md` template in `book-exercise-docs/labmodule12`.

## Proposal review feedback (Dec 8)

| Feedback | What it means | Change |
| --- | --- | --- |
| The proposal does not fulfil all project requirements | It describes the heartbeat check but leaves out requirements the CDA, GDA and cloud must still meet (tables below) | Close the gaps below |
| CDA and GDA are built; the GDA needs persistent storage | PIOT-GDA-12-001 asks for the latest sensor, CDA performance and GDA performance samples in a database or the file system. The `RedisPersistenceAdapter` and `InfluxPersistenceAdapter` in the GDA are skeleton classes | Add a local store (see Design changes) |
| Slide 4 has no two-way link between Ubidots and the GDA | The GDA must receive cloud events and turn them into CDA actuation (GDA #126, CSF #124) | Draw Ubidots and the GDA as two-way |
| The GDA must support two protocols, e.g. HTTP and MQTT | The final write-up asks for one CDA protocol and two GDA protocols | Add HTTPS to the GDA alongside MQTT |
| Add a background slide to the Dec 18 presentation | New slide before the problem statement | Do when building the final deck |

## CDA (PIOT-CDA-12-001)

| Requirement | Status | Note |
| --- | --- | --- |
| Connect to the GDA over MQTT and/or CoAP with TLS/DTLS | Built (Lab 10); not in the proposal | Say TLS on the diagram. The GDA config has `enableCrypt = False` for local MQTT, so turn it on |
| CPU and memory data to the GDA | Built | Mention it |
| Three or more sensors | **Gap** | Proposal has one new simulated power reading. Add two of the existing emulated sensors (for example temperature and humidity) |
| Local actuation on a threshold crossing | Built | The power reading can cross a limit and trigger the local actuator |
| Two different actuator event types from GDA commands | **Gap** | Use the HVAC emulator and the LED emulator: safe state on ALERT, normal on recovery |
| One hour run, 30+ samples of each, 2+ local actuator events | New | Plan the run |
| Own unit and integration tests | New | Tests for the heartbeat builder and the sequence counter |
| Multiple CDAs: topics from `deviceLocationID` (`PIOT/<id>/SensorMsg`) | Required (Step 2) | Heartbeat `device id` should equal `deviceLocationID` |

## GDA (PIOT-GDA-12-001)

| Requirement | Status | Note |
| --- | --- | --- |
| Connect to the CDA and to the cloud, each over at least one protocol, with TLS/DTLS | Built (Labs 10, 11) | Two protocols overall: MQTT, plus HTTPS (see below) |
| Process sensor, performance and actuator-response data from the CDA | Built | |
| One GDA-side algorithm that generates actuation, distinct from the CDA's own threshold event | Covered | The heartbeat checker moving to ALERT and sending a safe-state command |
| Own CPU, memory and disk utilization | CPU and memory built (Lab 02); disk may be missing | Check `SystemPerformanceManager` |
| Store the latest sensor, CDA performance and GDA performance samples locally | **Gap** (the review's persistence note) | Local store, see below |
| Send all CDA and GDA data to the cloud | Built (Lab 11) | |
| Subscribe to a cloud event topic and turn it into CDA actuation | **Gap** (the review's two-way note) | Ubidots event writes an actuation variable; the GDA subscribes and sends the CDA command |
| One hour run: 30+ samples each, 2+ actuator events from GDA logic, 2+ from cloud notifications | New | Plan the run to produce both kinds |
| Own unit and integration tests | New | State machine tests: gap, repeat, silence, recovery |
| Multiple CDAs: subscribe with `PIOT/+/SensorMsg`, route by `locationID` | Required (Step 2) | Fits the per-device heartbeat state |

## Cloud services (PIOT-CSF-12-001 and the final write-up)

| Requirement | Status | Note |
| --- | --- | --- |
| Service with authentication and TLS | Built (Ubidots) | |
| Store and visualize all data: 30+ samples per variable over at least one hour | Planned | The one-hour run |
| A function or event that writes an actuation value, triggered by an event that is not the GDA's or CDA's own | **Gap** | An Ubidots event on the missed-count or alert variable that writes the actuation variable |
| Screenshots: one hour of time series, and one cloud event that reaches the GDA and then the CDA | New | |
| Two cloud capabilities: data ingress and actuation egress | Covered | Ingress: variables. Egress: the event |

## Design changes

1. **Three sensors on the CDA.** Power reading (new, simulated) plus two emulated sensors the CDA already has. All three go to the GDA and to Ubidots.
2. **Two GDA protocols.** MQTT with the CDA and for cloud events from Ubidots; HTTPS REST to publish readings and state to Ubidots. Mark each arrow on the diagram.
3. **Two-way Ubidots link.** GDA to Ubidots: readings, state, missed count, alert. Ubidots to GDA: the event writes an actuation variable; the GDA subscribes to it and sends an actuator command to the CDA.
4. **Local store in the GDA.** Latest sensor, CDA performance and GDA performance samples, plus the last sequence number and state per device, in a file or small database. Keeping the sequence number lets the checker survive a restart without a false repeat or gap.
5. **TLS** on the CDA to GDA and GDA to cloud links.
6. **Two actuator event types** from GDA commands.

Open decisions: file or database for the store, and whether the GDA publishes with HTTPS and subscribes with MQTT (as above) or the reverse.

## Plan (Dec 9 to Dec 18)

- Dec 9 to 11: CDA sensors and heartbeat; GDA local store; revise the proposal diagram.
- Dec 11 to 13: GDA checks and states; HTTPS publish to Ubidots; Ubidots event and subscription.
- Dec 13 to 15: attack script; tests.
- Dec 15 to 16: one-hour run and screenshots.
- Dec 16 to 18: measurements, write-up, final presentation (include the background slide).
