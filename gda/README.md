# Gateway Device App

[![CI](https://github.com/sohampatwardhan/gda-java-components/actions/workflows/ci.yml/badge.svg)](https://github.com/sohampatwardhan/gda-java-components/actions/workflows/ci.yml)
[![Java 11+](https://img.shields.io/badge/Java-11%2B-blue)](pom.xml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Java gateway for a small IoT system: it sits between a constrained device and, in a later lab, a cloud MQTT broker. This repository is my Gateway Device Application (GDA) for **TELE 6530 Connected Devices** at Northeastern University, taught by Andrew D. King and based on his book *[Programming the Internet of Things](https://learning.oreilly.com/library/view/programming-the-internet/9781492081401)* (O'Reilly).

The GDA is the middle tier. A Python Constrained Device App (CDA) collects sensor and system-performance data. This app receives that data, can hand an actuation command back, and is the place a cloud connection will attach. The CDA lives in a separate repository and is not modified here.

**This branch is Lab Module 10.** It adds MQTT TLS support, per-topic handling of CDA messages, and a humidity rule that sends an actuator command. The cloud connector is still a shell.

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
- MQTT with Eclipse Paho (Labs 07 and 10): connect, publish, subscribe, and a listener per CDA topic. TLS is implemented and used only when `enableCrypt` is true and the PEM file named by `certFile` exists. The committed config leaves encryption off, and no certificate is in the repo, so that path was not exercised.
- CoAP server with Eclipse Californium 3.14 (Lab 08). The server hosts three resources for the CDA:
  - `PIOT/ConstrainedDevice/SensorMsg` accepts a sensor reading (PUT).
  - `PIOT/ConstrainedDevice/SystemPerfMsg` accepts a system-performance reading (PUT).
  - `PIOT/ConstrainedDevice/ActuatorCmd` returns the current command as JSON (GET) and can notify observers.
- CoAP client, also Californium (Lab 09). Synchronous discovery, GET, PUT, POST, and DELETE, plus OBSERVE for sensor and system-performance resources. `DeviceDataManager` creates it when `enableCoapClient` is true.
- JSON in and out through Gson (`DataUtil`).
- One orchestration class, `DeviceDataManager`, owns the system-performance sampler, the MQTT client, the CoAP server, and the CoAP client. Each connection is created only when its `enable*` flag is true.

The humidity rule (Lab 10) watches `SensorData` whose type is the humidity sensor. If the value stays under the floor or over the ceiling for `humidityMaxTimePastThreshold` seconds, `DeviceDataManager` sends a humidifier ON or OFF command. The command goes out on MQTT and, when the CoAP server is running, through the actuator resource's observers.

Not on this branch: the cloud client (Lab 11). Optional DTLS for CoAP (`PIOT-GDA-10-004`) is marked optional and incomplete on the exercise card and is not implemented. The performance cards (`PIOT-INT-10-001`, `PIOT-INT-10-002`) and the CDA/GDA MQTT integration card were not run. They need a long run, the CDA, or both.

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
| 08 | CoAP server and resource handlers | Included |
| 09 | CoAP client | Included |
| 10 | MQTT TLS, CDA subscriptions, humidity rule | This branch |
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

## Lab 09: CoAP client

`CoapClientConnector` implements `IRequestResponseClient` with one Californium `CoapClient`. The no-argument constructor reads `[Coap.GatewayService]`. A second constructor takes a host, a secure flag, and whether to send confirmed messages, so a test can point at the CDA instead of the host in the config file.

Requests are synchronous. The method sets CON or NON, applies the timeout, and returns whether the response code was a success. A 4.04 is a failure, not a hang. GET payloads for the known sensor, system-performance, and actuator resources are parsed and passed to `DeviceDataManager`. PUT, POST, and DELETE responses are acknowledgements, so they are logged rather than parsed as a new reading. PUT and POST are sent as JSON (`application/json`). The card's sample used `text/plain` and left the content format as a choice. JSON matches the body these handlers exchange.

OBSERVE stores the `CoapObserveRelation` so `stopObserver` can cancel it. A sensor resource uses `TelemetryObserverHandler`. A system-performance resource uses `SystemPerformanceObserverHandler`. Anything else uses `CoapClientObserverHandler`, which forwards the text. `GenericCoapResponseHandler` is the asynchronous callback. The request methods on this branch do not use it. They wait for the response instead, which is what the integration tests assert on.

`enableCrypt` stays false. A `coaps` address is not configured with a certificate, so turning encryption on will not connect.

```mermaid
---
config:
  layout: elk
---
classDiagram
  class CoapClientConnector
  class IRequestResponseClient
  class TelemetryObserverHandler
  class SystemPerformanceObserverHandler
  class CoapClientObserverHandler
  class DeviceDataManager
  CoapClientConnector ..|> IRequestResponseClient
  CoapClientConnector --> TelemetryObserverHandler
  CoapClientConnector --> SystemPerformanceObserverHandler
  CoapClientConnector --> CoapClientObserverHandler
  DeviceDataManager --> CoapClientConnector
```

```mermaid
---
config:
  layout: elk
---
sequenceDiagram
  participant D as DeviceDataManager
  participant C as CoapClientConnector
  participant S as CoAP server
  D->>C: sendPutRequest SensorData
  C->>S: PUT JSON
  S-->>C: 2.04 Changed
  C-->>D: true
```

The server in that diagram can be this GDA's own server, or the CDA when the three-argument constructor is used. The committed client uses `localhost:5683`, the same default as the server.

## Lab 10: edge integration

`MqttClientConnector` can build either Paho client. `MqttClientConnector(false)` forces the synchronous client, which is what the integration tests use. The no-argument constructor reads `useAsyncClient` from `[Mqtt.GatewayService]`. That value is `False` in the committed file.

When the synchronous client connects, `connectComplete` runs on Paho's network thread. A blocking subscribe there deadlocks, because the same thread has to process the SUBACK. The first subscription is therefore made after `connect()` returns. A reconnect subscribes from a short background thread. The asynchronous client subscribes inside `connectComplete`, which does not block.

The three CDA subscriptions use a listener each, not one shared `messageArrived` that switches on the topic. `DeviceDataManager` no longer subscribes itself. It still unsubscribes on the way down.

If `enableCrypt` is true, `initSecureConnectionParameters` loads the PEM with `SimpleCertManagementUtil`, installs the socket factory, and switches the URL to `ssl` and `securePort` (8883). A missing PEM file turns encryption back off and leaves the plaintext port. Credentials, when the file named by `credFile` exists, are `userToken` and `authToken`. The committed `./cred/PiotMqttCred.props` is not in the repo, so the connector logs that no credentials are set and connects without them.

```mermaid
---
config:
  layout: elk
---
classDiagram
  class MqttClientConnector
  class SensorDataMessageListener
  class SystemPerformanceDataMessageListener
  class ActuatorResponseMessageListener
  class DeviceDataManager
  MqttClientConnector --> SensorDataMessageListener
  MqttClientConnector --> SystemPerformanceDataMessageListener
  MqttClientConnector --> ActuatorResponseMessageListener
  SensorDataMessageListener --> DeviceDataManager
  DeviceDataManager --> MqttClientConnector
```

```mermaid
---
config:
  layout: elk
---
sequenceDiagram
  participant CDA
  participant BR as MQTT broker
  participant L as Sensor listener
  participant D as DeviceDataManager
  CDA->>BR: humidity SensorData
  BR->>L: deliver
  L->>D: handleSensorMessage
  D->>D: still out of range
  D->>BR: humidifier command
  BR->>CDA: deliver
```

The same command is also passed to `IActuatorDataListener` when the CoAP server registered one. OFF is sent when a later reading reaches the nominal setpoint (40). A reading that is only back above the floor, but still below nominal, leaves the humidifier on. The stored command's value is the setpoint, so it is not what this comparison uses. The check is the exercise's basic timer, not a controller. The committed threshold is 300 seconds, floor 30, ceiling 50, nominal 40. `handleHumidityChangeOnDevice` is `True`.

`PIOT-GDA-10-004` (DTLS on the CoAP server) was not implemented. The card says it is optional and incomplete.

## Configuration flags

Committed values in `config/PiotConfig.props`. Connection flags stay at the template defaults so a clone does not open a broker or a CoAP port unless you change them locally. Do not commit a machine-specific host or a flipped `enable*` flag.

| Key | Section | Committed value | Effect |
| --- | --- | --- | --- |
| `enableMqttClient` | `GatewayDevice` | `True` | Creates `MqttClientConnector` |
| `enableCoapServer` | `GatewayDevice` | `False` | Creates and starts `CoapServerGateway` |
| `enableCoapClient` | `GatewayDevice` | `False` | Creates `CoapClientConnector`. It does not connect by itself. There is no start or stop method |
| `enableCloudClient` | `GatewayDevice` | `False` | Unused until Lab 11 |
| `enableSystemPerformance` | `GatewayDevice` | `True` | Samples CPU and memory |
| `host`, `port` | `Coap.GatewayService` | `localhost`, `5683` | Read by later clients. The server itself listens on all interfaces, port 5683 |
| `host`, `port` | `Mqtt.GatewayService` | `localhost`, `1883` | Local broker. `enableCrypt` is `False`, so TLS is not used |
| `enableCrypt`, `certFile` | `Mqtt.GatewayService` | `False`, `./cert/PiotMqttLocalCertFile.pem` | TLS only when the flag is true and the PEM exists |
| `credFile` | `Mqtt.GatewayService` | `./cred/PiotMqttCred.props` | Username and password. File is not in git |
| `handleHumidityChangeOnDevice` | `GatewayDevice` | `True` | Run the humidity rule |
| `humidityMaxTimePastThreshold` | `GatewayDevice` | `300` | Seconds out of range before a command |
| `nominalHumiditySetting` | `GatewayDevice` | `40.0` | Target the OFF command aims at |
| `triggerHumidifierFloor` | `GatewayDevice` | `30.0` | Turn the humidifier on below this |
| `triggerHumidifierCeiling` | `GatewayDevice` | `50.0` | Turn the humidifier off above this |
| `credFile`, `certFile` | each connection section | paths under `./cred` and `./cert` | Files are gitignored. Not present in this clone |

Californium writes `Californium3.properties` into the working directory when the server starts. That file is gitignored.

## Tests

Ran on this branch:

- `mvn test -Dtest="programmingtheiot.unit.**.*Test"` — passed (36 tests). Same set CI runs in the `unit-tests` job.
- A short CoAP check against a server started in-process: discovery listed `ActuatorCmd`, `SensorMsg`, and `SystemPerfMsg`; GET on system performance returned `2.05` and `GET successful.`; PUT of system-performance JSON and sensor JSON returned `2.04`; GET on the actuator resource returned JSON; POST returned `4.05`. The listener logged the parsed readings.
- `CoapClientToServerConnectorTest` — passed. It starts its own `CoapServerGateway` and checks discovery.
- The same in-process server, driven through `CoapClientConnector`: discovery succeeded, a confirmed PUT and a non-confirmed PUT returned success, GET of the actuator resource returned success, and GET of `GDA_MGMT_STATUS_MSG_RESOURCE` returned false with `4.04`. That last result is what the card says to expect. The GDA server does not host that resource.
- `mvn test -Dtest="programmingtheiot.unit.**.*Test"` again after the client landed — passed (36 tests).
- `MqttClientConnectorTest#testActuatorCommandResponseSubscription` against a local Mosquitto — passed. The log showed `Received ActuatorData response: 12.3` on `PIOT/ConstrainedDevice/ActuatorResponse`.
- `MqttClientConnectorTest#testPublishAndSubscribe` against the same broker — passed (about 95 seconds).
- The unit suite again after the MQTT changes — passed (36 tests).
- A humidity check that stamped two out-of-range readings more than 300 seconds apart, then one nominal reading. The log showed one ON command (`command=1`) and then one OFF command (`command=0`). Earlier in-range readings did not send a command. MQTT was left disabled for that check so it did not need a broker.

Not run:

- `CoapServerGatewayTest`. It sleeps about two minutes and catches every exception, so a green result would not prove much. The check above exercises the same discovery and GET path without the sleep.
- `CoapClientConnectorTest` as a whole, including `testObserveSensorMsg`. Those tests expect a server that hosts the GDA management resources, or a running CDA for observe. Observe was not run. There is no CDA in this environment.
- `testGetRequestCon` and the other methods aimed at `GDA_MGMT_STATUS_MSG_RESOURCE` assert success. They fail on purpose until something hosts that resource. The manual check above confirmed the client reports that 4.04 as a failure.
- TLS (`PIOT-INT-10-004`). `enableCrypt` is false and there is no PEM in the repo. The code path was not executed.
- MQTT and CoAP performance tests, and a live CDA. Those cards need a long run or the other application.
- `testConnectAndDisconnect` is present but its `@Test` annotation is commented out in the upstream test class, so JUnit does not run it. Connect and disconnect did run inside the two tests above.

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
