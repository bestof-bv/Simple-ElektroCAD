#!/usr/bin/env bash
# Builds the Windows installers around the launcher exe (run on a Windows runner, Git Bash, after :desktop:createExe):
#   desktop/installer/build.sh <version> <outdir>  ->  SimpleElektroCAD-<v>.msi and SimpleElektroCAD-Setup-<v>.exe
# Java is not bundled: both point to the free Adoptium download when no Java 17+ is installed.
set -euo pipefail
v="$1"; mkdir -p "$2"; out="$(cd "$2" && pwd)"; win="$(cygpath -w "$out")"
cd "$(dirname "$0")"
nv="${v%%-*}"   # MSI/Inno versions: numbers only

# EXE: Inno Setup 6 (on the runner image; else from Chocolatey)
iscc="/c/Program Files (x86)/Inno Setup 6/ISCC.exe"
[ -x "$iscc" ] || choco install innosetup -y --no-progress >/dev/null
"$iscc" //Q "//DAppVersion=$nv" "//DOutDir=$win" SimpleElektroCAD.iss
[ "$nv" = "$v" ] || mv "$out/SimpleElektroCAD-Setup-$nv.exe" "$out/SimpleElektroCAD-Setup-$v.exe"

# MSI: WiX 5 (.NET tool)
command -v wix >/dev/null || { dotnet tool install --global wix --version 5.0.2 >/dev/null; export PATH="$PATH:$HOME/.dotnet/tools"; }
wix extension add -g WixToolset.Util.wixext/5.0.2 >/dev/null
wix build -arch x64 -ext WixToolset.Util.wixext -d "Version=$nv" SimpleElektroCAD.wxs -o "$win\\SimpleElektroCAD-$v.msi"
rm -f "$out"/*.wixpdb
ls -la "$out"
