@echo off
setlocal
REM Compila e executa o mesmo conjunto de testes contra as versoes original e revisada.
REM Uso (na raiz do repositorio):  testes\executar-testes.bat
REM Codigo de saida do script: o da versao revisada (0 = todos os testes passaram).
REM As falhas da versao original sao esperadas: demonstram os defeitos do legado.
chcp 65001 > nul
cd /d "%~dp0.."
if not exist build mkdir build
if not exist evidencias mkdir evidencias
call :executar original || exit /b 2
call :executar revisado || exit /b 2
exit /b %CODIGO_REVISADO%

:executar
if exist build\%1 rmdir /s /q build\%1
mkdir build\%1
javac -encoding UTF-8 -d build\%1 %1\ProcessadorPedidos.java testes\TestesProcessadorPedidos.java
if errorlevel 1 exit /b 1
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp build\%1 TestesProcessadorPedidos %1 > evidencias\saida-testes-%1.txt
set CODIGO=%errorlevel%
>> evidencias\saida-testes-%1.txt echo Código de saída (%1): %CODIGO%
type evidencias\saida-testes-%1.txt
echo.
if "%1"=="revisado" set CODIGO_REVISADO=%CODIGO%
exit /b 0
