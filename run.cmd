@echo off
setlocal
cd /d "%~dp0"
if defined JAVA_HOME (
  "%JAVA_HOME%\bin\java.exe" -jar "dist\loong-restaurant-1.0.2.jar" %*
) else (
  java -jar "dist\loong-restaurant-1.0.2.jar" %*
)
