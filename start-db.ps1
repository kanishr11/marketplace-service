$pgBin = "C:\Program Files\PostgreSQL\17\bin"
$dataDir = Join-Path $PSScriptRoot ".pgdata"
$logFile = Join-Path $dataDir "postgres.log"
& (Join-Path $pgBin "pg_ctl.exe") -D $dataDir -l $logFile start
