# AuthMax

Централизованный мультитенантный сервис аутентификации на Spring Boot 3.5 / Java 21.

Один сервис обслуживает несколько клиентских приложений (**tenants**): у каждого свои настройки JWT-TTL, 2FA, email-верификации и OAuth-провайдеров, но пользователи хранятся в общей базе.

---

## Возможности

| Категория | Что поддерживается |
|---|---|
| **Аутентификация** | Email/пароль, OAuth 2.0 (Google, GitHub, Yandex), API-ключи |
| **Токены** | JWT access (HS512) + refresh (хранится в БД, отзывается) |
| **Безопасность** | BCrypt 12, rate-limiting, блокировка после N неудачных входов |
| **2FA** | Email-based 6-значный код (включается per-tenant) |
| **Email** | Верификация, сброс пароля, 2FA — через Outbox Pattern с retry |
| **Multi-tenancy** | Изоляция настроек, свои OAuth-провайдеры и API-ключи per tenant |
| **Валидация токенов** | REST-ручка для backend-микросервисов (`POST /api/v1/validate`) |
| **Аудит** | Лог всех событий безопасности в БД |
| **Управление** | Super Admin Dashboard (`/admin/`) + Tenant Admin API |
| **Аватары пользователей** | Загрузка, авто-кроп 512×512, Yandex S3, per-tenant включение |

### Аватары пользователей

Каждый пользователь может загрузить один аватар (`POST /api/v1/user/avatar`, multipart `file`).
Аватар глобален — виден во всех tenant'ах, где состоит пользователь. Изображение автоматически
обрезается до квадрата и масштабируется до 512×512 px (можно изменить через `APP_AVATAR_CROP_*`).
Хранение — Yandex Object Storage. Функция включается per-tenant флагом `allowAvatars` через
`PUT /api/v1/admin/tenant/{tenantKey}`. Когда включена, поле `avatarUrl` автоматически появляется
в ответах `GET /api/v1/user/profile` и `POST /api/v1/validate`.

---

## Быстрый старт

### Вариант 1 — Docker (рекомендуется)

```bash
git clone https://github.com/maxdo1511/authmax.git
cd authmax

# Запустить PostgreSQL
docker-compose up -d

# Скопировать конфиг
cp env.example env
# При необходимости отредактируй env

# Запустить с тестовыми данными
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=dev"
```

Сервис поднимется на `http://localhost:8080`.

### Вариант 2 — Своя PostgreSQL

```bash
# Создать базу
psql -U postgres -c "CREATE DATABASE authmax;"

# Настроить подключение (или через env)
export DB_USERNAME=postgres
export DB_PASSWORD=your_password

./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=dev"
```

### Тестовые учётные данные (только dev-профиль)

| Роль | Email | Пароль |
|---|---|---|
| USER | `test@example.com` | `SecurePass123` |
| TENANT_ADMIN | `admin@example.com` | `AdminPass123` |

Tenant: `default`

---

## Первые шаги с API

### Логин

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "tenantKey": "default",
    "email": "test@example.com",
    "password": "SecurePass123"
  }'
```

<details>
<summary>Ответ</summary>

```json
{
  "success": true,
  "data": {
    "accessToken": "eyJhbGc...",
    "refreshToken": "refresh_...",
    "expiresIn": 900,
    "tokenType": "Bearer",
    "user": {
      "uid": "550e8400-e29b-41d4-a716-446655440000",
      "email": "test@example.com",
      "firstName": "Test",
      "lastName": "User",
      "emailVerified": true,
      "tenantKey": "default",
      "role": "USER"
    }
  }
}
```
</details>

### Регистрация

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "tenantKey": "default",
    "email": "newuser@example.com",
    "password": "SecurePass123",
    "firstName": "Ivan",
    "lastName": "Petrov"
  }'
```

### Обновление токена

```bash
curl -X POST http://localhost:8080/api/v1/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{"refreshToken": "<refresh_token>"}'
```

### Валидация токена (для backend-сервисов)

```bash
curl -X POST http://localhost:8080/api/v1/validate \
  -H "X-API-Key: ak_live_<your_api_key>" \
  -H "Content-Type: application/json" \
  -d '{
    "token": "<jwt_access_token>",
    "tenantKey": "default"
  }'
```

### Health Check

```bash
curl http://localhost:8080/actuator/health
```

---

## Подключение нового приложения (tenant)

```bash
# 1. Создать tenant (X-Admin-Key из APP_ADMIN_REGISTRATION_KEY)
curl -X POST http://localhost:8080/api/v1/admin/tenant \
  -H "X-Admin-Key: your-admin-key" \
  -H "Content-Type: application/json" \
  -d '{
    "tenantKey": "myapp",
    "name": "My Application",
    "requireEmailVerification": false,
    "require2fa": false,
    "jwtAccessTtlSeconds": 900,
    "jwtRefreshTtlSeconds": 2592000
  }'

# 2. Создать API-ключ для backend-валидации
curl -X POST http://localhost:8080/api/v1/admin/tenant/myapp/api-keys \
  -H "Authorization: Bearer <admin_token>" \
  -H "Content-Type: application/json" \
  -d '{"name": "backend-validator", "scopes": ["validate_token"]}'
```

Подробнее: **[INTEGRATION.md](INTEGRATION.md)**

---

## Конфигурация

Все параметры задаются через переменные окружения. Скопируйте `env.example` → `env` и заполните:

| Переменная | Описание | По умолчанию |
|---|---|---|
| `DB_USERNAME` / `DB_PASSWORD` | Доступ к PostgreSQL | — |
| `APP_JWT_SECRET` | Секрет подписи JWT (≥32 символов) | placeholder |
| `APP_JWT_ACCESS_TTL` | TTL access-токена, сек | `900` |
| `APP_JWT_REFRESH_TTL` | TTL refresh-токена, сек | `2592000` |
| `APP_ADMIN_REGISTRATION_KEY` | Ключ для создания tenants | placeholder |
| `APP_EMAIL_ENABLED` | Включить отправку писем | `true` |
| `SPRING_MAIL_HOST` | SMTP-сервер | — |
| `APP_FEATURE_REQUIRE_EMAIL_VERIFY` | Требовать верификацию email | `true` |
| `APP_FEATURE_2FA_EMAIL` | Включить поддержку 2FA | `true` |
| `APP_SUPERADMIN_USERNAME/PASSWORD` | Логин в `/admin/` дашборд | `admin/admin` |
| `APP_AVATAR_ENABLED` | Включить аватары глобально | `false` |
| `APP_AVATAR_MAX_FILE_SIZE_BYTES` | Макс. размер файла аватара (байт) | `5242880` (5 МБ) |
| `APP_AVATAR_ALLOWED_FORMATS` | Разрешённые форматы (через запятую) | `png,jpeg` |
| `APP_AVATAR_S3_ACCESS_MODE` | Режим URL: `PUBLIC` или `PRESIGNED` | `PUBLIC` |
| `APP_AVATAR_S3_ENDPOINT` | Эндпоинт S3 (Yandex Cloud) | `https://storage.yandexcloud.net` |
| `APP_AVATAR_S3_BUCKET` | Имя бакета S3 | — |
| `APP_AVATAR_S3_REGION` | Регион S3 | `ru-central1` |
| `APP_AVATAR_S3_ACCESS_KEY` / `APP_AVATAR_S3_SECRET_KEY` | Ключи доступа к S3 | — |
| `APP_AVATAR_S3_PUBLIC_BASE_URL` | Публичный URL бакета (для режима PUBLIC) | — |
| `APP_AVATAR_S3_PRESIGN_TTL_SECONDS` | TTL presigned URL (для режима PRESIGNED) | `3600` |
| `APP_AVATAR_CROP_ENABLED` | Включить авто-кроп до квадрата | `true` |
| `APP_AVATAR_CROP_WIDTH` / `APP_AVATAR_CROP_HEIGHT` | Размер итогового аватара (px) | `512` |
| `APP_AVATAR_CROP_OUTPUT_FORMAT` | Формат выходного файла | `png` |

Полный список — в `env.example` и `src/main/resources/application.properties`.

---

## Архитектура

```
Client App (frontend)
        │ JWT
        ▼
┌──────────────────────────────────────────────────┐
│                    AuthMax                        │
│  TenantContextFilter → JwtFilter → ApiKeyFilter  │
│                                                  │
│  AuthController  UserController  ValidationCtrl  │
│       │                │                │        │
│  AuthService      UserService      ApiKeyService │
│       │                                          │
│  JwtService  PasswordService  TwoFactorService   │
│                                                  │
│  EmailService → OutboxEvent → OutboxDispatcher   │
│                         │           (scheduled)  │
│                    SMTP / Log                    │
└──────────────────────────┬───────────────────────┘
                           │
                    PostgreSQL (13 tables)
                           │
            ┌──────────────┴──────────────┐
          users                     tenants
        user_tenants             refresh_tokens
        api_keys              oauth_connections
        outbox_events            audit_logs
              ...
```

**Порядок резолюции tenant:**
1. Claim `tenant` в JWT (authenticated-эндпоинты)
2. Поле `tenantKey` в теле запроса (login, register)
3. API-ключ → tenant lookup (validation endpoint)

---

## Тестирование

```bash
# Все тесты (требуется Docker для Testcontainers)
./mvnw test

# Только unit-тесты
./mvnw test -Dtest="*Test"

# Только integration-тесты
./mvnw test -Dtest="*IntegrationTest"

# Конкретный класс
./mvnw test -Dtest=JwtServiceTest

# Конкретный метод
./mvnw test -Dtest=JwtServiceTest#shouldGenerateValidAccessToken
```

Тесты используют **Testcontainers** (реальная PostgreSQL, не H2). Подробнее: **[TESTING.md](TESTING.md)**

---

## FAQ

**Q: Как отключить email-верификацию для разработки?**

В `env` (или application-dev.properties):
```properties
APP_FEATURE_REQUIRE_EMAIL_VERIFY=false
APP_EMAIL_ENABLED=false
```

---

**Q: Что если refresh-токен истёк?**

Сервер вернёт `401 INVALID_TOKEN`. Пользователя нужно перенаправить на логин. Refresh-токен одноразовый — каждый успешный `/refresh` выдаёт новую пару.

---

**Q: Как подключить Google OAuth?**

```bash
# Добавить OAuth-провайдер для tenant
curl -X POST http://localhost:8080/api/v1/admin/tenant/myapp/oauth/providers \
  -H "Authorization: Bearer <admin_token>" \
  -H "Content-Type: application/json" \
  -d '{
    "providerName": "google",
    "clientId": "your-google-client-id",
    "clientSecret": "your-google-client-secret",
    "enabled": true
  }'
```

Redirect URI для Google Console: `https://authmax.yourdomain.com/api/v1/oauth2/callback/google`

Затем фронтенд редиректит пользователя на:
```
GET /api/v1/oauth2/authorize/google?tenant=myapp&redirect=https://yourapp.com/finish
```

---

**Q: Как использовать один AuthMax для нескольких приложений?**

Создайте отдельный tenant для каждого приложения через `POST /api/v1/admin/tenant`. У каждого tenant свои настройки TTL, 2FA, OAuth-провайдеры и API-ключи. Пользователь может состоять в нескольких tenants с разными ролями.

---

**Q: Как обезопасить инсталляцию в продакшне?**

- Смените все `change_me` в `env`
- JWT secret — минимум 32 случайных символа
- Используйте HTTPS
- Настройте CORS (`APP_SECURITY_CORS_ORIGINS`) только под ваши домены
- Включите real SMTP (`APP_EMAIL_ENABLED=true`)
- Смените пароль Super Admin Dashboard или отключите (`APP_SUPERADMIN_USERNAME=` пусто)

---

**Q: Что делает `/admin/` дашборд?**

Статическая HTML-страница для операторов: просмотр tenants, пользователей, аудит-логов, статистики. Защищена отдельными `APP_SUPERADMIN_*` кредами. Для отключения — оставьте `APP_SUPERADMIN_USERNAME` пустым.

---

**Q: Как запустить без Docker?**

Нужна PostgreSQL (≥15). Создайте базу `authmax`, выставьте `DB_USERNAME`/`DB_PASSWORD`, запустите `./mvnw spring-boot:run`. Flyway создаст схему автоматически.

---

## Стек

| Компонент | Версия |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.5 |
| PostgreSQL | 15+ |
| JJWT | 0.12.5 |
| Flyway | (bundled with Boot) |
| Testcontainers | (bundled with Boot) |
| Lombok | latest |

---

## Лицензия

Proprietary
