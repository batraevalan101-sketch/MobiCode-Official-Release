package com.mobicode.agent.ui

/**
 * All NEW user-visible strings (the project has no localisation mechanism; 0.1 hard-coded Russian in Compose).
 * Strings that already existed in 0.1 are kept character-for-character – see docs/compatibility.md §5.
 */
object S {
    // ---- unchanged from 0.1
    const val APP = "MobiCode"
    const val NEW_CHAT = "Новый чат"
    const val SETTINGS = "Настройки"
    const val STOP = "Стоп"
    const val SEND = "Отправить"
    const val TASK_HINT = "Задача для агента"
    const val EMPTY = "Опиши задачу. Агент прочитает файлы, изменит их и запустит команды в рабочей папке."
    const val API_KEY = "API-ключ"
    const val BASE_URL = "Base URL (OpenAI-совместимый)"
    const val MODEL = "Модель"
    const val WORKSPACE = "Рабочая папка"
    const val GRANT_FILES = "Выдать доступ ко всем файлам"
    const val SAVE = "Сохранить"

    // ---- new (0.2)
    const val MENU = "Меню чатов"
    const val SEARCH_CHATS = "Поиск по чатам"
    const val PALETTE = "Командная палитра"
    const val PALETTE_HINT = "Чат, действие или настройка…"
    const val NO_CHATS = "Пока нет чатов. Первый запрос создаст чат."
    const val NOTHING_FOUND = "Ничего не найдено"
    const val RENAME = "Переименовать"
    const val PIN = "Закрепить"
    const val UNPIN = "Открепить"
    const val DUPLICATE = "Дублировать"
    const val EXPORT_MD = "Экспорт в Markdown"
    const val EXPORT_JSON = "Экспорт в JSON"
    const val ARCHIVE = "Архивировать"
    const val DELETE = "Удалить"
    const val CANCEL = "Отмена"
    const val CONFIRM = "Подтвердить"
    const val OK = "Готово"
    const val MORE = "Действия с чатом"
    const val DELETE_CHAT_TITLE = "Удалить чат?"
    const val DELETE_CHAT_TEXT = "Переписка будет удалена с устройства без возможности восстановления."
    const val COPY = "Копировать"
    const val COPIED = "Скопировано"
    const val REPEAT = "Повторить запрос"
    const val EDIT = "Править и отправить заново"
    const val WORKING = "Агент работает…"
    const val ARGS = "Аргументы"
    const val RESULT = "Результат"
    const val RUNNING = "выполняется"
    const val MODEL_NO_KEY = "нет API-ключа"
    const val NEW_CHAT_TITLE = "Новый чат"
    val SUGGESTIONS = listOf("Покажи структуру проекта", "Найди все TODO в коде", "Создай README.md с описанием проекта")

    // memory
    const val MEMORY = "Память"
    const val MEMORY_OFF = "Память отключена"
    const val MEMORY_ON_TITLE = "Использовать память из прошлых чатов"
    const val MEMORY_THIS_CHAT = "Использовать в этом чате"
    const val MEMORY_FORGET_ONCE = "Без памяти (один раз)"
    const val MEMORY_SOURCES = "Источники"
    const val MEMORY_EMPTY = "Пока нет сохранённых сводок. Они появятся после завершённых запросов, когда память включена."
    const val MEMORY_REBUILD = "Собрать из существующих чатов"
    const val MEMORY_EXPORT = "Экспорт памяти (JSON)"
    const val MEMORY_CLEAR = "Очистить всю память"
    const val MEMORY_CLEAR_TEXT = "Все сохранённые сводки будут удалены. Чаты останутся."
    const val MEMORY_CONSENT_TITLE = "Включить память?"
    const val MEMORY_CONSENT_TEXT =
        "Приложение будет сохранять короткие сводки ваших чатов на этом устройстве. " +
        "Когда память включена, до нескольких сводок (около 400 токенов) добавляются в системный промпт каждого нового запроса " +
        "и отправляются вашему LLM-провайдеру вместе с запросом. " +
        "Включить и выключить можно в любой момент, всю память можно экспортировать или стереть."
    const val MEMORY_ENABLE = "Включить"
    const val MEMORY_EDIT_TITLE = "Сводка чата"
    const val MEMORY_PRIVACY = "Хранится только на устройстве. В запрос уходит блок <memory_context>."

    // settings
    const val SECTION_CONNECTION = "Подключение"
    const val SECTION_WORKSPACE = "Файлы"
    const val SECTION_LOOK = "Оформление"
    const val SECTION_MODULES = "Модули"
    const val THEME = "Тема"
    const val THEME_SYSTEM = "Системная"
    const val THEME_LIGHT = "Светлая"
    const val THEME_DARK = "Тёмная"
    const val MODULE_CHATS = "История чатов"
    const val MODULE_CHATS_SUB = "Каждый разговор сохраняется отдельным чатом. Выключено — приложение работает как версия 0.1."
    const val MODULE_MEMORY = "Модуль памяти"
    const val MODULE_MEMORY_SUB = "Сводки прошлых чатов. Само использование памяти по умолчанию выключено."
    const val MEMORY_LLM = "Сводки через LLM"
    const val MEMORY_LLM_SUB = "Дополнительный запрос к модели после каждого хода. По умолчанию — офлайн-эвристика."
    const val SHOW_KEY = "Показать ключ"
    const val HIDE_KEY = "Скрыть ключ"
    const val DEFAULT_PREFIX = "По умолчанию: "
    const val NEEDS_ANDROID_11 = "На этой версии Android отдельное разрешение не требуется."

    /** 1 источник, 2–4 источника, 5+ / 11–14 источников. */
    fun sources(n: Int) = "$n " + plural(n, "источник", "источника", "источников")
    fun chats(n: Int) = "$n " + plural(n, "чат", "чата", "чатов")

    fun plural(n: Int, one: String, few: String, many: String): String {
        val m100 = n % 100; val m10 = n % 10
        return when { m100 in 11..14 -> many; m10 == 1 -> one; m10 in 2..4 -> few; else -> many }
    }

    fun memoryBadge(n: Int) = "использована память: ${sources(n)}"
    fun memoryStatus(chats: Int, tokens: Int) = "Память: ${chats(chats)}, ~$tokens токенов"
}
