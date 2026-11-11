# Gateway Device App

[![CI](https://github.com/sohampatwardhan/gda-java-components/actions/workflows/ci.yml/badge.svg)](https://github.com/sohampatwardhan/gda-java-components/actions/workflows/ci.yml)
[![Java 11+](https://img.shields.io/badge/Java-11%2B-blue)](pom.xml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Java gateway for a small IoT system: it sits between a constrained device and, in a later lab, a cloud MQTT broker. This repository is my Gateway Device Application (GDA) for **TELE 6530 Connected Devices** at Northeastern University, taught by Andrew D. King and based on his book *[Programming the Internet of Things](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401)* (O'Reilly).

The GDA is the middle tier. A Python Constrained Device App (CDA) collects sensor and system-performance data. This app receives that data, can hand an actuation command back, and is the place a cloud connection will attach. The CDA lives in a separate repository and is not modified here.

**This branch is Lab Module 08.** It adds a CoAP server on top of the MQTT client from Lab 07. The CoAP client and the cloud connector are still shells.

```mermaid
---
config:
  layout: elk
---
flowchart LR
  CDA["CDA\nPython device"]
  BR["MQTT broker"]
  GDA["GDA\nthis repo"]
  CDA -->|publish telemetry| BR
  BR -->|deliver| GDA
  GDA -->|publish command| BR
  BR -->|deliver| CDA
  CDA -->|CoAP PUT| GDA
  GDA -->|CoAP GET / OBSERVE| CDA
```

## Highlights

- Java 11, built with Maven. GitHub Actions runs the unit tests on Temurin 21, and a second job runs the MQTT integration tests against Mosquitto.
- MQTT with Eclipse Paho: connect, publish, subscribe, and the callback path into `DeviceDataManager` (Lab 07).
- CoAP server with Eclipse Californium 3.14 (Lab 08). The server hosts three resources for the CDA:
  - `PIOT/ConstrainedDevice/SensorMsg` accepts a sensor reading (PUT).
  - `PIOT/ConstrainedDevice/SystemPerfMsg` accepts a system-performance reading (PUT).
  - `PIOT/ConstrainedDevice/ActuatorCmd` returns the current command as JSON (GET) and can notify observers.
- JSON in and out through Gson (`DataUtil`).
- One orchestration class, `DeviceDataManager`, owns the system-performance sampler, the MQTT client, and the CoAP server. Each connection is created only when its `enable*` flag is true.

Not on this branch: the GDA's CoAP client (Lab 09), TLS and the humidity rule (Lab 10), and the cloud client (Lab 11). Optional DTLS for CoAP is not implemented.

## Getting started

Requirements: JDK 11 or newer, Maven, and a checkout of this repository. The process working directory must be the repository root so `config/PiotConfig.props` is found.

```bash
mvn -B test -Dtest="programmingtheiot.unit.**.*Test"
mvn -B package -DskipTests
java -jar target/gateway-device-app-0.0.1-jar-with-dependencies.jar
```

Pass `-c path/to/file` to use a different config file. With the committed config the process runs for about 60 seconds and exits. Set `enableRunForever = True` under `[GatewayDevice]` to keep it up. That flag is not set in the committed file.

A local MQTT broker on `localhost:1883` is required only if `enableMqttClient` is true, which it is in the committed config. The CoAP server stays off until `enableCoapServer` is set to `True`. No certificates or passwords belong in `PiotConfig.props`. Put those in the files named by `credFile` and `certFile` under `cred/` and `cert/`, which git ignores.

## What is implemented

| Lab | GDA work | This branch |
| --- | --- | --- |
| 01 | Project setup | In `default` |
| 02 | System performance sampling | In `default` |
| 05 | Data containers, JSON, `DeviceDataManager` | In `default` |
| 07 | `MqttClientConnector` | In `default` |
| 08 | CoAP server and resource handlers | This branch |
| 09 | CoAP client | Not started |
| 10 | MQTT TLS, CDA subscriptions, humidity rule | Not started |
| 11 | Cloud MQTT client | Not started |

Labs 03, 04, and 06 do not change the GDA.

## Lab 08: CoAP server

`CoapServerGateway` is an adapter around Californium's `CoapServer`. It does not subclass it. The constructor builds the resource tree. `startServer()` and `stopServer()` delegate to the library. `stopServer()` also calls `destroy()` and rebuilds the tree, because `stop()` alone leaves Californium threads running.

A name such as `PIOT/ConstrainedDevice/SensorMsg` is three resources. `createAndAddResourceChain` walks that path and reuses a parent that already exists, so the three handlers share `PIOT/ConstrainedDevice`.

The server listens on Californium's default endpoint, all interfaces, UDP port 5683. The committed `host` under `[Coap.GatewayService]` stays `localhost`. Binding only to `127.0.0.1` would miss a client that resolves `localhost` to IPv6.

```mermaid
---
config:
  layout: elk
---
classDiagram
  class DeviceDataManager
  class CoapServerGateway
  class UpdateTelemetryResourceHandler
  class UpdateSystemPerformanceResourceHandler
  class GetActuatorCommandResourceHandler
  class IActuatorDataListener
  DeviceDataManager --> CoapServerGateway
  CoapServerGateway --> UpdateTelemetryResourceHandler
  CoapServerGateway --> UpdateSystemPerformanceResourceHandler
  CoapServerGateway --> GetActuatorCommandResourceHandler
  GetActuatorCommandResourceHandler ..|> IActuatorDataListener
  DeviceDataManager --> IActuatorDataListener
```

`UpdateTelemetryResourceHandler` and `UpdateSystemPerformanceResourceHandler` implement PUT. The body is UTF-8 JSON, converted with `DataUtil`, then handed to `DeviceDataManager`. The reply is 2.04 when a listener is set, 4.00 when the JSON cannot be parsed, and 5.03 when no listener is set. GET replies `2.05` and the text `GET successful.` POST and DELETE are left to Californium, which answers 4.05. The handler does not call `accept()` first, so the response can ride on the ACK.

`GetActuatorCommandResourceHandler` implements GET only. It stores one `ActuatorData`. `DeviceDataManager` holds the handler as its `IActuatorDataListener`. `onActuatorDataUpdate` copies the new command and calls `changed()`, which notifies CoAP observers.

```mermaid
---
config:
  layout: elk
---
sequenceDiagram
  participant CDA
  participant H as SensorMsg handler
  participant D as DeviceDataManager
  CDA->>H: PUT SensorData JSON
  H->>D: handleSensorMessage
  H-->>CDA: 2.04 Changed
```

```mermaid
---
config:
  layout: elk
---
sequenceDiagram
  participant CDA
  participant H as ActuatorCmd handler
  participant D as DeviceDataManager
  CDA->>H: GET, observe
  H-->>CDA: 2.05 current command
  D->>H: onActuatorDataUpdate
  H-->>CDA: observe notification
```

The second diagram is the callback path. Nothing on this branch decides *when* to send a command. That rule is Lab 10. The handler and the registration are in place so the call has somewhere to go.

## Configuration flags

Committed values in `config/PiotConfig.props`. Connection flags stay at the template defaults so a clone does not open a broker or a CoAP port unless you change them locally. Do not commit a machine-specific host or a flipped `enable*` flag.

| Key | Section | Committed value | Effect |
| --- | --- | --- | --- |
| `enableMqttClient` | `GatewayDevice` | `True` | Creates `MqttClientConnector` |
| `enableCoapServer` | `GatewayDevice` | `False` | Creates and starts `CoapServerGateway` |
| `enableCoapClient` | `GatewayDevice` | `False` | Unused until Lab 09 |
| `enableCloudClient` | `GatewayDevice` | `False` | Unused until Lab 11 |
| `enableSystemPerformance` | `GatewayDevice` | `True` | Samples CPU and memory |
| `host`, `port` | `Coap.GatewayService` | `localhost`, `5683` | Read by later clients. The server itself listens on all interfaces, port 5683 |
| `host`, `port` | `Mqtt.GatewayService` | `localhost`, `1883` | Local broker. `enableCrypt` is `False` |
| `credFile`, `certFile` | each connection section | paths under `./cred` and `./cert` | Files are gitignored. Not present in this clone |

Californium writes `Californium3.properties` into the working directory when the server starts. That file is gitignored.

## Tests

Ran on this branch:

- `mvn test -Dtest="programmingtheiot.unit.**.*Test"` — passed (36 tests). Same set CI runs in the `unit-tests` job.
- A short CoAP check against a server started in-process: discovery listed `ActuatorCmd`, `SensorMsg`, and `SystemPerfMsg`; GET on system performance returned `2.05` and `GET successful.`; PUT of system-performance JSON and sensor JSON returned `2.04`; GET on the actuator resource returned JSON; POST returned `4.05`. The listener logged the parsed readings.

Not run:

- `CoapServerGatewayTest`. It sleeps about two minutes and catches every exception, so a green result would not prove much. The check above exercises the same discovery and GET path without the sleep.
- Anything that needs the CDA, a cloud account, or a CoAP client. Those are later labs.
- The MQTT integration job needs a broker. It is unchanged from Lab 07 and was not re-run for this lab. CI still runs it on `labmodule*` branches.

No unit test was excluded from CI. There was nothing to put back into the `-Dtest` filter.

## Course and upstream

This fork started from [programming-the-iot/gda-java-components](https://github.com/programming-the-iot/gda-java-components). The exercise cards are the issues in [programming-the-iot/book-exercise-tasks](https://github.com/programming-the-iot/book-exercise-tasks/issues), on the [course Kanban board](https://github.com/orgs/programming-the-iot/projects/1). Where a card and the book chapter disagree, the card is what this code follows. One example: the book calls `context.accept()` before responding to a CoAP PUT; the card says not to, and this server does not.

The lab write-up for the course (the short description and the diagram pasted into Canvas) is maintained separately. It is not in this repository.

## Links

- [Programming the IoT Kanban board](https://github.com/orgs/programming-the-iot/projects/1)
- [Errata and clarifications](https://labbenchstudios.com/programming-the-iot-book/programming-the-iot-1st-edition/)
- [Programming the Internet of Things (O'Reilly)](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401/)

## Repository layout

- [config](config): `PiotConfig.props`, read by `ConfigUtil`. Keys are the constants in `ConfigConst`.
- [src/main/java](src/main/java): the GDA. Packages follow the upstream layout: `common`, `data`, `gda.app`, `gda.connection`, `gda.system`.
- [src/test/java](src/test/java): upstream unit tests under `programmingtheiot.unit` and integration tests under `programmingtheiot.integration`.
- [pom.xml](pom.xml): Maven build. Compiles for Java 11. The runnable jar is built with the assembly plugin.

`.gitignore` keeps `/target`, `cred/`, `cert/`, and `Californium*.properties` out of git.

## Libraries

Lab modules pull these in. Not every lab needs every library.

- [Eclipse Californium](https://github.com/eclipse/californium) (`californium-core` 3.14.0) and [Scandium](https://github.com/eclipse/californium/tree/master/scandium-core). CoAP. Scandium is on the classpath for a later DTLS exercise and is not used yet.
- [Eclipse Paho](https://github.com/eclipse/paho.mqtt.java) MQTT v3 and v5 clients. This app uses the v3 client.
- [Gson](https://github.com/google/gson). JSON for the data objects.
- [Commons Configuration 2](https://commons.apache.org/proper/commons-configuration/) and [Commons CLI](https://commons.apache.org/proper/commons-cli/).
- JUnit 4, for the upstream tests.

Cloud, mail, Redis, and InfluxDB dependencies are declared for later labs and are not used by this branch.

## License

MIT. See [LICENSE](LICENSE). Upstream sources in this tree keep their original license header, which is the same MIT license, copyright Andrew D. King where that header says so.

The libraries above have their own licenses. Californium and Paho are Eclipse Distribution License / Eclipse Public License.
