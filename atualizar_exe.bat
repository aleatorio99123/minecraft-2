@echo off
echo Atualizando Minecraft 2.exe...
rmdir /s /q build input "Minecraft 2" 2>nul

mkdir build
javac -encoding UTF-8 -d build files\*.java
if %errorlevel% neq 0 (
    echo ERRO DE COMPILACAO! Verifique seu codigo.
    pause
    exit /b
)

jar --create --file Minecraft2.jar --main-class Minecraft -C build .
mkdir input\assets
copy Minecraft2.jar input\ >nul
copy assets\* input\assets\ >nul

jpackage --type app-image --name "Minecraft 2" --input input --main-jar Minecraft2.jar --main-class Minecraft --icon assets\icone.ico --app-version 1.0

rmdir /s /q build input 2>nul
del Minecraft2.jar 2>nul
echo Pronto! Minecraft 2.exe atualizado com sucesso!
pause
