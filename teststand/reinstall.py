"""Does the music card come up after a fresh install and after an update, in the old and the new build?"""
import subprocess,time,sys
P='com.zohaib.lockclock'; N='stand.normal'
def adb(*a):
    r=subprocess.run(['adb',*a],capture_output=True,text=True,errors='replace'); return r.stdout+r.stderr
sh=lambda c:adb('shell',c)
allow=lambda:sh('cmd notification allow_listener %s/%s.MediaNotificationListener'%(P,P))
access=lambda:P in sh('settings get secure enabled_notification_listeners')
def card():
    sh('am force-stop '+P); sh('am start -n '+P+'/.ClockActivity'); time.sleep(4)
    return any('MusicCard{' in l and l.split('{')[1].split()[1][0]=='V' for l in sh('dumpsys activity '+P+'/.ClockActivity').splitlines())
adb('root'); time.sleep(3); adb('wait-for-device'); sh('svc power stayon true'); adb('install','-g','normal.apk')
sh('am start-foreground-service -n stand.normal/stand.Player --es mode transport'); time.sleep(2); sh('input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard')
bad=0
for apk in ('prev.apk','new.apk'):
    for i in range(4):
        adb('uninstall',P); adb('install','-g',apk); allow(); a0=access(); time.sleep(3); a1=access(); c=card()
        extra=''
        if not c: allow(); extra=' after giving access again: %s'%card()
        print(apk,'fresh install: access at once',a0,'3 s later',a1,'card',c,extra,flush=True)
        bad+=(not c and a1)
for i in range(5):
    apk=('new.apk','prev.apk')[i%2]; adb('install','-r','-g',apk); time.sleep(2); a=access(); c=card()
    print(apk,'update over the other: access',a,'card',c,flush=True); bad+=not c
print('missing although it had access:',bad); sys.exit(bad>0)
