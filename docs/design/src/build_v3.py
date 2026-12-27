"""v2 템플릿의 스타일·아이콘 위에 v3.screens.html(페르소나 리뷰 회의 반영 화면)을 붙여 'DaSell Design v3.html'을 만든다."""
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parent / "logo"
WORDMARK_BOX = "330 250 540 470"


def inner(svg: str) -> str:
    return re.sub(r"^.*?<svg[^>]*>|</svg>\s*$", "", svg.strip(), flags=re.S)


def main() -> None:
    tpl = (HERE / "v2.template.html").read_text()
    head, _ = tpl.split('<div class="board">', 1)
    screens = (HERE / "v3.screens.html").read_text()
    out = head.replace("<title>DaSell 디자인 v2</title>", "<title>DaSell 디자인 v3</title>")
    out += '<div class="board">\n' + screens + "\n</div>\n</body>\n</html>\n"
    icon = inner((ASSETS / "icon-04.svg").read_text())
    logo = inner((ASSETS / "logo-04.svg").read_text())
    logo = re.sub(r'<rect x="0" y="0" width="1200" height="1200"[^>]*/>', "", logo)
    out = out.replace("{{ICON_INNER}}", icon)
    out = out.replace("{{WORDMARK_SMALL}}", f'<svg viewBox="{WORDMARK_BOX}" height="30" role="img" aria-label="DaSell">{logo}</svg>')
    dest = HERE.parent / "DaSell Design v3.html"
    dest.write_text(out)
    print(dest, len(out), out.count('class="frame'))


if __name__ == "__main__":
    main()
