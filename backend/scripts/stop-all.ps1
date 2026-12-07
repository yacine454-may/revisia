<#
  Arrête tous les processus de RévisIA (identifiés par leurs ports).
    .\backend\scripts\stop-all.ps1
#>
$ports = 4200, 8080, 8081, 8082, 8083, 8084, 8085, 8761, 8888, 9093
$pids = Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue |
    Where-Object { $ports -contains $_.LocalPort } |
    Select-Object -ExpandProperty OwningProcess -Unique
foreach ($p in $pids) {
    $proc = Get-Process -Id $p -ErrorAction SilentlyContinue
    if ($proc) {
        Stop-Process -Id $p -Force
        Write-Host "Arrêté : $($proc.ProcessName) (PID $p)"
    }
}
if (-not $pids) { Write-Host "Aucun service RévisIA en cours." }
