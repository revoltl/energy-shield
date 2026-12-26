# Server regression test in a fresh project copy. Test classes never enter the release jar.
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '../..')
try {
    if (!(Select-String -Quiet -Path 'run/eula.txt' -Pattern '^eula=true$')) {
        throw 'Development server EULA not accepted.'
    }
    $j = 'src/main/java/com/ruivo/energyshield'
    $d = Join-Path 'build' ('shield-smoke-' + [guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory "$d/run" | Out-Null
    Copy-Item -Recurse src $d
    Copy-Item gradle.properties,build.gradle,settings.gradle $d
    if (Test-Path modpacks.txt) { Copy-Item modpacks.txt $d }
    Copy-Item run/eula.txt "$d/run"
    Set-Content "$d/run/server.properties" "server-ip=127.0.0.1`nserver-port=0`nlevel-type=minecraft:flat`nlevel-seed=230`nview-distance=2`nsimulation-distance=2" -Encoding ascii
    $f = (Resolve-Path "$d/$j/EnergyShieldMod.java").Path
    $anchor = 'ITEMS.register(modBus);'
    $code = [IO.File]::ReadAllText($f)
    if (!$code.Contains($anchor)) { throw 'Cannot locate test registration point.' }
    [IO.File]::WriteAllText($f,$code.Replace($anchor, "$anchor NeoForge.EVENT_BUS.addListener(Smoke::run);"))
    Copy-Item tests/specializations/Smoke.java "$d/$j"
    .\gradlew.bat -p $d --offline runServer *> "$d/smoke.log"
    Get-Content "$d/smoke.log" | Select-String 'PASS |SMOKE COMPLETE|Exception:|BUILD '
    if ($LASTEXITCODE -ne 0 -or !(Select-String -Quiet -Path "$d/smoke.log" -Pattern '^SMOKE COMPLETE')) {
        throw "Shield smoke test failed. See $d/smoke.log"
    }
} finally {
    Pop-Location
}
