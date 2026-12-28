#!/usr/bin/env bash
set -euo pipefail
OUT="$1"
mkdir -p "$OUT"
say() {
  printf '%b\n' "$2" > "$OUT/part$1.txt"
  open_jtalk -x /var/lib/mecab/dic/open-jtalk/naist-jdic \
    -m /usr/share/hts-voice/nitech-jp-atr503-m001/nitech_jp_atr503_m001.htsvoice \
    -ow "$OUT/raw$1.wav" "$OUT/part$1.txt"
  sox "$OUT/raw$1.wav" -r 16000 -c 1 -b 16 "$OUT/part$1.wav" gain -n -3 pad 0 "$3"
}
say 1 '\u4eca\u65e5\u306f\u4f1a\u8b70\u306e\u8b70\u4e8b\u9332\u3092\u4f5c\u6210\u3057\u307e\u3059\u3002' 1.2
say 2 '\u660e\u65e5\u306e\u4e88\u5b9a\u3082\u78ba\u8a8d\u3057\u3066\u304f\u3060\u3055\u3044\u3002' 0.7
say 3 '\u6765\u9031\u306e\u6708\u66dc\u65e5\u306b\u8cc7\u6599\u3092\u9001\u308a\u307e\u3059\u3002' 2.0
say 4 '\u6700\u5f8c\u306b\u8cea\u554f\u304c\u3042\u308c\u3070\u6559\u3048\u3066\u304f\u3060\u3055\u3044\u3002' 1.5
cat "$OUT"/part[1-4].txt | tr -d '\n' | base64 -w0 > "$OUT/sentence.b64"
cat "$OUT"/part[12].txt | tr -d '\n' | base64 -w0 > "$OUT/stop.b64"
rm "$OUT"/part[1-4].txt
sox -n -r 16000 -c 1 -b 16 "$OUT/lead.wav" trim 0 0.5
sox "$OUT/lead.wav" "$OUT"/part[1-4].wav "$OUT/speech.wav"
sox "$OUT/speech.wav" -t raw -e signed -b 16 "$OUT/speech.pcm"
sox "$OUT/raw2.wav" -r 16000 -c 1 -b 16 "$OUT/last.wav" gain -n -3 reverse silence 1 0.01 0.1% reverse
sox "$OUT/lead.wav" "$OUT/part1.wav" "$OUT/last.wav" -t raw -e signed -b 16 "$OUT/stop.pcm"
soxi "$OUT/speech.wav"
