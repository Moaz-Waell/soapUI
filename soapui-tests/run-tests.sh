#!/usr/bin/env bash
# Runs all SoapUI tests from the command line and builds an HTML report.
# Start the SUT first (sut/start-sut.sh).
SOAPUI_HOME="${SOAPUI_HOME:-$HOME/SmartBear/SoapUI-5.10.0}"
HERE="$(cd "$(dirname "$0")" && pwd)"
rm -rf "$HERE/reports" && mkdir -p "$HERE/reports"
"$SOAPUI_HOME/bin/testrunner.sh" -r -j -I -f "$HERE/reports" "$HERE/CampusEnrollment-soapui-project.xml"
java "$HERE/tools/JUnitToHtml.java" "$HERE/reports" "$HERE/reports/report.html"
echo "Open $HERE/reports/report.html in your browser"
