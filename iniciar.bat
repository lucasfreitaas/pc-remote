@echo off
cd /d "%~dp0"
set "MVN=%USERPROFILE%\tools\apache-maven-3.10.0\bin\mvn.cmd"
if exist "%MVN%" (
    call "%MVN%" spring-boot:run
) else (
    call mvn spring-boot:run
)
pause
