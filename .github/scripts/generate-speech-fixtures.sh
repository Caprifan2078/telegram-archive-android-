#!/usr/bin/env bash
set -euo pipefail
if ! command -v espeak-ng >/dev/null || ! command -v ffmpeg >/dev/null; then
  sudo apt-get update -qq
  sudo apt-get install -y --no-install-recommends espeak-ng ffmpeg
fi
dir=app/src/androidTest/assets/qa-speech
mkdir -p "$dir"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
espeak-ng -v ru -s 135 -w "$tmp/voice.wav" 'Привет. Это проверка голосового сообщения. Один, два, три.'
ffmpeg -v error -y -i "$tmp/voice.wav" -ar 48000 -c:a libopus "$dir/voice.ogg"
# Lossless mono reference from exactly the same utterance; isolate resampling and codec effects.
ffmpeg -v error -y -i "$tmp/voice.wav" -ac 1 -ar 16000 -c:a pcm_s16le "$dir/voice16.wav"
ffmpeg -v error -y -i "$dir/voice16.wav" -ar 48000 -c:a libopus "$dir/voice16.ogg"
# A distinct utterance avoids fitting all quality decisions to one sentence.
espeak-ng -v ru -s 150 -w "$tmp/other.wav" 'Завтра утром встречаемся возле станции метро. Возьми документы и позвони мне.'
ffmpeg -v error -y -i "$tmp/other.wav" -ac 1 -ar 16000 -c:a pcm_s16le "$dir/other16.wav"
ffmpeg -v error -y -i "$tmp/voice.wav" -ar 44100 -c:a libmp3lame "$dir/song.mp3"
ffmpeg -v error -y -f lavfi -i color=c=black:s=128x128:r=12 -i "$tmp/voice.wav" -c:v libx264 -pix_fmt yuv420p -c:a aac -shortest "$dir/round.mp4"
ffmpeg -v error -y -f lavfi -i color=c=black:s=128x128:r=12 -t 1 -c:v libx264 -pix_fmt yuv420p -an "$dir/no-audio.mp4"
espeak-ng -v en-us -s 135 -w "$tmp/english.wav" 'Hello. This is a voice message test. One, two, three.'
ffmpeg -v error -y -i "$tmp/english.wav" -ar 48000 -c:a libopus "$dir/english.ogg"
