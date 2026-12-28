"""The icon of the launcher: a small phone with a grid and the card at the bottom."""
import math, os
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'res')
def rr(x, y, w, h, r): return 'M%g,%g h%g a%g,%g 0 0 1 %g,%g v%g a%g,%g 0 0 1 -%g,%g h-%g a%g,%g 0 0 1 -%g,-%g v-%g a%g,%g 0 0 1 %g,-%gZ' % (x+r, y, w-2*r, r, r, r, r, h-2*r, r, r, r, r, w-2*r, r, r, r, r, h-2*r, r, r, r, r)
def dot(x, y, r): return 'M%g,%g a%g,%g 0 1 0 %g,0 a%g,%g 0 1 0 -%g,0Z' % (x-r, y, r, r, 2*r, r, r, 2*r)
def cookie(x, y, r):
    p = [(x + r*(1+.09*math.cos(8*a))*math.cos(a), y + r*(1+.09*math.cos(8*a))*math.sin(a)) for a in (i*math.pi/36 for i in range(72))]
    return 'M' + ' L'.join('%.1f,%.1f' % q for q in p) + 'Z'
X, Y, W, H = 34.5, 25, 39, 58
body = rr(X, Y, W, H, 8.5)
dock = rr(X+4, Y+H-15.5, W-8, 11.5, 5)
clock = rr(X+4, Y+6, W-8, 14, 5)
hole = dot(X+W/2, Y+3.1, 1.1)
hands = rr(X+8, Y+10, 11, 2.4, 1.2) + ' ' + rr(X+8, Y+14, 17, 2.4, 1.2)
xs, ys = [43.6, 54, 64.4], [51.3, 60.6]
grid = [(cookie if (i + j) % 3 == 0 else dot)(x, y, 3.6) for j, y in enumerate(ys) for i, x in enumerate(xs)]
low = [dot(x, Y+H-9.75, 2.9) for x in xs]
def vec(paths): return '<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n' + ''.join('    <path android:fillColor="%s" android:fillType="evenOdd" android:pathData="%s"/>\n' % p for p in paths) + '</vector>\n'
fg = [('#F4EDFF', body), ('#4A3080', ' '.join(grid[::2])), ('#9A7BD6', ' '.join(grid[1::2])), ('#D3BCF8', dock), ('#7A55C7', clock), ('#F4EDFF', hands), ('#4A3080', hole), ('#4A3080', ' '.join(low))]
open(R+'/drawable/icon_fg.xml', 'w').write(vec(fg))
open(R+'/drawable/icon_mono.xml', 'w').write(vec([('#000000', ' '.join([body, hole, clock, hands] + grid + [dock] + low))]))
open(R+'/drawable/icon_bg.xml', 'w').write('<?xml version="1.0" encoding="utf-8"?>\n<shape xmlns:android="http://schemas.android.com/apk/res/android"><gradient android:angle="315" android:startColor="#7A55C7" android:endColor="#3D2470"/></shape>\n')
svg = lambda paths, bg: '<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="360" height="360"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#7A55C7"/><stop offset="1" stop-color="#3D2470"/></linearGradient></defs><circle cx="54" cy="54" r="36" fill="%s"/>%s</svg>' % (bg, ''.join('<path fill="%s" fill-rule="evenodd" d="%s"/>' % (c, d) for c, d in paths))
open('/tmp/icon1.svg', 'w').write(svg(fg, 'url(#g)'))
open('/tmp/icon2.svg', 'w').write(svg([('#3D2470', ' '.join([body, hole, clock, hands] + grid + [dock] + low))], '#E6DAFB'))
