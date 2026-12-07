<#
  Lance toute l'application RévisIA sur la machine (sans Docker).

    .\backend\scripts\start-all.ps1            compile si besoin, puis démarre tout
    .\backend\scripts\start-all.ps1 -Build     recompile le backend avant de démarrer
    .\backend\scripts\start-all.ps1 -Reset     efface les données (bases H2 + fichiers) => données de test neuves
    .\backend\scripts\start-all.ps1 -Mock      IA hors ligne (quiz simulés). Sans -Mock, une clé OPENAI_API_KEY est obligatoire dans backend\.env
    .\backend\scripts\start-all.ps1 -BackendOnly   démarre seulement le backend (pas le frontend Angular)

  Ordre : config-service -> discovery-service -> services métier -> gateway-service -> frontend Angular.
  Journaux : %USERPROFILE%\.revisia\logs\<service>.log      Arrêt : .\backend\scripts\stop-all.ps1
#>
param([switch]$Build, [switch]$Reset, [switch]$Mock, [switch]$BackendOnly)

$ErrorActionPreference = "Stop"
$backend = Split-Path -Parent $PSScriptRoot   # dossier backend/
$root = Split-Path -Parent $backend          # racine du dépôt (contient frontend/)
$dataDir = Join-Path $env:USERPROFILE ".revisia"
$logDir = Join-Path $dataDir "logs"

# --- Java 21 ---
$java = $null
if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")) { $java = "$env:JAVA_HOME\bin\java.exe" }
if (-not $java -or -not ((& $java -version 2>&1 | Out-String) -match '"2[1-9]')) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium", "C:\Program Files\Java", "C:\Program Files\Microsoft" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match "jdk-2[1-9]" } | Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw "JDK 21 introuvable. Installez-le : winget install EclipseAdoptium.Temurin.21.JDK" }
    $env:JAVA_HOME = $jdk.FullName
    $java = "$env:JAVA_HOME\bin\java.exe"
}
Write-Host "Java : $java" -ForegroundColor DarkGray

# --- Variables du fichier backend/.env (clé d'IA...) ---
$envFile = Join-Path $backend ".env"
if (Test-Path $envFile) {
    Get-Content $envFile | Where-Object { $_ -match '^\s*([A-Z_]+)\s*=\s*(.*)$' } | ForEach-Object {
        if ($Matches[2]) { Set-Item -Path "Env:$($Matches[1])" -Value $Matches[2].Trim() }
    }
}
$aiArgs = @()
if ($Mock) {
    $aiArgs = @("--spring.profiles.active=mock")
    Write-Host "IA : mode HORS LIGNE demandé (-Mock) : quiz et explications simulés." -ForegroundColor Yellow
} elseif (-not $env:OPENAI_API_KEY) {
    throw "Aucune clé d'IA : renseignez OPENAI_API_KEY dans le fichier backend\.env (voir backend\.env.example), ou lancez avec -Mock pour le mode hors ligne."
} else {
    $model = if ($env:OPENAI_MODEL) { $env:OPENAI_MODEL } else { 'gpt-4o-mini' }
    $provider = if ($env:OPENAI_BASE_URL) { $env:OPENAI_BASE_URL } else { 'OpenAI' }
    Write-Host "IA : $provider ($model)" -ForegroundColor Green
}

# --- Données ---
if ($Reset -and (Test-Path $dataDir)) {
    & "$PSScriptRoot\stop-all.ps1"
    # Windows libère les fichiers quelques instants après l'arrêt des processus : on réessaie.
    for ($i = 0; $i -lt 20 -and (Test-Path $dataDir); $i++) {
        try { Remove-Item -Recurse -Force $dataDir -ErrorAction Stop } catch { Start-Sleep -Milliseconds 500 }
    }
    if (Test-Path $dataDir) { throw "Impossible d'effacer $dataDir (fichier encore utilisé)" }
    Write-Host "Données effacées : les données de test seront recréées." -ForegroundColor Yellow
}
New-Item -ItemType Directory -Force (Join-Path $dataDir "db"), (Join-Path $dataDir "storage"), $logDir | Out-Null

# Lance un programme externe (mvnw, npm) dans un dossier. Ces programmes écrivent leurs simples avertissements
# sur la sortie d'erreur : on les affiche sans arrêter le script, et seul le code de retour décide de l'échec.
function Invoke-Tool([string]$dir, [string]$what, [scriptblock]$command) {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    Push-Location $dir
    try { & $command 2>&1 | ForEach-Object { "$_" }; $code = $LASTEXITCODE } finally { Pop-Location; $ErrorActionPreference = $previous }
    if ($code -ne 0) { throw "Échec de $what (code $code) : voir les messages ci-dessus" }
}

# --- Compilation ---
$jars = Get-ChildItem "$backend\*\target\*-1.0.0.jar" -ErrorAction SilentlyContinue
if ($Build -or $jars.Count -lt 8) {
    Write-Host "Compilation du backend (mvnw package)..." -ForegroundColor Cyan
    Invoke-Tool $backend "la compilation du backend" { .\mvnw.cmd -B -q package -DskipTests }
}

function Start-Service2([string]$name, [int]$port, [string[]]$extra = @()) {
    $jar = "$backend\$name\target\$name-1.0.0.jar"
    # Certificats de Windows : indispensable si un antivirus (Avast...) ou un proxy intercepte HTTPS,
    # sinon les appels à l'IA échouent avec "PKIX path building failed".
    $args2 = @("-Djavax.net.ssl.trustStoreType=Windows-ROOT", "-jar", "`"$jar`"") + $extra
    Start-Process -FilePath $java -ArgumentList $args2 -WorkingDirectory $backend -WindowStyle Hidden `
        -RedirectStandardOutput "$logDir\$name.log" -RedirectStandardError "$logDir\$name.err.log" | Out-Null
    Write-Host ("  {0,-18} :{1}" -f $name, $port)
}

function Wait-Port([int]$port, [int]$seconds = 120) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) { return }
        Start-Sleep -Milliseconds 500
    }
    throw "Le port $port ne répond pas : voir $logDir"
}

Write-Host "Démarrage des services techniques..." -ForegroundColor Cyan
Start-Service2 "config-service" 8888;    Wait-Port 8888
Start-Service2 "discovery-service" 8761; Wait-Port 8761

Write-Host "Démarrage des services métier..." -ForegroundColor Cyan
Start-Service2 "user-service" 8081
Start-Service2 "course-service" 8082
Start-Service2 "quiz-service" 8083
Start-Service2 "ai-service" 8084 $aiArgs
Start-Service2 "attempt-service" 8085
Start-Service2 "gateway-service" 8080
foreach ($p in 8081, 8082, 8083, 8084, 8085, 8080) { Wait-Port $p 180 }

# --- Frontend ---
$front = Join-Path $root "frontend/revisia-app"
if ($BackendOnly) {
    Write-Host "  frontend           (non démarré : -BackendOnly)" -ForegroundColor DarkGray
} elseif (Test-Path (Join-Path $front "package.json")) {
    # node_modules\.package-lock.json n'est écrit qu'à la fin d'une installation réussie.
    if (-not (Test-Path (Join-Path $front "node_modules\.package-lock.json"))) {
        Write-Host "Installation des dépendances du frontend (npm install, 1 à 3 minutes)..." -ForegroundColor Cyan
        Invoke-Tool $front "npm install" { npm install --no-audit --no-fund }
    }
    Start-Process -FilePath "cmd.exe" -ArgumentList "/c", "npm start > `"$logDir\frontend.log`" 2>&1" `
        -WorkingDirectory $front -WindowStyle Hidden | Out-Null
    Write-Host "  frontend           :4200"
}

Write-Host ""
Write-Host "RévisIA démarre (les services s'enregistrent dans Eureka ~10 s)." -ForegroundColor Green
if (-not $BackendOnly) { Write-Host "  Application   http://localhost:4200" }
Write-Host "  API gateway   http://localhost:8080"
Write-Host "  Eureka        http://localhost:8761"
Write-Host "  GraphiQL      http://localhost:8083/graphiql"
Write-Host "  Comptes démo  prof1@revisia.dev / revisia123   (étudiants : voir README)"
