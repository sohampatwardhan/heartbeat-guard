// Builds the Heartbeat Guard PowerPoint template (theme + layouts) and a
// sample deck that shows every layout. See README.md in this folder.
//
// Usage (from this folder):
//   NODE_PATH=<dir with pptxgenjs> node build-template.js
//   python3 finish-template.py   (orange bullets in the layouts, then writes the .potx)
const pptxgen = require("pptxgenjs");
const { applyTheme } = require(process.env.PPTX_SKILL_DIR + "/scripts/apply_theme.js");

// Design system. Same colors and fonts as the Beamer slides.
const THEME = {
  name: "Heartbeat Guard",
  headFontFace: "Space Grotesk",
  bodyFontFace: "Inter",
  colors: {
    dk1: "0B1F4B", // navy: text, dark backgrounds
    lt1: "F7F8FB", // off-white: content slide background
    dk2: "16316E", // lighter navy: diagram boxes, panels
    lt2: "E8EEF8", // pale blue tint
    accent1: "FFB400", // gold: stripe, outlines, subtitles
    accent2: "FF7A1A", // orange: bullets, attack/alert
    accent3: "2F5DA8",
    accent4: "8FA3C7",
    accent5: "C7D2E6",
    accent6: "5B6B8C",
    hlink: "2F5DA8",
    folHlink: "5B6B8C",
  },
};

const pres = new pptxgen();
pres.layout = "LAYOUT_WIDE"; // 13.333 x 7.5 in
pres.theme = { headFontFace: THEME.headFontFace, bodyFontFace: THEME.bodyFontFace };
pres.title = "Heartbeat Guard template";
pres.author = "Soham Patwardhan";
const C = pres.SchemeColor;

const W = 13.333;
const H = 7.5;
const MX = 0.7; // side margin
const CW = W - 2 * MX; // content width

const darkBackground = () => ({
  rect: { x: 0, y: 0, w: W, h: H, fill: { color: C.text1 } },
});

// Title bar used on every content layout: navy bar with a gold stripe under it.
const titleBar = () => [
  { rect: { x: 0, y: 0, w: W, h: 1.3, fill: { color: C.text1 } } },
  { rect: { x: 0, y: 1.3, w: W, h: 0.07, fill: { color: C.accent1 } } },
  {
    placeholder: {
      options: {
        name: "title", type: "title", x: MX, y: 0.2, w: CW, h: 0.9,
        fontSize: 36, bold: true, color: C.background1, align: "left", valign: "middle", margin: 0,
      },
      text: "Slide title",
    },
  },
];

const bodyPh = (name, x, y, w, h, extra = {}) => ({
  placeholder: {
    options: Object.assign(
      { name, type: "body", x, y, w, h, fontSize: 20, color: C.text1, align: "left", valign: "top", margin: 0 },
      extra
    ),
    text: "Click to add text",
  },
});

const pageNumber = { x: W - 1.2, y: H - 0.55, w: 0.6, h: 0.3, color: C.text1, fontSize: 12, align: "right" };

// Layouts
pres.defineSlideMaster({
  title: "Title",
  objects: [
    darkBackground(),
    {
      placeholder: {
        options: {
          name: "title", type: "title", x: 0.9, y: 2.0, w: W - 1.8, h: 1.7,
          fontSize: 48, bold: true, color: C.background1, align: "left", valign: "bottom", margin: 0,
        },
        text: "Presentation title",
      },
    },
    bodyPh("subtitle", 0.9, 3.9, W - 1.8, 0.9, { fontSize: 24, color: C.accent1 }),
    bodyPh("author", 0.9, 5.7, W - 1.8, 0.9, { fontSize: 18, color: C.background1 }),
  ],
});

pres.defineSlideMaster({
  title: "Section",
  objects: [
    darkBackground(),
    bodyPh("kicker", 0.9, 2.6, W - 1.8, 0.6, { fontSize: 20, color: C.accent1 }),
    {
      placeholder: {
        options: {
          name: "title", type: "title", x: 0.9, y: 3.2, w: W - 1.8, h: 1.5,
          fontSize: 44, bold: true, color: C.background1, align: "left", valign: "top", margin: 0,
        },
        text: "Section title",
      },
    },
  ],
});

pres.defineSlideMaster({
  title: "Title Only",
  objects: titleBar(),
  slideNumber: pageNumber,
});

pres.defineSlideMaster({
  title: "Title and Body",
  objects: [...titleBar(), bodyPh("body", MX, 1.85, CW, 4.9)],
  slideNumber: pageNumber,
});

pres.defineSlideMaster({
  title: "Two Columns",
  objects: [
    ...titleBar(),
    bodyPh("left", MX, 1.85, CW / 2 - 0.3, 4.9),
    bodyPh("right", MX + CW / 2 + 0.3, 1.85, CW / 2 - 0.3, 4.9),
  ],
  slideNumber: pageNumber,
});

// Diagram: a navy panel so diagrams look the same on a light slide.
pres.defineSlideMaster({
  title: "Diagram",
  objects: [
    ...titleBar(),
    { rect: { x: MX, y: 1.8, w: CW, h: 4.3, fill: { color: C.text1 }, rectRadius: 0.12 } },
    bodyPh("caption", MX, 6.3, CW - 0.8, 0.7, { fontSize: 16 }),
  ],
  slideNumber: pageNumber,
});

pres.defineSlideMaster({
  title: "Closing",
  objects: [
    darkBackground(),
    {
      placeholder: {
        options: {
          name: "title", type: "title", x: 0.9, y: 2.6, w: W - 1.8, h: 1.3,
          fontSize: 48, bold: true, color: C.background1, align: "left", valign: "bottom", margin: 0,
        },
        text: "Questions?",
      },
    },
    bodyPh("contact", 0.9, 4.2, W - 1.8, 1.2, { fontSize: 20, color: C.accent1 }),
  ],
});

// Sample slides: one per layout, so the template can be checked at a glance.
const add = (masterName) => pres.addSlide({ masterName });

let s = add("Title");
s.addText("Heartbeat Guard", { placeholder: "title" });
s.addText("Template title slide", { placeholder: "subtitle" });
s.addText("Soham Patwardhan  |  Northeastern University  |  December 8, 2026", { placeholder: "author" });

s = add("Section");
s.addText("Part 1", { placeholder: "kicker" });
s.addText("Section divider", { placeholder: "title" });

s = add("Title Only");
s.addText("Title only", { placeholder: "title" });

s = add("Title and Body");
s.addText("Title and body", { placeholder: "title" });
s.addText(
  [
    { text: "First point stays short and plain", options: { bullet: true, breakLine: true } },
    { text: "Second point goes on its own line", options: { bullet: true, breakLine: true } },
    { text: "A sub-point is indented", options: { bullet: true, indentLevel: 1, breakLine: true } },
    { text: "Last point", options: { bullet: true } },
  ],
  { placeholder: "body" }
);

s = add("Two Columns");
s.addText("Two columns", { placeholder: "title" });
s.addText(
  [
    { text: "Left column", options: { bullet: true, breakLine: true } },
    { text: "Another point", options: { bullet: true } },
  ],
  { placeholder: "left" }
);
s.addText(
  [
    { text: "Right column", options: { bullet: true, breakLine: true } },
    { text: "Another point", options: { bullet: true } },
  ],
  { placeholder: "right" }
);

s = add("Diagram");
s.addText("Diagram on a navy panel", { placeholder: "title" });
s.addText("Caption or one-line takeaway goes here.", { placeholder: "caption" });

s = add("Closing");
s.addText("Questions?", { placeholder: "title" });
s.addText("name@example.com", { placeholder: "contact" });

(async () => {
  const out = "heartbeat-guard-template-sample.pptx";
  await pres.writeFile({ fileName: out });
  await applyTheme(out, THEME);
  console.log("wrote", out);
})();
