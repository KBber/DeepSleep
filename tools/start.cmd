@echo off
setlocal
pushd "%~dp0.." || exit /b 1
if not exist "gradlew.bat" exit /b 2
call gradlew.bat testDebugUnitTest assembleDebug || exit /b 1
popd
exit /b 0
