#!/bin/sh
# Downloads the Arabic model this app carries into app/src/main/assets/model/.
# Files come from the official Moonshine Voice model host. Each is checked by size and SHA-256.
set -e

BASE="https://download.moonshine.ai/model/tiny-streaming-ar/quantized_26_08_24"
DIR="$(cd "$(dirname "$0")/.." && pwd)/app/src/main/assets/model"
mkdir -p "$DIR"

fetch() { # name size sha256
  name="$1"; size="$2"; sha="$3"
  target="$DIR/$name"
  if [ -f "$target" ] && [ "$(stat -c%s "$target" 2>/dev/null || stat -f%z "$target")" = "$size" ]; then
    echo "have  $name"
    return 0
  fi
  echo "get   $name"
  curl -fL --retry 3 -o "$target.part" "$BASE/$name"
  got="$(stat -c%s "$target.part" 2>/dev/null || stat -f%z "$target.part")"
  if [ "$got" != "$size" ]; then
    echo "ERROR: $name is $got bytes, expected $size" >&2
    rm -f "$target.part"
    exit 1
  fi
  if command -v sha256sum >/dev/null 2>&1; then
    echo "$sha  $target.part" | sha256sum -c - >/dev/null || {
      echo "ERROR: $name failed its SHA-256 check" >&2; rm -f "$target.part"; exit 1; }
  fi
  mv "$target.part" "$target"
}

fetch streaming_config.json       509 d31afd7c2dd5ee9ae3fa232312c5b42cb3e4fe1c6e9c53d885f2bea63023790a
fetch frontend.model.ort        23176 04c552e66efe3f7206d0a69779864f93bf3cfaf2fa595c9ce5101c8e3854a414
fetch frontend.weights.ort    2093280 6cc4d70efffe757452996574d11065e7dac6a7ff0a9be3e2fec1d0266b062b0e
fetch tokenizer.bin            135726 3acea39a89cdf44fa11f10bfdd7d05d9015d901999f8c8fa18988f19dcc6b267
fetch encoder.ort             7772792 6785ca9932d59265375249a8f3bc62f8333fb4dee6ab7db8dfd6f1daef66f59e
fetch adapter.ort             1318472 9c1278a338b4ff268fc5741be01446d56ca9cba9ff5f4a75c5e1b2c2e2739361
fetch cross_kv.ort            1288120 e317af289233894f49da429d4561150c2f61ca86c1b9ca91c6edd3fb4fdeecb5
fetch decoder_kv.ort         19717336 5c9a2bf2d9fc543fd4596b3ab4ab8d09f791aac5682eb1379fd8d59e34237db0

total="$(du -sk "$DIR" | cut -f1)"
echo "done: $DIR ($((total / 1024)) MB)"
