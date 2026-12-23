@echo off
rem The Eaglercraft build CLI on Windows. Same as ./eaglercraft: builds the tool with Gradle, then runs it.
setlocal
set "ROOT=%~dp0"
set "MODULE=build"
if "%~1"=="survey" set "MODULE=survey"
if "%~1"=="copycheck" set "MODULE=copycheck"

call "%ROOT%gradlew.bat" --quiet --console=plain -p "%ROOT%." ":tools:%MODULE%:installDist" || exit /b 1

set "EAGLERCRAFT_BUILD_OPTS=%EAGLERCRAFT_BUILD_OPTS% -Deaglercraft.cwd=%CD%"
set "EAGLERCRAFT_SURVEY_OPTS=%EAGLERCRAFT_SURVEY_OPTS% -Deaglercraft.cwd=%CD%"
set "EAGLERCRAFT_COPYCHECK_OPTS=%EAGLERCRAFT_COPYCHECK_OPTS% -Deaglercraft.cwd=%CD%"

rem The survey and copycheck take their own options; the command name isn't one of them.
if "%MODULE%"=="survey" (
  call "%ROOT%tools\survey\build\install\eaglercraft-survey\bin\eaglercraft-survey.bat" %2 %3 %4
) else if "%MODULE%"=="copycheck" (
  call "%ROOT%tools\copycheck\build\install\eaglercraft-copycheck\bin\eaglercraft-copycheck.bat" %2 %3 %4
) else (
  call "%ROOT%tools\build\build\install\eaglercraft-build\bin\eaglercraft-build.bat" %*
)
exit /b %ERRORLEVEL%
