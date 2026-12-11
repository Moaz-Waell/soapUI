@echo off
setlocal
REM ==================================================================
REM  Runs ALL SoapUI tests from the command line (no GUI) and builds
REM  an HTML report. Start the SUT first (sut\start-sut.bat).
REM ==================================================================

REM 1. Find SoapUI. It picks any C:\Program Files\SmartBear\SoapUI-x.y.z folder.
REM    If yours is elsewhere, set SOAPUI_HOME yourself on the next line.
if "%SOAPUI_HOME%"=="" for /d %%D in ("C:\Program Files\SmartBear\SoapUI-*") do set "SOAPUI_HOME=%%D"
set "HERE=%~dp0"

if not exist "%SOAPUI_HOME%\bin\testrunner.bat" (
  echo Could not find "%SOAPUI_HOME%\bin\testrunner.bat"
  echo Edit SOAPUI_HOME at the top of this file.
  pause
  exit /b 1
)

REM 2. Delete old reports so we only see this run
if exist "%HERE%reports" rmdir /s /q "%HERE%reports"
mkdir "%HERE%reports"

REM 3. Run every TestSuite. -r summary, -j JUnit XML, -I keep going after a failure, -f output folder
call "%SOAPUI_HOME%\bin\testrunner.bat" -r -j -I -f "%HERE%reports" "%HERE%CampusEnrollment-soapui-project.xml"

REM 4. Turn the JUnit XML into one HTML page and open it
java "%HERE%tools\JUnitToHtml.java" "%HERE%reports" "%HERE%reports\report.html"
start "" "%HERE%reports\report.html"
pause
