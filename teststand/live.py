import subprocess,time,re,sys,os,io
from PIL import Image
P='com.zohaib.lockclock'; N='stand.normal'; R='teststand/result'; os.makedirs(R,exist_ok=True)
def adb(*a):
    r=subprocess.run(['adb',*a],capture_output=True,text=True,errors='replace'); return r.stdout+r.stderr
sh=lambda c:adb('shell',c)
def bar():
    stack=[]; card=0
    for l in sh('dumpsys activity '+P+'/.ClockActivity').splitlines():
        m=re.match(r'^(\s*)([\w.$]+)\{\w+ (\S)\S* \S+ (-?\d+),(-?\d+)-(-?\d+),(-?\d+)',l)
        if not m: continue
        ind=len(m[1]); x,y,r,b=map(int,m.group(4,5,6,7))
        while stack and stack[-1][0]>=ind: stack.pop()
        px,py,vis,inc=stack[-1][1:] if stack else (0,0,True,False)
        vis=vis and m[3]=='V'; inc=inc or m[2].endswith('LiveCard')
        if inc and vis and m[2].split('.')[-1] in('ProgressBar','SweepBar'): return m[2].split('.')[-1],(px+x,py+y,px+r,py+b)
        stack.append((ind,px+x,py+y,vis,inc))
    return None,None
def shot():
    return Image.open(io.BytesIO(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)).convert('RGB')
def fill(im,box):
    """columns of the bar that are lit in the accent colour, as (first,last) in % of its width"""
    x0,y0,x1,y1=box; best=[]
    for y in range(y0,y1):
        row=[im.getpixel((x,y)) for x in range(x0,x1)]
        lit=[i for i,p in enumerate(row) if max(p)>120 and max(p)-min(p)>50]
        if len(lit)>len(best): best=lit
    w=x1-x0
    return (round(100*best[0]/w),round(100*best[-1]/w)) if best else (0,0)
def frames():
    m=re.search(r'Total frames rendered: (\d+)',sh('dumpsys gfxinfo '+P)); return int(m[1]) if m else -1
def scenario(app,kind,want):
    for p in (N,P): sh('am force-stop '+p)
    time.sleep(1); sh('logcat -c')
    sh('am start-foreground-service -n %s/stand.Live --es kind %s'%(N,kind)); time.sleep(.5)
    sh('input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard'); sh('am start -n '+P+'/.ClockActivity'); time.sleep(5)
    fs=[]
    for _ in range(8): # the card is rebuilt on each update: wait for a laid-out one
        t,box=bar()
        if box is None or (box[2]>box[0] and box[3]>box[1]): break
        time.sleep(.2)
    if box:
        f0,t0=frames(),time.time()
        for i in range(5):
            im=shot(); fs.append(fill(im,box)); time.sleep(.45)
        rate=round((frames()-f0)/(time.time()-t0),1)
    else: im=shot(); rate='-'
    im.resize((im.width//3,im.height//3)).save('%s/%s_%s.png'%(R,app,kind))
    moved=len(set(fs))>=3
    grew=len(fs)>1 and fs[-1][1]>fs[0][1]
    ok={'none':t is None,'frozen':t=='ProgressBar' and len(set(fs))==1,'grows':t=='ProgressBar' and grew and all(a[1]<=b[1] for a,b in zip(fs,fs[1:])),
        'sweeps':t=='SweepBar' and moved}[want]
    log=[l.split('LIVE')[1][3:].strip() for l in sh('logcat -d -s LIVE:I').splitlines() if ' LIVE ' in l][:1]
    print(app,kind,'bar:',t,'lit %:',fs,'fps:',rate,log,'want',want,'PASS' if ok else 'FAIL',flush=True); return ok
def install(apk):
    adb('uninstall',P); print(apk,adb('install','-g',apk).strip()[-60:])
    sh('cmd notification allow_listener %s/%s.MediaNotificationListener'%(P,P)); sh('appops set %s SYSTEM_ALERT_WINDOW allow'%P)
adb('root'); time.sleep(3); adb('wait-for-device'); sh('svc power stayon true; settings put system screen_off_timeout 1800000; settings put secure immersive_mode_confirmations confirmed')
print(adb('install','-g','normal.apk').strip()[-60:]); res=[]
install('old.apk'); scenario('warmup','busy100','frozen'); time.sleep(25) # let the fresh emulator settle
for k,w in (('busy100','frozen'),('busy0','none'),('style_busy','frozen'),('percent','grows')): res.append(scenario('old',k,w))
install('new.apk')
for k,w in (('busy100','sweeps'),('busy0','sweeps'),('busy_updates','sweeps'),('style_busy','sweeps'),('percent','grows'),('style','grows'),
            ('style_segments','grows'),('timer','grows'),('timer_paused','frozen'),('call','none'),('navigation','none')): res.append(scenario('new',k,w))
c=sh('logcat -d -b crash'); print('CRASH:',c[-1500:])
sys.exit(0 if all(res) and P not in c else 1)
