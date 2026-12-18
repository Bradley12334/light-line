#!/bin/bash
# The emulator gate: installs the PICO CLI, starts a PICO emulator, builds Light Line and runs it.
# Run it with:  curl -fsSL https://raw.githubusercontent.com/Bradley12334/light-line/main/tools/mac/gate.sh | bash
# Needs Android Studio installed and opened once first (it brings Java and the Android SDK).
# Everything goes into your home folder. No password is needed. A full log is saved to ~/light-line-gate.log

set -o pipefail
LOG="$HOME/light-line-gate.log"
exec > >(tee "$LOG") 2>&1

TOOLS="$HOME/.pico-tools"
STUDIO="/Applications/Android Studio.app"
SDK="$HOME/Library/Android/sdk"
WORK="$HOME/light-line-gate"
EMU_LINE="6.3"   # matches Spatial SDK 6.3.4 in the app
PKG="io.github.bradley12334.lightline"

step() { printf '\n\033[1m== %s\033[0m\n' "$1"; }
fail() { printf '\n\033[31mSTOPPED: %s\033[0m\nSend Claude the file %s\n' "$1" "$LOG"; exit 1; }

step "1 of 6  Checking Android Studio"
[ -d "$STUDIO" ] || fail "Android Studio is not in Applications. Install it first (guide step 2)."
export JAVA_HOME="$STUDIO/Contents/jbr/Contents/Home"
[ -x "$JAVA_HOME/bin/java" ] || fail "Could not find the Java that comes with Android Studio."
[ -d "$SDK" ] || fail "No Android SDK yet. Open Android Studio once and finish its Setup Wizard."
export ANDROID_HOME="$SDK"
"$JAVA_HOME/bin/java" -version 2>&1 | head -1

step "2 of 6  Installing Node (needed by the PICO CLI)"
mkdir -p "$TOOLS"
export PATH="$TOOLS/node/bin:$TOOLS/bin:$PATH"
if ! command -v node >/dev/null; then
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
node --version || fail "Node did not install."

step "3 of 6  Installing the PICO CLI"
npm install -g --prefix "$TOOLS" @picoxr/pico-cli || fail "PICO CLI install failed."
pico-cli --version || fail "PICO CLI did not start."
grep -q pico-tools "$HOME/.zprofile" 2>/dev/null || echo 'export PATH="$HOME/.pico-tools/node/bin:$HOME/.pico-tools/bin:$PATH"' >> "$HOME/.zprofile"

step "4 of 6  Starting the PICO emulator ($EMU_LINE). The first download can take 10 minutes or more."
pico-cli emulator doctor
pico-cli emulator create --version "$EMU_LINE" -y || fail "Could not create the emulator."
pico-cli emulator start --version "$EMU_LINE" --format json -y || fail "The emulator did not start."
for i in $(seq 1 60); do
  [ "$(pico-cli shell getprop sys.boot_completed 2>/dev/null | tr -d '[:space:]')" = "1" ] && break
  sleep 5
done
pico-cli emulator status --format json

step "5 of 6  Building Light Line"
rm -rf "$WORK" && mkdir -p "$WORK"
curl -fsSL https://github.com/Bradley12334/light-line/archive/refs/heads/main.zip -o "$WORK/src.zip" || fail "Could not download the app code."
unzip -q "$WORK/src.zip" -d "$WORK" && cd "$WORK"/light-line-main || fail "Could not unpack the app code."
echo "sdk.dir=$SDK" > local.properties
chmod +x gradlew
./gradlew :app:assembleDebug --no-daemon || fail "The app did not build."

step "6 of 6  Installing and opening Light Line in the emulator"
pico-cli app install app/build/outputs/apk/debug/app-debug.apk || fail "Could not install the app."
pico-cli app launch "$PKG" --activity .LaunchActivity || fail "Could not open the app."
sleep 10
pico-cli app logcat --package "$PKG" --lines 100 --level W

printf '\n\033[32mDone. Look at the emulator window: you should see the Light Line checks panel.\033[0m\n'
echo "Tell Claude what you see, and send the file $LOG"
