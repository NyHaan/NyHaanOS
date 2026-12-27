"""Genera crclist_boot.txt para TU boot parcheado.

El bootloader de ingres rechaza una imagen cuya suma no este en la lista, y cada boot
parcheado tiene la suya. Uso:  python crc_boot.py boot_parcheado.img
"""
import os
import sys
import zlib

if len(sys.argv) != 2:
    sys.exit(__doc__)
crc = 0
with open(sys.argv[1], 'rb') as f:
    while trozo := f.read(1 << 22):
        crc = zlib.crc32(trozo, crc)
base = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'crclist_sys.txt')
with open(base, newline='') as f:
    lineas = [f'boot_ab 0x{crc:08x}' if l.startswith('boot_ab ') else l for l in f.read().split('\n')]
with open('crclist_boot.txt', 'w', newline='') as f:
    f.write('\n'.join(lineas))
print(f'crclist_boot.txt listo (boot_ab 0x{crc:08x})')
