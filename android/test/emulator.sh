#!/bin/bash
# Runs on the emulator in GitHub Actions: installs the APK, adds the widget to the home
# screen and takes screenshots (Lithuanian light/dark, English) into shots/.
set -x
mkdir -p shots
shot(){ sleep "${2:-4}"; adb exec-out screencap -p > "shots/$1.png"; }
booted(){ for i in $(seq 1 40); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && return; sleep 3; done; }
# Lithuanian first (changing the language restarts the phone's UI)
adb root; sleep 3
adb shell "setprop persist.sys.locale lt-LT; setprop ctl.restart zygote"
sleep 20; adb wait-for-device; booted; sleep 10
adb install -r ryto-bilietai.apk || exit 1
adb shell am start -W -n lt.smogikas.rytas/.MainActivity
shot app-lt-light 12
# the big widget first (it needs a free 4x4 area), then the small one
adb shell input swipe 540 1800 540 500 300; sleep 2
python3 android/test/tap.py "Pridėti arenos plano" && sleep 3 && python3 android/test/tap.py "^ *(pridėti automatiškai|add automatically) *$" "^ *(pridėti|add) *$"
sleep 3
adb shell am start -W -n lt.smogikas.rytas/.MainActivity
sleep 3
python3 android/test/tap.py "Pridėti valdiklį" && sleep 3 && python3 android/test/tap.py "^ *(pridėti automatiškai|add automatically) *$" "^ *(pridėti|add) *$"
adb shell input keyevent KEYCODE_HOME
shot home-lt-light 10
adb shell input swipe 950 1200 100 1200 300     # the big widget may land on the next page
shot home2-lt-light 6
adb shell cmd uimode night yes
shot home2-lt-dark 8
adb shell input keyevent KEYCODE_HOME
shot home-lt-dark 6
adb shell am start -W -n lt.smogikas.rytas/.MainActivity
shot app-lt-dark 10
adb shell input swipe 540 1800 540 500 300
shot app-lt-dark-2 3
adb shell input keyevent KEYCODE_HOME
adb shell cmd uimode night no
# English: the app's own screen
adb shell "setprop persist.sys.locale en-US; setprop ctl.restart zygote"
sleep 20; adb wait-for-device; booted; sleep 10
adb shell am start -W -n lt.smogikas.rytas/.MainActivity
shot app-en-light 12
adb shell dumpsys appwidget | grep -A3 "lt.smogikas.rytas" | head -20 > shots/appwidget.txt
adb logcat -d > shots/logcat.txt
if grep -E "FATAL EXCEPTION" -A15 shots/logcat.txt | grep -q "lt.smogikas.rytas"; then
  echo "The app crashed:"; grep -E "FATAL EXCEPTION" -A20 shots/logcat.txt; exit 1
fi
exit 0
