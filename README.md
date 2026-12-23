# PlaneVisuals (Fabric 1.21.4)
Меню: правый Shift.

## Сборка без установки программ
1. Создай репозиторий на github.com и загрузи содержимое этой папки (включая .github).
2. Вкладка Actions → build → дождись зелёной галочки → скачай artifact planevisuals.
3. Из архива возьми .jar (не sources) и положи в .minecraft/mods вместе с Fabric API для 1.21.4.

## Сборка на ПК
Нужны JDK 21 и Gradle 8.12: `gradle build`, результат в build/libs.

## Лаунчер
Actions → artifact PlaneLauncher → PlaneLauncher.exe. Положи рядом planevisuals-1.0.0.jar, нажми «Установить».
Нужен официальный Minecraft Launcher (запущенный хотя бы раз).
