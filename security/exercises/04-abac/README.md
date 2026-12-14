# AuthorizationManager

## Условие

Читать заказ может владелец (`uid` в JWT) или ADMIN. Чужой заказ — 403. Это метод-секьюрити через свой `AuthorizationManager`, не строка `hasRole`.

## Что проверяют тесты

ada читает 10 и не читает 11. admin читает 11.

## Подсказки

`AuthorizationManager<MethodInvocation>` на аннотации `@AuthorizeOrder`. `hasRole` на отчёте остаётся отдельным `@PreAuthorize`, не затирайте его.

## Вопросы для самопроверки

1. Чем ABAC здесь отличается от RBAC?
2. Почему id заказа надо брать из аргументов метода, а не из URL в менеджере?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
