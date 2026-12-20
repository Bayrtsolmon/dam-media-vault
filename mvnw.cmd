@REM Minimal Maven Wrapper for Windows (script-only). Downloads Maven once into %USERPROFILE%\.m2\wrapper.
@echo off
setlocal
set "BASEDIR=%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$p = Get-Content '%BASEDIR%.mvn\wrapper\maven-wrapper.properties' | Where-Object { $_ -like 'distributionUrl=*' };" ^
  "$url = $p.Substring(16).Trim(); $name = [IO.Path]::GetFileNameWithoutExtension($url) -replace '-bin$','';" ^
  "$dir = Join-Path $env:USERPROFILE ('.m2\wrapper\dists\' + $name);" ^
  "if (-not (Test-Path (Join-Path $dir ($name + '\bin\mvn.cmd')))) { New-Item -ItemType Directory -Force $dir | Out-Null;" ^
  "  Write-Host ('Downloading ' + $url); Invoke-WebRequest $url -OutFile (Join-Path $dir 'maven.zip');" ^
  "  Expand-Archive -Force (Join-Path $dir 'maven.zip') $dir; Remove-Item (Join-Path $dir 'maven.zip') };" ^
  "Set-Content -Path (Join-Path $env:TEMP 'mvnw-home.txt') -Value (Join-Path $dir $name)"
if errorlevel 1 exit /b 1
set /p MVN_HOME=<"%TEMP%\mvnw-home.txt"
cd /d "%BASEDIR%"
call "%MVN_HOME%\bin\mvn.cmd" %*
