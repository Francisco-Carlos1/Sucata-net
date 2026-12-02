@echo off
title SUCATA.net - Inicializador
color 0A

echo ===================================================
echo               INICIANDO SUCATA.NET
echo ===================================================
echo.

echo [1/3] Iniciando Backend (Java/Spring Boot)
echo - Uma nova janela preta abrira para o Backend.
start "SUCATA.net - BACKEND" cmd /k "title SUCATA.net - BACKEND && color 0B && echo ==== SUCATA.NET BACKEND ==== && echo Iniciando Spring Boot... && echo. && cd backend && mvnw.cmd spring-boot:run"

echo - Aguardando 12 segundos para o servidor subir...
timeout /t 12 /nobreak >nul

echo.
echo [2/3] Iniciando Frontend (Angular UI)
echo - Uma nova janela azul abrira para o Frontend.
start "SUCATA.net - FRONTEND" cmd /k "title SUCATA.net - FRONTEND && color 09 && echo ==== SUCATA.NET FRONTEND ==== && echo Compilando Angular UI... && echo. && cd frontend && npm start"

echo - Aguardando 10 segundos para compilacao inicial...
timeout /t 10 /nobreak >nul

echo.
echo [3/3] Abrindo o navegador local
start http://localhost:4200

echo.
echo ===================================================
echo O sistema SUCATA.net foi iniciado com sucesso!
echo Para acessar, va ao seu navegador em localhost:4200
echo.
echo ATENCAO:
echo Mantenha as operacoes rodando nas outras janelas.
echo Para deligar, use o script: parar-sucatanet.bat
echo ===================================================
pause
