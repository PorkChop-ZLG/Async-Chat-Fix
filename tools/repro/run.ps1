param(
    [Parameter(Mandatory)][string]$Libraries,
    [string]$FixedJar,
    [switch]$Full,
    [switch]$CompileOnly,
    [ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$Name = 'probe'
)
$ErrorActionPreference='Stop'
$Libraries = (Resolve-Path -LiteralPath $Libraries).Path
$root = (Resolve-Path "$PSScriptRoot\..\..").Path
$out = "$root\build\verification\repro"
$src=$PSScriptRoot
$classes="$out\$Name-classes"
New-Item -ItemType Directory "$classes\META-INF\services" -Force | Out-Null
foreach ($service in 'IMixinService','IGlobalPropertyService') {
    'probe.TestHost' | Set-Content "$classes\META-INF\services\org.spongepowered.asm.service.$service" -Encoding Ascii
}
'Premain-Class: probe.Harness' | Set-Content "$out\manifest.txt" -Encoding Ascii
$neo="$Libraries\net\neoforged\neoforge\21.1.268\neoforge-21.1.268-client.jar"
if(!(Test-Path -LiteralPath $neo)){throw "Need 21.1.268 client.jar"}
$cp=$classes+';'+$neo+';'+((Get-ChildItem -LiteralPath $Libraries -Recurse -Filter '*.jar' | Where-Object { $_.Name -notmatch 'client-.*-slim|guava-20|-natives-|-9\.3.jar' }).FullName -join ';')
$fixed = [bool]$FixedJar
if($fixed){
    $jar = (Get-Item $FixedJar).FullName
    $cp+=';'+$jar
    Get-FileHash $jar | Format-List
}
Push-Location $out
try {
    javac -encoding UTF-8 -proc:none -cp $cp -d $classes "$src\Harness.java" "$src\TestHost.java" "$src\Run.java"
    if($LASTEXITCODE){ throw "javac failed" }
    jar cfm $Name-harness.jar manifest.txt -C $classes .
    if($LASTEXITCODE){ throw "jar failed" }
    if($LASTEXITCODE){ throw "jar failed" }
    if($CompileOnly){ return }
    java "-XX:StartFlightRecording=filename=$Name.jfr,settings=profile" "-Dfixed=$fixed" "-Dfull=$Full" "-javaagent:$Name-harness.jar" -cp $cp probe.Run *> "$Name.log"
    if($LASTEXITCODE){ Get-Content "$Name.log" -Tail 50; throw "probe failed" }
    Get-Content "$Name.log"
} finally {Pop-Location}



