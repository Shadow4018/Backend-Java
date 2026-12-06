# TMS — Translation Management System

Лаб.№1 «Spring Security» семестрового проєкту. Предметна область: система
управління перекладами (проєкти → текстові ключі → варіанти перекладу),
ролі ADMIN / TRANSLATOR / EDITOR.

## Стек
Spring Boot 3.5, Java 21, Spring Data JPA + Hibernate, MapStruct, Liquibase,
MariaDB, Spring Security (OIDC через Keycloak + JWT resource server).

## Запуск

1. Потрібні JDK 21, Maven, Docker.
2. Підняти Keycloak і MariaDB:
   ```bash
   docker compose up -d
   ```
   Realm `course-realm` імпортується автоматично з `keycloak/course-realm.json`.
   Консоль адміністратора Keycloak: http://localhost:8080 (admin/admin).

   Тестові користувачі:
   | Логін        | Пароль          | Ролі               |
   |--------------|-----------------|--------------------|
   | belialu      | belialu123      | USER, ADMIN        |
   | translator   | translator123   | USER, TRANSLATOR   |
   | editor       | editor123       | USER, EDITOR       |
   | bob          | bob123          | USER               |

3. Один раз зібрати й встановити модулі (щоб сервіси бачили `tms-common` у
   локальному репозиторії), потім запустити сервіси
   (з кореня репозиторію; кожен у своєму терміналі):
   ```bash
   mvn clean install -DskipTests
   mvn -pl core-service spring-boot:run          # порт 8081, сам піднімає MariaDB, Keycloak і RabbitMQ
   mvn -pl glossary-service spring-boot:run      # порт 8082, потрібна БД з кроку 2
   mvn -pl notification-service spring-boot:run  # порт 8083, потрібні БД і RabbitMQ з кроку 2
   ```
   `core-service` запускайте першим (або виконайте `docker compose up -d`):
   `glossary-service` сам контейнери не піднімає.
   Liquibase створить схему й тестові дані (контекст `dev`, автоматично
   активний через `spring.liquibase.contexts` у `application.yml`).

4. UI: http://localhost:8081/tsm.html — вхід через кнопку «Увійти (Keycloak)».
   Спочатку відкривається каталог проєктів; кнопка «Відкрити каталог» на
   проєкті веде в робочий простір із трьома вкладками: Оригінали, Переклади,
   Глосарій (Оригінали — за замовчуванням). Кнопка «Переклади →» на
   оригінальному рядку перемикає на вкладку Переклади й одразу фільтрує на
   цей ключ.
5. Postman: імпортувати `postman/TMS.postman_collection.json`, спершу
   виконати запити з теки «0. Auth», щоб отримати JWT для ADMIN/TRANSLATOR/EDITOR.

## Автентифікація
- **OIDC** — для UI (`/`, `/tsm.html`): вхід через `/oauth2/authorization/keycloak`.
  UI обмінює сесію на JWT через `/ui/token` і далі ходить у `/api/**` з `Authorization: Bearer`.
- **JWT** — для прямих API-клієнтів (curl/Postman): `POST /realms/course-realm/protocol/openid-connect/token`.

## Обмеження доступу (два незалежні способи)
- `SecurityFilterChain` (`SecurityConfig.apiSecurityFilterChain`): напр. створення/зміна/
  видалення проєкту — лише `ADMIN`.
- `@PreAuthorize` (`TranslationService.approve`): затвердження перекладу — лише
  `ADMIN`/`EDITOR`, незалежно від правил filter chain.

## Нумерація в UI
Стовпець `#` у списках текстових ключів і перекладів — це порядкова позиція
в межах проєкту/ключа (1, 2, 3, ...), а не реальний первинний ключ у базі.
Справжній `id` — наскрізний для всієї таблиці й ніколи не скидається (це
навмисно: PK не повинен повторюватись чи переприсвоюватись); саме тому
перший текстовий ключ у другому проєкті показує `#1`, хоча його `id` в базі
може бути, наприклад, `7`.

## Права перекладачів на власні пропозиції
- `TRANSLATOR` бачить кнопку «Редагувати» лише на своїх ще не затверджених
  пропозиціях (замість «Затвердити», якої в нього й так немає); може їх
  видалити. Чужі пропозиції — лише перегляд.
- `ADMIN`/`EDITOR` бачать «Затвердити» на чужих pending-пропозиціях і можуть
  видалити будь-яку.
- Перевірка власності (`translatorName` == ім'я користувача з токена) — у
  `TranslationService.update`/`delete`, а не лише в UI: прямий виклик API під
  чужим токеном отримає 403.
- Затверджену (`APPROVED`) пропозицію редагувати не можна — тільки видалити
  й запропонувати нову.

## Тести
```bash
mvn test          # усі модулі
mvn verify        # повна збірка: тести + пакування + перевірка незалежності сервісів
```

## Структура: multi-module Maven (Лаб.№7)

```
pom.xml                кореневий (packaging=pom): <modules>, спільні залежності й плагіни
common/                tms-common: спільні DTO (лише ApplicationErrorResponse), без логіки
core-service/          порт 8081: проєкти, ключі, переклади, UI, безпека, Quartz  (БД tms_db)
glossary-service/      порт 8082: глосарій                                       (БД tms_glossary_db)
compose.yaml           MariaDB + Keycloak для розробки
```
- Кожен сервіс має власний `main`, `application.yml`, порт, тести, `Dockerfile` і плагін
  `spring-boot-maven-plugin` у власному `pom.xml`.
- Сервіси не залежать один від одного (перевіряє `maven-enforcer-plugin` при кожній збірці);
  спільне — лише модуль `common`.
- UI (`core-service`) викликає глосарій напряму на порту 8082 з тим самим Bearer-токеном;
  `glossary-service` дозволяє CORS для `http://localhost:8081`.
- Docker-образи збираються з кореня репозиторію:
  ```bash
  docker build -f core-service/Dockerfile -t tms-core-service .
  docker build -f glossary-service/Dockerfile -t tms-glossary-service .
  ```
- Таблиця `glossary_terms` у БД `tms_db` залишилась від старої монолітної версії й більше не
  використовується (застосовані зміни Liquibase не редагуються); її можна видалити окремою
  міграцією після переносу даних.


## Lab 8 — брокер повідомлень (RabbitMQ)

Сервіси спілкуються **лише через брокер**, прямих HTTP-викликів між ними немає.

```
core-service (producer) --event--> RabbitMQ (tms.events) --queue--> notification-service (consumer)
   :8081                            :5672 / UI :15672                    :8083, власна БД tms_notification_db
```

| Бізнес-дія в core-service | Подія (у `tms-common`) | Routing key | Черга споживача |
|---|---|---|---|
| створення проєкту | `ProjectCreatedEvent` | `project.created` | `notification.project-created` |
| пропозиція перекладу | `TranslationProposedEvent` | `translation.proposed` | `notification.translation-proposed` |
| затвердження перекладу | `TranslationApprovedEvent` | `translation.approved` | `notification.translation-approved` |

Результат обробки — запис у таблиці `notifications`, видимий через `GET http://localhost:8083/api/notifications`
(найновіші першими; ендпоінт лише для читання й відкритий, як і `GET /api/glossary`).

**Брокер** — RabbitMQ 3.13 у `compose.yaml` (сервіс `rabbitmq`; AMQP `5672`, консоль http://localhost:15672, guest/guest).

**Публікація після коміту (сценарій 2).** Сервіс у своєму `@Transactional`-методі лише викликає
`ApplicationEventPublisher.publishEvent(...)`. `DomainEventRelay` (`@TransactionalEventListener(AFTER_COMMIT)`)
відправляє подію в RabbitMQ, коли транзакція вже зафіксована. Помилка чи rollback → коміту немає → нічого не публікується.

**Не втрачати дані, коли споживач не працює (сценарій 4).** Черги durable, повідомлення persistent, а публікатор сам
оголошує (ідемпотентно) обмінник і черги, тож події чекають у черзі, доки `notification-service` не запуститься.
Повідомлення підтверджується (ack) лише після збереження запису; при помилці — 3 повтори, потім dead-letter черга
`<черга>.dlq` (повідомлення не зникає).

**Ідемпотентність (сценарій 5).** Кожна подія має `eventId` (UUID, створюється один раз у момент дії). Споживач перед
обробкою перевіряє `existsByEventId`; крім того в таблиці `UNIQUE(event_id)`. Повторна доставка нічого не змінює
(`NotificationServiceUnitTest`, `NotificationEventListenerIntegrationTest`).

**Незалежність (сценарій 3).** `notification-service` не має HTTP-клієнтів і залежить лише від `tms-common`
(DTO подій та назви черг). Це гарантує і `maven-enforcer-plugin` (заборона залежності на `*-service`).

**Адреса брокера (сценарій 6).** `spring.rabbitmq.host: ${RABBITMQ_HOST:localhost}`: з IDE — `localhost`, у Docker —
`RABBITMQ_HOST=rabbitmq` (ім'я сервісу з `compose.yaml`). Сервіси-контейнери: `docker compose --profile apps up -d --build`
(профіль `apps`; звичайний `docker compose up -d` їх не чіпає).

**Відомі обмеження.** (1) Якщо сам брокер недоступний у момент коміту, подія не відправиться (логується як ERROR, запит
завершується успішно) — повністю це закриває патерн transactional outbox. (2) Якщо БД споживача недоступна довше за
3 повтори, повідомлення опиняється в `.dlq` і потребує ручного повторного відправлення (UI RabbitMQ → Move messages).

### Перевірка вручну
1. `docker compose up -d` (або старт core-service), потім запустити `core-service` і `notification-service`.
2. Отримати токен ADMIN (Postman, тека «0. Auth») і створити проєкт: `POST http://localhost:8081/api/projects`.
3. `GET http://localhost:8083/api/notifications` → з'явився запис `PROJECT_CREATED`; у логах: у core
   `Published ProjectCreatedEvent`, у notification `Received ProjectCreatedEvent` / `Stored notification`.
4. Сценарій «споживач зупинений»: зупинити notification-service, двічі створити проєкт (відповідь 201 обидва рази),
   у http://localhost:15672 → Queues черга `notification.project-created` має `Ready = 2`; запустити сервіс —
   черга спорожніє, у `/api/notifications` дві нові події.


## Lab 9 — міжсервісна взаємодія (HTTP / gRPC)

`core-service` (сервіс A) питає дані в `glossary-service` (сервіс B) **через власні інтерфейси-порти**, а спосіб
виклику (REST чи gRPC) вибирається властивістю.

```
GlossaryInsightService ──► GlossaryLookup / GlossaryCatalog (порти)
                                   │  app.glossary-client.adapter
                    ┌──────────────┴──────────────┐
             HTTP-адаптер                    gRPC-адаптер
   (декларативний @HttpExchange-клієнт)   (стаб TermServiceGrpc, deadline)
                    │                              │
        GET :8082/api/glossary…            gRPC :9092  (glossary.proto)
```

| Бізнес-дія в core-service (GET, без токена) | Що бере з glossary-service | Порт |
|---|---|---|
| `/api/text-keys/{id}/glossary-suggestion` — підказка перекладу для ключа | один термін | `GlossaryLookup` |
| `/api/translations/{id}/glossary-check` — чи переклад збігається з глосарієм | один термін | `GlossaryLookup` |
| `/api/projects/{id}/glossary-coverage` — скільки ключів проєкту є в глосарії | усі терміни (1 виклик) | `GlossaryCatalog` |

**Контракт gRPC** — один файл `contracts/src/main/proto/glossary.proto` (модуль `tms-contracts`); від нього залежать обидва
сервіси. Java-класи **генеруються під час `mvn compile`** (`contracts/target/generated-sources`) і в репозиторії не зберігаються.

**gRPC-сервер** (`glossary-service`) стартує й зупиняється разом із застосунком, **за замовчуванням вимкнений**:
вмикається `app.grpc.enabled=true` (змінна `GRPC_ENABLED`), порт — `app.grpc.port` (`GRPC_PORT`, 9092).
Немає терміна → статус `NOT_FOUND`.

**Вибір адаптера:** `app.glossary-client.adapter` = `http` | `grpc` (змінна `GLOSSARY_CLIENT_ADAPTER`). Невідоме
значення (напр. `ftp`) або відсутній тайм-аут **зупиняє запуск**.

**Адреси й тайм-аути** — лише в конфігурації (`application.yml`), з типовими значеннями для локального запуску;
у Docker їх перевизначають змінні: `GLOSSARY_HTTP_URL`, `GLOSSARY_GRPC_TARGET` (див. `compose.yaml`, там — ім'я сервісу
`glossary-service`). HTTP: `connect-timeout` 2s, `read-timeout` 3s; gRPC: `deadline` 3s на кожен виклик.

**Помилки.** «Не знайдено» → `GlossaryTermNotFoundException` → **404**. «Недоступно» (відмова з'єднання, тайм-аут/deadline,
будь-який 5xx або статус, відмінний від NOT_FOUND) → `GlossaryUnavailableException` → **503**. Це робить єдиний
`GlobalExceptionHandler`; `RestClientException`/`StatusRuntimeException` не виходять за межі адаптерів.

### Перевірка вручну
```powershell
# 1) HTTP-режим (за замовчуванням): glossary-service і core-service запущені як раніше
curl http://localhost:8082/api/glossary/by-term?term=sinner          # прямий REST glossary-service
curl http://localhost:8081/api/text-keys/1/glossary-suggestion       # core -> glossary по HTTP

# 2) gRPC-режим
$env:GRPC_ENABLED="true"; mvn -pl glossary-service spring-boot:run   # у лозі: "gRPC server started on port 9092"
$env:GLOSSARY_CLIENT_ADAPTER="grpc"; mvn -pl core-service spring-boot:run
curl http://localhost:8081/api/text-keys/1/glossary-suggestion       # та сама відповідь, але через gRPC

# 3) недоступність: зупинити glossary-service -> ті самі виклики core дають 503; неіснуючий термін -> 404
# 4) невідомий адаптер: $env:GLOSSARY_CLIENT_ADAPTER="ftp" -> core-service не стартує
```
Перший `mvn` завантажить `protoc` (потрібен інтернет). Якщо IDE не бачить згенерованих класів — виконайте
`mvn clean install -DskipTests` і перезавантажте Java-проєкт.

## Lab 10 — стійкість (Resilience4j, Idempotency-Key, ShedLock)

### 1. Resilience4j навколо glossary-клієнта (три бізнес-дії з Lab 9)
Дві пари класів **декорують порти** з Lab 9: `ResilientGlossaryLookup` (реалізує `GlossaryLookup`) і
`ResilientGlossaryCatalog` (реалізує `GlossaryCatalog`). Кожен огортає адаптер (REST або gRPC), обраний у Lab 9, і має
анотації `@Retry` та `@CircuitBreaker`. `GlossaryInsightService` і контролери **не змінювалися** та про типи Resilience4j не
знають: вони інжектять порт, а Spring дає їм декоратор (`@Primary`); справжній адаптер доступний під іменем
`glossaryLookupAdapter` / `glossaryCatalogAdapter`. Порядок: `Retry( CircuitBreaker( адаптер ) )` — кожна спроба
проходить через breaker.

| Що | Як |
|---|---|
| **Retry — лише тимчасові збої** | повторюється тільки `GlossaryTransientException` (відмова з'єднання, тайм-аут/deadline, 5xx, gRPC `UNAVAILABLE`/`DEADLINE_EXCEEDED`…). «Терміна немає» (404), «breaker відкритий» і остаточні відмови (HTTP 400/401, gRPC `INVALID_ARGUMENT`) **не повторюються** |
| **Circuit Breaker** | вікно з 6 викликів, поріг 50 %, не менше 4 викликів до оцінки; у стані `OPEN` 15 с виклики відхиляються, **не доходячи до glossary-service**; потім `HALF_OPEN` пропускає 2 пробні виклики — вдалі замикають breaker, невдалі відкривають знову |
| **«Не знайдено» — не збій** | `GlossaryTermNotFoundException` у breaker не рахується помилкою (рахується лише `GlossaryUnavailableException`) |
| **Fallback** | коли breaker відкритий, fallback кидає **власний** `GlossaryCircuitOpenException` (не `CallNotPermittedException`, не RuntimeException адаптера). `GlobalExceptionHandler` віддає **503** із текстом «Glossary service is temporarily disabled by the circuit breaker…» |
| **Усі числа — у YAML** | `application.yml` → `resilience4j.retry.instances.glossary` і `resilience4j.circuitbreaker.instances.glossary` (кількість спроб, пауза, розмір вікна, поріг, тривалість `OPEN`, кількість пробних викликів). У коді чисел немає |
| **Логи** | `ResilienceEventLogging`: окремий запис на **кожну повторну спробу** (`[retry:glossary] attempt 1 of 3 failed…`) і на **кожну зміну стану** breaker-а (`[circuit-breaker:glossary] CLOSED -> OPEN`) |

Обидва порти використовують **один** breaker (`glossary`): це один віддалений сервіс, і оцінювати його треба загалом.
Стан breaker-а видно на `http://localhost:8081/actuator/circuitbreakers`.

### 2. Idempotency-Key — `POST /api/projects`
Ендпоінт створює проєкт і приймає заголовок `Idempotency-Key` (реалізація — сервлет-фільтр `IdempotencyFilter`,
таблиця `idempotency_keys`, Liquibase `004-idempotency-keys.xml`).
* перший запит із ключем виконується, **відповідь (статус, тип, тіло) зберігається**;
* повторний запит із тим самим ключем отримує **ту саму збережену відповідь** + заголовок `Idempotent-Replayed: true`,
  контролер не викликається, **другий проєкт не створюється**;
* ключ **прив'язаний до користувача**: унікальність — пара `(username, idempotency_key)`;
* відповіді **5xx не зберігаються** (ключ звільняється, клієнт може повторити); 4xx зберігаються;
* запит **без заголовка** працює як раніше;
* той самий ключ із іншим тілом → `422`; той самий ключ, поки перший запит ще виконується → `409`;
  відповідь старша за `app.idempotency.ttl` (24 год) не відтворюється.

### 3. ShedLock — запланований метод
`IdempotencyPurgeJob.purgeExpiredKeys()` (`@Scheduled`, cron з конфігурації) прибирає прострочені ключі. Він захищений
`@SchedulerLock(name = "idempotencyPurge", lockAtMostFor, lockAtLeastFor)`; блокування зберігаються в БД, у таблиці
`shedlock` (Liquibase `005-shedlock.xml`, `JdbcTemplateLockProvider` у `SchedulerLockConfig`, час береться з годинника БД).
Два інстанси змагаються за один рядок таблиці: один виконує метод, інший пропускає цей запуск.
> Quartz із Lab 6 **не кластерний**, тому в другому інстансі його вимкнено (`spring.quartz.auto-startup=false`).

### Перевірка вручну
```powershell
# --- 1) Retry + Circuit Breaker. glossary-service ЗУПИНЕНО, core-service запущено ---
1..5 | ForEach-Object { curl.exe -s -o NUL -w "%{http_code}`n" http://localhost:8081/api/text-keys/1/glossary-suggestion }
# 503 на кожен запит; у лозі core-service: 2 записи [retry:glossary] на запит, потім [circuit-breaker:glossary] CLOSED -> OPEN,
# далі відповідь миттєва: "temporarily disabled by the circuit breaker"
curl.exe http://localhost:8081/actuator/circuitbreakers
# через 15 с запустіть glossary-service і повторіть запит двічі: OPEN -> HALF_OPEN -> CLOSED

# --- 2) Idempotency-Key (потрібен токен адміна, як у попередніх лабораторних) ---
$token = "ТОКЕН_АДМІНА"
$h = @{ Authorization = "Bearer $token"; "Idempotency-Key" = "demo-1" }
$b = '{"name":"Idempotency demo","sourceLanguage":"en","targetLanguage":"uk"}'
$r1 = Invoke-WebRequest -UseBasicParsing -Method Post -Uri http://localhost:8081/api/projects -Headers $h -ContentType "application/json" -Body $b
$r2 = Invoke-WebRequest -UseBasicParsing -Method Post -Uri http://localhost:8081/api/projects -Headers $h -ContentType "application/json" -Body $b
$r1.StatusCode, $r2.StatusCode, $r2.Headers["Idempotent-Replayed"]   # 201, 201, true
$r1.Content -eq $r2.Content                                           # True - та сама відповідь
(Invoke-RestMethod http://localhost:8081/api/projects | Where-Object name -eq "Idempotency demo").Count   # 1, а не 2

# --- 3) ShedLock: два інстанси ---
$env:IDEMPOTENCY_PURGE_CRON = "0/10 * * * * *"            # щоразу на 0, 10, 20... секунді
$env:IDEMPOTENCY_PURGE_LOCK_AT_LEAST_FOR = "PT8S"
$env:IDEMPOTENCY_PURGE_DEMO_DELAY = "4s"                  # метод "працює" 4 с - видно, що інший не втручається
mvn -pl core-service spring-boot:run                      # вікно 1 (порт 8081)
mvn -pl core-service spring-boot:run "-Dspring-boot.run.arguments=--server.port=8083 --spring.quartz.auto-startup=false"   # вікно 2
# у логах: "[shedlock] idempotency purge STARTED on instance [..., port 8081|8083]" - у кожну мить лише в ОДНОМУ вікні;
# в іншому - DEBUG "Not executing 'idempotencyPurge'. It's locked."
# у БД: SELECT * FROM shedlock;   -> один рядок idempotencyPurge, locked_by = ім'я того, хто виконує
```
У Docker: `docker compose --profile apps up -d --build`, потім `docker compose logs -f core-service core-service-2`
(`core-service-2` — другий інстанс, порт 8084; змінні `IDEMPOTENCY_PURGE_*` задайте до `up`).

---

# Lab 11 — Auditing (Spring Data auditing, Envers, Spring Batch)

| Завдання | Де |
|---|---|
| 1-3 Поля аудиту `createdAt/createdBy/updatedAt/updatedBy`, `AuditorAware`, користувач із `SecurityContext`, випадок "користувача немає" | `audit/AuditorResolver`, `audit/SecurityAuditorAware`, `audit/AuditingConfig`, `domain/model/AuditableEntity` (Project, TextKey, Translation) |
| 4 Історія версій (Envers), автор і час ревізії | `audit/AuditRevision`, `audit/AuditRevisionListener`, `@Audited` на сутностях |
| 4.1 `@NotAudited` | `AuditableEntity.updatedAt` — змінюється при кожному збереженні й дублює час ревізії; також інверсні колекції `textKeys`/`translations` |
| 5 Історія для ADMIN | `GET /api/history/{projects\|text-keys\|translations}/{id}` |
| 6-9 Chunk-імпорт CSV | `importer/*` (`ImportConfig`: reader → `TextKeyImportProcessor` → writer, `chunk-size`, `skip-limit` у `application.yml`) |
| 9 Власна особа імпорту | `ImportIdentityListener` (`app.import.identity = import-job`) |
| 10 Запуск і статус | `POST /api/imports/text-keys?file=…&force=false` → 202; `GET /api/imports/{id}` |
| 11 Повторний імпорт | той самий вміст файлу (SHA-256) → 409; `force=true` — свідомий повтор |
| 12 Path traversal | `ImportFileResolver` (whitelist імені + normalize + realPath) |
| 13 Міграції | `006-audit-columns`, `007-envers-audit-tables`, `008-spring-batch-schema` (`spring.batch.jdbc.initialize-schema=never`) |
| 14 (*) Версіонування тригерами | `009-db-versioning-triggers.xml` → таблиця `projects_db_history` (лише MariaDB) |

Формат CSV (UTF-8, перший рядок — заголовок): `projectName,keyName,sourceText,contextNote`. Приклади: `core-service/import-data/`.
Каталог налаштовується `app.import.directory` / змінною `APP_IMPORT_DIRECTORY` (у Docker — `/app/import-data`).

### Перевірка вручну (PowerShell; потрібен токен адміна, як у попередніх лабораторних)
```powershell
docker compose up -d                       # БД + Keycloak
mvn -pl core-service spring-boot:run       # каталог за замовчуванням: core-service\import-data
$h = @{ Authorization = "Bearer $token" }

# --- аудит: хто створив/змінив ---
$p = Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/projects -Headers $h -ContentType "application/json" `
     -Body '{"name":"Audit demo","sourceLanguage":"en","targetLanguage":"uk"}'
Invoke-RestMethod -Method Put -Uri "http://localhost:8081/api/projects/$($p.id)" -Headers $h -ContentType "application/json" `
     -Body '{"name":"Audit demo","description":"changed","sourceLanguage":"en","targetLanguage":"uk","status":"DRAFT"}'
Invoke-RestMethod -Uri "http://localhost:8081/api/history/projects/$($p.id)" -Headers $h | ConvertTo-Json -Depth 5
# 2 ревізії (ADD, MOD) з changedBy = ваш користувач; без токена -> 401, не-ADMIN -> 403

# --- імпорт ---
$r = Invoke-WebRequest -UseBasicParsing -Method Post -Headers $h -Uri "http://localhost:8081/api/imports/text-keys?file=text-keys-sample.csv"
$r.StatusCode; $r.Content                                   # 202 + {"executionId":N,...}
Invoke-RestMethod -Headers $h -Uri "http://localhost:8081/api/imports/N"   # read/write/filter/skip
# у лозі core-service: рядки "Import skip: file=... line=4 stage=validate reason=..."
# повторно -> 409; свідомий повтор:
curl.exe -s -o NUL -w "%{http_code}`n" -X POST -H "Authorization: Bearer $token" "http://localhost:8081/api/imports/text-keys?file=text-keys-sample.csv"
curl.exe -s -o NUL -w "%{http_code}`n" -X POST -H "Authorization: Bearer $token" "http://localhost:8081/api/imports/text-keys?file=text-keys-sample.csv&force=true"
# path traversal -> 400
curl.exe -s -w "`n%{http_code}`n" -X POST -H "Authorization: Bearer $token" "http://localhost:8081/api/imports/text-keys?file=../application.yml"
# файл з оновленнями (змінений/незмінений/новий рядок)
Invoke-RestMethod -Method Post -Headers $h -Uri "http://localhost:8081/api/imports/text-keys?file=text-keys-sample-v2.csv"

# --- БД ---
docker compose exec mariadb mariadb -uroot -proot tms_db -e "SELECT id,key_name,created_by,updated_by FROM text_keys WHERE key_name LIKE 'import.%'; SELECT * FROM audit_revision ORDER BY id DESC LIMIT 5; SELECT id,rev,revtype,key_name FROM text_keys_aud ORDER BY rev DESC LIMIT 5; SELECT project_id,version_no,operation,db_user,name FROM projects_db_history;"
```
Приклад `text-keys-sample.csv` розрахований на seed-проєкт «Limbus Company Localization» (контекст Liquibase `dev`).

---

# Lab 12 — Reporting (PDF: FreeMarker + openhtmltopdf)

**Версії (перевірено на Maven Central 2026-12-05):** `io.github.openhtmltopdf:openhtmltopdf-pdfbox:1.1.100` (PDFBox 3.0.8; гілка 1.2.x вийшла лише днями раніше, тож узято найновіший випуск, якому понад місяць) і `org.freemarker:freemarker:2.3.35`. Версії — у `pom.xml` (`openhtmltopdf.version`, `freemarker.version`).

| Завдання | Де |
|---|---|
| 1 Бібліотеки, шаблонізатор, залежності | `pom.xml`, `report/ReportConfig` (FreeMarker як бібліотека, шаблони `reports/templates/*.ftlx`), `report/PdfRenderer` |
| 2 Клієнтський документ, спільний CSS через `#include` | `project-confirmation.ftlx`, `_styles.css`; `GET /api/projects/{id}/confirmation.pdf` |
| 3 Окремі DTO для друку, обчислення в Java | `report/doc/*`, `ReportDataService`, `ReportFormats` (дати, часова зона, відсотки) |
| 4 Кирилиця: шрифт вбудовано, перевірка на старті | `resources/fonts/DejaVuSans*.ttf`, `report/PdfFonts` |
| 5 Адмін-звіт: номери сторінок, шапка таблиці на кожній сторінці, ліміт | `translations-report.ftlx`, `GET /api/reports/translations.pdf` (ADMIN), `app.reports.max-rows` → 422 |
| 6 Помилка шаблону/рендеру ≠ напівпорожній файл | PDF збирається повністю в пам'яті; будь-який збій → `ReportGenerationException` → JSON 500 |
| 7-8 Ще один PDF, збережений для ідемпотентності | `translation-receipt.ftlx`, `GET /api/translations/{id}/receipt.pdf`, таблиця `stored_documents` (міграція `010`), `StoredDocumentService` |

Доступ: звіт — лише ADMIN; підтвердження проєкту й квитанція — будь-який авторизований користувач (`SecurityConfig`).
Шрифти DejaVu вбудовано в PDF, тому на сервері/в Docker-образі системні шрифти не потрібні. Ліцензія шрифтів: `fonts/LICENSE-DejaVu.txt`.

### Перевірка вручну (PowerShell)
```powershell
$base = "http://localhost:8081"; $h = @{ Authorization = "Bearer $token" }
New-Item -ItemType Directory -Force out | Out-Null

# 1) клієнтський документ
Invoke-WebRequest -UseBasicParsing -Headers $h -Uri "$base/api/projects/1/confirmation.pdf" -OutFile out\confirmation.pdf

# 2) адмін-звіт (спершу можна додати багато рядків, щоб вийшло кілька сторінок)
docker compose exec mariadb mariadb -uroot -proot tms_db -e "INSERT INTO translations (text_key_id, language_code, translated_text, translator_name, status) SELECT (SELECT MIN(id) FROM text_keys), 'uk', CONCAT('Demo translation ', seq), 'demo', 'PENDING' FROM seq_1_to_120;"
Invoke-WebRequest -UseBasicParsing -Headers $h -Uri "$base/api/reports/translations.pdf" -OutFile out\report.pdf

# 3) ліміт: перезапустіть core-service з $env:APP_REPORTS_MAX_ROWS="5" -> 422 і зрозуміле повідомлення
curl.exe -s -w "`nHTTP %{http_code}`n" -H "Authorization: Bearer $token" "$base/api/reports/translations.pdf"

# 4) ідемпотентна квитанція (переклад має бути APPROVED: PATCH /api/translations/{id}/approve)
$r1 = Invoke-WebRequest -UseBasicParsing -Headers $h -Uri "$base/api/translations/1/receipt.pdf" -OutFile out\receipt1.pdf -PassThru
$r2 = Invoke-WebRequest -UseBasicParsing -Headers $h -Uri "$base/api/translations/1/receipt.pdf" -OutFile out\receipt2.pdf -PassThru
$r1.Headers["X-Document-Source"], $r2.Headers["X-Document-Source"]      # generated, stored
$r1.Headers["X-Document-Sha256"], $r2.Headers["X-Document-Sha256"]     # однакові
(Get-FileHash out\receipt1.pdf).Hash -eq (Get-FileHash out\receipt2.pdf).Hash   # True
docker compose exec mariadb mariadb -uroot -proot tms_db -e "SELECT id,doc_type,entity_id,LENGTH(content) bytes,sha256,created_at,created_by FROM stored_documents;"
# перезапустіть core-service і повторіть запит: X-Document-Source = stored, той самий sha256
```
