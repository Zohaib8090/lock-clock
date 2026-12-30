"""Seek bar and extra buttons on a phone locked with a PIN."""
import subprocess,time,re,sys,os
P='com.zohaib.lockclock'; R='teststand/result'; os.makedirs(R,exist_ok=True)
def adb(*a):
  try:
    r=subprocess.run(['adb',*a],capture_output=True,text=True,errors='replace',timeout=40); return r.stdout+r.stderr
  except subprocess.TimeoutExpired: print('   TIMEOUT',a[-1][:80],flush=True); return ''
sh=lambda c:adb('shell',c)
def views():
    """visible views inside the music card: (class, x0, y0, x1, y1)"""
    stack=[]; out=[]
    for l in sh('dumpsys activity '+P+'/.ClockActivity').splitlines():
        m=re.match(r'^(\s*)([\w.$]+)\{\w+ (\S)\S* \S+ (-?\d+),(-?\d+)-(-?\d+),(-?\d+)',l)
        if not m: continue
        ind=len(m[1]); x,y,r,b=map(int,m.group(4,5,6,7))
        while stack and stack[-1][0]>=ind: stack.pop()
        px,py,vis,inc=stack[-1][1:] if stack else (0,0,True,False)
        vis=vis and m[3]=='V'; c=m[2].split('.')[-1]; inc=inc or c=='MusicCard'
        if inc and vis and r>x and b>y: out.append((c,px+x,py+y,px+r,py+b))
        stack.append((ind,px+x,py+y,vis,inc))
    return out
def buttons(): return sorted([(v[1]+v[3])//2 for v in views() if v[0]=='ImageButton']),[(v[2]+v[4])//2 for v in views() if v[0]=='ImageButton'][:1]
def log(): return [l.split('STAND')[1].split(':',1)[1].strip() for l in sh('logcat -d -s STAND:I').splitlines() if ' STAND' in l and '):' not in l.split('STAND')[0]]
def pos(pkg):
    d=sh('dumpsys media_session'); up=float(sh('cat /proc/uptime').split()[0])*1000
    i=d.find('package='+pkg); m=re.search(r'state=PlaybackState \{state=(\w*)\(?(\d)\)?, position=(\d+).*?speed=([\d.]+), updated=(\d+)',d[i:])
    return int(m[3])+(up-int(m[5]))*float(m[4]) if m else -1
def start(pkg,svc,mode):
    for p in ('com.apple.android.music','stand.normal',P): sh('am force-stop '+p)
    time.sleep(1); sh('logcat -c'); sh('am start-foreground-service -n %s/%s --es mode %s'%(pkg,svc,mode)); time.sleep(3)
    sh('input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard'); show()
def show():
    for _ in range(5):
        sh('am start -n '+P+'/.ClockActivity'); time.sleep(5)
        if any(v[0]=='MusicCard' for v in views()): break
        on=P in sh('settings get secure enabled_notification_listeners')
        print('   card not up yet; notification access:',on,'crash:',sh('logcat -d -b crash').strip()[-900:],flush=True)
        if not on: sh('cmd notification allow_listener %s/%s.MediaNotificationListener'%(P,P)) # the uninstall's clean-up took it away again
    if not any(v[0]=='ScrubBar' for v in views()):
        c=[v for v in views() if v[0]=='MusicCard'][0]; sh('input tap %d %d'%(c[1]+(c[3]-c[1])//4,c[2]+25)); time.sleep(1.5)
res=[]
def check(name,ok,info=''): res.append(ok); print('  ','PASS' if ok else 'FAIL',name,info,flush=True)
def seek(pkg,f,name,wait=5,tol=4000,works=True):
    b=[v for v in views() if v[0]=='ScrubBar']
    if not b: check(name,False,'no seek bar'); return
    b=b[0]; dp=int(re.search(r'(\d+)\s*$',sh('wm density').strip())[1])/160; y=(b[2]+b[4])//2
    x=lambda q:int(b[1]+10*dp+(b[3]-b[1]-20*dp)*q)
    p0=pos(pkg); t0=time.time(); sh('input swipe %d %d %d %d 400'%(x(p0/200000),y,x(f),y)); time.sleep(wait)
    now=pos(pkg); el=(time.time()-t0)*1000; near=abs(now-f*200000-el/2)<tol+el/2
    untouched=abs(now-p0-el)<2500
    check(name,near if works else untouched,'from %d s, wanted %d s, is %d s after %.1f s'%(p0/1000,f*200,now/1000,el/1000))
def tapx(i):
    xs,y=buttons(); sh('input tap %d %d'%(xs[i],y[0])); time.sleep(3.2)
def shot(n):
    with open('%s/%s.png'%(R,n),'wb') as f: f.write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def obeyed(): return [l.split()[-1] if 'Station' not in l else 'Create Station' for l in log() if l.startswith('OBEY')]
def install(apk):
    adb('uninstall',P); print(apk,adb('install','-g',apk).strip()[-60:])
    sh('cmd notification allow_listener %s/%s.MediaNotificationListener'%(P,P)); sh('appops set %s SYSTEM_ALERT_WINDOW allow'%P)
A='com.apple.android.music'; N='stand.normal'; PL='stand.Player'
adb('root'); time.sleep(3); adb('wait-for-device'); sh('svc power stayon true; settings put system screen_off_timeout 1800000; settings put secure immersive_mode_confirmations confirmed; setprop log.tag.LockClock DEBUG')
adb('install','-g','apple.apk'); install('new.apk'); time.sleep(5); sh('cmd notification allow_listener %s/%s.MediaNotificationListener'%(P,P))
def dump(n):
    shot(n); print('  ',n,sh('dumpsys window | grep mDreamingLockscreen').strip()[-60:],sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()[-60:],[(v[0],v[1:]) for v in views() if v[0] in('MusicCard','ScrubBar')],flush=True)
for name,lock in (('unlocked',False),('locked',True)):
    print('==',name)
    for p in (A,P): sh('am force-stop '+p)
    time.sleep(1); sh('logcat -c'); sh('am start-foreground-service -n %s/%s --es mode keysnolist'%(A,PL)); time.sleep(3)
    if lock: sh('settings put secure lock_screen_lock_after_timeout 0; settings put secure lockscreen.disabled 0; locksettings set-pin 1234'); sh('input keyevent KEYCODE_SLEEP'); time.sleep(8); sh('input keyevent KEYCODE_WAKEUP'); time.sleep(3); check('really locked','mDreamingLockscreen=true' in sh('dumpsys window') or 'isKeyguardShowing=true' in sh('dumpsys activity activities'),sh('dumpsys activity activities | grep -i keyguardshowing').strip()[:200])
    else: sh('input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard')
    sh('am start -n '+P+'/.ClockActivity'); time.sleep(6); dump(name+'_1_mini')
    c=[v for v in views() if v[0]=='MusicCard']
    if c: sh('input tap %d %d'%(c[0][1]+(c[0][3]-c[0][1])//4,c[0][2]+25)); time.sleep(2)
    dump(name+'_2_opened'); seek(A,.6,name+': seek',8); 
    if len(buttons()[0])==8: tapx(1); check(name+': shuffle',obeyed()[-1:]==['Shuffle'],obeyed()[-2:])
    else: check(name+': all buttons there',False,len(buttons()[0]))
    dump(name+'_3_after')
    print('\n'.join('      '+l.split('LockClock',1)[1][:300] for l in sh('logcat -d -s LockClock:D').splitlines() if 'LockClock' in l and 'ExtraDim' not in l),flush=True)
c=sh('logcat -d -b crash'); print('CRASH:',c[-1200:])
sys.exit(0 if all(res) and P not in c else 1)
# run again for the build that introduces itself to Apple Music
