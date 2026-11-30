@echo off
rem Portable launcher for @@NAME@@: loads app.env, then starts the bundled runtime.
setlocal EnableDelayedExpansion

cd /d "%~dp0"

if exist "app.env" (
  for /f "usebackq eol=# tokens=1* delims==" %%A in ("app.env") do (
    set "VALUE=%%B"
    if defined VALUE (
      if "!VALUE:~0,1!"=="^"" if "!VALUE:~-1!"=="^"" set "VALUE=!VALUE:~1,-1!"
    )
    set "%%A=!VALUE!"
  )
)

"%~dp0@@LAUNCH_PATH@@" %*
exit /b %ERRORLEVEL%
