# Lab Module 12 - Semester Project - Final Write-up

## Description

I built a simulated home-energy monitoring system that tracks whether sensor readings continue to arrive in order and shows the latest readings in Ubidots. The gateway stored the latest readings on disk and relayed cloud-triggered commands back to the simulated device.

## What: the problem

A dashboard can keep showing its last reading even after a device has stopped reporting. The project used a session identifier and sequence number on each power reading to distinguish new readings, gaps, and repeats. A gateway timer also flagged silence. A gap indicates missing data, not the cause of that loss.

## Why it matters

In my undergraduate home-energy project, the dashboard and automation depended on recent readings. This project revisited that limitation by making stale or missing data visible separately from the values displayed on the dashboard. It used simulated sensors and actuators, not household equipment.

## How: implementation

### System diagram

```mermaid
flowchart TB
    CDA["Python Constrained Device Application (CDA)<br/>Simulated sensors, device performance, local HVAC rule<br/>Simulated heating/cooling, humidifier and LED"]
    GDA["Java Gateway Device Application (GDA)<br/>Per-device freshness checks, humidity rule<br/>and device-specific command routing"]
    FILES[("Persistent local files<br/>Latest readings,<br/>performance and health")]
    UBI["Ubidots STEM<br/>Time-series dashboard and power-threshold event"]

    CDA -->|"MQTT over TLS via Mosquitto: readings and responses"| GDA
    GDA --> FILES
    GDA -->|"HTTPS: telemetry"| UBI
    UBI -->|"MQTT over TLS: LED command"| GDA
    GDA -->|"MQTT over TLS via Mosquitto: command to the named CDA"| CDA
```

The Message Queuing Telemetry Transport (MQTT) broker carried readings and commands over Transport Layer Security (TLS). The gateway subscribed across device IDs and sent commands to an individual device topic. The gateway used Hypertext Transfer Protocol Secure (HTTPS) to publish readings to Ubidots and a separate MQTT over TLS connection for commands from Ubidots. The gateway saved its latest readings and health snapshots to local files. These files are not a complete event history, and the freshness checker does not recover its in-memory sequence state after a gateway restart.

### Sensors and actuators

- CDA sensors: simulated power (W), temperature (°C), and relative humidity (%).
- CDA actuators: a simulated heating, ventilation, and air conditioning (HVAC) system commanded locally by temperature; a simulated humidifier commanded separately by the gateway; and a simulated light-emitting diode (LED) commanded through Ubidots.
- Performance telemetry: CDA processor and memory usage; GDA processor, memory, and disk usage.

### Protocols

| Direction | Protocol and purpose |
| --- | --- |
| CDA → GDA | MQTT over TLS: sensor and performance data, actuator acknowledgments |
| GDA → CDA | MQTT over TLS: commands addressed to a named device |
| GDA → Ubidots | HTTPS: readings and performance telemetry |
| Ubidots → GDA | MQTT over TLS: power event writes the dedicated LED command variable |

### Cloud capabilities

1. **Data ingress:** Ubidots stored and visualized sensor and system-performance readings.
2. **Data egress:** A power-threshold event wrote to the simulated LED command variable. The gateway forwarded that value to the CDA; the CDA reported its response. The event did not send notifications or control physical equipment.

### Verification

Seven new targeted tests passed (3 Python and 4 Java). Three MQTT routing tests also passed (1 Python and 2 Java), against a local broker and in CI. The CDA ignored a command sent to another device's topic and received one sent to its own. The gateway received a response on a device's own topic and ignored a response whose payload named a different device from its topic. In a separate two-device integration check, each simulated CDA received its own commands and the gateway consumed acknowledgments from both. These targeted checks and the cloud run did not establish that the full course regression suite passed.

The uninterrupted Dec. 17 run lasted 64 min 2 s (6:18:17–7:22:19 p.m. ET). Ubidots stored the following counts during that window. Coverage is the time between the first and last stored readings, rounded to the nearest second.

| Series | Stored points per series | Coverage per series |
| --- | ---: | ---: |
| CDA power, temperature, and humidity | 54 each | 61 min 50 s |
| CDA processor and memory utilization | 54 each | 61 min 50 s |
| GDA processor, memory, and disk utilization | 55 each | 63 min 0 s |

The gateway recorded 436 accepted HTTPS posts, including 1 derived health-state point, and no failed posts or MQTT reconnections. The device reported 27 local HVAC responses (14 ON, 13 OFF) and 14 gateway-triggered humidifier responses (7 ON, 7 OFF). The cloud path produced 7 complete LED ON/OFF cycles with successful device acknowledgments. I excluded the retained startup ON and the first OFF that reset the previous run's state.

For example, the CDA reported 167 W at 7:20:08 p.m. ET. The Ubidots Event Log recorded a value of 1 sent at 7:20 p.m.; at 7:20:13 p.m. the gateway forwarded LED ON and the CDA acknowledged it for the same device. At 7:21:18 p.m., power fell to 153 W; the CDA acknowledged OFF at 7:21:22 p.m.

## Cloud evidence and optional local demo

1. **Time-series dashboard:** [Ubidots STEM](https://stem.ubidots.com/app/dashboards/6b04d2e859859eb179b70532), custom date range Dec. 17, 6:18–7:23 p.m. ET.
2. **Cloud event:** [Ubidots Event Log](https://stem.ubidots.com/app/events/logs), filter `TELE 6530 Lab 12`. The recorded ON and OFF events appeared at 7:20 and 7:21 p.m. ET, respectively.

The [Node-RED flow screenshot](evidence/node-red-flowfuse-mqtt.jpg) shows an optional local dashboard that displays archived simulation data. It did not take part in the measured Ubidots run or send device commands.

## Reference

A. King, *Programming the Internet of Things*. Sebastopol, CA, USA: O’Reilly Media, 2021.
