#!/bin/bash
# Starts a headless emulator on a CI machine. Usage: start_emulator.sh <api level>
set -ex
API=$1
# avdmanager and the emulator look in different places unless this is set.
export ANDROID_AVD_HOME=$HOME/.android/avd
mkdir -p "$ANDROID_AVD_HOME"
SDK=$ANDROID_HOME/cmdline-tools/latest/bin
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
sudo udevadm control --reload-rules
sudo udevadm trigger --name-match=kvm
IMAGE="system-images;android-$API;google_apis;x86_64"
yes | "$SDK/sdkmanager" --install emulator platform-tools "$IMAGE" > /tmp/sdk.log 2>&1 || { tail -5 /tmp/sdk.log; exit 1; }
echo no | "$SDK/avdmanager" create avd --force --name ci --package "$IMAGE" --device pixel_6
exec "$ANDROID_HOME/emulator/emulator" -avd ci -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect \
  -camera-back emulated -memory 4096 -cores 4 > /tmp/emulator.log 2>&1
