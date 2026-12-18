#!/bin/bash
# Reports whether this Mac can run the PICO emulator: chip, memory, free disk and what is installed.
# Run it with:  curl -fsSL https://raw.githubusercontent.com/Bradley12334/light-line/main/tools/mac/check.sh | bash
# It only reads. It changes nothing on the Mac.

chip=$(sysctl -n machdep.cpu.brand_string 2>/dev/null)
arch=$(uname -m)
ram_gb=$(( $(sysctl -n hw.memsize) / 1073741824 ))
free_gb=$(df -g "$HOME" | awk 'NR==2 {print $4}')
macos=$(sw_vers -productVersion)
hv=$(sysctl -n kern.hv_support 2>/dev/null)

ok()   { printf '  \033[32mOK\033[0m    %s\n' "$1"; }
warn() { printf '  \033[33mWATCH\033[0m %s\n' "$1"; }
bad()  { printf '  \033[31mSTOP\033[0m  %s\n' "$1"; }

echo
echo "Light Line Mac check"
echo "--------------------"
echo "  Chip:      $chip ($arch)"
echo "  Memory:    $ram_gb GB"
echo "  Free disk: $free_gb GB"
echo "  macOS:     $macos"
echo

if [ "$arch" = "arm64" ]; then ok "Apple chip. Download the Android Studio file for Mac with Apple chip."
else warn "Intel chip. Our app is built for arm64 only, so tell Claude before installing anything."; fi

if [ "$hv" = "1" ]; then ok "Hardware virtualisation is on, which the emulator needs."
else bad "Hardware virtualisation is not available. The emulator will not run."; fi

if [ "$ram_gb" -ge 16 ]; then ok "$ram_gb GB memory is enough."
elif [ "$ram_gb" -ge 8 ]; then warn "$ram_gb GB memory. The PICO emulator alone uses about 6 GB, so close other apps. It may be slow."
else bad "$ram_gb GB memory is too little for the PICO emulator."; fi

if [ "$free_gb" -ge 30 ]; then ok "$free_gb GB free disk is enough."
elif [ "$free_gb" -ge 20 ]; then warn "$free_gb GB free disk. Tight. Try to free some space."
else bad "$free_gb GB free disk. Free up at least 30 GB first."; fi

echo
[ -d "/Applications/Android Studio.app" ] && ok "Android Studio is installed." || echo "  ....  Android Studio is not installed yet."
command -v node >/dev/null && ok "Node $(node --version) is installed." || echo "  ....  Node is not installed yet. The gate script installs it."
{ command -v pico-cli >/dev/null || [ -x "$HOME/.pico-tools/bin/pico-cli" ]; } && ok "PICO CLI is installed." || echo "  ....  PICO CLI is not installed yet. The gate script installs it."
echo
echo "Copy everything above and paste it to Claude."
echo
