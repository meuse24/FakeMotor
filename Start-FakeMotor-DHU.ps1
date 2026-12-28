param([switch]$Handy, [switch]$NurEmulator)
$ErrorActionPreference = 'Stop'
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
if ($env:ANDROID_HOME) { $sdk = $env:ANDROID_HOME }
$adb = "$sdk\platform-tools\adb.exe"
$dhu = "$sdk\extras\google\auto\desktop-head-unit.exe"
$emulator = "$sdk\emulator\emulator.exe"
$avd = 'Pixel_6a'
$auto = 'com.google.android.projection.gearhead'
$app = 'info.meuse24.fakemotor'

function Invoke-Device {
    & $adb -s $serial @args
    if ($LASTEXITCODE) { throw "ADB-Fehler auf $serial bei $args" }
}

function Find-Pixel {
    foreach ($line in (& $adb devices)) {
        if ($line -match '^(emulator-\d+)\s+device$') {
            $id = $Matches[1]
            if ((& $adb -s $id emu avd name) -contains $avd) { return $id }
        }
    }
}

try {
    foreach ($file in @($adb, $dhu)) {
        if (!(Test-Path -LiteralPath $file)) { throw "SDK-Datei fehlt: $file" }
    }
    & $adb start-server
    if ($Handy -and $NurEmulator) { throw 'Bitte nur ein Ziel angeben.' }
    if (!$NurEmulator -and !$Handy) {
        # ADB kennt den Transport auch unter Windows ohne usb:-Feld.
        $usb = & {
            $ErrorActionPreference = 'Continue'
            & $adb -d get-serialno 2>$null
        }
        if (!$LASTEXITCODE -and $usb -and $usb -ne 'unknown') { $Handy = $true }
    }
    if ($Handy) {
        $serial = & $adb -d get-serialno
        if ($LASTEXITCODE) { throw 'Genau ein Handy per USB anschliessen und USB-Debugging erlauben.' }
    } else {
        $serial = Find-Pixel
        if (!$serial) {
            if ((& $emulator -list-avds) -notcontains $avd) { throw "AVD $avd fehlt." }
            Write-Host "Starte $avd ..."
            Start-Process -FilePath $emulator -ArgumentList '-avd', $avd
        }
        $limit = (Get-Date).AddMinutes(4)
        while (!$serial -or ((& $adb -s $serial shell getprop sys.boot_completed) -ne '1')) {
            if ((Get-Date) -gt $limit) { throw "Zeitlimit beim Start von $avd." }
            Start-Sleep 2
            $serial = Find-Pixel
        }
    }

    Write-Host "Ziel: $serial"
    if (!(Invoke-Device shell pm list packages $app | Where-Object { $_ -eq "package:$app" })) {
        $apk = "$PSScriptRoot\app\build\outputs\apk\debug\app-debug.apk"
        if ($Handy -or !(Test-Path $apk)) { throw 'Bitte FakeMotor zuerst in Android Studio auf diesem Geraet starten.' }
        Invoke-Device install -t $apk
    }
    function Test-AndroidAuto {
        $paths = Invoke-Device shell pm list packages -f $auto
        return [bool]($paths | Where-Object { $_.EndsWith("=$auto") -and $_ -notmatch 'Stub' })
    }
    if ($NurEmulator -or !(Test-AndroidAuto)) {
        if ($Handy) { throw 'Android Auto auf dem Handy im Play Store aktualisieren und erneut starten.' }
        Invoke-Device shell am start -W -n "$app/.MainActivity"
        if (!$NurEmulator) {
            Write-Host 'FakeMotor laeuft im Emulator ohne Android Auto. Fuer die DHU das S10e per USB anschliessen, USB-Debugging erlauben und die Verknuepfung erneut starten.'
            Read-Host 'Eingabetaste zum Schliessen' | Out-Null
        }
        exit 0
    }
    $mapping = & $adb forward --list | Where-Object { $_ -match '^\S+\s+tcp:5277\s+' }
    if ($mapping -and ($mapping.Trim() -ne "$serial tcp:5277 tcp:5277")) {
        throw "Port 5277 ist bereits weitergeleitet: $mapping"
    }
    if (!$mapping) { Invoke-Device forward --no-rebind tcp:5277 tcp:5277 }
    if (Get-Process desktop-head-unit -ErrorAction SilentlyContinue) {
        Write-Host 'Die DHU ist bereits geoeffnet.'
        exit 0
    }
    $ports = & $adb -s $serial shell 'ss -ltn 2>/dev/null'
    if (!($ports -match ':5277\s')) {
        Write-Host 'Android Auto in den Android-Einstellungen oeffnen.'
        Write-Host 'Einmalig unten 10-mal auf Version tippen und Entwicklermodus erlauben.'
        Write-Host 'Im Dreipunktmenue den Head-Unit-Server starten.'
        Read-Host 'Wenn der Server laeuft, Eingabetaste druecken' | Out-Null
    }
    Invoke-Device shell am start -n "$app/.MainActivity"
    $process = Start-Process -FilePath $dhu -WorkingDirectory (Split-Path $dhu) -PassThru
    Start-Sleep 2
    if ($process.HasExited) { throw 'DHU beendet. Head-Unit-Server pruefen und erneut starten.' }
    Write-Host 'DHU gestartet. Eventuelle Rueckfragen auf dem Android-Geraet bestaetigen.'
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    exit 1
}
