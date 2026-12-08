"""Post-process the pptxgenjs output.

- Gives the body placeholders in the "Title and Body" and "Two Columns" layouts
  orange bullets (pptxgenjs cannot set list styles on a layout).
- Gives the bullets on the sample slides the same orange.
- Writes heartbeat-guard-template.potx (the real template) next to the sample deck.

Run from this folder after build-template.js.
"""
import re
import shutil
import tempfile
import zipfile
from pathlib import Path

SAMPLE = Path("heartbeat-guard-template-sample.pptx")
POTX = Path("heartbeat-guard-template.potx")
BULLET_LAYOUTS = {"Title and Body", "Two Columns"}

LSTSTYLE = (
    '<a:lstStyle>'
    '<a:lvl1pPr marL="342900" indent="-342900" algn="l">'
    '<a:buClr><a:schemeClr val="accent2"/></a:buClr><a:buFont typeface="Arial"/><a:buChar char="&#x2022;"/>'
    '<a:defRPr lang="en-US" sz="2000" dirty="0"><a:solidFill><a:schemeClr val="tx1"/></a:solidFill></a:defRPr></a:lvl1pPr>'
    '<a:lvl2pPr marL="685800" indent="-342900" algn="l">'
    '<a:buClr><a:schemeClr val="accent2"/></a:buClr><a:buFont typeface="Arial"/><a:buChar char="&#x2013;"/>'
    '<a:defRPr lang="en-US" sz="1800" dirty="0"><a:solidFill><a:schemeClr val="tx1"/></a:solidFill></a:defRPr></a:lvl2pPr>'
    '</a:lstStyle>'
)
BODY_SP = re.compile(r'(<p:sp>(?:(?!</p:sp>).)*?type="body"(?:(?!</p:sp>).)*?)<a:lstStyle>.*?</a:lstStyle>', re.S)


def patch_layout(xml: str) -> str:
    m = re.search(r'<p:cSld name="([^"]*)"', xml)
    if not m or m.group(1) not in BULLET_LAYOUTS:
        return xml
    return BODY_SP.sub(lambda mm: mm.group(1) + LSTSTYLE, xml)


def patch_slide(xml: str) -> str:
    return xml.replace('<a:buSzPct val="100000"/>', '<a:buClr><a:schemeClr val="accent2"/></a:buClr><a:buSzPct val="100000"/>')


def rewrite(src: Path, dst: Path, fix) -> None:
    with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zout:
        names = zin.namelist()
        names.sort(key=lambda n: n != "[Content_Types].xml")  # content types first
        for n in names:
            data = zin.read(n)
            data = fix(n, data)
            zout.writestr(n, data)


def fix_sample(name: str, data: bytes) -> bytes:
    if re.fullmatch(r"ppt/slideLayouts/slideLayout\d+\.xml", name):
        return patch_layout(data.decode("utf-8")).encode("utf-8")
    if re.fullmatch(r"ppt/slides/slide\d+\.xml", name):
        return patch_slide(data.decode("utf-8")).encode("utf-8")
    return data


def fix_potx(name: str, data: bytes) -> bytes:
    if name == "[Content_Types].xml":
        text = data.decode("utf-8")
        text = text.replace(
            "application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml",
            "application/vnd.openxmlformats-officedocument.presentationml.template.main+xml",
        )
        return text.encode("utf-8")
    return data


with tempfile.TemporaryDirectory() as tmp:
    patched = Path(tmp) / "patched.pptx"
    rewrite(SAMPLE, patched, fix_sample)
    shutil.copyfile(patched, SAMPLE)
    rewrite(patched, POTX, fix_potx)
print("wrote", SAMPLE, "and", POTX)
