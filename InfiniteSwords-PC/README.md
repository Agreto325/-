# INFINITE SWORDS 3D — PC / Rust

Отдельная нативная Windows-версия Android-игры. Исходная Kotlin-версия и её сборка APK не изменяются.

## Сборка
- Rust stable
- Windows 10/11 x64

```powershell
cargo build --release
```

Исполняемый файл: `target/release/infinite-swords-3d.exe`.

## Перенос
Игровая логика и баланс переносятся в Rust; графика ПК использует Macroquad, 3D-сцена — процедурные модели. Прогресс ПК хранится отдельно от Android-версии в локальном каталоге пользователя.
