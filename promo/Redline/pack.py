from pathlib import Path
import zipfile,csv,os,struct
os.chdir(Path(__file__).parent/'PlayStore')
alt=[
('Der M24-Fahrer und ein silbernes Elektroauto sind durch eine leuchtende Klangwelle verbunden.','A glowing sound wave connects the M24 driver and a silver electric car.'),
('Live-Modus mit simuliertem GPS-Signal. Der V8-Tacho zeigt Tempo, Gang, Drehzahl und Beschleunigung.','Live mode with simulated GPS. The V8 dashboard shows speed, gear, RPM and acceleration.'),
('Motorwahl mit sieben Motoren und ihren Temperaturen, vom klassischen V8 bis zur Yamaha Tracer 9 GT+.','The engine menu shows seven engines and their temperatures, from the classic V8 to the Yamaha Tracer 9 GT+.'),
('Die Werkstatt vergleicht Leistung und simulierte Sprintzeit des klassischen V8 in Serie und mit Stage 2.','The workshop compares power and simulated sprint times for the stock classic V8 and its Stage 2 tune.'),
('Simulierter Vollgas-Sprint mit Tacho, Schaltanzeige und Pedalen.','Simulated full-throttle sprint with speedometer, shift lights and pedals.'),
('Die Diagnose zeigt Tempo, Beschleunigung und Drehzahl beim simulierten Sprint.','Diagnostics charts show speed, acceleration and RPM during the simulated sprint.'),
('Setup mit Einstellungen für Motor, Klang, Getriebe und OBD2-Livedaten.','Setup with settings for the engine, sound, transmission and live OBD2 data.')]
dims={'phone':(1080,1920),'tablet-7':(1920,1080),'tablet-10':(2560,1440)}
for en,lang in enumerate(['de','en']):
 base=Path(lang)
 html=f"""<!doctype html><html lang="{lang}"><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1"><title>M24 FakeMotor • {lang.upper()}</title>
 <style>body{{background:#0b0e11;color:white;font:16px/1.45 Segoe UI,sans-serif;max-width:1280px;margin:4vw auto;padding:0 3vw}}h1{{font:italic 900 36px Arial;color:#cbff24}}section{{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,425px),1fr));gap:18px}}section.phone{{grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr))}}img{{display:block;width:100%;max-width:1024px}}figure{{margin:0}}a{{color:#cdff24}}figcaption{{padding:8px 0;color:#b8c2ca}}h2{{margin:2em 0 .6em}}</style>
 <h1>/// M24 FakeMotor · {lang.upper()}</h1><a href="alt-text.csv">Alt text · CSV</a>"""
 with (base/'alt-text.csv').open('w',encoding='utf-8-sig',newline='') as f:
  writer=csv.writer(f,delimiter=';');writer.writerow(['PNG','Width','Height','Alt text'])
  icon=(base/'icon.png').read_bytes()
  assert len(icon)<1048576 and struct.unpack('>IIBB',icon[16:26])==(512,512,8,6)
  writer.writerow(['icon.png',512,512,['M24 mit Drehzahlband','M24 with rpm bar'][en]])
  html+='<a href="icon.png"><img style="max-width:112px;margin-top:24px" src="icon.png" alt="M24"></a>'
  for dev,(w,h) in {'':(1024,500),**dims}.items():
   files=sorted((base/dev).glob('*.png')) if dev else [base/'feature-graphic.png']
   assert len(files)==(6 if dev else 1)
   html+=f'<h2>{dev.title() or "Feature graphic"} · {w} × {h}</h2><section class="{dev}">'
   for i,p in enumerate(files):
    data=p.read_bytes()
    assert len(data)<8000000 and struct.unpack('>IIBB',data[16:26])==(w,h,8,2),p
    txt=alt[i+1 if dev else 0][en];name=p.relative_to(base).as_posix()
    writer.writerow([name,w,h,txt])
    html+=f'<figure><a href="{name}"><img src="{name}" alt="{txt}"></a><figcaption>{txt}</figcaption></figure>'
   html+='</section>'
 (base/'index.html').write_text(html+'</html>',encoding='utf8')
 with zipfile.ZipFile(f'M24-Redline-GooglePlay-{lang.upper()}.zip','w',zipfile.ZIP_DEFLATED) as z:
  for p in sorted(base.rglob('*')):
   if p.is_file():z.write(p,p.relative_to(base))
  assert len(z.namelist())==23 and 'store-listing.txt' in z.namelist()
