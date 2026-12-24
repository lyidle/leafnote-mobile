#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${DEVECO_SDK_HOME:?Set the HarmonyOS SDK directory}"
node ../scripts/fonts.mjs --harmony
node prepare-brotli.mjs
out=entry/libs/arm64-v8a
mkdir -p "$out" entry/src/main/resources/rawfile
if [[ "${CORE_READY:-0}" != 1 ]]; then
    ../gradlew -p core linkReleaseStaticOhosArm64
fi
cp core/build/bin/ohosArm64/releaseStatic/libappcore.a "$out/"
cp ../plugins/catalog.tsv ../LICENSE ../THIRD-PARTY.txt entry/src/main/resources/rawfile/
ohpm install
hvigorw --mode module -p product=default -p module=entry@default -p buildMode=release assembleHap --no-daemon
