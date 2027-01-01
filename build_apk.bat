@echo off
title PB Wallet - Android APK Builder
color 0B
echo Starting PB Wallet APK Build...
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build_apk.ps1"
echo.
pause
