# Coze OpenAPI connectivity doctor (ASCII-only, no token is ever printed)
# Usage: powershell -ExecutionPolicy Bypass -File docs\coze-doctor.ps1
param(
    [string]$YmlPath = (Join-Path $PSScriptRoot '..\backend\src\main\resources\application.yml'),
    [string]$Token = ''
)

$ErrorActionPreference = 'Stop'

function Read-YmlValue([string]$content, [string]$key) {
    $pattern = '(?m)^\s*' + [regex]::Escape($key) + ':\s*([^\s#]+)'
    $match = [regex]::Match($content, $pattern)
    if (-not $match.Success) { return '' }
    $val = $match.Groups[1].Value.Trim()
    if ($val -match '^\$\{([A-Z0-9_]+):.*\}$') {
        return [Environment]::GetEnvironmentVariable($matches[1])
    }
    return $val
}

function Explain([int]$code, [string]$msg) {
    $text = ($msg + '').ToLowerInvariant()
    $badToken = $text.Contains('token you entered is incorrect') -or $text.Contains('authentication is invalid')
    if ($code -eq 4100 -or ($code -eq 4101 -and $badToken)) {
        return 'PAT invalid or expired: regenerate PAT in Coze console, grant run permission + workspace access, then update coze.api.token.'
    }
    if ($code -eq 4101) {
        return 'Permission denied: grant the required API permission and workspace scope to the PAT.'
    }
    if ($code -eq 4200) {
        return 'Workflow not published or workflow_id wrong: publish the workflow and verify its 19-digit ID.'
    }
    if ($code -eq 4000) {
        return 'Bad request: check workflow_id, start-node parameter names, and do not pass app_id and bot_id together.'
    }
    if ($code -eq 4404 -or $code -eq 4024) { return 'Rate limited: retry later.' }
    if ($code -eq 6003) { return 'is_async requires a paid Coze plan: set coze.api.async-mode=false.' }
    return 'Check msg and detail.logid in the Coze console.'
}

Add-Type -AssemblyName System.Net.Http

function Invoke-Coze([string]$method, [string]$url, [string]$body, [string]$token) {
    $client = New-Object System.Net.Http.HttpClient
    $client.Timeout = [TimeSpan]::FromSeconds(120)
    try {
        $httpMethod = if ($method -eq 'GET') { [System.Net.Http.HttpMethod]::Get } else { [System.Net.Http.HttpMethod]::Post }
        $req = New-Object System.Net.Http.HttpRequestMessage($httpMethod, $url)
        [void]$req.Headers.TryAddWithoutValidation('Authorization', 'Bearer ' + $token)
        if ($method -ne 'GET') {
            $req.Content = New-Object System.Net.Http.StringContent($body, [System.Text.Encoding]::UTF8, 'application/json')
        }
        $resp = $client.SendAsync($req).GetAwaiter().GetResult()
        $raw = $resp.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        try { return ($raw | ConvertFrom-Json) } catch { return @{ code = -1; msg = ('HTTP ' + [int]$resp.StatusCode + ': ' + $raw) } }
    } catch {
        return @{ code = -1; msg = $_.Exception.Message }
    } finally {
        $client.Dispose()
    }
}

if (-not (Test-Path $YmlPath)) { throw "application.yml not found: $YmlPath" }
$yml = Get-Content -Path $YmlPath -Raw -Encoding UTF8
if ([string]::IsNullOrWhiteSpace($Token)) { $Token = Read-YmlValue $yml 'token' }
$baseUrl = (Read-YmlValue $yml 'base-url'); if (-not $baseUrl) { $baseUrl = 'https://api.coze.cn' }
$appId = Read-YmlValue $yml 'app-id'
$wfMatch = Read-YmlValue $yml 'work-flow-match-id'
$version = Read-YmlValue $yml 'workflow-version'
$connector = Read-YmlValue $yml 'connector-id'

Write-Output "=== Coze doctor ==="
Write-Output ("baseUrl     : " + $baseUrl)
Write-Output ("token       : " + $(if ($Token) { 'configured (hidden)' } else { 'MISSING' }))
Write-Output ("appId       : " + $(if ($appId) { $appId } else { '(not set)' }))
Write-Output ("W2 match id : " + $wfMatch)
Write-Output ""

if (-not $Token) {
    Write-Output '[FAIL] coze.api.token is empty.'
    exit 1
}

Write-Output '--- Step 1: GET /v1/workspaces (PAT validity) ---'
$spaces = Invoke-Coze 'GET' ($baseUrl + '/v1/workspaces?page_num=1&page_size=20') '' $Token
if ($spaces.code -eq 0) {
    $count = if ($spaces.data -and $spaces.data.items) { @($spaces.data.items).Count } else { 0 }
    Write-Output ("[OK] code=0, spaces=" + $count)
} else {
    $logid = if ($spaces.detail) { $spaces.detail.logid } else { '' }
    Write-Output ("[FAIL] code=" + $spaces.code + " msg=" + $spaces.msg + " logid=" + $logid)
    Write-Output ("       " + (Explain ([int]$spaces.code) $spaces.msg))
}

Write-Output ''
Write-Output '--- Step 2: POST /v1/workflow/run (W2 minimal probe) ---'
if (-not $wfMatch) {
    Write-Output '[SKIP] work-flow-match-id is empty.'
    exit 1
}
$bodyObj = [ordered]@{
    workflow_id = $wfMatch
    parameters  = @{ resume_text = 'connectivity check'; jd_text = 'connectivity check' }
}
if ($appId) { $bodyObj['app_id'] = $appId }
if ($version) { $bodyObj['workflow_version'] = $version }
if ($connector) { $bodyObj['connector_id'] = $connector }
$body = ($bodyObj | ConvertTo-Json -Depth 6 -Compress)
$run = Invoke-Coze 'POST' ($baseUrl + '/v1/workflow/run') $body $Token
if ($run.code -eq 0) {
    $debug = if ($run.debug_url) { $run.debug_url } else { '' }
    Write-Output ("[OK] code=0, cost=" + $run.cost + ", debug_url=" + $debug)
} else {
    $logid = if ($run.detail) { $run.detail.logid } else { '' }
    Write-Output ("[FAIL] code=" + $run.code + " msg=" + $run.msg + " logid=" + $logid)
    Write-Output ("       " + (Explain ([int]$run.code) $run.msg))
}
