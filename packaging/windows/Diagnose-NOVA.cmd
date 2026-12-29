@echo off
chcp 65001 >nul
cd /d "%~dp0"
"%~dp0runtime\bin\java.exe" -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Ho_Chi_Minh -Dnova.packaged=true -cp "%~dp0app\nova-smart-1.1.0.jar;%~dp0app\*" com.nova.smart.Launcher
pause
