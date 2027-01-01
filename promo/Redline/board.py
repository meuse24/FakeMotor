from redline import *
import base64,json
import longform
data={}
for duration in (120,60,30):
 short=duration==30
 for en in (0,1):
  name='Final-M24-'+('Play-30' if short else f'Redline-{duration}')+('-EN' if en else '-DE')
  v=c.VideoCapture(name+'.mp4')
  assert v.isOpened() and v.get(c.CAP_PROP_FRAME_COUNT)==duration*30
  if short:
   shots=plan(True,en)
  else:
   shots=[(t,k,h+' '+b,d,longform.label(t,k,en,duration==120),0)
          for t,k,h,b,d in longform.script(en,duration==120)]
  frames=[]
  for i,((start,k,h,d,a,b),end) in enumerate(zip(shots,[z[0] for z in shots[1:]]+[duration])):
   v.set(0,1000*(end-.27 if k=='hundred' else (start+end)/2))
   ok,f=v.read();assert ok
   small=c.resize(f,(234,416) if short else (480,270),interpolation=c.INTER_AREA)
   jpg=base64.b64encode(c.imencode('.jpg',small,[1,89])[1]).decode()
   sound={'electric':'GPS-Fahrt · V8 klassisch','finals':'Klangregler · V8 klassisch','rev':'Gasstoß · V8 Sport','hundred':'Sprint · V8 klassisch','sport-v8':'V8 Sport','classic-v8':'V8 klassisch','diesel-pickup':'Diesel-Pickup','rumble-v8':'V8 Grollen','starship':'Raumschiff','electric_en':'GPS drive · Classic V8','tune_en':'Sound · Classic V8'}
   if en:sound.update({'rev':'Sport V8','hundred':'Classic V8','sport-v8':'Sport V8','classic-v8':'Classic V8','diesel-pickup':'Diesel pickup','rumble-v8':'Rumble V8','starship':'Starship'})
   frames.append([start,end,h,d,sound[a.split('/')[0]] if short else a,jpg])
  data[name]=frames
  v.release()
Path('Storyboard.html').write_text('''<!doctype html><html lang="de"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>M24 FakeMotor • Redline 0.9.8</title>
<style>
*{box-sizing:border-box}body{background:#0b0d10;color:#eee;font:17px/1.5 Segoe UI, sans-serif;margin:3vw auto;width:min(94%,1320px)}h1{font:italic 950 clamp(28px,5vw,68px)/1 Arial;letter-spacing:-.05em;margin:20px 0}em,a,b{color:#d1fa20}p{max-width:780px}nav{display:flex;flex-wrap:wrap;gap:8px;margin:32px 0 16px}button{background:#191d21;color:white;cursor:pointer;border:none;padding:14px;font:bold 16px Segoe UI;text-align:left}nav button.on,button:hover{background:#d1fa20;color:#0a0c0e}video{display:block;width:100%;max-height:64vh;background:black}section{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,310px),1fr));gap:16px;margin:20px 0}section button{padding:0 0 16px}section button:hover,section button.on{outline:2px solid #d1fa20;background:#202529;color:white}img{width:100%;display:block;margin-bottom:12px}.portrait img{height:320px;object-fit:contain;background:#050609}span,b,small{display:block;padding:0 16px}small{color:#b4bdc8;font:14px/2 Consolas,monospace}footer{border-top:1px solid #444;padding:25px 0;color:#bdc5cc}</style>
<h1><em>///</em> M24 FakeMotor</h1>
<p>Sieben Motoren, zwei Songs und ein Rennen gegen die eigene Bestzeit. Wähle die Sprache und Länge. Die Szenenbilder springen direkt zur gewünschten Stelle.</p>
<nav id="tabs"></nav><video id="film" playsinline controls preload="metadata"></video>
<p id="info"></p><section id="shots"></section>
<footer>Vorschau 0.9.8 · Google Play · 25,5 von 30 Sekunden zeigen die App. Die GPS-Strecke ist simuliert. Für die Veröffentlichung das passende Video auf YouTube öffentlich oder nicht gelistet, einbettbar, ohne Werbung und ohne Altersbeschränkung bereitstellen. <a href="https://support.google.com/googleplay/android-developer/answer/9866151?hl=de">Vorgaben für Vorschauvideos</a></footer>
<script>const cuts='''+json.dumps(data,ensure_ascii=False)+''';
const names=Object.keys(cuts), video=document.querySelector('video'),grid=document.querySelector('section'),menu=document.querySelector('nav')
function show(i){
 let name=names[i],list=cuts[name],vertical=name.includes('Play-30')
 video.src=name+'.mp4'
 video.poster='data:image/jpeg;base64,'+list[vertical?2:0][5]
 document.querySelector('#info').textContent=(vertical?'Google Play · 9∶16 · 30 s':'Redline · 16∶9 · '+list[list.length-1][1]+' s')+'   /   Szene anklicken, um direkt zum Schnitt zu springen.'
 grid.className=vertical?'portrait':''
 grid.replaceChildren()
 Array.from(menu.children).forEach((el,j)=>el.classList.toggle('on',j===i))
 list.forEach(([a,b,h,d,s,jpg])=>{
 let el=document.createElement('button')
 el.innerHTML='<img alt="" src="data:image/jpeg;base64,'+jpg+'"><small>'+a+' – '+b+' s</small><b>'+h+'</b><span>'+d+'</span><small>♫ '+s+'</small>'
 el.onclick=()=>{video.currentTime=a;video.play();video.scrollIntoView({block:'center',behavior:'smooth'})}
 grid.append(el)})
 video.ontimeupdate=()=>list.forEach(([a,b],j)=>grid.children[j].classList.toggle('on',video.currentTime>=a&&video.currentTime<b))
}
names.forEach((name,i)=>{let b=document.createElement('button');b.textContent=(name.includes('Play-30')?'Google Play 30':'Redline '+name.split('-')[3])+' / '+name.slice(-2);b.onclick=()=>show(i);menu.append(b)})
show(0)</script></html>''',encoding='utf8')
