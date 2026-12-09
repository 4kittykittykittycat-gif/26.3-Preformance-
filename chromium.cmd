@echo off
rem The Chromium build CLI on Windows. Same as ./chromium: builds the tool with Gradle, then runs it.
setlocal
set "ROOT=%~dp0"
set "MODULE=build"
if "%~1"=="survey" set "MODULE=survey"
if "%~1"=="copycheck" set "MODULE=copycheck"

call "%ROOT%gradlew.bat" --quiet --console=plain -p "%ROOT%." ":tools:%MODULE%:installDist" || exit /b 1

set "CHROMIUM_BUILD_OPTS=%CHROMIUM_BUILD_OPTS% -Dchromium.cwd=%CD%"
set "CHROMIUM_SURVEY_OPTS=%CHROMIUM_SURVEY_OPTS% -Dchromium.cwd=%CD%"
set "CHROMIUM_COPYCHECK_OPTS=%CHROMIUM_COPYCHECK_OPTS% -Dchromium.cwd=%CD%"

rem The survey and copycheck take their own options; the command name isn't one of them.
if "%MODULE%"=="survey" (
  call "%ROOT%tools\survey\build\install\chromium-survey\bin\chromium-survey.bat" %2 %3 %4
) else if "%MODULE%"=="copycheck" (
  call "%ROOT%tools\copycheck\build\install\chromium-copycheck\bin\chromium-copycheck.bat" %2 %3 %4
) else (
  call "%ROOT%tools\build\build\install\chromium-build\bin\chromium-build.bat" %*
)
exit /b %ERRORLEVEL%
