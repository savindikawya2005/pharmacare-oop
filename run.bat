@echo off
if not exist build mkdir build

echo Compiling Java files...
javac -d build -cp "lib\*" src\pharmacy\Main.java src\pharmacy\db\*.java src\pharmacy\error\*.java src\pharmacy\model\*.java src\pharmacy\auth\*.java src\pharmacy\inventory\*.java src\pharmacy\prescription\*.java src\pharmacy\supplier\*.java src\pharmacy\reports\*.java src\pharmacy\ui\*.java
if errorlevel 1 (
    echo Compilation failed.
    pause
    exit /b 1
)

echo Starting Pharmacy Management System...
java -cp "build;lib\*" pharmacy.Main
