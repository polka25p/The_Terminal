# SDD: The Terminal

## 1. Огляд і глосарій

The Terminal — це асинхронний хаб технічного контенту та IT-новин для розробників, побудований як двоконтурна архітектурна система на базі одного Telegram-бота з рольовим розмежуванням доступу (RBAC: `USER` та `ADMIN`) та одного публічного Telegram-каналу. Користувачі покроково формують структуровані публікації у фіксованих технічних рубриках через машину скінченних станів (FSM), переглядають власну історію та статистику, а читачі каналу залишають інлайн-реакції під опублікованими матеріалами. Матеріали зберігаються в локальній базі даних PostgreSQL 15+ за допомогою чистого JDBC з пулом з'єднань HikariCP та проходять інлайн-модерацію адміністратором (схвалення, відхилення з причиною, тимчасове блокування та розблокування авторів). Застосунок реалізовано на платформі Java 21 без застосування сторонніх високорівневих фреймворків (таких як Spring чи Hibernate).

**Поза скоупом поточної версії:** Веб-інтерфейс на базі сервлетів чи JSP, повнотекстовий пошук контенту (Elasticsearch / `pg_trgm`), коментування постів безпосередньо через інтерфейс бота, контейнеризація в Docker на стадії підготовки до екзамену.

**Глосарій:**

| Термін | Значення в цьому документі |
|--------|----------------------------|
| FSM (Finite State Machine) | Машина скінченних станів; механізм покрокового збереження стану діалогу користувача (`UserState`) в оперативній пам'яті під час формування публікації або зміни нікнейму. |
| PostDraft | Незмінний (`record`) об'єкт-чернетка в пам'яті бекенду, куди записуються проміжні поля автора до моменту фінального підтвердження. |
| RBAC | Role-Based Access Control; механізм розмежування доступних команд, кнопок і callback-дій на основі Telegram ID та ролі (`USER`, `ADMIN`). |
| Long Polling | Метод взаємодії з Telegram Bot API, за якого бекенд самостійно циклічно опитує сервери Telegram на наявність нових подій (`Update`). |
| Публічний канал | Окремий цільовий Telegram-канал, куди бот-адміністратор автоматично транслює схвалені записи з інлайн-кнопками реакцій. |
| HikariCP | Високопродуктивний пул з'єднань із базою даних на рівні JDBC. |

## 2. Функціональні вимоги

| ID | User story | Пріоритет | Статус |
|----|------------|-----------|--------|
| US-1 | Як **користувач**, я хочу надіслати команду `/start`, зареєструватися в системі та налаштувати публічний підпис (псевдонім, `@username` або `Anonymous`). | Must | Реалізовано |
| US-2 | Як **користувач**, я хочу через `/new_post` або кнопку меню покроково ввести рубрику, заголовок, текст та опціональний URL (із можливістю повертатися на крок назад), щоб сформувати заявку. | Must | Реалізовано |
| US-3 | Як **користувач**, я хочу переглянути HTML-прев'ю сформованої картки перед відправкою, щоб підтвердити, повернутись або скасувати публікацію. | Must | Реалізовано |
| US-4 | Як **адміністратор**, я хочу отримувати картку нової заявки в особистий чат і переглядати чергу модерації з кнопками `[Опублікувати]`, `[Відхилити]` та `[Бан на 24 год]`. | Must | Реалізовано |
| US-5 | Як **адміністратор**, я хочу при натисканні `[Опублікувати]` атомарно заблокувати пост (`PUBLISHING`), опублікувати його в канал і зберегти `telegram_message_id` у БД зі статусом `APPROVED` (або відкотити в `PENDING` при збої). | Must | Реалізовано |
| US-6 | Як **користувач**, я хочу отримувати сповіщення від бота при схваленні, відхиленні (із причиною), блокуванні або розблокуванні мого акаунта. | Should | Реалізовано |
| US-7 | Як **користувач**, я хочу надіслати `/cancel` або натиснути `[Скасувати]` на будь-якому кроці введення, щоб очистити чернетку та вийти з режиму створення. | Should | Реалізовано |
| US-8 | Як **користувач**, я хочу через `🗂 Мої пости` (`/my_posts`) бачити пагіновану історію власних публікацій, їхні статуси, посилання на канал та причини відхилення. | Could | Реалізовано |
| US-9 | Як **читач каналу**, я хочу натискати інлайн-кнопки реакцій (`🔥`, `💡`, `👎`) під опублікованим постом із миттєвим перемиканням та оновленням лічильників. | Should | Реалізовано |
| US-10 | Як **адміністратор**, я хочу вказувати причину відхилення поста зі списку (або відхиляти без причини), бачити список заблокованих користувачів (`🔓 Заблоковані`) і знімати бани. | Should | Реалізовано |
| US-11 | Як **користувач / адміністратор**, я хочу переглядати статистику публікацій і реакцій за 5 періодами (тиждень, минулий тиждень, місяць, минулий місяць, весь час), включно з лідербордом авторів для адміна. | Could | Реалізовано |

## 3. Нефункціональні вимоги

| ID | Категорія | Вимога (з метрикою) |
|----|-----------|---------------------|
| NFR-1 | Продуктивність | Час обробки вхідного повідомлення від Telegram до відправки відповіді користувачу не перевищує 350 мс (p95) при роботі з локальною БД. |
| NFR-2 | Надійність пулу | Час отримання з'єднання з HikariCP (`connectionTimeout`) ≤ 2000 мс (`maximumPoolSize = 15`, `minimumIdle = 2`); відсутність витоків з'єднань завдяки суворому використанню `try-with-resources`. |
| NFR-3 | Цілісність даних | Модерація публікації захищена від гонки станів атомарним переходом `PENDING → PUBLISHING`, відкатом у `PENDING` при збої Telegram API та транзакційним `approveAndPublish` (`commit` / `rollback`). |
| NFR-4 | Безпека (RBAC та HTML) | Усі адмін-дії (`CallbackData.Action#isAdminOnly()` та адмін-кнопки меню) верифікуються через `UserService#isAdmin`; користувацький текст екранується через `HtmlEscaper`; діє sliding-window rate limit (≤ 3 заявки/год) і заборона бану адміністраторів. |
| NFR-5 | Сумісність стеку | Додаток компілюється та запускається на Java 21 (preview-фічі вимкнено) з підключенням до PostgreSQL 15+. |
| NFR-6 | Масштаб сесій | Збереження FSM-сесій, чернеток, ID останньої підказки та лічильників rate-limit у пам'яті через `ConcurrentHashMap` стабільно витримує сотні одночасних активних користувачів без перевищення 64 MB Heap. |

## 4. Архітектура

Архітектура реалізована за класичним **4-шаровим модульним принципом** (`Presentation → Service → DAO/Persistence → Model`) без сторонніх IoC/DI контейнерів. Увесь граф залежностей ініціалізується в `AppContext` (Composition Root), де `DelegatingMessageSender` (патерн Proxy) розриває циклічну залежність між `TerminalBot` та `UpdateRouter`.

```mermaid
flowchart TD
    TelegramServer["Telegram Bot API Cloud"] <-->|Long Polling / HTTPS| TelegramBot["TerminalBot (Adapter → MessageSender)"]

    subgraph Presentation ["Presentation Layer (ua.terminal.bot)"]
        TelegramBot --> UpdateRouter["UpdateRouter (RBAC & Dispatch)"]
        UpdateRouter --> UserHandler["UserCommandHandler"]
        UpdateRouter --> WizardHandler["PostWizardHandler"]
        UpdateRouter --> StatsHandler["StatsHandler"]
        UpdateRouter --> ReactHandler["ReactionCallbackHandler"]
        UpdateRouter --> AdminHandler["AdminCallbackHandler"]
        UserHandler <--> SessionMgr["SessionManager (In-Memory FSM & Rate Limit)"]
        WizardHandler <--> SessionMgr
    end

    subgraph Service ["Service / Business Layer (ua.terminal.service)"]
        UserHandler --> UserService["UserService"]
        UserHandler --> PostService["PostService"]
        WizardHandler --> PostService
        StatsHandler --> StatsService["StatsService (Facade)"]
        ReactHandler --> ReactionService["ReactionService"]
        AdminHandler --> ModerationService["ModerationService (Strategy: ChannelPublisher)"]
        AdminHandler --> UserService
        AdminHandler --> PostService
        AdminHandler --> ReactionService
    end

    subgraph Persistence ["Persistence Layer (ua.terminal.dao)"]
        UserService --> UserDao["UserDaoJdbc"]
        PostService --> PostDao["PostDaoJdbc"]
        ModerationService --> PostDao
        ReactionService --> ReactionDao["ReactionDaoJdbc"]
        StatsService --> UserDao
        StatsService --> PostDao
        StatsService --> ReactionDao
        UserDao <--> DataSource["DatabaseConfig (HikariCP Singleton)"]
        PostDao <--> DataSource
        ReactionDao <--> DataSource
    end

    DataSource <-->|Clean JDBC / TCP 5432| PostgresDB[("PostgreSQL 15+ (Local Engine)")]
```

**Компоненти:**

- **Main & AppContext** — точка входу (`Main` із graceful shutdown hook для закриття пулу БД) та Composition Root (`AppContext`), що зв'язує всі шари через конструкторну ін'єкцію та `DelegatingMessageSender` (Proxy).
- **TerminalBot & MessageSender** — адаптер поверх `TelegramLongPollingBot`, який ізолює бізнес-хендлери від бібліотеки `telegrambots` (відправка, редагування, видалення повідомлень і відповіді на callback-и).
- **UpdateRouter** — центральний маршрутизатор вхідних `Update`, перевірка банів (з винятком для адміністраторів) та RBAC-контроль (`isAdminOnly()`).
- **SessionManager** — потокобезпечний менеджер станів FSM (`UserState`), чернеток (`PostDraft`), ID останніх промпт-повідомлень майстра та sliding-window rate limiter (3 пости/год) на базі `ConcurrentHashMap`.
- **Handlers (`UserCommandHandler`, `PostWizardHandler`, `StatsHandler`, `ReactionCallbackHandler`, `AdminCallbackHandler`)** та **View (`KeyboardFactory`, `PostMessageFormatter`, `HtmlEscaper`)** — презентаційний шар, валідація введення та формування HTML-повідомлень і клавіатур.
- **Services (`UserService`, `PostService`, `ModerationService`, `ReactionService`, `StatsService`)** — шар бізнес-логіки, агрегація аналітики та керування життєвим циклом публікації через стратегію `ModerationService.ChannelPublisher`.
- **DAO (`UserDaoJdbc`, `PostDaoJdbc`, `ReactionDaoJdbc`) & DatabaseConfig** — рівень доступу до PostgreSQL на чистому JDBC (`PreparedStatement`) із централізованим пулом HikariCP.

## 5. Модель даних

```mermaid
erDiagram
    USERS ||--o{ POSTS : "creates"
    POSTS ||--o{ POST_REACTIONS : "receives"

    USERS {
        bigint id PK
        bigint telegram_id UK
        varchar username
        varchar display_name
        varchar role
        timestamptz banned_until
        text ban_reason
        timestamptz created_at
    }
    POSTS {
        bigint id PK
        bigint author_id FK
        varchar category
        varchar title
        text content
        text source_url
        varchar status
        text rejection_reason
        bigint telegram_message_id
        timestamptz created_at
        timestamptz published_at
    }
    POST_REACTIONS {
        bigint id PK
        bigint post_id FK
        bigint user_telegram_id
        varchar reaction_type
        timestamptz created_at
    }
```

Категорії (`RELEASE`, `NEWS`, `DISCUSS`, `TIL`), статуси (`PENDING`, `PUBLISHING`, `APPROVED`, `REJECTED`) та типи реакцій (`FIRE`, `INSIGHTFUL`, `DISLIKE`) зафіксовані через `CHECK`-обмеження та Java-`enum`, що спрощує SQL-запити в чистому JDBC без зайвих `JOIN`. У таблиці `post_reactions` унікальний ключ `(post_id, user_telegram_id)` гарантує одну активну реакцію від одного користувача на пост.

## 6. Ключові сценарії

### 6.1. Покрокове створення публікації користувачем (FSM Flow)

Сценарій демонструє проходження 4-крокового майстра в `PostWizardHandler` із перевіркою rate-limit, автоматичним видаленням попередньої промпт-підказки, можливістю кроку «Назад» та збереженням поста в БД зі статусом `PENDING`.

```mermaid
sequenceDiagram
    actor User as Користувач
    participant Bot as TerminalBot
    participant Router as UpdateRouter
    participant Wizard as PostWizardHandler
    participant FSM as SessionManager
    participant PostSvc as PostService
    participant PostDao as PostDaoJdbc
    participant DB as PostgreSQL

    User->>Bot: 📝 Запропонувати пост (/new_post)
    Bot->>Router: route(Update)
    Router->>Wizard: startWizard(userId)
    Wizard->>FSM: canSubmitPost(userId, now)
    Wizard->>FSM: saveDraft(empty) & setState(AWAITING_CATEGORY)
    Wizard-->>User: Крок 1/4: Оберіть рубрику [RELEASE, NEWS, DISCUSS, TIL]

    User->>Bot: Callback cat_RELEASE
    Bot->>Router: route(CallbackQuery)
    Router->>Wizard: handleCategorySelected(ctx, "RELEASE")
    Wizard->>FSM: saveDraft(withCategory) & setState(AWAITING_TITLE)
    Wizard-->>User: Крок 2/4: Введіть заголовок (до 200 символів)

    User->>Bot: Текст заголовка
    Bot->>Router: route(Update)
    Router->>Wizard: handleTextStep(user, text)
    Wizard->>FSM: saveDraft(withTitle) & setState(AWAITING_CONTENT)
    Wizard-->>User: Крок 3/4: Введіть основний текст (до 3500 символів)

    User->>Bot: Текст публікації
    Bot->>Router: route(Update)
    Router->>Wizard: handleTextStep(user, text)
    Wizard->>FSM: saveDraft(withContent) & setState(AWAITING_SOURCE_URL)
    Wizard-->>User: Крок 4/4: Посилання https://... або [Пропустити]

    User->>Bot: URL або Callback post_skip_url
    Wizard->>FSM: saveDraft(withSourceUrl) & setState(AWAITING_CONFIRMATION)
    Wizard-->>User: HTML-прев'ю картки + [Надіслати] / [Назад] / [Скасувати]

    alt Користувач підтверджує відправку
        User->>Bot: Callback post_confirm
        Router->>Wizard: handleConfirmPost(ctx, user)
        Wizard->>PostSvc: submitDraft(draft)
        PostSvc->>PostDao: save(PostRecord.newPending(...))
        PostDao->>DB: INSERT INTO posts (...) VALUES (..., 'PENDING')
        DB-->>PostDao: PostRecord (generated id)
        Wizard->>FSM: recordSubmission & resetSession(userId)
        Wizard-->>User: Пост #id надіслано на модерацію!
        Wizard-->>Bot: Картка модерації адміністратору
    else Користувач скасовує створення
        User->>Bot: Callback post_cancel (/cancel)
        Wizard->>FSM: resetSession(userId)
        Wizard-->>User: Створення поста скасовано.
    end
```

### 6.2. Атомарна модерація та публікація в канал

Сценарій описує схвалення заявки адміністратором із захистом від подвійної публікації (`PENDING → PUBLISHING → APPROVED`) та відкатом у разі збою Telegram API.

```mermaid
sequenceDiagram
    actor Admin as Адміністратор
    participant Bot as TerminalBot
    participant Router as UpdateRouter
    participant AdminH as AdminCallbackHandler
    participant ModSvc as ModerationService
    participant PostDao as PostDaoJdbc
    participant DB as PostgreSQL
    participant Channel as Telegram Channel
    actor Author as Автор поста

    Admin->>Bot: Натискає [Опублікувати] (callback: approve_42)
    Bot->>Router: route(CallbackQuery)

    alt Перевірка RBAC неуспішна (isAdminOnly)
        Router-->>Admin: ⛔ Доступ заборонено
    else Перевірка RBAC успішна
        Router->>AdminH: handleApprove(ctx, 42)
        AdminH->>ModSvc: approveAndPublish(42, ChannelPublisher lambda)
        ModSvc->>PostDao: tryLockForPublishing(42)
        PostDao->>DB: UPDATE posts SET status='PUBLISHING' WHERE id=42 AND status='PENDING'
        DB-->>PostDao: locked = true

        ModSvc->>Channel: publishToChannel(post) → sendHtmlMessage(@channel, text, reactionsKeyboard)

        alt Помилка публікації в канал (TelegramApiException)
            Channel-->>ModSvc: Exception
            ModSvc->>PostDao: updateStatus(42, PENDING)
            PostDao->>DB: UPDATE posts SET status='PENDING' WHERE id=42
            ModSvc-->>AdminH: false
            AdminH-->>Admin: Пост уже промодеровано або сталася помилка
        else Публікація успішна
            Channel-->>ModSvc: telegramMessageId = 777
            ModSvc->>PostDao: approveAndPublish(42, 777)
            Note over PostDao,DB: Connection.setAutoCommit(false) + commit/rollback
            PostDao->>DB: UPDATE posts SET status='APPROVED', telegram_message_id=777, published_at=NOW() WHERE id=42
            PostDao-->>ModSvc: true
            ModSvc-->>AdminH: true
            AdminH-->>Admin: ✅ Пост #42 опубліковано в канал!
            AdminH-->>Author: 🎉 Ваш пост схвалено та опубліковано у @channel!
        end
    end
```

## 7. Ескіз API (Команди та Callback-протокол)

Взаємодія із системою здійснюється через Telegram Bot API у формі команд, кнопок Reply-клавіатури, текстових повідомлень FSM та типізованих `CallbackData`.

| Тип | Команда / Callback | Призначення | Доступ |
|-----|--------------------|-------------|--------|
| Message | `/start` | Реєстрація, налаштування публічного нікнейму та показ головного меню. | Усі |
| Message | `/cancel` | Скидання активного кроку FSM та очищення сесії з пам'яті. | Усі |
| Message | `📝 Запропонувати пост` / `/new_post` | Старт 4-крокового майстра створення публікації. | USER, ADMIN |
| Message | `🗂 Мої пости` / `/my_posts` | Перегляд власних заявок із пагінацією. | USER, ADMIN |
| Message | `📊 Моя статистика` / `/stats` | Особиста статистика публікацій і реакцій. | USER, ADMIN |
| Message | `🎭 Змінити нікнейм` | Перехід у стан `AWAITING_DISPLAY_NAME` для зміни підпису. | USER, ADMIN |
| Message | `🛠 Черга модерації` / `/pending` | Виведення карток усіх `PENDING`-постів на модерацію. | Тільки ADMIN |
| Message | `📈 Аналітика каналу` | Загальна статистика каналу, топ-рубрика й топ авторів. | Тільки ADMIN |
| Message | `🔓 Заблоковані` | Перегляд списку активних банів із кнопками розблокування. | Тільки ADMIN |
| Callback | `nick_username`, `nick_anon`, `nick_cancel` | Вибір або скасування зміни публічного підпису. | USER, ADMIN |
| Callback | `cat_<CATEGORY>`, `post_skip_url`, `post_back`, `post_confirm`, `post_cancel` | Навігація та керування кроками FSM-майстра. | USER, ADMIN |
| Callback | `myposts_<page>`, `ustats_<PERIOD>`, `close_view` | Пагінація постів, перемикання періодів статистики, закриття перегляду. | USER, ADMIN |
| Callback | `react_<postId>_<REACTION_TYPE>` | Перемикання реакцій (`FIRE`, `INSIGHTFUL`, `DISLIKE`) під постом у каналі. | Усі читачі |
| Callback | `approve_<postId>` | Атомарна публікація поста в канал і переведення в `APPROVED`. | Тільки ADMIN |
| Callback | `reject_menu_<postId>`, `reject_do_<postId>_<REASON>`, `reject_back_<postId>` | Відкриття меню причин відмови, підтвердження відхилення, повернення до картки. | Тільки ADMIN |
| Callback | `ban24_<postId>`, `unban_<userId>`, `astats_<PERIOD>` | Бан автора на 24 год (із захистом від бану адмінів), розбан, адмін-статистика. | Тільки ADMIN |

## 8. Ризики та альтернативи

**Ризики:**

| Ризик | Імовірність | Вплив | Як пом'якшуємо |
|-------|-------------|-------|----------------|
| Втрата сесій FSM при перезапуску додатку | Середня | Низька | Чернетки живуть у пам'яті кілька хвилин; якщо чернетку не знайдено, бот коректно повідомляє користувача та пропонує почати заново. |
| Збій мережі під час публікації в канал або подвійне натискання `[Опублікувати]` | Середня | Висока | Пост атомарно блокується в `PUBLISHING` до виклику Telegram API; при помилці статус повертається в `PENDING`, а фіксація `APPROVED` виконується транзакційно. |
| Вичерпання пулу з'єднань HikariCP через незакриті з'єднання | Низька | Критичний | Усі `Connection`, `PreparedStatement` і `ResultSet` відкриваються виключно в `try-with-resources`; `connectionTimeout = 2000 мс`, `maximumPoolSize = 15`, graceful shutdown закриває пул через `Runtime.addShutdownHook`. |
| Перевищення ліміту довжини повідомлення Telegram (4096 символів) та поломка HTML-розмітки | Висока | Середня | Валідація довжини на етапі FSM: заголовок ≤ 200 символів, тіло поста ≤ 3500 символів (`PostWizardHandler`); обов'язкове екранування користувацького тексту через `HtmlEscaper`. |
| Спам-заявки або випадковий самобан адміністратора | Середня | Середня | Sliding-window rate limit (3 заявки/год у `SessionManager`); захист від бану адмінів у `AdminCallbackHandler` і виняток для адмінів у `UpdateRouter#isBlockedByBan`. |

**Розглянуті альтернативи:**

- **Spring Boot + Spring Data JPA замість чистої Java 21 / JDBC:** Відкинуто, оскільки мета проєкту — фундаментальне опанування чистої архітектури, явного керування залежностями (`AppContext`), пулу HikariCP та транзакційного JDBC без магії фреймворків.
- **Web-інтерфейс (JSP / Servlets) замість Telegram-бота:** Відкинуто через застарілість JSP і вищу практичну цінність асинхронного бота для формату новинного хабу.
- **Зберігання проміжних кроків FSM у PostgreSQL замість `ConcurrentHashMap`:** Відкинуто, щоб уникнути зайвого навантаження на БД від короткоживучих проміжних чернеток.
