"""Run after editing site/index.html to refresh the static English page."""
from pathlib import Path
import re

site = Path(__file__).resolve().parents[1] / "site"
page = (site / 'index.html').read_text(encoding='utf-8')
page = page.replace('lang="de"', 'lang="en"', 1)
page = page.replace('Motorsound für Android mit GPS und OBD2', 'Engine sound simulator for Android with GPS and OBD2')
page = page.replace('Sieben Motoren im Simulator ausprobieren oder mit GPS und optionalem OBD2 im Auto hören.', 'Try seven engines in the simulator or drive with GPS and optional OBD2 in your car.')
page = re.sub(r'<meta name="description" .*?>', '<meta name="description" content="Hear seven synthesized engines on Android. Race the starting lights, tune your engine or drive with GPS, optional OBD2 and Android Auto.">', page)
page = page.replace('rel="canonical" href="https://meuse24.github.io/FakeMotor/"', 'rel="canonical" href="https://meuse24.github.io/FakeMotor/en.html"')
page = page.replace('property="og:url" content="https://meuse24.github.io/FakeMotor/"', 'property="og:url" content="https://meuse24.github.io/FakeMotor/en.html"')
page = page.replace('id="lang" href="en.html">DE', 'id="lang" href="./">EN').replace('class="brand" href="./"', 'class="brand" href="en.html"')
page = page.replace('media/trailer-de.webp', 'media/trailer-en.webp')
page = re.sub(r' data-en="([^"]*)">[^<]*(?=</)', lambda m: '>' + m[1], page)
for attr in ('src', 'alt'):
    page = re.sub(fr' {attr}="[^"]*" data-{attr}-en="([^"]*)"', lambda m: f' {attr}="{m[1]}"', page)
if ' data-en=' in page or ' data-src-en=' in page or ' data-alt-en=' in page:
    raise ValueError('Check untranslated elements')
(site / 'en.html').write_text(page.rstrip() + '\n', encoding='utf-8', newline='\n')
