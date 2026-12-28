# Made by xPaiiN <3
# github.com/xPaiiN/mst2-carplay-vc
# v3.0
"""Translate the CarPlay settings menu. Needs Python 3.6 or newer, nothing to install.

    python texts.py new fr        writes fr.csv, fill the column "text"
    python texts.py check fr.csv  checks your file: missing texts, too long texts, letters the unit can't show
    python texts.py merge fr.csv  adds the checked language to strings.csv
    python texts.py check         checks strings.csv
"""
import csv
import json
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
STRINGS = HERE / 'strings.csv'
WIDTH = json.loads((HERE / 'widths.json').read_text(encoding='utf-8'))
ROW = 612          # pixels of a row without a value
ROW_VALUE = 574    # text and value together
# longest value shown behind a text; a name without "=" is another text of the same language
VALUES = {'zoom': '=1110\u00d7666 \u2192 1736\u00d71042', 'resolution': '=1000\u00d7600 \u2192 960\u00d7576', 'scale': '=125 %', 'hmi': '=H29.319.120',
          'fw': '=0516', 'unit': '=ZR', 'version': '=v3.0.1', 'color.now': '=#DDDDDD', 'color.saved': '=#DDDDDD', 'language': 'language.name',
          'share': 'na', 'cover': 'na', 'time': 'na', 'shuffle': 'na', 'phone': 'na', 'audiobox': 'na', 'light': 'na', 'f.media': 'off',
          'f.audiobox': 'na.short', 'f.names': 'off', 'ambient': 'na.short', 'park': 'na.short'}
NOTES = {'settings': 'title of the menu', 'language.name': 'name of your language in your language, e.g. Deutsch', 'na.short': 'very short form of "Not available"',
         'time': 'line 4 = fourth text line in the cluster', 'park': 'black screen while the small front parking view is open', 'on': 'switch is on', 'off': 'switch is off',
         'sure': 'the same button asks again', 'save.sure': 'the same button asks again', 'zoom': 'name of an iOS function, better keep it',
         'share': 'name of the button in iOS map apps', 'scale': 'how large CarPlay is drawn'}


def width(text):
    return sum(WIDTH.get(c, 20.0) for c in text)


def read(path):
    raw = path.read_bytes().decode('utf-8-sig')
    first = raw.split('\n', 1)[0]
    return [r for r in csv.reader(raw.splitlines(), delimiter=';' if first.count(';') > first.count(',') else ',') if any(x.strip() for x in r)]


def strings():
    rows = read(STRINGS)
    return rows[0][1:], [r[0] for r in rows[1:]], {r[0]: r[1:] for r in rows[1:]}


def limit(key, text):
    value = VALUES.get(key)
    if not value:
        return ROW
    return min(ROW, ROW_VALUE - width(value[1:] if value[0] == '=' else text.get(value, '')))


def problems(text, keys):
    out = []
    for key in keys:
        t = text.get(key, '')
        if not t.strip():
            out.append('%s: no text' % key)
            continue
        over = width(t) - limit(key, text)
        if over > 0:
            out.append('%s: too long, about %d letters less: %s' % (key, int(over / 11) + 1, t))
        strange = sorted({c for c in t if c not in WIDTH})
        if strange:
            out.append('%s: letters not checked on the unit yet: %s' % (key, ' '.join(strange)))
    out += ['%s: unknown name, not used by the menu' % k for k in text if k not in keys]
    return out


def load(path):
    langs, keys, _ = strings()
    rows = read(path)
    head = [h.strip().lower() for h in rows[0]]
    if 'key' not in head or 'text' not in head:
        sys.exit('The first line needs the columns "key" and "text".')
    k, t = head.index('key'), head.index('text')
    return keys, {r[k].strip(): (r[t].strip() if len(r) > t else '') for r in rows[1:]}


def code(name):
    if not re.fullmatch(r'[a-z]{2}', name):
        sys.exit('Use the two letters of your language, e.g. fr, es, it, pl, cs.')
    return name


def main(args):
    if len(args) == 2 and args[0] == 'new':
        langs, keys, text = strings()
        target = HERE / (code(args[1]) + '.csv')
        if target.exists() or args[1] in langs:
            sys.exit('%s already exists.' % args[1])
        en = {key: text[key][langs.index('en')] for key in keys}
        with target.open('w', encoding='utf-8-sig', newline='') as f:
            w = csv.writer(f)
            w.writerow(['key', 'english', 'german', 'text', 'max letters', 'note'])
            for key in keys:
                w.writerow([key, en[key], text[key][langs.index('de')], '', int(limit(key, en) / 11), NOTES.get(key, '')])
        print('%s written, fill the column "text".' % target.name)
        return 0
    if len(args) == 2 and args[0] in ('check', 'merge'):
        path = pathlib.Path(args[1])
        keys, text = load(path)
        bad = problems(text, keys)
        print('\n'.join(bad) if bad else 'Everything ok, %d texts.' % len(keys))
        if bad or args[0] == 'check':
            return 1 if bad else 0
        lang = code(path.stem)
        langs, keys, old = strings()
        if lang in langs:
            sys.exit('%s is already in strings.csv.' % lang)
        with STRINGS.open('w', encoding='utf-8', newline='') as f:
            w = csv.writer(f, lineterminator='\n')
            w.writerow(['key'] + langs + [lang])
            for key in keys:
                w.writerow([key] + old[key] + [text[key]])
        print('%s added to strings.csv.' % lang)
        return 0
    if args == ['check']:
        langs, keys, text = strings()
        bad = [l + ' ' + p for i, l in enumerate(langs) for p in problems({k: text[k][i] for k in keys}, keys)]
        print('\n'.join(bad) if bad else 'Everything ok: %s, %d texts.' % (', '.join(langs), len(keys)))
        return 1 if bad else 0
    print(__doc__)
    return 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
