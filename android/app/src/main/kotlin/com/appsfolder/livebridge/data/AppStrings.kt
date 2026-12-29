package com.appsfolder.livebridge.data

import java.util.Locale

class AppStrings(private val lang: String) {
    private val isRu = lang == "ru"
    private val isEs = lang == "es"
    private val isDe = lang == "de"
    private val isTr = lang == "tr"
    private val isPtBr = lang == "pt-br"
    private val isKo = lang == "ko"
    private val isZh = lang.startsWith("zh")

    private fun t(
        en: String,
        ru: String = en,
        es: String = en,
        de: String = en,
        tr: String = en,
        ptBr: String = en,
        ko: String = en,
        zh: String = en
    ): String = when {
        isRu -> ru
        isEs -> es
        isDe -> de
        isTr -> tr
        isPtBr -> ptBr
        isKo -> ko
        isZh -> zh
        else -> en
    }

    // Nav
    val navHome get() = t("Home", "Главная", "Inicio", "Start", "Ana Sayfa", "Início", "홈", "主页")
    val navRules get() = t("Rules", "Правила", "Reglas", "Regeln", "Kurallar", "Regras", "규칙", "规则")
    val navSettings get() = t("Settings", "Настройки", "Ajustes", "Einstellungen", "Ayarlar", "Configurações", "설정", "设置")

    // Home
    val heroTitle get() = "LiveBridge"
    val statusRunning get() = t("Running", "Работает", "Activo", "Aktiv", "Çalışıyor", "Em execução", "실행 중", "运行中")
    val statusDisabled get() = t("Disabled", "Отключено", "Desactivado", "Deaktiviert", "Devre dışı", "Desativado", "비활성화됨", "已停用")
    val statusByPrefix get() = t("by ", "от ", "por ", "von ", "geliştirici ", "por ", "개발: ", "由 ")
    val discussTitle get() = t("Discuss", "Обсудить", "Comunidad", "Diskussion", "Tartış", "Discutir", "토론", "讨论")
    val discussSubtitle get() = "Telegram"
    val accessTitle get() = t("Permissions", "Разрешения", "Permisos", "Berechtigungen", "İzinler", "Permissões", "권한", "权限")
    val permissionCheckRequired get() = t("Action needed", "Нужна настройка", "Requiere acción", "Aktion nötig", "İşlem gerekli", "Ação necessária", "설정 필요", "需要设置")
    val permissionsAllSet get() = t("All set", "Всё готово", "Todo listo", "Alles bereit", "Hazır", "Tudo pronto", "준비 완료", "已就绪")
    val versionTapToUpdate get() = t("Update available", "Есть обновление", "Actualización", "Update verfügbar", "Güncelleme var", "Atualização", "업데이트 있음", "有可用更新")
    val versionLatestVersion get() = t("Up to date", "Актуальная", "Actualizado", "Aktuell", "Güncel", "Atualizado", "최신 버전", "已是最新")
    val recentConversions get() = t("Recent conversions", "Недавние конвертации", "Conversiones recientes", "Letzte Umwandlungen", "Son dönüştürmeler", "Conversões recentes", "최근 변환", "最近转换")
    val noConversionsYet get() = t("No conversions yet", "Пока нет конвертаций", "Aún no hay conversiones", "Noch keine Umwandlungen", "Henüz dönüştürme yok", "Nenhuma conversão ainda", "변환 기록 없음", "暂无转换记录")
    val conversionLogDisabled get() = t("Conversion log is disabled", "Журнал конвертаций отключён", "El registro está desactivado", "Protokoll ist deaktiviert", "Dönüştürme günlüğü kapalı", "Registro desativado", "변환 기록이 꺼져 있습니다", "转换日志已关闭")
    val enable get() = t("Enable", "Включить", "Activar", "Aktivieren", "Etkinleştir", "Ativar", "활성화", "启用")
    val stopLogAction get() = t("Stop", "Остановить", "Detener", "Stoppen", "Durdur", "Parar", "중지", "停止")
    val clearLogAction get() = t("Clear", "Очистить", "Borrar", "Löschen", "Temizle", "Limpar", "지우기", "清除")
    val conversionLogCleared get() = t("Conversion log cleared", "Журнал конвертаций очищен", "Registro borrado", "Protokoll geleert", "Dönüştürme günlüğü temizlendi", "Registro limpo", "변환 기록을 지웠습니다", "转换日志已清除")
    val loadMore get() = t("Load more", "Показать ещё", "Cargar más", "Mehr laden", "Daha fazla", "Carregar mais", "더 보기", "加载更多")
    val payloadCopied get() = t("Copied to clipboard", "Скопировано в буфер обмена", "Copiado al portapapeles", "In Zwischenablage kopiert", "Panoya kopyalandı", "Copiado", "클립보드에 복사됨", "已复制到剪贴板")

    // Conversion Log Sheet
    fun conversionLogFrom(appLabel: String) = t("From $appLabel", "От $appLabel", "De $appLabel", "Von $appLabel")
    fun conversionLogAt(time: String) = t("Logged at $time", "Время: $time", "Registrado a las $time", "Protokolliert um $time")
    val conversionLogEntryTitleLabel get() = t("Title", "Заголовок", "Título", "Titel")
    val payloadJsonTitle get() = t("Raw payload", "Исходные данные", "Datos sin procesar", "Rohdaten")
    val copyAction get() = t("Copy", "Копировать", "Copiar", "Kopieren")

    // Rules tab
    val redesignRulesTitle get() = navRules
    val dictionaryTitle get() = t("Dictionary", "Словарь", "Diccionario", "Wörterbuch", "Sözlük", "Dicionário", "사전", "词典")
    val dictionaryManageSubtitle get() = t("Languages, parser rules & custom words", "Языки, правила парсера и свои слова", "Idiomas, reglas y palabras", "Sprachen, Regeln & Wörter", "Diller ve özel kelimeler", "Idiomas e palavras", "언어 및 사용자 단어", "语言与自定义词条")
    val progressTitle get() = t("Progress", "Прогресс", "Progreso", "Fortschritt", "İlerleme", "Progresso", "진행률", "进度")
    val otpCodesTitle get() = t("OTP Codes", "Коды OTP", "Códigos OTP", "OTP-Codes", "OTP Kodları", "Códigos OTP", "인증번호 (OTP)", "验证码")
    val smartConversionTitle get() = t("Smart Conversion", "Умная конвертация", "Conversión inteligente", "Intelligente Umwandlung", "Akıllı Dönüştürme", "Conversão inteligente", "스마트 변환", "智能转换")
    val networkConnectionsTitle get() = t("Network & Connections", "Сеть и подключения", "Red y conexiones", "Netzwerk & Verbindungen", "Ağ ve Bağlantılar", "Rede e conexões", "네트워크 및 연결", "网络与连接")
    val miscellaneousTitle get() = t("Miscellaneous", "Прочее", "Varios", "Verschiedenes", "Diğer", "Diversos", "기타", "其他")
    val appPresentationSettings get() = t("Per-App Behavior", "Поведение приложений", "Por aplicación", "Pro App", "Uygulama Bazlı", "Por aplicativo", "앱별 동작", "应用独立行为")
    val bypassTitle get() = t("Bypass", "Обход правил", "Omitir reglas", "Regeln umgehen", "Kuralları Atla", "Ignorar regras", "규칙 우회", "跳过规则")
    val bypassDescription get() = t("Always convert notifications from selected apps", "Всегда конвертировать уведомления выбранных приложений", "Convertir siempre las notificaciones de las apps elegidas", "Benachrichtigungen gewählter Apps immer umwandeln", "Seçili uygulamaları her zaman dönüştür", "Sempre converter notificações dos apps selecionados", "선택한 앱의 알림을 항상 변환", "始终转换所选应用的通知")

    // Progress / OTP / Smart sub-pages
    val nativeProgressTitle get() = t("Native progress bar", "Системный прогресс", "Barra de progreso nativa", "Nativer Fortschrittsbalken")
    val nativeProgressDescription get() = t("Convert notifications that include a system progress indicator.", "Конвертировать уведомления со встроенной шкалой прогресса.", "Convierte notificaciones con barra de progreso nativa.", "Wandelt Benachrichtigungen mit System-Fortschritt um.")
    val textProgressTitle get() = t("Text percentage detection", "Распознавание % в тексте", "Detección de porcentaje en texto", "Text-Prozenterkennung")
    val textProgressDescription get() = t("Detect upload/download percentages in notification text (excluding battery levels).", "Определять проценты загрузки/выгрузки в тексте (исключая заряд батареи).", "Detecta porcentajes de descarga/subida en texto (excluye batería).", "Erkennt Up-/Download-Prozente im Text (ohne Akkustände).")
    val conversionModeTitle get() = t("App filtering mode", "Режим выбора приложений", "Modo de filtrado", "App-Filtermodus")
    val allAppsTitle get() = t("All apps", "Все приложения", "Todas las aplicaciones", "Alle Apps")
    val allAppsDescription get() = t("Apply to notifications from any app", "Применять ко всем приложениям", "Aplicar a todas las aplicaciones", "Für alle Apps anwenden")
    val onlySelectedTitle get() = t("Only selected", "Только выбранные", "Solo seleccionadas", "Nur ausgewählte")
    val onlySelectedDescription get() = t("Apply only to apps toggled on below", "Применять только к отмеченным приложениям", "Aplicar solo a las apps activadas abajo", "Nur auf unten aktivierte Apps anwenden")
    val excludeSelectedTitle get() = t("Exclude selected", "Исключить выбранные", "Excluir seleccionadas", "Ausgewählte ausschließen")
    val excludeSelectedDescription get() = t("Apply to all apps except those toggled on below", "Применять ко всем, кроме отмеченных ниже", "Aplicar a todas excepto las activadas abajo", "Auf alle außer den unten aktivierten anwenden")
    val selectedAppsTitle get() = t("Applications", "Приложения", "Aplicaciones", "Apps")
    val showSystem get() = t("Show system", "Показать системные", "Mostrar sistema", "System-Apps")
    val hideSystem get() = t("Hide system", "Скрыть системные", "Ocultar sistema", "System ausblenden")
    val searchAppsPlaceholder get() = t("Search apps", "Поиск приложений", "Buscar aplicaciones", "Apps suchen")
    val loadingApps get() = t("Loading apps…", "Загрузка приложений…", "Cargando aplicaciones…", "Apps werden geladen…")
    val appsLoadFailed get() = t("Could not load installed apps", "Не удалось загрузить список приложений", "No se pudieron cargar las apps", "Apps konnten nicht geladen werden")
    val searchNoResults get() = t("No matching items", "Ничего не найдено", "Sin resultados", "Keine Treffer")

    // OTP
    val otpCodesDescription get() = t("Extract one-time verification codes into a live capsule.", "Выделять одноразовые коды подтверждения в живое уведомление.", "Extrae códigos de un solo uso a una cápsula.", "Extrahiert Einmalcodes in eine Live-Kapsel.")
    val autoCopyCodeTitle get() = t("Auto-copy code", "Автокопирование кода", "Copiar código automáticamente", "Code automatisch kopieren")
    val autoCopyCodeDescription get() = t("Automatically copy detected OTP codes to clipboard.", "Автоматически копировать найденный код в буфер.", "Copia automáticamente los códigos OTP detectados.", "Kopiert erkannte OTP-Codes automatisch.")
    val otpAutoClearTitle get() = t("Auto-dismiss duration", "Автоудаление кода", "Duración antes de ocultar", "Automatisch ausblenden")
    val otpAutoClearDescription get() = t("How long the OTP stays in the Now Bar before clearing automatically.", "Сколько секунд код остаётся в Now Bar перед исчезновением.", "Tiempo que el código permanece visible antes de ocultarse.", "Wie lange der Code in der Now Bar sichtbar bleibt.")
    val otpAutoClearOff get() = t("Off", "Выкл", "No", "Aus")
    val removeOriginalMessageTitle get() = t("Hide original notification", "Скрывать оригинал уведомления", "Ocultar notificación original", "Originalbenachrichtigung ausblenden")
    val experimentalSuffix get() = t(" (Beta)", " (Бета)", " (Beta)", " (Beta)")
    val removeOriginalMessageDescription get() = t("Snooze or dismiss the source notification after conversion.", "Скрывать исходное уведомление после конвертации.", "Oculta la notificación original tras convertirla.", "Blendet die Quellbenachrichtigung nach Umwandlung aus.")

    // Smart Conversion
    val taxiTitle get() = t("Taxi & Rides", "Такси и поездки", "Taxi y viajes", "Taxi & Fahrten")
    val taxiDescription get() = t("Track driver arrival and active ride progress.", "Отслеживать подачу машины и статус поездки.", "Sigue la llegada del conductor y el viaje.", "Verfolgt Fahrerankunft und aktive Fahrt.")
    val deliveriesTitle get() = t("Food & Deliveries", "Доставка и заказы", "Entregas y pedidos", "Lieferungen & Bestellungen")
    val deliveriesDescription get() = t("Track kitchen preparation, courier pickup, and arrival.", "Отслеживать приготовление и доставку заказа.", "Sigue preparación, recogida y entrega.", "Verfolgt Zubereitung, Kurier und Zustellung.")

    // Network & Connections
    val vpnsTitle get() = t("VPN Traffic", "Трафик VPN", "Tráfico VPN", "VPN-Datenverkehr")
    val vpnsDescription get() = t("Show live upload/download speeds for active VPN notifications.", "Показывать текущую скорость VPN в живой капсуле.", "Muestra velocidad en vivo de notificaciones VPN.", "Zeigt Live-Geschwindigkeit aktiver VPNs.")
    val externalDevicesTitle get() = t("External Devices", "Внешние устройства", "Dispositivos externos", "Externe Geräte")
    val externalDevicesDescription get() = t("Mirror Bluetooth accessories, Buds, Watch, and USB status.", "Отображать статус Bluetooth-устройств, наушников и часов.", "Muestra el estado de accesorios Bluetooth y USB.", "Zeigt Status von Bluetooth-, Audio- und USB-Geräten.")
    val ignoreDebuggingDevicesTitle get() = t("Ignore ADB / Debugging", "Игнорировать отладку ADB", "Ignorar depuración ADB", "ADB-Debugging ignorieren")
    val ignoreDebuggingDevicesDescription get() = t("Do not convert USB or Wireless Debugging status notifications.", "Не конвертировать уведомления USB/беспроводной отладки.", "No convertir notificaciones de depuración USB o inalámbrica.", "USB- und Wireless-Debugging-Hinweise ignorieren.")
    val accessoryBatteryLiveTitle get() = t("Live accessory battery", "Заряд аксессуаров в Now Bar", "Batería de accesorios en vivo", "Live-Akkustand für Zubehör")
    val accessoryBatteryLiveDescription get() = t("Always show battery % in the Now Bar for connected Buds, Watches, and Bluetooth devices.", "Всегда показывать заряд подключённых наушников, часов и Bluetooth-устройств в Now Bar.", "Muestra siempre la batería de Buds, relojes y accesorios Bluetooth en la Now Bar.", "Zeigt den Akkustand verbundener Buds, Uhren und Bluetooth-Geräte dauerhaft in der Now Bar.")
    val accessoryBatteryBudsTitle get() = t("Earbuds (Galaxy Buds)", "Наушники (Galaxy Buds)", "Auriculares (Galaxy Buds)", "Ohrhörer (Galaxy Buds)")
    val accessoryBatteryBudsDescription get() = t("Show Left/Right battery bars and Off / ANC toggle for connected earbuds.", "Показывать заряд левого/правого наушника и переключатель Выкл / ANC.", "Muestra barras de batería Izq./Der. y el control Desact. / ANC.", "Zeigt Links/Rechts-Akkubalken und Aus / ANC für verbundene Ohrhörer.")
    val accessoryBatteryWatchesTitle get() = t("Smartwatches", "Умные часы", "Relojes inteligentes", "Smartwatches")
    val accessoryBatteryWatchesDescription get() = t("Show live battery % for connected Galaxy Watch and wearables.", "Показывать заряд подключённых Galaxy Watch и носимых устройств.", "Muestra la batería en vivo de Galaxy Watch y relojes conectados.", "Zeigt den Live-Akkustand verbundener Galaxy Watch und Wearables.")
    val accessoryBatteryOtherTitle get() = t("Other Bluetooth devices", "Другие Bluetooth-устройства", "Otros dispositivos Bluetooth", "Andere Bluetooth-Geräte")
    val accessoryBatteryOtherDescription get() = t("Show battery % for headphones, speakers, and other Bluetooth accessories.", "Показывать заряд полноразмерных наушников, колонок и других аксессуаров.", "Muestra la batería de auriculares de diadema, altavoces y otros accesorios.", "Zeigt den Akkustand für Kopfhörer, Lautsprecher und weiteres Zubehör.")
    val chargingLiveTitle get() = t("Live charging status", "Зарядка в Now Bar", "Estado de carga en vivo", "Live-Ladestatus")
    val chargingLiveDescription get() = t("Show time remaining and fast / super fast charging speed in the Now Bar while plugged in.", "Показывать оставшееся время и тип зарядки (быстрая / супербыстрая) в Now Bar.", "Muestra el tiempo restante y la velocidad de carga rápida o superrápida en la Now Bar.", "Zeigt verbleibende Ladezeit sowie Schnell- und Superschnellladen in der Now Bar.")
    val networkSpeedTitle get() = t("Live Network Speed", "Скорость сети", "Velocidad de red en vivo", "Live-Netzwerkgeschwindigkeit")
    val networkSpeedDescription get() = t("Show real-time upload/download throughput in a live capsule.", "Показывать скорость интернета в реальном времени.", "Muestra la velocidad de red en tiempo real.", "Zeigt Echtzeit-Netzwerkgeschwindigkeit.")
    val networkSpeedHideWhenLocked get() = t("Hide speed when locked", "Скрывать скорость при блокировке", "Ocultar velocidad al bloquear", "Geschwindigkeit bei Sperre ausblenden")
    val networkSpeedHideWhenLockedHelp get() = t("Hide the speed capsule while the screen is off or locked.", "Скрывать капсулу скорости при выключенном или заблокированном экране.", "Oculta la cápsula de velocidad cuando la pantalla está bloqueada.", "Blendet die Geschwindigkeitskapsel bei gesperrtem Bildschirm aus.")
    val networkSpeedThresholdTitle get() = t("Minimum speed threshold", "Порог отображения", "Umbral mínimo de velocidad", "Mindestgeschwindigkeit")
    val networkSpeedThresholdDescription get() = t("Hide the speed capsule when total throughput is below this limit.", "Скрывать капсулу, если скорость ниже выбранного порога.", "Oculta la cápsula por debajo de este umbral.", "Blendet Kapsel unterhalb dieses Werts aus.")
    val networkSpeedThresholdAlways get() = t("Always", "Всегда", "Siempre", "Immer")

    // Miscellaneous
    val mediaPlaybackTitle get() = t("Media Playback", "Медиаплеер", "Reproducción multimedia", "Medienwiedergabe")
    val mediaPlaybackDescription get() = t("Convert active media player notifications with playback controls.", "Конвертировать активные уведомления плееров с кнопками управления.", "Convierte notificaciones multimedia con controles.", "Wandelt aktive Mediaplayer-Benachrichtigungen um.")
    val showMediaOnLockTitle get() = t("Show media on lock screen", "Показывать плеер на экране блокировки", "Mostrar en pantalla de bloqueo", "Auf Sperrbildschirm anzeigen")
    val showMediaOnLockDescription get() = t("Allow converted media capsule visibility when locked.", "Разрешить показ капсулы плеера на экране блокировки.", "Permite ver la cápsula multimedia en pantalla bloqueada.", "Medienkapsel auch bei gesperrtem Bildschirm zeigen.")
    val useSymbolsInMediaPlayerTitle get() = t("Use compact playback symbols", "Символы вместо текста кнопок", "Usar símbolos compactos", "Kompakte Wiedergabesymbole")
    val useSymbolsInMediaPlayerDescription get() = t("Replace Play/Pause/Next action labels with compact symbols.", "Заменять подписи кнопок управления на компактные символы.", "Reemplaza etiquetas de control por símbolos.", "Ersetzt Aktionsnamen durch Symbole.")
    val callsTitle get() = t("Voice & Video Calls", "Звонки", "Llamadas", "Anrufe")
    val callsDescription get() = t("Live duration timer and controls for active third-party calls.", "Таймер и управление активными звонками в сторонних приложениях.", "Temporizador y controles para llamadas activas.", "Live-Dauer und Steuerung für aktive Anrufe.")
    val navigationMapsTitle get() = t("Navigation & Maps", "Навигация и карты", "Navegación y mapas", "Navigation & Karten")
    val navigationMapsDescription get() = t("Turn-by-turn directions and distances in a live capsule.", "Подсказки маршрута и расстояние до поворота на островке.", "Indicaciones y distancias de ruta en vivo.", "Abbiegehinweise und Entfernungen als Live-Kapsel.")
    val weatherBroadcastsTitle get() = t("Weather", "Погода", "Clima", "Wetter")
    val weatherBroadcastsDescription get() = t("Extract live temperature from ongoing weather notifications.", "Отображать текущую температуру из постоянных погодных уведомлений.", "Extrae temperatura de notificaciones meteorológicas.", "Extrahiert Temperatur aus laufenden Wetterhinweisen.")

    // Dictionary
    val dictionaryLanguagesTitle get() = t("Active languages", "Активные языки", "Idiomas activos", "Aktive Sprachen")
    val dictionaryLanguagesSubtitle get() = t("Choose which built-in parser languages are enabled", "Выберите языки для распознавания уведомлений", "Elige los idiomas activos para el analizador", "Aktive Sprachen für die Erkennung wählen")
    val dictionaryUpdateAction get() = t("Update dictionaries", "Обновить словари", "Actualizar diccionarios", "Wörterbücher aktualisieren")
    val dictionaryUpdateDescription get() = t("Fetch latest parser rules from Nessuno6/livebridge", "Загрузить свежие словари из репозитория Nessuno6/livebridge", "Descarga reglas actualizadas desde GitHub", "Aktuelle Regeln von GitHub laden")
    val dictionaryUpdateDone get() = t("Dictionaries updated", "Словари обновлены", "Diccionarios actualizados", "Wörterbücher aktualisiert")
    val dictionaryUpdateFailed get() = t("Failed to update dictionaries", "Не удалось обновить словари", "Error al actualizar diccionarios", "Wörterbuch-Update fehlgeschlagen")
    val dictionaryEditorTitle get() = t("Custom words editor", "Редактор слов", "Editor de palabras", "Wort-Editor")
    val dictionaryEditorDescription get() = t("Add your own keywords and package hints", "Добавьте собственные ключевые слова и пакеты", "Añade palabras clave y paquetes propios", "Eigene Schlüsselwörter & Pakete hinzufügen")
    val wordEditorHelp get() = t("Add recognition words and app hints, one per line. Built-in dictionaries and imported rules are kept.", "Добавляйте слова и пакеты по одному на строку. Встроенные словари сохраняются.", "Añade palabras y paquetes, uno por línea.", "Erkennungswörter und App-Hinweise zeilenweise hinzufügen.")
    val editorClear get() = t("Clear additions", "Очистить добавления", "Borrar añadidos", "Ergänzungen löschen")
    val editorLimit get() = t("Use at most 100 entries per field, up to 200 characters each.", "Не более 100 строк в поле, до 200 символов.", "Máximo 100 entradas de 200 caracteres.", "Max. 100 Einträge à 200 Zeichen.")
    val save get() = t("Save", "Сохранить", "Guardar", "Speichern", "Kaydet", "Salvar", "저장", "保存")

    fun dictionaryWordField(key: String): String = when (key) {
        "otp_strong_triggers" -> t("Verification code words", "Слова для кодов подтверждения", "Palabras para códigos", "Wörter für Bestätigungscodes")
        "progress_words" -> t("Progress words", "Слова прогресса", "Palabras de progreso", "Fortschrittswörter")
        "weather_words" -> t("Weather words", "Слова о погоде", "Palabras del clima", "Wetterwörter")
        "weather_package_hints" -> t("Weather app hints", "Подсказки погодных приложений", "Apps del clima", "Wetter-App-Hinweise")
        "known_navigation_packages" -> t("Navigation app packages", "Пакеты навигационных приложений", "Paquetes de navegación", "Navigations-Pakete")
        "navigation_package_markers" -> t("Navigation app hints", "Подсказки навигации", "Indicadores de navegación", "Navigations-Hinweise")
        "vpn_package_markers" -> t("VPN app hints", "Подсказки VPN-приложений", "Indicadores de VPN", "VPN-App-Hinweise")
        "order_context_hints" -> t("Order words", "Слова о заказах", "Palabras de pedidos", "Bestellwörter")
        "food_words" -> t("Food delivery words", "Слова о доставке еды", "Palabras de comida", "Lieferwörter")
        "food_packages" -> t("Food delivery app hints", "Подсказки доставки еды", "Apps de comida", "Liefer-App-Hinweise")
        "taxi_words" -> t("Taxi words", "Слова о такси", "Palabras de taxi", "Taxi-Wörter")
        "taxi_packages" -> t("Taxi app hints", "Подсказки приложений такси", "Apps de taxi", "Taxi-App-Hinweise")
        else -> key
    }

    // Per-App Behavior
    val perAppSettingsTitle get() = appPresentationSettings
    val defaultsTitle get() = t("Defaults", "По умолчанию", "Predeterminados", "Standardwerte")
    val defaultsSubtitle get() = t("Tap to configure default presentation for all apps", "Настроить отображение по умолчанию для всех приложений", "Configura la presentación predeterminada", "Standarddarstellung für alle Apps festlegen")
    val appsListTitle get() = t("Installed apps", "Установленные приложения", "Aplicaciones instaladas", "Installierte Apps")
    val titleSourceTitle get() = t("Capsule / Title source", "Источник заголовка", "Fuente del título", "Titelquelle")
    val contentSourceTitle get() = t("Expanded content source", "Источник текста", "Fuente del contenido", "Inhaltsquelle")
    val iconSourceTitle get() = t("Icon source", "Источник значка", "Fuente del icono", "Symbolquelle")
    val notificationTitleOption get() = t("Notification title", "Заголовок уведомления", "Título de notificación", "Benachrichtigungstitel")
    val appTitleOption get() = t("App name", "Название приложения", "Nombre de la app", "App-Name")
    val notificationTextOption get() = t("Notification text", "Текст уведомления", "Texto de notificación", "Benachrichtigungstext")
    val notificationIconOption get() = t("Notification icon", "Значок уведомления", "Icono de notificación", "Benachrichtigungssymbol")
    val appIconOption get() = t("App icon", "Значок приложения", "Icono de la app", "App-Symbol")
    val customOverrideBadge get() = t("Custom", "Своё", "Personalizado", "Eigene")
    val exportLabel get() = t("Export overrides", "Экспорт настроек", "Exportar ajustes", "Einstellungen exportieren")
    val importLabel get() = t("Import overrides", "Импорт настроек", "Importar ajustes", "Einstellungen importieren")
    val appPresentationSaved get() = t("Saved", "Сохранено", "Guardado", "Gespeichert")
    val appPresentationSaveFailed get() = t("Failed to save", "Ошибка сохранения", "Error al guardar", "Speichern fehlgeschlagen")
    val appPresentationDownloadFailed get() = t("Export failed", "Ошибка экспорта", "Error al exportar", "Export fehlgeschlagen")
    val appPresentationInvalidJson get() = t("Invalid JSON format", "Неверный формат JSON", "JSON no válido", "Ungültiges JSON")

    // Settings tab
    val settingsTitle get() = navSettings
    val experimentalTitle get() = t("Experimental", "Экспериментальное", "Experimental", "Experimentell")
    val brandSpecificTitle get() = t("Brand-Specific", "Для прошивок", "Específico de marca", "Herstellerspezifisch")
    val appConfigTitle get() = t("App Config", "Конфигурация", "Configuración", "App-Konfiguration")
    val backupRestoreTitle get() = t("Backup & Restore", "Резервная копия", "Copia y restauración", "Sichern & Wiederherstellen")
    val supportLiveBridgeTitle get() = t("Support LiveBridge", "Поддержать LiveBridge", "Apoyar a LiveBridge", "LiveBridge unterstützen")
    val reportBug get() = t("Report Bug", "Сообщить об ошибке", "Informar error", "Fehler melden")

    // Updater
    val appUpdatesTitle get() = t("App Updates", "Обновления", "Actualizaciones", "App-Updates")
    val updateProfileNewVersionTitle get() = t("New version available", "Доступна новая версия", "Nueva versión disponible", "Neue Version verfügbar")
    fun updateProfileVersionSubtitle(current: String, latest: String) =
        t("$current → $latest (tap to download)", "$current → $latest (нажмите для загрузки)", "$current → $latest (toca para descargar)", "$current → $latest (tippen zum Laden)")
    val updateProfileAvailableSubtitle get() = t("Tap to open GitHub Releases", "Нажмите, чтобы открыть релизы", "Toca para abrir GitHub Releases", "Tippen für GitHub Releases")
    val updateProfileOpenSubtitle get() = t("Check Nessuno6/livebridge releases", "Проверить обновления на GitHub", "Comprobar versiones en GitHub", "Releases auf GitHub prüfen")
    val appUpdateNewVersionTitle get() = t("Update available!", "Есть обновление!", "¡Actualización disponible!", "Update verfügbar!")
    val appUpdateCheckingTitle get() = t("Checking for updates…", "Проверка обновлений…", "Buscando actualizaciones…", "Suche nach Updates…")
    val appUpdateDownloadingTitle get() = t("Downloading update…", "Загрузка обновления…", "Descargando actualización…", "Update wird heruntergeladen…")
    val appUpdateAllSetTitle get() = t("You're up to date", "Установлена последняя версия", "Estás al día", "Alles aktuell")
    val appUpdateDownloadsSubtitle get() = t("Tap to download and install in app", "Нажмите, чтобы скачать и установить", "Toca para descargar e instalar aquí", "Tippen zum Herunterladen & Installieren")
    val downloadAndInstallAction get() = t("Download & install", "Скачать и установить", "Descargar e instalar", "Laden & installieren")
    val appUpdateInstallPermissionNeeded get() = t("Allow installing updates from LiveBridge, then tap again", "Разрешите установку из LiveBridge и нажмите снова", "Permite instalar desde LiveBridge y pulsa de nuevo", "Installation aus LiveBridge erlauben, dann erneut tippen")
    val appUpdateDownloadFailed get() = t("Could not download update", "Не удалось скачать обновление", "No se pudo descargar la actualización", "Download fehlgeschlagen")
    val appUpdatePleaseWaitSubtitle get() = t("Contacting GitHub Releases…", "Запрос к GitHub Releases…", "Consultando GitHub…", "Kontaktiere GitHub…")
    val appUpdateLatestSubtitle get() = t("Tap to check again", "Нажмите для повторной проверки", "Toca para comprobar de nuevo", "Tippen zum erneuten Prüfen")
    val appUpdateLogTitle get() = t("Release notes", "Что нового", "Notas de la versión", "Versionshinweise")
    val appUpdateLogLoading get() = t("Loading release notes…", "Загрузка описания…", "Cargando notas…", "Hinweise werden geladen…")
    val appUpdateLogUnavailable get() = t("No release notes provided.", "Описание релиза отсутствует.", "Sin notas disponibles.", "Keine Hinweise verfügbar.")
    val updateChecksTitle get() = t("Automatic update checks", "Автопроверка обновлений", "Comprobar actualizaciones", "Automatische Update-Prüfung")
    val updateChecksDescription get() = t("Check on launch (every 6h) and every 12h in the background for new releases on Nessuno6/livebridge.", "Проверять при запуске (раз в 6 ч) и каждые 12 ч в фоне в репозитории Nessuno6/livebridge.", "Comprobar al abrir (cada 6 h) y cada 12 h en segundo plano en GitHub.", "Beim Start (alle 6 Std.) und alle 12 Std. im Hintergrund auf GitHub prüfen.")
    val visitProjectPageTitle get() = t("GitHub Releases", "Страница релизов", "GitHub Releases", "GitHub Releases")
    val visitGithubTitle get() = t("Source on GitHub", "Репозиторий GitHub", "Código en GitHub", "Quellcode auf GitHub")
    val liveNotificationsGuideRowTitle get() = t("How to use LiveBridge", "Как пользоваться LiveBridge", "Cómo usar LiveBridge", "LiveBridge-Anleitung")
    val liveNotificationsGuideRowSubtitle get() = t("Setup, permissions, rules, actions & battery tips", "Настройка, права, правила, действия и советы", "Configuración, permisos, reglas, acciones y consejos", "Einrichtung, Rechte, Regeln, Aktionen & Tipps")
    val liveNotificationsGuideTitle get() = t("Enable Live notifications", "Включите Live-уведомления", "Activar notificaciones en vivo", "Live-Benachrichtigungen aktivieren")
    val liveNotificationsGuideIntro get() = t("To let LiveBridge show Live Notifications on One UI, enable these two system settings:", "Чтобы LiveBridge отображал Live-уведомления в One UI, включите два системных параметра:", "Para que LiveBridge muestre notificaciones en vivo en One UI, activa estos dos ajustes:", "Damit LiveBridge Live-Benachrichtigungen in One UI anzeigen kann, aktiviere diese zwei Einstellungen:")
    val liveNotificationsGuideStep1Title get() = t("1. Enable Developer options", "1. Включите параметры разработчика", "1. Activa Opciones de desarrollador", "1. Entwickleroptionen aktivieren")
    val liveNotificationsGuideStep1Body get() = t("Go to Settings → About phone → Software information and tap Build number 7 times.", "Откройте Настройки → Сведения о телефоне → Сведения о ПО и нажмите «Номер сборки» 7 раз.", "Ve a Ajustes → Acerca del teléfono → Información de software y pulsa Número de compilación 7 veces.", "Öffne Einstellungen → Telefoninfo → Softwareinformationen und tippe 7× auf Buildnummer.")
    val liveNotificationsGuideStep2Title get() = t("2. Enable Live notifications for all apps", "2. Включите Live-уведомления для всех приложений", "2. Activa Notificaciones en vivo para todas las apps", "2. Live-Benachrichtigungen für alle Apps aktivieren")
    val liveNotificationsGuideStep2Body get() = t("Open Settings → Developer options and turn on \"Live notifications for all apps\".", "Откройте Настройки → Параметры разработчика и включите «Live-уведомления для всех приложений».", "Abre Ajustes → Opciones de desarrollador y activa «Notificaciones en vivo para todas las apps».", "Öffne Einstellungen → Entwickleroptionen und aktiviere „Live-Benachrichtigungen für alle Apps“.")
    val openDeveloperOptionsAction get() = t("Open settings", "Открыть настройки", "Abrir ajustes", "Einstellungen öffnen")
    val gotItAction get() = t("Got it", "Понятно", "Entendido", "Verstanden")

    // First-run How to Use Guide
    val guideSkipAction get() = t("Skip", "Пропустить", "Omitir", "Überspringen")
    val guideBackAction get() = t("Back", "Назад", "Atrás", "Zurück")
    val guideNextAction get() = t("Next", "Далее", "Siguiente", "Weiter")
    val guideGetStartedAction get() = t("Get started", "Начать", "Empezar", "Los geht's")
    val guideDoneAction get() = t("Done", "Готово", "Listo", "Fertig")
    fun guideStepIndicator(step: Int, total: Int) = t("Step $step of $total", "Шаг $step из $total", "Paso $step de $total", "Schritt $step von $total")
    val guideStatusReady get() = t("Ready", "Готово", "Listo", "Bereit")
    val guideStatusNeeded get() = t("Required", "Нужно", "Requerido", "Erforderlich")
    val guideOpenAction get() = t("Open", "Открыть", "Abrir", "Öffnen")

    // Page 1: Welcome
    val guidePage1Title get() = t("Welcome to LiveBridge", "Добро пожаловать в LiveBridge", "Bienvenido a LiveBridge", "Willkommen bei LiveBridge")
    val guidePage1Subtitle get() = t("Turn regular notifications into One UI Live Notifications in your Now Bar and status bar pill.", "Превращайте обычные уведомления в Live-уведомления One UI в Now Bar и строке состояния.", "Convierte notificaciones normales en Notificaciones en vivo de One UI en tu Now Bar y barra de estado.", "Verwandle normale Benachrichtigungen in One UI Live-Benachrichtigungen in Now Bar & Statusleiste.")
    val guideFeature1Title get() = t("Live cards in Now Bar", "Живые карточки в Now Bar", "Tarjetas en vivo en Now Bar", "Live-Karten in der Now Bar")
    val guideFeature1Body get() = t("Automatically mirrors downloads, Play Store updates, OTP codes, deliveries, rides, calls, and navigation.", "Автоматически показывает загрузки, Play Маркет, OTP-коды, доставки, такси, звонки и навигацию.", "Convierte automáticamente descargas, Play Store, códigos OTP, entregas, viajes, llamadas y navegación.", "Spiegelt Downloads, Play Store, OTP-Codes, Lieferungen, Fahrten, Anrufe und Navigation automatisch.")
    val guideFeature2Title get() = t("Zero duplicate notifications", "Без дубликатов уведомлений", "Sin notificaciones duplicadas", "Keine doppelten Hinweise")
    val guideFeature2Body get() = t("Hides the original notification cleanly while keeping Reply, Mark as read, and reminder actions working.", "Скрывает оригинальное уведомление, сохраняя кнопки «Ответить», «Прочитано» и напоминания.", "Oculta la notificación original manteniendo funcionales Responder, Marcar como leído y recordatorios.", "Blendet das Original sauber aus und behält Antworten, Gelesen & Erinnerungs-Aktionen.")
    val guideFeature3Title get() = t("Built for One UI & Galaxy Watch", "Создано для One UI и Galaxy Watch", "Hecho para One UI y Galaxy Watch", "Für One UI & Galaxy Watch")
    val guideFeature3Body get() = t("Customize pill colors, app icons, per-app sounds, live charging, Galaxy Buds battery, and Wear OS Now Bar.", "Настраивайте цвета капсулы, значки, звуки приложений, зарядку, батарею Galaxy Buds и Wear OS.", "Personaliza colores de cápsula, iconos, sonidos por app, carga en vivo, Galaxy Buds y Wear OS.", "Passe Kapselfarben, Symbole, App-Töne, Laden, Galaxy Buds-Akku und Wear OS Now Bar an.")

    // Page 2: Setup & Permissions
    val guidePage2Title get() = t("Quick setup", "Быстрая настройка", "Configuración rápida", "Schnelleinrichtung")
    val guidePage2Subtitle get() = t("Grant these permissions and turn on One UI's Live notifications switch so pills can appear.", "Выдайте разрешения и включите системный параметр One UI, чтобы отображались живые капсулы.", "Concede estos permisos y activa el ajuste de One UI para que aparezcan las cápsulas en vivo.", "Erteile diese Rechte und aktiviere den One UI-Schalter, damit Live-Kapseln erscheinen.")
    val guidePermListenerBody get() = t("Lets LiveBridge read incoming notifications and remove duplicates.", "Позволяет читать уведомления и скрывать дубликаты.", "Permite leer notificaciones entrantes y ocultar duplicados.", "Ermöglicht das Lesen von Hinweisen und Ausblenden von Duplikaten.")
    val guidePermPostBody get() = t("Lets LiveBridge post converted Live Notification cards.", "Позволяет публиковать живые карточки LiveBridge.", "Permite publicar las tarjetas convertidas de LiveBridge.", "Ermöglicht das Anzeigen umgewandelter Live-Karten.")
    val guidePermPromotedBody get() = t("Allows LiveBridge to promote cards into the Now Bar and status pill.", "Разрешает выводить карточки в Now Bar и пилюлю в строке состояния.", "Permite mostrar tarjetas en la Now Bar y la cápsula superior.", "Erlaubt das Anzeigen in Now Bar und Status-Kapsel.")
    val guideDevOptionsCardTitle get() = t("One UI Developer setting (important)", "Параметр разработчика One UI (важно)", "Ajuste de desarrollador One UI (importante)", "One UI Entwickleroption (wichtig)")

    // Page 3: Rules & Per-App Control
    val guidePage3Title get() = t("Choose which apps go Live", "Выберите нужные приложения", "Elige qué apps van en vivo", "Wähle Apps für Live-Karten")
    val guidePage3Subtitle get() = t("Use the Rules tab to control automatic conversion and customize any app individually.", "На вкладке «Правила» настраивается автоконвертация и поведение для каждого приложения.", "Usa la pestaña Reglas para controlar la conversión automática y personalizar cada app.", "Steuere im Tab Regeln die automatische Umwandlung und passe jede App einzeln an.")
    val guideRuleSmartTitle get() = t("Smart conversion & Progress", "Умная конвертация и прогресс", "Conversión inteligente y progreso", "Smarte Umwandlung & Fortschritt")
    val guideRuleSmartBody get() = t("Auto-detects downloads, OTP codes (with 1-tap Copy), deliveries, taxis, active calls, weather, and VPN.", "Распознаёт загрузки, OTP-коды (копирование в 1 тап), доставки, такси, звонки, погоду и VPN.", "Detecta descargas, códigos OTP (copia en 1 toque), entregas, taxis, llamadas, clima y VPN.", "Erkennt Downloads, OTP-Codes (1-Tippen-Kopie), Lieferungen, Taxis, Anrufe, Wetter und VPN.")
    val guideRuleBypassTitle get() = t("Always convert any app (Bypass rules)", "Конвертировать любые приложения (Исключения)", "Convertir siempre cualquier app (Reglas de omisión)", "Beliebige Apps immer umwandeln (Ausnahmen)")
    val guideRuleBypassBody get() = t("Want WhatsApp, Telegram, Gmail, or another app to always appear as a live pill? Add it in Rules → Bypass rules.", "Хотите, чтобы WhatsApp, Telegram или Gmail всегда были в Now Bar? Добавьте их в Правила → Обход правил.", "¿Quieres que WhatsApp, Telegram o Gmail salgan siempre en vivo? Añádelas en Reglas → Omitir reglas.", "Sollen WhatsApp, Telegram oder Gmail immer als Live-Kapsel erscheinen? Füge sie unter Regeln → Ausnahmen hinzu.")
    val guideRulePerAppTitle get() = t("Per-app behavior", "Настройки по приложениям", "Ajustes por aplicación", "Verhalten pro App")
    val guideRulePerAppBody get() = t("Set Hide original notification, custom pill colors (Auto or custom HEX), icon source, and interactive actions per app.", "Настраивайте скрытие оригинала, цвет капсулы (Авто или свой), значок и действия для каждого приложения.", "Configura ocultar original, color de cápsula (Auto o personalizado), icono y acciones por app.", "Stelle Original ausblenden, Kapselfarbe (Auto/Eigene), Symbol und Aktionen pro App ein.")

    // Page 4: Actions, Sounds & Monitors
    val guidePage4Title get() = t("Actions, sounds & monitors", "Действия, звуки и мониторы", "Acciones, sonidos y monitores", "Aktionen, Töne & Monitore")
    val guidePage4Subtitle get() = t("Interact right from your live cards and enable LiveBridge's built-in system live pills.", "Управляйте уведомлениями прямо из карточек и включайте встроенные живые индикаторы.", "Interactúa desde las tarjetas en vivo y activa los monitores integrados de LiveBridge.", "Interagiere direkt über Live-Karten und aktiviere die integrierten Live-Monitore.")
    val guideActionsTitle get() = t("Reply, Mark as read & Reminders", "Ответить, Прочитано и Напоминания", "Responder, Marcar como leído y Recordatorios", "Antworten, Gelesen & Erinnerungen")
    val guideActionsBody get() = t("Reply to messages, mark chats read, or complete/snooze reminders right from the live card without duplicates.", "Отвечайте на сообщения, отмечайте прочитанным и завершайте напоминания прямо из карточки.", "Responde mensajes, marca chats como leídos o completa/pospone recordatorios desde la tarjeta.", "Beantworte Nachrichten, markiere als gelesen oder erledige/schlummere Erinnerungen direkt.")
    val guideSoundsTitle get() = t("Per-app notification sounds", "Свои звуки для приложений", "Sonidos por aplicación", "Benachrichtigungston pro App")
    val guideSoundsBody get() = t("Enable Per-app notification sounds in Settings → App Config to match each app's tone or pick a custom sound.", "Включите «Свой звук для каждого приложения» в Настройках → Конфигурация, чтобы сохранить или выбрать тон.", "Activa Sonido por aplicación en Ajustes → Configuración para igualar el tono de cada app o elegir uno propio.", "Aktiviere Ton pro App in Einstellungen → Konfiguration für den App-Ton oder einen eigenen Ton.")
    val guideMonitorsTitle get() = t("Built-in Live Monitors & Wear OS", "Встроенные мониторы и Wear OS", "Monitores en vivo y Wear OS", "Integrierte Live-Monitore & Wear OS")
    val guideMonitorsBody get() = t("Track live charging speed, Galaxy Buds/accessory battery (with ANC toggle), network speed, and sync live pills to Galaxy Watch.", "Отслеживайте зарядку, батарею Galaxy Buds (с ANC), скорость сети и транслируйте капсулы на Galaxy Watch.", "Muestra carga en vivo, batería de Galaxy Buds (con ANC), velocidad de red y sincroniza con Galaxy Watch.", "Zeige Ladegeschwindigkeit, Galaxy Buds-Akku (mit ANC), Netzgeschwindigkeit & Galaxy Watch-Sync.")

    // Page 5: Tips & Reliability
    val guidePage5Title get() = t("Keep it reliable 24/7", "Стабильная работа 24/7", "Mantenlo fiable 24/7", "Zuverlässig rund um die Uhr")
    val guidePage5Subtitle get() = t("A few quick tips so LiveBridge never misses a notification.", "Несколько советов, чтобы LiveBridge не пропускал ни одного уведомления.", "Algunos consejos clave para que LiveBridge nunca pierda una notificación.", "Ein paar Tipps, damit LiveBridge keine Benachrichtigung verpasst.")
    val guideTipBatteryTitle get() = t("Unrestricted battery & Keep-alive", "Без ограничений батареи и фоновая служба", "Batería sin restricciones y Keep-alive", "Akku uneingeschränkt & Keep-Alive")
    val guideTipBatteryBody get() = t("Set LiveBridge's Android battery usage to Unrestricted and keep the Keep-alive foreground service enabled in App Config.", "Выберите «Без ограничений» для батареи LiveBridge и оставьте включённой фоновую службу стабильности.", "Pon la batería de LiveBridge en Sin restricciones y activa el servicio Keep-alive en Configuración.", "Stelle den Akku für LiveBridge auf Uneingeschränkt und aktiviere den Keep-Alive-Dienst.")
    val guideTipFiltersTitle get() = t("Quick Settings tile & Filters", "Плитка быстрых настроек и фильтры", "Ajuste rápido y filtros", "Schnelleinstellung & Filter")
    val guideTipFiltersBody get() = t("Add the LiveBridge Quick Settings tile for 1-tap toggle, and block noisy channels or keywords under Settings → App Config.", "Добавьте плитку LiveBridge в шторку и исключайте ненужные каналы или слова в Настройках → Конфигурация.", "Añade el botón rápido de LiveBridge y bloquea canales o palabras en Ajustes → Configuración.", "Nutze die LiveBridge-Schnellkachel und blockiere Kanäle oder Wörter in Einstellungen → Konfiguration.")
    val guideTipBackupTitle get() = t("Backup & in-app updates", "Резервные копии и обновления", "Copia de seguridad y actualizaciones", "Backup & In-App-Updates")
    val guideTipBackupBody get() = t("Export your setup anytime in Backup & Restore. LiveBridge automatically checks GitHub for updates and installs them in-app.", "Сохраняйте настройки в «Резервная копия». LiveBridge сам проверяет обновления на GitHub и ставит их внутри приложения.", "Exporta tu configuración en Copia y restauración. LiveBridge busca e instala actualizaciones desde GitHub.", "Exportiere dein Setup unter Sichern & Wiederherstellen. Updates werden automatisch über GitHub geladen.")
    val guideReopenHint get() = t("You can reopen this guide anytime in Settings → How to use LiveBridge.", "Вы всегда можете открыть это руководство в Настройках → Как пользоваться LiveBridge.", "Puedes volver a abrir esta guía en Ajustes → Cómo usar LiveBridge.", "Du kannst diese Anleitung jederzeit unter Einstellungen → LiveBridge-Anleitung öffnen.")
    val updateCheckFailed get() = t("Could not check for updates", "Не удалось проверить обновления", "Error al buscar actualizaciones", "Update-Prüfung fehlgeschlagen")
    val linkOpenFailed get() = t("Could not open link", "Не удалось открыть ссылку", "No se pudo abrir el enlace", "Link konnte nicht geöffnet werden")

    // Experimental & Brand-Specific
    val otpDedupTitle get() = t("Remove original OTP message", "Удалять исходный код OTP", "Eliminar mensaje OTP original", "Original-OTP entfernen")
    val otpDedupDescription get() = t("Hide original notification when converted as an OTP live card.", "Скрывать исходное уведомление при конвертации OTP-кода.", "Oculta el original tras convertir un OTP.", "Blendet Original nach OTP-Konvertierung aus.")
    val smartConversionDedupTitle get() = t("Remove original Smart notification", "Удалять оригинал умной конвертации", "Eliminar original de conversión inteligente", "Smart-Original entfernen")
    val smartConversionDedupDescription get() = t("Hide original notification for matched taxi/delivery updates.", "Скрывать исходное уведомление для такси и доставки.", "Oculta originales de taxi y entregas.", "Blendet Originale für Taxi/Lieferung aus.")
    val animatedIslandTitle get() = t("Animated status cycling", "Анимированная смена статуса", "Alternar texto de cápsula", "Animierter Statuswechsel")
    val animatedIslandDescription get() = t("Cycle additional route/order details on the status chip.", "Чередовать дополнительные детали заказа или маршрута на островке.", "Alterna detalles adicionales en la cápsula.", "Wechselt Zusatzinfos auf dem Status-Chip.")
    val updateFrequencyTitle get() = t("Animation interval", "Частота обновления", "Frecuencia de actualización", "Aktualisierungsintervall")
    val updateFrequencyDescription get() = t("Delay between animated status updates.", "Пауза между сменами текста на островке.", "Intervalo entre actualizaciones animadas.", "Abstand zwischen animierten Updates.")
    val xiaomiHyperIslandTitle get() = t("Xiaomi HyperIsland bridge", "Мост Xiaomi HyperIsland", "Puente HyperIsland", "Xiaomi HyperIsland")
    val xiaomiHyperIslandDescription get() = t("Include HyperOS island metadata in mirrored notifications.", "Добавлять метаданные HyperIsland для устройств Xiaomi.", "Incluye metadatos HyperIsland.", "Fügt HyperIsland-Metadaten hinzu.")
    val aospCuttingTitle get() = t("AOSP chip text truncation", "Сокращение текста капсулы", "Recorte de texto AOSP", "AOSP-Textkürzung")
    val aospCuttingDescription get() = t("Limit short critical text length for compact status bar pills.", "Ограничивать длину текста на компактной пилюле.", "Limita la longitud del texto en la cápsula.", "Begrenzt Textlänge in kompakten Status-Pills.")
    val lengthTitle get() = t("Maximum length", "Максимальная длина", "Longitud máxima", "Maximale Länge")
    val aospCuttingLengthDescription get() = t("Maximum characters shown on the compact status chip.", "Максимум символов на компактном островке.", "Máximo de caracteres en la cápsula.", "Maximale Zeichenanzahl im Chip.")
    val oneUiIconsTitle get() = t("One UI icons", "Значки One UI", "Iconos de One UI", "One UI-Symbole")
    val oneUiIconsDescription get() = t(
        "Use Samsung One UI icons and app icon. Turn off to switch every icon to AOSP style and the classic LiveBridge icon.",
        "Использовать значки и иконку приложения Samsung One UI. Выключите, чтобы переключить все значки на стиль AOSP и классическую иконку LiveBridge.",
        "Usa los iconos y el icono de app de Samsung One UI. Desactívalo para cambiar todos los iconos al estilo AOSP y el icono clásico de LiveBridge.",
        "Samsung One UI-Symbole und App-Symbol verwenden. Deaktivieren, um alle Symbole auf den AOSP-Stil und das klassische LiveBridge-Symbol umzustellen."
    )

    // Permissions
    val listenerAccess get() = t("Notification listener access", "Доступ к уведомлениям", "Acceso a notificaciones", "Benachrichtigungszugriff")
    val postNotifications get() = t("Post notifications", "Отправка уведомлений", "Publicar notificaciones", "Benachrichtigungen senden")
    val liveUpdatesAccess get() = t("Live Updates promotion access", "Доступ к Live Updates", "Acceso a Live Updates", "Live-Updates-Zugriff")
    val promotionUnavailableStatus get() = t("Unavailable on this firmware", "Недоступно в этой прошивке", "No disponible", "Nicht verfügbar")
    val promotionUnknownStatus get() = t("Could not check access", "Не удалось проверить", "No se pudo comprobar", "Unbekannt")
    val promotionUnavailableHelp get() = t("The firmware manages Live Updates promotion internally.", "Прошивка управляет отображением Live Updates самостоятельно.", "El firmware gestiona Live Updates internamente.", "Die Firmware verwaltet Live Updates intern.")
    val permissionGranted get() = t("Permission granted", "Разрешение выдано", "Permiso concedido", "Berechtigung erteilt")
    val permissionDenied get() = t("Permission denied", "Разрешение отклонено", "Permiso denegado", "Berechtigung verweigert")

    // App Config
    val themeTitle get() = t("Theme", "Тема", "Tema", "Design")
    val themeDescription get() = t("Choose system, light, or One UI true-black dark appearance.", "Выберите системную, светлую или тёмную тему One UI.", "Elige tema del sistema, claro u oscuro.", "System-, Hell- oder Dunkelmodus wählen.")
    val themeSystem get() = t("Follow system", "Как в системе", "Sistema", "Systemstandard")
    val themeLight get() = t("Light", "Светлая", "Claro", "Hell")
    val themeDark get() = t("Dark (True Black)", "Тёмная (AMOLED)", "Oscuro", "Dunkel")
    val hapticsTitle get() = t("Haptic feedback", "Тактильный отклик", "Respuesta háptica", "Haptisches Feedback")
    val hapticsDescription get() = t("Subtle One UI vibration feedback on toggles and taps.", "Лёгкая вибрация при нажатии кнопок и переключателей.", "Vibración sutil al pulsar controles.", "Subtile Vibration bei Schaltern und Taps.")
    val appLanguageTitle get() = t("App language", "Язык приложения", "Idioma de la app", "App-Sprache")
    val appLanguageDescription get() = t("Override UI and notification channel language.", "Выбрать язык интерфейса и каналов LiveBridge.", "Elegir el idioma de la interfaz.", "App- und Kanalsprache festlegen.")
    val appLanguageSystem get() = t("System default", "Системный", "Predeterminado del sistema", "Systemstandard")
    val hideFromRecentsTitle get() = t("Hide from recent apps", "Скрывать из недавних", "Ocultar de recientes", "Aus Zuletzt verwendet ausblenden")
    val hideFromRecentsDescription get() = t("Hide LiveBridge in the system app switcher.", "Скрывать LiveBridge в меню недавних приложений.", "Oculta LiveBridge del selector reciente.", "Blendet LiveBridge im App-Umschalter aus.")
    val textFiltersTitle get() = t("Notification text filters", "Фильтры по тексту", "Filtros de texto", "Textfilter")
    val textFiltersDescription get() = t("Allow, exclude, or customize island text by keywords.", "Разрешать, исключать или настраивать текст островка.", "Permite, excluye o personaliza texto.", "Text nach Schlüsselwörtern filtern/anpassen.")
    val sourceChannelsTitle get() = t("Source notification channels", "Каналы источников", "Canales de origen", "Quellkanäle")
    val sourceChannelsDescription get() = t("Enable or block specific source notification channels.", "Выбирайте каналы уведомлений, доступные для конвертации.", "Activa o bloquea canales específicos.", "Einzelne Quellkanäle erlauben/sperren.")
    val wearOsTitle get() = t("Bridge to Wear OS", "Транслировать на Wear OS", "Enviar a Wear OS", "An Wear OS senden")
    val wearOsDescription get() = t("Allow LiveBridge notifications to bridge to paired watches.", "Разрешить отправку живых уведомлений на часы Wear OS.", "Permite enviar cápsulas a relojes Wear OS.", "Live-Benachrichtigungen an Wear OS senden.")
    val wearOsUnavailable get() = t("Requires Android 16+", "Требуется Android 16+", "Requiere Android 16+", "Erfordert Android 16+")
    val keepAliveForegroundTitle get() = t("Keep-alive foreground service", "Фоновая служба стабильности", "Servicio en primer plano", "Keep-Alive-Vordergrunddienst")
    val keepAliveForegroundDescription get() = t("Prevent aggressive background termination of the listener.", "Защищает службу уведомлений от выгрузки системой.", "Evita que el sistema cierre el servicio.", "Schützt vor Beendigung im Hintergrund.")
    val syncDndTitle get() = t("Sync with Do Not Disturb", "Синхронизация с «Не беспокоить»", "Sincronizar con No molestar", "Mit Nicht stören synchronisieren")
    val syncDndDescription get() = t("Pause notification conversion while DND is active.", "Приостанавливать конвертацию в режиме «Не беспокоить».", "Pausa la conversión en modo No molestar.", "Pausiert Umwandlung bei Nicht stören.")
    val preventDismissingTitle get() = t("Keep mirrored card on source dismiss", "Сохранять карточку после смахивания оригинала", "Mantener al descartar original", "Bei Quell-Schließung behalten")
    val preventDismissingDescription get() = t("Keep live card active if you dismiss the source notification.", "Не закрывать карточку при удалении исходного уведомления.", "Mantiene la cápsula si descartas el original.", "Behält Live-Karte nach Quell-Wisch.")
    val hideLockscreenContentTitle get() = t("Hide content on lock screen", "Скрывать содержимое на экране блокировки", "Ocultar en pantalla de bloqueo", "Auf Sperrbildschirm verbergen")
    val hideLockscreenContentDescription get() = t("Mask sensitive notification details while device is locked.", "Скрывать текст уведомлений на заблокированном экране.", "Oculta contenido sensible al estar bloqueado.", "Verbirgt Inhalte auf dem Sperrbildschirm.")
    val convertedSoundTitle get() = t("Converted notification sound", "Звук конвертированных уведомлений", "Sonido de notificación convertida", "Ton für umgewandelte Hinweise")
    val convertedSoundDescription get() = t("Play default notification sound for mirrored live cards.", "Воспроизводить звук при появлении карточки LiveBridge.", "Reproduce sonido para tarjetas convertidas.", "Spielt Ton für LiveBridge-Karten ab.")
    val perAppSoundTitle get() = t("Per-app notification sounds", "Свой звук для каждого приложения", "Sonido por aplicación", "Ton pro App")
    val perAppSoundDescription get() = t("Give each app its own channel and sound (matches the app's own sound or a custom tone in Per-app rules).", "Создаёт отдельный канал и звук для каждого приложения (звук источника или свой в правилах приложений).", "Asigna a cada app su propio canal y sonido (el de la app o uno personalizado en Ajustes por app).", "Gibt jeder App eigenen Kanal & Ton (App-Ton oder eigener Ton in App-Regeln).")
    val notificationSoundTitle get() = t("Notification sound", "Звук уведомления", "Sonido de notificación", "Benachrichtigungston")
    val soundDefaultOption get() = t("Follow default", "По умолчанию", "Seguir predeterminado", "Standard folgen")
    val soundDefaultDescription get() = t("Matches the app's own sound when per-app sounds are enabled.", "Использует звук самого приложения при включённых звуках для приложений.", "Usa el sonido de la app cuando el sonido por app está activo.", "Nutzt den App-Ton, wenn Ton pro App aktiviert ist.")
    val soundCustomOption get() = t("Custom sound", "Свой звук", "Sonido personalizado", "Eigener Ton")
    val soundPickPrompt get() = t("Tap to choose a notification tone", "Нажмите, чтобы выбрать звук", "Toca para elegir un tono", "Tippen, um einen Ton zu wählen")
    val soundSilentOption get() = t("Silent", "Без звука", "Silencio", "Lautlos")
    val interactiveActionsTitle get() = t("Interactive actions", "Интерактивные действия", "Acciones interactivas", "Interaktive Aktionen")
    val interactiveActionsDescription get() = t("Show Reply, Mark as read, Complete, Snooze, and Cancel buttons on live notifications.", "Показывать кнопки Ответить, Прочитано, Выполнено, Отложить и Отмена на живых уведомлениях.", "Muestra botones Responder, Marcar como leído, Completar, Posponer y Cancelar.", "Zeigt Antworten, Gelesen, Erledigt, Schlummern und Abbrechen auf Live-Karten.")
    val pillColorTitle get() = t("Live pill & accent color", "Цвет капсулы и акцента", "Color de cápsula y acento", "Kapsel- & Akzentfarbe")
    val colorDefaultOption get() = t("Default (One UI Blue)", "По умолчанию (One UI Blue)", "Predeterminado (Azul One UI)", "Standard (One UI Blau)")
    val colorAutoOption get() = t("Match app color", "Цвет приложения", "Color de la aplicación", "App-Farbe übernehmen")
    val colorAutoDescription get() = t("Automatically picks the notification or app icon accent color.", "Автоматически подбирает цвет из уведомления или значка приложения.", "Elige automáticamente el color de la notificación o del icono.", "Übernimmt automatisch die Benachrichtigungs- oder App-Symbolfarbe.")
    val colorCustomOption get() = t("Custom color", "Свой цвет", "Color personalizado", "Eigene Farbe")
    val colorHueLabel get() = t("Hue", "Оттенок", "Tono", "Farbton")
    val colorSaturationLabel get() = t("Saturation", "Насыщенность", "Saturación", "Sättigung")
    val colorBrightnessLabel get() = t("Brightness", "Яркость", "Brillo", "Helligkeit")
    val colorHexLabel get() = t("Hex", "HEX", "Hex", "Hex")
    val colorPreviewLabel get() = t("Now Bar preview", "Предпросмотр Now Bar", "Vista previa Now Bar", "Now Bar Vorschau")
    val convertedVibrationTitle get() = t("Converted notification vibration", "Вибрация конвертированных уведомлений", "Vibración de notificación convertida", "Vibration für Hinweise")
    val convertedVibrationDescription get() = t("Vibrate when a mirrored notification is posted.", "Вибрировать при публикации живого уведомления.", "Vibra al publicar una tarjeta convertida.", "Vibriert bei neuen Live-Karten.")
    val disableHintsTitle get() = t("Disable UI hints", "Отключить подсказки", "Desactivar sugerencias", "Hinweise deaktivieren")
    val disableHintsDescription get() = t("Hide inline guidance banners throughout the app.", "Скрывать поясняющие подсказки в интерфейсе.", "Oculta mensajes de ayuda.", "Blendet Hilfehinweise aus.")
    val conversionLogTitle get() = t("Conversion log", "Журнал конвертаций", "Registro de conversiones", "Umwandlungsprotokoll")
    val conversionLogDescription get() = t("Record recent converted notifications for inspection.", "Сохранять историю преобразованных уведомлений.", "Guarda el historial de conversiones.", "Zeichnet letzte Umwandlungen auf.")
    val logLengthTitle get() = t("Maximum log size", "Размер журнала", "Tamaño máximo del registro", "Maximale Protokollgröße")
    val logLengthDescription get() = t("Oldest records are trimmed once this limit is reached.", "Старые записи удаляются при превышении лимита.", "Los registros antiguos se eliminan al superar el límite.", "Ältere Einträge werden bei Erreichen entfernt.")
    val clearConversionLogTitle get() = t("Clear conversion log", "Очистить журнал конвертаций", "Borrar registro de conversiones", "Umwandlungsprotokoll löschen")
    val clearConversionLogDescription get() = t("Erase all recorded notification conversions.", "Удалить все сохранённые записи конвертаций.", "Elimina todas las conversiones guardadas.", "Alle gespeicherten Umwandlungen löschen.")
    val settingsSaveError get() = t("Could not save setting", "Не удалось сохранить настройку", "No se pudo guardar", "Speichern fehlgeschlagen")

    // Source channels & text filters
    val sourceChannelsEmpty get() = t("No source channels observed yet. Trigger notifications from apps first.", "Каналы ещё не зафиксированы. Дождитесь уведомлений от приложений.", "Aún no hay canales registrados.", "Noch keine Quellkanäle erfasst.")
    val sourceChannelsError get() = t("Could not load source channels", "Не удалось загрузить каналы", "Error al cargar canales", "Quellkanäle nicht ladbar")
    val filterAllApps get() = t("All apps (global)", "Все приложения (общий)", "Todas las apps (global)", "Alle Apps (global)")
    val filterAllowWords get() = t("Must contain (one phrase per line)", "Должно содержать (строка = фраза)", "Debe contener (una por línea)", "Muss enthalten (eine pro Zeile)")
    val filterMatchAll get() = t("Require all allowed phrases", "Требовать все разрешённые фразы", "Exigir todas las frases", "Alle erlaubten verlangen")
    val filterDenyWords get() = t("Do not convert if it contains", "Не конвертировать, если содержит", "No convertir si contiene", "Nicht umwandeln bei")
    val filterTemplateTitle get() = t("Custom island text (optional)", "Свой текст островка (опционально)", "Texto de cápsula personalizado", "Eigener Kapseltext (optional)")
    val filterTemplateHelp get() = t("Variables: {title}, {text}, {app}. Leave blank to use default.", "Переменные: {title}, {text}, {app}. Пусто = стандартный вид.", "Variables: {title}, {text}, {app}.", "Variablen: {title}, {text}, {app}.")
    val filterHelp get() = t("Case-insensitive matching. Exclusions take priority.", "Регистр не важен. Запрещённые слова имеют приоритет.", "Sin distinción de mayúsculas.", "Groß-/Kleinschreibung ignoriert.")

    // Backup & Restore
    val exportLiveBridgeSettingsTitle get() = t("Export settings (.lbst)", "Экспорт настроек (.lbst)", "Exportar ajustes (.lbst)", "Einstellungen exportieren (.lbst)")
    val importLiveBridgeSettingsTitle get() = t("Import settings (.lbst)", "Импорт настроек (.lbst)", "Importar ajustes (.lbst)", "Einstellungen importieren (.lbst)")
    val importFromDebugTitle get() = t("Import from clipboard JSON", "Импорт JSON из буфера", "Importar JSON del portapapeles", "Aus Zwischenablage importieren")
    val liveBridgeSettingsExported get() = t("Backup saved to Downloads", "Копия сохранена в Загрузки", "Copia guardada en Descargas", "Backup in Downloads gespeichert")
    val liveBridgeSettingsExportFailed get() = t("Failed to export backup", "Ошибка экспорта резервной копии", "Error al exportar copia", "Backup-Export fehlgeschlagen")
    val liveBridgeSettingsImported get() = t("Settings restored", "Настройки восстановлены", "Ajustes restaurados", "Einstellungen wiederhergestellt")
    val liveBridgeSettingsImportFailed get() = t("Invalid backup file", "Неверный файл резервной копии", "Archivo de copia no válido", "Ungültige Sicherungsdatei")
    val copyOldDebugJsonFirst get() = t("Copy valid JSON to clipboard first", "Сначала скопируйте корректный JSON", "Copia primero un JSON válido", "Zuerst gültiges JSON kopieren")

    // Support
    val supportIntroTitle get() = t("Keep LiveBridge growing", "Поддержите развитие LiveBridge", "Apoya a LiveBridge", "LiveBridge unterstützen")
    val supportIntroBody get() = t("LiveBridge is open-source and crafted for Samsung One UI Live Updates.", "LiveBridge — открытый проект для интеграции уведомлений с One UI Now Bar.", "Proyecto de código abierto para Samsung Now Bar.", "Open-Source-Projekt für Samsung One UI Live Updates.")
    val supportBoostyTitle get() = "Boosty"
    val supportBoostySubtitle get() = t("Support the original project author", "Поддержать автора проекта", "Apoyar al autor", "Projektautor unterstützen")
    val supportDiscussTitle get() = t("Telegram Community", "Сообщество Telegram", "Comunidad en Telegram", "Telegram-Community")
    val supportDiscussSubtitle get() = "@livebridge_dev"
    val supportGithubTitle get() = t("GitHub Repository", "Репозиторий GitHub", "Repositorio en GitHub", "GitHub-Repository")
    val supportGithubSubtitle get() = "Nessuno6/livebridge"

    // Report Bug
    val copyDebugJsonTitle get() = t("Copy debug JSON", "Копировать отладочный JSON", "Copiar JSON de depuración", "Debug-JSON kopieren")
    val copyDebugJsonDescription get() = t("Includes device info, permissions, and current rules (no notification content).", "Содержит параметры устройства, права и правила (без текстов уведомлений).", "Incluye dispositivo, permisos y reglas.", "Enthält Gerätedaten, Rechte und Regeln.")
    val openGithubPageTitle get() = t("Open GitHub Issues", "Открыть GitHub Issues", "Abrir GitHub Issues", "GitHub Issues öffnen")
    val openGithubPageDescription get() = t("File a bug report on Nessuno6/livebridge.", "Создать отчёт об ошибке в репозитории Nessuno6/livebridge.", "Reporta un fallo en GitHub.", "Fehlerbericht auf GitHub erstellen.")
    val autoCopyDebugJsonTitle get() = t("Auto-copy debug JSON", "Автокопирование JSON", "Copiado automático", "Debug-JSON automatisch kopieren")
    val autoCopyDebugJsonDescription get() = t("Copy diagnostics automatically before opening GitHub Issues.", "Копировать диагностику автоматически перед переходом на GitHub.", "Copia el diagnóstico antes de abrir GitHub.", "Kopiert Diagnose automatisch vor dem Öffnen.")
    val bugReportCopied get() = t("Debug JSON copied", "Отладочный JSON скопирован", "JSON de depuración copiado", "Debug-JSON kopiert")
    val bugReportCopyFailed get() = t("Failed to copy debug JSON", "Не удалось скопировать JSON", "Error al copiar JSON", "Kopieren fehlgeschlagen")

    companion object {
        fun forTag(preferenceTag: String): AppStrings {
            val sysLang = Locale.getDefault().language.lowercase(Locale.ROOT)
            val normalized = preferenceTag.trim().lowercase(Locale.ROOT)
            val resolved = when {
                normalized.isBlank() || normalized == "system" -> sysLang
                normalized.startsWith("pt") -> "pt-br"
                normalized.startsWith("zh") -> "zh"
                else -> normalized.substringBefore('-')
            }
            return AppStrings(resolved)
        }
    }
}
