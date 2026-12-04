
@echo off
chcp 65001 > nul
cd /d "%~dp0"

if not exist out mkdir out

powershell -NoProfile -ExecutionPolicy Bypass -Command "$files = Get-ChildItem -Path '.\src' -Filter '*.java' -Recurse | ForEach-Object { $_.FullName }; if ($files.Count -eq 0) { Write-Host 'Aucun fichier Java trouve'; exit 1 }; & javac -encoding UTF-8 -d '.\out' $files; exit $LASTEXITCODE"

if errorlevel 1 (
    echo Erreur de compilation !
    pause
    exit /b 1
)

java -cp out com.stampd.Main 8080
pause
