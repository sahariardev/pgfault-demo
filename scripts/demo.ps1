# End-to-end demo: proves the correct transaction rolls back and the wrong one leaks an orphan order.
# Prerequisites: docker compose up -d, and the Spring Boot app running on http://localhost:8080
$ErrorActionPreference = "Stop"

$app = "http://localhost:8080"
$pgfault = "http://localhost:6433"
$headers = @{ Authorization = "Bearer demo-token" }
$rule = Get-Content (Join-Path $PSScriptRoot "..\pgfault\drop-payment-insert.json") -Raw

function Invoke-Api {
    param([string]$Method, [string]$Uri, [string]$Body)
    try {
        $params = @{ Method = $Method; Uri = $Uri; UseBasicParsing = $true }
        if ($Body) { $params.ContentType = "application/json"; $params.Body = $Body }
        $response = Invoke-WebRequest @params
        return [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $response.Content }
    } catch {
        $resp = $_.Exception.Response
        if ($resp) {
            $reader = New-Object System.IO.StreamReader($resp.GetResponseStream())
            return [pscustomobject]@{ Status = [int]$resp.StatusCode; Body = $reader.ReadToEnd() }
        }
        throw
    }
}

Write-Host "1) Reset tables and remove any old rule"
Invoke-WebRequest -Method Delete -Uri "$pgfault/v1/rules/drop-payment-insert" -Headers $headers -UseBasicParsing -ErrorAction SilentlyContinue | Out-Null
Invoke-WebRequest -Method Delete -Uri "$app/api/state" -UseBasicParsing | Out-Null

Write-Host "2) Baseline (no fault): correct and wrong both succeed"
Invoke-WebRequest -Method Post -Uri "$app/api/checkout/correct?customerId=baseline-correct&amount=10.00" -UseBasicParsing | Out-Null
Invoke-WebRequest -Method Post -Uri "$app/api/checkout/wrong?customerId=baseline-wrong&amount=10.00" -UseBasicParsing | Out-Null
(Invoke-WebRequest -Uri "$app/api/state" -UseBasicParsing).Content
Invoke-WebRequest -Method Delete -Uri "$app/api/state" -UseBasicParsing | Out-Null

Write-Host "`n3) Install pgFault rule: drop INSERT INTO payments"
Invoke-WebRequest -Method Post -Uri "$pgfault/v1/rules" -Headers $headers -ContentType "application/json" -Body $rule -UseBasicParsing | Out-Null

Write-Host "`n4) CORRECT flow (single @Transactional) under fault"
$r1 = Invoke-Api -Method Post -Uri "$app/api/checkout/correct?customerId=alice&amount=100.00"
Write-Host "HTTP $($r1.Status): $($r1.Body)"
Write-Host "DB state after correct flow:"
(Invoke-WebRequest -Uri "$app/api/state" -UseBasicParsing).Content

Write-Host "`n5) WRONG flow (self-invoked @Transactional) under fault"
$r2 = Invoke-Api -Method Post -Uri "$app/api/checkout/wrong?customerId=bob&amount=50.00"
Write-Host "HTTP $($r2.Status): $($r2.Body)"
Write-Host "DB state after wrong flow:"
(Invoke-WebRequest -Uri "$app/api/state" -UseBasicParsing).Content

Write-Host "`n6) pgFault decisions"
(Invoke-WebRequest -Uri "$pgfault/v1/decisions" -Headers $headers -UseBasicParsing).Content
