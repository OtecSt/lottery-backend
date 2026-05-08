# Lottery Backend — МИФИ, Кейс 3

Бэкенд лотерейной системы. Реализован **Сценарий 1 (Базовая лотерея)** + бонусные функции:
история тиражей, выгрузка отчёта в JSON/CSV, отмена тиража с каскадным изменением статусов билетов.

---

## Стек

| Слой              | Технология                                  |
|-------------------|---------------------------------------------|
| Язык / JDK        | Java 21                                     |
| Web               | **Javalin 6** (на Jetty), **без Spring**    |
| JSON              | Jackson 2.17 (+ JSR-310 для Instant)        |
| БД                | PostgreSQL 16                               |
| Доступ к БД       | JDBI 3 + HikariCP                           |
| Миграции          | Flyway 10                                   |
| Аутентификация    | JWT (auth0/java-jwt) + BCrypt (Favre)       |
| Сборка            | Maven 3.9 (maven-shade-plugin → fat jar)    |
| Контейнеризация   | Docker, docker-compose                      |
| Тесты             | JUnit 5, Testcontainers (PostgreSQL)        |

> Spring и Spring Boot **не используются** в соответствии с ограничениями кейса.

---

## Структура проекта

```
lottery-backend/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── .env.example
├── README.md
├── src/main/java/ru/mephi/lottery/
│   ├── Main.java                       # точка входа: env → DataSource → Flyway → JDBI → DI → ApiServer
│   ├── config/AppConfig.java           # все параметры из ENV
│   ├── domain/                         # Доменная модель: User, Draw, DrawResult, Ticket + enum статусы
│   ├── repository/                     # JDBI DAO: UserRepository, DrawRepository, ...
│   ├── service/                        # Бизнес-логика: AuthService, DrawService, TicketService, ReportService
│   ├── security/                       # JwtService, PasswordEncoder, AuthMiddleware
│   ├── exception/ApiException.java     # доменные ошибки → HTTP-коды
│   └── web/
│       ├── ApiServer.java              # роутинг Javalin
│       ├── controller/                 # AuthController, DrawController, TicketController, ReportController
│       └── dto/Dtos.java               # request/response DTO
└── src/main/resources/
    ├── db/migration/                   # V1__init_schema, V2__indexes
    └── logback.xml
```

Архитектура: **controller → service → repository → domain**. SQL — только в репозиториях, статусные переходы — только в сервисах.

---

## Доменная модель

```
            ┌──────────┐
            │  users   │
            └────┬─────┘
       created_by│         user_id│
            ┌────▼─────┐  ┌───────▼──────┐
            │  draws   │◄─┤   tickets    │
            └────┬─────┘  └──────────────┘
        draw_id │ (1:1)
            ┌────▼─────────┐
            │ draw_results │
            └──────────────┘
```

### Таблицы

| Таблица | Поля (ключевые) |
|---|---|
| `users` | id, username (unique), password_hash (bcrypt), role (`USER`/`ADMIN`), created_at |
| `draws` | id, title, description, ticket_price, prize_per_winner, combination_size (1..20), max_number (2..100), status, created_by, created_at, activated_at, closed_at, completed_at, cancelled_at |
| `draw_results` | id, draw_id (unique), winning_numbers (`int[]`), generated_at, total_tickets, total_winners |
| `tickets` | id, draw_id, user_id, numbers (`int[]`), status, prize, purchased_at, resolved_at |

Целостность статусов гарантируется `CHECK`-ограничениями на уровне БД (`chk_draws_status`, `chk_tickets_status`) — попытка записать неизвестный статус упадёт ещё до бизнес-логики.

### Переходы статусов тиража

```
        ┌──────────┐  activate  ┌──────────┐  close   ┌──────────┐  resolve  ┌──────────┐
        │ CREATED  │──────────► │  ACTIVE  │────────► │  CLOSED  │─────────► │ COMPLETED│
        └────┬─────┘            └────┬─────┘          └──────────┘           └──────────┘
             │ cancel                │ cancel
             └────────────┬──────────┘
                          ▼
                    ┌──────────┐
                    │CANCELLED │
                    └──────────┘
```

Все переходы — атомарные `UPDATE ... WHERE status = :from` под `SELECT ... FOR UPDATE`, что исключает гонку между двумя административными действиями.

### Переходы статусов билета

```
   purchase                resolve / win
   ────────►  PENDING_RESULT  ──────────►  WIN
                  │
                  ├──────────►  LOSE
                  │
                  └──cancel──►  CANCELLED
```

Билет можно купить только в `ACTIVE`-тираж (логика `TicketService.buy` под `FOR UPDATE` тиража).

---

## API

Базовый префикс: `/api`. Аутентификация — JWT в заголовке `Authorization: Bearer <token>`.

### Аутентификация

| Метод | Путь | Кто | Описание |
|---|---|---|---|
| POST | `/api/auth/register` | public | Регистрация (роль `USER`) |
| POST | `/api/auth/login` | public | Вход → JWT |

### Тиражи

| Метод | Путь | Кто | Описание |
|---|---|---|---|
| GET  | `/api/draws?status=ACTIVE` | public | Список тиражей (фильтр по статусу опционально) |
| GET  | `/api/draws/active` | public | Активные тиражи |
| GET  | `/api/draws/history` | public | Завершённые/отменённые (бонус) |
| GET  | `/api/draws/{id}` | public | Карточка тиража |
| GET  | `/api/draws/{id}/result` | public | Выигрышная комбинация (если тираж завершён) |
| POST | `/api/draws` | ADMIN | Создать тираж |
| POST | `/api/draws/{id}/activate` | ADMIN | `CREATED → ACTIVE` |
| POST | `/api/draws/{id}/close` | ADMIN | `ACTIVE → CLOSED → COMPLETED`, генерирует выигрышную комбинацию и резолвит билеты |
| POST | `/api/draws/{id}/cancel` | ADMIN | Отмена + каскад на билеты (бонус) |
| GET  | `/api/draws/{id}/tickets` | ADMIN | Все билеты тиража |

### Билеты

| Метод | Путь | Кто | Описание |
|---|---|---|---|
| POST | `/api/draws/{id}/tickets` | USER | Купить билет |
| GET  | `/api/tickets/me` | USER | Мои билеты (история — бонус) |
| GET  | `/api/tickets/{id}` | USER (свой) / ADMIN | Карточка билета |

### Отчётность (бонус)

| Метод | Путь | Кто | Описание |
|---|---|---|---|
| GET | `/api/reports/draws.json` | ADMIN | Сводный отчёт по всем тиражам |
| GET | `/api/reports/draws.csv`  | ADMIN | Тот же отчёт в CSV |

### Прочее

| Метод | Путь | Описание |
|---|---|---|
| GET | `/healthz` | Liveness-проба |

---

## Запуск

### 1. Через Docker Compose (рекомендуемый путь)

```bash
git clone <repo>
cd lottery-backend
cp .env.example .env       # при желании отредактируйте секреты
docker compose up --build
```

После старта:
- API: `http://localhost:8080`
- БД: `localhost:5432`, БД `lottery`, пользователь `lottery/lottery`
- Админ: `admin / admin123` (создаётся при первом старте, переопределяется через `ADMIN_USERNAME`/`ADMIN_PASSWORD`)

### 2. Локально без Docker

Требуется Java 21, Maven 3.9+, поднятая PostgreSQL.

```bash
export DB_HOST=localhost DB_PORT=5432 DB_NAME=lottery DB_USER=lottery DB_PASSWORD=lottery
export JWT_SECRET="please-change-me-to-a-32+chars-random-secret"
mvn -DskipTests package
java -jar target/lottery-backend.jar
```

Миграции Flyway применяются автоматически при старте.

---

## Примеры запросов

```bash
# 1) Логин администратора
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | jq -r .token)

# 2) Регистрация пользователя
USER_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"secret123"}' | jq -r .token)

# 3) Админ создаёт тираж "6 из 49", цена 100, приз 1 000 000
DRAW_ID=$(curl -s -X POST http://localhost:8080/api/draws \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"Weekly draw","description":"6 of 49","ticketPrice":100,"prizePerWinner":1000000,"combinationSize":6,"maxNumber":49}' | jq .id)

# 4) Активация тиража
curl -s -X POST http://localhost:8080/api/draws/$DRAW_ID/activate \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# 5) Пользователь покупает билет
curl -s -X POST http://localhost:8080/api/draws/$DRAW_ID/tickets \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"numbers":[3,7,12,18,25,42]}'

# 6) Закрытие тиража и генерация результата
curl -s -X POST http://localhost:8080/api/draws/$DRAW_ID/close \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# 7) Пользователь смотрит свои билеты со статусом WIN/LOSE
curl -s -X GET http://localhost:8080/api/tickets/me \
  -H "Authorization: Bearer $USER_TOKEN"

# 8) Админ выгружает отчёт CSV (бонус)
curl -s http://localhost:8080/api/reports/draws.csv \
  -H "Authorization: Bearer $ADMIN_TOKEN" -o draws-report.csv

# 9) Отмена тиража (бонус) — билеты переходят в CANCELLED
curl -s -X POST http://localhost:8080/api/draws/$DRAW_ID/cancel \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

---

## Бизнес-логика и инварианты

1. **Покупка билета** возможна только при `Draw.status = ACTIVE`. Числа билета валидируются по `combination_size` и диапазону `[1..max_number]`, должны быть уникальными.
2. **Закрытие тиража** — единая транзакция: `ACTIVE → CLOSED`, генерация комбинации (`SecureRandom`, частичный Fisher–Yates без повторов), резолвинг каждого билета (`PENDING_RESULT → WIN/LOSE`), запись `draw_results`, перевод тиража в `COMPLETED`. При отказе на любом шаге транзакция откатывается полностью.
3. **WIN-условие** в Сценарии 1 — полное совпадение множества чисел билета и выигрышной комбинации. Призовая выплата = `prize_per_winner` (фиксированная).
4. **Отмена тиража** возможна с любого нетерминального статуса; все связанные билеты в `PENDING_RESULT` переводятся в `CANCELLED`.
5. **Конкурентность** — все операции, изменяющие состояние тиража, идут под `SELECT ... FOR UPDATE` + `UPDATE ... WHERE status = :from`, что исключает потерянное обновление и параллельные административные действия.

---

## Соответствие критериям оценки

| Критерий | Реализация |
|---|---|
| 1. Соответствие сценарию 1 | Создание/активация/закрытие тиража, покупка билета, генерация комбинации, проверка результата, статусы `WIN/LOSE` — все эндпоинты доступны и протестированы вручную примерами curl выше |
| 2. Корректность бизнес-логики | Атомарные переходы статусов, CHECK-ограничения в БД, FOR UPDATE при админ-операциях, валидация входов в `TicketService.validateNumbers` |
| 3. Глубина технической реализации | REST-API (15 эндпоинтов), 4 сущности с FK-связями, индексы, миграции Flyway |
| 4. Структура и качество кода | Чёткое разделение controller/service/repository/domain, нет SQL вне репозиториев, нет статусных переходов вне сервисов, единый `ApiException` для HTTP-ошибок |
| 5. Практическая применимость | `docker compose up --build` запускает приложение целиком; healthcheck PostgreSQL гарантирует, что приложение стартует только после готовности БД |
| 6. Полнота модели | Все 4 сущности (User, Draw, DrawResult, Ticket), все обязательные сценарии Варианта 1 |
| 7. Дополнительная функциональность (бонус) | История тиражей (`/api/draws/history`), история билетов пользователя (`/api/tickets/me`), отчёт JSON+CSV (`/api/reports/draws.{json,csv}`), отмена тиража с каскадом |

---

## Замечания по безопасности

- Пароли хранятся как BCrypt-хэш (cost 12), сырой пароль никогда не логируется.
- JWT подписан HMAC-SHA256, секрет берётся из `JWT_SECRET` (минимум 16 символов). В продакшене подменить на длинный случайный.
- При запросе чужого билета пользователь получает 404, а не 403 — чтобы не раскрывать наличие билета.
- Глобальный `Exception`-handler не возвращает stack trace клиенту, только `internal server error` + лог.

---

## Возможные расширения

- Сценарий 2 (mock-оплата): добавить таблицу `payments` со статусами `PENDING/SUCCESS/FAILED` и эндпоинт `/api/payments/mock-confirm` — без изменений в существующем коде, ввести промежуточный статус билета `AWAITING_PAYMENT`.
- Несколько типов лотерей — расширить `Draw` колонкой `lottery_type` и стратегию `combinationGenerator` через interface.
- Уведомления — outbox-pattern: при `close()` пишем в таблицу `notifications`, отдельный воркер рассылает.
