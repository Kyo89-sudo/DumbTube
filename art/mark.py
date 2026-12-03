# Genera le icone DumbTube (marchio originale: "D" ambra con play ritagliato)
import subprocess, sys

def mark(x, y, s, opacity=1.0, mono=None):
    """Marchio nel box (x,y) lato s. Il play è ritagliato con una mask (trasparente)."""
    k = s / 100.0
    fill = mono if mono else "url(#amber)"
    return f'''
  <g transform="translate({x},{y}) scale({k})" opacity="{opacity}">
    <mask id="cut{int(x)}{int(y)}" maskUnits="userSpaceOnUse" x="0" y="0" width="100" height="100">
      <rect width="100" height="100" fill="#fff"/>
      <path d="M41 35.5 L65 50 L41 64.5 Z" fill="#000" stroke="#000" stroke-width="5" stroke-linejoin="round"/>
    </mask>
    <path d="M24 17 H50 A33 33 0 0 1 50 83 H24 Z" fill="{fill}" stroke="{fill}" stroke-width="8"
          stroke-linejoin="round" mask="url(#cut{int(x)}{int(y)})"/>
  </g>'''

DEFS = '''<defs>
    <linearGradient id="amber" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#FFC14D"/><stop offset="1" stop-color="#FF6B3D"/>
    </linearGradient>
    <linearGradient id="bg" x1="0" y1="0" x2="0.6" y2="1">
      <stop offset="0" stop-color="#1E2636"/><stop offset="1" stop-color="#0D1118"/>
    </linearGradient>
  </defs>'''

def svg(w, h, body):
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">{DEFS}{body}</svg>'

files = {
  # icona launcher: tile scura arrotondata + marchio
  "app_icon.svg": svg(320, 320, f'<rect x="0" y="0" width="320" height="320" rx="72" fill="url(#bg)"/>' + mark(55, 55, 210)),
  # banner Fire TV 640x360: marchio + scritta
  "app_banner.svg": svg(640, 360,
      '<rect width="640" height="360" fill="url(#bg)"/>' + mark(58, 105, 150) +
      '<text x="228" y="205" font-family="Inter" font-weight="800" font-size="68" fill="#F4F6FA" letter-spacing="-1.5">Dumb<tspan dx="-12" fill="#FF9A45">Tube</tspan></text>'),
  # logo nell'intestazione (trasparente)
  "app_logo.svg": svg(180, 180, mark(10, 10, 160)),
  "app_logo_semi_red.svg": svg(180, 180, mark(10, 10, 160, 0.85)),
  "app_logo_semi_grey.svg": svg(180, 180, mark(10, 10, 160, 0.85, "#C9CED8")),
}
for name, data in files.items():
    open(name, "w").write(data)
    png = name.replace(".svg", ".png")
    subprocess.run(["rsvg-convert", name, "-o", png], check=True)
print("ok")
