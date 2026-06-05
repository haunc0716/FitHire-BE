#!/usr/bin/env pwsh
$ErrorActionPreference = "Stop"
$askpass = Join-Path $env:TEMP "askpass_$(Get-Random).sh"
Set-Content -Path $askpass -Value "#!/bin/sh`necho 'kgCTYTYixfP9H9NT'" -Encoding ASCII -NoNewline
& "C:\Program Files\Git\usr\bin\chmod.exe" +x $askpass
$env:SSH_ASKPASS = $askpass
$env:SSH_ASKPASS_REQUIRE = "force"
$env:DISPLAY = ":0"
$env:PATH = "C:\Program Files\Git\usr\bin;$env:PATH"

& "C:\Program Files\Git\usr\bin\scp.exe" -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 -o ConnectTimeout=30 `
    "D:\Mon_hoc\Ky_8\EXE\FitHire-BE\deploy\force-restart.sh" "root@103.161.171.36:/tmp/force-restart.sh" 2>&1 | Out-Null
& "C:\Program Files\Git\usr\bin\ssh.exe" -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 -o ConnectTimeout=300 `
    root@103.161.171.36 "bash /tmp/force-restart.sh" 2>&1

Remove-Item $askpass -ErrorAction SilentlyContinue
