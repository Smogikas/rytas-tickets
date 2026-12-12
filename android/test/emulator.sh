#!/bin/bash
# Runs on the emulator in GitHub Actions: installs the APK, adds the widget to the home
# screen and takes screenshots (English/Lithuanian, light/dark) into shots/.
set -x
mkdir -p shots
shot(){ sleep "${2:-4}"; adb exec-out screencap -p > "shots/$1.png"; }
adb install -r ryto-bilietai.apk || exit 1
adb shell am start -W -n lt.smogikas.rytas/.MainActivity
shot app-en-light 12
python3 android/test/tap.py "Add the widget" && sleep 3 && python3 android/test/tap.py "^ *add automatically" "^ *add *$" "add to home"
adb shell input keyevent KEYCODE_HOME
shot home-en-light 8
adb shell cmd uimode night yes
shot home-en-dark 6
adb shell am force-stop lt.smogikas.rytas
adb shell am start -W -n lt.smogikas.rytas/.MainActivity
shot app-en-dark 10
# Lithuanian
adb root; sleep 3
adb shell "setprop persist.sys.locale lt-LT; setprop ctl.restart zygote"
sleep 25; adb wait-for-device
for i in $(seq 1 30); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 3; done
adb shell input keyevent KEYCODE_HOME
shot home-lt-dark 15
adb shell cmd uimode night no
shot home-lt-light 6
adb shell am start -W -n lt.smogikas.rytas/.MainActivity
shot app-lt-light 10
adb shell dumpsys appwidget | grep -A3 "lt.smogikas.rytas" | head -20 > shots/appwidget.txt
adb logcat -d > shots/logcat.txt
if grep -E "FATAL EXCEPTION" -A15 shots/logcat.txt | grep -q "lt.smogikas.rytas"; then
  echo "The app crashed:"; grep -E "FATAL EXCEPTION" -A20 shots/logcat.txt; exit 1
fi
exit 0
