# Balance / Баланс

**English.** If one side of your headphones sounds louder, play the built-in test sound in both channels and lower the louder side until the sound is centered. Balance 1.2.1 remembers Bluetooth and wired headphone profiles, with a list of saved configurations in the app. It runs on Android 9 and later without changing your headphones’ firmware.

**Русский.** Если один наушник звучит громче другого, включите тестовый звук в обоих каналах и убавьте более громкий, пока звук не окажется по центру. «Баланс» 1.2.1 запоминает профили Bluetooth- и проводных наушников, со списком сохранённых настроек внутри приложения. Приложение работает на Android 9 и новее и не меняет прошивку наушников.

## Профили наушников

Подключите наушники, выберите их для мультимедиа и откройте «Баланс». Профиль создаётся автоматически: приложение запоминает уровни левого и правого каналов, переключатели «Другие приложения» и «Усиление до 300%», а также выбранный режим («Общий звук» или «По плеерам»). Нажимать «Сохранить» не нужно. Когда приложение снова распознает эти наушники, оно выберет их профиль. Настройки других распознаваемых пар при этом не меняются.

Нажмите карточку наушников, чтобы открыть «Профили наушников». В списке видны текущий выбранный аудиовыход и сохранённые конфигурации, включая значения каналов, состояния переключателей и режим обработки. Это список настроек приложения, а не список всех сопряжённых устройств Android. Для системного подключения есть отдельная кнопка «Настройки Bluetooth».

### Сохранённое усиление

Положение переключателя усиления, значения и ползунки показывают сохранённые настройки профиля. По умолчанию после переподключения или нового запуска реально применяемые уровни ограничены 100%, даже если на экране видны сохранённые значения выше 100%. Под переключателем есть надпись с текущими ограниченными уровнями: сначала убавьте громкость телефона, затем нажмите её и подтвердите возвращение усиления.

Если Android предоставляет уникальный Bluetooth-адрес наушников, в диалоге подтверждения доступна дополнительная галочка для автоматического восстановления усиления именно для них. Только после явного согласия «Баланс» сможет плавно восстановить сохранённые уровни выше 100% при повторном распознавании этого выхода без нового предупреждения. Чтобы отменить согласие, нажмите надпись под переключателем, снимите галочку и подтвердите изменение. Для Bluetooth-устройств без однозначного адреса и для проводных наушников галочка недоступна: подтверждение нужно при новом подключении. Перед включением усиления всегда проверяйте громкость телефона.

Отказ от подтверждения не удаляет повышенные значения из профиля. Ручное выключение усиления возвращает усиленные каналы к 100%, запоминает это изменение и отменяет разрешение на автовосстановление. Кнопка «Сбросить» возвращает оба канала к 100% и отключает усиление.

Если «Другие приложения» были включены для этой пары, при открытом экране «Баланс» попробует восстановить действие эффекта. При смене выхода эффект автоматически останавливается, но положение переключателя сохраняется. Кнопка «Стоп» в уведомлении, наоборот, выключает «Другие приложения» только для текущей пары.

На телефоне экран приложения остаётся вертикальным, даже если повернуть телефон набок или вверх ногами. На некоторых планшетах и складных устройствах Android управляет ориентацией окна самостоятельно.

## Язык

Нажмите RU или EN вверху экрана и выберите «Русский», «English» либо «Как в системе». В Android 13 и новее доступен также системный выбор языка приложения. На Android 9–12 язык сохраняется в приложении. Если язык устройства не поддерживается, по умолчанию используется английский. Переключение языка не сбрасывает сохранённый профиль. Пока экран пересоздаётся, приложение продолжает контролировать маршрут: подтверждение усиления сохраняет силу для неизменившегося подключения, а при смене выхода проверяется заново.

## Настройка

1. Подключите наушники и выберите их для мультимедиа. В телефоне оставьте небольшую громкость. Для проверки стерео выключите монофонический звук.
2. Нажмите «Оба». В обоих каналах играет одна и та же запись шума. Уменьшайте уровень более громкого наушника, пока звук не окажется по центру. Кнопки «−» и «+» дают шаг 1%. «Левый» и «Правый» включают только выбранный канал.
3. Если нужно усилить тихий наушник, сначала уменьшите громкость телефона. Включите «Усиление до 300%», подтвердите предупреждение и понемногу прибавляйте нужный канал. При искажениях уменьшите усиление.
4. Проверьте результат в своём плеере, включив «Другие приложения». В режиме «Общий звук» программа запрашивает системный аудиоэффект. Если плеер не реагирует, попробуйте «По плеерам» и заново откройте музыку. Этот режим ждёт от плеера стандартного сообщения Android об открытии аудиосеанса.
5. Если оба режима недоступны, выключите эффект и нажмите «Баланс в настройках Android». В специальных возможностях найдите баланс и сдвиньте его к более тихому уху. Расположение пункта зависит от прошивки. Либо используйте «Открыть аудиофайл» для воспроизведения внутри приложения с раздельной громкостью.
6. Для восстановления исходной громкости нажмите «Сбросить». Если вы меняли баланс в настройках Android, его нужно вернуть к центру отдельно.

100% соответствует исходному уровню. До 100% сохранена шкала версии 1.0 с коэффициентом амплитуды (процент / 100)². Выше 100% коэффициент равен (процент / 100). При 200% получается +6,02 дБ, при 300% — +9,54 дБ. Уровень 0% отключает канал в плеере и задаёт −96 дБ в системном эффекте. Отображаемый процент относится к шкале приложения, а не к измеренной громкости у уха.

Усиление нарастает ступенями по 5 процентных пунктов каждые 25 мс. Левый и правый каналы регулируются независимо. В аудиоэффекте применяется общий для двух каналов ограничитель с порогом −2 дБ и отношением 20 к 1. При громких пиках он уменьшает оба канала, сохраняя стереобаланс. Это не гарантирует отсутствия искажений или безопасной громкости. Усиление выше 100% требует подтверждённого маршрута наушников и разрешения пользователя, разового либо сохранённого для однозначно распознанного Bluetooth-устройства. Активный фоновый эффект может продолжать работу при закрытии экрана, пока остаётся прежний маршрут вывода.

## Ограничения и данные

- Системный эффект использует DynamicsProcessing. Установка эффекта на общий микс (сеанс 0) устарела. Некоторые телефоны и способы воспроизведения, в том числе прямой вывод, могут её блокировать или обходить. Приложение проверяет установку усиления в API. Фактическое звучание нужно проверить на слух. Обработка звонков не предусмотрена.
- Отдельное управление возможно с двумя каналами и стереовыходом. Для монофонических файлов и при системном сведении в моно результат зависит от аудиотракта Android.
- Для обнаружения выхода используется AudioManager. На Android 13 и новее программа проверяет активный маршрут мультимедиа и его присутствие среди доступных аудиовыходов. На Android 9–12 она использует выбранный системный маршрут MediaRouter: Bluetooth-маршрут, однозначное совпадение имени либо локализованное системное имя выбранного маршрута проводных наушников или USB. Если выход не удалось однозначно определить, эффект для других приложений не включается и усиление выше 100% недоступно. В общем режиме могут меняться и другие звуки общего микса. Проверка маршрута относится к выбранному Android аудиовыходу для мультимедиа, а конкретный плеер может использовать собственный маршрут. Android AudioEffects не гарантируют аппаратную изоляцию всех выходов.
- Профили хранятся на телефоне. Для распознавания используется Bluetooth-адрес, если Android его предоставляет. Иначе используется информативное имя, уникальное среди подключённых аудиовыходов того же типа. Гарнитуры с одинаковым именем и скрытыми адресами могут использовать один профиль при поочерёдном подключении; автовосстановление усиления по одному имени недоступно.
- Аналоговые наушники используют общий профиль разъёма 3,5 мм: телефон не может определить их конкретную пару через этот разъём. USB-гарнитуры и USB-ЦАП поддерживаются при подтверждённом внешнем аудиомаршруте; информативное уникальное имя может дать им собственный сохранённый профиль. Для неопознаваемых Bluetooth- и USB-устройств действует временный профиль текущего подключения, без сохранения на будущее. Для проверки без наушников есть отдельный локальный профиль, реально применяемые уровни ограничены 100%. Для проводных устройств автоматическое усиление недоступно.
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

Tap RU or EN in the header to select English, Russian or the system default. Changing the language keeps saved profiles intact. Balance monitors the output through the interface recreation and retains a session’s boost authorization only if the connection remains valid. Connect Bluetooth or wired headphones, lower the phone volume, and tap Both. Use the independent Left and Right sliders or the 1% step buttons. If needed, enable Boost up to 300% and raise the quieter channel gradually. Above 100%, 300% means three times the signal amplitude (+9.54 dB). Perceived loudness varies. High levels can cause distortion and hearing damage.

Turn on Other apps for compatible players. If Global mix has no effect, switch to Per player and reopen the music app. This mode requires players that announce their audio sessions. Support depends on the device and playback path. Calls are outside the scope of the app. You can also open a local audio file or adjust Android audio balance. Reset restores both channels to 100% and turns off boost.

### Headphone profiles

Select your headphones for media playback and open Balance. The app creates or selects a profile automatically. It saves your left and right levels, **Other apps** and **Boost up to 300%** switches, and the selected audio mode (Global mix or Per player) on the phone. There’s no Save button. Changing settings for one identifiable pair leaves the others alone. Tap the device card to open **Headphone profiles**, where the current media output and saved configurations are shown. This is a read-only list of Balance settings, not all Android paired devices. Use the separate **Bluetooth settings** button for system pairing and routing.

### Saved boost

The Boost switch, sliders and percentages display the saved profile settings. By default, actual levels stay capped at 100% after a reconnect or a fresh start until you confirm them, even if saved targets are higher. The message below the switch shows the capped left and right levels. Lower the phone volume, then tap that message to review and confirm saved boost.

For headphones with a unique Bluetooth address, the confirmation dialog offers an extra checkbox to authorize automatic boost restoration for that device. Only after explicit opt-in will Balance gradually restore saved levels above 100% when it recognizes that output again. To revoke the permission, tap the message beneath the switch, clear the checkbox and confirm. Automatic boost is unavailable for wired headphones and Bluetooth devices without a unique address; they require confirmation on each new connection. Always check the phone volume before using boost.

Declining confirmation keeps the stored higher levels for later. Manually turning boost off returns any raised channel to 100%, saves that change and revokes automatic restoration. Reset sets both channels to 100% and turns off boost.

If Other apps was enabled for a pair, Balance attempts to restore the effect when its screen is open. An automatic stop on an output change does not clear the pair’s Other apps preference. Tapping Stop in the notification turns that preference off for the current pair. The effect still depends on support from your phone and player.

### Supported audio outputs

Balance uses the Bluetooth address if Android makes it available; otherwise it uses a meaningful name unique among connected audio outputs of the same type. Headsets with the same name and hidden addresses may still share a profile when connected separately. Analog headphones share one 3.5 mm port profile, since the jack cannot identify the connected pair. USB headsets and USB DACs are supported when their external audio route is verified; a meaningful unique name can provide a saved USB profile. Unidentifiable Bluetooth or USB devices use a temporary profile for the current connection only. Testing without headphones uses a separate local profile, capped at 100%.

On Android 13 or later, Balance checks the active media output against the available audio devices. On Android 9–12, it checks the selected system MediaRouter route: the Bluetooth route, an unambiguous product name match, or Android’s localized selected default wired/USB route name. When the route is unknown or ambiguous, the effect for other apps stays off and levels above 100% are unavailable. The check follows Android’s selected media output; a player can use its own route, so Android AudioEffects cannot guarantee hardware-level isolation of all outputs.

The phone interface stays upright in portrait when you turn the device sideways or upside down. On some tablets and foldables, Android can override the window orientation.

The signed release supports Android 9 and newer. To build your own APK on Linux, set ANDROID_HOME to an SDK with Platform 35 and Build Tools 35.0.0, install JDK 17 or 21, Bash, zip and openssl, then run bash ./build-apk.sh. Keep your local signing key and password private. They are generated under out and are different from the release key.
