# security

JWT, ротация refresh, JWKS, ABAC через AuthorizationManager, CORS/CSRF, client-credentials. Секреты в `application.yml` — только для тестов. `./mvnw -pl security test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Подпись, срок, аудитория

Условие: [exercises/01-jwt-validation](exercises/01-jwt-validation/).

### Где решать

- Файл: `security/src/main/java/dev/novera/trainer/security/auth/TokenService.java`
- Класс: `TokenService`
- Методы: `issue` — бросает `UnsupportedOperationException("exercise")`
- Тест: `SecurityApiTest`
- Команда: `./mvnw -pl security test -Dtest=SecurityApiTest`

## 02. Ротация и отзыв семьи

Условие: [exercises/02-refresh-rotation](exercises/02-refresh-rotation/).

### Где решать

- Файл: `security/src/main/java/dev/novera/trainer/security/auth/RefreshTokenService.java`
- Класс: `RefreshTokenService`
- Методы: `login` — бросает `UnsupportedOperationException("exercise")`; `rotate`, `revoke` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `SecurityApiTest`
- Команда: `./mvnw -pl security test -Dtest=SecurityApiTest`

## 03. Resource server и тестовый JWKS

Условие: [exercises/03-jwks](exercises/03-jwks/).

### Где решать

- Файл: `security/src/main/java/dev/novera/trainer/security/partner/PartnerController.java`
- Класс: `PartnerController`
- Методы: `ping` — бросает `UnsupportedOperationException("exercise")`
- Файл: `security/src/main/java/dev/novera/trainer/security/config/SecurityConfig.java`
- Класс: `SecurityConfig`
- Методы: `partnerJwtDecoder` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `PartnerJwksTest`
- Команда: `./mvnw -pl security test -Dtest=PartnerJwksTest`

## 04. AuthorizationManager

Условие: [exercises/04-abac](exercises/04-abac/).

### Где решать

- Файл: `security/src/main/java/dev/novera/trainer/security/order/OrderAuthorizationManager.java`
- Класс: `OrderAuthorizationManager`
- Методы: `check` — бросает `UnsupportedOperationException("exercise")`
- Тест: `SecurityApiTest`
- Команда: `./mvnw -pl security test -Dtest=SecurityApiTest`

## 05. CORS и CSRF

Условие: [exercises/05-cors-csrf](exercises/05-cors-csrf/).

### Где решать

- Файл: `security/src/main/java/dev/novera/trainer/security/config/SecurityConfig.java`
- Класс: `SecurityConfig`
- Методы: `corsConfigurationSource`, `browserChain`, `apiChain` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `SecurityApiTest`
- Команда: `./mvnw -pl security test -Dtest=SecurityApiTest`

## 06. Токен сервиса, не пользователя

Условие: [exercises/06-client-credentials](exercises/06-client-credentials/).

### Где решать

- Файл: `security/src/main/java/dev/novera/trainer/security/downstream/ClientCredentialsProvider.java`
- Класс: `ClientCredentialsProvider`
- Методы: `bearer` — бросает `UnsupportedOperationException("exercise")`
- Тест: `ClientCredentialsPropagationTest`
- Команда: `./mvnw -pl security test -Dtest=ClientCredentialsPropagationTest`
