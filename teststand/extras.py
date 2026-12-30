"""Seek bar and extra player buttons, against stand-in players."""
import subprocess,time,re,sys,os
P='com.zohaib.lockclock'; R='teststand/result'; os.makedirs(R,exist_ok=True)
def adb(*a):
    r=subprocess.run(['adb',*a],capture_output=True,text=True,errors='replace'); return r.stdout+r.stderr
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
    if not buttons()[0]: print('   no buttons, card:',[v for v in views()][:3],flush=True); show()
    xs,y=buttons(); sh('input tap %d %d'%(xs[i],y[0])); time.sleep(3.2)
def shot(n):
    with open('%s/%s.png'%(R,n),'wb') as f: f.write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def obeyed(): return [l.split()[-1] if 'Station' not in l else 'Create Station' for l in log() if l.startswith('OBEY')]
def install(apk):
    adb('uninstall',P); print(apk,adb('install','-g',apk).strip()[-60:])
    for _ in range(5): # the uninstall's clean-up can come late and take the access away again
        sh('cmd notification allow_listener %s/%s.MediaNotificationListener'%(P,P)); time.sleep(4)
        if P in sh('settings get secure enabled_notification_listeners'): break
    sh('appops set %s SYSTEM_ALERT_WINDOW allow'%P)
A='com.apple.android.music'; N='stand.normal'; PL='stand.Player'
adb('root'); time.sleep(3); adb('wait-for-device'); sh('svc power stayon true; settings put system screen_off_timeout 1800000; settings put secure immersive_mode_confirmations confirmed')
print(adb('install','-g','normal.apk').strip()[-60:])
install('prev.apk'); adb('install','-g','apple.apk')
start(N,PL,'transport'); time.sleep(20)
print('== the build he tried (5deff82)')
start(A,PL,'keysnolist'); seek(A,.6,'before: bar not movable when seeking is not listed',works=False); check('before: nothing was even sent',not any('seek' in l or 'ff' in l for l in log()))
install('new.apk')
print('== player that obeys (like Spotify)'); start(N,PL,'transport'); seek(N,.6,'seek',3,2500); seek(N,.1,'seek back',3,2500)
n=len(buttons()[0])
for i in (0,1,5,6,7): tapx(i)
check('extras, once each',obeyed()[-5:]==['Favorite','Shuffle','Repeat','Autoplay','Station'] or obeyed()[-5:]==['Favorite','Shuffle','Repeat','Autoplay','Create Station'],obeyed()); check('all buttons still there',len(buttons()[0])==n==8,n); check('one seek each',sum(o.startswith('seek') for o in obeyed())==2)
sh('setprop log.tag.LockClock DEBUG')
print('== player that ignores other apps, takes keys'); start(A,PL,'keys'); seek(A,.6,'seek forward',7); seek(A,.8,'seek forward again',6); seek(A,.25,'seek back',7); shot('extras_keys_before')
tapx(1); check('shuffle by its notification',obeyed()[-1:]==['Shuffle'],obeyed()[-3:]); check('row kept',len(buttons()[0])==8)
tapx(0); check('favorite taken off (player refuses)',len(buttons()[0])==7,len(buttons()[0])); shot('extras_keys_after')
tapx(3); tapx(2); check('pause and previous',obeyed()[-2:]==['pause','previous'],obeyed()[-3:])
print('== same, and does not list seeking (new)'); sh('setprop log.tag.LockClock DEBUG'); start(A,PL,'keysnolist'); seek(A,.6,'seek although not listed',7)
print('\n'.join('      '+l.split('LockClock',1)[1] for l in sh('logcat -d -s LockClock:D').splitlines() if 'LockClock' in l))
print('== same, but reports a move only 4 s later'); start(A,PL,'keyslate'); seek(A,.6,'seek with late reports',26,6000); check('bar still movable, nothing remembered','seek3' not in sh('cat /data/data/com.zohaib.lockclock/shared_prefs/*.xml'))
print('== same, and refuses fast-forward'); sh('setprop log.tag.LockClock INFO'); start(A,PL,'keysnoff'); check('favorite stays off',len(buttons()[0])==7); seek(A,.6,'song not moved',10,works=False); shot('extras_noseek')
seek(A,.6,'bar is only a display now',3,works=False); check('no more keys sent for it',sum('ff' in l for l in log())<=1,[l for l in log() if 'ff' in l])
print('== real Media3 player that rejects other apps'); print(adb('uninstall',A).strip(),adb('install','-g','m3.apk').strip()[-60:]); install('new.apk')
sh('setprop log.tag.LockClock DEBUG'); start(A,'stand.M3','x'); n=len(buttons()[0]); print('  buttons',n); print('  notification',re.findall(r'\[\d\] "([^"]*)"',sh('dumpsys notification --noredact').split('pkg='+A,1)[-1])[:8]); shot('extras_media3')
seek(A,.6,'seek forward',8); seek(A,.8,'seek forward again',6); seek(A,.25,'seek back',8)
xs=n
for i,w in ((0,'Favorite'),(n-1,'Repeat')):
    tapx(i); check(w,obeyed()[-1:]==[w],obeyed()[-3:])
check('row kept',len(buttons()[0])==n); 
mid=1+(n-3-1)//2 if n>3 else 1
tapx(mid); check('pause','pause' in obeyed()[-1:],obeyed()[-2:])
print('\n'.join('     '+l for l in log()[-45:]))
def conn(): return [l for l in log() if l.startswith('CONNECT com.zohaib')]
def moved(): return [l for l in log() if l.startswith('MOVED')]
def upd(apk): print(apk,adb('install','-r','-g',apk).strip()[-20:])
print('== real Media3 1.11.1 player with its own default rules'); sh('setprop log.tag.LockClock INFO'); install('given.apk')
start(A,'stand.M3','default'); seek(A,.6,'build he has (seek-retry): only the key presses get through',9); print('     ',conn(),len(moved()),'jumps'); check('old build: plain seek refused, not trusted',len(moved())>2 and any('trusted=false' in l for l in conn()) and not any('trusted=true' in l for l in conn()))
print('-- updated over it, player never restarted'); upd('new.apk'); sh('setprop log.tag.LockClock DEBUG'); sh('logcat -c'); show()
seek(A,.6,'seek forward',3,3000); seek(A,.2,'seek back',3,3000); print('     ',conn(),moved()); check('trusted now',any('trusted=true' in l for l in conn())); check('one jump per drag',len(moved())==2)
print('\n'.join('      '+l.split('LockClock',1)[1] for l in sh('logcat -d -s LockClock:D').splitlines() if 'introduced' in l or 'seek' in l))
print('-- clean install, both restarted'); install('new.apk'); start(A,'stand.M3','default'); seek(A,.7,'seek forward',3,3000); check('trusted',any('trusted=true' in l for l in conn())); shot('extras_media3_default')
print('-- player restarted while Lock Clock stays'); sh('am force-stop '+A); time.sleep(2); sh('logcat -c'); sh('am start-foreground-service -n %s/stand.M3 --es mode default'%A); time.sleep(4); show(); seek(A,.5,'seek forward',3,3000); check('trusted',any('trusted=true' in l for l in conn()))
print('-- paused'); xs,y=buttons(); tapx(1+(len(xs)-3-1)//2 if len(xs)>3 else 1); before=pos(A); b=[v for v in views() if v[0]=='ScrubBar'][0]; dp=int(re.search(r'(\d+)\s*$',sh('wm density').strip())[1])/160
sh('input swipe %d %d %d %d 400'%(b[1]+(b[3]-b[1])//2,(b[2]+b[4])//2,b[1]+10*dp+(b[3]-b[1]-20*dp)*.2,(b[2]+b[4])//2)); time.sleep(3); check('seek while paused',abs(pos(A)-40000)<3000,(before,pos(A)))
print('\n'.join('     '+l for l in log()[-15:]))
c=sh('logcat -d -b crash'); print('CRASH:',c[-1500:])
open('%s/media_session.txt'%R,'w').write(sh('dumpsys media_session'))
sys.exit(0 if all(res) and P not in c else 1)
