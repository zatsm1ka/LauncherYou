"""Closing of an app: its window shrinks into the icon. Android plays only ready resources here, so there is one for every
place of an icon on the screen. The movement is the spring of Launcher3 (stiffness 200, damping 0.8), cut where it first arrives."""
import math, os, sys
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'res')
COLS, ROWS, S = 11, 15, .17
W, Z = math.sqrt(200), .8
WD = W * math.sqrt(1 - Z * Z)
END = (math.pi - math.acos(Z)) / WD
at = lambda t: 1 - math.exp(-Z * W * t) * (math.cos(WD * t) + Z * W / WD * math.sin(WD * t))
N = 24
path = 'M 0,0 ' + ' '.join('L %.4f,%.4f' % (i / N, at(END * i / N)) for i in range(1, N)) + ' L 1,1'
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'
open(R + '/anim/into_icon.xml', 'w').write(HEAD + '<pathInterpolator %s android:pathData="%s"/>\n' % (NS, path))
styles = ''; items = ''
for y in range(ROWS):
    for x in range(COLS):
        px, py = [((.06 + .88 * v / (n - 1)) - S / 2) / (1 - S) * 100 for v, n in ((x, COLS), (y, ROWS))]
        n = 'out_%02d_%02d' % (x, y)
        open(R + '/anim/%s.xml' % n, 'w').write(HEAD + ('<set %s android:zAdjustment="top" android:shareInterpolator="false" android:detachWallpaper="true">'
            '<scale android:fromXScale="1" android:toXScale="%s" android:fromYScale="1" android:toYScale="%s" android:pivotX="%.1f%%" android:pivotY="%.1f%%" android:duration="%d" android:interpolator="@anim/into_icon"/>'
            '<alpha android:fromAlpha="1" android:toAlpha="0" android:startOffset="80" android:duration="130" android:interpolator="@android:interpolator/linear"/></set>\n') % (NS, S, S, px, py, round(END * 1000)))
        styles += '    <style name="HomeWindow.%s">\n' % n + ''.join('        <item name="android:%s">@anim/%s</item>\n' % (k, n) for k in ('wallpaperOpenExitAnimation', 'taskToFrontExitAnimation', 'taskCloseExitAnimation')) + '    </style>\n'
        items += '        <item>@style/HomeWindow.%s</item>\n' % n
open(R + '/values/windows.xml', 'w').write(HEAD + '<!-- made by tools/windows.py -->\n<resources>\n' + styles + '    <array name="windows">\n' + items + '    </array>\n</resources>\n')
print(COLS * ROWS, 'places,', round(END * 1000), 'ms')
