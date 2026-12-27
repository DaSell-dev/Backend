"""v2.template.html 에 로고 04 SVG를 넣어 'DaSell Design v2.html'을 만든다."""
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parent / "logo"
# 로고 04 워드마크가 있는 영역 (1200 보드 기준)
WORDMARK_BOX = "330 250 540 470"


def inner(svg: str) -> str:
    return re.sub(r"^.*?<svg[^>]*>|</svg>\s*$", "", svg.strip(), flags=re.S)


def main() -> None:
    icon = inner((ASSETS / "icon-04.svg").read_text())
    logo = inner((ASSETS / "logo-04.svg").read_text())
    logo = re.sub(r'<rect x="0" y="0" width="1200" height="1200"[^>]*/>', "", logo)
    mark = lambda h: f'<svg viewBox="{WORDMARK_BOX}" height="{h}" role="img" aria-label="DaSell">{logo}</svg>'
    out = (HERE / "v2.template.html").read_text()
    out = out.replace("{{ICON_INNER}}", icon)
    out = out.replace("{{WORDMARK_SMALL}}", mark(30))
    out = out.replace("{{WORDMARK_BIG}}", mark(240))
    lock = lambda f: re.sub(r"<!--.*?-->", "", (ASSETS / f).read_text(), flags=re.S)
    out = out.replace("{{LOCKUP_LIGHT}}", lock("lockup-04.svg")).replace("{{LOCKUP_DARK}}", lock("lockup-04-dark.svg"))
    dest = HERE.parent / "DaSell Design v2.html"
    dest.write_text(out)
    print(dest, len(out))


if __name__ == "__main__":
    main()
