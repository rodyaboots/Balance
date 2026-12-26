# Balance / Баланс

Android app for headphone stereo balance and volume. / Приложение для настройки стереобаланса и громкости наушников.

**Version / Версия:** 1.2.3 · Android 9+ · English / Русский (RU/EN)

## English

- Adjust the left and right channels independently using the built-in test sound or a local audio file.
- The master volume slider (50–300%, default 100%) applies a common amplitude multiplier (50% = half amplitude), without changing the saved individual settings. It respects the louder channel's headroom to preserve stereo balance.
- Enable **Other apps** for compatible players. If Global mix does not work, try Per player and reopen the player.
- Bluetooth and wired headphone profiles remember both channels, master volume, switches and audio mode. Tap the headphone card to view saved profiles.

### Boost and safety

Lower the phone volume first. Applied gain is capped at 100% unless **Boost up to 300%** is enabled and authorized. The combined master and channel adjustment is never above 300% per channel (up to 3× signal amplitude). Saved slider values may be higher than the levels currently applied.

After reconnecting or restarting, confirm saved boost using the message under the switch. A unique Bluetooth address allows optional automatic restoration after explicit consent. Wired and unidentifiable devices always require fresh confirmation. Turning boost off caps saved channel and master settings at 100% and revokes automatic restoration; **Reset** returns all three sliders to 100%. High volume can damage hearing.

### Compatibility

Bluetooth, 3.5 mm and USB headphones/DACs need a confirmed media route. Analog headphones share one port profile; devices with hidden addresses may share a name-based profile, and unidentifiable devices get temporary settings. Android 13+ checks the active media output; Android 9–12 verifies the selected system route. If the route is unknown or ambiguous, the external effect and gain above 100% stay off.

The Other apps effect depends on Android and the player. Global mix can affect other sounds and is not hardware-isolated. Calls are not supported. Changing the output stops the effect; the saved preference is restored when Balance is open and detects the headphones. Tap Stop in the notification to switch it off for that pair.

## Русский

- Настройте левый и правый каналы отдельно с помощью тестового звука или локального аудиофайла.
- Ползунок общей громкости (50–300%, по умолчанию 100%) масштабирует амплитуду обоих каналов (50% = половина амплитуды), не меняя их сохранённых настроек. Он учитывает запас более громкого канала, сохраняя стереобаланс.
- Включите **«Другие приложения»** для совместимых плееров. Если «Общий звук» не работает, попробуйте «По плеерам» и перезапустите плеер.
- Профили Bluetooth- и проводных наушников запоминают оба канала, общую громкость, переключатели и режим обработки. Нажмите карточку наушников для просмотра профилей.

### Усиление и безопасность

Сначала убавьте громкость телефона. Без включённого и подтверждённого **«Усиления до 300%»** применяемый уровень ограничен 100%. Совместная настройка общей громкости и каналов не может превысить 300% на канал (до трёх раз по амплитуде сигнала). Сохранённые значения на ползунках могут быть выше фактически применяемых.

После переподключения или нового запуска подтвердите усиление через надпись под переключателем. Для наушников с уникальным Bluetooth-адресом можно отдельно разрешить автоматическое восстановление. Проводные и неопознаваемые устройства требуют нового подтверждения. Выключение усиления ограничивает сохранённые значения каналов и общей громкости до 100% и отменяет автовосстановление; **«Сбросить»** возвращает все три ползунка к 100%. Высокая громкость может повредить слух.

### Совместимость

Bluetooth, 3,5 мм и USB-наушники/ЦАП требуют подтверждённого маршрута мультимедиа. Аналоговые наушники используют общий профиль разъёма; гарнитуры со скрытыми адресами могут использовать один профиль имени, а неопознаваемые устройства — временный профиль. Android 13+ проверяет активный аудиовыход, Android 9–12 — выбранный системный маршрут. При неизвестном или неоднозначном маршруте эффект для других приложений и усиление выше 100% недоступны.

Работа эффекта «Другие приложения» зависит от Android и плеера. Общий эффект может менять другие звуки и не гарантирует аппаратную изоляцию. Звонки не поддерживаются. При смене выхода эффект останавливается; при открытом приложении сохранённое предпочтение восстанавливается после распознавания наушников. Кнопка «Стоп» в уведомлении выключает его для текущей пары.

## Build / Сборка

Linux · Bash · JDK 17/21 · zip · openssl · Android SDK Platform 35 · Build Tools 35.0.0

```bash
export ANDROID_HOME=/path/to/android-sdk
bash ./build-apk.sh
```

Output / Результат: `out/Balance.apk`. Optional overrides: `ECJ` (path to ecj-3.40.0.jar), `ANDROID_JAR`, `BUILD_TOOLS`.

Keep the signing key and password private. Set `KEYSTORE` and `KEY_PASS` to reuse your key; otherwise the script creates a local key under `out`. A self-built APK cannot update an official release signed with a different key.

Храните ключ подписи и пароль в закрытом месте. Для повторной подписи задайте `KEYSTORE` и `KEY_PASS`; иначе скрипт создаст локальный ключ в `out`. Сборка с другой подписью не может обновить установленный официальный APK.

## Tests / Проверка

```bash
mkdir -p out/test
javac -d out/test tests/CheckLevels.java tests/CheckProfiles.java app/src/main/java/ru/stereobalance/app/Levels.java app/src/main/java/ru/stereobalance/app/Profile.java
java -cp out/test ru.stereobalance.app.CheckLevels
java -cp out/test ru.stereobalance.app.CheckProfiles
```
