# Lab Module 12 - Semester Project Proposal

## Description

My project is a home energy monitoring and control system that checks whether readings are still current enough to act on. A simulated edge device sends power, temperature, and humidity readings to a gateway. The gateway checks the power reporting sequence for repeated readings, gaps, and silence, and shares the readings and device health with Ubidots. Ubidots can also send an event back through the gateway to the edge device.


## What - The Problem 

In a home energy system, the controller makes decisions from the readings it receives, for example switching a load on or off. If a device's messages are dropped, replayed or stop arriving, the dashboard can still show the device as online with old data, and any automatic control acts on a false picture. A simple "last seen" heartbeat does not solve this. Researchers have shown that an attacker can let the heartbeats through and block everything else, so the device looks connected while it does nothing [1].

The difficulty is that messages also go missing for ordinary reasons, such as a weak Wi-Fi link. The checker has to put up with a normal amount of loss and still catch a replay, a gap or a silent device. This project builds a small checker for that and measures how well it does.



## Why - Who Cares? 

My undergraduate dissertation [2] was an IoT home energy monitoring and control system. It used ESP32 and Raspberry Pi Pico W nodes sending MQTT messages to a Raspberry Pi hub with a Node-RED dashboard. In its validation table (Section 4.3), three requirements were not met: handling network failures gracefully, ensuring data security across communication, and alerting users to critical conditions. I want to go back to those gaps now that I have the CDA, GDA and cloud stack from this course.

This is also something other people should care about. Homes increasingly rely on energy dashboards and automated control, and a device that shows as online while its data is stale or replayed is a quiet failure that nobody notices. The project is related to my TELE 7945 work on intrusion detection, but it is separate: that project works at the device level on ESP32-C6 boards, using boot integrity, physical tamper and network signals, and this one is an application-level check on the CDA, GDA and Ubidots.



## How - Expected Technical Approach

```mermaid
flowchart LR
    CDA["Constrained Device App (Python)<br/>Power, temperature, humidity<br/>Simulated HVAC, humidifier and LED"]
    MQTT["Local Mosquitto broker"]
    GDA["Gateway Device App (Java)<br/>Device health and actuation rules"]
    STORE[("Persistent local files<br/>Latest telemetry, performance and health")]
    UBI["Ubidots<br/>Time-series dashboard and event rules"]

    CDA -->|"MQTT over TLS: readings, heartbeat and actuator responses"| MQTT
    MQTT -->|"MQTT over TLS: telemetry by device ID"| GDA
    GDA -->|"MQTT over TLS: device-specific command"| MQTT
    MQTT -->|"MQTT over TLS: command to the named device"| CDA
    GDA -->|"Save latest received and internal samples"| STORE
    GDA -->|"HTTPS: publish readings and gateway performance"| UBI
    UBI -->|"MQTT over TLS: cloud event writes an actuation value"| GDA
```

The Python Constrained Device Application (CDA) will send simulated power, temperature, and humidity readings and its processor and memory readings. Each power reading will also carry a session ID and a sequence number. This builds on the edge, gateway, and cloud architecture in King’s course text [3]. The Java Gateway Device Application (GDA) will track readings by device ID: a small gap or a repeated sequence can mark a device suspect, while a longer gap or sustained silence can raise an alert. Repeated readings will not refresh the liveness timer. The GDA will save the latest sensor readings, CDA processor and memory measurements, gateway processor, memory and disk measurements, and device health to files that remain available after a restart.

The gateway will use **HTTP over TLS (HTTPS)** to send telemetry to Ubidots and **MQTT over TLS** to receive events from Ubidots and to communicate with the CDA. The CDA will use a local temperature threshold to switch its simulated HVAC. The GDA will use a separate humidity rule to command the simulated humidifier. In Ubidots, a power threshold will write to the LED actuation variable. The gateway will route that event to the named CDA, which will apply the simulated LED command and report the response. This separates the local, gateway, and cloud sources of actuation.

### MoSCoW priorities

| Priority | Scope |
| --- | --- |
| **Must have** | Two-way, encrypted CDA–GDA and GDA–Ubidots communication; both HTTPS and MQTT on the gateway; power, temperature, humidity, and system performance telemetry; persistent gateway files; device-specific MQTT topics and command responses; distinct CDA, GDA, and cloud actuation; heartbeat checks for repeats, gaps, and silence; an uninterrupted 1-hour run, automated tests, dashboard and cloud-event evidence, and the required write-ups and presentation. |
| **Should have** | Report detection delay and unnecessary alerts for a small, labeled set of normal and abnormal sample sequences. |
| **Could have** | Compare more than one silence threshold or add a second simulated device to the dashboard beyond the routing test. |
| **Won’t have this time** | Prototype mains switching or real load control, cloud deployment beyond Ubidots, or cryptographic attestation that a physical device itself is trustworthy. |


## Results - Expected Outcomes

An uninterrupted run of at least 1 hour will aim to show at least 30 samples per collected sensor or performance variable, including separate CDA and GDA performance readings. The logs should show at least 2 actuator events from each source: the CDA’s own rule, the GDA’s own rule, and Ubidots. I will capture the time-series dashboard and a cloud event together with the corresponding gateway command and CDA response. I will also check that the latest samples can still be read from disk after a gateway restart.

I will use labeled test inputs to check normal sequences, repeated readings, gaps, silence, and recovery. An integration test will check that a command reaches the intended device and not the other device. This demonstrates application-level freshness monitoring on the course stack. It does not establish hardware identity or show that the readings themselves cannot be falsified.


## References

[1] A. Hariri, N. Giannelos, and B. Arief, "Selective forwarding attack on IoT home security kits," in *Computer Security* (Lecture Notes Comput. Sci.), S. Katsikas et al., Eds. Cham, Switzerland: Springer, 2020, pp. 360–373, doi: 10.1007/978-3-030-42048-2_23.

[2] S. Patwardhan, "IoT-based home energy monitoring and control system," B.Eng. (Hons.) thesis, Dept. Elect. Electron. Eng., Univ. Nottingham, Nottingham, U.K., 2024. [Online]. Available: https://github.com/sohampatwardhan/IoT-Home-Energy-Monitoring-Control

[3] A. King, *Programming the Internet of Things*. Sebastopol, CA, USA: O’Reilly Media, 2021. [Online]. Available: https://www.oreilly.com/library/view/programming-the-internet/9781492081401/


EOF.
