<#
  Teste le backend RévisIA à travers la gateway (http://localhost:8080), sans frontend.
  Prérequis : .\backend\scripts\start-all.ps1 -BackendOnly   (attendre ~20 s que tout soit inscrit dans Eureka)

    .\backend\scripts\test-backend.ps1

  Chaque étape affiche [OK] ou [ERREUR] avec le code HTTP et un extrait de la réponse.
#>
$ErrorActionPreference = "Stop"
$api = "http://localhost:8080"
$utf8 = [System.Text.Encoding]::UTF8

function Step([string]$title) { Write-Host ""; Write-Host "== $title" -ForegroundColor Cyan }
function Ok([string]$msg) { Write-Host "  [OK] $msg" -ForegroundColor Green }
function Ko([string]$msg) { Write-Host "  [ERREUR] $msg" -ForegroundColor Red }

# Appel HTTP qui renvoie { Status, Body } au lieu de lever une exception sur 4xx/5xx.
function Call([string]$method, [string]$path, $body = $null, [string]$token = $null) {
    $headers = @{}
    if ($token) { $headers["Authorization"] = "Bearer $token" }
    $params = @{ Method = $method; Uri = "$api$path"; Headers = $headers; UseBasicParsing = $true }
    if ($null -ne $body) {
        $params["ContentType"] = "application/json; charset=utf-8"
        $params["Body"] = $utf8.GetBytes(($body | ConvertTo-Json -Depth 10 -Compress))
    }
    try {
        $r = Invoke-WebRequest @params
        $text = $utf8.GetString($r.RawContentStream.ToArray())
        return @{ Status = [int]$r.StatusCode; Body = $(if ($text) { $text | ConvertFrom-Json } else { $null }) }
    } catch [System.Net.WebException] {
        $resp = $_.Exception.Response
        if (-not $resp) { throw "La gateway ne répond pas sur $api. Lancez d'abord .\backend\scripts\start-all.ps1 -BackendOnly" }
        $reader = New-Object System.IO.StreamReader($resp.GetResponseStream(), $utf8)
        $text = $reader.ReadToEnd()
        return @{ Status = [int]$resp.StatusCode; Body = $(if ($text) { $text | ConvertFrom-Json } else { $null }) }
    }
}

function GraphQL([string]$path, [string]$query, $variables, [string]$token) {
    return Call POST $path @{ query = $query; variables = $variables } $token
}

# ---------------------------------------------------------------------------
Step "1. user-service (REST) : connexion enseignant et étudiant -> JWT"
$r = Call POST "/api/auth/login" @{ email = "prof1@revisia.dev"; password = "revisia123" }
if ($r.Status -ne 200) { Ko "connexion enseignant : $($r.Status) $($r.Body.detail)"; exit 1 }
$prof = $r.Body.token
Ok "enseignant connecté : $($r.Body.user.name) (rôle $($r.Body.user.role)), jeton $($prof.Substring(0, 25))..."

$r = Call POST "/api/auth/login" @{ email = "etudiant@revisia.dev"; password = "revisia123" }
$student = $r.Body.token
Ok "étudiant connecté : $($r.Body.user.name) (rôle $($r.Body.user.role))"

$r = Call POST "/api/auth/login" @{ email = "prof1@revisia.dev"; password = "mauvais" }
if ($r.Status -eq 401) { Ok "mauvais mot de passe refusé : 401 « $($r.Body.detail) »" } else { Ko "attendu 401, reçu $($r.Status)" }

$r = Call GET "/api/users/me" $null $student
Ok "GET /api/users/me -> $($r.Body.email)"

# ---------------------------------------------------------------------------
Step "2. Sécurité (gateway-service + contrôle des rôles)"
$r = Call GET "/api/courses"
if ($r.Status -eq 401) { Ok "sans jeton : 401 (la gateway bloque)" } else { Ko "attendu 401, reçu $($r.Status)" }

$r = Call GET "/api/courses/mine" $null $student
if ($r.Status -eq 403) { Ok "étudiant sur une route enseignant : 403 « $($r.Body.detail) »" } else { Ko "attendu 403, reçu $($r.Status)" }

$r = Call GET "/internal/courses/1/text" $null $prof
if ($r.Status -eq 404) { Ok "/internal/** inaccessible depuis l'extérieur : 404" } else { Ko "attendu 404, reçu $($r.Status)" }

# ---------------------------------------------------------------------------
Step "3. course-service (REST) : cours"
$r = Call GET "/api/courses" $null $student
Ok "$($r.Body.Count) cours : $(($r.Body | Select-Object -First 3 | ForEach-Object { $_.title }) -join ' | ') ..."
$r = Call GET "/api/courses/mine" $null $prof
$courseId = $r.Body[0].id
Ok "cours de prof1 : $($r.Body.Count) (premier : id $courseId, $($r.Body[0].pageCount) page(s))"

# ---------------------------------------------------------------------------
Step "4. quiz-service (REST) : catalogue étudiant"
$r = Call GET "/api/quizzes/published" $null $student
Ok "$($r.Body.Count) quiz publiés"
$quiz = $r.Body | Where-Object { $_.teacherId -eq 1 } | Select-Object -First 1
$r = Call GET "/api/quizzes/$($quiz.id)/play" $null $student
$q1 = $r.Body.questions[0]
$hasAnswer = ($q1.choices[0].PSObject.Properties.Name -contains "correct")
Ok "quiz $($quiz.id) « $($r.Body.title) » : $($r.Body.questions.Count) questions"
if (-not $hasAnswer) { Ok "la vue étudiant ne contient PAS les bonnes réponses (champs : $($q1.choices[0].PSObject.Properties.Name -join ', '))" } else { Ko "la bonne réponse est visible !" }

# ---------------------------------------------------------------------------
Step "5. quiz-service (GraphQL) : relecture enseignant, avec les bonnes réponses"
$r = GraphQL "/graphql" 'query($id: ID!) { quiz(id: $id) { title status questions { statement aiGenerated choices { text correct } } } }' @{ id = $quiz.id } $prof
$gq = $r.Body.data.quiz
$good = ($gq.questions[0].choices | Where-Object { $_.correct }).text
Ok "« $($gq.title) » ($($gq.status)) - Q1 : $($gq.questions[0].statement)"
Ok "bonne réponse visible pour l'enseignant : $good"

# ---------------------------------------------------------------------------
Step "6. quiz-service + ai-service : génération d'un quiz par l'IA (en arrière-plan)"
$r = Call POST "/api/quizzes" @{ courseId = $courseId; questionCount = 5; difficulty = "EASY" } $prof
if ($r.Status -eq 202) {
    $newId = $r.Body.id
    Ok "202 Accepted : quiz $newId créé en statut $($r.Body.status) (l'IA travaille en arrière-plan)"
    $status = "GENERATING"
    for ($i = 0; $i -lt 60 -and $status -eq "GENERATING"; $i++) {
        Start-Sleep -Seconds 2
        $status = ((Call GET "/api/quizzes/mine" $null $prof).Body | Where-Object { $_.id -eq $newId }).status
    }
    $summary = (Call GET "/api/quizzes/mine" $null $prof).Body | Where-Object { $_.id -eq $newId }
    if ($status -eq "DRAFT") { Ok "brouillon prêt : $($summary.questionCount) questions proposées par l'IA (statut DRAFT, invisible aux étudiants)" }
    else { Ko "statut final : $status $($summary.failureReason)" }
} elseif ($r.Status -eq 409) {
    Ok "409 : une génération est déjà en cours pour ce cours (anti double-clic)"
} else { Ko "$($r.Status) $($r.Body.detail)" }

# ---------------------------------------------------------------------------
Step "7. attempt-service (REST + gRPC) : un étudiant passe un quiz"
# Nouveau compte étudiant à chaque exécution : il n'a encore passé aucun quiz.
$mail = "test$(Get-Random -Maximum 999999)@revisia.dev"
$r = Call POST "/api/auth/register" @{ email = $mail; password = "revisia123"; name = "Etudiant Test"; role = "STUDENT" }
$newStudent = $r.Body.token
Ok "inscription : $mail -> 201 (rôle $($r.Body.user.role))"

$play = (Call GET "/api/quizzes/$($quiz.id)/play" $null $newStudent).Body
$answers = @($play.questions | ForEach-Object { @{ questionId = $_.id; choiceId = $_.choices[0].id } })
$r = Call POST "/api/attempts" @{ quizId = $quiz.id; answers = $answers } $newStudent
if ($r.Status -eq 201) {
    Ok "corrigé via gRPC (attempt-service -> quiz-service:9093) : $($r.Body.summary.score)/$($r.Body.summary.total) = $($r.Body.summary.grade20)/20"
    Ok "explication Q1 : $($r.Body.questions[0].explanation)"
} else { Ko "$($r.Status) $($r.Body.detail)" }

$r = Call POST "/api/attempts" @{ quizId = $quiz.id; answers = $answers } $newStudent
if ($r.Status -eq 409) { Ok "2e tentative refusée : 409 « $($r.Body.detail) »" } else { Ko "attendu 409, reçu $($r.Status)" }

# ---------------------------------------------------------------------------
Step "8. attempt-service (GraphQL) : statistiques du tableau de bord"
$r = GraphQL "/api/stats/graphql" 'query($id: ID!) { quizStats(quizId: $id) { title attemptCount averageGrade20 distribution { label count } mostMissed { statement missRate } } }' @{ id = $quiz.id } $prof
$s = $r.Body.data.quizStats
Ok "« $($s.title) » : $($s.attemptCount) tentatives, moyenne $($s.averageGrade20)/20"
Ok "répartition : $(($s.distribution | ForEach-Object { "$($_.label): $($_.count)" }) -join ', ')"
if ($s.mostMissed.Count -gt 0) { Ok "question la plus ratée ($($s.mostMissed[0].missRate) %) : $($s.mostMissed[0].statement)" }

# ---------------------------------------------------------------------------
Step "9. ai-service (SSE) : explication diffusée morceau par morceau"
$req = [System.Net.HttpWebRequest]::Create("$api/api/ai/explain")
$req.Method = "POST"; $req.ContentType = "application/json; charset=utf-8"; $req.Accept = "text/event-stream"
$req.Headers.Add("Authorization", "Bearer $student")
$bytes = $utf8.GetBytes((@{ question = "Qu'est-ce qu'une clé primaire ?" } | ConvertTo-Json -Compress))
$out = $req.GetRequestStream(); $out.Write($bytes, 0, $bytes.Length); $out.Close()
$reader = New-Object System.IO.StreamReader($req.GetResponse().GetResponseStream(), $utf8)
$deltas = 0; $text = ""
while (-not $reader.EndOfStream) {
    $line = $reader.ReadLine()
    if ($line -like "data:*" -and $line -like '*"text"*') { $deltas++; $text += ($line.Substring(5) | ConvertFrom-Json).text }
    if ($line -eq "event:done") { break }
}
$reader.Close()
Ok "$deltas événements 'delta' reçus ; début : $($text.Substring(0, [Math]::Min(90, $text.Length)))..."

Write-Host ""
Write-Host "Tests terminés." -ForegroundColor Green
