"""v4.template.html에 시안용 사진(docs/design/photos, AI 생성)과 로고를 넣어 'DaSell Design v4.html'을 만든다."""
import base64
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
PHOTOS = HERE.parent / "photos"
ASSETS = HERE.parent / "logo"
WORDMARK_BOX = "330 250 540 470"


def main() -> None:
    out = (HERE / "v4.template.html").read_text()
    for name in set(re.findall(r"\{\{IMG:(\w+)\}\}", out)):
        data = base64.b64encode((PHOTOS / f"{name}.jpg").read_bytes()).decode()
        out = out.replace("{{IMG:%s}}" % name, "data:image/jpeg;base64," + data)
    logo = re.sub(r"^.*?<svg[^>]*>|</svg>\s*$", "", (ASSETS / "logo-04.svg").read_text().strip(), flags=re.S)
    logo = re.sub(r'<rect x="0" y="0" width="1200" height="1200"[^>]*/>', "", logo)
    out = out.replace("{{LOGO}}", f'<svg viewBox="{WORDMARK_BOX}" height="28" role="img" aria-label="DaSell">{logo}</svg>')
    dest = HERE.parent / "DaSell Design v4.html"
    dest.write_text(out)
    print(dest, len(out) // 1024, "KB,", out.count('class="f'), "frames")


if __name__ == "__main__":
    main()
