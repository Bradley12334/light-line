#!/bin/bash
# Reads the three council guides with Claude Haiku and saves the checked rules as rule packs.
# Run it with:  curl -fsSL https://raw.githubusercontent.com/Bradley12334/light-line/main/tools/mac/read-guides.sh | bash
# To use a branch before it is merged, put its name at the end:  ... | bash -s some-branch
# It asks for your Anthropic API key. The key isn't shown or saved, and only goes to Anthropic.
# It can't spend more than 10 cents a run. Answers are kept in ~/light-line-guides, so running it again on the
# same guides with the same prompt is free.
# Needs a Java between 17 and 23, which gate.sh has already set up.

main() {
set -o pipefail
BRANCH="${1:-main}"
HOME_DIR="$HOME/light-line-guides"
PDFS="$HOME_DIR/pdfs"
PACKS="$HOME_DIR/rulepacks"
WORK="$HOME_DIR/code"
RESULT="$HOME/Downloads/light-line-rulepacks.zip"

step() { printf '\n\033[1m== %s\033[0m\n' "$1"; }
fail() { printf '\n\033[31mSTOPPED: %s\033[0m\nCopy what you see here and send it to Claude.\n' "$1"; exit 1; }
java_major() { "$1/bin/java" -version 2>&1 | awk -F'"' '/version/ {split($2,v,"."); print v[1]; exit}'; }
java_ok() { [ -x "$1/bin/java" ] || return 1; local m; m=$(java_major "$1"); [ -n "$m" ] && [ "$m" -ge 17 ] 2>/dev/null && [ "$m" -le 23 ]; }

# Throws away anything pasted while the script was working, then shows typing again
quiet_end() {
  stty -icanon min 0 time 0 </dev/tty 2>/dev/null
  while IFS= read -r -t 1 -n 1000 _ </dev/tty; do :; done
  [ -n "$TTY_SETTINGS" ] && stty "$TTY_SETTINGS" </dev/tty 2>/dev/null
}

step "1 of 4  Finding Java"
JAVA=""
pico_java=$(find "$HOME/.pico/primer-cli/jdk" -type f -path '*/bin/java' 2>/dev/null | head -1)
for h in "$JAVA_HOME" "${pico_java%/bin/java}" "$HOME/.pico-tools/jdk21/Contents/Home" \
  "$(/usr/libexec/java_home -v 21 2>/dev/null)" "$(/usr/libexec/java_home -v 17 2>/dev/null)" \
  "/Applications/Android Studio.app/Contents/jbr/Contents/Home"; do
  [ -n "$h" ] && java_ok "$h" && { JAVA="$h"; break; }
done
[ -n "$JAVA" ] || fail "No Java between 17 and 23 was found."
export JAVA_HOME="$JAVA"
echo "Java $(java_major "$JAVA")"

step "2 of 4  Getting the reader and the guides"
mkdir -p "$PDFS" "$PACKS" || fail "Could not make $HOME_DIR."
rm -rf "$WORK" && mkdir -p "$WORK"
curl -fsSL "https://github.com/Bradley12334/light-line/archive/refs/heads/$BRANCH.zip" -o "$WORK/src.zip" || fail "Could not download the code for $BRANCH."
unzip -q "$WORK/src.zip" -d "$WORK" || fail "Could not unpack the code."
cd "$WORK"/light-line-*/ || fail "Could not find the unpacked code."
is_pdf() { [ "$(head -c 5 "$1" 2>/dev/null)" = "%PDF-" ]; }
# guides.json lists each guide's id before its url
while read -r id url; do
  is_pdf "$PDFS/$id.pdf" && { echo "$id: already downloaded"; continue; }
  curl -fsSL "$url" -o "$PDFS/$id.pdf"
  is_pdf "$PDFS/$id.pdf" || { rm -f "$PDFS/$id.pdf"; fail "Could not download the $id guide. Open $url in your browser and save it as $PDFS/$id.pdf, then run this again."; }
  echo "$id: downloaded"
done < <(awk -F'"' '/"id"/ {id=$4} /"url"/ {print id, $4}' reader/src/main/resources/guides.json)

step "3 of 4  Building the reader. The first time can take a few minutes."
chmod +x gradlew
./gradlew -q :reader:installDist -PwithoutApp=true --no-daemon </dev/null || fail "The reader did not build."

step "4 of 4  Reading the guides"
if [ -z "$ANTHROPIC_API_KEY" ]; then
  # Typing stays hidden until the guides are read, so a second paste can't show the key or run as a command
  TTY_SETTINGS=$(stty -g </dev/tty 2>/dev/null)
  trap quiet_end EXIT
  stty -echo </dev/tty 2>/dev/null
  echo "Paste your Anthropic API key once, then press Return. Nothing will show as you paste. That is normal."
  read -r ANTHROPIC_API_KEY </dev/tty || fail "No key was entered."
fi
ANTHROPIC_API_KEY=$(printf '%s' "$ANTHROPIC_API_KEY" | tr -d '[:space:]')
case "$ANTHROPIC_API_KEY" in
  sk-ant-*) echo "Got the key (${#ANTHROPIC_API_KEY} characters). Reading takes a minute or two. Don't paste it again." ;;
  *) unset ANTHROPIC_API_KEY; fail "That isn't an Anthropic API key. They start with sk-ant-. Run this again and paste the key once." ;;
esac
export ANTHROPIC_API_KEY
reader/build/install/reader/bin/reader "$PDFS" "$PACKS" 2>&1 </dev/null | grep --line-buffered -v SLF4J | tee "$PACKS/run.txt"
status=${PIPESTATUS[0]}
unset ANTHROPIC_API_KEY
mkdir -p "$HOME/Downloads"
rm -f "$RESULT"
(cd "$HOME_DIR" && zip -qr "$RESULT" rulepacks) || fail "Could not save the results."
[ "$status" -eq 0 ] || fail "Not every guide was read. The lines above say why. What did work is in $RESULT."
printf '\n\033[32mDone. Drag this file into the chat with Claude: %s\033[0m\n' "$RESULT"
command -v open >/dev/null && open -R "$RESULT"
}
main "$@"
