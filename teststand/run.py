# Checks the music card buttons against stand-in players (also after the seek change).
import subprocess,time,re,sys,os
P='com.zohaib.lockclock'; os.makedirs('result',exist_ok=True)
def adb(*a):
    r=subprocess.run(['adb',*a],capture_output=True,text=True,errors='replace'); return r.stdout+r.stderr
sh=lambda c:adb('shell',c)
def buttons():
    """centres of the music card's visible buttons, from the view tree"""
    stack=[];card=None;out=[]
    for l in sh('dumpsys activity '+P+'/.ClockActivity').splitlines():
        m=re.match(r'^(\s*)([\w.$]+)\{\w+ (\S)\S* \S+ (-?\d+),(-?\d+)-(-?\d+),(-?\d+)',l)
        if not m: continue
        ind=len(m[1]); x,y,r,b=map(int,m.group(4,5,6,7))
        while stack and stack[-1][0]>=ind: stack.pop()
        if card is not None and not any(s[4]=='card' for s in stack): card=None
        px,py,vis=(stack[-1][1],stack[-1][2],stack[-1][3]) if stack else (0,0,True)
        vis=vis and m[3]=='V'; tag='card' if m[2].endswith('MusicCard') else ''
        if tag: card=1
        stack.append((ind,px+x,py+y,vis,tag))
        if card and vis and m[2].endswith('ImageButton'): out.append((px+(x+r)//2,py+(y+b)//2))
    return out
def tap(i,name):
    b=buttons()
    if len(b)<3: print('  no buttons found',b); return False
    sh('input tap %d %d'%b[i]); print('  tap',name,b[i]); return True
def scenario(label,pkg,mode,expect):
    for p in ('com.apple.android.music','stand.normal',P): sh('am force-stop '+p)
    time.sleep(1); sh('logcat -c')
    sh('am start-foreground-service -n %s/stand.Player --es mode %s'%(pkg,mode)); time.sleep(2)
    sh('input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard'); sh('am start -n '+P+'/.ClockActivity'); time.sleep(6)
    print('==',label)
    ok=True
    for i,n in ((1,'pause'),(1,'play'),(2,'next'),(0,'previous')):
        ok&=tap(i,n); time.sleep(6)
        if n=='pause':
            with open('result/%s.png'%label,'wb') as f: f.write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
    log=[l.split('STAND')[1][3:].strip() for l in sh('logcat -d -s STAND:I').splitlines() if 'STAND' in l and '):' in l or ' STAND ' in l]
    print('\n'.join('   '+l for l in log))
    got=[l.split()[-1] for l in log if 'OBEY' in l]
    good=got==expect; print('  ',label,'obeyed:',got,'expected:',expect,'PASS' if good else 'FAIL'); return good
def install(apk):
    adb('uninstall',P); print(apk,adb('install','-g',apk).strip()[-80:])
    sh('cmd notification allow_listener %s/%s.MediaNotificationListener'%(P,P)); sh('appops set %s SYSTEM_ALERT_WINDOW allow'%P)
adb('root'); time.sleep(3); adb('wait-for-device'); sh('svc power stayon true; settings put system screen_off_timeout 1800000')
for a in ('apple.apk','normal.apk'): print(a,adb('install','-g',a).strip()[-60:])
all4=['pause','play','next','previous']; A='com.apple.android.music'; N='stand.normal'; res=[]
install('old.apk')
res.append(scenario('old_1.3_apple_ignores_transport',A,'keys',[]))
res.append(scenario('old_1.3_normal',N,'transport',all4))
install('new.apk')
for l,p,m in (('new_apple_keys',A,'keys'),('new_apple_notification_only',A,'notif'),('new_apple_transport_only',A,'transport'),
              ('new_normal',N,'transport'),('new_normal_slow_skip',N,'slow'),('new_other_keys_only',N,'keys'),('new_other_notification_only',N,'notif')):
    res.append(scenario(l,p,m,all4))
crash=sh('logcat -d -b crash'); print('CRASH:',crash[-1500:])
sys.exit(0 if all(res) and P not in crash else 1)
# run again for the build that introduces itself to Apple Music
