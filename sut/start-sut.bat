@echo off
REM Starts the Campus Enrollment API on http://localhost:8080
REM Needs JDK 11 or newer (check with: java -version)
cd /d "%~dp0"
java EnrollmentApi.java
pause
