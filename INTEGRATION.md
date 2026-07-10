# Документация по интеграции с AuthMax

## Обзор

AuthMax - это централизованный мультитенантный сервис аутентификации, который позволяет различным приложениям использовать единую систему управления пользователями и аутентификации. Этот документ описывает, как интегрировать ваше приложение с AuthMax.

## Концепция Multi-tenancy

### Что такое Tenant?

**Tenant** - это ваше клиентское приложение, которое использует AuthMax для аутентификации. Каждый tenant имеет:

- Уникальный `tenant_key` (например: "myapp-web", "myapp-mobile")
- Индивидуальные настройки (требование email verification, 2FA, лимиты и т.д.)
- Свои API ключи для интеграции
- Опционально свои OAuth провайдеры (Google, GitHub и т.д.)

### Общая база пользователей

Пользователи хранятся в единой базе, но:
- Один пользователь может иметь доступ к нескольким tenant'ам
- Каждый tenant может иметь свои требования к пользователям
- Роли и permissions настраиваются per tenant

**Пример:**
```
User: john@example.com
├── Tenant "myapp-web"
│   ├── Role: USER
│   ├── 2FA: enabled
│   └── Last login: 2025-12-08
└── Tenant "myapp-mobile"
    ├── Role: ADMIN
    ├── 2FA: disabled
    └── Last login: 2025-12-07
```

## Методы интеграции

### 1. REST API (основной способ)

Наиболее универсальный способ интеграции - через REST API endpoints.

**Сценарий:**
1. Пользователь регистрируется/логинится через ваше приложение
2. Ваше приложение отправляет запросы в AuthMax
3. AuthMax возвращает JWT токены
4. Ваше приложение сохраняет токены и использует их для авторизованных запросов
5. Для защищенных endpoints ваше приложение валидирует токены через AuthMax

### 2. OAuth 2.0 (социальная аутентификация)

AuthMax поддерживает OAuth 2.0 провайдеры (Google, GitHub и т.д.).

**Сценарий:**
1. Пользователь нажимает "Login with Google"
2. Ваше приложение редиректит на AuthMax OAuth endpoint
3. AuthMax редиректит на Google
4. Пользователь авторизуется в Google
5. Google редиректит обратно в AuthMax
6. AuthMax создает/находит пользователя и возвращает JWT токены

### 3. API Keys (service-to-service)

Для backend интеграции между сервисами используются API ключи.

**Сценарий:**
1. Ваш backend получает JWT токен от клиента
2. Ваш backend отправляет токен в AuthMax с вашим API ключом
3. AuthMax валидирует токен и возвращает информацию о пользователе (UID)
4. Ваш backend использует UID для авторизации

## Шаг 1: Регистрация Tenant

### Создание Tenant через Admin API

**Endpoint:** `POST /api/v1/admin/tenant`

**Требования:** TENANT_ADMIN роль

**Request:**
```json
{
  "tenantKey": "myapp-web",
  "name": "My Application Web",
  "description": "Web version of My Application",
  "settings": {
    "requireEmailVerification": true,
    "allowRegistration": true,
    "allowPasswordAuth": true,
    "allowOauth": true,
    "require2FA": false,
    "allowApiKeyAuth": true,
    "jwtAccessTtlSeconds": 900,
    "jwtRefreshTtlSeconds": 2592000,
    "maxLoginAttempts": 5,
    "lockoutDurationMinutes": 30
  }
}
```

**Response (201):**
```json
{
  "success": true,
  "data": {
    "id": 1,
    "tenantKey": "myapp-web",
    "name": "My Application Web",
    "description": "Web version of My Application",
    "isActive": true,
    "settings": {
      "requireEmailVerification": true,
      "allowRegistration": true,
      "allowPasswordAuth": true,
      "allowOauth": true,
      "require2FA": false,
      "allowApiKeyAuth": true,
      "jwtAccessTtlSeconds": 900,
      "jwtRefreshTtlSeconds": 2592000,
      "emailVerificationTtlHours": 24,
      "passwordResetTtlHours": 2,
      "maxLoginAttempts": 5,
      "lockoutDurationMinutes": 30
    },
    "createdAt": "2025-12-08T10:00:00Z"
  }
}
```

### Настройки Tenant

| Параметр | Тип | Default | Описание |
|----------|-----|---------|----------|
| `requireEmailVerification` | boolean | true | Требовать верификацию email перед логином |
| `allowRegistration` | boolean | true | Разрешить публичную регистрацию |
| `allowPasswordAuth` | boolean | true | Разрешить аутентификацию по паролю |
| `allowOauth` | boolean | false | Разрешить OAuth аутентификацию |
| `require2FA` | boolean | false | Требовать 2FA для всех пользователей |
| `allowApiKeyAuth` | boolean | false | Разрешить API key аутентификацию |
| `jwtAccessTtlSeconds` | integer | 900 | TTL access токена (15 мин) |
| `jwtRefreshTtlSeconds` | integer | 2592000 | TTL refresh токена (30 дней) |
| `maxLoginAttempts` | integer | 5 | Максимум попыток логина |
| `lockoutDurationMinutes` | integer | 30 | Длительность блокировки после превышения лимита |
| `authDelivery` | enum | `HEADER` | Способ доставки токенов: `HEADER` или `COOKIE` (см. ниже) |
| `registrationMode` | enum | `OPEN` | Политика регистрации: `OPEN` / `DOMAIN_WHITELIST` / `INVITE_ONLY` / `DISABLED` |
| `autoJoinByDomain` | boolean | false | Авто-привязка пользователя к tenant'у по домену email |

> Поля передаются в `POST`/`PUT /api/v1/admin/tenant` **плоско** (без вложенного `settings`),
> например `{ "tenantKey": "...", "name": "...", "authDelivery": "COOKIE", "registrationMode": "DOMAIN_WHITELIST" }`.

## Корпоративная аутентификация

Эти возможности настраиваются **на уровне tenant'а** — у разных приложений может быть разное
поведение (одно ходит с заголовком, другое — через cookie; в одном открытая регистрация, в другом —
только по приглашению). Управляются через `/api/v1/admin/tenant/**` (роль `TENANT_ADMIN`).

### Доставка токенов через cookie (`authDelivery`)

По умолчанию (`HEADER`) токены возвращаются в теле JSON, и клиент отправляет access-токен через
`Authorization: Bearer` — как описано во всех сценариях ниже. Это подходит для мобильных приложений,
бэкендов и кросс-доменных SPA.

Для веб-приложения **на том же домене**, что и AuthMax, можно включить режим `COOKIE`:

```json
PUT /api/v1/admin/tenant/myapp-web
{ "authDelivery": "COOKIE" }
```

Тогда при `login` / `refresh` / `login/2fa` / OAuth-callback сервер ставит **HttpOnly**-cookie:

```
Set-Cookie: am_access=<jwt>;       HttpOnly; Secure; SameSite=Strict; Path=/
Set-Cookie: am_refresh=<token>;    HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth
```

- **refresh-токен в режиме COOKIE не возвращается в теле ответа** — он живёт только в HttpOnly-cookie
  и недоступен из JavaScript (защита от XSS-кражи). Access-токен дублируется в теле для удобства.
- `JwtAuthenticationFilter` читает access-токен из cookie `am_access`, когда нет заголовка
  `Authorization`. То есть на фронте не нужно вручную подставлять токен — браузер шлёт cookie сам.
- `refresh` и `logout` берут refresh-токен из cookie `am_refresh`, тело запроса можно не отправлять.

**Запрос с cookie (браузер):**
```javascript
// Логин: токены окажутся в HttpOnly-cookie, JS их не видит
await fetch('https://authmax.example.com/api/v1/auth/login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  credentials: 'include', // обязательно, чтобы браузер принимал/слал cookie
  body: JSON.stringify({ tenantKey: 'myapp-web', email, password })
});

// Последующие запросы — тоже с credentials: 'include', без Authorization
await fetch('https://authmax.example.com/api/v1/user/profile', { credentials: 'include' });
```

> Cookie-режим рассчитан на **same-site**: cookie ставятся с `SameSite=Strict`, поэтому
> кросс-доменные клиенты их не получают и должны использовать заголовок (`authDelivery: HEADER`).

#### Разрешённые домены для cookie (CSRF)

Поскольку cookie прикрепляются браузером автоматически, изменяющие запросы (POST/PUT/PATCH/DELETE),
аутентифицированные **через cookie**, проходят CSRF-проверку: заголовок `Origin` должен совпадать с
одним из разрешённых origin'ов tenant'а. Список настраивается самостоятельно:

```json
POST /api/v1/admin/tenant/myapp-web/cookie-origins
{ "origin": "https://app.company.com" }

GET    /api/v1/admin/tenant/myapp-web/cookie-origins
DELETE /api/v1/admin/tenant/myapp-web/cookie-origins/{id}
```

> ⚠️ Tenant в режиме `COOKIE` должен иметь хотя бы один cookie-origin, иначе изменяющие запросы
> будут отклонены с `403`. Запросы с `Authorization: Bearer` под CSRF-проверку не попадают.

### Политика регистрации (`registrationMode`)

Применяется на **всех путях создания аккаунта** — обычная регистрация и первый вход через OAuth.
На логин уже существующих участников не влияет.

| Режим | Кто может создать аккаунт |
|-------|---------------------------|
| `OPEN` | любой (поведение по умолчанию) |
| `DOMAIN_WHITELIST` | только email с доменом из allow-list |
| `INVITE_ONLY` | только по валидному приглашению |
| `DISABLED` | никто (эквивалент `allowRegistration=false`) |

#### Whitelist доменов

```json
POST /api/v1/admin/tenant/myapp-web/email-domains
{ "domain": "company.com" }

GET    /api/v1/admin/tenant/myapp-web/email-domains
DELETE /api/v1/admin/tenant/myapp-web/email-domains/{id}
```

При `registrationMode = DOMAIN_WHITELIST` попытка зарегистрироваться с чужого домена вернёт
`403 EMAIL_DOMAIN_NOT_ALLOWED`.

#### Приглашения (`INVITE_ONLY`)

Админ tenant'а выпускает приглашение — на email уходит письмо со ссылкой-токеном:

```json
POST /api/v1/admin/tenant/myapp-web/invitations
{ "email": "newhire@company.com", "role": "USER" }
```

**Response (201)** — `token` показывается **один раз** (для ссылки):
```json
{
  "success": true,
  "data": {
    "id": 10,
    "email": "newhire@company.com",
    "role": "USER",
    "status": "PENDING",
    "token": "kJ3f...big-random...",
    "expiresAt": "2026-06-28T10:00:00Z"
  }
}
```

```json
GET    /api/v1/admin/tenant/myapp-web/invitations        // список (без token)
DELETE /api/v1/admin/tenant/myapp-web/invitations/{id}   // отозвать
```

Пользователь завершает регистрацию, передав токен в обычный `register`:
```json
POST /api/v1/auth/register
{ "tenantKey": "myapp-web", "email": "newhire@company.com",
  "password": "SecurePass123", "firstName": "New", "inviteToken": "kJ3f..." }
```
Принятие приглашения **сразу помечает email верифицированным** и выдаёт роль из приглашения.
Без валидного токена в режиме `INVITE_ONLY` регистрация вернёт `403 INVITE_REQUIRED`.

### Авто-привязка по домену (`autoJoinByDomain`)

Если включено и домен email пользователя есть в whitelist, то пользователь, входящий в tenant, в
котором он ещё не состоит, автоматически получает членство (роль `USER`) вместо отказа. Удобно для
корпоративного портала: любой сотрудник с `@company.com` получает доступ при первом входе.

### Аватары пользователей (`allowAvatars`)

AuthMax поддерживает загрузку аватара пользователя. Аватар — **глобальный**: один значок на
пользователя, виден во всех tenant'ах. Хранится в Yandex Object Storage (S3-совместимый). По умолчанию
функция отключена глобально (`APP_AVATAR_ENABLED=false`).

#### Включение для tenant'а

```json
PUT /api/v1/admin/tenant/myapp-web
{ "allowAvatars": true }
```

Пока `allowAvatars` не установлен явно, используется глобальный флаг `APP_AVATAR_ENABLED`. При
`false` эндпоинты `/api/v1/user/avatar` возвращают `403 AVATARS_DISABLED`, а поле `avatarUrl` в
ответах `profile` и `validate` отсутствует.

#### API аватара

| Метод | Путь | Описание |
|-------|------|----------|
| `POST` | `/api/v1/user/avatar` | Загрузить или заменить аватар (multipart/form-data, поле `file`) |
| `GET` | `/api/v1/user/avatar` | Получить URL текущего аватара |
| `DELETE` | `/api/v1/user/avatar` | Удалить аватар |

Все три эндпоинта требуют JWT в `Authorization: Bearer` (или cookie в COOKIE-режиме).

**Пример загрузки (curl):**

```bash
curl -X POST https://authmax.example.com/api/v1/user/avatar \
  -H "Authorization: Bearer <access_token>" \
  -F "file=@photo.png"
```

**Ответ:**
```json
{
  "success": true,
  "data": {
    "avatarUrl": "https://storage.yandexcloud.net/my-bucket/avatars/550e8400-e29b-41d4-a716-446655440000.png",
    "updatedAt": "2026-07-10T12:00:00Z"
  }
}
```

Загруженное изображение автоматически обрезается до квадрата и масштабируется до 512×512 px (настраивается
через `APP_AVATAR_CROP_*`). Принимаются форматы `png` и `jpeg` (список задаётся `APP_AVATAR_ALLOWED_FORMATS`).

#### Получение `avatarUrl` в validate и profile

Как только аватар загружен и функция включена для tenant'а, поле `avatarUrl` **автоматически**
появляется в ответах двух эндпоинтов:

**`GET /api/v1/user/profile` (требует JWT):**
```json
{
  "success": true,
  "data": {
    "uid": "550e8400-e29b-41d4-a716-446655440000",
    "email": "user@example.com",
    "firstName": "John",
    "lastName": "Doe",
    "avatarUrl": "https://storage.yandexcloud.net/my-bucket/avatars/550e8400-e29b-41d4-a716-446655440000.png"
  }
}
```

**`POST /api/v1/validate` (сервис-к-сервису, требует X-API-Key):**
```json
{
  "success": true,
  "data": {
    "valid": true,
    "userUid": "550e8400-e29b-41d4-a716-446655440000",
    "email": "user@example.com",
    "tenantKey": "myapp-web",
    "roles": ["USER"],
    "expiresAt": "2026-07-10T12:15:00Z",
    "avatarUrl": "https://storage.yandexcloud.net/my-bucket/avatars/550e8400-e29b-41d4-a716-446655440000.png"
  }
}
```

Если у пользователя нет аватара или `allowAvatars` выключен для данного tenant'а, поле `avatarUrl`
в ответе отсутствует (не `null`, а просто не включается). URL берётся из БД напрямую — не из JWT-клейма,
поэтому всегда актуален.

## Шаг 2: Получение API ключа

### Создание API ключа

**Endpoint:** `POST /api/v1/admin/tenant/{tenantKey}/api-keys`

**Request:**
```json
{
  "name": "Production Backend",
  "description": "API key for production backend service",
  "scopes": ["validate_token"],
  "expiresInDays": 365
}
```

**Response (201):**
```json
{
  "success": true,
  "data": {
    "apiKey": "ak_live_h3k9d8f7s6g5h4j3k2l1m9n8b7v6c5x4",
    "keyId": 1,
    "name": "Production Backend",
    "description": "API key for production backend service",
    "scopes": ["validate_token"],
    "expiresAt": "2026-12-08T10:00:00Z"
  }
}
```

**⚠️ ВАЖНО:** API ключ показывается только один раз! Сохраните его в безопасном месте.

### Хранение API ключа

```bash
# Environment variable (рекомендуется)
AUTHMAX_API_KEY=ak_live_h3k9d8f7s6g5h4j3k2l1m9n8b7v6c5x4

# Или в конфигурации приложения
authmax.api-key=${AUTHMAX_API_KEY}
```

## Интеграция: Frontend приложение

### Сценарий 1: Регистрация нового пользователя

#### 1. Регистрация

**Endpoint:** `POST /api/v1/auth/register`

**Request:**
```javascript
const response = await fetch('https://authmax.example.com/api/v1/auth/register', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    tenantKey: 'myapp-web',
    email: 'user@example.com',
    password: 'SecurePass123!',
    firstName: 'John',
    lastName: 'Doe'
  })
});

const data = await response.json();
```

**Response (201):**
```json
{
  "success": true,
  "message": "Registration successful. Please verify your email.",
  "data": {
    "userId": "550e8400-e29b-41d4-a716-446655440000",
    "email": "user@example.com",
    "emailVerificationRequired": true
  }
}
```

#### 2. Верификация Email

Пользователь получает email со ссылкой:
```
https://yourapp.com/verify?token=verification_token_here
```

Ваше приложение отправляет токен в AuthMax:

**Endpoint:** `POST /api/v1/auth/verify-email`

**Request:**
```javascript
const response = await fetch('https://authmax.example.com/api/v1/auth/verify-email', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    token: verificationToken
  })
});
```

**Response (200):**
```json
{
  "success": true,
  "message": "Email verified successfully"
}
```

### Сценарий 2: Логин

**Endpoint:** `POST /api/v1/auth/login`

**Request:**
```javascript
const response = await fetch('https://authmax.example.com/api/v1/auth/login', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    tenantKey: 'myapp-web',
    email: 'user@example.com',
    password: 'SecurePass123!'
  })
});

const data = await response.json();
```

**Response (200) - Успешный логин:**
```json
{
  "success": true,
  "data": {
    "accessToken": "eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiI1NTBlODQwMC1lMjliLTQxZDQtYTcxNi00NDY2NTU0NDAwMDAiLCJlbWFpbCI6InVzZXJAZXhhbXBsZS5jb20iLCJ0ZW5hbnQiOiJteWFwcC13ZWIiLCJyb2xlcyI6WyJVU0VSIl0sImlhdCI6MTczMzY1NjgwMCwiZXhwIjoxNzMzNjU3NzAwLCJpc3MiOiJhdXRoLXNlcnZpY2UifQ.signature",
    "refreshToken": "refresh_h8j7k6l5m4n3b2v1c0x9z8y7w6v5u4t3s2r1q0p9o8n7m6l5k4j3h2g1f0e9d8c7",
    "expiresIn": 900,
    "tokenType": "Bearer",
    "user": {
      "uid": "550e8400-e29b-41d4-a716-446655440000",
      "email": "user@example.com",
      "firstName": "John",
      "lastName": "Doe",
      "emailVerified": true
    }
  }
}
```

**Response (403) - Требуется 2FA:**
```json
{
  "success": false,
  "error": {
    "code": "2FA_REQUIRED",
    "message": "Two-factor authentication required",
    "challengeId": "2fa_challenge_abc123"
  }
}
```

#### Если требуется 2FA:

**Endpoint:** `POST /api/v1/auth/login/2fa`

**Request:**
```javascript
const response = await fetch('https://authmax.example.com/api/v1/auth/login/2fa', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    challengeId: '2fa_challenge_abc123',
    code: '123456'  // Код из email
  })
});
```

**Response:** Те же токены, что и при обычном логине.

### Сценарий 3: Хранение токенов

**В браузере (Web приложение):**

```javascript
class AuthService {
  // Сохранить токены после логина
  saveTokens(accessToken, refreshToken) {
    // Access token в memory (не в localStorage!)
    this.accessToken = accessToken;

    // Refresh token в httpOnly cookie (через backend) или secure storage
    // НИКОГДА не храните refresh token в localStorage!
    localStorage.setItem('hasSession', 'true'); // только флаг
  }

  // Получить access token
  getAccessToken() {
    return this.accessToken;
  }

  // Проверить авторизацию
  isAuthenticated() {
    return this.accessToken != null && !this.isTokenExpired(this.accessToken);
  }

  // Проверить истечение токена
  isTokenExpired(token) {
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      return Date.now() >= payload.exp * 1000;
    } catch (e) {
      return true;
    }
  }
}
```

**⚠️ Безопасность:**
- ✅ Access token - в памяти (переменная)
- ✅ Refresh token - в httpOnly cookie или secure storage
- ❌ НЕ храните токены в localStorage (XSS уязвимость)
- ❌ НЕ храните токены в обычных cookies (CSRF уязвимость)

> 💡 Для same-site веб-приложений можно вообще не хранить токены на фронте: включите у tenant'а
> `authDelivery: COOKIE` — AuthMax сам положит токены в HttpOnly-cookie (refresh недоступен из JS),
> а CSRF закроется проверкой Origin. См. раздел **Корпоративная аутентификация**.

### Сценарий 4: Обновление access токена

**Endpoint:** `POST /api/v1/auth/refresh`

**Request:**
```javascript
const response = await fetch('https://authmax.example.com/api/v1/auth/refresh', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    refreshToken: storedRefreshToken
  })
});

const data = await response.json();
// data.data.accessToken - новый access token
```

**Автоматическое обновление:**

```javascript
class AuthService {
  async makeAuthenticatedRequest(url, options = {}) {
    // Проверить, не истек ли токен
    if (this.isTokenExpired(this.accessToken)) {
      // Обновить токен
      await this.refreshAccessToken();
    }

    // Выполнить запрос с валидным токеном
    return fetch(url, {
      ...options,
      headers: {
        ...options.headers,
        'Authorization': `Bearer ${this.accessToken}`
      }
    });
  }

  async refreshAccessToken() {
    const response = await fetch('https://authmax.example.com/api/v1/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: this.refreshToken })
    });

    const data = await response.json();
    if (data.success) {
      this.accessToken = data.data.accessToken;
    } else {
      // Refresh token истек или невалиден - требуется повторный логин
      this.logout();
      throw new Error('Session expired. Please log in again.');
    }
  }
}
```

### Сценарий 5: Logout

**Endpoint:** `POST /api/v1/auth/logout`

**Request:**
```javascript
const response = await fetch('https://authmax.example.com/api/v1/auth/logout', {
  method: 'POST',
  headers: {
    'Authorization': `Bearer ${accessToken}`,
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    refreshToken: refreshToken
  })
});
```

**Response (200):**
```json
{
  "success": true,
  "message": "Logged out successfully"
}
```

**После logout:**
```javascript
authService.logout = async function() {
  await fetch('https://authmax.example.com/api/v1/auth/logout', {
    method: 'POST',
    headers: {
      'Authorization': `Bearer ${this.accessToken}`,
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({ refreshToken: this.refreshToken })
  });

  // Очистить локальное состояние
  this.accessToken = null;
  this.refreshToken = null;
  localStorage.removeItem('hasSession');

  // Редирект на login
  window.location.href = '/login';
};
```

### Сценарий 6: OAuth Login (Google, GitHub)

**1. Инициировать OAuth flow:**

```html
<a href="https://authmax.example.com/api/v1/oauth2/authorize/google?tenant=myapp-web">
  Login with Google
</a>
```

**2. AuthMax редиректит на Google → пользователь авторизуется → Google редиректит обратно**

**3. Ваше приложение получает токены через callback:**

```javascript
// AuthMax редиректит на ваш callback URL с токенами
// Например: https://yourapp.com/oauth/callback?access_token=...&refresh_token=...

const urlParams = new URLSearchParams(window.location.search);
const accessToken = urlParams.get('access_token');
const refreshToken = urlParams.get('refresh_token');

// Сохранить токены
authService.saveTokens(accessToken, refreshToken);

// Редирект на dashboard
window.location.href = '/dashboard';
```

## Интеграция: Backend приложение

### Сценарий 1: Валидация токена от клиента

Ваш backend получает JWT токен от frontend и должен его валидировать.

**Endpoint:** `POST /api/v1/validate`

**Headers:**
```
X-API-Key: ak_live_h3k9d8f7s6g5h4j3k2l1m9n8b7v6c5x4
Content-Type: application/json
```

**Request:**
```json
{
  "token": "eyJhbGciOiJIUzUxMiJ9...",
  "tenantKey": "myapp-web"
}
```

**Response (200) - Валидный токен:**
```json
{
  "success": true,
  "data": {
    "valid": true,
    "userUid": "550e8400-e29b-41d4-a716-446655440000",
    "email": "user@example.com",
    "tenantKey": "myapp-web",
    "roles": ["USER"],
    "expiresAt": "2025-12-08T10:15:00Z"
  }
}
```

**Response (200) - Невалидный токен:**
```json
{
  "success": true,
  "data": {
    "valid": false,
    "reason": "Token expired"
  }
}
```

### Пример: Node.js/Express middleware

```javascript
const axios = require('axios');

// Middleware для проверки аутентификации
async function authenticate(req, res, next) {
  try {
    // Извлечь токен из заголовка
    const authHeader = req.headers.authorization;
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      return res.status(401).json({ error: 'No token provided' });
    }

    const token = authHeader.substring(7);

    // Валидировать токен через AuthMax
    const response = await axios.post('https://authmax.example.com/api/v1/validate', {
      token: token,
      tenantKey: process.env.TENANT_KEY
    }, {
      headers: {
        'X-API-Key': process.env.AUTHMAX_API_KEY,
        'Content-Type': 'application/json'
      }
    });

    const validation = response.data.data;

    if (!validation.valid) {
      return res.status(401).json({ error: 'Invalid token', reason: validation.reason });
    }

    // Добавить информацию о пользователе в request
    req.user = {
      uid: validation.userUid,
      email: validation.email,
      roles: validation.roles
    };

    next();
  } catch (error) {
    console.error('Authentication error:', error);
    return res.status(500).json({ error: 'Authentication service unavailable' });
  }
}

// Использование
app.get('/api/protected', authenticate, (req, res) => {
  res.json({
    message: 'This is protected data',
    user: req.user
  });
});
```

### Пример: Python/Flask decorator

```python
import requests
import os
from functools import wraps
from flask import request, jsonify

AUTHMAX_URL = os.environ.get('AUTHMAX_URL', 'https://authmax.example.com')
AUTHMAX_API_KEY = os.environ['AUTHMAX_API_KEY']
TENANT_KEY = os.environ['TENANT_KEY']

def require_auth(f):
    @wraps(f)
    def decorated_function(*args, **kwargs):
        # Извлечь токен
        auth_header = request.headers.get('Authorization')
        if not auth_header or not auth_header.startswith('Bearer '):
            return jsonify({'error': 'No token provided'}), 401

        token = auth_header[7:]

        # Валидировать через AuthMax
        try:
            response = requests.post(
                f'{AUTHMAX_URL}/api/v1/validate',
                json={
                    'token': token,
                    'tenantKey': TENANT_KEY
                },
                headers={
                    'X-API-Key': AUTHMAX_API_KEY,
                    'Content-Type': 'application/json'
                }
            )

            validation = response.json()['data']

            if not validation['valid']:
                return jsonify({'error': 'Invalid token', 'reason': validation.get('reason')}), 401

            # Добавить пользователя в request context
            request.user = {
                'uid': validation['userUid'],
                'email': validation['email'],
                'roles': validation['roles']
            }

            return f(*args, **kwargs)

        except Exception as e:
            print(f'Authentication error: {e}')
            return jsonify({'error': 'Authentication service unavailable'}), 500

    return decorated_function

# Использование
@app.route('/api/protected')
@require_auth
def protected_route():
    return jsonify({
        'message': 'This is protected data',
        'user': request.user
    })
```

### Пример: Java/Spring Boot

```java
@Component
public class AuthMaxAuthenticationFilter extends OncePerRequestFilter {

    @Value("${authmax.url}")
    private String authMaxUrl;

    @Value("${authmax.api-key}")
    private String authMaxApiKey;

    @Value("${authmax.tenant-key}")
    private String tenantKey;

    private final RestTemplate restTemplate;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        // Извлечь токен
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {
            // Валидировать через AuthMax
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-API-Key", authMaxApiKey);
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, String> body = Map.of(
                "token", token,
                "tenantKey", tenantKey
            );

            HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<ValidationResponse> validationResponse = restTemplate.postForEntity(
                authMaxUrl + "/api/v1/validate",
                entity,
                ValidationResponse.class
            );

            ValidationData validation = validationResponse.getBody().getData();

            if (!validation.isValid()) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("{\"error\":\"Invalid token\"}");
                return;
            }

            // Установить аутентификацию в SecurityContext
            UserAuthentication authentication = new UserAuthentication(
                validation.getUserUid(),
                validation.getEmail(),
                validation.getRoles()
            );
            SecurityContextHolder.getContext().setAuthentication(authentication);

            filterChain.doFilter(request, response);

        } catch (Exception e) {
            logger.error("Authentication error", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"error\":\"Authentication service unavailable\"}");
        }
    }
}
```

### Кеширование результатов валидации

Для уменьшения нагрузки на AuthMax можно кешировать результаты валидации:

```javascript
const NodeCache = require('node-cache');
const tokenCache = new NodeCache({ stdTTL: 600 }); // 10 минут

async function validateToken(token) {
  // Проверить кеш
  const cached = tokenCache.get(token);
  if (cached) {
    return cached;
  }

  // Валидировать через AuthMax
  const response = await axios.post('https://authmax.example.com/api/v1/validate', {
    token: token,
    tenantKey: process.env.TENANT_KEY
  }, {
    headers: {
      'X-API-Key': process.env.AUTHMAX_API_KEY
    }
  });

  const validation = response.data.data;

  // Кешировать только валидные токены
  if (validation.valid) {
    // TTL = время до истечения токена
    const expiresAt = new Date(validation.expiresAt);
    const ttl = Math.floor((expiresAt - Date.now()) / 1000);
    tokenCache.set(token, validation, ttl);
  }

  return validation;
}
```

**⚠️ Важно:** Если пользователь делает logout, токен останется в кеше до истечения TTL. Рассмотрите использование Redis с pub/sub для инвалидации кеша при logout.

## Обработка ошибок

### Стандартный формат ошибок

Все ошибки от AuthMax возвращаются в едином формате:

```json
{
  "success": false,
  "error": {
    "code": "ERROR_CODE",
    "message": "Human-readable error message",
    "details": {
      "additionalField": "value"
    }
  },
  "timestamp": "2025-12-08T10:00:00Z",
  "path": "/api/v1/auth/login"
}
```

### Коды ошибок

| HTTP | Код | Описание | Действие |
|------|-----|----------|----------|
| 400 | `VALIDATION_ERROR` | Ошибка валидации полей | Показать ошибки пользователю |
| 401 | `AUTHENTICATION_FAILED` | Неверные credentials | Показать сообщение об ошибке |
| 401 | `INVALID_TOKEN` | Токен невалиден | Обновить access token или logout |
| 401 | `INVALID_CREDENTIALS` | Неверный email/пароль | Показать ошибку |
| 403 | `EMAIL_NOT_VERIFIED` | Email не верифицирован | Показать форму повторной отправки |
| 403 | `2FA_REQUIRED` | Требуется 2FA | Показать форму ввода 2FA кода |
| 403 | `ACCESS_DENIED` | Доступ запрещен | Показать сообщение об ошибке |
| 403 | `REGISTRATION_DISABLED` | Регистрация в tenant'е отключена | Скрыть форму регистрации |
| 403 | `EMAIL_DOMAIN_NOT_ALLOWED` | Домен email не в whitelist | Сообщить о корпоративном ограничении |
| 403 | `INVITE_REQUIRED` | Нужно приглашение (INVITE_ONLY) | Запросить приглашение у админа |
| 403 | `INVALID_INVITE` | Приглашение неверно/истекло/использовано | Запросить новое приглашение |
| 404 | `USER_NOT_FOUND` | Пользователь не найден | Показать ошибку |
| 404 | `TENANT_NOT_FOUND` | Tenant не найден | Проверить tenant_key |
| 429 | `RATE_LIMIT_EXCEEDED` | Превышен лимит попыток | Показать retry-after |

### Пример обработки

```javascript
async function handleAuthRequest(requestFn) {
  try {
    const response = await requestFn();
    const data = await response.json();

    if (!data.success) {
      switch (data.error.code) {
        case 'EMAIL_NOT_VERIFIED':
          showMessage('Please verify your email before logging in');
          showResendVerificationButton();
          break;

        case '2FA_REQUIRED':
          // Показать форму 2FA
          show2FAForm(data.error.challengeId);
          break;

        case 'RATE_LIMIT_EXCEEDED':
          const retryAfter = data.error.details.retryAfter;
          showMessage(`Too many attempts. Try again in ${retryAfter} seconds`);
          break;

        case 'INVALID_TOKEN':
          // Попробовать обновить токен
          await authService.refreshAccessToken();
          break;

        case 'VALIDATION_ERROR':
          // Показать ошибки валидации
          const errors = data.error.details;
          Object.keys(errors).forEach(field => {
            showFieldError(field, errors[field]);
          });
          break;

        default:
          showMessage(data.error.message);
      }
    }

    return data;
  } catch (error) {
    console.error('Request failed:', error);
    showMessage('Service temporarily unavailable. Please try again later.');
  }
}
```

## Rate Limiting

AuthMax отслеживает попытки логина и блокирует аккаунт при превышении лимита.

### Как работает

1. После неудачной попытки логина счетчик увеличивается
2. После `maxLoginAttempts` (default: 5) аккаунт блокируется на `lockoutDurationMinutes` (default: 30 мин)
3. При успешном логине счетчик сбрасывается

### Response при блокировке

```json
{
  "success": false,
  "error": {
    "code": "RATE_LIMIT_EXCEEDED",
    "message": "Too many login attempts. Please try again later.",
    "details": {
      "retryAfter": 1800
    }
  }
}
```

**Response headers:**
```
Retry-After: 1800
```

### Обработка в клиенте

```javascript
if (data.error?.code === 'RATE_LIMIT_EXCEEDED') {
  const retryAfter = data.error.details.retryAfter;
  const minutes = Math.ceil(retryAfter / 60);

  showMessage(`Too many failed attempts. Your account is temporarily locked. Please try again in ${minutes} minutes.`);

  // Отключить форму логина
  disableLoginForm();

  // Запустить таймер
  startCountdown(retryAfter, () => {
    enableLoginForm();
    showMessage('You can now try logging in again.');
  });
}
```

## Безопасность

### Best Practices

#### 1. Хранение токенов

✅ **DO:**
- Храните access token в памяти (переменная JavaScript)
- Храните refresh token в httpOnly secure cookie
- Используйте HTTPS для всех запросов

❌ **DON'T:**
- НЕ храните токены в localStorage (XSS уязвимость)
- НЕ храните токены в обычных cookies без httpOnly (XSS)
- НЕ логируйте токены
- НЕ отправляйте токены в URL параметрах

#### 2. HTTPS

```javascript
// Проверка HTTPS в production
if (process.env.NODE_ENV === 'production' && !window.location.protocol === 'https:') {
  console.error('HTTPS required in production');
  // Редирект на HTTPS
  window.location.href = 'https://' + window.location.hostname + window.location.pathname;
}
```

#### 3. CORS

AuthMax по умолчанию разрешает CORS только для настроенных origins. Убедитесь, что ваш домен добавлен в whitelist.

#### 4. API ключи

```bash
# Environment variables
AUTHMAX_API_KEY=ak_live_xxx

# Docker secrets
docker secret create authmax_api_key ./api_key.txt

# Kubernetes secrets
kubectl create secret generic authmax-credentials --from-literal=api-key=ak_live_xxx
```

❌ **НЕ коммитьте API ключи в Git!**

#### 5. Валидация на клиенте

```javascript
// Валидация email
function isValidEmail(email) {
  const regex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  return regex.test(email);
}

// Валидация пароля (минимум 8 символов, буквы и цифры)
function isValidPassword(password) {
  return password.length >= 8 &&
         /[a-zA-Z]/.test(password) &&
         /[0-9]/.test(password);
}
```

#### 6. XSS Protection

```javascript
// Экранирование HTML
function escapeHtml(text) {
  const div = document.createElement('div');
  div.textContent = text;
  return div.innerHTML;
}

// Использование
const userName = escapeHtml(user.firstName);
document.getElementById('welcome').innerHTML = `Welcome, ${userName}!`;
```

## Мониторинг и логирование

### Логирование в вашем приложении

```javascript
// Логировать успешную аутентификацию
logger.info('User authenticated', {
  userId: user.uid,
  email: user.email,
  tenant: tenantKey,
  timestamp: new Date().toISOString()
});

// Логировать ошибки аутентификации
logger.warn('Authentication failed', {
  email: email,
  tenant: tenantKey,
  reason: error.code,
  timestamp: new Date().toISOString()
});
```

### Метрики

Рекомендуется отслеживать:
- Количество успешных логинов
- Количество неудачных попыток
- Время ответа AuthMax API
- Количество валидаций токенов
- Rate limit события

## Troubleshooting

### Проблема: "Token expired"

**Причина:** Access token истек (TTL по умолчанию: 15 минут)

**Решение:**
```javascript
// Автоматически обновлять токен перед запросом
if (authService.isTokenExpired(accessToken)) {
  await authService.refreshAccessToken();
}
```

### Проблема: "Invalid refresh token"

**Причина:** Refresh token истек (30 дней) или был revoked при logout

**Решение:**
```javascript
// Требовать повторный логин
authService.logout();
showMessage('Your session has expired. Please log in again.');
redirectToLogin();
```

### Проблема: "CORS error"

**Причина:** Ваш домен не в whitelist AuthMax

**Решение:** Обратитесь к администратору AuthMax для добавления вашего домена

### Проблема: "Email not verified"

**Причина:** Email не верифицирован, а tenant требует верификацию

**Решение:**
```javascript
if (error.code === 'EMAIL_NOT_VERIFIED') {
  showMessage('Please verify your email. Check your inbox.');
  showButton('Resend verification email', async () => {
    await resendVerification(email);
  });
}
```

### Проблема: "Rate limit exceeded"

**Причина:** Превышен лимит попыток логина

**Решение:** Подождать `retryAfter` секунд или сбросить лимит через admin API

## Примеры интеграции

### React

```jsx
// AuthContext.js
import React, { createContext, useState, useContext, useEffect } from 'react';
import axios from 'axios';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [accessToken, setAccessToken] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    // Проверить наличие сессии при загрузке
    const hasSession = localStorage.getItem('hasSession');
    if (hasSession) {
      // Попробовать восстановить сессию через refresh token
      refreshSession();
    } else {
      setLoading(false);
    }
  }, []);

  const login = async (email, password) => {
    const response = await axios.post('https://authmax.example.com/api/v1/auth/login', {
      tenantKey: 'myapp-web',
      email,
      password
    });

    const { accessToken, refreshToken, user } = response.data.data;

    setAccessToken(accessToken);
    setUser(user);
    localStorage.setItem('hasSession', 'true');

    // Сохранить refresh token в httpOnly cookie через ваш backend
    await saveRefreshToken(refreshToken);
  };

  const logout = async () => {
    await axios.post('https://authmax.example.com/api/v1/auth/logout', {
      refreshToken: await getRefreshToken()
    }, {
      headers: { Authorization: `Bearer ${accessToken}` }
    });

    setAccessToken(null);
    setUser(null);
    localStorage.removeItem('hasSession');
  };

  const refreshSession = async () => {
    try {
      const refreshToken = await getRefreshToken();
      const response = await axios.post('https://authmax.example.com/api/v1/auth/refresh', {
        refreshToken
      });

      const { accessToken } = response.data.data;
      setAccessToken(accessToken);

      // Получить информацию о пользователе
      await fetchUserInfo(accessToken);
    } catch (error) {
      console.error('Failed to refresh session', error);
      localStorage.removeItem('hasSession');
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthContext.Provider value={{ user, accessToken, login, logout, loading }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
```

### Vue.js

```javascript
// authService.js
import axios from 'axios';

class AuthService {
  constructor() {
    this.accessToken = null;
    this.user = null;
  }

  async login(email, password) {
    const response = await axios.post('https://authmax.example.com/api/v1/auth/login', {
      tenantKey: 'myapp-web',
      email,
      password
    });

    this.accessToken = response.data.data.accessToken;
    this.user = response.data.data.user;

    localStorage.setItem('hasSession', 'true');

    return this.user;
  }

  async logout() {
    await axios.post('https://authmax.example.com/api/v1/auth/logout', {
      refreshToken: this.getRefreshToken()
    }, {
      headers: { Authorization: `Bearer ${this.accessToken}` }
    });

    this.accessToken = null;
    this.user = null;
    localStorage.removeItem('hasSession');
  }

  isAuthenticated() {
    return this.accessToken != null;
  }
}

export default new AuthService();
```

## Заключение

### Checklist интеграции

- [ ] Зарегистрирован tenant в AuthMax
- [ ] Получен API ключ
- [ ] API ключ сохранен в безопасном месте (environment variables)
- [ ] Реализована регистрация пользователей
- [ ] Реализован логин с обработкой 2FA
- [ ] Реализовано хранение токенов (безопасное!)
- [ ] Реализовано обновление access token через refresh token
- [ ] Реализован logout с revoke refresh token
- [ ] Backend валидирует токены через AuthMax API
- [ ] Реализована обработка всех типов ошибок
- [ ] Добавлено логирование и мониторинг
- [ ] Протестировано на production-like окружении

### Полезные ссылки

- **CLAUDE.md** - Общая документация проекта
- **TESTING.md** - Документация по тестированию
- **API Reference** - Детальное описание всех endpoints (будет добавлено)

### Поддержка

При возникновении проблем:
1. Проверьте логи вашего приложения
2. Проверьте логи AuthMax
3. Убедитесь, что API ключ валиден
4. Проверьте настройки tenant
5. Обратитесь к администратору AuthMax
