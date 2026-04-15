@echo off
title SUCATA.net - Parando
color 0C

echo ===================================================
echo               PARANDO SUCATA.NET
echo ===================================================
echo.

echo 1. Fechando as janelas dos servicos...
taskkill /FI "WINDOWTITLE eq SUCATA.net - BACKEND*" /T /F >nul 2>&1
taskkill /FI "WINDOWTITLE eq SUCATA.net - FRONTEND*" /T /F >nul 2>&1

echo.
echo 2. Forcando fechamento da porta 8080 (Backend)...
for /f "tokens=5" %%a in ('netstat -aon ^| find ":8080" ^| find "LISTENING"') do taskkill /f /pid %%a >nul 2>&1

echo.
echo 3. Forcando fechamento da porta 4200 (Frontend)...
for /f "tokens=5" %%a in ('netstat -aon ^| find ":4200" ^| find "LISTENING"') do taskkill /f /pid %%a >nul 2>&1

echo.
echo ===================================================
echo Sistema totalmente desligado! Todos os processos 
echo e conexoes foram finalizados com seguranca.
echo ===================================================
pause
