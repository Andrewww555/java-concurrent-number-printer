@echo off
chcp 65001 >nul
echo Компилируем проект...
javac -d . src/main/java/ru/easyum/executor/*.java

echo.
echo Запускаем красивую демонстрацию...
echo ===========================================
java ru.easyum.executor.NumberPrinter

echo.
echo ===========================================
echo Демонстрация завершена!
pause