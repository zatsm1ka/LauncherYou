#!/usr/bin/env python3
"""Puts a theme from a GitHub issue into themes/index.json. Runs only after a person of the project has set the label "theme-ok".

The text of the issue comes from a stranger: it is only read as data, and only known settings with plain numbers are taken."""
import json, os, re, sys

LOOK = 'shape|look|lookMenu|hue|grad|gradHue|icon|text|font|textHue|labels|card|back|veil|spin|detail|signs|open|chargeLine|chargeColor|chargeWide'


def word(s, most):
    return re.sub(r'[\x00-\x1f\x7f<>`]', ' ', s).strip()[:most]


def read(body):
    s = body.replace('\r', '')
    at = s.find('LauncherYou theme 1\n')
    if at < 0: return None
    l = s[at:].split('\n', 4)
    if len(l) < 5 or l[3].strip() != '---': return None
    look = [x for x in l[4].split('\n') if re.fullmatch(r'(%s)=(true|false|-?[0-9]{1,4})|shapes=[0-9._]{1,200}' % LOOK, x)]
    name, by = word(l[1], 40), word(l[2], 30)
    return {'name': name, 'by': by, 'look': '\n'.join(look[:40]) + '\n'} if name and look else None


def add(path, number, body):
    t = read(body)
    if not t: return 'bad'
    all = json.load(open(path, encoding='utf-8')) if os.path.exists(path) else {'v': 1, 'themes': []}
    # the same issue again replaces its theme
    all['themes'] = [x for x in all['themes'] if x.get('issue') != number]
    t = {'id': max([x['id'] for x in all['themes']], default=0) + 1, 'issue': number, **t}
    all['themes'].append(t)
    with open(path, 'w', encoding='utf-8') as f:
        f.write('{"v": 1, "themes": [\n' + ',\n'.join(json.dumps(x, ensure_ascii=False) for x in all['themes']) + '\n]}\n')
    return 'ok'


if __name__ == '__main__':
    e = json.load(open(os.environ['GITHUB_EVENT_PATH'], encoding='utf-8'))['issue']
    print(add(sys.argv[1], int(e['number']), e.get('body') or ''))
