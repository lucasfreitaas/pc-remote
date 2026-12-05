@echo off
cd /d "%~dp0"
echo Gerando o programa. Pode levar um minuto...
set "MVN=%USERPROFILE%\tools\apache-maven-3.10.0\bin\mvn.cmd"
if exist "%MVN%" (
    call "%MVN%" -q package -DskipTests
) else (
    call mvn -q package -DskipTests
)
if errorlevel 1 (
    echo.
    echo Deu erro ao gerar o programa.
    echo Se o controle ja estiver aberto, feche pelo icone da bandeja ^(Sair^) e rode de novo.
    pause
    exit /b 1
)
set "JAVAW=javaw"
if exist "%JAVA_HOME%\bin\javaw.exe" set "JAVAW=%JAVA_HOME%\bin\javaw.exe"
start "" "%JAVAW%" -jar "target\pc-remote.jar"
echo.
echo Pronto. Procure o icone verde perto do relogio ^(talvez na setinha da bandeja^).
timeout /t 6 >nul
