"""Baut aus dem Secret (eine Primzahl, Base64) und dem öffentlichen Zertifikat den
privaten Schlüssel als OpenSSL-Vorlage. Aufruf: schluessel.py <Modulus hex> <Zieldatei>"""
import base64
import os
import sys

n = int(sys.argv[1], 16)
p = int.from_bytes(base64.b64decode(os.environ["GEHEIM"], validate=True), "big")
if p < 3 or n % p:
    sys.exit(1)
q, e = n // p, 65537
d = pow(e, -1, (p - 1) * (q - 1))
werte = dict(version=0, n=n, e=e, d=d, p=p, q=q, dp=d % (p - 1), dq=d % (q - 1), qi=pow(q, -1, p))
with open(sys.argv[2], "w") as f:
    f.write("asn1=SEQUENCE:key\n[key]\n")
    for name, wert in werte.items():
        f.write("%s=INTEGER:0x%x\n" % (name, wert))
