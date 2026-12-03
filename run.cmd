@echo off
setlocal
cd /d "%~dp0"
set "JAR=target\loong-restaurant-2.0.0.jar"

if not exist "%JAR%" (
  echo Building the application, this only happens once...
  if exist "mvnw.cmd" (
    call mvnw.cmd -q -DskipTests package
  ) else (
    call mvn -q -DskipTests package
  )
  if not exist "%JAR%" (
    echo Build failed. Run "mvn clean package" to see the error.
    exit /b 1
  )
)

set "ARGS=%*"
if "%ARGS%"=="" set "ARGS=--gui"

if defined JAVA_HOME (
  "%JAVA_HOME%\bin\java.exe" -jar "%JAR%" %ARGS%
) else (
  java -jar "%JAR%" %ARGS%
)
