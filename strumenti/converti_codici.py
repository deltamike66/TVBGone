#!/usr/bin/env python3
# converti_codici.py
# Converte WORLDcodes.cpp (TV-B-Gone V2, formato con indici non compressi)
# in due file di testo da mettere negli assets dell'app Android:
#   codici_eu.txt, codici_na.txt
#
# Formato di ogni riga (campi separati da spazio):
#   nome frequenza_hz pausa_us d1 d2 d3 ... dN
# d1..dN sono durate in microsecondi, alternate ON/OFF, la prima è ON,
# l'ultima è ON (N dispari). L'OFF finale del codice è tolto dal pattern
# e messo in "pausa_us": l'app lo aspetta con uno sleep dopo transmit().
#
# Uso: python3 converti_codici.py WORLDcodes.cpp cartella_assets
#
# Licenza dei dati: CC BY-SA 4.0, Mitch Altman, Limor Fried e altri.
#
# Converts WORLDcodes.cpp (TV-B-Gone V2, format with uncompressed indexes)
# into two text files to put in the Android app's assets:
#   codici_eu.txt, codici_na.txt
#
# Format of each line (space-separated fields):
#   name frequency_hz pause_us d1 d2 d3 ... dN
# d1..dN are durations in microseconds, alternating ON/OFF, the first is ON,
# the last is ON (N odd). The code's final OFF is removed from the pattern
# and stored in "pausa_us": the app waits for it with a sleep after transmit().
#
# Usage: python3 converti_codici.py WORLDcodes.cpp assets_folder
#
# Data license: CC BY-SA 4.0, Mitch Altman, Limor Fried and others.

import re
import sys
import os

LIMITE_PATTERN_US = 2000000  # ConsumerIrManager trasmette solo pattern < 2 s / only sends patterns < 2 s


def togli_commenti(testo):
    # prima i commenti a blocco (includono i codici disattivati), poi quelli a riga
    # block comments first (they include disabled codes), then line comments
    testo = re.sub(r"/\*.*?\*/", "", testo, flags=re.S)
    testo = re.sub(r"//[^\n]*", "", testo)
    return testo


def lista_interi(corpo):
    return [int(x) for x in corpo.replace("\n", " ").split(",") if x.strip()]


def main():
    if len(sys.argv) != 3:
        print("uso: converti_codici.py WORLDcodes.cpp cartella_assets")
        sys.exit(1)

    with open(sys.argv[1], encoding="utf-8", errors="replace") as f:
        testo = togli_commenti(f.read())

    coppie = {}
    for m in re.finditer(r"uint32_t\s+(\w+)Pairs\s*\[\s*\]\s*=\s*\{([^}]*)\}", testo):
        coppie[m.group(1)] = lista_interi(m.group(2))

    sequenze = {}
    for m in re.finditer(r"uint8_t\s+(\w+)Sequence\s*\[\s*\]\s*=\s*\{([^}]*)\}", testo):
        sequenze[m.group(1)] = lista_interi(m.group(2))

    codici = {}
    for m in re.finditer(r"struct\s+IrCode\s+(\w+)Code\s*=\s*\{([^}]*)\}", testo):
        campi = [c.strip() for c in m.group(2).split(",") if c.strip()]
        codici[m.group(1)] = {
            "freq": int(campi[0]),
            "ncoppie": int(campi[1]),
            "coppie": campi[2].replace("Pairs", ""),
            "seq": campi[3].replace("Sequence", ""),
        }

    liste = {}
    for m in re.finditer(r"struct\s+IrCode\s*\*\s*(\w+)powerCodes\s*\[\s*\]\s*=\s*\{([^}]*)\}", testo):
        nomi = re.findall(r"&\s*(\w+)Code", m.group(2))
        liste[m.group(1)] = nomi

    errori = 0
    righe = {}
    stat = {}
    for nome, c in codici.items():
        p = coppie[c["coppie"]]
        s = sequenze[c["seq"]]
        if len(p) % 2:
            print("ERRORE %s: tabella coppie con numero dispari di valori" % nome)
            errori += 1
            continue
        if len(s) != c["ncoppie"]:
            print("AVVISO %s: dichiarate %d coppie, sequenza lunga %d (uso la sequenza)"
                  % (nome, c["ncoppie"], len(s)))
        if max(s) >= len(p) // 2:
            print("ERRORE %s: indice %d fuori tabella" % (nome, max(s)))
            errori += 1
            continue

        durate = []
        for i in s:
            durate.append(p[2 * i])
            durate.append(p[2 * i + 1])
        pausa = durate.pop()  # OFF finale -> pausa dopo la trasmissione / final OFF -> pause after sending

        if 0 in durate:
            print("AVVISO %s: durata zero dentro il pattern" % nome)

        totale = sum(durate)
        if totale >= LIMITE_PATTERN_US:
            print("ERRORE %s: pattern di %d us, oltre il limite di 2 s" % (nome, totale))
            errori += 1
            continue

        righe[nome] = "%s %d %d %s" % (nome.replace("code_", ""), c["freq"], pausa,
                                       " ".join(str(d) for d in durate))
        stat[nome] = (c["freq"], totale, pausa)

    os.makedirs(sys.argv[2], exist_ok=True)
    for zona in ("EU", "NA"):
        nomi = liste.get(zona, [])
        mancanti = [n for n in nomi if n not in righe]
        if mancanti:
            print("ERRORE lista %s: codici non trovati %s" % (zona, mancanti))
            errori += 1
        percorso = os.path.join(sys.argv[2], "codici_%s.txt" % zona.lower())
        with open(percorso, "w") as f:
            f.write("# TV-B-Gone WORLDcodes %s - CC BY-SA 4.0 Mitch Altman, Limor Fried e altri\n" % zona)
            f.write("# nome frequenza_hz pausa_us durate_us(ON,OFF,...,ON)\n")
            for n in nomi:
                if n in righe:
                    f.write(righe[n] + "\n")

        presenti = [n for n in nomi if n in stat]
        senza_portante = [n for n in presenti if stat[n][0] == 0]
        freq = sorted(set(stat[n][0] for n in presenti if stat[n][0] > 0))
        durata_tot = sum(stat[n][1] + stat[n][2] for n in presenti)
        lungo = max(presenti, key=lambda n: stat[n][1])
        print("Zona %s: %d codici, durata segnali+pause %.1f s, piu' lungo %s (%d ms)"
              % (zona, len(presenti), durata_tot / 1e6, lungo, stat[lungo][1] // 1000))
        print("   portanti da %d a %d Hz; senza portante (freq 0): %d -> %s"
              % (freq[0], freq[-1], len(senza_portante),
                 " ".join(x.replace("code_", "") for x in senza_portante)))

    sys.exit(1 if errori else 0)


if __name__ == "__main__":
    main()
