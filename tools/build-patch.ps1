# Light update: only the module's own classes, signed. Run after the full build and its checks.
param([string]$Src='work/ai-skip/src/dev/aiskip',[string]$Out='outputs/patch')
$ErrorActionPreference='Stop'
Set-Location -LiteralPath (Split-Path $PSScriptRoot -Parent)
$jdk='C:/Program Files/Java/jdk-26.0.1/bin';$env:JAVA_HOME='C:/Program Files/Java/jdk-26.0.1'
$d8='C:/Users/Admin/AppData/Local/Android/Sdk/build-tools/36.1.0/d8.bat';$android='C:/Users/Admin/AppData/Local/Android/Sdk/platforms/android-36/android.jar'
$libs=@('work/local-benchmark/deps/vosk/classes.jar','work/local-benchmark/deps/jna/classes.jar','work/local-vision/deps/tesseract/classes.jar','work/mp4clip/isolated-mp4.jar','work/native-runtime/deps/core/classes.jar','work/native-runtime/deps/enhances/classes.jar')
function Number($file,$pattern){$m=[regex]::Match([IO.File]::ReadAllText((Join-Path $Src $file)),$pattern);if(-not $m.Success){throw "No number in $file"};[int]$m.Groups[1].Value}
$build=Number 'Updater.java' 'MOD_BUILD=(\d+);';$abi=Number 'Core.java' 'ABI=(\d+);'
$tag=[regex]::Match([IO.File]::ReadAllText((Join-Path $Src 'Updater.java')),'MOD_VERSION="(v[0-9.]+)"').Groups[1].Value;if(!$tag){throw 'MOD_VERSION not found'}
$tmp=Join-Path $Out 'tmp';if(Test-Path $tmp){Remove-Item -Recurse -Force $tmp};New-Item -ItemType Directory -Force "$tmp/classes" | Out-Null
$files=Get-ChildItem $Src -Filter '*.java' | ForEach-Object FullName
& "$jdk/javac.exe" --release 8 -Xlint:-options -nowarn -encoding UTF-8 -classpath (@($android)+$libs -join ';') -d "$tmp/classes" $files
if($LASTEXITCODE -ne 0){throw 'compile failed'}
# These always come from the APK.
Remove-Item "$tmp/classes/dev/aiskip/Entry.class","$tmp/classes/dev/aiskip/Core.class"
& "$jdk/jar.exe" cf "$tmp/module.jar" -C "$tmp/classes" .
$cp=@();foreach($l in $libs+@('work/ai-skip/aiskip.jar')){$cp+='--classpath';$cp+=$l}
& $d8 --release --min-api 23 --lib $android @cp --output $tmp "$tmp/module.jar"
if($LASTEXITCODE -ne 0){throw 'dex failed'}
$dex=(Resolve-Path "$tmp/classes.dex").Path;$gz=Join-Path (Resolve-Path $Out).Path "FraxTok-$tag-module.gz"
$in=[IO.File]::OpenRead($dex);$file=[IO.File]::Create($gz);$z=New-Object IO.Compression.GZipStream($file,[IO.Compression.CompressionLevel]::Optimal)
$in.CopyTo($z);$z.Dispose();$file.Dispose();$in.Dispose()
$r=@(& "$jdk/java.exe" work/patch/SignPatch.java sign work/secrets/patch-key.pk8 $dex $abi $build)
if($LASTEXITCODE -ne 0 -or $r.Count -ne 2){throw 'signing failed'}
Copy-Item -LiteralPath $dex "$Out/module.dex" -Force
[IO.File]::WriteAllText((Join-Path (Resolve-Path $Out).Path 'module.txt'),"$abi`n$build`n$($r[0])`n$($r[1])")
$json="  `"patchUrl`": `"https://github.com/bombarocket/fraxtok/releases/download/$tag/FraxTok-$tag-module.gz`",`n  `"patchAbi`": $abi,`n  `"patchSize`": $((Get-Item $gz).Length),`n  `"patchSha256`": `"$($r[0])`",`n  `"patchSig`": `"$($r[1])`","
[IO.File]::WriteAllText((Join-Path (Resolve-Path $Out).Path 'version-fields.txt'),$json);$json
Remove-Item -Recurse -Force $tmp
