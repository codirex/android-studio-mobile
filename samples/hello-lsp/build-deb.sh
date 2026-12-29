#!/usr/bin/env bash
# Builds asm-hello-ls_1.0_all.deb (one shell script, no binaries). Runs on the phone or on Linux.
set -eu
here=$(cd "$(dirname "$0")" && pwd)
out=${1:-$here/asm-hello-ls_1.0_all.deb}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
bin=$work/data/data/org.codirex.asm/files/usr/bin
mkdir -p "$work/DEBIAN" "$bin"
cp "$here/hello-ls" "$bin/hello-ls"
chmod 755 "$work" "$work/DEBIAN" "$bin/hello-ls"
cat > "$work/DEBIAN/control" <<CONTROL
Package: asm-hello-ls
Version: 1.0
Architecture: all
Maintainer: Android Studio Mobile
Depends: bash
Description: Test language server for .hello files (testing only)
CONTROL
dpkg-deb --build "$work" "$out"
