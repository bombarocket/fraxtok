"""Bounded lock wait for Pine 0.3.0's arm64 bridge trampoline (libpine.so).

Pine's bridge trampoline takes a per-hook spin lock, stores the argument registers in a
shared "extras" block and enters Java; Java copies the block and releases the lock. If the
holder is paused by the GC inside that window, a second thread entering the same hooked
method spins forever in native code, never reaches a suspend point, the GC never finishes
and the whole app freezes with one core at 100%.

This rewrite keeps the same template size and the same extras layout, but bounds the wait
(~10 ms of the generic timer: 0x40000 ticks). On timeout the call runs the original method
without the hook callback, which lets the waiting thread reach a suspend point, so the GC
can finish and the lock holder can continue. Packing the register stores into stp pairs
frees the space needed. Literal slots move, and their exported symbols are updated
(Pine computes the offsets from those symbols at runtime).

usage: py -I patch_pine_lock.py <in libpine.so> <out libpine.so>
"""
import struct, sys

START, END = 0x12F10, 0x12FB0          # pine_bridge_jump_trampoline .. pine_method_jump_trampoline
ORIGINAL_HEAD = bytes.fromhex("b10300581f0011eb21030054910300580200001" "45f2003d530fe5f88")
LIT = ["target_method", "extras", "bridge_method", "bridge_entry", "call_origin_entry"]


def ldr_lit(rt, pc, target): return 0x58000000 | ((((target - pc) >> 2) & 0x7FFFF) << 5) | rt
def bcond(cond, pc, target): return 0x54000000 | ((((target - pc) >> 2) & 0x7FFFF) << 5) | cond
def cbz(rt, pc, target, nz=False): return (0x35000000 if nz else 0x34000000) | ((((target - pc) >> 2) & 0x7FFFF) << 5) | rt
def stp_d(t, t2, n, off): return 0x6D000000 | ((off // 8) << 15) | (t2 << 10) | (n << 5) | t


def build():
    code_len = 30 * 4
    lit = {name: START + code_len + 8 * i for i, name in enumerate(LIT)}
    assert lit["call_origin_entry"] + 8 == END
    L = {}
    prog = [
        ("ldr_lit", 17, "target_method"),
        ("raw", 0xEB11001F),                    # cmp x0, x17
        ("bne", "jto"),
        ("ldr_lit", 17, "extras"),
        ("raw", 0xD53BE049),                    # mrs x9, cntvct_el0 (wait start)
        ("label", "retry"),
        ("raw", 0x885FFE30),                    # ldaxr w16, [x17]
        ("cbz", 16, "wait"),                    # 0 = taken
        ("raw", 0x8810FE3F),                    # stlxr w16, wzr, [x17]
        ("cbnz", 16, "retry"),
        ("raw", 0x91001230),                    # add x16, x17, #4
        ("raw", 0xA9000A01),                    # stp x1, x2, [x16]        (extras+4, +0xc)
        ("raw", 0xF9000A03),                    # str x3, [x16, #0x10]     (extras+0x14)
        ("raw", stp_d(0, 1, 16, 0x18)),         # d0,d1 -> extras+0x1c
        ("raw", stp_d(2, 3, 16, 0x28)),
        ("raw", stp_d(4, 5, 16, 0x38)),
        ("raw", stp_d(6, 7, 16, 0x48)),
        ("raw", 0xAA0003E1),                    # mov x1, x0
        ("raw", 0xAA1103E2),                    # mov x2, x17
        ("raw", 0x910003E3),                    # mov x3, sp
        ("ldr_lit", 0, "bridge_method"),
        ("ldr_lit", 17, "bridge_entry"),
        ("raw", 0xD61F0220),                    # br x17
        ("label", "wait"),
        ("raw", 0xD503205F),                    # wfe
        ("raw", 0xD53BE04A),                    # mrs x10, cntvct_el0
        ("raw", 0xCB09014A),                    # sub x10, x10, x9
        ("raw", 0xF1400000 | (0x40 << 10) | (10 << 5) | 31),  # cmp x10, #0x40, lsl #12
        ("blo", "retry"),
        ("label", "jto"),                       # timeout or other method: run the original code
        ("ldr_lit", 17, "call_origin_entry"),
        ("raw", 0xD61F0220),                    # br x17
        ("raw", 0xD503201F),                    # nop (padding; literals start 8-aligned)
    ]
    pc = START
    for op in prog:
        if op[0] == "label": L[op[1]] = pc
        else: pc += 4
    assert pc == START + code_len, hex(pc)
    out, pc = [], START
    for op in prog:
        k = op[0]
        if k == "label": continue
        if k == "raw": w = op[1]
        elif k == "ldr_lit": w = ldr_lit(op[1], pc, lit[op[2]])
        elif k == "bne": w = bcond(1, pc, L[op[1]])
        elif k == "blo": w = bcond(3, pc, L[op[1]])
        elif k == "cbz": w = cbz(op[1], pc, L[op[2]])
        elif k == "cbnz": w = cbz(op[1], pc, L[op[2]], True)
        out.append(struct.pack("<I", w)); pc += 4
    return b"".join(out) + b"\0" * 40, lit


def main(src, dst):
    data = bytearray(open(src, "rb").read())
    # .data maps vaddr 0x12f00 at file offset 0x10f00 in this exact build
    off = START - 0x2000
    if data[off:off + len(ORIGINAL_HEAD)] != ORIGINAL_HEAD:
        raise SystemExit("unexpected libpine.so: trampoline does not match Pine 0.3.0 arm64")
    blob, lit = build()
    assert len(blob) == END - START
    data[off:off + len(blob)] = blob
    # .dynsym at 0x2f8, .dynstr at 0x1078 (both in the first PT_LOAD, file offset == vaddr)
    dynsym, dynstr, count = 0x2F8, 0x1078, 0x8A0 // 24
    moved = 0
    for i in range(count):
        e = dynsym + 24 * i
        name_off = struct.unpack_from("<I", data, e)[0]
        name = bytes(data[dynstr + name_off:data.index(b"\0", dynstr + name_off)]).decode()
        for k in LIT:
            if name == "pine_bridge_jump_trampoline_" + k:
                struct.pack_into("<Q", data, e + 8, lit[k]); moved += 1
    if moved != len(LIT): raise SystemExit("symbols not found: %d" % moved)
    open(dst, "wb").write(data)
    try:
        import capstone
        md = capstone.Cs(capstone.CS_ARCH_ARM64, capstone.CS_MODE_ARM)
        for ins in md.disasm(blob[:120], START): print(hex(ins.address), ins.mnemonic, ins.op_str)
        for k, v in lit.items(): print("literal", k, hex(v))
    except ImportError:
        pass


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
