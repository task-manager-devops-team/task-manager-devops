# Deploie une version de Taskflow avec docker compose, verifie sa sante,
# et revient automatiquement a la version precedente si la nouvelle ne repond pas.
# Exemple : ./deploy/deploy.ps1 -Projet taskflow-staging -Tag sha-abc123 -Port 8181
# Variables d'environnement attendues : DB_PASSWORD, JWT_SECRET, APP_PORT, MAIL_PORT
param(
    [Parameter(Mandatory = $true)] [string] $Projet,
    [Parameter(Mandatory = $true)] [string] $Tag,
    [Parameter(Mandatory = $true)] [int] $Port
)

# Docker ecrit sa progression sur stderr : on ne s'arrete pas pour ca, on regarde le code de sortie
$ErrorActionPreference = 'Continue'
$compose = @('compose', '-p', $Projet, '-f', (Join-Path $PSScriptRoot 'docker-compose.deploy.yml'))

function Compose {
    docker @compose @args 2>&1 | ForEach-Object { Write-Host $_ }
}

function Lancer([string] $Version) {
    $env:IMAGE_TAG = $Version
    for ($i = 1; $i -le 10; $i++) {
        Compose pull
        if ($LASTEXITCODE -eq 0) { break }
        if ($i -eq 10) { throw "Images $Version introuvables sur ghcr.io" }
        Write-Host "Images pas encore disponibles (essai $i/10), nouvel essai dans 30 s"
        Start-Sleep -Seconds 30
    }
    Compose up -d --wait --wait-timeout 180
    if ($LASTEXITCODE -ne 0) { throw "docker compose up a echoue pour $Version" }
}

function Test-Sante {
    for ($i = 1; $i -le 10; $i++) {
        try {
            $reponse = Invoke-WebRequest -Uri "http://localhost:$Port/api/health" -UseBasicParsing -TimeoutSec 5 -ErrorAction Stop
            if ($reponse.StatusCode -eq 200) { return $true }
        } catch {
            Write-Host "Pas encore de reponse (essai $i/10)"
        }
        Start-Sleep -Seconds 6
    }
    return $false
}

# Version actuellement en service : c'est elle qu'on remettra en cas d'echec
$env:IMAGE_TAG = $Tag
$precedent = $null
$idBackend = docker @compose ps -q backend 2>$null
if ($idBackend) {
    $image = docker inspect $idBackend --format '{{.Config.Image}}'
    $precedent = $image.Split(':')[-1]
}
if ($precedent) { Write-Host "Version en service : $precedent" } else { Write-Host "Aucune version en service (premier deploiement)" }
Write-Host "Version a deployer : $Tag"

try {
    Lancer $Tag
    if (-not (Test-Sante)) { throw "Test de sante en echec sur http://localhost:$Port/api/health" }
} catch {
    Write-Host "ECHEC du deploiement de $Tag : $_"
    if ($precedent -and $precedent -ne $Tag) {
        Write-Host "ROLLBACK vers $precedent"
        try {
            Lancer $precedent
            if (Test-Sante) { Write-Host "Rollback reussi : $precedent est de nouveau en service" } else { Write-Host "Rollback lance mais l'application ne repond toujours pas" }
        } catch {
            Write-Host "Rollback en echec : $_"
        }
    }
    exit 1
}

Write-Host "Deploiement de $Tag reussi : http://localhost:$Port"
exit 0
