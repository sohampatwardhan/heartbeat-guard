# Lab Module 12 - Semester Project Proposal

## Description

My project is a home energy monitoring and control system with a check on whether its devices can be trusted. A simulated energy device (the CDA) sends power, temperature and humidity readings to the gateway (the GDA) together with a heartbeat. The GDA checks the heartbeats for gaps in the sequence, repeated messages and long silences, keeps the latest data and each device's state in a local store, shows the device's health in Ubidots, and sends a control command back to the device when something looks wrong. Ubidots can also send an event back to the GDA, which turns it into a command for the CDA. I will demonstrate it by replaying and dropping messages on purpose.



## What - The Problem 

In a home energy system, the controller makes decisions from the readings it receives, for example switching a load on or off. If a device's messages are dropped, replayed or stop arriving, the dashboard can still show the device as online with old data, and any automatic control acts on a false picture. A simple "last seen" heartbeat does not solve this. Researchers have shown that an attacker can let the heartbeats through and block everything else, so the device looks connected while it does nothing [1].

The difficulty is that messages also go missing for ordinary reasons, such as a weak Wi-Fi link. The checker has to put up with a normal amount of loss and still catch a replay, a gap or a silent device. This project builds a small checker for that and measures how well it does.



## Why - Who Cares? 

My undergraduate dissertation [2] was an IoT home energy monitoring and control system. It used ESP32 and Raspberry Pi Pico W nodes sending MQTT messages to a Raspberry Pi hub with a Node-RED dashboard. In its validation table (Section 4.3), three requirements were not met: handling network failures gracefully, ensuring data security across communication, and alerting users to critical conditions. I want to go back to those gaps now that I have the CDA, GDA and cloud stack from this course.

This is also something other people should care about. Homes increasingly rely on energy dashboards and automated control, and a device that shows as online while its data is stale or replayed is a quiet failure that nobody notices. The project is related to my TELE 7945 work on intrusion detection, but it is separate: that project works at the device level on ESP32-C6 boards, using boot integrity, physical tamper and network signals, and this one is an application-level check on the CDA, GDA and Ubidots.



## How - Expected Technical Approach

```mermaid
flowchart LR
    subgraph EDGE["Edge tier"]
        direction TB
        CDA["CDA (Python)<br>3 sensors: power,<br>temperature, humidity<br>heartbeat builder<br>actuators: HVAC and LED"]
        ATK["Attack script (demo only)<br>replay / drop / block"]
    end

    BROKER["MQTT broker<br>(Mosquitto)"]

    subgraph GATE["Gateway tier"]
        direction TB
        GDA["GDA (Java)<br>heartbeat checker:<br>gap / repeat / silence<br>state: OK, SUSPECT, ALERT"]
        STORE[("Local store<br>latest data, last seq,<br>state per device")]
    end

    subgraph CLOUD["Cloud tier"]
        UBI["Ubidots<br>power, state,<br>missed count, alert"]
    end

    CDA -->|"MQTT + TLS: readings + heartbeat<br>(id, seq, last seq, time)"| BROKER
    BROKER -->|"MQTT + TLS"| GDA
    GDA -->|"MQTT + TLS: control command"| BROKER
    BROKER -->|"MQTT + TLS"| CDA
    ATK -.->|"interferes with messages"| BROKER
    GDA <--> STORE
    GDA -->|"HTTPS: state + readings"| UBI
    UBI -->|"MQTT + TLS: cloud event<br>(actuation variable)"| GDA
```

The CDA simulates a power reading every few seconds, reads two more sensors (temperature and humidity), and sends them with a heartbeat that carries the device id, a sequence number, the number of the last message it sent, and a timestamp. The messages go over MQTT with TLS through a Mosquitto broker to the GDA. The GDA checks each heartbeat for three things: a gap in the sequence numbers, a repeated number (a replay), and a timer running out with nothing received (silence). It keeps a state for the device (OK, SUSPECT or ALERT), and a few missed messages in a row are tolerated so that normal packet loss does not cause alerts.

The GDA keeps the latest readings, the CDA and GDA performance data, and the last sequence number and state of each device in a local store, so the checker can pick up where it left off after a restart. It publishes the state and readings to Ubidots over HTTPS, and receives cloud events from Ubidots over MQTT, so it speaks two protocols and the link to the cloud goes both ways. It can send a control command back to the CDA, for example to switch the emulated HVAC or LED actuator to a safe state. That command has two sources: the checker's own ALERT, and an Ubidots event on the missed-count or alert variable that writes an actuation variable the GDA subscribes to. A small attack script replays and drops messages so I can show the checker reacting. The protocols and details may change during implementation. If there is time, a stronger version could chain the heartbeats together with hashes [3], but the sequence-number version comes first.



## Results - Expected Outcomes 

If everything works, the GDA will flag a replayed heartbeat, a dropped message and a silent device within a few heartbeat intervals, and Ubidots will show the device change from OK to SUSPECT or ALERT. The control command will switch the emulated actuator to a safe state when the device is flagged. With normal levels of packet loss, the checker should stay in OK without raising false alerts.

One run of an hour or more will produce at least 30 samples of each kind of data and the actuator events from both sources, with screenshots from Ubidots. I will also write unit tests for the heartbeat builder and for the checker's states (gap, repeat, silence and recovery).

I will measure how many of the attacks are caught, how long detection takes, and how many false alerts appear when the attack script drops a controlled share of the messages (for example 3%, 5% and 10%). I will report medians and counts of lost messages, not just averages, because a few slow messages can distort an average. The project uses a simulated device, so it shows the idea works on the course stack but does not replace encryption or authentication. What I expect to learn is how much loss a heartbeat check can tolerate before it either misses attacks or cries wolf.



## References

[1] A. Hariri, N. Giannelos, and B. Arief, "Selective forwarding attack on IoT home security kits," in *Computer Security* (Lecture Notes Comput. Sci.), S. Katsikas et al., Eds. Cham, Switzerland: Springer, 2020, pp. 360–373, doi: 10.1007/978-3-030-42048-2_23.

[2] S. Patwardhan, "IoT-based home energy monitoring and control system," B.Eng. (Hons.) thesis, Dept. Elect. Electron. Eng., Univ. Nottingham, Nottingham, U.K., 2024. [Online]. Available: https://github.com/sohampatwardhan/IoT-Home-Energy-Monitoring-Control

[3] C. Jin, Z. Yang, M. van Dijk, and J. Zhou, "Proof of aliveness," in *Proc. 35th Annu. Comput. Secur. Appl. Conf. (ACSAC)*, San Juan, PR, USA, Dec. 2019, pp. 1–16, doi: 10.1145/3359789.3359827.



EOF.
