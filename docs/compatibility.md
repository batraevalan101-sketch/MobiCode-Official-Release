# Контракт совместимости (0.1 → 0.2)

> **Происхождение.** В запросе был только `app-debug.apk` (версия 0.1), исходников не было. Контракт ниже составлен по самому APK:
> манифест, сигнатуры классов и декомпиляция (jadx). Метод `Agent.run` jadx не смог восстановить, поэтому цикл агента
> перечитан по байткоду инструкция за инструкцией. Пункты про `Tools`, цикл `Agent`, формат запроса к LLM, откат истории и аддитивные хуки закреплены JVM-тестами в `app/src/test`; `Prefs`, манифест и Android-часть `ChatVM` тестами **не** покрыты (для них нужен эмулятор/устройство).
> Исходный Kotlin автора **не** сохранился; код ядра в этом репозитории — восстановленный, а не оригинальный.

## 1. Что трогать нельзя («замороженное ядро»)

| Файл | Что зафиксировано |
|---|---|
| `Msg.kt` | `enum Kind { USER, ASSISTANT, TOOL, ERROR }`, `data class Msg(kind, text)` |
| `Prefs.kt` | SharedPreferences-файл **`agent`**, ключи и значения по умолчанию: `apiKey=""`, `baseUrl="https://api.openai.com/v1"`, `model="gpt-4o-mini"`, `workspace=""` |
| `Llm.kt` | `Llm(baseUrl, apiKey, model).chat(messages, tools): JSONObject` → `POST {baseUrl без хвостовых '/'}/chat/completions`, заголовок `Authorization: Bearer <key>`, тело ровно `{"model","messages","tools"}`, без стриминга; таймауты 30 с / 300 с; ошибка → `RuntimeException("HTTP <код>: <первые 500 символов>")`; результат — `choices[0].message` |
| `Tools.kt` | 6 инструментов и их JSON-схемы (порядок: `list_dir, read_file, write_file, edit_file, grep, bash`), лимит вывода 60 000, grep ≤ 200 совпадений / файлы < 1 МБ / строка ≤ 300, bash через `sh -c` в рабочей папке, таймаут 60 с, `[exit N]` / `[timeout, killed]`, песочница пути (`Path escapes workspace: …`), тексты ответов (`No such file`, `old_string not found`, `old_string matches N places; add more context`, `Unknown tool: …`, `Error: …`) |
| `Agent.kt` | системный промпт (дословно), `MAX_STEPS = 40`, структура истории, правила отката (см. §3) |
| `ChatVM.kt` | публичный API: `prefs`, `msgs`, `busy` (private set), `defaultWorkspace`, `send(text)`, `stop()`, `newChat()` |
| `AndroidManifest.xml` | `applicationId com.mobicode.agent`, `MainActivity` (exported, MAIN/LAUNCHER), разрешения `INTERNET` и `MANAGE_EXTERNAL_STORAGE`, `usesCleartextTraffic=true`, minSdk 26 / target 34 |

Рабочая папка по умолчанию: `(getExternalFilesDir(null) ?: filesDir)/workspace` — без изменений.

## 2. Что добавлено (только аддитивно)

| Где | Добавлено | Влияние при значениях по умолчанию |
|---|---|---|
| `Llm` | `var messageTransform: ((JSONArray)->JSONArray)?` и `complete(messages)` | `null` → тело запроса побайтно как в 0.1. `complete` вызывается только LLM-суммаризатором памяти (по умолчанию выключен) |
| `Agent` | `historyJson()`, `loadHistory(json)` | не вызываются, если модуль чатов выключен |
| `ChatVM` | слой «0.2 additive layer» (чаты, память, тема) | при выключенном `FEATURE_CHATS` `send/stop/newChat` идут по пути 0.1 |
| Хранилище | отдельные файлы: `filesDir/chats/*`, `filesDir/memory/memory.json`, prefs **`mobicode_features`** | prefs `agent` не затрагиваются |
| Манифест | иконка, `windowSoftInputMode=adjustResize`, `FileProvider` (только для экспорта) | разрешения не менялись |
| UI | весь слой представления заменён (`ui/`) | см. §5 |

## 3. Восстановленный цикл агента (`Agent.run`)

1. `history += {role:user, content:text}`; запомнить `safe = history.length`.
2. До 40 шагов: проверка отмены → `llm.chat(history, tools.schemas)` на `Dispatchers.IO`.
3. `content = null → ""`; `calls = message.tool_calls`, **пустой массив приравнен к отсутствию** (ход завершается).
4. `history += {role:assistant, content: (content пуст И есть calls) ? null : content, [tool_calls]}`.
5. Непустой (не blank) `content` → `emit(ASSISTANT)`. Нет `calls` → конец хода.
6. Для каждого вызова: `emit(TOOL, "<имя> <args.toString().take(200)>")`; разбор аргументов (`""`→`{}`; ошибка разбора → `{}`); `tools.run` на `Dispatchers.IO`; `emit(TOOL, "→ <результат.take(400)>")`; `history += {role:tool, tool_call_id, content: результат целиком}`.
7. После 40 шагов: `emit(ERROR, "Достигнут лимит в 40 шагов. Напиши «продолжай», чтобы идти дальше.")`.
8. `CancellationException` → откат истории до `safe` и проброс дальше. Любое другое исключение → откат до `safe` и `emit(ERROR, message ?: toString())`. Сообщение пользователя в истории **остаётся**.

`ChatVM.send`: проверки в порядке `busy → пустой текст → нет ключа/модели (ERROR «Укажи API-ключ и модель в настройках.»)`; затем `USER`, `busy=true`, рабочая папка из prefs или по умолчанию, запуск в `viewModelScope`; при отмене в список добавляется `ERROR «Остановлено.»`; `busy=false` в любом исходе.

## 4. Строки 0.1, сохранённые дословно
`MobiCode`, `Новый чат`, `Настройки`, `Стоп`, `Отправить`, `Задача для агента`, текст пустого экрана, подписи настроек (`API-ключ`, `Base URL (OpenAI-совместимый)`, `Модель`, `Рабочая папка`, `Выдать доступ ко всем файлам`, `Сохранить`) — константы в `ui/Strings.kt` (раздел «unchanged from 0.1»; тест `StringsTest` сверяет выборочно три из них).

## 5. Осознанные отличия от 0.1 (полный список)
1. **Весь визуальный слой переписан** (Compose-экраны 0.1 не восстанавливались: их вёрстка из байткода не воспроизводится, воссоздана по набору строк и используемых виджетов).
2. `ChatVM.agent` стал `var`: при смене чата создаётся новый `Agent`. Причина — в 0.1 «залипший» после `newChat()` цикл мог дописать «Остановлено.» в уже очищенный список; при нескольких чатах это испортило бы чужую историю.
3. При переключении чата `busy` сбрасывается сразу (в 0.1 после `newChat()` оставался `true`, пока старый запрос не вернётся — до 300 с).
4. Поле API-ключа маскируется (кнопка «Показать ключ»); текст в поле ввода не очищается, если запрос отклонён из-за отсутствия ключа; «Назад» в настройках возвращает в чат.
5. Добавлена иконка приложения; манифест получил `adjustResize` и `FileProvider`.

## 6. Фича-флаги

| Флаг | Где | По умолчанию | Выключено → |
|---|---|---|---|
| `FEATURE_CHATS` | `BuildConfig` + «Настройки → Модули → История чатов» | вкл | один безымянный чат в памяти, нет боковой панели, `newChat()` = `agent.reset()` — как 0.1 |
| `FEATURE_MEMORY` | `BuildConfig` + «Модуль памяти» | вкл (модуль доступен) | UI памяти скрыт, в запросах ничего не меняется |
| память «использовать» | панель «Память» | **выкл** (opt-in + согласие) | запрос идентичен 0.1 |
| сводки через LLM | «Настройки → Модули» | выкл | офлайн-эвристика |

Чтобы вернуть поведение 0.1 целиком, соберите с `FEATURE_CHATS=false`, `FEATURE_MEMORY=false` в `app/build.gradle.kts`.
