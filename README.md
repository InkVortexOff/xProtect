# xProtect

[![Paper](https://img.shields.io/badge/Paper-1.16-2f6fb3?style=flat-square)](https://papermc.io/)
![Minecraft](https://img.shields.io/badge/Minecraft-1.16-3fa34d?style=flat-square)
![Java](https://img.shields.io/badge/Java-1.8-orange?style=flat-square)
![Version](https://img.shields.io/badge/version-1.2.0-blue?style=flat-square)

xProtect

[Скачать последний релиз](https://github.com/InkVortexOff/xProtect/releases/latest) · [Все релизы](https://github.com/InkVortexOff/xProtect/releases) · [Сообщить о проблеме](https://github.com/InkVortexOff/xProtect/issues)

## Возможности

- Команда `/pas` — Ввод админского пин-кода
- Команда `/admins-online` — Список администраторов онлайн
- Команда `/admins-logs` — История успешных входов админов
- Гибкая конфигурация (`config.yml`): разделы `prefix`, `admins`, `messages`, `max_attempts`, `ban_duration_minutes`, `effects`.

## Команды

| Команда | Описание |
| --- | --- |
| `/pas` | Ввод админского пин-кода |
| `/admins-online` | Список администраторов онлайн |
| `/admins-logs` | История успешных входов админов |

## Права

| Право | Назначение |
| --- | --- |
| `adminprotect.pas` | Разрешает использовать /pas (ввод пин-кода) |
| `adminprotect.adminsonline` | Разрешает использовать /admins-online |
| `adminprotect.adminslogs` | Разрешает использовать /admins-logs |

## Установка

1. Скачайте `xProtect-1.2.0.jar` со страницы релизов.
2. Положите jar в папку `plugins/` сервера Paper.
3. Запустите сервер — конфигурация появится в `plugins/xProtect/config.yml`.

## Сборка из исходников

```bash
mvn clean package
```

## Автор

Разработано студией **InkVortexOff**.

## Лицензия

MIT — см. файл [LICENSE](LICENSE).
