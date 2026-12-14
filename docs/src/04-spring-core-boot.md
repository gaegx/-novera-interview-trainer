# Блок 4. Spring Core и Spring Boot

> **Цель блока:** понимать, как Spring создаёт и связывает бины, где и когда появляются прокси, почему аннотации (`@Transactional`, `@Cacheable`, `@Async`) иногда «не работают», и как устроена автоконфигурация Spring Boot.
>
> **Нужно для вакансий Novera:** все Java-роли — Java Backend Developer, Java / AI Engineer (Spring AI — это тоже автоконфигурация), Java + React Developer.
>
> **Время:** 75–90 минут. **Приоритет:** P1.
>
> **Слабое место из мок-интервью:** self-invocation и прокси. Задачи 10, 16, 22 — разберите особенно тщательно (продолжение — в блоке 5).
>
> **Привычка ответа:** *что произойдёт → почему → варианты → компромиссы.*

Обозначения: **[Открытый]**, **[Тест]**, **[Код]**, **[Баг]**, **[Дизайн]**, **[Дожим]**.

## Теория коротко

Сначала прочитайте этот раздел, потом решайте задачи. Здесь собраны темы блока простыми словами.

### 1. IoC, DI и способы внедрения

**Простыми словами.** Inversion of Control — объекты не создают свои зависимости сами, их создаёт и связывает контейнер Spring. Dependency Injection — способ это сделать: контейнер передаёт зависимости в объект.

```java
@Service
class OrderService {
    private final PaymentClient payments;
    OrderService(PaymentClient payments) { this.payments = payments; } // внедрение через конструктор
}
```

Внедрение через конструктор — рекомендуемый способ: зависимости `final`, объект нельзя создать без них, легко тестировать через `new`. Внедрение через поле (`@Autowired` на поле) скрывает зависимости и мешает тестам.

**Типичная ошибка.** Внедрять через поля и потом мучиться с тестами и циклическими зависимостями.

### 2. Бины, скоупы, жизненный цикл

**Простыми словами.** Бин — объект, которым управляет Spring. **Скоуп** — сколько экземпляров и как долго они живут.

- `singleton` (по умолчанию) — один экземпляр на контейнер;
- `prototype` — новый экземпляр при каждом запросе;
- web-скоупы: `request`, `session`, `application`.

Жизненный цикл: создание → внедрение зависимостей → `BeanPostProcessor` (до) → `@PostConstruct` / `afterPropertiesSet` → `BeanPostProcessor` (после, здесь могут появиться прокси) → бин готов → при остановке `@PreDestroy`.

**Типичная ошибка.** Хранить изменяемое состояние запроса в поле singleton-бина: его увидят все потоки.

### 3. @Configuration и @Bean

**Простыми словами.** `@Configuration` — класс с методами `@Bean`. Spring делает для него CGLIB-подкласс, поэтому вызов одного `@Bean`-метода из другого проходит через контейнер и возвращает тот же singleton.

`@Component` с методами `@Bean` (lite-режим) такой обёртки не получает: прямой вызов создаст новый объект.

```java
@Configuration
class Cfg {
    @Bean A a() { return new A(b()); } // b() — тот же бин
    @Bean B b() { return new B(); }
}
```

**Типичная ошибка.** Использовать `@Bean` в обычном `@Component` и удивляться лишним экземплярам.

### 4. Несколько бинов одного типа

**Простыми словами.** Если подходит несколько бинов, Spring не знает, какой выбрать, и падает при старте. Решения: `@Primary`, `@Qualifier`, внедрение всех в `List`/`Map<String, T>`.

```java
@Service
class Notify {
    Notify(@Qualifier("sms") Sender sender) { }
    Notify(Map<String, Sender> all) { } // имя бина -> бин, удобно для стратегий
}
```

**Типичная ошибка.** Ставить `@Primary` «на всякий случай» и терять явность выбора.

### 5. Прокси, AOP и self-invocation

**Простыми словами.** Многие аннотации Spring (`@Transactional`, `@Cacheable`, `@Async`, `@PreAuthorize`) работают через **прокси** — обёртку вокруг бина. Вызов снаружи сначала попадает в прокси, прокси делает свою работу (открывает транзакцию, проверяет кэш) и вызывает настоящий метод.

Если метод вызывает другой метод **того же объекта** (`this.other()`), вызов идёт напрямую, минуя прокси, и аннотация не срабатывает. Это **self-invocation**.

```java
void outer() { cached(); }      // вызов внутри класса — прокси не участвует
@Cacheable("x") String cached() { ... }
```

Виды прокси: JDK dynamic proxy — если бин реализует интерфейс; CGLIB — подкласс. Spring Boot по умолчанию использует CGLIB (`spring.aop.proxy-target-class=true`). CGLIB не может переопределить `final`-методы и `final`-классы, а `private`-методы прокси не перехватывает.

Термины AOP: **aspect** — модуль сквозной логики; **advice** — что сделать (`@Before`, `@Around`...); **pointcut** — где применить; **join point** — точка выполнения (вызов метода).

Решения self-invocation: вынести метод в другой бин; внедрить ссылку на себя; использовать AspectJ weaving.

**Типичная ошибка.** Вешать аннотацию на метод и вызывать его из соседнего метода того же класса.

### 6. Prototype внутри singleton и циклические зависимости

**Prototype внутри singleton.** Singleton создаётся один раз и получает prototype-зависимость тоже один раз. Чтобы каждый раз получать новый экземпляр: `ObjectProvider<T>`, `@Lookup` или scoped-прокси.

```java
class S { private final ObjectProvider<P> p; P next() { return p.getObject(); } }
```

**Циклические зависимости** (A → B → A) через конструктор Spring Boot по умолчанию не разрешает и падает при старте (с Boot 2.6). Через сеттеры/поля раньше разрешались через ранние ссылки, но это признак плохого дизайна. Лучше разорвать цикл.

**Типичная ошибка.** Включать `spring.main.allow-circular-references=true` вместо исправления структуры.

### 7. Автоконфигурация и starters

**Простыми словами.** Spring Boot смотрит, какие библиотеки есть в classpath, и сам создаёт нужные бины, если вы не определили свои.

Как работает:

1. `@SpringBootApplication` включает `@EnableAutoConfiguration`.
2. Список автоконфигураций читается из `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
3. Условия `@ConditionalOnClass`, `@ConditionalOnMissingBean`, `@ConditionalOnProperty` решают, применять ли конфигурацию.

**Starter** — зависимость, которая тянет нужные библиотеки и автоконфигурацию.

Посмотреть, что применилось: `--debug` или `/actuator/conditions`.

**Типичная ошибка.** Не понимать, откуда взялся бин, и пытаться «переопределить» его, создав второй.

### 8. Конфигурация: свойства и приоритеты

**Простыми словами.** `@Value("${key}")` берёт одно значение. `@ConfigurationProperties` связывает группу свойств с типизированным объектом, умеет валидацию и удобнее для настроек.

```java
@ConfigurationProperties(prefix = "app.mail")
record MailProps(String host, int port) {}
```

Приоритет источников (выше — важнее): аргументы командной строки → переменные окружения → `application-{profile}.yml` → `application.yml`. Переменные окружения пишутся как `APP_MAIL_HOST` для `app.mail.host`.

**Типичная ошибка.** Думать, что файл `application.yml` перебивает переменные окружения.

### 9. BeanPostProcessor, события, @Async

**BeanFactoryPostProcessor** меняет **определения** бинов до их создания (например, подставляет значения placeholder). **BeanPostProcessor** меняет уже **созданные экземпляры** до и после инициализации — так создаются прокси.

**События:** `ApplicationEventPublisher` + `@EventListener`. По умолчанию слушатели синхронные и выполняются в том же потоке. `@TransactionalEventListener` срабатывает после коммита транзакции.

**`@Async`** выполняет метод в другом потоке через прокси. Нужен `@EnableAsync`. Метод должен возвращать `void` или `Future`, а self-invocation его тоже ломает.

**`@PostConstruct` и прокси.** Во время инициализации прокси может быть ещё не полностью готов, и аннотации вроде `@Transactional`, вызванные из `@PostConstruct`, могут не сработать как ожидается.

**Типичная ошибка.** Делать тяжёлую работу или обращения к БД в `@PostConstruct`.

### 10. Actuator, lazy init, graceful shutdown

- **Actuator** даёт эндпоинты `/actuator/health`, `metrics`, `info`. Health делится на liveness и readiness — это используют Kubernetes probes.
- **Lazy initialization** (`spring.main.lazy-initialization=true`) откладывает создание бинов до первого обращения: быстрее старт, но ошибки конфигурации всплывают позже.
- **Graceful shutdown**: `server.shutdown=graceful` — сервер перестаёт принимать новые запросы и ждёт завершения текущих (таймаут `spring.lifecycle.timeout-per-shutdown-phase`).

**Типичная ошибка.** Открывать все эндпоинты Actuator наружу.

### Шпаргалка

| Тема | Что помнить |
|---|---|
| DI | Конструктор — лучший способ |
| Скоуп по умолчанию | singleton; не хранить в нём состояние запроса |
| @Configuration | CGLIB-обёртка; вызовы @Bean-методов идут через контейнер |
| Несколько бинов | @Primary, @Qualifier, Map<String, T> |
| Прокси | Аннотации работают только при вызове через прокси |
| Self-invocation | this.method() обходит прокси |
| CGLIB | Не проксирует final/private |
| Prototype в singleton | ObjectProvider или @Lookup |
| Автоконфигурация | AutoConfiguration.imports + @Conditional* |
| Приоритет свойств | CLI > env > profile-файл > application.yml |
| @Async | Нужен @EnableAsync, работает через прокси |

## Уровень 1 — база

### 1. [Открытый] DI и способы внедрения

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Что такое IoC и DI? Сравните внедрение через конструктор, сеттер и поле. Почему конструктор — рекомендуемый способ? Нужна ли аннотация `@Autowired` на единственном конструкторе?

### 2. [Тест] Скоупы бинов

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Какие утверждения верны?
- A) Скоуп по умолчанию — singleton: один экземпляр на ApplicationContext.
- B) Singleton-бин в Spring автоматически потокобезопасен.
- C) Для prototype-бина Spring не вызывает destroy-колбэки.
- D) Скоупы `request` и `session` доступны только в web-контексте.
- E) Singleton в Spring — это то же самое, что паттерн Singleton (один на JVM).

### 3. [Код] @Configuration vs @Component

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Configuration
class AppConfig {
    @Bean Clock clock() { return Clock.systemUTC(); }
    @Bean ServiceA serviceA() { return new ServiceA(clock()); }
    @Bean ServiceB serviceB() { return new ServiceB(clock()); }
}
```
Получат ли `ServiceA` и `ServiceB` один и тот же объект `Clock`? Что изменится, если заменить `@Configuration` на `@Component` или на `@Configuration(proxyBeanMethods = false)`? Почему Spring Boot в своих автоконфигурациях использует `proxyBeanMethods = false`?

### 4. [Код] Два бина одного типа

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
interface NotificationSender { void send(String to, String text); }
@Component class EmailSender implements NotificationSender { ... }
@Component class SmsSender implements NotificationSender { ... }

@Service
class Notifier {
    Notifier(NotificationSender sender) { ... }
}
```
Что будет при старте? Пять способов решить, и когда какой уместен.

### 5. [Код] Жизненный цикл бина

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Component
class Lifecycle implements InitializingBean, DisposableBean, BeanNameAware {
    Lifecycle() { System.out.println("1 ctor"); }
    @Autowired void setDep(Environment env) { System.out.println("2 inject"); }
    @Override public void setBeanName(String n) { System.out.println("3 aware"); }
    @PostConstruct void pc() { System.out.println("4 postConstruct"); }
    @Override public void afterPropertiesSet() { System.out.println("5 afterPropertiesSet"); }
    @PreDestroy void pd() { System.out.println("6 preDestroy"); }
    @Override public void destroy() { System.out.println("7 destroy"); }
}
```
В каком порядке напечатаются строки при старте и остановке контекста? Где в этой цепочке работают `BeanPostProcessor` и где создаётся AOP-прокси?

### 6. [Открытый] @Value vs @ConfigurationProperties

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Сравните. Что такое relaxed binding? Как провалидировать конфигурацию при старте? Что лучше для группы настроек клиента внешнего API (url, timeout, retries)?

### 7. [Тест] Приоритет источников свойств

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Свойство `app.timeout` задано: в `application.yml` = 1s, в `application-prod.yml` = 2s, в переменной окружения `APP_TIMEOUT` = 3s, в аргументе командной строки `--app.timeout=4s`. Профиль `prod` активен. Какое значение получит приложение? А если убрать аргумент командной строки?

## Уровень 2 — middle

### 8. [Баг] Prototype внутри singleton

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Component @Scope("prototype")
class ReportBuilder { private final List<String> lines = new ArrayList<>(); ... }

@Service
class ReportService {
    private final ReportBuilder builder;
    ReportService(ReportBuilder builder) { this.builder = builder; }
    String build(Order o) { builder.add(o.toString()); return builder.render(); }
}
```
Что не так? Три способа исправить.

### 9. [Открытый] JDK-прокси vs CGLIB

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Чем отличаются? Какой использует Spring Boot по умолчанию? Что нельзя проксировать каждым способом? Что вернёт `bean.getClass()` для бина с `@Transactional`?

### 10. [Код] Self-invocation с @Cacheable

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Service
class TariffService {
    @Cacheable("tariffs")
    public Tariff getTariff(String route) {
        System.out.println("DB lookup " + route);
        return repo.find(route);
    }
    public List<Tariff> getTariffs(List<String> routes) {
        return routes.stream().map(this::getTariff).toList();
    }
}
// контроллер дважды вызывает tariffService.getTariffs(List.of("MSQ-MOW"))
```
Сколько раз напечатается `DB lookup`? Почему? Четыре способа исправить и их минусы.

### 11. [Открытый] AOP

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Термины: aspect, advice, pointcut, join point, weaving. Напишите `@Around`-аспект, который логирует время выполнения методов с аннотацией `@Timed`. Как задаётся порядок аспектов и почему порядок `@Retryable` относительно `@Transactional` критичен?

### 12. [Код] Циклическая зависимость

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Service class OrderService { OrderService(PaymentService p) {} }
@Service class PaymentService { PaymentService(OrderService o) {} }
```
Что будет при старте? А если внедрение через поля — в Spring Boot 2.5 и в 2.6+? Как правильно решать?

### 13. [Открытый] Автоконфигурация

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Что входит в `@SpringBootApplication`? Как Spring Boot находит автоконфигурации (Boot 2.7+/3.x)? Как работают `@ConditionalOnClass`, `@ConditionalOnMissingBean`, `@ConditionalOnProperty`? Как узнать, почему автоконфигурация применилась или нет?

### 14. [Дизайн] Свой starter

**Где решать:** устно или на бумаге, схема + компромиссы

В компании 10 сервисов, и каждый копирует одинаковую настройку: аудит-логирование запросов, общий `ObjectMapper`, клиент к внутреннему сервису авторизации. Спроектируйте `company-platform-starter`: структура модулей, классы, условия, как сервис может переопределить бин.

### 15. [Открытый] BeanPostProcessor vs BeanFactoryPostProcessor

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Чем отличаются и на каком этапе работают? Приведите примеры из самого Spring. Почему `@Bean`-метод, возвращающий `BeanFactoryPostProcessor`, рекомендуют делать `static`?

### 16. [Баг] @PostConstruct + @Transactional

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Service
class CacheWarmer {
    @PostConstruct
    void init() { loadAll(); }

    @Transactional(readOnly = true)
    public void loadAll() {
        repo.findAll().forEach(t -> t.getStops().size()); // lazy-коллекция
    }
}
```
При старте падает `LazyInitializationException`. Почему транзакции нет? Как правильно делать прогрев?

### 17. [Тест] События

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Какие утверждения верны?
- A) `@EventListener` по умолчанию выполняется синхронно, в том же потоке и в той же транзакции, что и `publishEvent`.
- B) Исключение в `@EventListener` не влияет на код, опубликовавший событие.
- C) `@TransactionalEventListener` по умолчанию срабатывает в фазе `AFTER_COMMIT`.
- D) Если `publishEvent` вызван вне транзакции, `@TransactionalEventListener` всё равно выполнится.
- E) Отправка сообщения в Kafka из `@TransactionalEventListener(AFTER_COMMIT)` гарантирует, что сообщение не потеряется.

### 18. [Открытый] @Async

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Что нужно, чтобы `@Async` заработал? На каком executor он выполняется в Spring Boot? Что происходит с исключением в `@Async void`-методе и в методе, возвращающем `CompletableFuture`? Какие ловушки (self-invocation, транзакции, `ThreadLocal`/MDC/SecurityContext)?

## Уровень 3 — глубина

### 19. [Открытый] Что происходит в refresh()

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Опишите старт ApplicationContext по шагам: от чтения определений бинов до готовности приложения. Где выполняются `BeanFactoryPostProcessor`, создание singleton-бинов, `SmartLifecycle`, `ApplicationReadyEvent`?

### 20. [Баг] Состояние в singleton

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Service
class TicketValidator {
    private final List<String> errors = new ArrayList<>();
    public List<String> validate(Ticket t) {
        errors.clear();
        if (t.getPrice() == null) errors.add("price is null");
        if (t.getSeat() == null) errors.add("seat is null");
        return errors;
    }
}
```
Почему в проде пользователи иногда получают ошибки валидации чужих билетов или `ConcurrentModificationException`?

### 21. [Дожим] final-метод в CGLIB-прокси

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

«Как Spring проксирует класс без интерфейса?» → «Вызывается ли конструктор класса дважды?» → «Что будет, если `@Transactional`-метод объявлен `final`?» → «А если в этом final-методе используется внедрённое поле?»

### 22. [Дизайн] Стратегии по ключу

**Где решать:** устно или на бумаге, схема + компромиссы

Сервис оплаты поддерживает провайдеров `bepaid`, `webpay`, `stripe`, выбор — по полю заказа. Как реализовать выбор реализации без `if/switch` по строкам и чтобы новый провайдер добавлялся одним классом? Как проверить при старте, что все провайдеры из конфигурации существуют?

### 23. [Открытый] Lazy initialization

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Что даёт `spring.main.lazy-initialization=true`? Чем вы за это платите? Когда `@Lazy` на точке внедрения — хорошая идея?

### 24. [Открытый] Actuator и health

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Чем отличаются liveness и readiness probe? Что должно и не должно входить в readiness (например, БД, Kafka, внешний LLM API)? Как защитить actuator-эндпоинты?

### 25. [Дизайн] Graceful shutdown

**Где решать:** устно или на бумаге, схема + компромиссы

Под в Kubernetes получает SIGTERM. Что должно произойти, чтобы не потерять HTTP-запросы и сообщения Kafka в обработке? Какие настройки Spring Boot и Kubernetes за это отвечают?

---

## Ответы и разбор {: .answers}

### 1. DI

**Коротко**

IoC — контейнер сам создаёт и связывает объекты. DI — зависимости передаются объекту извне, а не создаются им самим. Лучший способ внедрения — через конструктор.

**На пальцах**

Вместо того чтобы повар сам ходил на рынок за продуктами, продукты ему приносит служба доставки. Повар просто готовит, а откуда продукты — не его забота.

**Как это работает**

- **IoC** (inversion of control, инверсия управления) — контейнер управляет созданием и связыванием объектов.
- **DI** (dependency injection, внедрение зависимостей) — зависимости передаются объекту извне.

Конструктор:

- зависимости обязательны и `final` (неизменяемость, безопасная публикация);
- объект нельзя создать в невалидном состоянии;
- легко тестировать без Spring (`new Service(mock)`);
- циклические зависимости видны сразу;
- много параметров — сигнал «класс делает слишком много».

Поле:

- скрытые зависимости, рефлексия;
- нельзя `final`;
- тест без контекста неудобен.

Сеттер — для опциональных зависимостей.

**Что сказать на собесе / глубже**

С Spring 4.3 `@Autowired` на **единственном** конструкторе не нужен.

### 2. Скоупы

**Коротко**

Верно: **A, C, D**.

- **A** — верно.
- **B** — нет: singleton означает «один экземпляр», а не «потокобезопасный».
- **C** — верно: Spring создаёт prototype и «забывает» о нём, освобождать ресурсы должен клиент.
- **D** — верно.
- **E** — нет: один экземпляр на контекст, а в JVM может быть несколько контекстов, и можно объявить два бина одного класса.

**На пальцах**

Singleton — один общий инструмент на всех работников. Если он хранит чьи-то личные данные, работники начнут мешать друг другу. Prototype — новый инструмент на каждый запрос, и убирать его должен тот, кто взял.

**Как это работает**

1. Singleton — один экземпляр на контейнер, его разделяют все потоки запросов.
2. Поэтому singleton-бин должен быть stateless (без изменяемого состояния), см. задачу 20.
3. Prototype — новый экземпляр при каждом запросе бина. Spring не управляет его уничтожением.

**Что сказать на собесе / глубже**

Частая ошибка — считать singleton потокобезопасным. Потокобезопасность зависит от того, есть ли у бина изменяемое состояние.

### 3. @Configuration

**Коротко**

С `@Configuration` оба сервиса получат **один и тот же** `Clock`. С `@Component` или `proxyBeanMethods = false` каждый вызов `clock()` создаёт **новый** объект, который не является бином.

**На пальцах**

`@Configuration` ставит у склада охранника (прокси): кто бы ни попросил часы, охранник выдаёт одни и те же часы со склада. Без охранника каждый запрос «сделай часы» действительно делает новые часы.

**Как это работает**

1. С `@Configuration` класс конфигурации проксируется CGLIB.
2. Вызов `clock()` перехватывается и возвращает бин из контекста → **один и тот же** `Clock`.
3. С `@Component` или `proxyBeanMethods = false` (lite mode) `clock()` — обычный Java-вызов.
4. Тогда `ServiceA` и `ServiceB` получат **новые** объекты, не являющиеся бинами: без BPP, AOP и lifecycle.

**Что сказать на собесе / глубже**

- Правильный стиль для lite-режима — зависимости через параметры: `@Bean ServiceA serviceA(Clock clock)`.
- Boot использует `proxyBeanMethods = false`: быстрее старт, меньше памяти, совместимость с GraalVM native image (нет генерации CGLIB-подклассов в рантайме).

### 4. Два бина одного типа

**Коротко**

Ошибка `NoUniqueBeanDefinitionException: expected single matching bean but found 2`. Spring не знает, какой из двух бинов внедрить.

**На пальцах**

Вы попросили «дайте отвёртку», а на складе их две разных. Кладовщик не может угадать, какая нужна, пока вы не уточните.

**Как это работает**

1. Точка внедрения просит бин типа `NotificationSender`.
2. В контексте два подходящих бина.
3. Без уточнения Spring бросает `NoUniqueBeanDefinitionException`.

**Что сказать на собесе / глубже**

Варианты:

1. `@Primary` на одном — реализация по умолчанию.
2. `@Qualifier("smsSender")` в точке внедрения — явный выбор.
3. Имя параметра совпадает с именем бина (`NotificationSender emailSender`) — работает (fallback по имени), но хрупко при рефакторинге.
4. `List<NotificationSender>` / `Map<String, NotificationSender>` — все реализации (рассылка по всем каналам, стратегии по ключу — задача 22).
5. `@ConditionalOnProperty`/`@Profile` — в контексте всегда только одна реализация (например, SMS-заглушка в dev).

`ObjectProvider<NotificationSender>` — ленивое или опциональное получение.

### 5. Жизненный цикл

**Коротко**

Старт: `1 ctor → 2 inject → 3 aware → 4 postConstruct → 5 afterPropertiesSet`. Остановка: `6 preDestroy → 7 destroy`.

**На пальцах**

Сотрудника сначала нанимают (создание), потом выдают инструменты (зависимости), потом знакомят с офисом (aware), потом он проходит вводный инструктаж (init). При увольнении — сдача дел в обратном порядке.

**Как это работает**

Полная цепочка:

1. Создание (конструктор).
2. Внедрение зависимостей.
3. `*Aware`-колбэки.
4. `BeanPostProcessor.postProcessBeforeInitialization` — здесь `CommonAnnotationBeanPostProcessor` вызывает `@PostConstruct`.
5. `InitializingBean.afterPropertiesSet`.
6. `init-method`.
7. `postProcessAfterInitialization` — **здесь** `AbstractAutoProxyCreator` оборачивает бин в AOP-прокси (`@Transactional`, `@Async`, `@Cacheable`).

При остановке: `@PreDestroy` → `DisposableBean.destroy` → `destroy-method`.

**Что сказать на собесе / глубже**

Значит, в `@PostConstruct` прокси ещё нет, и вы работаете с «голым» объектом (задача 16).

### 6. @Value vs @ConfigurationProperties

**Коротко**

`@Value` удобно для одного свойства. Для группы настроек (например, клиента внешнего API) лучше `@ConfigurationProperties`: типизация, проверка и понятная структура.

**На пальцах**

`@Value` — выписать одну строчку из инструкции. `@ConfigurationProperties` — получить всю анкету настроек целиком, с проверкой, что все поля заполнены правильно.

**Как это работает**

- `@Value("${api.timeout:5s}")`:
    - точечно, поддерживает SpEL;
    - но нет типобезопасной группы, валидации, метаданных для IDE;
    - сложно с вложенными структурами.
- `@ConfigurationProperties(prefix = "clients.fares")` на record/классе:
    - типизированная группа;
    - relaxed binding: `timeout-ms`, `timeoutMs`, `TIMEOUT_MS` в env → одно свойство;
    - конвертация `Duration`/`DataSize`;
    - `@Validated` + `@NotNull/@Min` — приложение **не стартует** с невалидным конфигом (fail fast).

**Что сказать на собесе / глубже**

Для клиента внешнего API — однозначно `@ConfigurationProperties`: record + конструкторный биндинг, `@EnableConfigurationProperties`/`@ConfigurationPropertiesScan`.

### 7. Приоритет свойств

**Коротко**

С аргументом — **4s**; без него — **3s**. Аргумент командной строки важнее остальных источников, а профильный файл важнее базового.

**На пальцах**

Как стопка записок: самая верхняя перекрывает нижние. Аргумент запуска лежит сверху, переменные окружения выше файлов, а профильный файл выше общего.

**Как это работает**

Порядок (сверху важнее):

1. Аргументы командной строки.
2. `SPRING_APPLICATION_JSON`.
3. Системные свойства Java (`-D`).
4. Переменные окружения.
5. `application-{profile}` вне jar.
6. `application-{profile}` внутри jar.
7. `application` вне jar.
8. `application` внутри jar.
9. `@PropertySource`.
10. Значения по умолчанию.

**Что сказать на собесе / глубже**

Профильный файл перекрывает базовый, а env перекрывает оба. Так в Kubernetes конфиг переопределяется через env/ConfigMap.

### 8. Prototype в singleton

**Коротко**

Prototype создаётся **один раз** — в момент внедрения в singleton. Поэтому все запросы делят один `ReportBuilder`, и данные отчётов перемешиваются.

**На пальцах**

Вы попросили «новый лист для каждого отчёта», но лист выдали один раз при найме сотрудника. Дальше все отчёты пишутся на одном и том же листе.

**Как это работает**

1. Prototype создаётся один раз — при создании singleton `ReportService`.
2. Все запросы делят один `ReportBuilder`.
3. Строки отчётов копятся и перемешиваются между пользователями.
4. Плюс гонки на `ArrayList`.

**Что сказать на собесе / глубже**

Исправления:

1. `ObjectProvider<ReportBuilder> provider` → `provider.getObject()` на каждый вызов (рекомендуется).
2. `@Lookup` метод (Spring переопределит его через CGLIB).
3. `@Scope(value = "prototype", proxyMode = ScopedProxyMode.TARGET_CLASS)`. Осторожно: **каждый вызов метода** на прокси создаёт новый экземпляр, и `add` с `render` попадут в разные объекты!
4. Честный 4-й вариант: `ReportBuilder` — не бин, а `new ReportBuilder()` внутри метода.

### 9. Прокси

**Коротко**

Есть два вида прокси: JDK dynamic proxy работает через интерфейсы, CGLIB — через подкласс. Spring Boot по умолчанию использует CGLIB. В обоих случаях перехватываются только вызовы снаружи, через прокси.

**На пальцах**

Прокси — секретарь, который стоит перед сотрудником. JDK-прокси умеет только то, что записано в должностной инструкции (интерфейсе). CGLIB-прокси «переодевается» в самого сотрудника (становится его наследником), но не может подменить то, что менять запрещено (`final`).

**Как это работает**

- **JDK dynamic proxy**:
    - реализует **интерфейсы** бина;
    - проксируются только методы интерфейса;
    - инжектировать по классу реализации нельзя (`BeanNotOfRequiredTypeException`).
- **CGLIB**:
    - генерирует **подкласс**;
    - нельзя проксировать `final` класс (ошибка при старте);
    - `final`/`private`/`static` методы тихо не перехватываются.
- Spring Boot 2.0+ по умолчанию `spring.aop.proxy-target-class=true` → CGLIB даже при наличии интерфейса.

**Что сказать на собесе / глубже**

- `getClass()` → `TicketService$$SpringCGLIB$$0` (Spring 6; раньше `$$EnhancerBySpringCGLIB$$`).
- Реальный класс: `AopUtils.getTargetClass(bean)`.
- В обоих случаях перехватываются только вызовы **через прокси** (снаружи), а не `this.method()`.

### 10. Self-invocation с @Cacheable

**Коротко**

`DB lookup MSQ-MOW` напечатается **дважды**, на каждый вызов `getTariffs`: кэш не работает. Вызов через `this` идёт мимо прокси, где живёт логика кэша.

**На пальцах**

Секретарь (прокси), который проверяет кэш, стоит только у входной двери. Когда сотрудник внутри офиса зовёт коллегу сам, секретарь об этом не знает и кэш не смотрит.

**Как это работает**

1. Внешний вызов `getTariffs` идёт через прокси.
2. Внутри `getTariffs` вызывается `this::getTariff`, то есть метод у самого объекта.
3. Вызов идёт мимо прокси, где живёт `CacheInterceptor`.
4. `@Cacheable` не срабатывает → каждый раз запрос в БД.

**Что сказать на собесе / глубже**

Исправления:

1. Вынести кэшируемый метод в **отдельный бин** (`TariffLookup`) — лучший вариант, чистая архитектура.
2. Самовнедрение `@Lazy @Autowired TariffService self;` / `ObjectProvider<TariffService>` и вызов `self.getTariff()` — работает, но «пахнет» и скрывает проблему.
3. `AopContext.currentProxy()` + `@EnableAspectJAutoProxy(exposeProxy = true)` — привязка к Spring API в бизнес-коде.
4. AspectJ compile/load-time weaving (`mode = AdviceMode.ASPECTJ`) — перехватывает и внутренние вызовы, но усложняет сборку.

То же самое касается `@Transactional`, `@Async`, `@Retryable`, `@PreAuthorize` — см. блок 5.

### 11. AOP

**Коротко**

AOP (аспектно-ориентированное программирование) выносит сквозную логику — логирование, транзакции, замер времени — в отдельный модуль, который применяется к нужным методам автоматически.

**На пальцах**

Вместо того чтобы в каждом кабинете вешать свою камеру и журнал, ставят одну систему наблюдения на всё здание. Кабинеты (методы) об этом даже не знают.

**Как это работает**

Термины:

- **Aspect** — модуль сквозной логики.
- **Advice** — сам код: `@Before`, `@AfterReturning`, `@AfterThrowing`, `@After`, `@Around`.
- **Pointcut** — выражение, которое выбирает точки.
- **Join point** — точка выполнения. В Spring AOP это только вызов метода бина.
- **Weaving** — связывание. В Spring — в рантайме через прокси.

```java
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
@interface Timed {}

@Aspect @Component
class TimingAspect {
    private static final Logger log = LoggerFactory.getLogger(TimingAspect.class);
    @Around("@annotation(Timed)")
    public Object time(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.nanoTime();
        try {
            return pjp.proceed();
        } finally {
            log.info("{} took {} ms", pjp.getSignature().toShortString(),
                    (System.nanoTime() - start) / 1_000_000);
        }
    }
}
```
Если аннотация в другом пакете — в pointcut нужно её полное имя.

**Что сказать на собесе / глубже**

Порядок аспектов — `@Order`/`Ordered`: меньшее значение = внешний слой.

- `@Retryable` должен быть **снаружи** `@Transactional`: каждая попытка — новая транзакция.
- Если ретрай внутри транзакции, повтор идёт в той же транзакции (уже помеченной rollback-only или с устаревшим снимком/persistence context) и бессмысленен — особенно для `OptimisticLockException`.

### 12. Циклическая зависимость

**Коротко**

Если два бина требуют друг друга через конструктор, Spring не может создать ни один первым. С Spring Boot 2.6 циклы запрещены по умолчанию, и приложение не стартует.

**На пальцах**

Два человека не хотят заходить в дверь первыми: «только после вас». Так они и стоят вечно.

**Как это работает**

1. Конструкторный цикл → `BeanCurrentlyInCreationException`: Spring не может создать ни один объект первым.
2. С внедрением через поля до Boot 2.5 Spring решал цикл через «ранние ссылки»: кэш singleton-фабрик третьего уровня отдавал бин до завершения инициализации.
3. С **Spring Boot 2.6** циклы запрещены по умолчанию (`spring.main.allow-circular-references=false`) — старт падает с описанием цикла.

**Что сказать на собесе / глубже**

Правильно — пересмотреть дизайн:

- выделить третий сервис с общей логикой;
- развернуть зависимость через события (`ApplicationEventPublisher`) или интерфейс-колбэк.

`@Lazy` на параметре конструктора (внедрит ленивый прокси) — костыль, но работает.

### 13. Автоконфигурация

**Коротко**

Автоконфигурация сама создаёт бины для подключённых библиотек, но только если выполнены условия. Если вы объявили свой бин, автоконфигурация отступает.

**На пальцах**

Как отель, который сам готовит номер под ваши нужды: если вы приехали на машине, дают парковку. Но если вы заранее сказали «парковка не нужна, у меня своя», отель не спорит.

**Как это работает**

1. `@SpringBootApplication` = `@SpringBootConfiguration` (`@Configuration`) + `@EnableAutoConfiguration` + `@ComponentScan` (пакет класса и вложенные).
2. `@EnableAutoConfiguration` через `AutoConfigurationImportSelector` читает список классов из `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` во всех jar'ах.
    - Так с Boot 2.7+. В Boot 3 регистрация автоконфигураций через `spring.factories` удалена.
3. Классы помечены `@AutoConfiguration` и условиями:
    - `@ConditionalOnClass(DataSource.class)` — класс есть в classpath (зависимость подключена);
    - `@ConditionalOnMissingBean` — создать бин, только если пользователь не объявил свой → **back-off**: ваш бин побеждает;
    - `@ConditionalOnProperty(prefix="app.audit", name="enabled", havingValue="true", matchIfMissing=true)`.

**Что сказать на собесе / глубже**

Диагностика:

- запуск с `--debug` — Conditions Evaluation Report (positive/negative matches);
- `/actuator/conditions`;
- отключение: `spring.autoconfigure.exclude` или `@SpringBootApplication(exclude = ...)`.

### 14. Свой starter

**Коротко**

Starter — библиотека, которая сама настраивает общие компоненты (аудит, клиент авторизации) для всех сервисов компании через автоконфигурацию.

**На пальцах**

Это как готовый набор инструментов для всех бригад: поставил коробку — и всё нужное уже настроено. Если бригаде нужно иначе, она может заменить отдельный инструмент.

**Как это работает**

- Модули: `company-platform-autoconfigure` (код и условия) + `company-platform-starter` (пустой pom, тянет autoconfigure и нужные зависимости). Для небольших — один модуль.
- `@AutoConfiguration` классы:
    - `AuditAutoConfiguration` (`@ConditionalOnWebApplication`, регистрирует фильтр);
    - `JacksonCustomizerAutoConfiguration` — лучше `Jackson2ObjectMapperBuilderCustomizer`, чем свой `ObjectMapper`, чтобы не сломать настройку Boot;
    - `AuthClientAutoConfiguration` с `@ConfigurationProperties("company.auth")`.
- Каждый бин — `@ConditionalOnMissingBean` (сервис может переопределить).
- Фичи — `@ConditionalOnProperty(... matchIfMissing = true)` для отключения.
- Порядок — `@AutoConfiguration(after = JacksonAutoConfiguration.class)`.

**Что сказать на собесе / глубже**

- Регистрация в `META-INF/spring/...AutoConfiguration.imports`.
- `spring-boot-configuration-processor` — для метаданных свойств.
- Тесты через `ApplicationContextRunner`: проверка условий без полного старта.

### 15. BPP vs BFPP

**Коротко**

`BeanFactoryPostProcessor` меняет **описания** бинов до их создания. `BeanPostProcessor` меняет **сами объекты** после создания.

**На пальцах**

BFPP — архитектор, который правит чертежи до стройки. BPP — мастер, который дорабатывает уже построенный дом.

**Как это работает**

- `BeanFactoryPostProcessor` работает с **определениями** бинов (BeanDefinition) до создания любых бинов:
    - `PropertySourcesPlaceholderConfigurer` — подставляет `${...}`;
    - `ConfigurationClassPostProcessor` — разбирает `@Configuration`, `@ComponentScan`, `@Import`. Это `BeanDefinitionRegistryPostProcessor`.
- `BeanPostProcessor` работает с **экземплярами** после создания:
    - `AutowiredAnnotationBeanPostProcessor` (`@Autowired`, `@Value`);
    - `CommonAnnotationBeanPostProcessor` (`@PostConstruct`);
    - `AbstractAutoProxyCreator` (AOP-прокси).

**Что сказать на собесе / глубже**

Почему `@Bean`-метод для BFPP должен быть `static`: иначе для вызова метода Spring должен рано создать экземпляр конфигурационного класса — до того, как отработают BPP. Тогда в этой конфигурации не будут работать `@Autowired`/`@Value`, и Spring пишет предупреждение.

### 16. @PostConstruct + @Transactional

**Коротко**

Транзакция в `@PostConstruct` не работает по двум причинам: прокси ещё не создан, и `loadAll()` вызывается через `this`. Поэтому ленивая коллекция падает.

**На пальцах**

Сотрудник пытается воспользоваться пропуском, который ему выдадут только после инструктажа. И даже если бы пропуск был, он зашёл через внутреннюю дверь, где пропуск не проверяют.

**Как это работает**

1. `@PostConstruct` вызывается **до** создания прокси (в `postProcessBeforeInitialization`).
2. `loadAll()` — self-invocation через `this`.
3. Транзакции и сессии нет → обращение к lazy-коллекции падает с `LazyInitializationException`.

**Что сказать на собесе / глубже**

Правильно:

- прогрев по `ApplicationReadyEvent` (или `ApplicationRunner`/`SmartLifecycle`);
- в **отдельном бине**, который вызывает `cacheWarmer.loadAll()` через прокси.

Плюс сам запрос лучше писать с `JOIN FETCH`/`@EntityGraph`, а не трогать lazy-коллекции в цикле (N+1, блок 5).

### 17. События

**Коротко**

Верно: **A, C**.

- **A, C** — верно.
- **B** — неверно: listener синхронный, исключение пролетит в `publishEvent` и может откатить транзакцию публикующего.
- **D** — неверно: без активной транзакции событие **молча отбрасывается**, если не указан `fallbackExecution = true`.
- **E** — неверно: после коммита приложение может упасть до отправки, или Kafka недоступна → событие потеряно (БД закоммичена, сообщения нет).

**На пальцах**

Сказать «отправь письмо, когда сделка подписана» — хорошо. Но если после подписи курьер не дошёл до почты, письмо потеряется. Надёжнее записать письмо в журнал исходящих прямо в момент подписания.

**Как это работает**

1. Обычный `@EventListener` выполняется синхронно, в том же потоке.
2. `@TransactionalEventListener` привязан к фазе транзакции (по умолчанию `AFTER_COMMIT`).
3. Если транзакции нет, такой listener по умолчанию не вызывается.

**Что сказать на собесе / глубже**

- Гарантию доставки даёт **transactional outbox**: запись события в той же транзакции + отдельный relay/Debezium (блок 9).
- Ещё ловушка: в `AFTER_COMMIT` транзакция уже завершена. Запись в БД из listener'а требует `@Transactional(propagation = REQUIRES_NEW)`.

### 18. @Async

**Коротко**

`@Async` выполняет метод в другом потоке. Для этого нужны `@EnableAsync`, вызов через прокси и public-метод. Транзакция и контекст вызывающего в новый поток не переходят.

**На пальцах**

Вы отдаёте задачу курьеру и идёте дальше. Курьер работает сам по себе и не знает, что было у вас в руках, — контекст нужно передать ему отдельно.

**Как это работает**

Нужно:

- `@EnableAsync`;
- вызов через прокси (не `this`);
- public-метод;
- возврат `void` или `Future`/`CompletableFuture`.

Executor:

- Spring Boot автоконфигурирует `ThreadPoolTaskExecutor` (`applicationTaskExecutor`, `spring.task.execution.pool.*`): по умолчанию core 8 и **неограниченная очередь**;
- при `spring.threads.virtual.enabled=true` — виртуальные потоки;
- без Boot — `SimpleAsyncTaskExecutor` (новый поток на задачу).

Исключения:

- в `void`-методе → `AsyncUncaughtExceptionHandler` (по умолчанию только лог);
- в `CompletableFuture` → future завершается исключением, его надо обработать.

**Что сказать на собесе / глубже**

Ловушки:

- транзакция вызывающего **не** распространяется на async-метод: другой поток — свой `ThreadLocal`;
- MDC/SecurityContext теряются (`TaskDecorator`, `DelegatingSecurityContextAsyncTaskExecutor`);
- при остановке задачи в очереди теряются.

### 19. refresh()

**Коротко**

`refresh()` — главный метод запуска контекста Spring. Он готовит окружение, читает описания бинов, создаёт все singleton-бины, запускает фоновые компоненты и сообщает, что приложение готово.

**На пальцах**

Открытие магазина: сначала сверяют план (окружение), потом список сотрудников (определения бинов), потом приводят сотрудников и раздают инструменты (создание бинов), потом открывают двери (приём запросов).

**Как это работает**

`AbstractApplicationContext.refresh()`:

1. prepareRefresh — окружение, property sources.
2. obtainFreshBeanFactory — загрузка определений.
3. prepareBeanFactory.
4. **invokeBeanFactoryPostProcessors** — `ConfigurationClassPostProcessor` сканирует компоненты, обрабатывает `@Configuration`, автоконфигурации и условия.
5. registerBeanPostProcessors.
6. initMessageSource, initApplicationEventMulticaster.
7. onRefresh — в Boot создание встроенного Tomcat.
8. registerListeners.
9. **finishBeanFactoryInitialization** — создание всех не-lazy singleton'ов: конструктор → DI → init → прокси.
10. finishRefresh — старт `SmartLifecycle`-бинов (Kafka listener-контейнеры, планировщики, приём HTTP-соединений) и `ContextRefreshedEvent`.

**Что сказать на собесе / глубже**

Затем Spring Boot выполняет `ApplicationRunner/CommandLineRunner` и публикует `ApplicationReadyEvent` (readiness = ACCEPTING_TRAFFIC).

### 20. Состояние в singleton

**Коротко**

`TicketValidator` — singleton, и поле `errors` общее для всех потоков. Запросы разных пользователей перемешивают ошибки, возможна `ConcurrentModificationException`.

**На пальцах**

Один общий блокнот на всех кассиров. Один кассир стирает страницу, пока другой записывает. В итоге в чеке клиента оказываются чужие замечания.

**Как это работает**

1. Поток A очищает список и добавляет свои ошибки.
2. Поток B в это время делает `clear()` и добавляет свои.
3. A возвращает **ссылку на тот же список**, который сериализуется в JSON, пока B его модифицирует.
4. Итог: чужие ошибки или `ConcurrentModificationException`.

**Что сказать на собесе / глубже**

- Правило: бины-сервисы stateless.
- Состояние — в локальных переменных или возвращаемых объектах: `List<String> errors = new ArrayList<>();` внутри метода.
- Thread-safe поля допустимы только для настоящего общего состояния (кэш, счётчик) с правильной синхронизацией.

### 21. final-метод в CGLIB-прокси

**Коротко**

`final`-метод нельзя переопределить в подклассе-прокси, поэтому он выполняется на самом прокси, а не на настоящем бине. Транзакции нет, а обращение к внедрённым полям даёт **NullPointerException**.

**На пальцах**

Прокси — двойник сотрудника. Для обычных дел двойник передаёт работу настоящему сотруднику. Но «неизменяемое» дело (`final`) двойник выполняет сам, а у него пустые карманы — нужных инструментов нет.

**Как это работает**

1. CGLIB создаёт подкласс, который переопределяет методы и делегирует целевому бину. Настоящий объект и прокси — **два разных объекта**.
2. Конструктор не вызывается дважды: с Spring 4 экземпляр прокси создаётся через **Objenesis** без вызова конструктора.
3. `final`-метод нельзя переопределить → вызов идёт в код метода **на экземпляре прокси**, минуя interceptor.
4. Транзакции нет, и никакой ошибки при старте: максимум info/debug-сообщение в логе о том, что final-метод не может быть проксирован.
5. Поля прокси не инициализированы (Objenesis, DI делается в целевой бин) → обращение к внедрённому `repo` внутри final-метода даёт **NullPointerException**.

**Что сказать на собесе / глубже**

- Классическая загадка: «в тесте работает, в приложении NPE».
- Особенно актуально для Kotlin: классы и методы там final по умолчанию. Поэтому есть плагин `kotlin-spring`/allopen.

### 22. Стратегии по ключу

**Коротко**

Spring может внедрить список всех реализаций интерфейса. Из него строим map «код провайдера → реализация» и при старте проверяем, что все нужные провайдеры есть.

**На пальцах**

Как справочник: у каждого платёжного провайдера своя карточка с кодом. Реестр собирает все карточки в каталог, а при оплате достаёт нужную по коду.

**Как это работает**

```java
public interface PaymentProvider {
    String code();                       // "bepaid", "webpay", ...
    PaymentResult pay(PaymentRequest r);
}

@Component
class PaymentProviderRegistry {
    private final Map<String, PaymentProvider> byCode;
    PaymentProviderRegistry(List<PaymentProvider> providers, PaymentProperties props) {
        this.byCode = providers.stream()
                .collect(Collectors.toUnmodifiableMap(PaymentProvider::code, p -> p)); // дубликат кода → падение при старте
        Set<String> missing = new HashSet<>(props.enabled());
        missing.removeAll(byCode.keySet());
        if (!missing.isEmpty()) throw new IllegalStateException("Unknown providers: " + missing);
    }
    PaymentProvider get(String code) {
        PaymentProvider p = byCode.get(code);
        if (p == null) throw new UnsupportedPaymentProviderException(code);
        return p;
    }
}
```
1. Spring внедряет `List<PaymentProvider>` со всеми реализациями.
2. Реестр собирает map по `code()`. Дубликат кода → падение при старте.
3. Проверяется, что все включённые в настройках провайдеры есть.
4. `get` возвращает провайдера или бросает исключение.

**Что сказать на собесе / глубже**

- Можно внедрять `Map<String, PaymentProvider>` (ключ — имя бина), но явный `code()` надёжнее имени бина.
- Новый провайдер = новый `@Component`.
- Проверка при старте → fail fast вместо ошибки на первом платеже.

### 23. Lazy initialization

**Коротко**

При ленивой инициализации бины создаются при первом обращении. Старт быстрее, но ошибки конфигурации всплывают позже — на первом запросе.

**На пальцах**

Магазин не раскладывает товар заранее, а достаёт его со склада, когда пришёл первый покупатель. Открытие быстрее, но если товара нет, узнают об этом только покупатели.

**Как это работает**

1. Бины создаются при первом обращении.
2. Старт быстрее — удобно в dev/тестах, serverless.
3. Цена:
    - ошибки конфигурации (нет бина, кривое свойство) всплывают **на первом запросе в проде**, а не при деплое;
    - первый запрос медленный (создание бинов, иногда пулов соединений);
    - появляются прокси-обёртки.

**Что сказать на собесе / глубже**

`@Lazy` на точке внедрения уместен для разрыва цикла или для тяжёлой, редко используемой зависимости (например, клиент к LLM, который нужен в одном отчёте).

### 24. Actuator

**Коротко**

Liveness отвечает на вопрос «процесс жив?», при провале под перезапускают. Readiness — «готов принимать трафик?», при провале под убирают из балансировки без рестарта.

**На пальцах**

Liveness — «сотрудник в сознании?». Если нет — вызывают скорую (рестарт). Readiness — «сотрудник готов обслуживать?». Если он пока занят подготовкой, клиентов к нему просто не направляют.

**Как это работает**

- **Liveness**:
    - «процесс жив и не в безнадёжном состоянии»;
    - провал → Kubernetes **перезапускает** под;
    - внешние зависимости сюда **не включать**: упала БД → рестарт всех подов ничего не исправит и создаст лавину.
- **Readiness**:
    - «готов принимать трафик»;
    - провал → под убирают из балансировки, без рестарта;
    - сюда — то, без чего сервис бесполезен (своя БД, прогрев кэша);
    - но **не** необязательные внешние API (LLM, рекомендации) — для них деградация и circuit breaker.

**Что сказать на собесе / глубже**

- Spring Boot: `management.endpoint.health.probes.enabled=true` → `/actuator/health/liveness`, `/readiness`; группы через `management.endpoint.health.group.readiness.include=db,...`.
- Защита:
    - наружу только `health`/`info` (`management.endpoints.web.exposure.include`);
    - отдельный порт `management.server.port`, недоступный извне кластера;
    - Spring Security для остального;
    - `show-details=when_authorized`.
- Открытые `/env`, `/heapdump` — утечка секретов.

### 25. Graceful shutdown

**Коротко**

При остановке под должен перестать получать новые запросы, доделать текущие и корректно остановить консьюмеры. Для этого нужны пауза `preStop`, `server.shutdown=graceful` и достаточный `terminationGracePeriodSeconds`.

**На пальцах**

Магазин закрывается: сначала снимают вывеску «открыто» и ждут, пока уйдут последние покупатели, и только потом гасят свет. Если погасить свет сразу, часть покупателей останется без покупки.

**Как это работает**

1. SIGTERM → Kubernetes **одновременно** убирает под из Endpoints и шлёт сигнал. Поэтому нужен `preStop` с короткой паузой (`sleep 5–10`), чтобы балансировщики перестали слать трафик.
2. Spring Boot: `server.shutdown=graceful` — новые запросы не принимаются, текущие дорабатываются до `spring.lifecycle.timeout-per-shutdown-phase` (по умолчанию 30s).
3. Readiness переходит в `REFUSING_TRAFFIC`.
4. `SmartLifecycle`-бины останавливаются по фазам: Kafka listener-контейнеры дообрабатывают текущий poll и **коммитят офсеты** (`ConcurrentMessageListenerContainer` + `shutdownTimeout`).
5. Consumer покидает группу → ребаланс.
6. Пулы `@Async` — `awaitTermination`.

**Что сказать на собесе / глубже**

- `terminationGracePeriodSeconds` (по умолчанию 30) должен быть больше preStop + timeout фазы, иначе SIGKILL.
- Сообщения, обработанные, но не закоммиченные, придут повторно другому консьюмеру → **идемпотентная обработка** обязательна (блок 9).
