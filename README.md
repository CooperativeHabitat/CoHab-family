# CoHab Backend

CoHab — семейный список дел. Backend управляет пользователями, семьями, приглашениями, задачами и ролями. PostgreSQL хранит данные, Redis кэширует разрешения, Kafka передаёт уведомления.

Веб-приложение доступно по адресу [CoHab](https://magofrays.sknt.ru/cohab/).

## Локальный запуск

Нужны JDK 25 и Docker. Скопируйте `.env.example` в `.env` для Docker Compose. Для аутентификации используйте свою пару RSA-ключей в PEM. Приватный ключ должен быть в формате PKCS#8.

```bash
mkdir -p src/main/resources/certs
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out src/main/resources/certs/private.pem
openssl pkey -in src/main/resources/certs/private.pem -pubout -out src/main/resources/certs/public.pem
docker compose up -d cohab-db redis kafka1
docker compose up --build cohab-back
```

Контейнер читает ключи из отдельного тома. При монтировании с хоста дайте UID/GID `10001:10001` доступ к каталогу и файлам ключей. Путь к ключам можно переопределить переменными `JWT_PRIVATE_KEY` и `JWT_PUBLIC_KEY` в формате Spring Resource, например `file:/run/keys/private.pem`.

## Схема PostgreSQL

При запуске Liquibase применяет [главный changelog](src/main/resources/db/changelog/db.changelog-master.yaml). Hibernate проверяет получившуюся схему с помощью `ddl-auto: validate`.

| Миграция | Что создаёт или меняет |
| --- | --- |
| [1.0 — базовые таблицы](src/main/resources/db/1.0/01-create-table.sql) | `member` и `personal_info` хранят аккаунт и профиль. `family` ссылается на владельца, `family_member` связывает аккаунты с семьями. `role` хранит роли семьи, а `family_member_roles` — их назначения. `task` ссылается на автора и исполнителя через `family_member`. |
| [2.0 — формат разрешений](src/main/resources/db/2.0/02-update-role.sql) | Переводит `role.access_list` в строковый массив. |
| [3.0 — авторизация и семейный API](src/main/resources/db/3.0) | Создаёт приглашения, refresh-сессии, глобальные роли и внешние идентификаторы. Переносит email в `personal_info`, идентификаторы Google в `external_identity`, а глобальные роли в `global_authority`. Преобразует старые числовые разрешения семьи в имена. |

Порядок уже применённых миграций виден в PostgreSQL.

```sql
SELECT orderexecuted, id, author, filename
FROM public.databasechangelog
ORDER BY orderexecuted;
```

## Swagger и OpenAPI

Маршруты CoHab используют префикс `/api/v1`. При регистрации и первом входе через Google CoHab назначает глобальную роль `VERIFIED_USER`. Роли и их назначения хранятся в PostgreSQL.

По умолчанию Swagger UI открыт на [localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html). Спецификация доступна в [JSON](http://localhost:8080/v3/api-docs) и [YAML](http://localhost:8080/v3/api-docs.yaml).

1. Вызовите `POST /api/v1/auth/registration` или `POST /api/v1/auth/login`.
2. Нажмите **Authorize** в Swagger UI и вставьте значение `token`.
3. Вызовите нужную операцию в Swagger UI.

### Вход через Google

Клиент запрашивает одноразовый authorization code через Google Identity Services со scope `openid email profile`. Для popup-режима добавьте origin фронтенда в **Authorized JavaScript origins** OAuth-клиента Google. [Google Identity Services — Use Code Model](https://developers.google.com/identity/oauth2/web/guides/use-code-model)

На backend задайте `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` и `GOOGLE_REDIRECT_URI`. Для popup укажите точный origin фронтенда, например `http://localhost:5173`, без завершающего слеша. Для redirect-flow значение должно совпасть с URI, переданным клиентом при запросе кода. Секрет OAuth-клиента хранится на backend. [Параметры обмена кода Google](https://developers.google.com/identity/protocols/oauth2/web-server)

После получения кода клиент отправляет его в CoHab.

```http
POST /api/v1/auth/google
Content-Type: application/json
X-Requested-With: XMLHttpRequest

{"code":"CODE_FROM_GOOGLE"}
```

CoHab сам обменивает код на ID-токен Google и проверяет его. После успешного обмена клиент получает пару токенов CoHab.

### Обновление access-токена

Вход по паролю, вход через Google и регистрация возвращают access-токен в поле `token`, refresh-токен в поле `refreshToken` и срок действия access-токена в поле `expiresAt`. Для запросов к защищённому API передавайте `Authorization: Bearer <token>`.

Указывайте сроки действия токенов с единицей времени, например `JWT_EXPIRES_AT=60m` и `REFRESH_TOKEN_TTL=30d`. В `application.yaml` эти значения настраиваются через `security.jwt.expires-at` и `security.jwt.refresh-ttl`.

Для обновления отправьте текущий refresh-токен в теле запроса. Для этой ручки заголовок `Authorization` опускается.

```http
POST /api/v1/auth/refresh
Content-Type: application/json

{"refreshToken":"REFRESH_TOKEN_FROM_COHAB"}
```

Сохраните оба токена из ответа. Предыдущий refresh-токен сразу становится недействительным, поэтому клиенту нужно отправлять только один запрос на обновление за раз. Сессия по умолчанию действует 30 дней с момента входа. Срок настраивается через `REFRESH_TOKEN_TTL` и сохраняется при обновлении. Недействительный, просроченный или уже использованный refresh-токен даёт `401`.

| Операция | Поведение |
| --- | --- |
| `DELETE /api/v1/family/{familyId}` | Владелец удаляет семью вместе с её задачами, ролями, записями об участниках и приглашением. Аккаунты пользователей сохраняются. Успешный ответ — `204`, недостаточно прав — `403`, семья отсутствует — `404`. |
| `DELETE /api/v1/family/{familyId}/members/me` | Участник выходит из семьи. Удаляются его назначения семейных ролей и задачи, в которых он был автором или исполнителем. Семья сохраняется. Владелец может удалить семью через отдельную операцию. |
| `GET /api/v1/task/{familyId}` | Возвращает задачи семьи по возрастанию дедлайна. Фильтры `checked`, `marked`, `issuedTo`, `createdBy`, `dueFrom` и `dueTo` можно комбинировать. `issuedTo` и `createdBy` принимают ID участия в семье. Границы срока включительны. Нужен доступ `SHOW_TASKS`. |
| `GET /api/v1/task/{familyId}/active` | Возвращает непроверенные задачи, включая просроченные и выполненные. Принимает те же фильтры с фиксированным значением `checked=false`. |

## Тесты и GitHub Actions

```bash
./gradlew check bootJar
```

Сквозные тесты запускают приложение на случайном порту. Testcontainers поднимает PostgreSQL 16, Redis 7.2 и Kafka 4.0, WireMock воспроизводит Google OpenID Connect. Для тестов достаточно работающего Docker и JDK 25. RSA-ключи создаются автоматически.

Workflow [Test, publish and deploy](.github/workflows/build.yaml) запускает тесты на каждом push и pull request, сохраняет XML-результаты и HTML-отчёт. После тестов на `main` и тегах `v*` он публикует образ `linux/amd64` и `linux/arm64` в GHCR.

Для включения job **Deploy production** добавьте переменную репозитория `DEPLOY_COMMAND` в **Settings → Secrets and variables → Actions → Variables**. После публикации GitHub Actions выполнит её как Bash-команду в окружении `production`. Переменная `COHAB_IMAGE` содержит ссылку на опубликованный образ с неизменяемым digest. Для ручного запуска выберите **Actions → Test, publish and deploy → Run workflow** и ветку `main` либо релизный тег.
