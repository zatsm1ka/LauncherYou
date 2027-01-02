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
top() { sw 50 30 50 85 200 1; sw 50 30 50 85 200 1; }
# пролистать вниз, пока надпись не появится
find() { for n in 1 2 3 4 5 6 7 8; do [ -n "$(where "$1")" ] && return; sw 95 75 95 45 500 1; done; }
S=$($A shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); W=${S%x*}; H=${S#*x}
sw() { $A shell input swipe $((W * $1 / 100)) $((H * $2 / 100)) $((W * $3 / 100)) $((H * $4 / 100)) ${5:-250}; sleep ${6:-2}; }
hold() { sw $1 $2 $1 $2 900 2; }

$A shell settings put global hide_error_dialogs 1
$A shell cmd package set-home-activity $P/.HomeActivity
$A shell input keyevent 3; sleep 20; shot w1; press "Next"; sleep 2; shot w2; press "Apply: Everything at hand"; sleep 4; shot w3; press "Next"; sleep 2; shot w4; press "Start"; sleep 6; shot home0
# дальше проверки рассчитаны на обычный вид
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; shot w5; press "Presets"; sleep 3; find "Apply: Clean"; press "Apply: Clean"; sleep 3; $A shell input keyevent 4; sleep 2; press "Icons"; sleep 2; find "Labels"; press "Labels.*"; sleep 1; $A shell input keyevent 4; sleep 1; $A shell input keyevent 3; sleep 5; shot home1
# быстрый режим: только формы иконок
if [ "$QUICK" = "true" ]; then
  for K in "Theme" "Original"; do for F in "Clover" "Flower" "Hexagon" "Diamond" "Drop" "Arch" "Leaf" "Squircle" "No plate"; do
    $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 2; top; [ -n "$(where "Presets")" ] && { press "Icons"; sleep 2; }
    press "$K"; sleep 1; find "$F"; press "$F"; sleep 1; $A shell input keyevent 3; sleep 5; shot "q${K:0:1}${F:0:2}"
  done; sw 50 70 50 25 250 3; shot "q${K:0:1}menu"; $A shell input keyevent 3; sleep 2; done
  finish 0
fi
# анимации: каждая на видео, кадры видео склеены в один снимок
film() {
  $A shell "screenrecord --time-limit ${LONG:-7} --bit-rate 6000000 /sdcard/v.mp4 & sleep 1.5; $2; wait"; $A pull /sdcard/v.mp4 v.mp4 >/dev/null
  rm -f k*.png; ffmpeg -v error -y -i v.mp4 -vf "mpdecimate=hi=400:lo=200:frac=0.02,scale=170:-1,tile=12x4" -frames:v 1 -fps_mode vfr k.png
  python3 - "$1" <<'PY'
import base64, io, os, sys
from PIL import Image
if not os.path.exists('k.png'): print('видео не записалось:', sys.argv[1]); sys.exit()
b = io.BytesIO(); Image.open('k.png').convert('RGB').save(b, 'JPEG', quality=70); s = base64.b64encode(b.getvalue()).decode()
for n in range(0, len(s), 3000): print('SHOT', sys.argv[1], s[n:n + 3000])
PY
}
if [ "$FRESH" = "true" ]; then
  which ffmpeg >/dev/null || { sudo apt-get update -qq; sudo apt-get install -y -qq ffmpeg >/dev/null; }
  many() { $A shell uiautomator dump /sdcard/u.xml >/dev/null; $A exec-out cat /sdcard/u.xml | grep -oE "content-desc=\"$1\"" | wc -l; }
  front() { $A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity' | grep -oE '[a-z0-9.]+/[A-Za-z0-9._]+'; }
  # иконка с экрана в нижний ряд и обратно: всегда одна
  XY=$(where "Camera"); $A shell input draganddrop $XY $((W * 88 / 100)) $((H * 30 / 100)) 3000; sleep 3; echo "камера из дока: $(many Camera), теперь $(where Camera)"; shot n0
  XY=$(where "Settings"); $A shell input draganddrop $XY $((W * 88 / 100)) $((H * 89 / 100)) 3000; sleep 3; echo "в док: Settings $(many Settings), было $XY, стало $(where Settings)"; shot n1
  XY=$(where "Settings"); $A shell input draganddrop $XY $((W * 40 / 100)) $((H * 45 / 100)) 3000; sleep 3; echo "из дока: Settings $(many Settings), теперь $(where Settings)"; shot n2
  # системное приложение удалить нельзя
  XY=$(where "Settings"); $A shell input swipe $XY $XY 900; sleep 2; echo "меню Settings, «удалить»: [$(where "Delete")]"; shot n3; $A shell input keyevent 4; sleep 2
  # отступ дока, форма, кружение
  $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; press "Icons"; sleep 2; press "Theme"; sleep 1; find "Cookie"; press "Cookie"; sleep 1; find "Always"; press "Always"; sleep 1; shot n4; find "Detailed sign.*"; $A shell input keyevent 4; sleep 2
  top; press "Grid"; sleep 2; find "Room under the dock"; sw 50 70 50 45 500 1; XY=$(where "Room under the dock"); echo "отступ: $XY"; [ -n "$XY" ] && $A shell input tap $((W / 2)) $((${XY#* } + H * 5 / 100)); sleep 1; shot n5; $A shell input keyevent 3; sleep 6; film vspin "sleep 1.5"; shot n6
  # зарядка
  $A shell dumpsys battery unplug; sleep 5; film vcharge "dumpsys battery set level 64; dumpsys battery set ac 1"; $A shell dumpsys battery reset; sleep 2
  back() { for n in 1 2 3; do [ -n "$(where "Presets")" ] && return; B=$(where "Back"); [ -n "$B" ] && $A shell input tap $B || top; sleep 2; done; top; }
  $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; top; back; press "Charging"; sleep 3; shot n7; press "Rainbow"; sleep 1; press "Listen"; sleep 2; press "Show"; sleep 1.5; shot n8; sleep 3; back; find "Gestures"; press "Gestures"; sleep 2; press "Swipes instead of buttons"; sleep 2; shot n9; sw 50 80 50 25 500 1; shot n10
  # свои свайпы
  $A shell settings put secure enabled_accessibility_services $P/$P.SwipeService; $A shell settings put secure accessibility_enabled 1; sleep 4
  $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; shot n11; echo "перед «назад»: $(front)"; $A shell "input swipe 4 $((H * 60 / 100)) $((W * 35 / 100)) $((H * 60 / 100)) 300 & sleep 0.2; screencap -p /sdcard/s1.png; wait"; take() { $A exec-out cat /sdcard/$1.png > s.png; shot2 $1; }; take s1; sleep 2; shot n12
  $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 4; echo "перед «домой»: $(front)"; $A shell dumpsys window windows | grep -E "Window #|mFrame|frame=|Frames|gr=|mViewVisibility" | grep -B0 -A4 -iE "launcheryou" | head -40; NB=$($A shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); Y=$((H * 938 / 1000)); $A shell "input swipe $((W / 2)) $Y $((W / 2)) $((H * 60 / 100)) 300 & sleep 0.2; screencap -p /sdcard/s2.png; wait"; take s2; sleep 3; echo "после «домой»: $(front)"; shot n13
  $A shell input tap $(where "Settings"); sleep 4; $A shell "input motionevent DOWN $((W / 2)) $Y; input motionevent MOVE $((W / 2)) $((H * 85 / 100)); input motionevent MOVE $((W / 2)) $((H * 75 / 100)); sleep 1; input motionevent UP $((W / 2)) $((H * 75 / 100))"; sleep 3; echo "после «недавних»: $(front)"; shot n14; $A shell input keyevent 3; sleep 4
  $A shell cmd overlay enable com.android.internal.systemui.navbar.gestural; sleep 6; $A shell input keyevent 3; sleep 4; $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 4; $A shell dumpsys window windows | grep -A40 "launcheryou}" | grep -E "gr=|frame=" | cut -c1-220 | head -12; $A shell cmd overlay disable com.android.internal.systemui.navbar.gestural; sleep 6
  $A shell dumpsys battery unplug; $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 5; $A shell "dumpsys battery set ac 1; sleep 1.6; screencap -p /sdcard/s3.png"; take s3; $A shell dumpsys battery reset; sleep 3
  $A shell settings put secure enabled_accessibility_services "''"; $A shell input keyevent 3; sleep 3
  # планшет
  $A shell am force-stop $P; $A shell pm clear $P >/dev/null; $A shell wm size 1600x2560; $A shell wm density 320; sleep 4; $A shell input keyevent 3; sleep 6; for n in 1 2 3 4; do press "Next|Skip|Start"; sleep 2; done; $A shell input keyevent 3; sleep 5; shot t1
  $A shell input swipe 800 1800 800 600 250; sleep 3; shot t2; $A shell input keyevent 3; sleep 2; $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 4; shot t3
  $A shell input keyevent 3; sleep 2; $A shell settings put system accelerometer_rotation 0; $A shell settings put system user_rotation 1; sleep 5; shot t4; $A shell input swipe 1280 1300 1280 400 250; sleep 3; shot t5
  $A shell settings put system user_rotation 0; $A shell wm size reset; $A shell wm density reset; sleep 3
  finish 0
fi
if [ "$BIG" = "true" ]; then
  which ffmpeg >/dev/null || { sudo apt-get update -qq; sudo apt-get install -y -qq ffmpeg >/dev/null; }
  front() { $A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity' | grep -oE '[a-z0-9.]+/[A-Za-z0-9._]+'; }
  long() { $A shell input swipe $1 $2 $1 $2 900; sleep 2; }
  # свой экран: папка из всех приложений и ряды иконок вокруг неё
  $A root; sleep 5; $A wait-for-device; F=/data/data/$P/files; echo "файлы: $($A shell ls $F | tr "\n" " ")"
  $A shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | grep / | tr -d ' \r' > all.txt; cat all.txt | tr "\n" " "
  screen() { python3 - "$1" > layout <<'PY'
import sys
keys = []
for l in open('all.txt'):
    p, c = l.strip().split('/')
    if 'launcheryou' not in p: keys.append('0/%s/%s' % (p, p + c if c[0] == '.' else c))
line = lambda t, x, y, w, k, n, page=0: print('\t'.join(map(str, [t, page, x, y, w, w, 0, k, n])))
line('f', 2, 2, 2, ' '.join(keys[:int(sys.argv[1])]), 'Things')
n = 0
for y in range(0, 10, 2):
    for x in range(0, 8, 2):
        if (x, y) != (2, 2) and n < 14: line('a', x, y, 2, keys[n % len(keys)], ''); n += 1
for i, k in enumerate(keys[-4:]): line('a', 2 * i, 0, 2, k, '', -1)
PY
    $A shell am force-stop $P; $A push layout $F/layout.txt >/dev/null; U=$($A shell stat -c %U:%G $F | tr -d '\r'); $A shell "rm -f $F/layout.txt.bak $F/layout.txt.new; chown $U $F/layout.txt; restorecon $F/layout.txt"; $A shell input keyevent 3; sleep 7; }
  screen 14; shot g0
  XY=$(where "Folder Things"); echo "папка: $XY"; long $XY; shot g1; press "Big: 3 apps.*"; sleep 3; shot g2
  XY=$(where "Folder Things"); X=${XY% *}; Y=${XY#* }; Q=$((W * 9 / 100)); echo "большая: $XY"
  $A shell input tap $((X - Q)) $((Y - Q - 25)); sleep 4; echo "первая большая открыла: $(front)"; $A shell input keyevent 3; sleep 4
  $A shell input tap $((X + Q)) $((Y - Q - 25)); sleep 4; echo "вторая большая открыла: $(front)"; $A shell input keyevent 3; sleep 4
  $A shell setprop log.tag.LauncherSlow VERBOSE; $A shell am force-stop $P; $A shell input keyevent 3; sleep 6; film vBig "input tap $((X - Q)) $((Y - Q - 25))"; sleep 3; film vBack "input keyevent 3"; sleep 4; $A shell setprop log.tag.LauncherSlow INFO; $A shell am force-stop $P; $A shell input keyevent 3; sleep 6
  $A shell input tap $((X + Q)) $((Y + Q - 25)); sleep 3; echo "маленькие открыли: $(front)"; shot g3
  # поставить первым
  long $((W / 2)) $((H * 50 / 100)); shot g4; $A logcat -d | grep -E "START u0|LauncherYou" | tail -6 | cut -c1-200; if [ -z "$(where "Show first")" ]; then $A shell input keyevent 3; sleep 4; $A shell input keyevent 3; sleep 3; $A shell input tap $((X + Q)) $((Y + Q - 25)); sleep 3; $A shell input swipe $((W / 2 + 60)) $((H * 47 / 100)) $((W / 2 + 60)) $((H * 47 / 100)) 1500; sleep 2; shot g4b; fi; press "Show first"; sleep 4; shot g5; $A shell input keyevent 3; sleep 4; $A shell input keyevent 3; sleep 3
  # девять, перенос папки на иконки, иконка в папку
  long $X $((Y - 25)); shot g6; press "Big: 9 apps"; sleep 3; shot g7
  XY=$(where "Folder Things"); $A shell input draganddrop $XY $((W * 62 / 100)) $((H * 55 / 100)) 3000; sleep 4; echo "папка перенесена: $XY → $(where "Folder Things")"; shot g8
  (sleep 2.6; $A exec-out screencap -p > s9.png) & $A shell input draganddrop $((W * 88 / 100)) $((H * 13 / 100)) $((W * 62 / 100)) $((H * 50 / 100)) 3000; wait; cp s9.png s.png; shot2 g9; sleep 4; shot g10
  XY=$(where "Folder Things"); long $XY; press "Usual size"; sleep 3; shot g11
  screen 3; XY=$(where "Folder Things"); long $XY; press "Big: 3 apps.*"; sleep 3; shot g12; screen 9; XY=$(where "Folder Things"); long $XY; press "Big: 9 apps"; sleep 3; shot g13
  # меню иконок с быстрыми действиями
  for N in "Contacts" "Chrome" "Messages|Messaging" "Camera"; do XY=$(where "$N"); [ -n "$XY" ] && { long $XY; shot "m${N:0:3}"; $A shell input keyevent 4; sleep 2; }; done
  # тема: готовые значки и без них
  $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; top; [ -n "$(where "Presets")" ] && { press "Icons"; sleep 2; }; press "Theme"; sleep 2; shot g14; $A shell input keyevent 3; sleep 7; shot g15; sw 50 70 50 25 250 4; shot g16; $A shell input keyevent 3; sleep 2
  $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; find "Ready signs"; press "Ready signs"; sleep 2; $A shell input keyevent 3; sleep 7; sw 50 70 50 25 250 4; shot g17; $A shell input keyevent 3; sleep 2
  $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; find "Ready signs"; press "Ready signs"; sleep 2; top; press "Back"; sleep 2; find "About"; press "About.*"; sleep 2; shot g18
  finish 0
fi
if [ "$FIXES" = "true" ]; then
  which ffmpeg >/dev/null || { sudo apt-get update -qq; sudo apt-get install -y -qq ffmpeg >/dev/null; }
  front() { $A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity' | grep -oE '[a-z0-9.]+/[A-Za-z0-9._]+'; }
  set_() { $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; top; for n in 1 2 3 4; do [ -n "$(where "Presets")" ] && break; $A shell input keyevent 4; sleep 2; top; done; }
  API=$($A shell getprop ro.build.version.sdk | tr -d '\r'); SV="$P/$P"; echo "версия $API, память: $($A shell cat /proc/meminfo | head -1)"
  if [ "$MOVES" != "true" ]; then
  LOW=$(where "Phone"); SEC=$(where "Messages|Messaging|Chrome|Camera"); echo "первая $LOW, вторая $SEC"
  for K in "Everything" "Light"; do set_; find "$K"; press "$K"; sleep 1; shot "ease$K"; $A shell input keyevent 3; sleep 4
    # прогреть приложения, потом в 8 раз медленнее: открыть одно и сразу другое
    for X in "$LOW" "$SEC"; do $A shell input tap $X; sleep 6; $A shell input keyevent 3; sleep 3; done
    film "q$K" "input tap $LOW; sleep 2; input keyevent 3"
    $A shell setprop log.tag.LauncherSlow VERBOSE; $A shell am force-stop $P; $A shell input keyevent 3; sleep 6
    LONG=16; film "two$K" "input tap $LOW; sleep 1.6; input tap $SEC"; echo "после двух подряд: $(front)"; $A shell input keyevent 3; sleep 7; shot "twoEnd$K"
    film "three$K" "input tap $LOW; sleep 1.6; input tap $SEC; sleep 1.2; input keyevent 3"; sleep 5; echo "после двух и домой: $(front)"; shot "threeEnd$K"
    LONG=; $A shell setprop log.tag.LauncherSlow INFO; $A shell am force-stop $P; $A shell input keyevent 3; sleep 5
    for n in 3 4 5 6 7; do $A shell "input tap $LOW; sleep 0.$n; input tap $SEC; sleep 0.$n; input keyevent 3; sleep 0.3"; done; sleep 3; echo "после частых: $(front)"; shot "many$K"
  done
  set_; press "Everything"; find "Auto"; press "Auto"; sleep 1
  # плавность: чистое открытие и закрытие
  $A shell input keyevent 3; sleep 4; $A shell dumpsys gfxinfo $P reset >/dev/null; for n in 1 2 3 4; do $A shell input tap $LOW; sleep 3; $A shell input keyevent 3; sleep 3; done; $A shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames|50th|90th|95th" | head -6
  # туториалы
  set_; press "How to switch on"; sleep 2; shot guides; N=0
  for G in "Make LauncherYou the main launcher" "LauncherYou swipes instead of buttons" "The phone.s own gestures .beta." "Island and peninsula" "Screen off with a double tap" "Notification dots"; do N=$((N + 1)); [ -n "$(where "$G")" ] || continue; press "$G"; sleep 3; shot "g$N"; sw 50 80 50 25 500 2; shot "g${N}b"; $A shell input keyevent 4; sleep 2; done
  press "Island and peninsula"; sleep 2; press "Turn on"; sleep 2; shot gIsle1; find "Open"; press "Open"; sleep 4; echo "службы: $(front)"; shot gOpen; $A shell input keyevent 4; sleep 2
  $A shell cmd notification allow_listener $P/$P.Dots; $A shell settings put secure enabled_accessibility_services $SV.IslandService; $A shell settings put secure accessibility_enabled 1; sleep 4; $A shell input keyevent 3; sleep 2; $A shell am start -n $P/.SettingsActivity >/dev/null; sleep 3; shot gIsle2
  # остров: место, рост, оба вида, с вырезом камеры и без
  set_; find "Island and peninsula"; press "Island and peninsula"; sleep 2; find "New notifications.*"; press "New notifications.*"; find "Always there.*"; press "Always there.*"; sleep 1; find "Higher or lower"; shot iSet; $A shell input keyevent 3; sleep 3; shot iIdle
  note() { $A shell "cmd notification post -t $1 $1 'Hello from the island'; sleep 1.6; screencap -p /sdcard/n.png"; $A exec-out cat /sdcard/n.png > s.png; shot2 "$1"; sleep 5; }
  note iNote; film vGrow "cmd notification post -t Grow grow 'One more'"
  $A shell cmd overlay list | grep -i cutout | head -8
  for O in com.android.internal.display.cutout.emulation.hole com.android.internal.display.cutout.emulation.tall com.android.internal.display.cutout.emulation.waterfall; do $A shell cmd overlay enable $O 2>/dev/null || continue; sleep 9; X=${O##*.}; $A shell input keyevent 3; sleep 3; shot "i$X"; note "n$X"; $A shell cmd overlay disable $O; sleep 7; done
  set_; find "Island and peninsula"; press "Island and peninsula"; sleep 2; press "Peninsula"; sleep 2; press "Show"; sleep 1; shot iShow; sleep 9; $A shell cmd overlay enable com.android.internal.display.cutout.emulation.hole 2>/dev/null; sleep 9; $A shell input keyevent 3; sleep 3; shot pIdle; note pNote; $A shell cmd overlay disable com.android.internal.display.cutout.emulation.hole 2>/dev/null; sleep 6
  # масштабная проверка 1: поздние Home / Back / Swipe во время открытия приложения
  echo "== late launch abort tests (buttons) =="
  $A shell input keyevent 3; sleep 3
  FAIL=0
  for D in 0.10 0.20 0.28 0.35 0.42; do
    $A shell "input tap $LOW; sleep $D; input keyevent 3"; sleep 1.6
    F=$(front); echo "late home $D -> $F"
    if [ "$F" != "$P/.HomeActivity" ]; then echo "::error::late home $D opened $F"; FAIL=1; fi
    $A shell input keyevent 3; sleep 1.5
  done
  for D in 0.05 0.14 0.34; do
    $A shell "input tap $LOW; sleep $D; input keyevent 4"; sleep 1.6
    F=$(front); echo "late back $D -> $F"
    if [ "$F" != "$P/.HomeActivity" ]; then echo "::error::late back $D opened $F"; FAIL=1; fi
    $A shell input keyevent 3; sleep 1.5
  done
  # масштабная проверка 2: сравнение плавности кнопок и жестов
  echo "== gfxinfo buttons =="
  $A shell input keyevent 3; sleep 3; $A shell dumpsys gfxinfo $P reset >/dev/null
  for n in 1 2 3 4; do $A shell input tap $LOW; sleep 2.5; $A shell input keyevent 3; sleep 2.5; done
  $A shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames|50th|90th|95th" | head -6
  if [ "$API" -ge 30 ]; then
    $A shell cmd overlay enable com.android.internal.systemui.navbar.gestural; sleep 8; $A shell input keyevent 3; sleep 3
    UPS="input swipe $((W / 2)) $((H - 5)) $((W / 2)) $((H * 55 / 100)) 250"
    echo "== late launch abort tests (gestures) =="
    for D in 0.12 0.26 0.36; do
      $A shell "input tap $LOW; sleep $D; $UPS"; sleep 1.8
      F=$(front); echo "late swipe $D -> $F"
      if [ "$F" != "$P/.HomeActivity" ]; then echo "::error::late swipe $D opened $F"; FAIL=1; fi
      $A shell input keyevent 3; sleep 1.5
    done
    echo "== gfxinfo gestures =="
    $A shell dumpsys gfxinfo $P reset >/dev/null
    for n in 1 2 3 4; do
      $A shell input tap $LOW; sleep 2.5
      $A shell "$UPS"; sleep 0.22
      $A shell input tap $SEC; sleep 2.2
      $A shell "$UPS"; sleep 2.0
    done
    $A shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames|50th|90th|95th" | head -6
    $A shell input tap $LOW; sleep 3; film gClose "$UPS"
    $A shell "$UPS"; sleep 0.2; film gFilmOpen "input tap $SEC"
    $A logcat -d | grep -i "gesture" | grep LauncherYou | cut -c1-200 | tail -8
    $A shell cmd overlay disable com.android.internal.systemui.navbar.gestural; sleep 6
  fi
  # масштабная проверка 3: полуостров (повторные сообщения с тем же tag, холодный старт из GONE)
  echo "== peninsula reliability =="
  set_; find "Island and peninsula"; press "Island and peninsula"; sleep 2; find "Always there.*"; press "Always there.*"; sleep 1
  $A shell input keyevent 3; sleep 3
  $A shell "cmd notification post -t Chat tagSame 'First message'; sleep 1.5; screencap -p /sdcard/pm1.png"
  $A exec-out cat /sdcard/pm1.png > s.png; shot2 pMsg1
  $A shell "cmd notification post -t Chat tagSame 'Second message'; sleep 1.5; screencap -p /sdcard/pm2.png"
  $A exec-out cat /sdcard/pm2.png > s.png; shot2 pMsg2
  sleep 6
  $A shell dumpsys battery unplug; sleep 2
  $A shell "dumpsys battery set level 77; dumpsys battery set ac 1; sleep 1.4; screencap -p /sdcard/pc.png"
  $A exec-out cat /sdcard/pc.png > s.png; shot2 pColdCharge
  $A shell dumpsys battery reset; sleep 5
  $A shell "cmd notification post -t Chat tagCold 'After sleep'; sleep 1.5; screencap -p /sdcard/pm3.png"
  $A exec-out cat /sdcard/pm3.png > s.png; shot2 pColdNote2
  $A shell input tap $((W / 2)) $((H * 3 / 100)); sleep 1; $A shell input swipe $((W / 2)) $((H * 7 / 100)) $((W / 2)) $((H * 1 / 100)) 180; sleep 2
  # масштабная проверка 4: планшет (портрет и альбом, кнопки и жесты)
  echo "== tablet audit =="
  $A shell wm size 1600x2560; $A shell wm density 320; sleep 5
  $A shell settings put system accelerometer_rotation 0; $A shell settings put system user_rotation 0; sleep 4
  $A shell input keyevent 3; sleep 4; shot tabPHome
  $A shell input swipe 800 1800 800 500 250; sleep 3; shot tabPDrawer; $A shell input keyevent 3; sleep 2
  set_; press "Grid"; sleep 3; shot tabPGrid; $A shell input keyevent 3; sleep 3
  $A shell "cmd notification post -t Tablet tagTabP 'Portrait peninsula'; sleep 1.5; screencap -p /sdcard/tp.png"
  $A exec-out cat /sdcard/tp.png > s.png; shot2 tabPPen; sleep 5
  $A shell settings put system accelerometer_rotation 0
  if [ "$API" -ge 30 ]; then $A shell wm user-rotation lock 1; fi
  $A shell settings put system user_rotation 1; sleep 5; $A shell input keyevent 3; sleep 4; shot tabLHome
  LS=$(python3 -c "from PIL import Image; w,h=Image.open('s.png').size; print(w,h)")
  LW=${LS% *}; LH=${LS#* }; echo "tablet landscape size: ${LW}x${LH}"
  if [ "$LW" -le "$LH" ]; then echo "::error::tablet landscape did not rotate (${LW}x${LH})"; FAIL=1; fi
  $A shell input swipe $((LW / 2)) $((LH * 75 / 100)) $((LW / 2)) $((LH * 22 / 100)) 250; sleep 3; shot tabLDrawer; $A shell input keyevent 3; sleep 2
  $A shell "cmd notification post -t Tablet tagTabL 'Landscape peninsula'; sleep 1.5; screencap -p /sdcard/tl.png"
  $A exec-out cat /sdcard/tl.png > s.png; shot2 tabLPen; sleep 5
  $A shell dumpsys gfxinfo $P reset >/dev/null
  $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 2; $A shell input keyevent 3; sleep 3
  $A shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames|50th|90th|95th" | head -6
  if [ "$API" -ge 30 ]; then
    $A shell cmd overlay enable com.android.internal.systemui.navbar.gestural; sleep 8; $A shell input keyevent 3; sleep 3
    $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 2.5
    $A shell input swipe $((LW / 2)) $((LH - 5)) $((LW / 2)) $((LH * 55 / 100)) 250; sleep 2.5; shot tabLGest
    F=$(front); echo "tablet landscape gesture -> $F"
    if [ "$F" != "$P/.HomeActivity" ]; then echo "::error::tablet landscape gesture landed on $F"; FAIL=1; fi
    $A shell cmd overlay disable com.android.internal.systemui.navbar.gestural; sleep 6
  fi
  if [ "$API" -ge 30 ]; then $A shell wm user-rotation free; fi
  $A shell settings put system user_rotation 0; $A shell wm size reset; $A shell wm density reset; sleep 4
  if [ "$FAIL" != "0" ]; then finish 1; fi
  # служба убита: настройки это видят
  set_; find "Island and peninsula"; press "Island and peninsula"; sleep 2; press "Off"; sleep 1; $A shell settings put secure enabled_accessibility_services "''"; $A shell input keyevent 3; sleep 3
  fi
  # виджет, который не рисуется; вместе с moves проверяется только он
  $A shell setprop log.tag.LauncherBadWidget VERBOSE; hold 50 45; press "Widgets"; sleep 4; shot wList; find "Analog clock|Month"; press "Analog clock|Month"; sleep 4; press "Create"; sleep 6; shot wBad; $A shell input keyevent 4; sleep 2; press "(?s)The widget did not load.*"; sleep 4; shot wStill; $A shell setprop log.tag.LauncherBadWidget INFO; press "(?s)The widget did not load.*"; sleep 5; shot wGood
  finish 0
fi
if [ "$RELAY" = "true" ]; then
  which ffmpeg >/dev/null || { sudo apt-get update -qq; sudo apt-get install -y -qq ffmpeg >/dev/null; }
  front() { $A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity' | grep -oE '[a-z0-9.]+/[A-Za-z0-9._]+'; }
  say() { $A shell log -t LauncherYou "'== $1'"; echo "== $1"; }
  app() { $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 4; }
  SV="$P/$P"; $A shell setprop log.tag.LauncherRelay VERBOSE
  OLD=$($A shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME | grep / | grep -v launcheryou | grep -v FallbackHome | head -1 | tr -d ' \r'); echo "родной лаунчер: $OLD"
  $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; find "Gestures"; press "Gestures"; sleep 2; find "Swipes instead of buttons"; press "Swipes instead of buttons"; sleep 2; press "Phone gestures"; sleep 2
  $A shell cmd package set-home-activity $OLD; $A shell settings put secure enabled_accessibility_services $SV.SwipeService; $A shell settings put secure accessibility_enabled 1; sleep 5
  for WAY in buttons swipes; do
    if [ $WAY = swipes ]; then [ "$($A shell getprop ro.build.version.sdk | tr -d '\r')" -ge 30 ] || break; $A shell cmd overlay enable com.android.internal.systemui.navbar.gestural; sleep 10; fi
    X=$((W / 2)); Y=$((H - 5)); M=$((H * 62 / 100))
    if [ $WAY = swipes ]; then HOME_="input swipe $X $Y $X $((H * 45 / 100)) 250"; LATE="input motionevent DOWN $X $Y; for i in 95 90 85 80 75 70 66 63 62; do input motionevent MOVE $X \$(($H * \$i / 100)); done; sleep 1; input motionevent MOVE $X $((M + 2)); sleep 1; input motionevent UP $X $((M + 2))"; else HOME_="input keyevent 3"; LATE="input keyevent 187"; fi
    for n in 1 2 3; do app; say "$WAY home $n"; $A shell "$HOME_"; sleep 4; echo "впереди: $(front)"; done; shot "${WAY}Home"
    for n in 1 2; do app; say "$WAY recents $n"; $A shell "$LATE"; sleep 4; echo "впереди: $(front)"; shot "${WAY}Late$n"; done
    say "$WAY home from recents"; $A shell "$HOME_"; sleep 4; echo "впереди: $(front)"; shot "${WAY}Back"
    say "$WAY recents from home"; $A shell "$LATE"; sleep 4; echo "впереди: $(front)"; shot "${WAY}Over"
    say "$WAY card"; $A shell input tap $X $((H / 2)); sleep 4; echo "впереди: $(front)"; shot "${WAY}Card"
    app; say "$WAY film"; film "v$WAY" "$HOME_"
  done
  $A shell dumpsys activity activities | grep -E "Task\{.*launcheryou" | cut -c1-200 | head -5
  # снова главный: система заводит домашний экран заново, виджеты и меню живы
  $A shell cmd package set-home-activity $P/.HomeActivity; say "main again"; for n in 1 2 3; do app; $A shell "$HOME_"; sleep 4; echo "впереди: $(front)"; done; shot mainAgain; sw 50 70 50 25 250 3; shot mainMenu
  $A shell dumpsys activity activities | grep -E "Task\{.*launcheryou" | cut -c1-200 | head -5
  $A logcat -d | grep -E "LauncherYou *:|LauncherRelay" | cut -c1-420
  finish 0
fi
if [ "$NEXT" = "true" ]; then
  which ffmpeg >/dev/null || { sudo apt-get update -qq; sudo apt-get install -y -qq ffmpeg >/dev/null; }
  front() { $A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity' | grep -oE '[a-z0-9.]+/[A-Za-z0-9._]+'; }
  set_() { $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; top; for n in 1 2 3; do [ -n "$(where "Presets")" ] && break; press "Back"; sleep 2; top; done; }
  long() { $A shell input swipe $1 $2 $1 $2 900; sleep 2; }
  API=$($A shell getprop ro.build.version.sdk | tr -d '\r'); SV="$P/$P"
  # круглые кнопки
  hold 50 45; shot a1; press "Volume"; sleep 2; echo "звук, впереди: $(front)"; shot a2; sleep 3; hold 50 45; press "Wi.Fi"; sleep 3; echo "вайфай: $(front)"; $A shell input keyevent 3; sleep 4
  long $(where "Camera"); shot a3; press "Info"; sleep 4; echo "инфо: $(front)"; $A shell input keyevent 3; sleep 4
  long $(where "Camera"); press "Icon"; sleep 4; shot a4; find "Choose a picture"; shot a5; $A shell input keyevent 3; sleep 4
  set_; find "Quick buttons"; press "Quick buttons"; sleep 3; shot a6; press "Share.*"; sleep 1; press "Hide.*"; sleep 1; $A shell input keyevent 3; sleep 5; long $(where "Camera"); shot a7; $A shell input keyevent 4; sleep 2
  # градиент, текст, своя форма
  set_; press "Icons"; sleep 2; press "Theme"; sleep 1; find "Across"; press "Across"; sleep 2; shot b1; find "Serif"; press "Serif"; sleep 1; XY=$(where "Text color"); [ -n "$XY" ] && $A shell input tap $((W * 70 / 100)) $((${XY#* } + H * 5 / 100)); sleep 1; shot b2
  find "\\+ Own shape"; press "\\+ Own shape"; sleep 3; shot b3; $A shell input tap $((W * 40 / 100)) $((H * 60 / 100)); sleep 1; find "Save"; press "Save"; sleep 3; shot b4; $A shell input keyevent 3; sleep 8; shot b5; sw 50 70 50 25 250 4; shot b6; $A shell input keyevent 3; sleep 3
  for G in "Down" "Middle"; do set_; press "Icons"; sleep 2; press "Accent"; sleep 1; find "$G"; press "$G"; sleep 1; $A shell input keyevent 3; sleep 7; shot "b$G"; done
  # библиотека тем
  set_; press "Library of themes"; sleep 8; shot c1; sw 50 80 50 20 500 3; shot c2; press "Use"; sleep 5; shot c3; $A shell input keyevent 3; sleep 8; shot c4
  set_; press "Presets"; sleep 4; find "Sign in with Google"; shot c5; press "Sign in with Google"; sleep 4; echo "google: $(front)"; shot c6; $A shell input keyevent 3; sleep 4
  # остров: пример в настройках, потом настоящий
  set_; find "Island and peninsula"; press "Island and peninsula"; sleep 2; shot d1; press "Island"; sleep 2; top; press "Show"; for n in 1 2 3 4 5 6; do shot "di$n"; sleep 0.6; done; sleep 9
  press "Always there.*" ; find "New notifications.*"; press "New notifications.*"; sleep 1; find "Always there.*"; press "Always there.*"; sleep 1; shot d2
  $A shell cmd notification allow_listener $P/$P.Dots; $A shell settings put secure enabled_accessibility_services $SV.IslandService; $A shell settings put secure accessibility_enabled 1; sleep 5; $A shell input keyevent 3; sleep 4; shot d3
  $A shell dumpsys battery unplug; sleep 3; $A shell "dumpsys battery set level 64; dumpsys battery set ac 1; sleep 1.2; screencap -p /sdcard/d4.png"; $A exec-out cat /sdcard/d4.png > s.png; shot2 d4; $A shell dumpsys battery reset; sleep 5
  $A shell "cmd notification post -t Masha tag 'Hello from the island'; sleep 1.5; screencap -p /sdcard/d5.png"; $A exec-out cat /sdcard/d5.png > s.png; shot2 d5; sleep 5; shot d6
  $A shell dumpsys window windows | grep -A45 -iE "Window #.*launcheryou" | grep -iE "Window #|frame=|mFrame|touchable|mViewVisibility" | cut -c1-200 | head -12
  $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 4; film vIsle "cmd notification post -t Petya tag2 'One more'"; shot d7
  set_; find "Island and peninsula"; press "Island and peninsula"; sleep 2; press "Peninsula"; sleep 3; $A shell input keyevent 3; sleep 4; shot d8; $A shell "cmd notification post -t Olya tag3 'Peninsula'; sleep 1.5; screencap -p /sdcard/d9.png"; $A exec-out cat /sdcard/d9.png > s.png; shot2 d9
  set_; find "Island and peninsula"; press "Island and peninsula"; sleep 2; press "Off"; sleep 2; $A shell settings put secure enabled_accessibility_services "''"; $A shell input keyevent 3; sleep 4
  # свайп между папками в меню
  set_; find "Menu folders"; press "Menu folders"; sleep 3; shot e1; $A shell input keyevent 3; sleep 3; sw 50 70 50 25 250 3; shot e2; press "New folder|\\+ New folder"; sleep 3; press "Folder name"; sleep 1; $A shell input text "Mine"; sleep 1; $A shell input keyevent 111; sleep 1; for n in "Clock" "Settings" "Files"; do press "$n: off"; sleep 1; done; for n in 1 2 3; do [ -n "$(where "Apps in the folder")" ] && { $A shell input keyevent 4; sleep 3; }; done; [ -z "$(where "Mine")" ] && sw 50 70 50 25 250 3
  film vShelf "input swipe $((W * 85 / 100)) $((H * 60 / 100)) $((W * 15 / 100)) $((H * 60 / 100)) 400"; shot e3; echo "после свайпа: часы $(where Clock), камера $(where Camera)"; sw 15 60 85 60 300 3; shot e4; sw 60 60 45 60 700 2; shot e5; sw 85 60 15 60 120 0; sw 15 60 85 60 120 0; sw 85 60 15 60 120 3; shot e6; $A shell input keyevent 3; sleep 3
  # системные жесты, закрытие приложения: с экрана, из меню, и когда иконки на странице нет
  if [ "$API" -ge 30 ]; then
    $A shell cmd overlay enable com.android.internal.systemui.navbar.gestural; sleep 8; $A shell input keyevent 3; sleep 4; UPS="input swipe $((W / 2)) $((H - 5)) $((W / 2)) $((H * 55 / 100)) 250"; echo "жесты: $($A shell settings get secure navigation_mode)"
    $A shell input tap $(where "Camera"); sleep 6; film gHome "$UPS"; shot f1
    sw 50 70 50 25 250 3; M=$(where "Clock|Files"); $A shell input tap $M; sleep 6; film gMenu "$UPS"; shot f2; echo "меню открыто: [$(where "Find an app")]"; $A shell input keyevent 3; sleep 3; shot f3
    $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 4; film gLost "$UPS"; shot f4
    C=$(where "Camera"); film gFast "input tap $C; sleep 0.35; $UPS; sleep 0.3; input tap $C; sleep 0.8; $UPS"; shot f5
    $A shell cmd overlay disable com.android.internal.systemui.navbar.gestural; sleep 6
  fi
  # жесты телефона: главный лаунчер другой, а этот открывается поверх
  OLD=$($A shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME | grep / | grep -v launcheryou | grep -v FallbackHome | head -1 | tr -d ' \r'); echo "родной лаунчер: $OLD"
  set_; find "Gestures"; press "Gestures"; sleep 2; find "Swipes instead of buttons"; press "Swipes instead of buttons"; sleep 2; press "Phone gestures"; sleep 2; shot h1
  $A shell cmd package set-home-activity $OLD; $A shell settings put secure enabled_accessibility_services $SV.SwipeService; $A shell settings put secure accessibility_enabled 1; sleep 5; $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 3
  for n in 1 2 3; do $A shell input keyevent 3; sleep 4; echo "домой $n, впереди: $(front)"; $A shell am start -W com.android.settings/.Settings >/dev/null; sleep 3; done; $A shell input keyevent 3; sleep 4; shot h2
  $A shell input keyevent 187; sleep 4; echo "недавние: $(front)"; shot h3; $A shell input keyevent 3; sleep 3
  $A shell settings put secure enabled_accessibility_services "''"; $A shell cmd package set-home-activity $P/.HomeActivity; $A shell input keyevent 3; sleep 4; shot h4
  finish 0
fi
if [ "$MOVES" = "true" ]; then
  which ffmpeg >/dev/null || { sudo apt-get update -qq; sudo apt-get install -y -qq ffmpeg >/dev/null; }
  # всё в 8 раз медленнее: эмулятор успевает нарисовать каждый кадр
  $A shell setprop log.tag.LauncherSlow VERBOSE; $A shell settings put global transition_animation_scale 8; $A shell settings put global window_animation_scale 8
  LOW=$(where "Phone"); $A shell input tap $LOW; sleep 8; $A shell input keyevent 3; sleep 5; $A shell am force-stop $P; $A shell input keyevent 3; sleep 6; LOW=$(where "Phone"); echo "телефон на $LOW"
  for K in "Drop" "Card" "Shape" "Mist" "Window"; do
    $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 6; top; find "$K"; press "$K"; sleep 14; [ "$K" = "Drop" ] && { sw 50 75 50 55 500 1; shot ways; }
    $A shell input keyevent 3; sleep 8; film "o$K" "input tap $LOW"; $A shell input keyevent 3; sleep 6; $A shell input tap $LOW; sleep 7; film "c$K" "input keyevent 3"; sleep 3
    echo "$K, на экране: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"; shot "e$K"
  done
  $A shell setprop log.tag.LauncherSlow INFO; for S in transition_animation_scale window_animation_scale; do $A shell settings put global $S 1; done; $A shell am force-stop $P; $A shell input keyevent 3; sleep 5
  $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; top; find "Drop"; press "Drop"; sleep 2; $A shell input keyevent 3; sleep 4
  # развернуть на полпути, потом много раз подряд, потом из меню
  film vHalf "input tap $LOW; input keyevent 3; sleep 1.5; input tap $LOW; sleep 0.1; input keyevent 3"
  for n in 1 2 3 4 5 6 7 8; do $A shell "input tap $LOW; sleep 0.$n; input keyevent 3; sleep 0.3"; done; sleep 3; shot eHalf
  $A shell "input tap $LOW"; sleep 4; echo "после частых нажатий открыто: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"; $A shell input keyevent 3; sleep 3
  sw 50 70 50 25 250 3; M=$(where "Files|Clock|Calendar"); echo "в меню: $M"; film vMenu "input tap $M; sleep 2; input keyevent 3"; shot eMenu; $A shell input keyevent 3; sleep 3; shot eEnd
  finish 0
fi
echo "главный экран: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"
$A shell dumpsys gfxinfo $P reset >/dev/null
sw 50 70 50 25 250 4; shot drawer; $A shell dumpsys window | grep -E "mCurrentFocus" | head -2; $A shell uiautomator dump /sdcard/u.xml; $A exec-out cat /sdcard/u.xml | grep -oE "(text|content-desc|class)=\"[^\"]+\"" | head -40 | tr "\n" " "
for n in 1 2 3; do sw 50 75 50 30 200 1; done; for n in 1 2 3 4; do sw 50 30 50 75 200 1; done; $A shell input keyevent 3; sleep 1
for n in 1 2 3; do sw 50 70 50 25 200 1; $A shell input keyevent 4; sleep 1; done
echo "плавность:"; $A shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th|90th|95th"
sw 50 70 50 25; press "Find an app" >/dev/null; $A shell input tap $((W / 2)) $((H * 8 / 100)); sleep 2; $A shell input text "set"; sleep 2; shot search
$A shell input keyevent 66; sleep 4; echo "поиск открыл: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"
$A shell input keyevent 3; sleep 3; shot found; $A shell input keyevent 3; sleep 3
hold 50 40; shot menu; press "Widgets"; sleep 4; shot widgets
$A shell input tap $((W / 2)) $((H * 30 / 100)); sleep 3; press "Create|Allow|Создать|Разрешить"; sleep 4; shot widget1
$A shell input tap $((W / 2)) $((H * 80 / 100)); sleep 1
# иконку из нижнего ряда на середину экрана
$A shell input draganddrop $((W * 12 / 100)) $((H * 93 / 100)) $((W * 60 / 100)) $((H * 55 / 100)) 1800; sleep 3; shot drag
# папка: одна иконка на другую
D1=$(where "Settings"); D2=$(where "Gallery|Photos"); echo "папка: $D1 → $D2"
$A shell input draganddrop $D1 $D2 1800; sleep 3; shot folder1
press "Folder .*"; sleep 2; shot folder2; $A shell input keyevent 4; sleep 2
hold $((${D2% *} * 100 / W)) $((${D2#* } * 100 / H)); shot itemmenu; $A shell input keyevent 4; sleep 1
XY=$(where "Camera"); [ -n "$XY" ] && { $A shell input swipe $XY $XY 900; sleep 2; press "Icon"; sleep 3; press "Accent"; sleep 1; shot fix; $A shell input keyevent 4; sleep 2; }
$A shell am start -W -n $P/.SettingsActivity; sleep 3; shot settings1; sw 50 80 50 25 500 2; shot settings2; sw 50 25 50 90 300 2
press "Icons"; sleep 2; shot icons; press "Accent"; sleep 2; shot icons2; press "Theme"; sleep 2; shot icons3; find "Cookie"; for F in "Clover" "Diamond" "No plate"; do find "$F"; press "$F"; sleep 2; $A shell input keyevent 3; sleep 6; shot "s${F:0:2}"; $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 2; done; $A shell input keyevent 3; sleep 6; shot bare; sw 50 70 50 25 250 3; shot bare2; $A shell input keyevent 3; sleep 2; $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; top; find "Cookie"; press "Cookie"; sleep 1; $A shell input keyevent 4; sleep 2
press "Grid"; sleep 2; shot grid; press "Rows: more"; press "Menu"; sleep 2; shot grid2; press "Back"; sleep 1
press "Presets"; sleep 3; shot presets1
find "Apply: Material You"; press "Apply: Material You"; sleep 3; shot presets2
$A shell input keyevent 3; sleep 5; shot themed
sw 50 70 50 25; shot themeddrawer; $A shell input tap $((W / 2)) $((H * 8 / 100)); sleep 2; $A shell input text "12*3.5"; sleep 2; shot calc; $A shell input keyevent 3; sleep 2
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 2; press "Presets"; sleep 2; find "Apply: Everything at hand"; press "Apply: Everything at hand"; sleep 3
$A shell input keyevent 3; sleep 4; shot dense; sw 50 70 50 25; shot letters; $A shell input keyevent 3; sleep 2
# запуск и возврат: кадры по дороге
take() { $A exec-out cat /sdcard/$1.png > s.png; shot2 $1; }
XY=$(where "Camera"); $A shell "input tap $XY; screencap -p /sdcard/l1.png; screencap -p /sdcard/l2.png"; sleep 3; take l1; take l2
$A shell "input keyevent 3; screencap -p /sdcard/b1.png; screencap -p /sdcard/b2.png; screencap -p /sdcard/b3.png"; sleep 2; take b1; take b2; take b3
# много раз подряд: открыть, сразу домой, открыть снова
for n in 1 2 3 4 5 6; do $A shell "input tap $XY; sleep 0.5; input keyevent 3; sleep 0.4"; done
$A shell "sleep 1; input tap $XY"; sleep 5; echo "после частых нажатий открыто: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"
$A shell input keyevent 3; sleep 3; shot after
XY=$(where "Folder .*"); $A shell "input tap $XY; screencap -p /sdcard/f1.png"; sleep 1; take f1; $A shell input keyevent 4; sleep 1
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 2; press "Presets"; sleep 2; sw 50 75 50 40 500 2; shot presets3
# приложение только из меню: закрывается обратно в свою иконку в меню, следующее «домой» закрывает меню
menuapp() {
  $A shell input keyevent 3; sleep 4; sw 50 70 50 25 250 3; M=$(where "Files|Clock|Downloads"); echo "из меню: иконка на $M"; [ -z "$M" ] && return
  $A shell input tap $M; sleep 5; XY=$(where "Don.t allow|Deny"); [ -n "$XY" ] && { $A shell input tap $XY; sleep 3; }; echo "из меню открыто: $($A shell dumpsys activity activities | grep -m1 -iE 'mResumedActivity|topResumedActivity')"
}
# приложение, которое есть и на экране: открыто из меню, туда же и закрывается
$A shell input keyevent 3; sleep 4; sw 50 70 50 25 250 3; XY=$(where "Calendar"); $A shell input tap $XY; sleep 5; $A shell input keyevent 3; sleep 4; echo "календарь из меню, меню открыто: [$(where "Find an app")]"; shot both; $A shell input keyevent 3; sleep 3
XY=$(where "Calendar"); $A shell input tap $XY; sleep 5; $A shell input keyevent 3; sleep 4; echo "календарь с экрана, меню закрыто: [$(where "Find an app")]"
# закреплённый экран
hold 50 60; press "Lock the screen layout"; sleep 3; XY=$(where "Calendar"); echo "закреплено, календарь: $XY"; $A shell input draganddrop $XY $((W / 2)) $((H * 62 / 100)) 1500; sleep 3; echo "после попытки: $(where "Calendar")"; shot lock
hold 50 60; press "Unlock the screen layout"; sleep 3
# папки в меню: новая, с двумя приложениями, открыть и запустить из неё
$A shell input keyevent 3; sleep 4; sw 50 70 50 25 250 3; shot sh1; press "New folder|\\+ New folder"; sleep 3
press "Folder name"; sleep 2; $A shell input text "Mine"; sleep 1; $A shell input keyevent 111; sleep 1; for n in "Files" "Clock" "Settings"; do press "$n: off"; sleep 1; done; shot sh2; for n in 1 2 3; do [ -n "$(where "Apps in the folder")" ] && { $A shell input keyevent 4; sleep 3; }; done
[ -z "$(where "Mine")" ] && { sw 50 70 50 25 250 3; }; shot sh3; press "Mine"; sleep 2; shot sh4; XY=$(where "Clock"); echo "в папке часы: $XY"
XY=$(where "Clock"); [ -n "$XY" ] && { $A shell input swipe $XY $XY 900; sleep 2; shot sh5; $A shell input keyevent 4; sleep 2; }
XY=$(where "Mine"); [ -n "$XY" ] && { $A shell input swipe $XY $XY 900; sleep 2; shot sh6; $A shell input keyevent 4; sleep 2; }
$A shell input keyevent 4; sleep 2; echo "«назад» из папки, меню открыто: $(where "Find an app")"; XY=$(where "Camera"); $A shell input swipe $XY $XY 900; sleep 2; press "To a menu folder"; sleep 2; shot sh7; press "Mine"; sleep 2; shot sh8
$A shell input keyevent 3; sleep 2; $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; find "Menu folders"; press "Menu folders"; sleep 3; shot sh9; $A shell input keyevent 3; sleep 3
menuapp; $A shell "input keyevent 3; screencap -p /sdcard/m1.png; screencap -p /sdcard/m2.png; screencap -p /sdcard/m3.png"; sleep 3; take m1; take m2; take m3; shot m4
echo "из меню, после «домой»: иконка на $(where "Files|Clock|Downloads")"; $A shell input keyevent 3; sleep 3; shot m5; echo "после второго «домой», поиск: [$(where "Find an app")]"
# жест «домой»: систему спрашивает, где иконка (Android 11+)
if [ "$($A shell getprop ro.build.version.sdk | tr -d '\r')" -ge 30 ]; then
  $A shell cmd overlay enable com.android.internal.systemui.navbar.gestural; sleep 8; $A shell input keyevent 3; sleep 4
  echo "жесты: $($A shell settings get secure navigation_mode)"; XY=$(where "Camera"); echo "камера на $XY"
  $A shell input tap $XY; sleep 5
  $A shell "input swipe $((W / 2)) $((H - 5)) $((W / 2)) $((H * 55 / 100)) 250 & screencap -p /sdcard/g1.png; screencap -p /sdcard/g2.png; screencap -p /sdcard/g3.png; screencap -p /sdcard/g4.png; screencap -p /sdcard/g5.png; wait"; sleep 3
  for n in 1 2 3 4 5; do take g$n; done; shot g6; $A shell input keyevent 3; sleep 2; menuapp
  $A shell "input swipe $((W / 2)) $((H - 5)) $((W / 2)) $((H * 55 / 100)) 250 & screencap -p /sdcard/n1.png; screencap -p /sdcard/n2.png; screencap -p /sdcard/n3.png; screencap -p /sdcard/n4.png; wait"; sleep 3
  for n in 1 2 3 4; do take n$n; done; shot n5; $A shell input keyevent 3; sleep 3; $A logcat -d | grep "gesture" | grep LauncherYou | cut -c1-200 | tail -5
fi
# новое: быстрые действия, жесты, точки, пак иконок, умные папки, энергосбережение, языки
XY=$(where "Settings"); $A shell input swipe $XY $XY 900; sleep 3; shot actions; $A shell input keyevent 4; sleep 2
BT=$(ls -d $ANDROID_HOME/build-tools/* | sort -V | tail -1); PL=$(ls -d $ANDROID_HOME/platforms/android-3[0-9] | sort -V | tail -1)
$BT/aapt2 compile --dir tools/pack/res -o pack.zip && $BT/aapt2 link -I $PL/android.jar --manifest tools/pack/AndroidManifest.xml -o pack.apk pack.zip
keytool -genkeypair -keystore pack.jks -storepass 123456 -alias a -keyalg RSA -dname CN=a -validity 30 2>/dev/null; $BT/apksigner sign --ks pack.jks --ks-pass pass:123456 pack.apk && $A install -r pack.apk | tail -1
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; top; press "Icons"; sleep 2; press "Theme"; sleep 1; find "Icon pack"; press "Icon pack"; sleep 2; shot packs; press "Test pack"; sleep 4; top; shot packon
find "Notification dots"; press "Notification dots.*"; sleep 2; shot dots1; $A shell cmd notification allow_listener $P/$P.Dots; sleep 2; $A shell input keyevent 4; sleep 1
press "Gestures"; sleep 2; press "Double tap"; sleep 2; shot gest1; press "Search"; sleep 2; shot gest2; $A shell input keyevent 4; sleep 1
press "Smart folders"; sleep 3; shot smart; press "Make a folder"; sleep 3
$A shell cmd notification post -t Test tag "Hello" 2>&1 | tail -1
$A shell input keyevent 3; sleep 8; shot packed; sw 50 70 50 25 250 3; shot packed2; $A shell input keyevent 3; sleep 2
$A logcat -d | grep "LauncherYou: pack" | cut -c1-160 | tail -3
$A shell "input tap $((W / 2)) $((H * 60 / 100)); input tap $((W / 2)) $((H * 60 / 100))"; sleep 4; shot twotaps; $A shell input keyevent 3; sleep 2
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; find "Turbo while saving battery"; press "Turbo while saving battery.*"; sleep 1; shot saver
$A shell dumpsys battery unplug; $A shell settings put global low_power 1; sleep 3; $A shell input keyevent 3; sleep 5; echo "энергосбережение: $($A shell settings get global low_power)"
XY=$(where "Gallery|Photos"); $A shell input swipe $XY $XY 900; sleep 2; shot turbo; $A shell input keyevent 4; $A shell settings put global low_power 0; $A shell dumpsys battery reset; sleep 3
if [ "$($A shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]; then for L in uk ru; do
  $A shell cmd locale set-app-locales $P --user 0 --locales $L; sleep 2; $A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 4; shot lang$L; sw 50 80 50 25 500 2; shot lang2$L
done; $A shell cmd locale set-app-locales $P --user 0 --locales en; sleep 2; $A shell input keyevent 3; sleep 4; fi
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; top; [ -z "$(where "LauncherYou")" ] && { $A shell input keyevent 4; sleep 2; }; find "About"; press "About"; sleep 3; shot about; press "First steps"; sleep 3; shot again; $A shell input keyevent 4; sleep 3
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
$A shell am start -W -n $P/.SettingsActivity >/dev/null; sleep 3; C=$(where "Launcher color"); echo "цвет: $C"; $A shell input tap $((W * 74 / 100)) $((${C#* } + H * 5 / 100)); sleep 3; shot color1
$A shell input keyevent 3; sleep 4; sw 50 70 50 25 250 3; shot color2; $A shell input keyevent 3; sleep 2
$A shell am force-stop $P; $A shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME | grep -E "TotalTime|Activity"; sleep 1; shot restart
echo "память:"; $A shell dumpsys meminfo $P | grep -E "TOTAL( PSS)?:|TOTAL " | head -2
finish 0
