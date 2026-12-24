#!/bin/bash
set -eu
adb shell settings put secure immersive_mode_confirmations confirmed
adb install apk/app-debug.apk
adb shell am start -W -n nabzekhiaban.ir/com.example.MainActivity
sleep 20
adb shell uiautomator dump /sdcard/initial.xml || true
adb exec-out cat /sdcard/initial.xml > initial.xml
python3 - <<'END'
import re,subprocess,xml.etree.ElementTree as ET
for v in ET.parse("initial.xml").iter("node"):
    if v.get("package")=="android" and v.get("clickable")=="true" and v.get("class")=="android.widget.Button":
        x,y,a,b=map(int,re.findall(r'\d+',v.get("bounds")))
        subprocess.run(["adb","shell","input","tap",str((x+a)//2),str((y+b)//2)],check=True)
        break
END
sleep 3
adb shell pidof nabzekhiaban.ir
adb exec-out screencap -p > garage.png
adb shell uiautomator dump /sdcard/screen.xml || true
adb exec-out cat /sdcard/screen.xml > screen.xml
python3 - <<'PY'
import re,subprocess,xml.etree.ElementTree as ET
import time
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
PY
sleep 8
adb shell pidof nabzekhiaban.ir
adb exec-out screencap -p > drive.png
python3 - <<'PY'
import subprocess,struct,time
with open("drive.png","rb") as f:
    width,height=struct.unpack(">II",f.read(24)[16:])
tap=["adb","shell","input","tap",str(int(width*.075)),str(int(height*.155))]
subprocess.run(tap,check=True)
time.sleep(6)
subprocess.run(["adb","shell","uiautomator","dump","/sdcard/map.xml"],check=True)
labels=subprocess.check_output(["adb","exec-out","cat","/sdcard/map.xml"]).decode()
with open("map.png","wb") as f:subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
assert "بستن" in labels, "Map overlay missing"
subprocess.run(["adb","shell","input","tap",str(width//2),str(height//2)],check=True)
time.sleep(2)
x,y=str(int(width*0.936)),str(int(height*0.785))
subprocess.run(["adb","shell","input","swipe",x,y,x,y,"3000"],check=True)
PY
adb shell pidof nabzekhiaban.ir
adb exec-out screencap -p > moving.png
python3 - <<'PY'
import subprocess,struct,time
with open("drive.png","rb") as f:
    w,h=struct.unpack(">II",f.read(24)[16:])
for mode in ("far","cabin","hood","bumper","exterior"):
    subprocess.run(["adb","shell","input","tap",str(int(w*0.794)),str(int(h*0.085))],check=True)
    time.sleep(1.4)
    if mode in ("cabin","exterior"):
        with open(mode+".png","wb") as f:
            subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
subprocess.run(["adb","shell","pidof","nabzekhiaban.ir"],check=True)
PY

adb shell input keyevent KEYCODE_HOME
sleep 3
adb shell input swipe 530 1900 530 300 450
sleep 3
adb exec-out screencap -p > launcher.png
adb shell am start -W -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:nabzekhiaban.ir
sleep 4
adb exec-out screencap -p > appinfo.png
