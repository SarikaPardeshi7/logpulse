param([int]$IntervalSeconds = 1)

function Get-Lag {
    $out = docker exec logpulse-kafka /opt/kafka/bin/kafka-consumer-groups.sh `
        --bootstrap-server localhost:9092 --describe --group processor-group 2>$null
    $total = 0
    $found = $false
    foreach ($line in $out) {
        $parts = $line.Trim() -split '\s+'
        if ($parts.Count -ge 6 -and $parts[1] -eq 'logs.raw' -and $parts[5] -match '^\d+$') {
            $total += [int]$parts[5]
            $found = $true
        }
    }
    if ($found) { return $total } else { return $null }
}

$clock = [System.Diagnostics.Stopwatch]::StartNew()
$previous = $null
$drainStart = $null
$startLag = 0

Write-Host "Watching consumer lag. Press Ctrl+C to stop."
while ($true) {
    $lag = Get-Lag
    $now = $clock.Elapsed.TotalSeconds
    if ($null -ne $lag) {
        Write-Host ("{0,7:N1}s   lag = {1,9:N0}" -f $now, $lag)

        # Draining starts the first time the lag goes down.
        if ($null -eq $drainStart -and $null -ne $previous -and $lag -lt $previous) {
            $drainStart = $now
            $startLag = $previous
        }
        if ($null -ne $drainStart -and $lag -eq 0) {
            $seconds = $now - $drainStart
            Write-Host ""
            Write-Host ("Drained about {0:N0} messages in {1:N1} s = {2:N0} messages/second" -f $startLag, $seconds, ($startLag / $seconds)) -ForegroundColor Green
            break
        }
        $previous = $lag
    }
    Start-Sleep -Seconds $IntervalSeconds
}
