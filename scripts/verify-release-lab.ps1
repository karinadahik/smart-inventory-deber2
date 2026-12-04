param([string]$Image = 'smart-inventory-phase3-lab:local', [switch]$AdditionalChecksOnly)

$ErrorActionPreference = 'Stop'
$run = 'si-release-' + [guid]::NewGuid().ToString('N').Substring(0, 10)
$root = (Resolve-Path '.').Path
$out = Join-Path $root "target/$run"
New-Item -ItemType Directory -Path $out | Out-Null
$record = Join-Path $out 'rollback.txt'
$owned = [Collections.Generic.List[string]]::new()
$db = "$run-db"
$mq = "$run-mq"
$client = "$run-client"
$jaeger = "$run-jaeger"
$prometheus = "$run-prometheus"
$alertmanager = "$run-alertmanager"
$receiver = "$run-receiver"
$app = "$run-app"
$bad = "${run}-fault:local"
$dbSecret = [guid]::NewGuid().ToString('N')
$brokerSecret = [guid]::NewGuid().ToString('N')
$ops = [guid]::NewGuid().ToString('N')
$fulfillment = [guid]::NewGuid().ToString('N')
$purchasing = [guid]::NewGuid().ToString('N')

function Invoke-LabDocker {
    & docker @args
    if ($LASTEXITCODE) { throw "Docker failed with exit code $LASTEXITCODE" }
}

function Record([string]$message) {
    $line = "$(Get-Date -AsUTC -Format o) $message"
    Add-Content -LiteralPath $record -Value $line
    Write-Output $line
}

function Start-App([string]$candidate) {
    $envArgs = @('-e','DB_URL=jdbc:postgresql://db:5432/inventory','-e',"DB_PASSWORD=$dbSecret",
        '-e','RABBIT_HOST=mq','-e','RABBIT_USER=lab','-e',"RABBIT_PASSWORD=$brokerSecret",
        '-e',"OPS_API_KEY=$ops",'-e',"FULFILLMENT_API_KEY=$fulfillment",'-e',"PURCHASING_API_KEY=$purchasing",
        '-e','SPRING_FLYWAY_LOCATIONS=classpath:db/migration,classpath:db/lab',
        '-e','OTLP_ENDPOINT=http://jaeger:4318/v1/traces')
    Invoke-LabDocker run -d --name $app --network $run --network-alias app @envArgs $candidate | Out-Null
    $owned.Add($app)
}

function Test-Health([int]$attempts) {
    for ($i = 0; $i -lt $attempts; $i++) {
        & docker exec $client curl -fsS --max-time 2 http://app:8080/actuator/health 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { return $true }
        Start-Sleep 2
    }
    return $false
}

function Stop-App {
    Invoke-LabDocker rm -f -v $app | Out-Null
    [void]$owned.Remove($app)
}

$stableId = Invoke-LabDocker image inspect --format '{{.Id}}' $Image
Invoke-LabDocker network create $run | Out-Null
try {
    Record "Stable artifact: $stableId"
    Invoke-LabDocker run -d --name $db --network $run --network-alias db -e POSTGRES_USER=inventory -e POSTGRES_DB=inventory -e "POSTGRES_PASSWORD=$dbSecret" postgres:16 | Out-Null
    $owned.Add($db)
    Invoke-LabDocker run -d --name $mq --network $run --network-alias mq --network-alias rabbitmq -e RABBITMQ_DEFAULT_USER=lab -e "RABBITMQ_DEFAULT_PASS=$brokerSecret" rabbitmq:3.13-management | Out-Null
    $owned.Add($mq)
    Invoke-LabDocker run -d --name $jaeger --network $run --network-alias jaeger jaegertracing/jaeger:2.23.0 | Out-Null
    $owned.Add($jaeger)
    Invoke-LabDocker run -d --name $client --network $run --mount "type=bind,source=$root/scripts,target=/scripts,readonly" -e 'BASE_URL=http://app:8080' -e "OPS_KEY=$ops" -e "FULFILLMENT_KEY=$fulfillment" -e "PURCHASING_KEY=$purchasing" -e "LAB_RABBIT_KEY=$brokerSecret" alpine:3.21 sh -c 'apk add --no-cache bash curl jq >/dev/null && sleep 1800' | Out-Null
    $owned.Add($client)
    Invoke-LabDocker run -d --name $receiver --network $run --network-alias alert-receiver --mount "type=bind,source=$root/ops/alert-receiver.py,target=/lab/receiver.py,readonly" python:3.12-alpine python /lab/receiver.py | Out-Null
    $owned.Add($receiver)
    Invoke-LabDocker run -d --name $alertmanager --network $run --network-alias alertmanager --mount "type=bind,source=$root/ops/alertmanager-lab.yml,target=/etc/alertmanager/alertmanager.yml,readonly" prom/alertmanager:v0.27.0 | Out-Null
    $owned.Add($alertmanager)
    Invoke-LabDocker run -d --name $prometheus --network $run --network-alias prometheus --mount "type=bind,source=$root/ops/prometheus.yml,target=/etc/prometheus/prometheus.yml,readonly" --mount "type=bind,source=$root/ops/alerts.yml,target=/etc/prometheus/alerts.yml,readonly" prom/prometheus:v2.54.1 | Out-Null
    $owned.Add($prometheus)
    $dbReady = $false
    for ($i = 0; $i -lt 30; $i++) {
        & docker exec $db pg_isready -q -h 127.0.0.1 -U inventory
        if ($LASTEXITCODE -eq 0) { $dbReady = $true; break }
        Start-Sleep 2
    }
    if (!$dbReady) { throw 'Temporary database did not start' }
    Start-App $stableId
    if (!(Test-Health 45)) {
        Invoke-LabDocker logs --tail 40 $app
        throw 'Stable artifact failed its health check'
    }
    Record 'Stable artifact passed health'

    if (!$AdditionalChecksOnly) {
    Invoke-LabDocker exec $client sh -c 'tr -d "\r" < /scripts/sat.sh > /tmp/sat.sh && bash /tmp/sat.sh' |
        Tee-Object -FilePath (Join-Path $out 'sat.txt')
    $query = 'curl -fsS -H "X-Api-Key: $OPS_KEY" "http://app:8080/api/v1/inventory?sku=SKU-1001&location=BOD-UIO" | jq -ec "[.items[]|{lotCode,physical,reserved}] | sort_by(.lotCode)"'
    $before = Invoke-LabDocker exec $client sh -ec $query
    Record "Stock before candidate: $before"

    $logs = & docker logs $app 2>&1 | ForEach-Object { $_.ToString() }
    $allLogs = $logs -join [Environment]::NewLine
    foreach ($secret in @($ops, $fulfillment, $purchasing, $dbSecret, $brokerSecret)) {
        if ($allLogs.Contains($secret)) { throw 'A generated credential appeared in application logs' }
    }
    $structured = @($logs | Where-Object { $_ -match 'dashboard updated from stock receipt' })
    if (!$structured) { throw 'Missing structured receipt log' }
    $entry = $structured[-1] | ConvertFrom-Json
    if (!$entry.'@timestamp' -or !$entry.log.level -or !$entry.service.name -or !$entry.requestId -or
        !$entry.correlationId -or $entry.traceId -notmatch '^[0-9a-f]{32}$') {
        throw 'Structured receipt log does not contain the required fields'
    }
    $structured | Set-Content -Encoding utf8 (Join-Path $out 'structured-receipt.jsonl')
    Record 'Generated credentials absent from application logs'

    $traceparent = Invoke-LabDocker exec $db psql -XAt -U inventory -d inventory -c "select trace_context->>'traceparent' from outbox where event_type='inventory.stock-received' order by occurred_at desc limit 1"
    if ($traceparent -match '^00-([0-9a-f]{32})-') {
        $traceId = $Matches[1]
        for ($i = 0; $i -lt 15; $i++) {
            $trace = & docker exec $client curl -fsS "http://jaeger:16686/api/traces/$traceId" 2>$null
            if ($LASTEXITCODE -eq 0 -and (($trace -join '') -match 'inventory.postgresql.dashboard.receipt')) {
                $trace | Set-Content -Encoding utf8 (Join-Path $out 'jaeger-receipt.json')
                Record "Jaeger receipt trace: $traceId"
                break
            }
            Start-Sleep 2
        }
    }
    $transientFailure = @'
create sequence lab_receipt_attempt;
create function lab_retry_receipt() returns trigger language plpgsql as $$
begin
    if nextval('lab_receipt_attempt') = 1 then
        raise exception 'Disposable lab: transient write failure' using errcode = '40001';
    end if;
    return new;
end
$$;
create trigger lab_retry_receipt before insert on dashboard_receipt
    for each row execute function lab_retry_receipt();
'@
    Invoke-LabDocker exec $db psql -X -v ON_ERROR_STOP=1 -U inventory -d inventory -c $transientFailure | Out-Null
    $receiptProbe = 'jq -n --arg expiry "$(date -u -d @$(($(date +%s)+2592000)) +%F)" ''{sku:"LAB-RETRY",location:"BOD-UIO",lotCode:"R1",quantity:1,expiresOn:$expiry}'' | curl -fsS -H "X-Api-Key: $OPS_KEY" -H "Idempotency-Key: lab-transient-retry" -H "Content-Type: application/json" --data-binary @- http://app:8080/api/v1/inventory/receipts | jq -er ".receiptId"'
    $receiptId = Invoke-LabDocker exec $client sh -ec $receiptProbe
    if ($receiptId -notmatch '^[a-f0-9-]{36}$') { throw 'Retry probe did not return a receipt ID' }
    $observedRetry = $false
    for ($i = 0; $i -lt 20; $i++) {
        $sample = Invoke-LabDocker exec $client curl -fsS -G --data-urlencode 'query=smartinventory_messaging_listener_retries_total' http://prometheus:9090/api/v1/query
        $series = @(($sample | ConvertFrom-Json).data.result)
        $projected = Invoke-LabDocker exec $db psql -XAt -U inventory -d inventory -c "select count(*) from dashboard_receipt where receipt_id = '$receiptId'"
        if ($series.Count -eq 1 -and [double]$series[0].value[1] -eq 1 -and $projected -eq '1') {
            $sample | Set-Content -Encoding utf8 (Join-Path $out 'prometheus-retries.json')
            Record "Prometheus observed one real retry and dashboard applied receipt $receiptId once"
            $observedRetry = $true
            break
        }
        Start-Sleep 2
    }
    if (!$observedRetry) { throw 'Prometheus did not observe the retry and recovered receipt' }

    $probe = 'jq -n ''{properties:{message_id:"lab-alert-probe"},routing_key:"dashboard.q",payload:"diagnostic fixture",payload_encoding:"string"}'' | curl -fsS -u "lab:$LAB_RABBIT_KEY" -H "Content-Type: application/json" --data-binary @- http://mq:15672/api/exchanges/%2F/amq.default/publish | jq -e ".routed == true"'
    Invoke-LabDocker exec $client sh -ec $probe | Out-Null
    $observed = @()
    for ($i = 0; $i -lt 65; $i++) {
        $observed = @(& docker logs $receiver 2>&1 | ForEach-Object { $_.ToString() } |
            Where-Object { $_ -match '^\{"alertname": "DeadLetterQueueNotEmpty"' })
        if ($observed.Count) { break }
        Start-Sleep 2
    }
    if ($observed.Count) {
        $observed | Set-Content -Encoding utf8 (Join-Path $out 'alert-delivery-real-dlq.jsonl')
        Record 'Prometheus DLQ alert reached the local receiver before synthetic tests'
    } else {
        Record 'DLQ alert delivery not observed within the test window'
    }
    Invoke-LabDocker exec $client curl -fsS http://prometheus:9090/api/v1/alerts |
        Set-Content -Encoding utf8 (Join-Path $out 'prometheus-active-alerts.json')
    Invoke-LabDocker exec $client curl -fsS -G --data-urlencode 'query=rabbitmq_detailed_queue_messages{queue="inventory.dlq"}' http://prometheus:9090/api/v1/query |
        Set-Content -Encoding utf8 (Join-Path $out 'prometheus-dlq.json')

    Invoke-LabDocker exec $client sh -ec 'for i in $(seq 1 40); do curl -sS -o /dev/null -w "%{http_code}\n" -H "X-Api-Key: $OPS_KEY" http://app:8080/api/v1/inventory; done' |
        Set-Content -Encoding utf8 (Join-Path $out 'http-status-sample.txt')
    Invoke-LabDocker exec $client curl -fsS http://app:8080/actuator/prometheus |
        Set-Content -Encoding utf8 (Join-Path $out 'application-metrics.txt')
    Invoke-LabDocker exec $client curl -fsS http://prometheus:9090/api/v1/targets |
        Set-Content -Encoding utf8 (Join-Path $out 'prometheus-targets.json')
    & docker run --rm --entrypoint /bin/promtool --mount "type=bind,source=$root/ops,target=/etc/prometheus,readonly" prom/prometheus:v2.54.1 test rules /etc/prometheus/alerts.test.yml |
        Tee-Object -FilePath (Join-Path $out 'promtool.txt')
    Record "Promtool rule test exit code: $LASTEXITCODE"

    # This checks routing and delivery, separately from Prometheus rule evaluation.
    $alertNames = @('HighErrorRate','HighP95Latency','ConsumerQueueAging','DeadLetterQueueNotEmpty','PipelineFailure')
    $alerts = @($alertNames | ForEach-Object { @{labels=@{alertname=$_; source='synthetic-transport-lab'}} })
    $alertJson = ConvertTo-Json -InputObject $alerts -Compress -Depth 5
    $alertJson | & docker exec -i $client curl -fsS -H 'Content-Type: application/json' --data-binary '@-' http://alertmanager:9093/api/v2/alerts
    if ($LASTEXITCODE) { throw 'Alertmanager rejected synthetic alerts' }
    $received = @()
    for ($i = 0; $i -lt 15; $i++) {
        $received = @(& docker logs $receiver 2>&1 | ForEach-Object { $_.ToString() } |
            Where-Object { $_ -match '^\{"alertname"' -and $_ -match 'synthetic-transport-lab' })
        if (@($alertNames | Where-Object { ($received -join '') -notmatch $_ }).Count -eq 0) { break }
        Start-Sleep 2
    }
    if (@($alertNames | Where-Object { ($received -join '') -notmatch $_ }).Count -ne 0) {
        throw 'Local receiver did not receive all synthetic alerts'
    }
    $received | Set-Content -Encoding utf8 (Join-Path $out 'alert-delivery-synthetic.jsonl')

    & docker run --rm --network $run -v "${out}:/zap/wrk:rw" ghcr.io/zaproxy/zaproxy:stable zap-api-scan.py -t http://app:8080/contracts/openapi.yaml -f openapi -S -s -r zap.html -J zap.json |
        Tee-Object -FilePath (Join-Path $out 'zap-console.txt')
    Record "ZAP passive exit code: $LASTEXITCODE"

    $context = Join-Path $out 'fault-image'
    New-Item -ItemType Directory -Path $context | Out-Null
    @("FROM $Image", 'ENTRYPOINT ["/bin/sh","-c","sleep 300"]') |
        Set-Content -Encoding ascii (Join-Path $context 'Dockerfile')
    Invoke-LabDocker build -t $bad $context | Out-Null
    $badId = Invoke-LabDocker image inspect --format '{{.Id}}' $bad
    if ($stableId -eq $badId) { throw 'Fault image did not change' }
    Stop-App
    Start-App $badId
    if (Test-Health 3) { throw 'Defective artifact unexpectedly passed health' }
    Record "Promotion blocked by HTTP health check: $badId"
    Stop-App
    Start-App $stableId
    if (!(Test-Health 30)) { throw 'Rollback target failed health' }
    $runningId = Invoke-LabDocker inspect --format '{{.Image}}' $app
    if ($runningId -ne $stableId) { throw 'Running image differs from the rollback target' }
    $after = Invoke-LabDocker exec $client sh -ec $query
    if ($after -cne $before) { throw 'Stock changed across rollback' }
    Record "Stable artifact restored: $runningId"
    Record "Stock after rollback: $after"
    Record 'PASS: stable image, health and stock verified after rollback'

    $loadScript = Join-Path $root 'perf/reserve.js'
    Invoke-LabDocker run --rm --network $run -e 'BASE_URL=http://app:8080' -e "RUN_ID=$run" -e DISPOSABLE_LAB=yes -e "OPS_KEY=$ops" -e "FULFILLMENT_KEY=$fulfillment" --mount "type=bind,source=$loadScript,target=/lab/reserve.js,readonly" --mount "type=bind,source=$out,target=/reports" grafana/k6:0.54.0 run --summary-export=/reports/k6.json /lab/reserve.js |
        Tee-Object -FilePath (Join-Path $out 'k6-console.txt')
    }

    # Run safe DAST against the read-only inventory operation from the served contract.
    # Count observed 200 responses during the scan to verify credential injection.
    $metric = 'curl -fsSG --data-urlencode tag=uri:/api/v1/inventory --data-urlencode tag=status:200 http://app:8080/actuator/metrics/http.server.requests | jq -er ''.measurements[]|select(.statistic=="COUNT").value'''
    $observedBefore = & docker exec $client sh -ec $metric 2>$null
    $countBefore = if ($LASTEXITCODE -eq 0) { [double]$observedBefore } else { 0 }
    $fixture = 'curl -fsS http://app:8080/contracts/openapi.yaml | tr -d "\r" | sed -n ''1,/^  \/api\/v1\/inventory\/receipts:/p'' | sed ''$d;s@  - url: /$@  - url: http://app:8080@'' > /tmp/zap-read.yaml; curl -fsS http://app:8080/contracts/openapi.yaml | sed -n ''/^components:/,$p'' >> /tmp/zap-read.yaml'
    Invoke-LabDocker exec $client sh -ec $fixture
    Invoke-LabDocker cp "${client}:/tmp/zap-read.yaml" (Join-Path $out 'zap-read.yaml')
    $zapResult = & docker run --rm --network $run -e ZAP_AUTH_HEADER=X-Api-Key -e "ZAP_AUTH_HEADER_VALUE=$ops" -e ZAP_AUTH_HEADER_SITE=app -v "${out}:/zap/wrk:rw" ghcr.io/zaproxy/zaproxy:stable zap-api-scan.py -t /zap/wrk/zap-read.yaml -f openapi -S -s 2>&1
    $zapStatus = $LASTEXITCODE
    if (($zapResult -join '').Contains($ops)) { throw 'An ephemeral key was present in the scanner output' }
    $zapResult | Set-Content -Encoding utf8 (Join-Path $out 'zap-auth-console.txt')
    if ($zapStatus -notin @(0, 1, 2)) { throw "ZAP could not complete the safe scan: $zapStatus" }
    $direct = Invoke-LabDocker exec $client curl -sS -o /dev/null -w '%{http_code}' http://app:8080/api/v1/inventory
    $countAfter = [double](Invoke-LabDocker exec $client sh -ec $metric)
    if ($direct -ne '401' -or $countAfter -le $countBefore) { throw 'ZAP did not receive an authenticated inventory response' }
    Record "Authenticated passive ZAP inventory GET: direct=$direct new_successes=$($countAfter - $countBefore) exit=$zapStatus"

    Stop-App
    $ageProbe = 'jq -n --argjson time "$(date +%s)" ''{properties:{message_id:"lab-queue-aging",timestamp:$time},routing_key:"dashboard.q",payload:"disposable aging fixture",payload_encoding:"string"}'' | curl -fsS -u "lab:$LAB_RABBIT_KEY" -H "Content-Type: application/json" --data-binary @- http://mq:15672/api/exchanges/%2F/amq.default/publish | jq -e ".routed == true"'
    Invoke-LabDocker exec $client sh -ec $ageProbe | Out-Null
    $aging = @()
    for ($i = 0; $i -lt 235; $i++) {
        $aging = @(& docker logs $receiver 2>&1 | ForEach-Object { $_.ToString() } |
            Where-Object { $_ -match '^\{"alertname": "ConsumerQueueAging"' -and $_ -match '"source": "prometheus"' })
        if ($aging.Count) { break }
        Start-Sleep 2
    }
    if (!$aging.Count) { throw 'Real queue aging alert did not reach the receiver' }
    $aging | Set-Content -Encoding utf8 (Join-Path $out 'alert-delivery-real-aging.jsonl')
    Invoke-LabDocker exec $client curl -fsS -G --data-urlencode 'query=time()-rabbitmq_detailed_queue_head_message_timestamp{queue="dashboard.q"}' http://prometheus:9090/api/v1/query |
        Set-Content -Encoding utf8 (Join-Path $out 'prometheus-queue-age.json')
    Record 'Prometheus queue aging alert reached the local receiver'
} finally {
    if ($owned.Count) { & docker rm -f -v @owned | Out-Null }
    & docker network rm $run | Out-Null
    Write-Output "Reports: $out"
}
