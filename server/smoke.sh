#!/bin/bash
set -eu
diagnostics(){
    adb logcat -d -b crash -t 80 || true
    adb logcat -d -t 800 | grep -Ei 'AndroidRuntime|Fatal signal|GL shader|ANR in ir.makoos|GL program|EGL_BAD' | tail -65 || true
    adb exec-out screencap -p > preview-error.png || true
}
trap diagnostics ERR
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell wm size 720x1560
adb shell wm density 280
adb install apk/Makoos.apk
adb shell am start -W -n ir.makoos.game/com.example.MainActivity
sleep 20
for attempt in {1..10}; do
    adb shell pidof ir.makoos.game
    if adb shell uiautomator dump /sdcard/initial.xml && adb exec-out cat /sdcard/initial.xml > initial.xml && grep -q '<hierarchy' initial.xml; then
        break
    fi
    sleep 5
done
python3 - <<'END'
import re,subprocess,xml.etree.ElementTree as ET
for v in ET.parse("initial.xml").iter("node"):
    if v.get("package")=="android" and v.get("clickable")=="true" and v.get("class")=="android.widget.Button":
        x,y,a,b=map(int,re.findall(r'\d+',v.get("bounds")))
        subprocess.run(["adb","shell","input","tap",str((x+a)//2),str((y+b)//2)],check=True)
        break
END
for attempt in {1..15}; do
    sleep 4
    adb shell pidof ir.makoos.game
    adb shell rm -f /sdcard/screen.xml
    if adb shell uiautomator dump /sdcard/screen.xml && adb exec-out cat /sdcard/screen.xml > screen.xml && grep -q 'شروع رانندگی' screen.xml; then break; fi
done
adb logcat -d -s MakoosGL:I | tail -3
adb exec-out screencap -p > garage.png
python3 - <<'PY'
import re,subprocess,xml.etree.ElementTree as ET
import time
def open_panel(name,expected,filename):
    for v in ET.parse("screen.xml").iter("node"):
        if name in (v.get("text","")+" "+v.get("content-desc","")):
            x,y,a,b=map(int,re.findall(r'\d+',v.get("bounds")))
            subprocess.run(["adb","shell","input","tap",str((x+a)//2),str((y+b)//2)],check=True)
            for _ in range(3):
                time.sleep(6)
                with open(filename+".png","wb") as f:subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
                subprocess.run(["adb","shell","uiautomator","dump","/sdcard/"+filename+".xml"],check=True)
                labels=subprocess.check_output(["adb","exec-out","cat","/sdcard/"+filename+".xml"]).decode()
                if expected in labels:break
            else:
                subprocess.run(["adb","logcat","-d","-b","crash","-t","50"])
                raise AssertionError(filename)
            if filename=="preview-settings":
                # Exercise the reflection FBO and rain post-process on the emulator.
                for label in ("تصویر و شهر","شب","بارانی"):
                    for trial in range(9):
                        time.sleep(4)
                        subprocess.run(["adb","shell","rm","-f","/sdcard/weather.xml"])
                        subprocess.run(["adb","shell","uiautomator","dump","/sdcard/weather.xml"])
                        xml=subprocess.check_output(["adb","exec-out","cat","/sdcard/weather.xml"])
                        if b"<hierarchy" not in xml: continue
                        tree=ET.fromstring(xml)
                        node=next((v for v in tree.iter("node") if v.get("text")==label),None)
                        if node is not None:break
                    else:raise AssertionError(label)
                    l,t,r,b=map(int,re.findall(r'\d+',node.get("bounds")))
                    subprocess.run(["adb","shell","input","tap",str((l+r)//2),str((t+b)//2)],check=True)
                    time.sleep(3)
                with open("preview-weather.png","wb") as shot:
                    subprocess.run(["adb","exec-out","screencap","-p"],stdout=shot,check=True)
            if filename in ("preview-settings","preview-profile"):
                subprocess.run(["adb","shell","wm","size","600x1320"],check=True)
                time.sleep(5)
                with open(filename+"-compact.png","wb") as shot:
                    subprocess.run(["adb","exec-out","screencap","-p"],stdout=shot,check=True)
                subprocess.run(["adb","shell","wm","size","720x1560"],check=True)
                time.sleep(5)
            if filename=="picker":
                targets={"نیسان آبی":"nissan","پژو ۲۰۶":"206","تارا":"tara","کوییک":"quick","تیبا":"tiba","شاهین":"shahin"}
                for direction in [1,-1,-1,-1]:
                    subprocess.run(["adb","shell","input","swipe",*(["240","636","1390","636"] if direction==1 else ["1360","636","490","636"]),"610"],check=True)
                    time.sleep(3)
                    subprocess.run(["adb","shell","uiautomator","dump","/sdcard/list.xml"],check=True)
                    xml=subprocess.check_output(["adb","exec-out","cat","/sdcard/list.xml"])
                    for node in ET.fromstring(xml).iter("node"):
                        label=node.get("text")
                        if label not in targets:continue
                        l,t,r,b=map(int,re.findall(r'\d+',node.get("bounds")))
                        if t<550 or r-l<32:continue
                        subprocess.run(["adb","shell","input","tap",str((l+r)//2),str((t+b)//2)],check=True)
                        time.sleep(6)
                        with open("preview-"+targets.pop(label)+".png","wb") as f:
                            subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
                    if not targets:break
                print("Not captured:",list(targets))
            subprocess.run(["adb","shell","input","keyevent","KEYCODE_BACK"],check=True)
            time.sleep(5)
            return
    raise RuntimeError(filename)
assert "بازی با دوستان" not in open("screen.xml").read()
assert "حالت بازی" not in open("screen.xml").read()
open_panel("تنظیمات","جای کنترل‌ها","preview-settings")
open_panel("پروفایل","مسافت کل","preview-profile")
open_panel("بازار","کارکرده","market")
open_panel("شخصی‌سازی","بال عقب","parts")
open_panel("تقویت","توربو","upgrades")
open_panel("نمایشگاه","پایداری","picker")
open_panel("خرید سکه","فروشگاه سکه","store")
for v in ET.parse("screen.xml").iter("node"):
    if "ماشین بعدی" in (v.get("text","")+v.get("content-desc","")):
        x,y,a,b=map(int,re.findall(r'\d+',v.get("bounds")))
        def tap():
            subprocess.run(["adb","shell","input","tap",str((x+a)//2),str((y+b)//2)],check=True)
            time.sleep(3)
        tap()
        with open("hatch.png","wb") as f:
            subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
        tap()
        with open("pars.png","wb") as f:
            subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
        break
else: raise RuntimeError("Garage switch missing")
for v in ET.parse("screen.xml").iter("node"):
    if "شروع رانندگی" in (v.get("text","")+v.get("content-desc","")):
        x,y,a,b=map(int,re.findall(r'\d+',v.get("bounds")))
        subprocess.run(["adb","shell","input","tap",str((x+a)//2),str((y+b)//2)],check=True)
        break
else: raise RuntimeError("Start control not found")
time.sleep(7)
subprocess.run(["adb","shell","uiautomator","dump","/sdcard/start.xml"],check=True)
labels=subprocess.check_output(["adb","exec-out","cat","/sdcard/start.xml"]).decode()
with open("start.png","wb") as f:subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
assert all(x in labels for x in ["چند نفره","ترافیک و سبقت","مسابقه دریفت","مسابقه زمانی","رانندگی آزاد"])
def choose(label):
    global labels
    v=next(v for v in ET.fromstring(labels).iter("node") if v.get("text")==label)
    x,y,a,b=map(int,re.findall(r'\d+',v.get("bounds")))
    subprocess.run(["adb","shell","input","tap",str((x+a)//2),str((y+b)//2)],check=True)
    time.sleep(3)
    subprocess.run(["adb","shell","uiautomator","dump","/sdcard/start.xml"],check=True)
    labels=subprocess.check_output(["adb","exec-out","cat","/sdcard/start.xml"]).decode()
    assert "شروع "+label in labels
choose("مسابقه زمانی")
choose("رانندگی آزاد")
for v in ET.fromstring(labels).iter("node"):
    if "یک نفره" in v.get("text",""):
        x,y,a,b=map(int,re.findall(r'\d+',v.get("bounds")))
        subprocess.run(["adb","shell","input","tap",str((x+a)//2),str((y+b)//2)],check=True)
        break
else: raise RuntimeError("Single player missing")
PY
sleep 28
adb shell pidof ir.makoos.game
adb exec-out screencap -p > drive.png
python3 - <<'PY'
import subprocess,struct,time
with open("drive.png","rb") as f:
    width,height=struct.unpack(">II",f.read(24)[16:])
tap=["adb","shell","input","tap",str(int(width*.075)),str(int(height*.155))]
subprocess.run(tap,check=True)
for i in range(5):
    time.sleep(6)
    subprocess.run(["adb","shell","uiautomator","dump","/sdcard/map.xml"],check=True)
    labels=subprocess.check_output(["adb","exec-out","cat","/sdcard/map.xml"]).decode()
    if "بستن" in labels: break
with open("map.png","wb") as f:subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
assert "بستن" in labels, "Map overlay missing"
import re,xml.etree.ElementTree as ET
def press(label):
    for v in ET.fromstring(labels).iter('node'):
        if label in v.get("text",""):
            x,y,a,b=map(int,re.findall(r'\d+',v.get("bounds")))
            subprocess.run(["adb","shell","input","tap",str((x+a)//2),str((y+b)//2)],check=True)
            return
    raise AssertionError(label)
assert "سفر به اهر" not in labels and "بازگشت به اهر" not in labels
subprocess.run(["adb","shell","input","keyevent","KEYCODE_BACK"],check=True)
time.sleep(3)
x,y=str(int(width*0.936)),str(int(height*0.785))
subprocess.run(["adb","shell","input","swipe",x,y,x,y,"3000"],check=True)
PY
adb shell pidof ir.makoos.game
adb exec-out screencap -p > moving.png
python3 - <<'PY'
import subprocess,struct,time
with open("drive.png","rb") as f:
    w,h=struct.unpack(">II",f.read(24)[16:])
for mode in ("far","cabin","hood","bumper","exterior"):
    subprocess.run(["adb","shell","input","tap",str(int(w*0.794)),str(int(h*0.085))],check=True)
    time.sleep(4)
    if mode in ("cabin","exterior"):
        with open(mode+".png","wb") as f:
            subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
subprocess.run(["adb","shell","pidof","ir.makoos.game"],check=True)
PY

adb shell input keyevent KEYCODE_HOME
sleep 3
adb shell input swipe 530 1900 530 300 450
sleep 3
adb exec-out screencap -p > launcher.png
adb shell am start -W -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:ir.makoos.game
sleep 4
adb exec-out screencap -p > appinfo.png
