# КР №3. Студия звукозаписи

Backend на Java 21, Spring Boot и PostgreSQL. Основная запись — заказ на студийную запись, справочник — клиенты. JavaFX-проект КР №2 находится в корне репозитория.

## Запуск

В корне репозитория выполните команды в PowerShell. Блок создаёт `.env` при первом запуске и генерирует локальные пароли и ключ JWT.

```powershell
if (!(Test-Path .env)) {
  $bytes = New-Object byte[] 32
  $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
  try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
  $jwt = [Convert]::ToBase64String($bytes)
  $suffix = [Guid]::NewGuid().ToString('N')
  $config = Get-Content .env.example -Raw
  $config = $config.Replace("POSTGRES_PASSWORD=", "POSTGRES_PASSWORD=Db1_$suffix")
  $config = $config.Replace("JWT_SECRET_BASE64=", "JWT_SECRET_BASE64=$jwt")
  $config = $config.Replace("BOOTSTRAP_ADMIN_PASSWORD=", "BOOTSTRAP_ADMIN_PASSWORD=Admin1_$suffix")
  [IO.File]::WriteAllText((Join-Path $PWD '.env'), $config, [Text.UTF8Encoding]::new($false))
}
docker compose --env-file .env -f backend/docker-compose.yml up --build -d --wait
```

Можно также скопировать `.env.example` и заполнить три пустых значения вручную. Ключ JWT должен быть Base64-строкой от 32 случайных байт. Временный пароль администратора берётся из локального `.env`. Вход по умолчанию — `admin@example.org`. При первом входе смените пароль. Переменные администратора применяются при создании первой учётной записи.

- Healthcheck — `http://localhost:8080/actuator/health`.
- Swagger UI — `http://localhost:8080/swagger-ui.html`.
- OpenAPI — `http://localhost:8080/v3/api-docs`.
- Клиентам API следует передавать `Authorization: Bearer <accessToken>`. После обновления нужно сохранить новый refresh-токен.

```powershell
mvn -f backend/pom.xml test
docker compose --env-file .env -f backend/docker-compose.yml down
```

Обычная остановка сохраняет данные именованного тома PostgreSQL. Порты опубликованы на localhost.

## База и правила

- V1 создаёт исходную схему из КР №1 и заполняет её учебными данными. V2 дополняет таблицы и сохраняет старые числовые ключи. Для REST API добавлены UUID и уникальный код заказа. При подключении к существующей базе со схемой КР №1 Flyway отмечает её как V1 и выполняет последующие миграции. Перед подключением к существующей базе сделайте резервную копию. Для обычного запуска Compose создаёт отдельную учебную базу.
- Статусы и тарифы взяты из КР №2. Для приоритета HIGH стоимость увеличивается на 20%. Ценовая категория LOW — до 10 000 ₽, MEDIUM — от 10 000 ₽ до 19 999 ₽, HIGH — от 20 000 ₽. Числовой фильтр применяется к количеству часов, логический — к признаку внесённой предоплаты.
- `VIEWER` читает данные, `EDITOR` также редактирует заказы и заметки, `ADMIN` дополнительно управляет клиентами, пользователями и аудитом. Окончательное удаление архивного заказа доступно администратору при `PERMANENT_DELETE_ENABLED=true`. При выключенном параметре API возвращает 403.
- Для изменения заказа `PUT /api/orders/{id}` передайте версию из карточки. Ответ 409 означает, что нужно перечитать запись. По умолчанию список показывает заказы вне архива, параметр `archive` принимает `ACTIVE`, `ARCHIVED` или `ALL`. Номер страницы начинается с 0, максимальный размер — 100.
- CSV в UTF-8 использует запятые, UUID клиента и разделитель `|` для тегов. Образец заголовка можно получить экспортом. Предпросмотр принимает `file` и `mode` (`CREATE_ONLY` или `UPSERT`). Затем передайте тот же файл и `previewId` в запрос применения. Проверка действует 15 минут и используется один раз. Обрабатываются строки, прошедшие проверку. Конфликты версий при применении возвращаются отдельно. Лимит импорта — 1 МБ и 1000 строк данных.
- Аудит сохраняет успешные входы и изменения. Заголовок `X-Correlation-ID` связывает ответ и запись журнала. Поля пользователей и записи журнала выдаются без хешей и токенов.
