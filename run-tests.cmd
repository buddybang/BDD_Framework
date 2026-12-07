@echo off
REM Double-click to run all tests and then open the Allure report in your browser.
REM From a command prompt you can add settings, for example:
REM    run-tests.cmd -Dcucumber.filter.tags="@smoke" -Dbrowser=edge -Denvironment=uat
cd /d "%~dp0"
call mvn clean test %*
echo.
echo Opening the report (close this window to stop it)...
call mvn -q allure:serve
