Сборка и запуск студии звукозаписи

Для запуска сайта и PostgreSQL нужен Docker Desktop. Для настольного приложения дополнительно установите JDK 21 и Maven 3.9. Все команды выполняйте в PowerShell из корневой папки проекта.

Первый запуск

Запустите Docker Desktop. Если в корне проекта ещё нет файла .env, создайте его из шаблона.

Copy-Item .env.example .env

В файле .env задайте пароль базы данных POSTGRES_PASSWORD и временный пароль администратора BOOTSTRAP_ADMIN_PASSWORD. Пароль администратора должен содержать буквы и цифры, минимум 12 символов и максимум 72 байта в UTF-8.

Для JWT_SECRET_BASE64 сгенерируйте ключ и скопируйте результат в .env.

$key = New-Object byte[] 32

[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($key)

[Convert]::ToBase64String($key)

Сборка и запуск сайта

powershell -ExecutionPolicy Bypass -File .\backend\start-compose.ps1

Дождитесь статуса Healthy у базы данных и сервера. В браузере откройте localhost на порту 8080. Если меняли APP_PORT, используйте указанный в нём порт.

При первом входе используйте BOOTSTRAP_ADMIN_EMAIL и BOOTSTRAP_ADMIN_PASSWORD из .env. После смены пароля войдите заново.

Запуск JavaFX

При первом запуске дождитесь, пока сервер создаст таблицы. Для следующих запусков JavaFX достаточно запустить базу данных.

docker compose --env-file .env -f backend/docker-compose.yml up -d --wait db

Если файла db-shared.properties ещё нет, создайте его в корне проекта.

Copy-Item .\src\main\resources\database.properties .\db-shared.properties

В db.url замените порт 5432 на значение POSTGRES_PORT из .env. Имя базы после порта должно совпадать с POSTGRES_DB. Укажите в db.user и db.password данные пользователя PostgreSQL с доступом к заказам и клиентам. Добавьте отдельную строку db.shared=true.

Для сборки и запуска приложения выполните команду

mvn javafx:run

На Windows также можно запустить run.bat.

Остановка сайта и базы данных с сохранением данных

docker compose --env-file .env -f backend/docker-compose.yml down
