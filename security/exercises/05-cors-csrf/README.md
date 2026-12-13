# CORS и CSRF

## Условие

Origin `https://app.novera.test` получает `Access-Control-Allow-Origin`. Чужой origin на запрос с Origin — 403 без этого заголовка. `POST /browser/profile` без CSRF — 403, с токеном — 200. Логин API без CSRF проходит.

## Что проверяют тесты

Заголовки и статусы MockMvc.

## Подсказки

Статический API на JWT — CSRF выключен. Браузерная ручка с сессией — CSRF включён. CorsFilter отклоняет чужой Origin целиком, а не «просто не ставит заголовок».

## Вопросы для самопроверки

1. Почему JWT в Authorization не нуждается в CSRF, а cookie-сессия нуждается?
2. Чем preflight отличается от самого GET?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
