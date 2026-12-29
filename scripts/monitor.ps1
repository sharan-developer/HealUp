# Run from the HealUp root with .\scripts\monitor.ps1. Ctrl+C stops this view only.
param(
  [int]$FrontendPort = 5174,
  [int]$BackendPort = 8080,
  [int]$MySqlPort = 3306,
  [switch]$Once
)
$services = [ordered]@{ Backend = $BackendPort; MySQL = $MySqlPort; Vite = $FrontendPort }
function Get-HealUpSample {
  $listeners = @{}
  foreach ($line in netstat.exe -ano) {
    if ($line -match '^\s*TCP\s+\S+:(\d+)\s+\S+\s+LISTENING\s+(\d+)') {
      $listeners[[int]$Matches[1]] = [int]$Matches[2]
    }
  }
  $sample = @{}
  foreach ($port in $services.Values) {
    if ($listeners.ContainsKey($port)) {
      $proc = Get-Process -Id $listeners[$port] -ErrorAction SilentlyContinue
      if ($proc) {
        $sample[$port] = @{ Id=$proc.Id; Name=$proc.ProcessName; Cpu=$proc.CPU; Bytes=$proc.WorkingSet64 }
      }
    }
  }
  return $sample
}
$previous = Get-HealUpSample
$timer = [Diagnostics.Stopwatch]::StartNew()
do {
  Start-Sleep -Seconds 2
  $sample = Get-HealUpSample
  $seconds = $timer.Elapsed.TotalSeconds
  $timer.Restart()
  $rows = foreach ($service in $services.Keys) {
    $port = $services[$service]
    $current = $sample[$port]
    $last = $previous[$port]
    $cpu = if ($current -and $last -and $current.Id -eq $last.Id) {
      [math]::Round(100 * ($current.Cpu - $last.Cpu) / $seconds / [Environment]::ProcessorCount, 2)
    }
    [pscustomobject]@{
      Service=$service; Port=$port
      Process=if ($current) { $current.Name } else { 'No listener' }
      PID=$current.Id; 'CPU %'=$cpu
      'Memory MiB'=if ($current) { [math]::Round($current.Bytes / 1MB, 1) }
    }
  }
  if (!$Once) { Clear-Host }
  $rows | Format-Table -AutoSize
  $previous = $sample
} until ($Once)
