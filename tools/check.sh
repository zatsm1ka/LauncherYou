#!/bin/bash
# Запуск на эмуляторе: лаунчер становится главным, открывает меню, ищет, двигает иконки, ставит виджет. Снимки экранов печатаются в лог.
A="timeout 60 adb"
P=com.zatsm1ka.launcheryou
$A install -r "$1" || exit 1
$A logcat -G 8M; $A logcat -c
finish() {
  $A logcat -d > log.txt
  echo "журнал лаунчера:"; grep -E "LauncherYou|launcheryou" log.txt | grep -vE "ActivityRecord|BufferQueue" | cut -c1-260 | tail -70
  $A logcat -b crash -d | grep -A16 "Process: $P" | head -60
  grep -B2 -A14 "Process: $P" log.txt | head -60
  grep -E "RemoteViews.*(rror|xception)|Caused by" log.txt | head -20
  if grep -q "Process: $P" log.txt; then echo "::error::Приложение упало"; exit 1; fi
  exit "$1"
}
shot() { $A exec-out screencap -p > s.png; shot2 "$1"; }
shot2() {
  python3 - "$1" <<'PY' || { echo "::warning::Эмулятор отключился на шаге $1, дальше не проверено"; exit 0; }
import base64, io, sys
from PIL import Image
i = Image.open('s.png').convert('RGB'); i.thumbnail((420, 900)); b = io.BytesIO(); i.save(b, 'JPEG', quality=72)
s = base64.b64encode(b.getvalue()).decode()
for n in range(0, len(s), 3000): print('SHOT', sys.argv[1], s[n:n + 3000])
PY
}
# нажать на надпись
where() {
  $A shell uiautomator dump /sdcard/u.xml >/dev/null; $A exec-out cat /sdcard/u.xml > u.xml
  python3 - "$1" <<'PY'
import re, sys
for t in re.findall(r'<node [^>]*>', open('u.xml', encoding='utf-8', errors='replace').read()):
    names = [re.search(k + r'="([^"]*)"', t) for k in (' text', 'content-desc', 'hint')]
    if any(n and re.fullmatch(sys.argv[1], n[1], re.I) for n in names):
        a, b, c, d = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', t).groups())
        if c > a and d > b: print((a + c) // 2, (b + d) // 2); break
PY
}
press() { XY=$(where "$1"); echo "нажимаю: $1 → $XY"; [ -n "$XY" ] && $A shell input tap $XY; }
# пролистать вниз, пока надпись не появится
find() { for n in 1 2 3 4 5 6 7 8; do [ -n "$(where "$1")" ] && return; sw 95 75 95 45 500 1; done; }
S=$($A shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); W=${S%x*}; H=${S#*x}
sw() { $A shell input swipe $((W * $1 / 100)) $((H * $2 / 100)) $((W * $3 / 100)) $((H * $4 / 100)) ${5:-250}; sleep ${6:-2}; }
hold() { sw $1 $2 $1 $2 900 2; }

$A shell settings put global hide_error_dialogs 1
$A shell cmd package set-home-activity $P/.HomeActivity
$A shell input keyevent 3; sleep 20; shot home1
echo "главный экран: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"
$A shell dumpsys gfxinfo $P reset >/dev/null
sw 50 70 50 25 250 4; shot drawer; $A shell dumpsys window | grep -E "mCurrentFocus" | head -2; $A shell uiautomator dump /sdcard/u.xml; $A exec-out cat /sdcard/u.xml | grep -oE "(text|content-desc|class)=\"[^\"]+\"" | head -40 | tr "\n" " "
for n in 1 2 3; do sw 50 75 50 30 200 1; done; for n in 1 2 3 4; do sw 50 30 50 75 200 1; done; $A shell input keyevent 3; sleep 1
for n in 1 2 3; do sw 50 70 50 25 200 1; $A shell input keyevent 4; sleep 1; done
echo "плавность:"; $A shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th|90th|95th"
sw 50 70 50 25; press "Найти приложение" >/dev/null; $A shell input tap $((W / 2)) $((H * 8 / 100)); sleep 2; $A shell input text "set"; sleep 2; shot search
$A shell input keyevent 66; sleep 4; echo "поиск открыл: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"
$A shell input keyevent 3; sleep 2
hold 50 40; shot menu; press "Виджеты"; sleep 4; shot widgets
$A shell input tap $((W / 2)) $((H * 30 / 100)); sleep 3; press "Create|Allow|Создать|Разрешить"; sleep 4; shot widget1
$A shell input tap $((W / 2)) $((H * 80 / 100)); sleep 1
# иконку из нижнего ряда на середину экрана
$A shell input draganddrop $((W * 12 / 100)) $((H * 93 / 100)) $((W * 60 / 100)) $((H * 55 / 100)) 1800; sleep 3; shot drag
# папка: одна иконка на другую
D1=$(where "Settings"); D2=$(where "Gallery|Photos"); echo "папка: $D1 → $D2"
$A shell input draganddrop $D1 $D2 1800; sleep 3; shot folder1
press "Папка.*"; sleep 2; shot folder2; $A shell input keyevent 4; sleep 2
hold $((${D2% *} * 100 / W)) $((${D2#* } * 100 / H)); shot itemmenu; $A shell input keyevent 4; sleep 1
XY=$(where "Camera"); [ -n "$XY" ] && { $A shell input swipe $XY $XY 900; sleep 2; press "Настроить иконку"; sleep 3; press "Акцент"; sleep 1; shot fix; $A shell input keyevent 4; sleep 2; }
$A shell am start -W -n $P/.SettingsActivity; sleep 3; shot settings1; sw 50 80 50 25 500 2; shot settings2; sw 50 25 50 90 300 2
press "Иконки"; sleep 2; shot icons; press "Печенька"; sleep 1; press "Тематические иконки.*"; sleep 2; shot icons2; press "Назад"; sleep 1
press "Сетка"; sleep 2; shot grid; press "Строки: больше"; press "Меню"; sleep 2; shot grid2; press "Назад"; sleep 1
press "Пресеты"; sleep 3; shot presets1
find "Применить: Material You"; press "Применить: Material You"; sleep 3; shot presets2
$A shell input keyevent 3; sleep 5; shot themed
sw 50 70 50 25; shot themeddrawer; $A shell input tap $((W / 2)) $((H * 8 / 100)); sleep 2; $A shell input text "12*3.5"; sleep 2; shot calc; $A shell input keyevent 3; sleep 2
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 2; press "Пресеты"; sleep 2; find "Применить: Всё под рукой"; press "Применить: Всё под рукой"; sleep 3
$A shell input keyevent 3; sleep 4; shot dense; sw 50 70 50 25; shot letters; $A shell input keyevent 3; sleep 2
# запуск и возврат: кадры по дороге
take() { $A exec-out cat /sdcard/$1.png > s.png; shot2 $1; }
XY=$(where "Camera"); $A shell "input tap $XY; screencap -p /sdcard/l1.png; screencap -p /sdcard/l2.png"; sleep 3; take l1; take l2
$A shell "input keyevent 3; screencap -p /sdcard/b1.png; screencap -p /sdcard/b2.png; screencap -p /sdcard/b3.png"; sleep 2; take b1; take b2; take b3
# много раз подряд: открыть, сразу домой, открыть снова
for n in 1 2 3 4 5 6; do $A shell "input tap $XY; sleep 0.5; input keyevent 3; sleep 0.4"; done
$A shell "sleep 1; input tap $XY"; sleep 5; echo "после частых нажатий открыто: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"
$A shell input keyevent 3; sleep 3; shot after
XY=$(where "Папка.*"); $A shell "input tap $XY; screencap -p /sdcard/f1.png"; sleep 1; take f1; $A shell input keyevent 4; sleep 1
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 2; press "Пресеты"; sleep 2; sw 50 75 50 40 500 2; shot presets3
# жест «домой»: систему спрашивает, где иконка (Android 11+)
if [ "$($A shell getprop ro.build.version.sdk | tr -d '\r')" -ge 30 ]; then
  $A shell cmd overlay enable com.android.internal.systemui.navbar.gestural; sleep 8; $A shell input keyevent 3; sleep 4
  echo "жесты: $($A shell settings get secure navigation_mode)"; XY=$(where "Camera"); echo "камера на $XY"
  $A shell input tap $XY; sleep 5
  $A shell "input swipe $((W / 2)) $((H - 5)) $((W / 2)) $((H * 55 / 100)) 250 & screencap -p /sdcard/g1.png; screencap -p /sdcard/g2.png; screencap -p /sdcard/g3.png; screencap -p /sdcard/g4.png; screencap -p /sdcard/g5.png; wait"; sleep 3
  for n in 1 2 3 4 5; do take g$n; done; shot g6; $A logcat -d | grep "gesture" | grep LauncherYou | cut -c1-200 | tail -5
fi
# сколько лаунчер работает, когда ничего не происходит: секунды процессора и кадры за 30 секунд
load() {
  PID=$($A shell pidof $P | tr -d '\r'); HZ=100
  $A shell dumpsys gfxinfo $P reset >/dev/null
  T1=$($A shell cat /proc/$PID/stat | awk '{print $14+$15}'); sleep 30; T2=$($A shell cat /proc/$PID/stat | awk '{print $14+$15}')
  echo "нагрузка, $1: процессор $(( (T2 - T1) * 10 )) мс за 30 с, $($A shell dumpsys gfxinfo $P | grep 'Total frames')"
}
$A shell input keyevent 3; sleep 15; load "главный экран"
sw 50 70 50 25 250 5; load "меню открыто"; $A shell input keyevent 3; sleep 2
$A shell am start -n com.android.settings/.Settings >/dev/null; sleep 10; load "поверх другое приложение"
$A shell input keyevent 26; sleep 5; load "экран выключен"; $A shell input keyevent 26; $A shell wm dismiss-keyguard; sleep 3
# цвет лаунчера
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; C=$(where "Цвет лаунчера"); echo "цвет: $C"; $A shell input tap $((W * 74 / 100)) $((${C#* } + H * 5 / 100)); sleep 3; shot color1
$A shell input keyevent 3; sleep 4; sw 50 70 50 25 250 3; shot color2; $A shell input keyevent 3; sleep 2
$A shell am force-stop $P; $A shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME | grep -E "TotalTime|Activity"; sleep 1; shot restart
echo "память:"; $A shell dumpsys meminfo $P | grep -E "TOTAL( PSS)?:|TOTAL " | head -2
finish 0
