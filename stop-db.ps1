$pgBin = "C:\Program Files\PostgreSQL\17\bin"
$dataDir = Join-Path $PSScriptRoot ".pgdata"
& (Join-Path $pgBin "pg_ctl.exe") -D $dataDir stop
