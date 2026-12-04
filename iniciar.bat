@echo off
cd /d "%~dp0"
mvn -q spring-boot:run
pause
