# Builds stubs.dex (typed hook stubs, see HookStubs.java) from shapes.txt.
param([string]$ModuleJar='aiskip.jar')
$ErrorActionPreference='Stop'
$sdk="$env:LOCALAPPDATA/Android/Sdk";$jdk="$env:JAVA_HOME/bin"
$android="$sdk/platforms/android-36/android.jar";$out=Join-Path $PSScriptRoot 'out'
if(Test-Path $out){Remove-Item -Recurse -Force $out};New-Item -ItemType Directory -Force "$out/src","$out/classes" | Out-Null
$shapes=@(Get-Content (Join-Path $PSScriptRoot 'shapes.txt') | Where-Object {$_ -match '^[VLIJFD]_[LIJFD]*:\d+$'})
& py -3 (Join-Path $PSScriptRoot 'gen_stubs.py') "$out/src" @shapes
if($LASTEXITCODE -ne 0){throw 'stub source failed'}
[IO.File]::WriteAllLines("$out/files.txt",@(Get-ChildItem "$out/src" -Filter '*.java' | ForEach-Object {'"'+$_.FullName.Replace('\','/')+'"'}))
& "$jdk/javac.exe" --release 8 -Xlint:-options -nowarn -encoding UTF-8 -classpath "$android;$ModuleJar" -d "$out/classes" "@$out/files.txt"
if($LASTEXITCODE -ne 0){throw 'stub compile failed'}
& "$jdk/jar.exe" cf "$out/stubs.jar" -C "$out/classes" .
& "$sdk/build-tools/36.1.0/d8.bat" --release --min-api 26 --lib $android --classpath $ModuleJar --output $out "$out/stubs.jar"
if($LASTEXITCODE -ne 0){throw 'stub dex failed'}
Move-Item -Force "$out/classes.dex" "$out/stubs.dex";"stubs.dex: $($shapes.Count) shapes, $((Get-Item "$out/stubs.dex").Length) bytes"
