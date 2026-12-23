#!/bin/bash
mkdir -p esiti; A=com.kenzobengy.peppefly
adb install -r -g app/build/outputs/apk/debug/*.apk > esiti/installa.txt 2>&1; adb install -r app/build/outputs/apk/androidTest/debug/*.apk >> esiti/installa.txt 2>&1
adb shell wm size 1080x2340; adb shell wm density 420; sleep 3; adb logcat -c
timeout 300 adb shell am instrument -w $A.test/$A.Prova > esiti/prova.txt 2>&1
adb pull /sdcard/Android/data/$A/files/prove esiti/ > /dev/null 2>&1
adb logcat -d -v time | grep -E 'PROVA|PEPPEFLY|AndroidRuntime|FATAL|DEBUG  |linker|nativeloader|SecShell|cySdkyc|UnsatisfiedLink' | tail -300 > esiti/logcat.txt
# avvio vero, con la registrazione a DJI
adb shell am force-stop $A; adb logcat -c; adb shell am start -n $A/.MainActivity; sleep 25; adb exec-out screencap -p > esiti/avviovero.png; adb logcat -d -v time | grep -E 'PEPPEFLY|AndroidRuntime|FATAL|DEBUG  ' | tail -120 > esiti/avviovero.txt
true
