"""Generates typed hook stubs, one class per method shape: gen_stubs.py <out dir> <shape:count> ...

Shape: return type, '_', parameters. L reference, I int and smaller, J long, F float, D double, V void.
hN is entered instead of the hooked method, bN is the slot that receives the original one."""
import os, sys
TYPES = {'L': 'Object', 'I': 'int', 'J': 'long', 'F': 'float', 'D': 'double', 'V': 'void'}

def source(shape, count):
    ret, params = shape.split('_')
    sig = ','.join('%s a%d' % (TYPES[p], i) for i, p in enumerate(params))
    args = ','.join('a%d' % i for i in range(len(params)))
    out = ['package dev.aiskip.stub;', 'public final class S_%s{' % shape,
           ' public static final dev.aiskip.HookCall[] C=new dev.aiskip.HookCall[%d];' % count, ' public static Object mark;']
    for n in range(count):
        call = 'C[%d].%s(new Object[]{%s});' % (n, ret.lower(), args)
        out.append(' public static %s h%d(%s)throws Throwable{%s%s}' % (TYPES[ret], n, sig, '' if ret == 'V' else 'return ', call))
        out.append(' public static %s b%d(%s)throws Throwable{throw new IllegalStateException("%d");}' % (TYPES[ret], n, sig, n))
    return '\n'.join(out + ['}', ''])

def main(out, items):
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, 'All.java'), 'w', encoding='utf-8') as f:
        f.write('package dev.aiskip.stub;\npublic final class All{public static final String SHAPES="%s";}\n' % ' '.join(i.split(':')[0] for i in items))
    for old in os.listdir(out):
        if old.startswith('S_') and old.endswith('.java'): os.remove(os.path.join(out, old))
    for item in items:
        shape, count = item.split(':')
        with open(os.path.join(out, 'S_%s.java' % shape), 'w', encoding='utf-8') as f: f.write(source(shape, int(count)))

if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2:])
