from pathlib import Path
import cv2 as c, numpy as np, subprocess as sp, sys, os, math
from PIL import Image,ImageFont,ImageDraw
from scipy.io import wavfile
from functools import lru_cache
os.chdir(Path(__file__).parent)
c.setNumThreads(3)
R=48000
lime=(32,251,210);white=(245,247,247);black=(14,11,8)
driver=c.resize(c.imread('driver.png'),(1920,1080))
tile=c.imread('tiles.png')
N=len(tile)//2
pics=[tile[y+4:y+N-4,x+4:x+N-4] for y in (0,N) for x in (0,N)]+[c.imread('../work/ev.png')]
def plan(short,en):
 def s(t,k,h,d,a,b):return (t,k,h.split('|')[en],d.split('|')[en],a,b)
 gps='electric_en' if en else 'electric'
 tune='tune_en' if en else 'finals'
 shots=[s(0,'C0','V8 FÜRS E-AUTO|V8 FOR YOUR EV','Sound vom Handy|Sound from your phone','sport-v8/2',1),
 s(1.5,'C1','ECHTE FAHRT|REAL DRIVE','GPS + Sensoren|GPS + motion sensors','sport-v8/2',3),
 s(3,'C2','GANGWECHSEL|GEAR SHIFTS','Automatik oder von Hand|Automatic or manual','sport-v8/2',5)]
 if short:
  return shots+[
  s(4.5,'gps','DEIN TEMPO.|YOUR SPEED.','Der V8 folgt dir.|The V8 follows your lead.',gps,8.8 if en else 8.3),
  s(10,'gps','DEIN SOUND.|YOUR SOUND.','Auch bei ausgeschaltetem Display.|Even with the screen off.',gps,14.3 if en else 13.8),
  s(14.5,'mix','MEHR BLUBBERN.|MORE BURBLE.','Tonlage und Klang anpassen|Adjust pitch and tone',tune,1 if en else 23.8),
  s(20,'hundred','0 AUF 100|0 TO 100','Sprint auf dem Sofa|A sprint from your sofa','hundred',5.75),
  s(27.5,'rev','M24 FakeMotor|M24 FakeMotor','Elektro fahren. V8 hören.|Drive electric. Hear a V8.','rev',4.15)]
 return shots+[
 s(4.5,'rev','V8 SPORT|SPORT V8','Gas geben im Stand|Rev it in neutral','rev',2.7),
 s(9.5,'P4','STROM IM AKKU.|BATTERY POWER.','Acht Zylinder im Ohr.|Eight cylinders in your ears.','rumble-v8/1',1),
 s(13,'gps','ECHTE FAHRT|REAL DRIVE','Handy vor der Fahrt fixieren.|Mount your phone before driving.',gps,8.8 if en else 8.3),
 s(18,'P1','DU GIBST STROM.|YOU ACCELERATE.','Der V8 dreht hoch.|The V8 revs up.','sport-v8/3',1),
 s(21,'gps','DU ROLLST AUS.|YOU COAST.','Die Drehzahl fällt.|The revs drop.',gps,21.5 if en else 21),
 s(25,'C0','DEIN MIX|YOUR MIX','Klang in Echtzeit ändern|Tune the sound live','classic-v8/2',1),
 s(27,'mix','MEHR BLUBBERN.|MORE BURBLE.','Tonlage und Klang anpassen|Adjust pitch and tone',tune,1 if en else 23.8),
 s(33,'P0','V8 GROLLEN|RUMBLE V8','Tief und rau|Low and rough','rumble-v8/2',1),
 s(36,'P2','DIESEL-PICKUP|DIESEL PICKUP','Hörst du das Nageln?|Hear that clatter?','diesel-pickup/2',1),
 s(39,'P3','RAUMSCHIFF|STARSHIP','Sechs Gänge bis ins All.|Six gears to orbit.','starship/4-fahrt-full',2),
 s(43,'C2','VOLLGAS|FULL THROTTLE','Zurück zum klassischen V8|Back to the classic V8','classic-v8/2',3),
 s(45,'hundred','0 AUF 100|0 TO 100','Sprint auf dem Sofa|A sprint from your sofa','hundred',5.65),
 s(52.5,'rev','V8 SPORT|SPORT V8','Noch ein Gasstoß.|One more rev.','rev',4.15),
 s(55,'P1','ELEKTRO FAHREN.|DRIVE ELECTRIC.','V8 hören.|Hear a V8.','sport-v8/3',3),
 s(57.5,'end','M24 FakeMotor|M24 FakeMotor','Der V8 für dein E-Auto.|V8 sound for your EV.','rumble-v8/2',5)]
@lru_cache(None)
def source(a):
 if '/' in a:
  return str(next(Path('../../core/build/wav').glob(a+'*.wav')))
 return '../work/'+a+'.webm'
@lru_cache(None)
def samples(a):
 return np.frombuffer(sp.check_output(['ffmpeg','-loglevel','fatal','-i',source(a),'-vn','-ar','48000','-ac','1','-f','f32le','-']),np.float32)
def soundtrack(shots,duration,path):
 out=np.zeros(duration*R)
 rng=np.random.default_rng(42)
 for (t,k,h,d,a,b),end in zip(shots,[z[0] for z in shots[1:]]+[duration]):
  i=int(R*t);l=int(R*end)-i
  raw=samples(a)[round(b*R):][:l]
  assert len(raw)==l,a
  v=raw/(np.std(raw)+1e-8)*.21
  v[:720]*=np.linspace(0,1,720)
  m=round(R*(.36 if end==duration else .025))
  v[-m:]*=np.linspace(1,0,m)
  out[i:i+l]+=v
  if k.startswith('C') or k=='end' or t in (4.5,33,36,39,45):
   j=i+int(.16667*R);x=np.arange(19200)/R
   out[j:j+len(x)]+=.73*np.sin(6.283*(48*x+3.6*(1-np.exp(-43*x))))*np.exp(-13*x)+rng.normal(size=len(x))*.32*np.exp(-78*x)
   x=np.linspace(0,1,7200)
   out[j-len(x):j]+=np.convolve(rng.normal(size=len(x)),np.ones(13)/13,'same')*.39*x**3
 out=.89*np.tanh(out*1.35)
 wavfile.write(path,R,(32767*out).astype(np.int16))
 return np.std(out.reshape(-1,160),axis=1)
@lru_cache(None)
def mask(s,size,width,font):
 while True:
  f=ImageFont.truetype('C:/Windows/Fonts/'+font+'.ttf',size)
  if f.getlength(s)<width-6:break
  size-=1
 im=Image.new('L',(width+10,size*2));ImageDraw.Draw(im).text((5,5),s,font=f,fill=255,anchor='lt')
 return np.asarray(im.crop(im.getbbox()))[:,:,None].astype('f')/255
def txt(im,x,y,s,size,width,color=white,font='impact',center=False):
 m=mask(s,size,width,font);h,w=m.shape[:2]
 if center:x-=w//2
 z=im[y:y+h,x:x+w];z[:]=z*(1-m)+np.float32(color)*m
def cover(pic,w,h,p=0):
 H,W=pic.shape[:2];r=min(W/w,H/h)/(1+p)
 x=int((W-w*r)/2);y=int((H-h*r)/2)
 return c.resize(pic[y:H-y,x:W-x],(w,h))
def logo(im,x,y,color=white):
 for i in range(3):
  u=x+i*19;c.fillConvexPoly(im,np.int32([[u,y+39],[u+13,y],[u+26,y],[u+13,y+39]]),lime)
 txt(im,x+79,y,'M24 FakeMotor',49,405,color,'arialbi')
def wave(im,x,y,w,lev,ix,color=lime):
 for j,z in enumerate(lev[ix*10:ix*10+120:2]):
  h=int(88*z)+1;u=x+j*w//60
  c.line(im,(u,y-h),(u,y+h),color,max(3,w//110))
@lru_cache(None)
def card(k,h,d,num):
 im=np.full((640,820,3),lime if num%2 else white,np.uint8)
 im[9:363,9:-9]=cover(pics[int(k[1])],802,354)
 c.rectangle(im,(9,9),(210,77),black,-1)
 txt(im,26,26,'M24 / %02d'%num,38,172,lime,'consolab')
 txt(im,32,390,h,132,752,black)
 txt(im,35,546,d,52,745,black,'arialbd')
 return im
def slam(im,stack,t,short):
 X,Y=(540,1290) if short else (1350,532)
 for i,arr in enumerate(stack):
  last=i==len(stack)-1
  a=max(0,1-t*6) if last else 0
  b=max(0,1-abs(t-.2)*14) if last else 0
  angle=[6,-5,1.5][i]+a*16
  mat=c.getRotationMatrix2D((410,320),angle,1+.63*a-.048*b)
  mat[:,2]+=[X-410+int(380*a),Y-320+int(-970*a*a+14*b)+15*(len(stack)-i-1)]
  if not last and (t>=.16 or i<len(stack)-2):
   arr=arr.copy();arr[:]=arr[0,0];arr[12:365,12:-12]=(37,33,28)
  c.warpAffine(arr,mat,(im.shape[1],im.shape[0]),dst=im,borderMode=c.BORDER_TRANSPARENT)
 if .16<=t<.46:
  p=(t-.16)/.3
  for u in range(32):
   ang=u*2.4;v=np.array([455*math.cos(ang),355*math.sin(ang)])
   def pt(s):return tuple(np.int32([X,Y]+v*s))
   c.line(im,pt(1.19+p*.4),pt(1.19+p*.4+.14*(1-p)),lime,3,c.LINE_AA)
@lru_cache(None)
def clock(a):
 v=np.loadtxt(sp.check_output(['ffprobe','-loglevel','error','-select_streams','a','-show_entries','frame=pts_time,nb_samples','-of','csv=p=0',source(a)]).splitlines(),delimiter=',')
 return np.r_[0,v[:-1,1].cumsum()/44100],v[:,0]
def capture(a,b,n,preview):
 x,y=clock(a);v=c.VideoCapture(source(a));v.set(0,np.interp(b,x,y)*1000)
 ok,f=v.read();assert ok
 for j in range(n):
  if preview and j!=n//2:continue
  target=np.interp(b+j/30,x,y)*1000
  while v.get(0)<target-17:
   ok,f=v.read();assert ok
  yield j,f
 v.release()
def frame(k,h,d,t,p,f,stack,lev,ix,en,short):
 if k.startswith('C'):
  im=cover(driver,1920,1080,.024*p)
  if short:
   z=np.full((1920,1080,3),black,np.uint8)
   z[:1080]=im[:,:1080];im=z
   logo(im,300,1790)
  else:logo(im,970,65)
  slam(im,stack,t,short)
  wave(im,240 if short else 1020,1720 if short else 997,630,lev,ix)
 elif k.startswith('P') or k=='end':
  if k=='end':
   im=cover(driver,1920,1080,.018*p)
   x=957
  else:
   im=np.full((1080,1920,3),black,np.uint8)
   im[:,670:]=cover(pics[int(k[1])],1250,1080,.12*p)
   fade=np.linspace(0,1,345)[None,:,None]
   im[:,670:1015]=im[:,670:1015]*fade+np.asarray(black)*(1-fade)
   x=82;logo(im,x,80)
  w=850 if k=='end' else 710
  txt(im,x,380,h,162,w,lime,'arialbi' if k=='end' else 'impact')
  txt(im,x,571,d,65,w,white,'arialbd')
  wave(im,x,749,w,lev,ix)
 else:
  im=np.full((1920,1080,3) if short else (1080,1920,3),(13,10,7),np.uint8)
  note={'gps':['GPS-DEMO','GPS DEMO'],'mix':['KLANG','SOUND'],'hundred':['SIMULATION']*2,'rev':['IM STAND','NEUTRAL']}[k][en]
  if k=='rev' and en:
   f=f.copy()
   f[525:556,320:400]=f[525:556,316:317]
   txt(f,360,533,'RPM',21,72,(195,187,175),'arialbd',True)
  if short:
   logo(im,72,78)
   txt(im,845,83,note,36,310,lime,'consolab',True)
   if k in ('gps','mix'):
    top=95 if k=='gps' else 100
    limit=715 if k=="gps" else 804
    im[204:204+round(limit*1.5)]=c.resize(f[top:top+limit],(1080,round(limit*1.5)))
   else:
    y2=585 if k=='hundred' else 637
    r=c.resize(f[193:y2],(1080,round((y2-193)*1.5)))
    im[441:441+len(r)]=r
    txt(im,540,273,'V8 SPORT' if k=='rev' and not en else 'SPORT V8' if k=='rev' else 'CLASSIC V8' if en else 'V8 KLASSISCH',67,950,white,'consolab',True)
    wave(im,102,1250,880,lev,ix)
   txt(im,540,1480,h,138,955,lime,'impact',True)
   txt(im,540,1660,d,58,958,white,'arialbd',True)
   c.rectangle(im,(65,1810),(65+int(949*ix/900),1816),lime,-1)
  else:
   logo(im,80,74)
   txt(im,82,316,note,46,600,lime,'consolab')
   txt(im,78,408,h,154,624)
   txt(im,82,608,d,52,630,lime,'arialbd')
   wave(im,83,865,590,lev,ix)
   if k=='gps':r=f[99:806]
   elif k=='mix':r=f[98:804]
   else:r=f[193:585 if k=='hundred' else 637]
   w=1060 if k in ('gps','mix') else int(1090+60*p)
   r=c.resize(r,(w,round(len(r)*w/720)),interpolation=c.INTER_CUBIC)
   y=540-len(r)//2;x=1322-w//2
   im[y:y+len(r),x:x+w]=r
   if k in ('hundred','rev'):
    for i in range(3):c.line(im,(780+i*27,925),(806+i*27,857),lime,16)
    txt(im,891,872,'V8 SPORT' if k=='rev' and not en else 'SPORT V8' if k=='rev' else 'CLASSIC V8' if en else 'V8 KLASSISCH',48,750,white,'arialbi')
 if ix and t<.2 and not k.startswith('C') and ix!=300:
  X=int((im.shape[1]+570)*t/.2)
  c.line(im,(X,0),(X-480,len(im)),lime,64)
 return im
def render(short,en,preview):
 duration=30 if short else 60
 name='Final-M24-'+('Play-' if short else 'Redline-')+str(duration)+('-EN' if en else '-DE')
 shots=plan(short,en);wav='../work/'+name+'.wav'
 lev=soundtrack(shots,duration,wav)
 lev=np.pad(lev,(0,120))
 if not preview:
  size='1080x1920' if short else '1920x1080'
  proc=sp.Popen(f'ffmpeg -loglevel error -y -f rawvideo -pix_fmt bgr24 -s {size} -r 30 -i - -i {wav} -c:v libx264 -preset veryfast -crf 15 -pix_fmt yuv420p -g 60 -af volume=-1.2dB,alimiter=limit=0.66:attack=5:release=60:level=false:latency=true -c:a aac -b:a 192k -movflags +faststart {name}.mp4'.split(),stdin=sp.PIPE)
 stack=[];thumb=[];srt=''
 def stamp(t):return '00:%02d:%02d,%03d'%(t//60,t%60,round(t%1*1000))
 for i,((start,k,h,d,a,b),end) in enumerate(zip(shots,[z[0] for z in shots[1:]]+[duration])):
  n=round((end-start)*30)
  if k.startswith('C'):stack.append(card(k,h,d,i+1))
  else:stack=[]
  srt+=f'{i+1}\n{stamp(start)} --> {stamp(end)}\n{h}\n{d}\n\n'
  gen=capture(a,b,n,preview) if '/' not in a else [(j,None) for j in ([n//2] if preview else range(n))]
  for j,f in gen:
   ix=round(start*30)+j
   im=frame(k,h,d,j/30,j/n,f,stack,lev,ix,en,short)
   if preview:thumb.append(c.resize(im,(180,320) if short else (400,225),interpolation=c.INTER_AREA))
   else:proc.stdin.write(im)
 if preview:
  m=4 if short else 3
  c.imwrite('../work/'+name+'.jpg',c.vconcat([c.hconcat(thumb[i:i+m]) for i in range(0,len(thumb),m)]))
 else:
  proc.stdin.close();assert proc.wait()==0
  Path(name+('.en' if en else '.de')+'.srt').write_text(srt,encoding='utf8')
 print(name,flush=True)
if __name__=='__main__':
 for en in (0,1):
  for short in (True,False):render(short,en,'preview' in sys.argv)



