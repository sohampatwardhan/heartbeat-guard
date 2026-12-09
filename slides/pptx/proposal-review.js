// PowerPoint version of the proposal review deck (same content as ../proposal-review.tex).
// Layouts, colors and fonts come from the shared design system (see ../../design-system.lock).
//
//   make pptx            (fetches the design system, installs pptxgenjs, builds, post-processes)
const path = require("path");
const pptxgen = require("pptxgenjs");

const DS = process.env.DESIGN_SYSTEM_DIR
  ? path.join(process.env.DESIGN_SYSTEM_DIR, "design-system")
  : path.join(__dirname, "..", ".design-system", "design-system");
const { setup } = require(path.join(DS, "powerpoint", "layouts.js"));

const pres = new pptxgen();
const { C, MX, CW } = setup(pres);
pres.title = "Heartbeat Check for a Home Energy System";
pres.author = "Soham Patwardhan";

const add = (masterName) => pres.addSlide({ masterName });
const bullet = (text, opts = {}) => ({ text, options: Object.assign({ bullet: true, breakLine: true }, opts) });
const last = (item) => {
  delete item.options.breakLine;
  return item;
};
// Footnote at the bottom left of a slide that cites a reference (full entries are on the References slide).
const footnote = (slide, text) =>
  slide.addText(text, {
    x: MX, y: 6.85, w: CW - 1.4, h: 0.4, fontSize: 11, italic: true, color: C.text2, margin: 0, valign: "middle",
    isTextBox: true, objectName: "Footnote",
  });
const REF1 = "[1] A. Hariri, N. Giannelos, and B. Arief, \u201CSelective forwarding attack on IoT home security kits,\u201D Computer Security, Springer, 2020, pp. 360\u2013373.";
const REF2 = "[2] S. Patwardhan, \u201CIoT-based home energy monitoring and control system,\u201D B.Eng. project dissertation, Univ. Nottingham, 2024.";
const REF3 = "[3] C. Jin, Z. Yang, M. van Dijk, and J. Zhou, \u201CProof of aliveness,\u201D in Proc. ACSAC, San Juan, PR, USA, Dec. 2019, pp. 1\u201316.";
const diagram = (name) => path.join(__dirname, "..", "diagrams", name);

// 1. Title
let s = add("Title");
s.addNotes("Name, program (MS Cyber-Physical Systems), project name: Heartbeat Guard. One line: it checks whether the devices in a home energy system can still be trusted, using the CDA, GDA and Ubidots from this course. About 15 seconds.");
s.addText("Heartbeat Check for a Home Energy System", { placeholder: "title" });
s.addText(
  [{ text: "Semester project proposal review", options: { breakLine: true } }, { text: "TELE 6530 Connected Devices" }],
  { placeholder: "subtitle" }
);
s.addText("Soham Patwardhan  |  Northeastern University  |  December 8, 2026", { placeholder: "author" });

// 2. What: the problem
s = add("Title and Body");
s.addNotes("A home energy system acts on readings: turn the HVAC on or off, shed load. A plain last-seen heartbeat only says the device is talking, not that messages are fresh, in order or complete. An attacker can pass heartbeats through and block or replay the rest (Hariri et al. [1], selective forwarding). Then the gateway trusts stale data and cannot tell an attack from normal packet loss. End on the question: can the gateway tell loss from replay, and act on it? About 1 minute.");
s.addText("What: the problem", { placeholder: "title" });
s.addText(
  [
    bullet("A home energy system makes decisions from readings sent by devices (turn the HVAC on or off, shed load)."),
    bullet("A plain \"last seen\" heartbeat only says a device is talking. It does not say the messages are fresh, in order, or complete."),
    bullet("An attacker can keep passing heartbeats while blocking or replaying everything else [1]."),
    bullet("The gateway then trusts stale data and cannot tell an attack from normal packet loss."),
    { text: "Question: can the gateway tell loss from replay, and act on it?", options: { bold: true, bullet: false, paraSpaceBefore: 14 } },
  ],
  { placeholder: "body" }
);
footnote(s, REF1);

// 3. Why I care
s = add("Title and Body");
s.addNotes("My undergraduate dissertation [2] built a home energy monitor: ESP32 and Pico W nodes, MQTT to a Raspberry Pi hub. Section 4.3, Validation of Specifications, marks three requirements as not met: handling network failures gracefully, securing data across the communication path, and alerting the user. This project goes after those gaps with the course stack, so it is a follow-on. TELE 7945 is related but separate: device level on ESP32-C6 boards, while this is an application-level check on the CDA, GDA and Ubidots. If asked whether it is the same project: different layer, different boards, different code. About 1 minute.");
s.addText("Why I care", { placeholder: "title" });
s.addText(
  [
    bullet("My undergraduate project [2] built a home energy monitor: ESP32 and Pico W nodes, MQTT to a Raspberry Pi hub."),
    bullet("Three of the requirements from my undergraduate project dissertation were left unmet:"),
    bullet("handling network failures gracefully", { indentLevel: 1 }),
    bullet("securing data across the communication path", { indentLevel: 1 }),
    bullet("alerting the user", { indentLevel: 1 }),
    bullet("This project goes after those gaps with the CDA, GDA and Ubidots from this course."),
    last(bullet("Related to my MS Cyber-Physical Systems project, but separate: that is device-level on ESP32-C6, this is an application-level check.")),
  ],
  { placeholder: "body" }
);
footnote(s, REF2);

// 4. How: system block diagram, drawn with native shapes on the light gray panel
s = add("Diagram");
s.addNotes("Walk it left to right. CDA (Python): three sensors (a simulated power reading, plus temperature and humidity), builds the heartbeat, drives two emulated actuators, HVAC and LED. MQTT broker (Mosquitto) in the middle; readings and heartbeat go through it, and the control command comes back through it. All MQTT links use TLS. GDA (Java): the heartbeat checker with states OK, SUSPECT, ALERT, and a local store that keeps the latest data plus the last sequence number and state per device, so a restart does not cause a false gap or repeat. The GDA speaks two protocols: MQTT with the CDA and for cloud events, and HTTPS to publish state and readings to Ubidots. The Ubidots link is two-way: an Ubidots event on the missed count or alert writes an actuation variable, the GDA receives it over MQTT and turns it into a command for the CDA. The dashed attack script (demo only) replays, drops or blocks messages. Heartbeat fields: device id, sequence number, last sequence number, time. The power reading is new simulated data; say that plainly. About 1 minute 30 seconds.");
s.addText("How: system block diagram", { placeholder: "title" });
{
  const boxW = 2.0;
  const boxH = 1.25;
  const rowY = 2.5;
  const node = (name, x, y, w, h, lines, dashed) => {
    s.addShape(pres.ShapeType.roundRect, {
      x, y, w, h, rectRadius: 0.08,
      fill: { color: "FFFFFF" },
      line: { color: dashed ? "FF7A1A" : C.text1, width: 2, dashType: dashed ? "dash" : "solid" },
      objectName: name,
    });
    s.addText(
      lines.map((l, i) => ({ text: l, options: { bold: i === 0, breakLine: i < lines.length - 1 } })),
      { x, y, w, h, align: "center", valign: "middle", fontSize: 12, color: C.text1, margin: 0.05, isTextBox: true, objectName: name + " text" }
    );
  };
  const arrow = (x1, y1, x2, y2, color) => {
    s.addShape(pres.ShapeType.line, {
      x: Math.min(x1, x2), y: Math.min(y1, y2), w: Math.abs(x2 - x1), h: Math.abs(y2 - y1),
      flipH: x2 < x1, flipV: y2 < y1,
      line: { color, width: 2, endArrowType: "triangle", dashType: color === "FF7A1A" ? "dash" : "solid" },
    });
  };
  const label = (text, x, y, w) =>
    s.addText(text, { x, y, w, h: 0.5, align: "center", valign: "middle", fontSize: 12, color: C.text1, margin: 0, isTextBox: true });

  const cdaX = 0.95, brX = 4.4, gdaX = 7.85, ubiX = 10.9, ubiW = 1.6;
  node("CDA", cdaX, rowY, boxW, boxH, ["CDA (Python)", "power, temp., humidity", "heartbeat builder", "HVAC + LED actuators"]);
  node("MQTT broker", brX, rowY, boxW, boxH, ["MQTT broker", "(Mosquitto)"]);
  node("GDA", gdaX, rowY, boxW, boxH, ["GDA (Java)", "gap / repeat / silence", "OK, SUSPECT, ALERT"]);
  node("Ubidots", ubiX, rowY, ubiW, boxH, ["Ubidots", "power, state,", "missed count, alert"]);
  node("Local store", gdaX, 4.55, boxW, 1.1, ["Local store", "latest data,", "last seq, state"]);
  node("Attack script", brX, 4.55, boxW, 1.1, ["Attack script", "(demo only)", "replay / drop / block"], true);

  const up = rowY + 0.38, down = rowY + boxH - 0.38; // two parallel arrows per link
  arrow(cdaX + boxW, up, brX, up, "0B1F4B");
  arrow(brX, down, cdaX + boxW, down, "0B1F4B");
  arrow(brX + boxW, up, gdaX, up, "0B1F4B");
  arrow(gdaX, down, brX + boxW, down, "0B1F4B");
  arrow(gdaX + boxW, up, ubiX, up, "0B1F4B");
  arrow(ubiX, down, gdaX + boxW, down, "0B1F4B");
  arrow(gdaX + boxW / 2 - 0.2, rowY + boxH, gdaX + boxW / 2 - 0.2, 4.55, "0B1F4B");
  arrow(gdaX + boxW / 2 + 0.2, 4.55, gdaX + boxW / 2 + 0.2, rowY + boxH, "0B1F4B");
  arrow(brX + boxW / 2, 4.55, brX + boxW / 2, rowY + boxH, "FF7A1A");

  label("reading +\nheartbeat", cdaX + boxW, up - 0.55, brX - cdaX - boxW);
  label("control\ncommand", cdaX + boxW, down + 0.05, brX - cdaX - boxW);
  label("reading +\nheartbeat", brX + boxW, up - 0.55, gdaX - brX - boxW);
  label("control\ncommand", brX + boxW, down + 0.05, gdaX - brX - boxW);
  label("HTTPS:\nstate", gdaX + boxW, up - 0.55, ubiX - gdaX - boxW);
  label("MQTT:\nevent", gdaX + boxW, down + 0.05, ubiX - gdaX - boxW);
  s.addText("interferes", { x: brX + boxW / 2 + 0.1, y: 3.95, w: 1.2, h: 0.35, fontSize: 12, color: C.text1, margin: 0, isTextBox: true });
  s.addText("MQTT links use TLS", { x: 0.95, y: 1.95, w: 3, h: 0.35, fontSize: 12, color: C.text1, margin: 0, isTextBox: true });
}
s.addText(
  [
    { text: "The heartbeat travels with each reading: device id, sequence number, last sequence number, time.", options: { breakLine: true } },
    { text: "The GDA keeps its state in a local store and speaks two protocols: MQTT and HTTPS. Ubidots events come back to the GDA and become commands for the CDA." },
  ],
  { placeholder: "caption" }
);

// 5. How: what the GDA checks
s = add("Two Columns");
s.addNotes("Gap: the sequence number jumps ahead, so messages were lost or blocked. Repeat: a sequence number seen before, so a possible replay. Silence: no heartbeat before the timer runs out. A few misses are tolerated because normal loss happens, so a single miss does not raise an alert. States: OK to SUSPECT on a problem, back to OK when heartbeats return in order, SUSPECT to ALERT if it stays bad, back to OK after a while of good heartbeats. On ALERT the GDA sends a control command so the emulated HVAC and LED actuators go to a safe state; a cloud event from Ubidots can trigger a command the same way, which gives the two kinds of actuator events the course asks for. Not decided yet, be honest: the heartbeat interval, how many misses count as a few, and the silence timer; I will pick values from the first test runs. About 1 minute 15 seconds.");
s.addText("How: what the GDA checks", { placeholder: "title" });
s.addText(
  [
    { text: "Three checks", options: { bold: true, bullet: false, breakLine: true } },
    { text: "Gap:", options: { bullet: true, bold: true } },
    { text: " sequence jumps ahead, so messages were lost or blocked", options: { bullet: true, breakLine: true } },
    { text: "Repeat:", options: { bullet: true, bold: true } },
    { text: " a sequence number seen before, so a possible replay", options: { bullet: true, breakLine: true } },
    { text: "Silence:", options: { bullet: true, bold: true } },
    { text: " no heartbeat within the timer", options: { bullet: true, breakLine: true } },
    { text: "A few misses are tolerated, because normal loss happens.", options: { bullet: false, breakLine: true, paraSpaceBefore: 10 } },
    { text: "On ALERT the GDA sends a control command so the emulated HVAC and LED actuators go to a safe state. A cloud event from Ubidots can trigger the same kind of command.", options: { bullet: false, paraSpaceBefore: 6 } },
  ],
  { placeholder: "left" }
);
s.addImage({
  path: diagram("states.png"), x: MX + CW / 2 + 0.3, y: 1.85, w: 5.67, h: 5.67 / (1632 / 1290),
  altText: "State diagram: OK goes to SUSPECT on a gap, repeat or silence; SUSPECT goes back to OK when heartbeats return in order, or to ALERT if still bad after a few heartbeats; ALERT goes back to OK when heartbeats return in order for a while.",
});

// 6. How: a replay, step by step
s = add("Diagram");
s.addNotes("Heartbeat 41 arrives and the state is OK. Heartbeat 42 arrives. Then the attack script sends 41 again. The GDA has already seen 41, so it counts a repeat and the state goes to SUSPECT, shown in Ubidots. Open question: MQTT QoS 1 retries also produce duplicates, so I need a way to tell a retry from a real replay. Ideas to explain, not promise: compare against the last sequence number, or a hash chain (stretch goal, Jin et al. [3]). About 45 seconds.");
s.addText("How: a replay, step by step", { placeholder: "title" });
{
  const h = 4.1;
  const w = h * (2352 / 1311);
  s.addImage({
    path: diagram("replay.png"), x: MX + (CW - w) / 2, y: 1.9, w, h,
    altText: "Sequence diagram: the CDA sends heartbeat 41 and the GDA reports state OK to Ubidots. The CDA sends heartbeat 42. The attack script replays 41. The GDA sees 41 again, counts a repeat and reports state SUSPECT.",
  });
}
s.addText("Open question: MQTT QoS 1 retries also create duplicates. I need to tell those apart from a real replay.", { placeholder: "caption" });

// 7. Results
s = add("Title and Body");
s.addNotes("Replay, drop and silence are flagged within a few heartbeat intervals. Ubidots shows the state change and the emulated actuators go to a safe state. One run of an hour or more gives at least 30 samples of each variable, actuator events from the checker and from a cloud event, and the Ubidots screenshots. Unit tests cover the heartbeat builder and the checker states: gap, repeat, silence and recovery. The attack script drops a controlled share of messages, for example 3%, 5% and 10%. I will report attacks caught, detection time, false alerts and counts of lost messages, using medians and percentiles rather than means. Limits to say out loud: the device is simulated, and the Ubidots free plan allows 4,000 dots a day, 1 request per second, 3 devices and 10 variables per device. Loss is simulated by the attack script because tc netem is Linux-only and the CDA runs on macOS. Stretch goal: a hash chain over the heartbeats [3]. About 1 minute.");
s.addText("Results: what I expect and how I will measure it", { placeholder: "title" });
s.addText(
  [
    bullet("Replay, drop and silence are flagged within a few heartbeat intervals."),
    bullet("Ubidots shows the device state change; the emulated actuator goes to a safe state."),
    bullet("The attack script drops a controlled share of messages (for example 3%, 5% and 10%)."),
    bullet("I will report attacks caught, detection time (median and percentiles, not means), false alerts, and counts of lost messages."),
    bullet("One run of an hour or more gives 30+ samples per variable and actuator events from the checker and from a cloud event; unit tests cover the heartbeat builder and checker states."),
    bullet("Limits: the device is simulated, and the Ubidots free plan allows 4,000 dots per day, 1 request per second, 3 devices."),
    last(bullet("Stretch goal: a hash chain over the heartbeats [3].")),
  ],
  { placeholder: "body" }
);
footnote(s, REF3);

// 8. Plan
s = add("Title and Body");
s.addNotes("Revised after the Dec 8 review, which found the first plan missed some course requirements. Dec 9 to 11: three CDA sensors and the heartbeat, and the GDA local store. Dec 11 to 13: GDA checks and states, HTTPS publishing to Ubidots, and the Ubidots event that comes back to the GDA. Dec 13 to 15: attack script and tests. Dec 15 to 16: the one-hour run and screenshots. Dec 16 to 18: measurements, write-up and the final presentation, which gets a background slide. Scope is small on purpose; the proposal is a guide and the approach may change. About 30 seconds.");
s.addText("Plan to the Dec 18 deadline", { placeholder: "title" });
const plan = [
  ["Dec 9–11", "Three CDA sensors and heartbeat; GDA local store"],
  ["Dec 11–13", "GDA checks and states; HTTPS to Ubidots; Ubidots event to the GDA"],
  ["Dec 13–15", "Attack script; tests"],
  ["Dec 15–16", "One-hour run and screenshots"],
  ["Dec 16–18", "Measurements, write-up, final presentation (with a background slide)"],
];
const planRuns = [];
plan.forEach(([d, t]) => {
  planRuns.push({ text: d + "   ", options: { bold: true, bullet: false } });
  planRuns.push({ text: t, options: { bullet: false, breakLine: true, paraSpaceAfter: 6 } });
});
planRuns.push({
  text: "Scope is kept small on purpose: the proposal is a guide, and the approach may change.",
  options: { bullet: false, paraSpaceBefore: 14 },
});
s.addText(planRuns, { placeholder: "body" });

// 9. References
s = add("Title and Body");
s.addNotes("[1] Hariri et al., selective forwarding attack on IoT home security kits (2020). [2] My own undergraduate dissertation (Nottingham, 2024). [3] Jin et al., Proof of Aliveness (2019), for the stretch goal. Then take questions.");
s.addText("References", { placeholder: "title" });
s.addText(
  [
    { text: "[1] A. Hariri, N. Giannelos, and B. Arief, \u201CSelective forwarding attack on IoT home security kits,\u201D in ", options: { bullet: false, paraSpaceAfter: 8 } },
    { text: "Computer Security", options: { italic: true } },
    { text: " (Lecture Notes Comput. Sci.), S. Katsikas ", options: {} },
    { text: "et al.", options: { italic: true } },
    { text: ", Eds. Cham, Switzerland: Springer, 2020, pp. 360\u2013373, doi: 10.1007/978-3-030-42048-2_23.", options: { breakLine: true } },
    { text: "[2] S. Patwardhan, \u201CIoT-based home energy monitoring and control system,\u201D B.Eng. (Hons.) project dissertation, Dept. Elect. Electron. Eng., Univ. Nottingham, Nottingham, U.K., 2024. [Online]. Available: https://github.com/sohampatwardhan/IoT-Home-Energy-Monitoring-Control", options: { bullet: false, paraSpaceAfter: 8, breakLine: true } },
    { text: "[3] C. Jin, Z. Yang, M. van Dijk, and J. Zhou, \u201CProof of aliveness,\u201D in ", options: { bullet: false } },
    { text: "Proc. 35th Annu. Comput. Secur. Appl. Conf. (ACSAC)", options: { italic: true } },
    { text: ", San Juan, PR, USA, Dec. 2019, pp. 1\u201316, doi: 10.1145/3359789.3359827.", options: {} },
  ],
  { placeholder: "body" }
);

pres.writeFile({ fileName: path.join(__dirname, "..", "proposal-review.pptx") }).then((f) => console.log("wrote", f));
