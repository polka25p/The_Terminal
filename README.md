# 📟 The Terminal

> Асинхронний хаб технічного контенту та IT-новин для розробників у форматі Telegram-бота з покроковим FSM-майстром публікацій, інлайн-модерацією, реакціями в каналі та аналітикою — написаний на **чистій Java 21 + JDBC + PostgreSQL** без Spring і ORM.

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.9+-C71A36?style=flat-square&logo=apachemaven&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15+-336791?style=flat-square&logo=postgresql&logoColor=white)
![HikariCP](https://img.shields.io/badge/HikariCP-7.1.0-2E7D32?style=flat-square)
![Telegram Bots](https://img.shields.io/badge/Telegram%20Bots%20API-6.9.7.1-26A5E4?style=flat-square&logo=telegram&logoColor=white)
![JUnit 5](https://img.shields.io/badge/JUnit-5.11.4-25A162?style=flat-square&logo=junit5&logoColor=white)

---

## ✨ Можливості

### 👤 Для авторів (USER)
- **Онбординг і публічний підпис** — вибір нікнейму (власний псевдонім, `@username` або `Anonymous`) із можливістю змінити його в будь-який момент.
- **4-кроковий FSM-майстер публікацій** — вибір рубрики (`🚀 RELEASE`, `📰 NEWS`, `💬 DISCUSS`, `💡 TIL`) → заголовок → текст → опціональне посилання на першоджерело → HTML-прев’ю з підтвердженням.
- **Комфортна навігація** — повернення на попередній крок (`⬅️ Назад`), миттєве скасування (`/cancel`), автоматичне видалення попередніх проміжних підказок, щоб чат залишався чистим.
- **Антиспам-ліміт** — sliding-window rate limiter у пам’яті: не більше **3 заявок на годину** від одного користувача.
- **🗂 Мої пости** — пагінована історія власних заявок зі статусами (`⏳ На модерації`, `✅ Опубліковано`, `❌ Відхилено`), прямими посиланнями на опубліковані пости в каналі та причинами відмови.
- **📊 Моя статистика** — персональна аналітика за 5 періодами (`Цей тиждень`, `Минулий тиждень`, `Цей місяць`, `Минулий місяць`, `Весь час`): кількість поданих/схвалених/відхилених постів, approval rate, сума реакцій та топ-пост.

### 📢 Для читачів каналу
- **Інтерактивні реакції під постами** — інлайн-кнопки `🔥`, `💡`, `👎` із миттєвим перерахунком лічильників (повторне натискання знімає реакцію, інша кнопка — перемикає її).

### 🛠 Для адміністраторів (ADMIN / RBAC)
- **Черга модерації** — інтерактивні картки нових заявок із реальним Telegram-профілем автора та його публічним підписом.
- **Надійна публікація в канал** — атомарне блокування `PENDING → PUBLISHING` перед відправкою в Telegram API та автоматичний відкат у `PENDING` при мережевому збої; після успіху — збереження `telegram_message_id` і миттєве сповіщення автора.
- **Відхилення з причиною** — вибір готової причини відмови або відхилення без причини з нотифікацією автора.
- **Керування банами** — 24-годинне блокування порушника прямо з картки модерації, перегляд активних блокувань (`🔓 Заблоковані`), дострокове розблокування в один клік та захист від блокування адміністраторів.
- **📈 Аналітика каналу** — зведена статистика по каналу за періодами: approval rate, черга модерації, топ-рубрика, топ-3 автори та найпопулярніший пост.

---

## 🛠 Технологічний стек

| Компонент | Технологія | Версія |
| :--- | :--- | :---: |
| Мова та платформа | Java (records, pattern matching, switch expressions) | 21 |
| Збірка | Apache Maven | 3.x |
| Telegram клієнт | `org.telegram:telegrambots` (Long Polling) | 6.9.7.1 |
| База даних | PostgreSQL (`org.postgresql:postgresql`) | 15+ / driver 42.7.15 |
| Пул з’єднань | HikariCP (чистий JDBC, `PreparedStatement`) | 7.1.0 |
| Конфігурація | `dotenv-java` (змінні середовища + `.env`) | 3.2.0 |
| Логування | SLF4J Simple | 2.0.20 |
| Тестування | JUnit 5 (`junit-jupiter`) | 5.11.4 |

---

## 🏛 Архітектура

Проєкт побудований за **4-шаровою модульною архітектурою** (`Presentation → Service → DAO/Persistence → Model`) без зовнішніх DI-фреймворків — увесь граф залежностей збирається явно в `AppContext` (Composition Root).

```mermaid
flowchart TD
    TG["Telegram Bot API Cloud"] <-->|Long Polling / HTTPS| Bot["TerminalBot (Adapter → MessageSender)"]

    subgraph Presentation ["Presentation Layer (ua.terminal.bot)"]
        Bot --> Router["UpdateRouter (RBAC + Dispatch)"]
        Router --> UserH["UserCommandHandler"]
        Router --> WizardH["PostWizardHandler"]
        Router --> StatsH["StatsHandler"]
        Router --> ReactH["ReactionCallbackHandler"]
        Router --> AdminH["AdminCallbackHandler"]
        UserH <--> Session["SessionManager (In-Memory FSM & Rate Limit)"]
        WizardH <--> Session
    end

    subgraph Service ["Service Layer (ua.terminal.service)"]
        UserH --> UserSvc["UserService"]
        UserH --> PostSvc["PostService"]
        WizardH --> PostSvc
        StatsH --> StatsSvc["StatsService"]
        ReactH --> ReactSvc["ReactionService"]
        AdminH --> ModSvc["ModerationService"]
        AdminH --> UserSvc
        AdminH --> PostSvc
        AdminH --> ReactSvc
    end

    subgraph Persistence ["Persistence Layer (ua.terminal.dao)"]
        UserSvc --> UserDao["UserDaoJdbc"]
        PostSvc --> PostDao["PostDaoJdbc"]
        ModSvc --> PostDao
        ReactSvc --> ReactDao["ReactionDaoJdbc"]
        StatsSvc --> UserDao
        StatsSvc --> PostDao
        StatsSvc --> ReactDao
        UserDao <--> Pool["DatabaseConfig (HikariCP DataSource)"]
        PostDao <--> Pool
        ReactDao <--> Pool
    end

    Pool <-->|Clean JDBC| DB[("PostgreSQL 15+")]
```

### Використані патерни проєктування

| Група | Патерн | Де реалізовано | Призначення |
| :--- | :--- | :--- | :--- |
| **Породжувальні** | **Singleton** | `DatabaseConfig` | Єдиний потокобезпечний пул з’єднань `HikariDataSource` на весь застосунок. |
| **Породжувальні** | **Static Factory** | `KeyboardFactory`, `CallbackData`, `PostDraft` | Централізоване створення клавіатур, callback-пейлоадів і чернеток. |
| **Структурні** | **Proxy** | `AppContext.DelegatingMessageSender` | Відкладене делегування `MessageSender` для розриву циклічної залежності `TerminalBot ↔ UpdateRouter`. |
| **Структурні** | **Adapter** | `TerminalBot implements MessageSender` | Ізолює хендлери від бібліотеки `telegrambots` за простим доменним інтерфейсом. |
| **Структурні** | **Facade** | `StatsService` | Агрегує дані з `PostDao`, `UserDao` і `ReactionDao` за двома високорівневими методами. |
| **Поведінкові** | **Strategy** | `ModerationService.ChannelPublisher` | Відокремлює транзакційну логіку модерації від конкретного способу публікації в канал. |
| **Поведінкові** | **FSM (State)** | `UserState` + `SessionManager` + `PostWizardHandler` | Керує покроковим діалогом створення поста та зміною нікнейму. |

---

## 🗄 Модель даних

```mermaid
erDiagram
    USERS ||--o{ POSTS : "authors"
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

<details>
<summary>📄 SQL-скрипт ініціалізації таблиць PostgreSQL</summary>

```sql
CREATE TABLE IF NOT EXISTS users (
    id           BIGSERIAL PRIMARY KEY,
    telegram_id  BIGINT UNIQUE NOT NULL,
    username     VARCHAR(255),
    display_name VARCHAR(64),
    role         VARCHAR(16) NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    banned_until TIMESTAMPTZ,
    ban_reason   TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS posts (
    id                  BIGSERIAL PRIMARY KEY,
    author_id           BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category            VARCHAR(16) NOT NULL CHECK (category IN ('RELEASE', 'NEWS', 'DISCUSS', 'TIL')),
    title               VARCHAR(200) NOT NULL,
    content             TEXT NOT NULL,
    source_url          TEXT,
    status              VARCHAR(16) NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING', 'PUBLISHING', 'APPROVED', 'REJECTED')),
    rejection_reason    TEXT,
    telegram_message_id BIGINT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at        TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS post_reactions (
    id               BIGSERIAL PRIMARY KEY,
    post_id          BIGINT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    user_telegram_id BIGINT NOT NULL,
    reaction_type    VARCHAR(16) NOT NULL CHECK (reaction_type IN ('FIRE', 'INSIGHTFUL', 'DISLIKE')),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (post_id, user_telegram_id)
);
```

</details>

---

## 🚀 Швидкий старт

### 1. Передумови
- **JDK 21** (OpenJDK / Corretto / Temurin)
- **Apache Maven 3.9+**
- **PostgreSQL 15+**
- Токен Telegram-бота (від [@BotFather](https://t.me/BotFather)) і публічний канал, куди бот доданий як адміністратор із правом публікації.

### 2. Підготовка бази даних
Створіть базу даних `the_terminal_db` у PostgreSQL і виконайте SQL-скрипт зі згорнутої секції вище.

### 3. Конфігурація (`.env`)
Створіть файл `.env` у корені проєкту (він ігнорується в `.gitignore`):

```env
DB_URL=jdbc:postgresql://localhost:5432/the_terminal_db
DB_USER=postgres
DB_PASSWORD=your_password

BOT_TOKEN=123456789:AAHxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
BOT_USERNAME=TheTerminalBot
ADMIN_TELEGRAM_ID=123456789
CHANNEL_USERNAME=@the_terminal_feed
```

> Системні змінні середовища мають вищий пріоритет за `.env` (реалізовано в `AppConfig`).

### 4. Збірка та запуск

```bash
# Компіляція проєкту
mvn compile

# Запуск (або через IntelliJ IDEA → ua.terminal.Main)
mvn exec:java -Dexec.mainClass="ua.terminal.Main"
```

---

## 🎮 Команди та меню бота

| Команда / Кнопка | Опис | Доступ |
| :--- | :--- | :---: |
| `/start` | Реєстрація, налаштування нікнейму та відкриття головного меню | Усі |
| `/cancel` | Скидання активного кроку FSM та очищення чернетки | Усі |
| `📝 Запропонувати пост` / `/new_post` | Запуск 4-крокового майстра створення публікації | USER, ADMIN |
| `🗂 Мої пости` / `/my_posts` | Пагінований перегляд історії власних заявок | USER, ADMIN |
| `📊 Моя статистика` / `/stats` | Особиста статистика публікацій і реакцій за періодами | USER, ADMIN |
| `🎭 Змінити нікнейм` | Зміна публічного підпису автора в каналі | USER, ADMIN |
| `🛠 Черга модерації` / `/pending` | Перегляд і модерація постів у статусі `PENDING` | Тільки ADMIN |
| `📈 Аналітика каналу` | Загальна статистика каналу, топ-рубрика й лідерборд авторів | Тільки ADMIN |
| `🔓 Заблоковані` | Список активних банів із можливістю дострокового розблокування | Тільки ADMIN |

---

## 🧪 Тестування

У проєкті є **11 тестових класів** на JUnit 5:
- **9 класів швидких юніт-тестів (32 тести)** — працюють повністю в пам’яті без БД та Telegram API (`CallbackDataTest`, `SessionManagerTest`, `ModerationServiceTest`, `UserServiceTest`, `PostServiceTest`, `StatsServiceTest`, `PostMessageFormatterTest`, `UserRecordTest`, `PostDraftTest`).
- **2 класи JDBC-інтеграційних тестів** — перевіряють реальні SQL-запити до PostgreSQL (`UserDaoJdbcTest`, `PostDaoJdbcTest`).

```bash
# Швидкі юніт-тести (без підключення до PostgreSQL)
mvn test -Dtest='!PostDaoJdbcTest,!UserDaoJdbcTest'

# Повний прогін усіх тестів (потрібен запущений PostgreSQL)
mvn test
```

---

## 📂 Структура проєкту

```text
The_Terminal/
├── pom.xml
├── SDD.md                                 # Software Design Document
├── SDLC.md                                # Життєвий цикл розробки
└── src/
    ├── main/java/ua/terminal/
    │   ├── Main.java                      # Точка входу + graceful shutdown hook
    │   ├── config/
    │   │   ├── AppConfig.java             # Завантаження .env / змінних середовища
    │   │   ├── AppContext.java            # Composition root + DelegatingMessageSender (Proxy)
    │   │   └── DatabaseConfig.java        # HikariCP DataSource (Singleton)
    │   ├── bot/
    │   │   ├── MessageSender.java         # Доменний інтерфейс відправки/редагування повідомлень
    │   │   ├── TerminalBot.java           # TelegramLongPollingBot + Adapter до MessageSender
    │   │   ├── UpdateRouter.java          # Центральний роутер, RBAC та перевірка банів
    │   │   ├── fsm/SessionManager.java    # Потокобезпечний FSM, чернетки, rate-limiter
    │   │   ├── handler/                   # UserCommand, PostWizard, Stats, Reaction, Admin
    │   │   └── view/                      # KeyboardFactory, PostMessageFormatter, HtmlEscaper
    │   ├── service/                       # UserService, PostService, ModerationService, ReactionService, StatsService
    │   ├── dao/                           # Інтерфейси DAO + jdbc/* реалізації
    │   └── model/                         # entity (records), dto, enums
    └── test/java/ua/terminal/             # Юніт- та інтеграційні тести (JUnit 5)
```

---

## 📚 Документація проєкту

- [SDD.md](./SDD.md) — Software Design Document (вимоги, архітектура, сценарії, ризики та альтернативи)
- [SDLC.md](./SDLC.md) — опис етапів життєвого циклу розробки проєкту
