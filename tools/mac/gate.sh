#!/bin/bash
# The emulator gate: installs the PICO CLI, starts a PICO emulator, builds Light Line and opens it.
# Run it with:  curl -fsSL https://raw.githubusercontent.com/Bradley12334/light-line/main/tools/mac/gate.sh | bash
# To try a branch before it is merged, put its name at the end:  ... | bash -s some-branch
# To change the emulator's graphics quality (low, medium or high), add it after the branch:  ... | bash -s main low
# Needs Android Studio installed and opened once (it brings the Android SDK). It looks for it in
# /Applications, ~/Applications and through Spotlight.
# Safe to run again: it reuses the emulator, the tools and the app if they are already there.
# Everything goes into your home folder and no password is needed. It adds one PATH line to
# ~/.zprofile so pico-cli works in new Terminal windows. A full log is saved to ~/light-line-gate.log

# Everything sits inside main so bash reads the whole script before running any of it.
main() {
set -o pipefail
exec </dev/null
LOG="$HOME/light-line-gate.log"
exec > >(tee "$LOG") 2>&1

BRANCH="${1:-main}"
QUALITY="${2:-}"   # optional: low, medium or high (PICO's emulator graphics quality)
TOOLS="$HOME/.pico-tools"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
WORK="$HOME/light-line-gate"
EMU_LINE="6.3"   # matches Spatial SDK 6.3.4 in the app
PKG="io.github.bradley12334.lightline"

step() { printf '\n\033[1m== %s\033[0m\n' "$1"; }
# Waits up to 10 minutes for the emulator to finish booting
wait_boot() {
  local _
  for _ in $(seq 1 120); do
    [ "$(pico-cli shell getprop sys.boot_completed 2>/dev/null | tr -d '[:space:]')" = "1" ] && return 0
    sleep 5
  done
  return 1
}
# The PICO CLI 1.0.0's first emulator download can land in ~/.pico just before it moves its home
# folder (PICO_HOME), so it then downloads a second copy. This removes the first copy, but only once
# the copy in PICO_HOME is there and nothing uses the old one.
tidy_old_emulator() {
  local home old
  home="${PICO_HOME:-$(node -e 'try{console.log(JSON.parse(require("fs").readFileSync(process.argv[1],"utf8")).picoHome||"")}catch(e){}' "$HOME/.pico/config.json")}"
  old="$HOME/.pico/$EMU_LINE"
  [ -n "$home" ] && [ "$home" != "$HOME/.pico" ] && [ -d "$home/$EMU_LINE/emulator" ] && [ -d "$old/emulator" ] || return 0
  grep -qsF "$old/" "$HOME"/.pico/avd/*.ini "$HOME"/.pico/avd/*/config.ini && return 0
  pgrep -f "$old/" >/dev/null 2>&1 && return 0
  echo "Removing an unused first copy of the emulator at $old ($(du -sh "$old" 2>/dev/null | cut -f1)). The one in use is in $home/$EMU_LINE."
  rm -rf "$old"
}
# How busy the Mac is: free memory, swap, and the apps using the most processor time
mac_health() {
  echo "Mac memory free: $(memory_pressure 2>/dev/null | awk -F': ' '/free percentage/ {print $2}')"
  echo "Swap: $(sysctl -n vm.swapusage 2>/dev/null)"
  echo "Busiest apps right now:"
  top -l 2 -s 2 -n 6 -o cpu -stats command,cpu,mem 2>/dev/null | tail -n 7
}
fail() { printf '\n\033[31mSTOPPED: %s\033[0m\nSend Claude the file %s\n' "$1" "$LOG"; exit 1; }
# Java major version of a JDK folder, e.g. 21
java_major() { "$1/bin/java" -version 2>&1 | awk -F'"' '/version/ {split($2,v,"."); print (v[1]=="1") ? v[2] : v[1]; exit}'; }
# The project's Gradle (8.10.2) runs on Java 17 to 23. Newer Android Studio ships a newer Java.
gradle_ok() { [ -x "$1/bin/java" ] || return 1; local m; m=$(java_major "$1"); [ -n "$m" ] && [ "$m" -ge 17 ] 2>/dev/null && [ "$m" -le 23 ]; }
# Finds Android Studio in Applications, your own Applications folder, or anywhere Spotlight knows
find_studio() {
  local p
  for p in "/Applications/Android Studio.app" "$HOME/Applications/Android Studio.app" /Applications/Android\ Studio*.app "$HOME"/Applications/Android\ Studio*.app; do
    [ -d "$p/Contents" ] && { echo "$p"; return 0; }
  done
  mdfind "kMDItemCFBundleIdentifier == 'com.google.android.studio*'" 2>/dev/null | grep -v '^/Volumes/' | grep '\.app$' | head -1
}
# Reads one field (like data.adbOnline) from pico-cli's JSON output
jget() { node -e '
let s=require("fs").readFileSync(0,"utf8"),o=null;
try{o=JSON.parse(s)}catch(e){const L=s.split("\n");for(let i=L.length-1;i>=0&&!o;i--)if(L[i].startsWith("{"))try{o=JSON.parse(L.slice(i).join("\n"))}catch(e){}}
let v=o;for(const k of process.argv[1].split("."))v=v==null?undefined:v[k];
console.log(v===undefined||v===null?"":typeof v==="object"?JSON.stringify(v):v)' "$1"; }

echo "Light Line emulator gate, $(date), branch $BRANCH${QUALITY:+, graphics $QUALITY}"
case "$QUALITY" in ""|low|medium|high) ;; *) fail "Graphics quality must be low, medium or high, not $QUALITY." ;; esac

step "1 of 6  Checking Android Studio and Java"
STUDIO=$(find_studio)
if [ -n "$STUDIO" ]; then
  echo "Android Studio: $STUDIO"
else
  echo "Android Studio was not found. Places checked: /Applications, ~/Applications and Spotlight."
  ls -d /Applications/*ndroid* "$HOME"/Applications/*ndroid* /Volumes/*ndroid* 2>/dev/null
  dmg=$(mdfind "kMDItemCFBundleIdentifier == 'com.google.android.studio*'" 2>/dev/null | grep '^/Volumes/' | head -1)
  [ -n "$dmg" ] && fail "Android Studio is still on its installer disk ($dmg). Drag it into Applications, open it once and finish its Setup Wizard, then run this again."
fi
if [ ! -d "$SDK" ]; then
  [ -n "$STUDIO" ] && fail "No Android SDK at $SDK yet. Open Android Studio once and finish its Setup Wizard (choose Standard), then run this again."
  fail "Android Studio isn't installed yet (no app and no Android SDK). Do guide step 2, open it once and finish its Setup Wizard, then run this again."
fi
echo "Android SDK: $SDK"
export ANDROID_HOME="$SDK"
JBR=""
if [ -n "$STUDIO" ]; then
  JBR="$STUDIO/Contents/jbr/Contents/Home"
  echo "Android Studio's Java: $(java_major "$JBR")"
fi
GRADLE_JAVA=""
for h in "$JBR" "$(/usr/libexec/java_home -v 21 2>/dev/null)" "$(/usr/libexec/java_home -v 17 2>/dev/null)" "$TOOLS/jdk21/Contents/Home"; do
  [ -n "$h" ] && gradle_ok "$h" && { GRADLE_JAVA="$h"; break; }
done
if [ -n "$GRADLE_JAVA" ]; then
  echo "Java for the build: $GRADLE_JAVA (Java $(java_major "$GRADLE_JAVA"))"
  export JAVA_HOME="$GRADLE_JAVA"
else
  echo "No Java 17 to 23 found yet (Android Studio's own may be too new), so step 5 will use a Java 21."
fi

step "2 of 6  Checking Node (the PICO CLI needs Node 20 or later)"
mkdir -p "$TOOLS"
export PATH="$TOOLS/node/bin:$TOOLS/bin:$PATH"
node_major=$(node -p 'process.versions.node.split(".")[0]' 2>/dev/null)
if [ -z "$node_major" ] || [ "$node_major" -lt 20 ]; then
  echo "Installing Node 24 into $TOOLS/node"
  arch=$(uname -m); [ "$arch" = "x86_64" ] && arch=x64
  sums=$(curl -fsSL https://nodejs.org/dist/latest-v24.x/SHASUMS256.txt) || fail "Could not get the Node checksums."
  file=$(echo "$sums" | awk '{print $2}' | grep "darwin-$arch.tar.gz$")
  want=$(echo "$sums" | awk -v f="$file" '$2 == f {print $1}')
  [ -n "$file" ] && [ -n "$want" ] || fail "Could not find the Node download."
  curl -fSL "https://nodejs.org/dist/latest-v24.x/$file" -o "$TOOLS/node.tgz" || fail "Node download failed."
  got=$(shasum -a 256 "$TOOLS/node.tgz" | awk '{print $1}')
  [ "$got" = "$want" ] || { rm -f "$TOOLS/node.tgz"; fail "The Node download did not match its checksum."; }
  echo "Node download checksum OK."
  rm -rf "$TOOLS/node" && mkdir -p "$TOOLS/node" && tar xzf "$TOOLS/node.tgz" -C "$TOOLS/node" --strip-components 1 && rm "$TOOLS/node.tgz"
fi
echo "Node $(node --version)" || fail "Node did not install."

step "3 of 6  Checking the PICO CLI"
if [ -x "$TOOLS/bin/pico-cli" ] || ! command -v pico-cli >/dev/null; then
  npm install -g --prefix "$TOOLS" @picoxr/pico-cli || fail "PICO CLI install failed."
else
  echo "Using the PICO CLI already installed at $(command -v pico-cli)"
fi
pico-cli --version || fail "PICO CLI did not start."
grep -q pico-tools "$HOME/.zprofile" 2>/dev/null || echo 'export PATH="$HOME/.pico-tools/node/bin:$HOME/.pico-tools/bin:$PATH"' >> "$HOME/.zprofile"

step "4 of 6  Starting the PICO emulator ($EMU_LINE). The first download can take 10 minutes or more."
pico-cli emulator doctor
avds=$(pico-cli emulator list --managed-only --format json 2>/dev/null | jget data.avds.length)
if [ "${avds:-0}" -gt 0 ] 2>/dev/null; then
  echo "A PICO emulator already exists, so it is reused."
else
  if ! pico-cli emulator create --version "$EMU_LINE" -y; then
    # Seen on the first run on a Mac: the PICO CLI sets its home folder partway through and then
    # can't find the emulator it has just saved. A second try uses the new home folder throughout.
    echo "Trying once more. On its first run the PICO CLI can save the emulator before it picks its home folder."
    pico-cli emulator create --version "$EMU_LINE" -y || fail "Could not create the emulator."
  fi
fi
if [ "$(pico-cli emulator status --format json 2>/dev/null | jget data.adbOnline)" = "true" ]; then
  echo "The emulator is already running."
else
  pico-cli emulator start --version "$EMU_LINE" --format json -y || fail "The emulator did not start."
fi
booted=""
wait_boot && booted=1
pico-cli emulator status --format json
[ -n "$booted" ] || fail "The emulator did not finish starting within 10 minutes."
tidy_old_emulator
if [ -n "$QUALITY" ]; then
  echo "Setting the emulator's graphics quality to $QUALITY. It restarts the emulator if it needs to."
  pico-cli emulator config set quality "$QUALITY" --timeout 600 -y || fail "Could not set the graphics quality to $QUALITY."
  wait_boot || fail "The emulator did not finish restarting within 10 minutes."
fi
echo "Graphics quality:"
pico-cli emulator config get quality

step "5 of 6  Building Light Line ($BRANCH)"
if [ -z "$GRADLE_JAVA" ]; then
  # The PICO CLI keeps its own Java 21 here once it has set itself up
  j=$(find "$HOME/.pico/primer-cli/jdk" -type f -path '*/bin/java' 2>/dev/null | head -1)
  [ -n "$j" ] && gradle_ok "$(dirname "$(dirname "$j")")" && GRADLE_JAVA="$(dirname "$(dirname "$j")")"
fi
if [ -z "$GRADLE_JAVA" ]; then
  # Same source the PICO CLI uses: Eclipse Temurin 21 from Adoptium, checked against its checksum
  echo "Downloading Java 21 into $TOOLS/jdk21"
  jarch=x64; [ "$(uname -m)" = "arm64" ] && jarch=aarch64
  meta=$(curl -fsSL "https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=$jarch&image_type=jdk&os=mac&vendor=eclipse") || fail "Could not look up Java 21."
  url=$(printf '%s' "$meta" | node -e 'const a=JSON.parse(require("fs").readFileSync(0,"utf8"));console.log(a[0].binary.package.link)')
  want=$(printf '%s' "$meta" | node -e 'const a=JSON.parse(require("fs").readFileSync(0,"utf8"));console.log(a[0].binary.package.checksum.toLowerCase())')
  [ -n "$url" ] && [ -n "$want" ] || fail "Could not find the Java 21 download."
  curl -fSL "$url" -o "$TOOLS/jdk.tgz" || fail "Java 21 download failed."
  got=$(shasum -a 256 "$TOOLS/jdk.tgz" | awk '{print $1}')
  [ "$got" = "$want" ] || { rm -f "$TOOLS/jdk.tgz"; fail "The Java 21 download did not match its checksum."; }
  echo "Java download checksum OK."
  rm -rf "$TOOLS/jdk21" && mkdir -p "$TOOLS/jdk21" && tar xzf "$TOOLS/jdk.tgz" -C "$TOOLS/jdk21" --strip-components 1 && rm "$TOOLS/jdk.tgz"
  GRADLE_JAVA="$TOOLS/jdk21/Contents/Home"
  gradle_ok "$GRADLE_JAVA" || fail "Java 21 did not install."
fi
echo "Java for the build: $GRADLE_JAVA (Java $(java_major "$GRADLE_JAVA"))"
rm -rf "$WORK" && mkdir -p "$WORK"
curl -fsSL "https://github.com/Bradley12334/light-line/archive/refs/heads/$BRANCH.zip" -o "$WORK/src.zip" || fail "Could not download the app code for $BRANCH."
unzip -q "$WORK/src.zip" -d "$WORK" || fail "Could not unpack the app code."
cd "$WORK"/light-line-*/ || fail "Could not find the unpacked app code."
echo "sdk.dir=$SDK" > local.properties
chmod +x gradlew
JAVA_HOME="$GRADLE_JAVA" ./gradlew :app:assembleDebug --no-daemon || fail "The app did not build."

step "6 of 6  Installing and opening Light Line in the emulator"
pico-cli app install app/build/outputs/apk/debug/app-debug.apk --replace || fail "Could not install the app."
pico-cli app launch "$PKG" --activity .LaunchActivity || fail "Could not open the app."
sleep 10
echo "Warnings and errors from the app:"
pico-cli app logcat --package "$PKG" --lines 100 --level W
echo "Crash log, if anything crashed:"
pico-cli app logcat --buffer crash --lines 60

echo
mac_health
printf '\n\033[32mDone. Look at the emulator window: you should see the Light Line checks panel.\033[0m\n'
echo "Tell Claude what you see, and send the file $LOG"
}
main "$@"
