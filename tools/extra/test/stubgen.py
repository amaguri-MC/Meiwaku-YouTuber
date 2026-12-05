#!/usr/bin/env python3
"""apidump（javap -p の出力）から型チェック専用の Java スタブを生成する。
使い方: stubgen.py <出力ディレクトリ>   （ここでビルドできないため、javac で props のコードの型を検証する用）
"""
import os, re, sys

DUMPS = ['/home/claude/apidump/minecraft', '/home/claude/apidump/minecraft-client', '/home/claude/apidump/fabric']
OUT = sys.argv[1]

MODS = ('public', 'protected', 'private', 'static', 'final', 'abstract', 'synchronized', 'native', 'default',
        'strictfp', 'transient', 'volatile')


def match_angle(s, i):
    """s[i]=='<' の対応する '>' の位置を返す"""
    d = 0
    for j in range(i, len(s)):
        if s[j] == '<': d += 1
        elif s[j] == '>':
            d -= 1
            if d == 0: return j
    return -1


def split_top(s, sep=','):
    out, d, cur = [], 0, ''
    for ch in s:
        if ch == '<': d += 1
        elif ch == '>': d -= 1
        if ch == sep and d == 0:
            out.append(cur.strip()); cur = ''
        else:
            cur += ch
    if cur.strip(): out.append(cur.strip())
    return out


def tname(t):
    """型トークンの $ を . に（ネスト）。"""
    return re.sub(r'\$(?=[A-Za-z_])', '.', t)


def default_for(t):
    return {'boolean': 'false', 'byte': '(byte)0', 'short': '(short)0', 'char': '(char)0', 'int': '0',
            'long': '0L', 'float': '0f', 'double': '0d'}.get(t, 'null')


classes = {}   # fq(with $) -> dict(header, members)


def parse_file(path):
    cur = None
    for line in open(path, encoding='utf-8', errors='replace'):
        line = line.rstrip('\n')
        if line.startswith('Compiled from'):
            continue
        if cur is None:
            if line.endswith('{') and not line.startswith(' '):
                cur = {'header': line[:-1].strip(), 'members': []}
        else:
            if line == '}':
                m = re.search(r'\b(class|interface|enum)\s+([\w.$]+)', cur['header'])
                if m:
                    classes[m.group(2)] = cur
                cur = None
            elif line.startswith('  '):
                cur['members'].append(line.strip())


for d in DUMPS:
    for root, _, files in os.walk(d):
        for f in files:
            if f.endswith('.txt'):
                parse_file(os.path.join(root, f))

# 除外: 無名クラス・ラムダ・package-info
def keep(fq):
    if re.search(r'\$\d', fq) or fq.endswith('package-info') or '$$' in fq:
        return False
    return True

names = {k for k in classes if keep(k)}


def parse_header(h):
    mods = []
    toks = h.split()
    i = 0
    while i < len(toks) and toks[i] in ('public', 'protected', 'private', 'static', 'final', 'abstract', 'sealed', 'non-sealed'):
        mods.append(toks[i]); i += 1
    kind = toks[i]; i += 1
    rest = h.split(kind, 1)[1].strip() if kind in h else ''
    # 名前＋ジェネリクス
    m = re.match(r'([\w.$]+)', rest)
    fq = m.group(1)
    rest = rest[m.end():]
    tparams = ''
    if rest.startswith('<'):
        j = match_angle(rest, 0)
        tparams = rest[:j + 1]
        rest = rest[j + 1:]
    ext, impl = None, []
    mm = re.search(r'\bextends\s+(.*?)(?=\s+implements\s|$)', rest)
    if mm: ext = mm.group(1).strip()
    mm = re.search(r'\bimplements\s+(.*)$', rest)
    if mm: impl = split_top(mm.group(1))
    return mods, kind, fq, tparams, ext, impl


def render_members(fq, info, kind, is_enum, supers_known, simple):
    lines = []
    seen = set()
    enum_consts = []
    for mem in info['members']:
        if 'lambda$' in mem or '$VALUES' in mem or mem == 'static {};' or mem.startswith('static {}'):
            continue
        if not mem.endswith(';'):
            continue
        s = mem[:-1].strip()
        toks = s.split()
        mods = []
        while toks and toks[0] in MODS:
            mods.append(toks.pop(0))
        if 'private' in mods:
            continue
        pkgpriv = not any(x in mods for x in ('public', 'protected'))
        if pkgpriv and kind != 'interface':
            continue
        s = ' '.join(toks)
        tparams = ''
        if s.startswith('<'):
            j = match_angle(s, 0)
            tparams = s[:j + 1] + ' '
            s = s[j + 1:].strip()
        if '(' not in s:
            # フィールド
            m = re.match(r'(.*\S)\s+([\w$]+)$', s)
            if not m: continue
            ty, name = tname(m.group(1)), m.group(2)
            if '$' in name: continue
            if is_enum and 'static' in mods and 'final' in mods and ty == tname(fq):
                enum_consts.append(name); continue
            init = ''
            if 'final' in mods or kind == 'interface':
                init = ' = ' + default_for(ty)
            lines.append(f"  {' '.join(x for x in mods if x not in ('transient','volatile'))} {ty} {name}{init};")
            continue
        idx = s.index('(')
        before = s[:idx].rstrip()
        close = s.rindex(')')
        params = s[idx + 1:close]
        throws = s[close + 1:].strip()
        m = re.search(r'([\w$]+)$', before)
        name = m.group(1)
        ret = before[:m.start()].strip()
        if ret.endswith('.'):
            ret = ''
        ps = split_top(params)
        pdecl = []
        for k, p in enumerate(ps):
            p = tname(p)
            if p.endswith('...'):
                pdecl.append(f"{p} p{k}")
            else:
                pdecl.append(f"{p} p{k}")
        plist = ', '.join(pdecl)
        mods = [x for x in mods if x not in ('synchronized', 'native', 'strictfp')]
        th = (' throws ' + tname(throws.split('throws', 1)[1].strip())) if throws.startswith('throws') else ''
        key = (name, tuple(re.sub(r'<.*', '', p) for p in ps)) if ret else None
        is_ctor = not ret
        if is_ctor:
            if name != simple and tname(name).split('.')[-1] != simple: continue
            if is_enum: continue
            sup = 'super((java.lang.Void) null); ' if supers_known else ''
            lines.append(f"  {' '.join(mods)} {tparams}{simple}({plist}){th} {{ {sup}}}")
            continue
        if key in seen:
            continue
        seen.add(key)
        ret = tname(ret)
        abstract = 'abstract' in mods and not is_enum
        if is_enum: mods = [x for x in mods if x != 'abstract']
        body = ';' if (abstract or (kind == 'interface' and 'default' not in mods and 'static' not in mods)) else ' { throw null; }'
        if kind == 'interface' and body == ';':
            mods = [x for x in mods if x != 'abstract']
            lines.append(f"  {tparams}{ret} {name}({plist}){th};")
        else:
            lines.append(f"  {' '.join(mods)} {tparams}{ret} {name}({plist}){th}{body}")
    return lines, enum_consts


children = {}
for fq in names:
    pkg, _, nm = fq.rpartition('.')
    if '$' in nm:
        outer = pkg + '.' + nm.rsplit('$', 1)[0]
        children.setdefault(outer, []).append(fq)


def render_class(fq, indent=''):
    info = classes[fq]
    mods, kind, _, tparams, ext, impl = parse_header(info['header'])
    simple = fq.rpartition('.')[2].rsplit('$', 1)[-1]
    is_enum = ext is not None and ext.startswith('java.lang.Enum')
    is_record = ext == 'java.lang.Record'
    if is_record: ext = None
    if is_enum: ext = None
    mods = [m for m in mods if m in ('public', 'abstract', 'final')]
    nested = '$' in fq.rpartition('.')[2]
    if 'public' not in mods: mods.insert(0, 'public')
    if is_enum or kind == 'interface': mods = [m for m in mods if m not in ('abstract', 'final')]
    if nested and kind != 'interface' and not is_enum: mods.append('static')
    extc = tname(ext) if ext else ''
    sk = bool(ext) and ext.split('<')[0].replace('$', '$') in names
    lines, consts = render_members(fq, info, kind, is_enum, sk, simple)
    head = ' '.join(mods)
    if is_enum:
        out = f"{head} enum {simple}"
    elif kind == 'interface':
        out = f"{head} interface {simple}{tname(tparams)}"
        if impl or ext:
            out += ' extends ' + ', '.join([tname(x) for x in ([ext] if ext else []) + impl])
        impl = []
        ext = None
    else:
        out = f"{head} class {simple}{tname(tparams)}"
        if ext: out += ' extends ' + extc
    if impl and kind != 'interface':
        out += ' implements ' + ', '.join(tname(x) for x in impl)
    body = []
    if is_enum:
        body.append('  ' + ', '.join(consts) + ';' if consts else '  ;')
    elif kind != 'interface':
        sup = 'super((java.lang.Void) null); ' if sk else ''
        body.append(f"  protected {simple}(java.lang.Void $stub) {{ {sup}}}")
    body += lines
    for ch in sorted(children.get(fq, [])):
        if ch in names:
            body.append(render_class(ch))
    return out + ' {\n' + '\n'.join(body) + '\n}'


count = 0
for fq in sorted(names):
    pkg, _, nm = fq.rpartition('.')
    if '$' in nm: continue
    try:
        src = f"package {pkg};\n\n" + render_class(fq) + "\n"
    except Exception as e:
        print('skip', fq, e, file=sys.stderr)
        continue
    p = os.path.join(OUT, pkg.replace('.', '/'), nm + '.java')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, 'w').write(src)
    count += 1
print('stubs', count, file=sys.stderr)
