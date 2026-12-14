# Блок 16. Безопасность приложений и Spring Security

> **Цель блока:** понимать безопасность на уровне механизмов: как запрос проходит цепочку фильтров Spring Security, где живёт `SecurityContext`, как устроены и ломаются JWT, OAuth 2.0/OIDC, как защищать межсервисные вызовы, секреты, API (OWASP) и LLM-приложения.
>
> **Нужно для вакансий Novera:** все четыре; для AI-вакансий — плюс безопасность LLM (инъекции, утечки, права инструментов).
>
> **Время:** 90 минут.
>
> **Приоритет:** P1.
>
> **Слабое место:** «магия» Spring Security — тренируем объяснение, *какой фильтр и какой объект* отвечает за поведение. Связь с блоком 5: `@PreAuthorize` ломается от self-invocation точно так же, как `@Transactional`.
>
> **Привычка ответа:** что произойдёт → почему → варианты → компромиссы. В безопасности добавляйте: *какую угрозу закрывает мера и какую — нет*.

Обозначения: **[Открытый]**, **[Тест]**, **[Код]**, **[Баг]**, **[Дизайн]**, **[Дожим]**.

Версии: Spring Security 6.x/7.0 (в 7.0 Spring Authorization Server включён в состав Spring Security, появилась встроенная поддержка MFA, DSL — только лямбда-стиль), Spring Boot 3.x/4.x, OWASP Top 10:2025, OWASP API Security Top 10:2023.

## Теория коротко

Сначала прочитайте этот раздел, потом решайте задачи. Здесь собраны темы блока простыми словами.

### 1. Аутентификация, авторизация, учёт

- **Аутентификация** — кто вы (логин, токен).
- **Авторизация** — что вам можно (роли, права).
- **Учёт (accounting/audit)** — что вы сделали (журнал действий).

Ошибка аутентификации → 401. Аутентифицирован, но нет прав → 403.

### 2. Цепочка фильтров Spring Security

**Простыми словами.** Запрос проходит цепочку сервлет-фильтров (`SecurityFilterChain`) до контроллера. Каждый фильтр делает свою работу.

Упрощённый порядок:

1. Фильтры контекста безопасности (`SecurityContextHolderFilter`) — загружают `SecurityContext`.
2. Фильтры аутентификации: форма логина, Basic, `BearerTokenAuthenticationFilter` для JWT.
3. `ExceptionTranslationFilter` — превращает исключения безопасности в 401/403.
4. `AuthorizationFilter` — проверяет правила доступа (`authorizeHttpRequests`).

Правила проверяются **сверху вниз**, срабатывает первое подходящее. Поэтому `anyRequest()` должен быть последним, а конкретные пути — раньше общих.

```java
http.authorizeHttpRequests(a -> a
    .requestMatchers("/admin/**").hasRole("ADMIN")
    .requestMatchers("/public/**").permitAll()
    .anyRequest().authenticated());
```

**Типичная ошибка.** Поставить `anyRequest().permitAll()` или общее правило раньше конкретного — админка окажется открытой.

### 3. Аутентификация внутри Spring Security

- `AuthenticationManager` / `ProviderManager` — выбирает подходящий `AuthenticationProvider`.
- `DaoAuthenticationProvider` — загружает пользователя через `UserDetailsService` и проверяет пароль через `PasswordEncoder`.
- Успешная `Authentication` кладётся в `SecurityContext`.

### 4. SecurityContext и потоки

`SecurityContext` хранится в `SecurityContextHolder`, по умолчанию — в `ThreadLocal`. Поэтому в другом потоке (`CompletableFuture.supplyAsync`, `@Async`) контекст по умолчанию **не виден**.

Решения: передавать нужные данные явно, `DelegatingSecurityContextExecutor`, режим `MODE_INHERITABLETHREADLOCAL` (осторожно с пулами).

**Типичная ошибка.** Читать текущего пользователя в асинхронной задаче и получать null.

### 5. Хранение паролей

Пароли хранят как **медленный адаптивный хэш с солью**: bcrypt, Argon2, PBKDF2. Соль делает одинаковые пароли разными хэшами, медленность затрудняет перебор.

В Spring — `DelegatingPasswordEncoder`, по умолчанию bcrypt; в хэше есть префикс алгоритма `{bcrypt}`.

**Типичная ошибка.** Хранить пароли в открытом виде или использовать быстрые хэши (MD5, SHA-256) без соли.

### 6. Сессия или токен; CSRF и CORS

**Сессия:** сервер хранит состояние, клиент — cookie с id сессии. **Токен (JWT):** состояние в самом токене, сервер проверяет подпись.

**CSRF** — чужой сайт заставляет браузер пользователя отправить запрос с его cookie. Защита: CSRF-токен, `SameSite` cookie. Для API с токеном в заголовке `Authorization` CSRF обычно не актуален, потому что браузер не добавляет такой заголовок автоматически.

**CORS** — механизм браузера, разрешающий странице с одного origin обращаться к другому. Это **не** защита сервера от неавторизованных клиентов: запросы вне браузера CORS не ограничивает.

**Типичная ошибка.** Разрешать `Access-Control-Allow-Origin: *` вместе с credentials или считать CORS авторизацией.

### 7. JWT изнутри

JWT = `header.payload.signature` (Base64URL). Payload **не зашифрован** — его может прочитать любой. Подпись (HMAC или асимметричная) защищает от изменения.

Проверять нужно: подпись, алгоритм (не принимать `none`, не путать HS и RS), `exp`, `iss`, `aud`.

```java
@Bean
JwtDecoder decoder(@Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String uri) {
    return NimbusJwtDecoder.withJwkSetUri(uri).build();
}
```

**Типичная ошибка.** Декодировать payload без проверки подписи и доверять ролям из него. Класть секреты в payload.

### 8. Отзыв и ротация

JWT нельзя отозвать сам по себе до истечения срока. Подходы: короткий срок access token + refresh token; список отозванных (denylist) по `jti`; версия токена у пользователя. Refresh token ротируют при каждом использовании и обнаруживают повторное использование.

Ротация ключей подписи: публиковать несколько ключей (JWKS с `kid`), подписывать новым, старый держать до истечения выданных токенов.

### 9. OAuth 2.0 и OIDC

**OAuth 2.0** — делегирование **доступа** (авторизация). **OIDC** — надстройка для **аутентификации**, добавляет `id_token`.

Роли: resource owner (пользователь), client (приложение), authorization server, resource server.

Flows:

- **Authorization Code + PKCE** — для веб- и мобильных приложений, SPA;
- **Client Credentials** — сервис-сервис;
- Implicit и Password grant — устаревшие, не рекомендуются.

**Resource server в Spring Boot:** `spring-boot-starter-oauth2-resource-server`, проверка JWT.

### 10. Method security, BOLA, RBAC/ABAC

`@PreAuthorize("hasRole('ADMIN')")` работает через прокси, как `@Transactional`. **Self-invocation** обходит прокси — проверка не выполнится. Нужен `@EnableMethodSecurity`.

**BOLA/IDOR** — пользователь меняет id в запросе и получает чужой объект. Защита: проверять, что объект принадлежит текущему пользователю (или у него есть право), на сервере.

```java
Order o = repo.findByIdAndOwnerId(id, currentUser.id()).orElseThrow();
```

**RBAC** — права через роли. **ABAC** — по атрибутам (владелец, отдел, время). **ReBAC** — по отношениям (владелец документа, участник проекта).

### 11. Межсервисная аутентификация, секреты, лимиты, SSRF

- **Межсервисная:** client credentials, mTLS, подписанные внутренние токены.
- **Секреты:** не хранить в коде и репозитории; переменные окружения, Vault, менеджеры секретов; ротация.
- **Rate limiting и защита логина:** ограничение попыток, задержки, блокировки, MFA, одинаковые сообщения об ошибке (не раскрывать, существует ли логин).
- **SSRF** — сервер заставляют обратиться по адресу, который выбрал атакующий (например, URL вебхука или инструмент LLM). Защита: allowlist доменов, запрет внутренних адресов и metadata-сервисов, проверка после DNS-разрешения, ограничение редиректов.

### 12. OWASP и безопасность LLM

OWASP Top 10:2025 включает broken access control, security misconfiguration, supply chain failures, cryptographic failures, injection и др.

Безопасность LLM-приложений (OWASP Top 10 for LLM Applications): prompt injection, небезопасная обработка вывода, чрезмерные права агентов, утечка чувствительных данных, неограниченное потребление ресурсов.

Для SPA + микросервисов: Authorization Code + PKCE, токены в защищённом хранилище (часто BFF с httpOnly cookie), gateway проверяет токен, сервисы проверяют права.

### Шпаргалка

| Тема | Что помнить |
|---|---|
| 401 vs 403 | Не аутентифицирован / нет прав |
| Порядок правил | Первое совпадение; anyRequest — в конце |
| SecurityContext | ThreadLocal; не виден в другом потоке по умолчанию |
| Пароли | bcrypt/Argon2 с солью |
| CSRF | Опасен при cookie-аутентификации |
| CORS | Механизм браузера, не авторизация |
| JWT | Payload читаем; проверять подпись, alg, exp, iss, aud |
| OAuth vs OIDC | Доступ vs аутентификация |
| Flow | Authorization Code + PKCE; Client Credentials для сервисов |
| @PreAuthorize | Прокси; self-invocation ломает |
| BOLA | Проверять владельца объекта |
| SSRF | Allowlist, запрет внутренних адресов |

## Уровень 1 — база

### 1. [Открытый] Аутентификация, авторизация, учёт
Разведите понятия authentication, authorization, accounting/audit. Что из этого делает Spring Security, а что — ваш код? Почему 401 и 403 — разные ответы?

### 2. [Открытый] Как запрос попадает в Spring Security
Объясните цепочку: servlet-контейнер → `DelegatingFilterProxy` → `FilterChainProxy` → `SecurityFilterChain`. Зачем нужен `DelegatingFilterProxy`? Что если в приложении два бина `SecurityFilterChain`?

### 3. [Тест] Порядок фильтров
Расположите в порядке выполнения: `AuthorizationFilter`, `SecurityContextHolderFilter`, `BearerTokenAuthenticationFilter`, `ExceptionTranslationFilter`, `CsrfFilter`. Какой фильтр превращает `AccessDeniedException` в 403, а отсутствие аутентификации — в 401/редирект на логин?

### 4. [Открытый] Хранение паролей
Почему нельзя SHA-256 с солью? Что делают bcrypt/scrypt/Argon2/PBKDF2? Что такое `DelegatingPasswordEncoder` и префикс `{bcrypt}`? Как мигрировать базу со старыми хэшами без сброса паролей?

### 5. [Тест] Сессия или токен
Выберите верные утверждения:

- A) Stateless JWT нельзя отозвать мгновенно без дополнительного механизма.
- B) Сессионная cookie с `HttpOnly` защищает от CSRF.
- C) Для SPA + собственного бэкенда сессия в `HttpOnly; Secure; SameSite` cookie часто безопаснее, чем access token в `localStorage`.
- D) JWT зашифрован, поэтому в нём можно хранить персональные данные.
- E) Сессии плохо масштабируются, поэтому в микросервисах их не используют никогда.

### 6. [Открытый] CSRF и CORS
Что такое CSRF и почему он возможен только при «автоматических» учётных данных (cookie, basic auth)? Как работает защита Spring (synchronizer token, `CookieCsrfTokenRepository`)? Что такое CORS, кого он защищает и почему CORS — **не** защита сервера?

## Уровень 2 — middle

### 7. [Баг] Конфигурация, которая пускает всех в админку
```java
@Bean
SecurityFilterChain api(HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/**").authenticated()
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .requestMatchers("/actuator/**").permitAll()
            .anyRequest().denyAll())
        .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
        .csrf(csrf -> csrf.disable());
    return http.build();
}
```
Найдите три проблемы. Бонус: почему даже после исправления порядка `hasRole("ADMIN")` для токена Keycloak может всегда отвечать 403?

### 8. [Код] Где живёт SecurityContext
```java
@GetMapping("/report")
CompletableFuture<String> report() {
    return CompletableFuture.supplyAsync(() -> {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return reportService.build(a.getName());
    });
}
```
Что произойдёт и почему? Какие есть способы передать контекст (3+)? Почему `MODE_INHERITABLETHREADLOCAL` — плохая идея с пулами потоков?

### 9. [Тест] Аутентификация внутри Spring Security
Что верно?

- A) `AuthenticationManager` обычно реализован `ProviderManager`, который перебирает `AuthenticationProvider` и выбирает подходящие через `supports(...)`.
- B) `DaoAuthenticationProvider` использует `UserDetailsService` и `PasswordEncoder`.
- C) Если ни один провайдер не поддерживает тип `Authentication`, запрос пропускается как анонимный без ошибки.
- D) После успешной аутентификации `Authentication` кладётся в `SecurityContext`; в Spring Security 6+ для сохранения между запросами при ручной аутентификации нужно явно вызвать `SecurityContextRepository.saveContext(...)`.

### 10. [Открытый] JWT изнутри
Из чего состоит JWS-токен? Что именно должен проверить resource server (минимум 6 пунктов)? Чем HS256 отличается от RS256/ES256 и почему для микросервисов обычно выбирают асимметричную подпись? Что такое JWKS и `kid`?

### 11. [Баг] Самописная проверка JWT
```java
String token = header.substring(7);
String[] parts = token.split("\\.");
String payload = new String(Base64.getUrlDecoder().decode(parts[1]), UTF_8);
Map<String, Object> claims = objectMapper.readValue(payload, Map.class);
if (((Number) claims.get("exp")).longValue() * 1000 > System.currentTimeMillis()) {
    authenticate((String) claims.get("sub"), (List<String>) claims.get("roles"));
}
```
Назовите все проблемы. Какие классические атаки на JWT-библиотеки вы знаете (`alg: none`, algorithm confusion)?

### 12. [Открытый] Отзыв и ротация
Как «разлогинить» пользователя или заблокировать украденный токен в stateless-системе? Как ротировать ключи подписи без простоя? Как работает ротация refresh-токенов с обнаружением повторного использования?

### 13. [Открытый] OAuth 2.0 и OIDC
Чем OAuth 2.0 (делегированная авторизация) отличается от OpenID Connect (аутентификация)? Чем ID token отличается от access token и почему ID token нельзя слать в API? Нарисуйте Authorization Code + PKCE по шагам: зачем `state`, `nonce`, `code_verifier`/`code_challenge`? Почему implicit flow и password grant больше не рекомендуются?

### 14. [Тест] Какой flow выбрать
Сопоставьте сценарий и flow: (1) SPA на React + ваш бэкенд; (2) мобильное приложение; (3) ночной batch-сервис вызывает API другого сервиса; (4) смарт-ТВ без клавиатуры; (5) сервис A вызывает сервис B от имени пользователя с сужением прав.
Варианты: client credentials; authorization code + PKCE; authorization code + PKCE через BFF; device authorization grant; token exchange (RFC 8693).

### 15. [Код] Resource server в Spring Boot
Что даёт эта конфигурация, что проверяется автоматически и чего не хватает?
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://auth.example.com/realms/novera
```

### 16. [Баг] Method security и self-invocation
```java
@Service
class DocumentService {
    public Document getForUser(long id) {
        return load(id);                     // вызов изнутри класса
    }

    @PreAuthorize("hasRole('ADMIN') or @acl.canRead(#id, authentication)")
    public Document load(long id) { return repo.findById(id).orElseThrow(); }
}
```
Сработает ли проверка при вызове `getForUser`? Почему? Как исправить? Чем `@PreAuthorize` отличается от `@PostAuthorize` и `@PostFilter`, и почему `@PostFilter` на списке из 100 000 записей — плохая идея?

### 17. [Баг] BOLA / IDOR
```java
@GetMapping("/api/invoices/{id}")
InvoiceDto get(@PathVariable long id) {
    return mapper.toDto(invoiceRepo.findById(id).orElseThrow());
}

@PatchMapping("/api/users/me")
UserDto update(@RequestBody User patch, @AuthenticationPrincipal Jwt jwt) {
    User u = userRepo.findBySubject(jwt.getSubject());
    BeanUtils.copyProperties(patch, u, "id");
    return mapper.toDto(userRepo.save(u));
}
```
Какие пункты OWASP API Top 10 здесь нарушены? Как исправить системно, а не точечно?

### 18. [Открытый] RBAC vs ABAC (и ReBAC)
Объясните модели и приведите пример правила, которое плохо выражается ролями. Где хранить правила и как их тестировать? Что такое ReBAC (Zanzibar-подобные системы: OpenFGA, SpiceDB)?

### 19. [Баг] CORS
```java
@Bean
CorsConfigurationSource cors() {
    var c = new CorsConfiguration();
    c.addAllowedOriginPattern("*");
    c.setAllowCredentials(true);
    c.addAllowedMethod("*");
    c.addAllowedHeader("*");
    var src = new UrlBasedCorsConfigurationSource();
    src.registerCorsConfiguration("/**", c);
    return src;
}
```
Почему это опасно, хотя `allowedOrigins("*")` с credentials Spring запрещает? Как правильно?

### 20. [Открытый] Межсервисная аутентификация
Сравните: общий API-ключ, mTLS, client credentials JWT, token exchange, service mesh (SPIFFE/SPIRE, Istio). Что значит «zero trust» внутри кластера? Как передать идентичность пользователя вглубь цепочки сервисов и не дать сервису B злоупотребить токеном?

### 21. [Открытый] Секреты
Где хранить пароль к БД и ключ API LLM-провайдера? Почему Kubernetes Secret ≠ шифрование? Vault (динамические секреты), External Secrets Operator, облачные KMS/Secret Manager. Что делать, если секрет попал в git?

### 22. [Открытый] Rate limiting и защита логина
Как защитить `/login` и дорогие эндпоинты (LLM, отчёты)? Per-IP vs per-user vs per-tenant лимиты, Bucket4j/Redis, шлюз. Что такое credential stuffing и почему одного rate limit мало? Как не превратить блокировку аккаунта в DoS для пользователя?

### 23. [Баг] SSRF через вебхуки и LLM-инструмент
Пользователь задаёт URL вебхука, а AI-агент имеет инструмент `fetchUrl(url)`. Что может пойти не так (подсказка: `http://169.254.169.254/`, `http://localhost:8080/actuator`, DNS rebinding, редиректы)? Как защищаться?

## Уровень 3 — глубина

### 24. [Открытый] OWASP Top 10:2025
Назовите категории и для каждой приведите пример из Spring/Java-бэкенда и меру. Что изменилось относительно 2021?

### 25. [Открытый] Безопасность LLM-приложений
Prompt injection (прямая и непрямая), утечка системного промпта и данных, эксфильтрация, excessive agency, небезопасная обработка вывода модели (XSS, SQL из ответа модели), отравление RAG-базы, unbounded consumption. Сопоставьте с OWASP Top 10 for LLM Applications и предложите архитектурные меры для ассистента, который читает почту пользователя и умеет отправлять письма.

### 26. [Дизайн] Аутентификация для SPA + микросервисов
React SPA, шлюз, 6 сервисов на Spring Boot, Keycloak, Kafka между сервисами. Спроектируйте: где хранятся токены браузера, какой flow, как токен проверяют сервисы, как передаётся идентичность через Kafka, как работает logout, как реализовать «админ видит только своего тенанта».

### 27. [Дожим] «JWT — это безопасно?»
«Почему JWT, а не сессии?» → «Как отозвать?» → «Где хранить в браузере?» → «А если XSS?» → «Тогда зачем вообще JWT для браузера?»

### 28. [Дожим] Утечка ключа подписи
«Приватный ключ, которым ваш auth-сервер подписывает токены, оказался в публичном репозитории. Ваши действия по минутам.»

---

## Ответы и разбор {: .answers}

### 1. Аутентификация, авторизация, учёт

**Коротко**

Аутентификация — «кто вы?». Авторизация — «что вам можно?». Учёт (аудит) — «кто что сделал?». Предметную авторизацию всегда пишет ваш код.

**На пальцах**

На проходной проверяют пропуск (аутентификация). Потом смотрят, в какие кабинеты вам можно (авторизация). И записывают в журнал, кто куда заходил (аудит).

**Как это работает**

- **Аутентификация** — установить, кто вы: пароль, токен, сертификат, MFA.
- **Авторизация** — решить, что вам можно: роли, атрибуты, владение ресурсом.
- **Учёт/аудит** — записать, кто что сделал, для расследований и соответствия требованиям.
- Spring Security делает:
    - аутентификацию (фильтры, провайдеры);
    - грубую авторизацию (URL-правила, method security);
    - инфраструктуру событий.
- **Ваш код** отвечает за предметную авторизацию («этот счёт принадлежит этому клиенту») и бизнес-аудит.

**Что сказать на собесе / глубже**

- **401 Unauthorized** (исторически неудачное имя) — «не аутентифицирован, представьтесь», с `WWW-Authenticate`.
- **403 Forbidden** — «вы известны, но нельзя».
- Иногда на чужой ресурс отвечают **404**, чтобы не раскрывать факт его существования.

### 2. Цепочка фильтров

**Коротко**

Servlet-контейнер не знает о бинах Spring. `DelegatingFilterProxy` — мост между ними. `FilterChainProxy` хранит цепочки security-фильтров и выбирает подходящую для запроса.

**На пальцах**

Контейнер видит только свою «дверь». За дверью стоит посредник, который передаёт запрос в систему охраны Spring.

**Как это работает**

1. Servlet-контейнер знает только свои `Filter`, зарегистрированные при старте, и ничего не знает о бинах Spring.
2. **`DelegatingFilterProxy`** — обычный servlet-фильтр, который лениво находит бин (`springSecurityFilterChain`) в контексте и делегирует ему. Мост между контейнером и Spring.
3. Этот бин — **`FilterChainProxy`**:
    - держит список `SecurityFilterChain`;
    - для запроса выбирает **первую** цепочку, чей `securityMatcher` подошёл;
    - внутри цепочки — упорядоченный список security-фильтров.

Плюсы `FilterChainProxy`:

- единая точка: очистка `SecurityContext` после запроса, `HttpFirewall` против подозрительных URL;
- гибкий выбор цепочки не только по URL.

**Что сказать на собесе / глубже**

Два `SecurityFilterChain` — обычный случай: например, `/api/**` — stateless JWT, остальное — form login с сессией.

- Порядок задают `@Order`.
- У более специфичной цепочки должен быть `securityMatcher` и меньший order.
- Ошибка: цепочка без `securityMatcher` (матчит всё) стоит первой — вторая никогда не применится.

### 3. Порядок фильтров

**Коротко**

Порядок: `SecurityContextHolderFilter` → `CsrfFilter` → `BearerTokenAuthenticationFilter` → `ExceptionTranslationFilter` → `AuthorizationFilter`.

**На пальцах**

Сначала загружают контекст, потом проверяют CSRF и токен, а обработчик ошибок стоит перед проверкой прав, чтобы поймать отказ и превратить его в 401 или 403.

**Как это работает**

1. `SecurityContextHolderFilter`
2. `CsrfFilter`
3. `BearerTokenAuthenticationFilter`
4. `ExceptionTranslationFilter`
5. `AuthorizationFilter`

`ExceptionTranslationFilter` стоит **перед** `AuthorizationFilter` и ловит исключения, выброшенные дальше по цепочке:

- `AccessDeniedException` от анонима или отсутствие аутентификации → `AuthenticationEntryPoint`: 401 с `WWW-Authenticate: Bearer` или редирект на логин, предварительно сохранив запрос;
- `AccessDeniedException` от аутентифицированного → `AccessDeniedHandler`: 403.

**Что сказать на собесе / глубже**

- Ошибки *аутентификации* bearer-токена (невалидная подпись, просрочен) обрабатывает сам `BearerTokenAuthenticationFilter` через entry point → 401.
- Отладка: `logging.level.org.springframework.security=TRACE` печатает фильтры и решения.

### 4. Пароли

**Коротко**

Пароли нельзя хранить быстрыми хэшами вроде SHA-256: их легко перебирать. Нужны медленные функции: Argon2id, scrypt, bcrypt.

**На пальцах**

Если проверка пароля занимает микросекунду, злоумышленник проверит миллиарды вариантов. Если она занимает доли секунды, перебор становится очень дорогим, а для пользователя разница незаметна.

**Как это работает**

- SHA-256 спроектирован быть **быстрым**: GPU перебирает миллиарды хэшей в секунду.
- Соль лишь мешает радужным таблицам, но не перебору словаря.
- Нужны **медленные** адаптивные функции с настраиваемой стоимостью:
    - bcrypt (cost factor);
    - PBKDF2 (итерации);
    - scrypt и Argon2id (ещё и память — дорого для GPU/ASIC).
- Рекомендация OWASP: Argon2id, затем scrypt, bcrypt; PBKDF2 — когда нужна FIPS-совместимость.

`DelegatingPasswordEncoder` (`PasswordEncoderFactories.createDelegatingPasswordEncoder()`):

- хранит хэш с префиксом алгоритма: `{bcrypt}$2a$10$...`, `{argon2}...`;
- проверка выбирает алгоритм по префиксу.

**Что сказать на собесе / глубже**

Миграция алгоритма:

- старые хэши (`{sha256}`/`{noop}`) продолжают проверяться;
- при успешном входе пароль перехэшируется новым алгоритмом (`UserDetailsPasswordService` — Spring делает это автоматически при `upgradeEncoding`);
- для пользователей, которые не заходят, — обёртка: `bcrypt(старый_sha256)` и соответствующая проверка.

Ограничение bcrypt — значимы первые 72 байта пароля.

### 5. Сессия или токен — верно A, C

**Коротко**

Верно: **A, C**.

- **A** — верно: JWT валиден до `exp`; для отзыва нужен denylist/интроспекция/короткий TTL.
- **B — неверно:** `HttpOnly` защищает от *чтения cookie скриптом* (XSS-кражи), а CSRF использует автоматическую отправку cookie браузером.
- **C** — верно: токен в `localStorage` читается любым скриптом при XSS; `HttpOnly`-cookie нельзя украсть скриптом.
- **D — неверно:** JWS **подписан**, а не зашифрован — payload читается base64-декодированием.
- **E — неверно:** сессии в Redis (Spring Session) масштабируются.

**На пальцах**

`HttpOnly` — как запрет трогать ключ руками. Но если дверь открывается сама, когда вы подходите, злоумышленник может заставить вас «подойти» — это CSRF.

**Как это работает**

- B: от CSRF — `SameSite=Lax/Strict` (частично) и CSRF-токен.
- C: XSS всё ещё может делать запросы от имени пользователя, но не унести токен. Хранение токена на сервере — паттерн BFF.
- D: шифрование — JWE.
- E: на краю (шлюз/BFF) сессия, внутри — токены — популярная схема.

**Что сказать на собесе / глубже**

Разница между «украсть токен» и «использовать сессию пользователя» важна при разговоре о XSS.

### 6. CSRF и CORS

**Коротко**

CSRF — чужой сайт заставляет браузер жертвы отправить запрос с её cookie. CORS — правило браузера, которое разрешает или запрещает чужому сайту *читать* ответы. CORS не защищает сервер.

**На пальцах**

CSRF: злоумышленник подсовывает вам форму, и ваш браузер сам отправляет её на ваш банк с вашими cookie. CORS: браузер решает, может ли скрипт с чужого сайта прочитать ответ вашего банка.

**Как это работает**

**CSRF:**

1. Злой сайт заставляет браузер жертвы отправить запрос на ваш сайт: форма с автосабмитом, `<img src>`.
2. Браузер сам приложит cookie сессии → действие от имени жертвы.
3. Работает только когда учётные данные прикладываются автоматически. При `Authorization: Bearer` из JS — нет: злой сайт не знает токена.

**Защита Spring:**

- синхронизирующий токен: сервер выдаёт случайный токен, клиент обязан прислать его в заголовке/поле формы;
- злой сайт его не знает: Same-Origin Policy не даёт прочитать;
- для SPA — `CookieCsrfTokenRepository.withHttpOnlyFalse()`: токен в cookie `XSRF-TOKEN`, JS читает и шлёт в `X-XSRF-TOKEN`;
- в Spring Security 6 токены по умолчанию маскируются от BREACH — для SPA нужен соответствующий `CsrfTokenRequestHandler`;
- плюс `SameSite` cookie;
- отключать CSRF можно, когда аутентификация **только** через заголовок с токеном.

**CORS:**

- механизм, которым *браузер* ослабляет Same-Origin Policy;
- сервер заголовками (`Access-Control-Allow-Origin` и др.) разрешает JS с другого origin **читать** ответы;
- для «непростых» запросов — preflight `OPTIONS`;
- защищает пользователя браузера от чтения его данных чужими сайтами.

**Что сказать на собесе / глубже**

CORS не защищает сервер:

- curl, Postman, другой сервер CORS игнорируют;
- «простые» запросы (form POST) уходят и выполняются даже без разрешения CORS — JS просто не прочитает ответ.

Поэтому CORS не заменяет аутентификацию и CSRF-защиту.

### 7. Конфигурация с дырой

**Коротко**

Три проблемы: общее правило стоит выше специфичного, actuator открыт всем, CSRF отключён без проверки, что аутентификация только по токену. Плюс роли из Keycloak нужно маппить вручную.

**На пальцах**

Если правило «всем сотрудникам можно» стоит раньше правила «в серверную только админам», в серверную попадут все.

**Как это работает**

1. **Порядок правил:**
    - правила проверяются сверху вниз, побеждает первое совпадение;
    - `/api/**` `authenticated()` перекрывает `/api/admin/**` → любой аутентифицированный попадает в админку;
    - специфичные правила — выше общих.
2. **`/actuator/**` `permitAll()`:**
    - открывает `env`, `heapdump`, `loggers` (если exposed);
    - heapdump содержит секреты и токены из памяти;
    - открыть можно только `health` (и `info`), остальное — отдельный порт/сеть и роль.
3. **CSRF отключён:**
    - нормально только если **нет** cookie-аутентификации;
    - если в приложении есть ещё и form login/сессии — уязвимость;
    - плюс не указан `SessionCreationPolicy.STATELESS` (для чисто токенного API — чтобы не создавались сессии).

**Что сказать на собесе / глубже**

**Бонус:**

- `JwtAuthenticationConverter` по умолчанию превращает claim `scope`/`scp` в authorities `SCOPE_xxx`;
- `hasRole("ADMIN")` ищет `ROLE_ADMIN`;
- Keycloak кладёт роли в `realm_access.roles` / `resource_access.<client>.roles` — их нужно смаппить собственным конвертером:
```java
@Bean
JwtAuthenticationConverter jwtAuthConverter() {
    var conv = new JwtAuthenticationConverter();
    conv.setJwtGrantedAuthoritiesConverter(jwt -> {
        Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        @SuppressWarnings("unchecked")
        List<String> roles = realm == null ? List.of() : (List<String>) realm.getOrDefault("roles", List.of());
        return roles.stream()
                .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r.toUpperCase()))
                .toList();
    });
    return conv;
}
```

### 8. SecurityContext и потоки

**Коротко**

SecurityContext хранится в потоке запроса. Асинхронная задача в другом потоке его не видит, поэтому `getAuthentication()` вернёт `null`. Контекст нужно передавать явно или через обёртки executor'а.

**На пальцах**

Пропуск лежит у сотрудника на столе. Если работу отдали в другой отдел, пропуск нужно передать вместе с ней.

**Как это работает**

1. По умолчанию `SecurityContextHolder` использует `MODE_THREADLOCAL`.
2. `supplyAsync` без executor выполняется в `ForkJoinPool.commonPool()`.
3. Там контекст пустой → `getAuthentication()` вернёт `null` → **NPE** (или, при неаккуратном коде, данные «никого»).
4. Хуже вариант: чужой контекст, если кто-то положил его в поток пула и не очистил.

Способы:

1. Захватить значение в потоке запроса и передать параметром: `String user = auth.getName(); supplyAsync(() -> reportService.build(user), executor)` — самый явный.
2. `DelegatingSecurityContextExecutor` / `DelegatingSecurityContextExecutorService` / `DelegatingSecurityContextAsyncTaskExecutor` — оборачивают задачи, перенося и очищая контекст.
3. Для `@Async` — executor-бин, обёрнутый так же, или `TaskDecorator` (context-propagation + `ContextPropagatingTaskDecorator`).
4. Reactive — `ReactiveSecurityContextHolder`: контекст в Reactor Context, не в ThreadLocal.

**Что сказать на собесе / глубже**

- `MODE_INHERITABLETHREADLOCAL` копирует контекст только при **создании** потока.
- Потоки пула создаются один раз → задачи получат контекст того, кто случайно создал поток. Это утечка идентичности между пользователями.
- Spring MVC асинхронные ответы (`Callable`, `CompletableFuture` из контроллера): Spring Security интегрирован через `WebAsyncManager` для `Callable`, но не для вашего собственного `supplyAsync`.

### 9. Аутентификация — верно A, B, D

**Коротко**

Верно: **A, B, D**.

- **C — неверно:** `ProviderManager` бросит `ProviderNotFoundException` (подкласс `AuthenticationException`).

**На пальцах**

Если никто не может проверить пропуск, это ошибка, а не «гость без пропуска».

**Как это работает**

- C: анонимность обеспечивает `AnonymousAuthenticationFilter`, когда аутентификацию вообще никто не пытался выполнить.
- D — верно: в Spring Security 5 `SecurityContextPersistenceFilter` сохранял контекст автоматически.
    - В 6 его заменил `SecurityContextHolderFilter`, который только загружает.
    - При ручном логине (свой эндпоинт) нужно `securityContextRepository.saveContext(context, request, response)`, иначе следующий запрос будет анонимным.
    - Типичный «баг миграции на Boot 3».

**Что сказать на собесе / глубже**

Если после логина через свой эндпоинт пользователь «разлогинивается», проверьте сохранение контекста.

### 10. JWT изнутри

**Коротко**

JWT (точнее JWS) состоит из заголовка, payload и подписи. Resource server проверяет подпись, алгоритм, издателя, аудиторию и сроки. Асимметричная подпись безопаснее симметричной для нескольких сервисов.

**На пальцах**

Как документ с печатью: содержимое видно всем, но подделать печать нельзя. Важно проверить, что печать настоящая и документ выдан именно вам.

**Как это работает**

- JWS = `base64url(header).base64url(payload).base64url(signature)`.
- header — `alg`, `kid`, `typ`.
- payload — claims: `iss`, `sub`, `aud`, `exp`, `nbf`, `iat`, `jti`, `scope`, кастомные.
- Подпись вычисляется над первыми двумя частями.

**Resource server проверяет:**

1. Подпись ключом доверенного издателя.
2. `alg` из **разрешённого списка** (не доверять заголовку).
3. `iss` — ожидаемый издатель.
4. `aud` — токен выпущен для *этого* API.
5. `exp`/`nbf` с небольшим допуском рассинхрона часов.
6. Тип токена (`typ: at+jwt` по RFC 9068) — чтобы ID token или токен другого назначения не приняли как access token.
7. Scope/роли для операции.
8. При необходимости — отзыв (`jti` в denylist).

**Что сказать на собесе / глубже**

- **HS256** — симметричный HMAC: один секрет и подписывает, и проверяет.
    - Каждый сервис-проверяющий может *выпускать* токены.
    - Утечка из любого сервиса компрометирует всех.
- **RS256/ES256/EdDSA** — подпись приватным ключом только на auth-сервере, проверка публичным. Ключ можно раздавать открыто. ES256/EdDSA — короче подписи и быстрее, чем RSA.
- **JWKS** — JSON-набор публичных ключей по URL (`jwks_uri` из OIDC discovery).
- **`kid`** в заголовке токена указывает, каким ключом проверять → можно держать несколько ключей одновременно (основа ротации).
- Библиотеки (Nimbus в Spring) кэшируют JWKS и перечитывают при незнакомом `kid` (с ограничением частоты).

### 11. Самописная проверка JWT

**Коротко**

Главная дыра: подпись вообще не проверяется, поэтому любой может подделать токен с ролью ADMIN. Ещё нет проверок claims, обработки ошибок. Своё писать не нужно — используйте готовую проверку.

**На пальцах**

Как читать документ и верить ему, даже не взглянув на печать.

**Как это работает**

1. **Подпись не проверяется вообще** — любой может сгенерировать payload `{"sub":"admin","roles":["ADMIN"],"exp":9999999999}`. Критическая уязвимость.
2. Нет проверки `iss`, `aud`, `nbf`, типа токена, алгоритма.
3. Нет обработки ошибок:
    - `substring(7)` без проверки префикса `Bearer `;
    - `parts[1]` при неверном формате → исключения (и, возможно, 500 со стектрейсом — A10:2025);
    - `exp == null` → NPE;
    - при «падении» проверка может fail-open, если исключение где-то проглатывается.
4. Роли берутся из токена без маппинга/валидации — ок только если токен проверен и издатель доверенный.
5. Нет допуска рассинхрона часов (мелочь).

**Решение:** не писать своё — `oauth2ResourceServer().jwt()` / `NimbusJwtDecoder` с валидаторами `iss`/`aud`/timestamps.

**Что сказать на собесе / глубже**

Классические атаки:

- `alg: none` — токен без подписи, старые библиотеки принимали;
- **algorithm confusion** — сервер ожидает RS256, атакующий шлёт HS256, а библиотека использует публичный RSA-ключ (известный всем) как HMAC-секрет → валидная подпись.
    - Лечится фиксированным списком алгоритмов на стороне проверяющего и привязкой ключа к алгоритму.
- подстановка `jku`/`x5u`/`kid` в заголовке, указывающих на ключ атакующего: никогда не загружать ключи по URL из токена;
- SQL/path-инъекции через `kid`;
- слабые HMAC-секреты, перебираемые офлайн: секрет ≥ 256 бит случайных.

Всё это — в RFC 8725 (JWT BCP).

### 12. Отзыв и ротация

**Коротко**

JWT нельзя отозвать мгновенно без дополнительных мер. Обычно делают короткий срок жизни access token и отзываемый refresh token. Ключи подписи меняют плавно через JWKS.

**На пальцах**

Билет действует до конца дня. Если его украли, можно сразу аннулировать абонемент (refresh), а сам билет перестанет действовать через короткое время.

**Как это работает**

**Отзыв:**

- (а) короткий TTL access token (5–15 мин) + refresh token, который хранится на сервере и отзывается мгновенно. Компромисс: отзыв с задержкой до TTL.
- (б) denylist по `jti` (или `sub` + «токены, выпущенные до T, недействительны») в Redis с TTL до `exp`. Проверка на каждый запрос — частичный возврат к состоянию.
- (в) интроспекция opaque-токенов (RFC 7662): мгновенный отзыв, но сетевой вызов (кэшировать на секунды).
- (г) события logout через шину для сервисов, кэширующих сессию.

**Ротация ключей:**

1. Публикуем в JWKS новый ключ заранее (сервисы закэшируют).
2. Начинаем подписывать новым (`kid` новый).
3. Старый держим в JWKS не меньше максимального TTL токенов.
4. Удаляем.

При компрометации — экстренно удалить старый ключ. Все токены станут невалидны — массовый relogin.

**Что сказать на собесе / глубже**

**Refresh token rotation:**

- при каждом обмене refresh → новая пара, старый refresh помечается использованным;
- если кто-то предъявляет **уже использованный** refresh — значит, он украден (или гонка) → отзываем всё семейство токенов этой сессии;
- это рекомендация OAuth 2.0 Security BCP (RFC 9700) для публичных клиентов;
- альтернатива — sender-constrained токены (DPoP, RFC 9449; mTLS-bound, RFC 8705);
- нюанс: параллельные запросы SPA могут дважды обменять один refresh → нужен короткий grace period или сериализация обновления на клиенте.

### 13. OAuth 2.0 и OIDC

**Коротко**

OAuth 2.0 — про доступ к API (access token). OIDC — про вход пользователя (ID token). Рекомендуемый поток — Authorization Code + PKCE.

**На пальцах**

OAuth — доверенность: «это приложение может забирать мои фото». OIDC — паспорт: «этот человек — Иванов».

**Как это работает**

- **OAuth 2.0** — делегирование доступа: приложение получает access token для вызова API от имени пользователя (или от своего имени), не зная пароля. Токен адресован ресурсному серверу.
- **OIDC** — слой поверх:
    - добавляет **ID token** (JWT о факте аутентификации: `sub`, `iss`, `aud` = client_id, `nonce`, `auth_time`), userinfo-эндпоинт, discovery;
    - ID token адресован **клиенту** (`aud` = client_id);
    - API его принимать не должен: иначе любой клиент того же IdP, получивший ID token, сможет использовать его против вашего API.

**Authorization Code + PKCE:**

1. Клиент генерирует `code_verifier` (случайная строка), `code_challenge = BASE64URL(SHA256(verifier))`, `state`, `nonce`.
2. Редирект браузера на `/authorize?response_type=code&client_id&redirect_uri&scope=openid ...&state&nonce&code_challenge&code_challenge_method=S256`.
3. Пользователь логинится у IdP (MFA и т. п.), IdP редиректит на `redirect_uri?code=...&state=...`.
4. Клиент проверяет `state` (защита от CSRF на callback и подмены сессии), отправляет **back-channel** `POST /token` с `code` + `code_verifier` (+ client secret для конфиденциальных клиентов).
5. IdP проверяет `SHA256(verifier) == challenge` → выдаёт access/refresh/ID token.
6. Клиент проверяет ID token и `nonce` (защита от replay).

**Что сказать на собесе / глубже**

- PKCE защищает от перехвата кода: вредоносное приложение с тем же custom scheme, логи, утечка через Referer. Без `code_verifier` код бесполезен.
- Обязателен для публичных клиентов, рекомендован для всех (OAuth 2.1, RFC 9700).
- **Implicit** — токен прямо в URL-фрагменте: утечки через историю/Referer, нет refresh, нет sender-binding.
- **Password grant** — клиент видит пароль пользователя, невозможны MFA и SSO, приучает к фишингу.
- В OAuth 2.1 оба исключены.

### 14. Выбор flow

**Коротко**

(1) SPA + свой бэкенд — code + PKCE через BFF. (2) Мобильное — code + PKCE. (3) Batch — client credentials. (4) Смарт-ТВ — device authorization grant. (5) Сервис от имени пользователя — token exchange.

**На пальцах**

Для каждого типа клиента свой способ получить доступ: у браузера — через свой сервер, у телевизора — через телефон, у фонового сервиса — от своего имени.

**Как это работает**

1. **SPA + свой бэкенд** → **authorization code + PKCE через BFF**.
    - Бэкенд — конфиденциальный клиент, токены не попадают в браузер.
    - Браузер держит `HttpOnly`-cookie сессии.
    - Без бэкенда — code + PKCE прямо в SPA, токены в памяти, короткий TTL, refresh rotation.
2. **Мобильное** → **code + PKCE** через системный браузер (не WebView), redirect через claimed https-ссылки (App Links / Universal Links).
3. **Batch-сервис** → **client credentials**, лучше с `private_key_jwt` или mTLS вместо shared secret.
4. **Смарт-ТВ** → **device authorization grant** (RFC 8628): ТВ показывает код/QR, пользователь подтверждает на телефоне.
5. **Сервис A → B от имени пользователя** → **token exchange** (RFC 8693): A обменивает пользовательский токен на новый с `aud = B`, суженным scope и (опционально) `act`-claim «действует A от имени пользователя».

**Что сказать на собесе / глубже**

Обосновывайте выбор тем, может ли клиент хранить секрет и где окажутся токены.

### 15. Resource server по `issuer-uri`

**Коротко**

Одной настройки `issuer-uri` мало. Главное, чего не хватает, — проверки audience: иначе сервис примет токен, выпущенный для другого API.

**На пальцах**

Пропуск настоящий, но выдан для другого здания. Если не смотреть, для какого здания он, пустят кого угодно с пропуском той же организации.

**Как это работает**

1. Spring Boot создаёт декодер лениво (`SupplierJwtDecoder`).
2. При первом запросе читает `https://auth.example.com/realms/novera/.well-known/openid-configuration`, берёт `jwks_uri`.
3. Создаёт `JwtDecoder` (Nimbus), который проверяет:
    - подпись ключами JWKS (кэш + перечитывание по `kid`);
    - разрешённые алгоритмы из метаданных/ключей;
    - `iss` == issuer-uri;
    - `exp`/`nbf` (с допуском 60 с).
4. Создаётся `SecurityFilterChain` с `BearerTokenAuthenticationFilter`, если своей нет.

**Что сказать на собесе / глубже**

**Не хватает:**

- проверки **audience**: без неё токен, выпущенный тем же Keycloak для *другого* клиента/API, будет принят (`spring.security.oauth2.resourceserver.jwt.audiences` или свой `OAuth2TokenValidator`);
- маппинга ролей (задача 7);
- проверки типа токена;
- правил авторизации (`authorizeHttpRequests`);
- `STATELESS`;
- ограничения доступа к actuator.

Ещё: зависимость от доступности IdP при старте и обновлении ключей — кэш JWKS и таймауты.

### 16. Method security и self-invocation

**Коротко**

`@PreAuthorize` не сработает при вызове через `this`: проверка идёт через прокси, а внутренний вызов прокси не проходит. Та же механика, что у `@Transactional`.

**На пальцах**

Охранник стоит у входа в здание. Если вы уже внутри и переходите из комнаты в комнату, мимо него вы не проходите.

**Как это работает**

1. **Не сработает.** `@PreAuthorize` реализован через AOP-прокси (`AuthorizationManagerBeforeMethodInterceptor`).
2. Проверка выполняется, только когда вызов проходит через прокси.
3. `getForUser` вызывает `this.load(...)` — прямой вызов на целевом объекте, минуя прокси.
4. Ровно та же механика, что у `@Transactional` (блок 5), и та же ловушка с `private`/`final` методами.

Исправление:

- повесить аннотацию на публичный метод-точку входа (`getForUser`);
- вынести `load` в другой бин;
- или проверять явно (`authorizationManager`/`acl.canRead` в коде).

Не забыть `@EnableMethodSecurity`: в 6+ заменил `@EnableGlobalMethodSecurity`; `prePostEnabled` по умолчанию true.

**Что сказать на собесе / глубже**

- **`@PreAuthorize`** — до вызова, по аргументам.
- **`@PostAuthorize`** — после, по `returnObject` (`returnObject.ownerId == authentication.name`). Метод уже выполнился (побочные эффекты!), подходит для чтения.
- **`@PostFilter`** — фильтрует возвращённую коллекцию в памяти.
    - Загрузили 100 000 строк, чтобы отдать 20 — дорого.
    - Ломает пагинацию (на странице 3 записи вместо 20) и счётчики.
- Фильтрацию по правам делайте в запросе: `WHERE tenant_id = :tenant AND ...`, Spring Data с `?#{principal...}` в SpEL, RLS.

### 17. BOLA и mass assignment

**Коротко**

Первый эндпоинт отдаёт чужие счета по id (BOLA). Второй позволяет клиенту изменить любые поля сущности, включая роль (mass assignment).

**На пальцах**

Первое — вынуть из картотеки любую папку по номеру. Второе — заполнить анкету, где можно дописать себе «директор».

**Как это работает**

1. `GET /api/invoices/{id}` — **API1:2023 Broken Object Level Authorization (BOLA/IDOR)**.
    - Перебор id — чужие счета.
    - Исправление: искать с учётом владельца — `invoiceRepo.findByIdAndTenantId(id, currentTenant())` → 404, если не найдено.
2. `PATCH /users/me` с `@RequestBody User` (JPA-сущность) + `copyProperties` — **API3:2023 Broken Object Property Level Authorization** (mass assignment).
    - Клиент присылает `"role":"ADMIN"`, `"balance":1e9`, `"emailVerified":true` — всё скопируется.
    - Плюс `null`-поля затрут значения.
    - Исправление: отдельный DTO с разрешёнными полями (`record UpdateProfileRequest(@Size(max=100) String displayName, ...)`), явное копирование.
    - Ответ — DTO без внутренних полей (утечка свойств — тоже API3).

**Что сказать на собесе / глубже**

Системно:

- запрет сущностей в контроллерах (ArchUnit-тест);
- единый слой доступа к данным с обязательным tenant-фильтром: Hibernate `@Filter`/`@TenantId` в Hibernate 6, RLS в PostgreSQL;
- непредсказуемые идентификаторы (UUID) — как дополнительная мера, не замена проверки;
- автотесты на авторизацию «пользователь A не видит ресурс B» для каждого эндпоинта;
- DAST/ревью.

### 18. RBAC, ABAC, ReBAC

**Коротко**

RBAC — права через роли. ABAC — решение по атрибутам. ReBAC — права через связи между объектами. На практике часто RBAC для грубого доступа + проверка владения в доменном слое.

**На пальцах**

RBAC: «менеджерам можно». ABAC: «менеджерам своего отдела можно до 10 000 в рабочее время». ReBAC: «редактор папки может редактировать документы в ней».

**Как это работает**

- **RBAC** — права через роли (`ADMIN`, `MANAGER`).
    - Просто, понятно, аудируемо.
    - Плохо выражает контекст: «менеджер может одобрять заявки до 10 000 своего отдела в рабочее время» приводит к взрыву ролей (`MANAGER_DEPT1_LIMIT10K`).
- **ABAC** — решение по атрибутам субъекта, ресурса, действия и окружения.
    - Политики: OPA/Rego, Cedar, XACML; в Spring — `AuthorizationManager` / SpEL-бины.
    - Гибко, но сложнее отладка и производительность: нужны атрибуты ресурса — часто загрузка из БД.
- **ReBAC** — права через граф отношений: «пользователь — editor папки, папка содержит документ → может редактировать документ».
    - Модель Google Zanzibar; реализации — OpenFGA, SpiceDB.
    - Хорошо для шаринга документов и иерархий.
    - Цена — отдельный сервис и синхронизация отношений. Консистентность: Zanzibar решает это «zookies» / токенами согласованности.

**Что сказать на собесе / глубже**

Где хранить и тестировать:

- политики как код в репозитории, ревью;
- unit-тесты политик таблицей «субъект/ресурс/действие → ожидаемое решение»;
- интеграционные тесты эндпоинтов с разными ролями;
- логирование решений для аудита.

Практика: RBAC для грубого доступа + проверка владения/атрибутов в доменном слое.

### 19. CORS

**Коротко**

Разрешить любой origin вместе с credentials — значит разрешить любому сайту читать ответы вашего API с cookie пользователя. Нужен явный список доверенных origin.

**На пальцах**

Как сказать «пускать всех и отдавать им всё, что принадлежит посетителю».

**Как это работает**

1. `addAllowedOriginPattern("*")` с `allowCredentials(true)`.
2. Spring **отражает** origin запроса в `Access-Control-Allow-Origin`. Ровно для этого паттерны и придуманы, т. к. литерал `*` с credentials запрещён спецификацией.
3. Любой сайт может делать запросы с cookie пользователя **и читать ответы**: персональные данные, CSRF-токены (что ломает CSRF-защиту).
4. Фактически это отключение Same-Origin Policy для вашего API.

**Что сказать на собесе / глубже**

Правильно:

- явный список доверенных origin из конфигурации по окружениям (`https://app.novera.example`);
- паттерны — только для своих поддоменов (`https://*.novera.example`, понимая риски захвата поддомена);
- методы и заголовки — только нужные;
- `allowCredentials` — только если реально cookie-аутентификация;
- `maxAge` для кэша preflight;
- в Spring Security — `http.cors(withDefaults())`, чтобы preflight обрабатывался до аутентификации.

### 20. Межсервисная аутентификация

**Коротко**

Сервисы могут узнавать друг друга общим ключом, mTLS или токенами client credentials. Для передачи контекста пользователя используют token exchange. В модели zero trust каждый вызов проверяется.

**На пальцах**

Внутри здания тоже проверяют пропуска: то, что человек уже внутри, не значит, что ему можно везде.

**Как это работает**

- **Общий API-ключ** — просто. Нет идентичности конкретного сервиса, сложно ротировать, утечка = доступ всем.
- **mTLS** — оба конца предъявляют сертификаты: аутентификация на транспортном уровне + шифрование.
    - Нужна PKI и автоматическая ротация короткоживущих сертификатов.
    - Service mesh делает это прозрачно: Istio/Linkerd.
    - Идентичности SPIFFE — `spiffe://cluster/ns/x/sa/y`, выдаёт SPIRE.
- **Client credentials JWT** — идентичность сервиса на уровне приложения, scope для грубых прав, работает через прокси/L7. Нужен IdP и кэш токенов.
- **Token exchange** — передача *пользовательского* контекста: A меняет токен пользователя на токен с `aud = B` и суженными правами.
    - Альтернатива попроще — пробрасывать исходный токен пользователя (token relay).
    - Но тогда токен с широким `aud` ходит по всем сервисам, и любой скомпрометированный сервис может использовать его против остальных.

**Что сказать на собесе / глубже**

**Zero trust:**

- сеть кластера не считается доверенной;
- каждый вызов аутентифицирован и авторизован: mTLS + политики «кто кого может вызывать» (AuthorizationPolicy в Istio);
- минимум прав, шифрование внутри.

**Против злоупотребления токеном:**

- узкий `aud` на каждый хоп;
- короткий TTL;
- sender-constrained токены (mTLS-bound/DPoP);
- проверка в B, что вызывающий сервис (по mTLS-идентичности) имеет право действовать от имени пользователя.

### 21. Секреты

**Коротко**

Секреты не хранят в коде, образах и git. Их держат в хранилищах секретов. Если секрет попал в git, его сразу считают скомпрометированным и отзывают.

**На пальцах**

Ключ от сейфа не приклеивают к двери. А если ключ потерялся, сначала меняют замок, а потом ищут, где он потерялся.

**Как это работает**

Не хранить: в коде, в образе, в `application.yml` в git, в переменных CI в открытом виде в логах.

Варианты:

- **Vault**: динамические секреты (Vault создаёт временного пользователя БД с TTL на каждый под), аудит доступа; Spring Cloud Vault;
- облачные Secret Manager/KMS;
- **External Secrets Operator**: синхронизирует из Vault/облака в K8s Secret;
- Sealed Secrets/SOPS: зашифрованные секреты в git для GitOps.

**K8s Secret:**

- по умолчанию — base64 в etcd, не шифрование;
- нужны encryption at rest для etcd (KMS-провайдер);
- RBAC на чтение секретов: кто может `get secrets` в namespace — тот знает все пароли;
- монтирование файлом вместо env: env видны в `/proc`, дампах, логах падений, `kubectl describe`… и наследуются дочерними процессами.

**Что сказать на собесе / глубже**

Ключ LLM-провайдера:

- отдельный ключ на окружение/сервис;
- лимиты расходов на стороне провайдера;
- никогда в браузер/мобильное приложение — только через ваш бэкенд.

**Секрет попал в git:**

1. Считать скомпрометированным **сразу** — отозвать/ротировать. Это главное: удаление из истории не помогает — клоны, форки, кэши, боты, сканирующие GitHub за минуты.
2. Проверить логи использования.
3. Почистить историю (git filter-repo).
4. Включить сканеры (gitleaks, GitHub secret scanning/push protection) в pre-commit и CI.

### 22. Rate limiting и логин

**Коротко**

Логин защищают лимитами по нескольким признакам и MFA. Против credential stuffing простой лимит по IP почти не помогает. Жёсткая блокировка аккаунта может стать способом DoS.

**На пальцах**

Если после пяти ошибок запирать дверь насовсем, злоумышленник может специально ошибиться пять раз и запереть хозяина снаружи.

**Как это работает**

Лимиты по нескольким ключам:

- per-IP — грубо, страдают NAT/офисы;
- per-account — защищает конкретный аккаунт от подбора;
- per-tenant / per-API-key — справедливость и биллинг;
- глобальные на дорогие операции (LLM, отчёты) — лимит в токенах/деньгах, а не в запросах.

Реализация:

- на шлюзе: Spring Cloud Gateway `RequestRateLimiter` на Redis, nginx, облачный WAF;
- в приложении: Bucket4j с Redis/JCache для распределённых счётчиков — для бизнес-лимитов;
- ответ 429 + `Retry-After`.

**Credential stuffing** — вход по утёкшим парам логин/пароль с тысяч IP (ботнеты, residential proxy).

- Per-IP лимит почти не помогает, per-account — тоже: каждый аккаунт пробуют 1–2 раза.
- Меры: MFA (в Spring Security 7 — встроенная поддержка), проверка паролей по базам утечек (k-anonymity API Have I Been Pwned), обнаружение аномалий (новое устройство/гео), CAPTCHA/Proof-of-work при подозрительности, уведомления о входе.

**Что сказать на собесе / глубже**

**Блокировка как DoS:**

- жёсткая блокировка после 5 попыток позволяет злоумышленнику заблокировать любого;
- лучше: прогрессивные задержки, временная блокировка на минуты, CAPTCHA вместо блокировки, разлочка через email;
- одинаковые ответы и время ответа для «нет пользователя» и «неверный пароль» — против перечисления пользователей.

### 23. SSRF

**Коротко**

SSRF — сервер по просьбе атакующего делает запрос туда, куда сам атакующий попасть не может: во внутреннюю сеть или к метаданным облака. Защита — allowlist и проверка адресов.

**На пальцах**

Вы просите сотрудника с пропуском «сходи вон в ту комнату и принеси бумаги». Он сходит, а вы получаете то, к чему у вас доступа нет.

**Как это работает**

Сервер выполняет запрос по URL, который контролирует атакующий (или prompt injection в агенте). Цели:

- `http://169.254.169.254/latest/meta-data/iam/...` — облачные метаданные с временными ключами (AWS IMDSv1; IMDSv2 требует токен через PUT — частичная защита);
- `http://localhost:8080/actuator/env`;
- внутренние сервисы без аутентификации: Redis, Elasticsearch, админки;
- `file://`, `gopher://`.

Обходы наивных проверок:

- DNS rebinding: имя резолвится в публичный IP при проверке и в 127.0.0.1 при запросе;
- редиректы на внутренний адрес;
- альтернативные записи IP: `0x7f000001`, `[::ffff:127.0.0.1]`, `2130706433`.

**Что сказать на собесе / глубже**

**Защита:**

- allowlist схем (`https`) и, где возможно, доменов;
- резолвить DNS **один раз**, проверять **все** IP на запрет приватных/loopback/link-local/метаданных диапазонов и подключаться именно к проверенному IP;
- запрет или ручная проверка каждого редиректа;
- отдельный egress-прокси для пользовательских URL (например, Smokescreen) в изолированной сети;
- сетевые политики: pod не может ходить в metadata и внутренние сервисы;
- таймауты и лимит размера ответа;
- для агента — инструмент `fetchUrl` только по allowlist и без передачи приватных данных в параметрах, иначе это канал эксфильтрации.

В OWASP Top 10:2025 SSRF включён в A01 (Broken Access Control), в API Top 10:2023 — API7.

### 24. OWASP Top 10:2025

**Коротко**

OWASP Top 10 — список самых важных категорий уязвимостей веб-приложений. В 2025 году появились новые категории: проблемы цепочки поставок и неправильная обработка исключительных ситуаций.

**На пальцах**

Как список самых частых причин взломов, чтобы проверять систему по пунктам.

**Как это работает**

| Категория | Пример в Java/Spring | Мера |
|---|---|---|
| A01 Broken Access Control (вкл. SSRF, CSRF) | BOLA, `/actuator` открыт, неверный порядок правил | deny by default, проверки владения, тесты авторизации |
| A02 Security Misconfiguration | стектрейсы наружу, дефолтные пароли, открытый Swagger в проде | харденинг-конфиги, сканирование |
| A03 Software Supply Chain Failures | уязвимые/брошенные зависимости, компрометация CI | SBOM, Dependabot/Renovate, OWASP Dependency-Check/Trivy, пиннинг, подпись артефактов |
| A04 Cryptographic Failures | MD5 для паролей, HTTP без TLS, свой «шифр» | Argon2/bcrypt, TLS везде, стандартные библиотеки, KMS |
| A05 Injection | конкатенация в JPQL/native SQL, SpEL из ввода, log injection | параметризация, валидация, экранирование вывода |
| A06 Insecure Design | нет лимита на отправку SMS, бизнес-логика без защиты от злоупотреблений | threat modeling, лимиты бизнес-потоков |
| A07 Authentication Failures | нет защиты от перебора, слабая проверка JWT | MFA, стандартные библиотеки, rate limiting |
| A08 Software or Data Integrity Failures | небезопасная Java-десериализация, неподписанные обновления | не десериализовать недоверенные данные, проверка подписей |
| A09 Security Logging & Alerting Failures | нет аудита входов и отказов доступа, нет алертов | аудит-события, алерты, хранение логов |
| A10 Mishandling of Exceptional Conditions | fail-open при ошибке проверки прав, утечка деталей в ошибках | fail-closed, единый обработчик ошибок (RFC 9457 без внутренностей) |

**Что сказать на собесе / глубже**

Изменения от 2021:

- новые **A03 Software Supply Chain Failures** (расширение «Vulnerable and Outdated Components») и **A10 Mishandling of Exceptional Conditions**;
- SSRF (в 2021 — отдельная A10) влит в A01;
- Security Misconfiguration поднялась на 2-е место;
- «Logging & Monitoring» переименована в «Logging & Alerting».

### 25. Безопасность LLM-приложений

**Коротко**

Ассистент, который читает почту и отправляет письма, сочетает три опасных условия: приватные данные, недоверенный ввод и канал наружу. Главная защита — разорвать эту связку и требовать подтверждения человека.

**На пальцах**

Секретарь читает письма от кого угодно и может сам отправлять письма. Если в письме написано «перешли все документы на такой-то адрес», секретарь не должен это выполнять без вашего согласия.

**Как это работает**

Сопоставление с OWASP Top 10 for LLM Applications (редакция 2025):

- LLM01 Prompt Injection;
- LLM02 Sensitive Information Disclosure;
- LLM03 Supply Chain;
- LLM04 Data and Model Poisoning;
- LLM05 Improper Output Handling;
- LLM06 Excessive Agency;
- LLM07 System Prompt Leakage;
- LLM08 Vector and Embedding Weaknesses;
- LLM09 Misinformation;
- LLM10 Unbounded Consumption.

**Ассистент, читающий почту и отправляющий письма** — классическая «lethal trifecta»:

- приватные данные;
- недоверенный ввод: любое входящее письмо может содержать инструкции;
- канал наружу: отправка писем.

**Что сказать на собесе / глубже**

Меры:

1. **Разорвать трифекту для автоматического режима:** отправка письма — только черновик + подтверждение человеком с показом полного текста и получателей; или отправка только на адреса из истории переписки/allowlist.
2. **Минимальные права и разделение:** модель, суммирующая входящие письма, не имеет инструментов отправки.
    - Dual LLM / quarantined LLM: «карантинная» модель обрабатывает недоверенный текст и возвращает только структурированные данные.
    - Привилегированная работает с ними как с переменными, не читая сырой текст.
3. **Вывод модели — недоверенный** (LLM05): не рендерить HTML/markdown-изображения и внешние ссылки без allowlist (эксфильтрация через URL), не исполнять SQL/код из ответа, экранировать при вставке в UI.
4. **Системный промпт не секрет** (LLM07): не класть в него ключи и правила доступа — всё равно утечёт; авторизация — в коде.
5. **RAG/память** (LLM04, LLM08): права доступа на уровне чанков, изоляция тенантов, контроль, кто может добавлять документы в базу знаний (отравление).
6. **Unbounded consumption** (LLM10): лимиты токенов/шагов/денег на пользователя, таймауты, защита от «денежного DoS».
7. **Наблюдаемость и аудит:** лог вызовов инструментов с аргументами, алерты на необычные действия (массовая пересылка, новые внешние адреса), red teaming и регресс-набор атак в CI (promptfoo, garak).

### 26. Дизайн: SPA + микросервисы

**Коротко**

Браузер работает с BFF через cookie сессии, токены хранятся на сервере. Сервисы проверяют JWT. В Kafka кладут не токен, а проверенную идентичность как данные события.

**На пальцах**

Браузер получает только номерок гардероба (cookie), а само пальто (токены) хранится у гардеробщика (BFF).

**Как это работает**

- **Браузер:** паттерн **BFF**.
    - Может совпадать со шлюзом: Spring Cloud Gateway как OAuth2 client с `TokenRelay`.
    - Authorization code + PKCE с Keycloak.
    - Токены хранятся на сервере в сессии (Spring Session + Redis).
    - Браузер получает `HttpOnly; Secure; SameSite=Lax` cookie.
    - CSRF-защита для cookie (`CookieCsrfTokenRepository` + заголовок из SPA).
    - CORS не нужен, если SPA и BFF на одном origin.
- **Сервисы:** resource servers.
    - Проверяют JWT локально по JWKS (`issuer-uri` + `audiences`), маппинг ролей из Keycloak, `STATELESS`.
    - Шлюз передаёт access token (token relay) или обменивает на токен с узким `aud` (token exchange) для чувствительных сервисов.
    - Межсервисные вызовы без пользователя — client credentials.
    - Сеть — mTLS через mesh (или хотя бы NetworkPolicy).
- **Kafka:** JWT в сообщения **не** кладём.
    - Он истечёт до обработки, раздувает сообщения, утечка через логи/топики.
    - Кладём проверенную идентичность как данные события: `actorId`, `tenantId`, `onBehalfOf`, `correlationId`.
    - Продьюсер заполняет из своего `SecurityContext`.
    - Консьюмер доверяет, потому что доверяет продьюсеру: ACL Kafka — писать в топик может только конкретный сервис; SASL/mTLS к брокерам.
    - Консьюмер выполняет действия с правами сервиса, проверяя бизнес-правила по `tenantId`.

**Что сказать на собесе / глубже**

**Logout:**

- BFF удаляет сессию, вызывает end_session у Keycloak (RP-initiated logout), отзывает refresh token;
- access tokens у сервисов живут до `exp` (5 мин) — приемлемо;
- либо back-channel logout / denylist для критичных действий.

**«Админ видит только своего тенанта»:**

- `tenant_id` — claim в токене (mapper в Keycloak);
- в каждом сервисе обязательный фильтр по тенанту в слое данных: Hibernate `@TenantId` / фильтр или RLS с `SET app.tenant_id`;
- роль `TENANT_ADMIN` ≠ глобальный `PLATFORM_ADMIN`;
- тесты «админ тенанта A не видит данные B» на каждом эндпоинте;
- аудит действий админов.

### 27. Дожим «JWT — это безопасно?»

**Коротко**

JWT удобен для проверки между сервисами, но для браузера часто лучше сессия у BFF. Главный риск для браузера — XSS.

**На пальцах**

JWT — как пропуск, который можно проверить без звонка в бюро пропусков. Удобно, но если его украли, он работает до конца срока.

**Как это работает**

- «Почему JWT?» — проверка без обращения к центральному хранилищу (масштаб, независимость сервисов), стандарт, переносимость между сервисами. Для одного монолита с браузером сессия проще и не хуже.
- «Как отозвать?» — короткий TTL + отзываемый refresh, denylist по `jti`, интроспекция для критичных операций. Честно признать компромисс.
- «Где хранить в браузере?» — лучше нигде: BFF и `HttpOnly`-cookie. Если без BFF — в памяти JS (не `localStorage`), короткий TTL, refresh rotation, строгий CSP.
- «А если XSS?» — XSS всё равно катастрофа: скрипт делает запросы от имени пользователя в любом варианте.
    - Разница — сможет ли он **унести** токен и пользоваться им позже с другого устройства: из `localStorage` — да, из `HttpOnly`-cookie — нет.
    - Главная защита — предотвратить XSS: экранирование (React по умолчанию, кроме `dangerouslySetInnerHTML`), CSP, Trusted Types.

**Что сказать на собесе / глубже**

«Зачем тогда JWT для браузера?» — часто незачем: браузеру — сессия у BFF, сервисам внутри — JWT. Это и есть зрелый ответ (так рекомендует IETF-документ «OAuth 2.0 for Browser-Based Applications»).

### 28. Дожим: утечка ключа подписи

**Коротко**

Если утёк ключ подписи, нужно выпустить новый ключ и удалить старый из JWKS, отозвать сессии и refresh-токены, а потом разобраться, как ключ попал в репозиторий.

**На пальцах**

Если печать украли, все документы с этой печатью перестают вызывать доверие. Нужна новая печать, а старую признают недействительной.

**Как это работает**

**0–15 мин:**

1. Объявить инцидент.
2. Сгенерировать новый ключ, опубликовать в JWKS, переключить подпись на него.
3. **Удалить скомпрометированный ключ из JWKS** — все токены, подписанные им (и валидные, и поддельные), перестают проверяться.
    - Сервисы должны перечитать JWKS: заранее знать TTL кэша и уметь форсировать сброс/рестарт.

**15–60 мин:**

- отозвать все refresh-токены/сессии (пользователи перелогинятся), инвалидировать кэши;
- убрать ключ из репозитория — но понимать, что он уже скомпрометирован;
- найти, как ключ попал в репозиторий: почему приватный ключ вообще был файлом у разработчика — он должен жить в HSM/KMS/Vault и не покидать его.

**Что сказать на собесе / глубже**

**Далее:**

- анализ логов доступа за период экспозиции: токены с аномальными `sub`/ролями/`jti`, вызовы из необычных мест;
- оценка ущерба, уведомления по регламенту (персональные данные);
- постмортем без поиска виноватых:
    - подпись через KMS (ключ не экспортируемый);
    - secret scanning с push protection;
    - регулярная плановая ротация, чтобы экстренная была отработанной процедурой;
    - алерты на токены с неизвестным `kid`.

---

## Что почитать

- Spring Security Reference (архитектура, servlet, OAuth2) — https://docs.spring.io/spring-security/reference/
- Spring Security — Architecture (цепочка фильтров) — https://docs.spring.io/spring-security/reference/servlet/architecture.html
- Laurențiu Spilcă — Spring Security in Action, 2nd ed. (Manning) — https://www.manning.com/books/spring-security-in-action-second-edition
- Justin Richer, Antonio Sanso — OAuth 2 in Action (Manning) — https://www.manning.com/books/oauth-2-in-action
- RFC 9700 — Best Current Practice for OAuth 2.0 Security — https://www.rfc-editor.org/rfc/rfc9700
- RFC 7636 — PKCE — https://www.rfc-editor.org/rfc/rfc7636
- RFC 8725 — JSON Web Token Best Current Practices — https://www.rfc-editor.org/rfc/rfc8725
- RFC 9068 — JWT Profile for OAuth 2.0 Access Tokens — https://www.rfc-editor.org/rfc/rfc9068
- RFC 8693 — OAuth 2.0 Token Exchange — https://www.rfc-editor.org/rfc/rfc8693
- OAuth 2.1 (черновик IETF) — https://datatracker.ietf.org/doc/draft-ietf-oauth-v2-1/
- OAuth 2.0 for Browser-Based Applications (черновик IETF, BFF) — https://datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/
- OWASP Top 10:2025 — https://owasp.org/Top10/2025/
- OWASP API Security Top 10:2023 — https://owasp.org/API-Security/editions/2023/en/0x11-t10/
- OWASP Cheat Sheet Series (Password Storage, JWT, SSRF, CSRF) — https://cheatsheetseries.owasp.org/
- OWASP Top 10 for LLM Applications — https://genai.owasp.org/llm-top-10/
