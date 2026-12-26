# Balance / Баланс

**English.** If one side of your headphones sounds louder, play the built-in test sound in both channels and lower the louder side until the sound is centered. Balance 1.2 remembers your settings for each pair of Bluetooth headphones it can identify. It runs on Android 9 and later without changing your headphones’ firmware.

**Русский.** Если один наушник звучит громче другого, включите тестовый звук в обоих каналах и убавьте более громкий, пока звук не окажется по центру. «Баланс» 1.2 запоминает настройки отдельно для каждой пары Bluetooth-наушников, которую может распознать. Приложение работает на Android 9 и новее и не меняет прошивку наушников.

## Профили наушников

Подключите наушники, выберите их для мультимедиа и откройте «Баланс». Профиль создаётся автоматически: приложение запоминает уровни левого и правого каналов, переключатели «Другие приложения» и «Усиление до 300%», а также выбранный режим («Общий звук» или «По плеерам»). Нажимать «Сохранить» не нужно. Когда приложение снова распознает эти наушники, оно выберет их профиль. Настройки других распознаваемых пар при этом не меняются.

Сохранённое положение переключателя усиления восстанавливается, но не разрешает автоматически усиливать звук. После переподключения или нового запуска уровни ограничены 100%, даже если переключатель включён. Сначала убавьте громкость телефона, затем нажмите надпись «Пока не выше 100%» под переключателем и подтвердите возвращение усиления. Если не подтверждать усиление, сохранённые значения выше 100% останутся в профиле на будущее. Ручное выключение усиления возвращает усиленные каналы к 100% и запоминает это изменение. Кнопка «Сбросить» возвращает оба канала к 100% и отключает усиление.

Если «Другие приложения» были включены для этой пары, при открытом экране «Баланс» попробует восстановить действие эффекта. При смене выхода эффект автоматически останавливается, но положение переключателя сохраняется. Кнопка «Стоп» в уведомлении, наоборот, выключает «Другие приложения» только для текущей пары.

На телефоне экран приложения остаётся вертикальным, даже если повернуть телефон набок или вверх ногами. На некоторых планшетах и складных устройствах Android управляет ориентацией окна самостоятельно.

## Язык

Нажмите RU или EN вверху экрана и выберите «Русский», «English» либо «Как в системе». В Android 13 и новее доступен также системный выбор языка приложения. На Android 9–12 язык сохраняется в приложении. Если язык устройства не поддерживается, по умолчанию используется английский.

## Настройка

1. Подключите наушники и выберите их для мультимедиа. В телефоне оставьте небольшую громкость. Для проверки стерео выключите монофонический звук.
2. Нажмите «Оба». В обоих каналах играет одна и та же запись шума. Уменьшайте уровень более громкого наушника, пока звук не окажется по центру. Кнопки «−» и «+» дают шаг 1%. «Левый» и «Правый» включают только выбранный канал.
3. Если нужно усилить тихий наушник, сначала уменьшите громкость телефона. Включите «Усиление до 300%», подтвердите предупреждение и понемногу прибавляйте нужный канал. При искажениях уменьшите усиление.
4. Проверьте результат в своём плеере, включив «Другие приложения». В режиме «Общий звук» программа запрашивает системный аудиоэффект. Если плеер не реагирует, попробуйте «По плеерам» и заново откройте музыку. Этот режим ждёт от плеера стандартного сообщения Android об открытии аудиосеанса.
5. Если оба режима недоступны, выключите эффект и нажмите «Баланс в настройках Android». В специальных возможностях найдите баланс и сдвиньте его к более тихому уху. Расположение пункта зависит от прошивки. Либо используйте «Открыть аудиофайл» для воспроизведения внутри приложения с раздельной громкостью.
6. Для восстановления исходной громкости нажмите «Сбросить». Если вы меняли баланс в настройках Android, его нужно вернуть к центру отдельно.

100% соответствует исходному уровню. До 100% сохранена шкала версии 1.0 с коэффициентом амплитуды (процент / 100)². Выше 100% коэффициент равен (процент / 100). При 200% получается +6,02 дБ, при 300% — +9,54 дБ. Уровень 0% отключает канал в плеере и задаёт −96 дБ в системном эффекте. Отображаемый процент относится к шкале приложения, а не к измеренной громкости у уха.

Усиление нарастает ступенями по 5 процентных пунктов каждые 25 мс. Левый и правый каналы регулируются независимо. В аудиоэффекте применяется общий для двух каналов ограничитель с порогом −2 дБ и отношением 20 к 1. При громких пиках он уменьшает оба канала, сохраняя стереобаланс. Это не гарантирует отсутствия искажений или безопасной громкости. После переподключения или нового запуска сохранённые значения выше 100% вступают в силу только после подтверждения. Активный фоновый эффект может продолжать работу при закрытии экрана, пока остаётся прежний маршрут вывода.

## Ограничения и данные

- Системный эффект использует DynamicsProcessing. Установка эффекта на общий микс (сеанс 0) устарела. Некоторые телефоны и способы воспроизведения, в том числе прямой вывод, могут её блокировать или обходить. Приложение проверяет установку усиления в API. Фактическое звучание нужно проверить на слух. Обработка звонков не предусмотрена.
- Отдельное управление возможно с двумя каналами и стереовыходом. Для монофонических файлов и при системном сведении в моно результат зависит от аудиотракта Android.
- Для обнаружения выхода используется AudioManager. На Android 13 и новее программа проверяет активный маршрут мультимедиа. На Android 9–12 она дополнительно использует выбранный маршрут MediaRouter: единственный подключённый Bluetooth-аудиовыход должен быть выбранным Bluetooth-маршрутом либо однозначно совпадать по имени с выбранным локальным маршрутом. Если выход не удалось однозначно определить, эффект для других приложений не включается. В общем режиме могут меняться и другие звуки общего микса. Проверка маршрута относится к выбранному Android аудиовыходу для мультимедиа, а конкретный плеер может использовать собственный маршрут. Android AudioEffects не гарантируют аппаратную изоляцию всех выходов.
- Профили хранятся на телефоне. Для распознавания используется Bluetooth-адрес, если Android его предоставляет. Иначе используется информативное имя, не совпадающее с именами других подключённых Bluetooth-аудиовыходов. Гарнитуры с одинаковым именем и скрытыми адресами всё же могут использовать один профиль при поочерёдном подключении. Если безопасно распознать устройство нельзя, действует временный профиль только на текущее подключение, без сохранения на будущее. Для проверки без Bluetooth есть отдельный профиль.
- Сохранённое положение переключателя «Другие приложения» не гарантирует, что телефон или плеер поддержит эффект. Если вы переподключили наушники вне открытого экрана приложения, откройте «Баланс», чтобы он распознал выход и попытался восстановить эффект.
- Для фоновой обработки служит управляемая пользователем служба. Уведомление позволяет выключить её вне приложения. Разрешение на показ уведомлений необязательно. Для работы с эффектом используется MODIFY_AUDIO_SETTINGS.
- Для усиления файла встроенный плеер использует DynamicsProcessing в собственном аудиосеансе. Если Android отклоняет обработку, усиление файла ограничивается 100% и появляется сообщение. При общем эффекте повторное усиление в плеере отключено.
- Встроенный плеер читает только выбранный пользователем файл через системный диалог. Он ставится на паузу при уходе с экрана. Нет разрешений на интернет, запись звука или чтение всей медиатеки.
- В комплекте короткая тестовая запись шума без музыки и речи. Шум создан с помощью Sound, сведён в моно, скопирован в оба канала и обработан плавными затуханиями. Файл содержит трёхкратный запас для регулировки. При 100% плеер умножает его амплитуду на 1/3, сохраняя прежний уровень теста.

## Сборка из исходников

Нужны Linux, Bash, JDK 17 или 21, zip, openssl, Android SDK Platform 35 и Android SDK Build Tools 35.0.0. Укажите каталог Android SDK в переменной ANDROID_HOME и запустите в каталоге проекта

```bash
bash ./build-apk.sh
```

По умолчанию скрипт использует javac. Для сборки с Eclipse Compiler for Java можно задать абсолютный путь к ecj-3.40.0.jar в переменной ECJ. Пути к android.jar и Build Tools переопределяются переменными ANDROID_JAR и BUILD_TOOLS.

Результат сохраняется в out/Balance.apk. Скрипт создаёт локальный ключ подписи и случайный пароль в out, если вы не указали KEYSTORE и KEY_PASS. Сохраните их в закрытом месте для последующих обновлений своей сборки. Ключ готового APK в исходники не входит. У своей сборки будет другая подпись. Чтобы заменить ею готовый APK, понадобится удалить установленную версию с её настройками.

## Проверка вычислений и профилей / Level and profile tests

```bash
mkdir -p out/test
javac -d out/test tests/CheckLevels.java tests/CheckProfiles.java app/src/main/java/ru/stereobalance/app/Levels.java app/src/main/java/ru/stereobalance/app/Profile.java
java -cp out/test ru.stereobalance.app.CheckLevels
java -cp out/test ru.stereobalance.app.CheckProfiles
```

## English quick start

Tap RU or EN in the header to select English, Russian or the system default. Connect Bluetooth headphones, lower the phone volume, and tap Both. Use the independent Left and Right sliders or the 1% step buttons. If needed, enable Boost up to 300% and raise the quieter channel gradually. Above 100%, 300% means three times the signal amplitude (+9.54 dB). Perceived loudness varies. High levels can cause distortion and hearing damage.

Turn on Other apps for compatible players. If Global mix has no effect, switch to Per player and reopen the music app. This mode requires players that announce their audio sessions. Support depends on the device and playback path. Calls are outside the scope of the app. You can also open a local audio file or adjust Android audio balance. Boosted levels require confirmation after a reconnect. Reset restores both channels to 100% and turns off boost.

### Headphone profiles

Select your Bluetooth headphones for media playback and open Balance. Each pair that Android lets Balance identify gets a profile automatically. It saves your left and right levels, **Other apps** and **Boost up to 300%** switches, and the selected audio mode (Global mix or Per player) on the phone. There’s no Save button: when Balance next detects the headphones, it selects their profile. Changing settings for one identifiable pair leaves the others alone.

The Boost switch restores its saved position, but levels stay capped at 100% after a reconnect or a fresh start until you confirm them. Lower the phone volume, then tap **Limited to 100%** below the switch to review and confirm saved boost. Declining confirmation keeps the stored higher levels for later. Manually turning boost off returns any raised channel to 100% and saves that change. Reset sets both channels to 100% and turns off boost.

If Other apps was enabled for a pair, Balance attempts to restore the effect when its screen is open. An automatic stop on an output change does not clear the pair’s Other apps preference. Tapping Stop in the notification turns that preference off for the current pair. The effect still depends on support from your phone and player.

Balance uses the Bluetooth address if Android makes it available; otherwise it uses a meaningful name that is unique among currently connected Bluetooth audio outputs. Headsets with the same name and hidden addresses may still share a profile when connected separately. If a pair cannot be identified safely, it gets a temporary profile for the current connection only. Testing without Bluetooth uses a separate profile.

On Android 13 or later, Balance checks the active media output. On Android 9–12, it also checks the selected MediaRouter route: a single connected Bluetooth audio device must be selected as the Bluetooth route or match the selected local route unambiguously by name. When the route is unknown or ambiguous, the effect for other apps stays off. The check follows Android’s selected media output; a player can use its own route, so Android AudioEffects cannot guarantee hardware-level isolation of all outputs.

The phone interface stays upright in portrait when you turn the device sideways or upside down. On some tablets and foldables, Android can override the window orientation.

The signed release supports Android 9 and newer. To build your own APK on Linux, set ANDROID_HOME to an SDK with Platform 35 and Build Tools 35.0.0, install JDK 17 or 21, Bash, zip and openssl, then run bash ./build-apk.sh. Keep your local signing key and password private. They are generated under out and are different from the release key.
