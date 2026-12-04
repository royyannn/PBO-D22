@echo off
cd /d "%~dp0"
if not exist out mkdir out
dir /s /b src\*.java > sources.txt
javac -d out @sources.txt
del sources.txt
if "%1"=="test" (java -cp out foodrescue.test.TestRunner) else (java -cp out foodrescue.ui.ConsoleApp)
