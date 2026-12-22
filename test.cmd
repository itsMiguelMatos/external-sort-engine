@echo off
cd /d "%~dp0"
if not exist build mkdir build
javac --release 17 -d build src\main\java\*.java src\test\java\*.java
if errorlevel 1 exit /b 1
java -cp build ExternalSortTest
exit /b %errorlevel%
