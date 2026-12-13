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

## Уровень 1 — база

### 1. [Открытый] DI и способы внедрения
Что такое IoC и DI? Сравните внедрение через конструктор, сеттер и поле. Почему конструктор — рекомендуемый способ? Нужна ли аннотация `@Autowired` на единственном конструкторе?

### 2. [Тест] Скоупы бинов
Какие утверждения верны?
- A) Скоуп по умолчанию — singleton: один экземпляр на ApplicationContext.
- B) Singleton-бин в Spring автоматически потокобезопасен.
- C) Для prototype-бина Spring не вызывает destroy-колбэки.
- D) Скоупы `request` и `session` доступны только в web-контексте.
- E) Singleton в Spring — это то же самое, что паттерн Singleton (один на JVM).

### 3. [Код] @Configuration vs @Component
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
Сравните. Что такое relaxed binding? Как провалидировать конфигурацию при старте? Что лучше для группы настроек клиента внешнего API (url, timeout, retries)?

### 7. [Тест] Приоритет источников свойств
Свойство `app.timeout` задано: в `application.yml` = 1s, в `application-prod.yml` = 2s, в переменной окружения `APP_TIMEOUT` = 3s, в аргументе командной строки `--app.timeout=4s`. Профиль `prod` активен. Какое значение получит приложение? А если убрать аргумент командной строки?

## Уровень 2 — middle

### 8. [Баг] Prototype внутри singleton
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
Чем отличаются? Какой использует Spring Boot по умолчанию? Что нельзя проксировать каждым способом? Что вернёт `bean.getClass()` для бина с `@Transactional`?

### 10. [Код] Self-invocation с @Cacheable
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
Термины: aspect, advice, pointcut, join point, weaving. Напишите `@Around`-аспект, который логирует время выполнения методов с аннотацией `@Timed`. Как задаётся порядок аспектов и почему порядок `@Retryable` относительно `@Transactional` критичен?

### 12. [Код] Циклическая зависимость
```java
@Service class OrderService { OrderService(PaymentService p) {} }
@Service class PaymentService { PaymentService(OrderService o) {} }
```
Что будет при старте? А если внедрение через поля — в Spring Boot 2.5 и в 2.6+? Как правильно решать?

### 13. [Открытый] Автоконфигурация
Что входит в `@SpringBootApplication`? Как Spring Boot находит автоконфигурации (Boot 2.7+/3.x)? Как работают `@ConditionalOnClass`, `@ConditionalOnMissingBean`, `@ConditionalOnProperty`? Как узнать, почему автоконфигурация применилась или нет?

### 14. [Дизайн] Свой starter
В компании 10 сервисов, и каждый копирует одинаковую настройку: аудит-логирование запросов, общий `ObjectMapper`, клиент к внутреннему сервису авторизации. Спроектируйте `company-platform-starter`: структура модулей, классы, условия, как сервис может переопределить бин.

### 15. [Открытый] BeanPostProcessor vs BeanFactoryPostProcessor
Чем отличаются и на каком этапе работают? Приведите примеры из самого Spring. Почему `@Bean`-метод, возвращающий `BeanFactoryPostProcessor`, рекомендуют делать `static`?

### 16. [Баг] @PostConstruct + @Transactional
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
Какие утверждения верны?
- A) `@EventListener` по умолчанию выполняется синхронно, в том же потоке и в той же транзакции, что и `publishEvent`.
- B) Исключение в `@EventListener` не влияет на код, опубликовавший событие.
- C) `@TransactionalEventListener` по умолчанию срабатывает в фазе `AFTER_COMMIT`.
- D) Если `publishEvent` вызван вне транзакции, `@TransactionalEventListener` всё равно выполнится.
- E) Отправка сообщения в Kafka из `@TransactionalEventListener(AFTER_COMMIT)` гарантирует, что сообщение не потеряется.

### 18. [Открытый] @Async
Что нужно, чтобы `@Async` заработал? На каком executor он выполняется в Spring Boot? Что происходит с исключением в `@Async void`-методе и в методе, возвращающем `CompletableFuture`? Какие ловушки (self-invocation, транзакции, `ThreadLocal`/MDC/SecurityContext)?

## Уровень 3 — глубина

### 19. [Открытый] Что происходит в refresh()
Опишите старт ApplicationContext по шагам: от чтения определений бинов до готовности приложения. Где выполняются `BeanFactoryPostProcessor`, создание singleton-бинов, `SmartLifecycle`, `ApplicationReadyEvent`?

### 20. [Баг] Состояние в singleton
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
«Как Spring проксирует класс без интерфейса?» → «Вызывается ли конструктор класса дважды?» → «Что будет, если `@Transactional`-метод объявлен `final`?» → «А если в этом final-методе используется внедрённое поле?»

### 22. [Дизайн] Стратегии по ключу
Сервис оплаты поддерживает провайдеров `bepaid`, `webpay`, `stripe`, выбор — по полю заказа. Как реализовать выбор реализации без `if/switch` по строкам и чтобы новый провайдер добавлялся одним классом? Как проверить при старте, что все провайдеры из конфигурации существуют?

### 23. [Открытый] Lazy initialization
Что даёт `spring.main.lazy-initialization=true`? Чем вы за это платите? Когда `@Lazy` на точке внедрения — хорошая идея?

### 24. [Открытый] Actuator и health
Чем отличаются liveness и readiness probe? Что должно и не должно входить в readiness (например, БД, Kafka, внешний LLM API)? Как защитить actuator-эндпоинты?

### 25. [Дизайн] Graceful shutdown
Под в Kubernetes получает SIGTERM. Что должно произойти, чтобы не потерять HTTP-запросы и сообщения Kafka в обработке? Какие настройки Spring Boot и Kubernetes за это отвечают?

---

## Ответы и разбор {: .answers}

### 1. DI
IoC — контейнер управляет созданием и связыванием объектов; DI — зависимости передаются объекту извне. Конструктор: зависимости обязательны и `final` (неизменяемость, безопасная публикация), объект нельзя создать в невалидном состоянии, легко тестировать без Spring (`new Service(mock)`), циклические зависимости видны сразу, много параметров — сигнал «класс делает слишком много». Поле: скрытые зависимости, рефлексия, нельзя `final`, тест без контекста неудобен. Сеттер — для опциональных зависимостей. С Spring 4.3 `@Autowired` на **единственном** конструкторе не нужен.

### 2. Скоупы
Верно: **A, C, D**. B — нет: singleton означает «один экземпляр», а не «потокобезопасный»; его разделяют все потоки запросов, поэтому он должен быть stateless (задача 20). E — нет: один на контекст (в JVM может быть несколько контекстов, и можно объявить два бина одного класса). C: Spring создаёт prototype и «забывает» о нём — освобождение ресурсов на клиенте.

### 3. @Configuration
С `@Configuration` — **один и тот же** `Clock`. Класс конфигурации проксируется CGLIB, вызов `clock()` перехватывается и возвращает бин из контекста. С `@Component` или `proxyBeanMethods = false` (lite mode) `clock()` — обычный Java-вызов: `ServiceA` и `ServiceB` получат **новые** объекты, не являющиеся бинами (без BPP, AOP, lifecycle). Правильный стиль для lite-режима — зависимости через параметры: `@Bean ServiceA serviceA(Clock clock)`. Boot использует `proxyBeanMethods = false`: быстрее старт, меньше памяти, совместимость с GraalVM native image (нет генерации CGLIB-подклассов в рантайме).

### 4. Два бина одного типа
`NoUniqueBeanDefinitionException: expected single matching bean but found 2`. Варианты:
1. `@Primary` на одном — реализация по умолчанию.
2. `@Qualifier("smsSender")` в точке внедрения — явный выбор.
3. Имя параметра совпадает с именем бина (`NotificationSender emailSender`) — работает (fallback по имени), но хрупко при рефакторинге.
4. `List<NotificationSender>` / `Map<String, NotificationSender>` — все реализации (рассылка по всем каналам, стратегии по ключу — задача 22).
5. `@ConditionalOnProperty`/`@Profile` — в контексте всегда только одна реализация (например, SMS-заглушка в dev).
`ObjectProvider<NotificationSender>` — ленивое/опциональное получение.

### 5. Жизненный цикл
Старт: `1 ctor → 2 inject → 3 aware → 4 postConstruct → 5 afterPropertiesSet`. Остановка: `6 preDestroy → 7 destroy`.
Полная цепочка: создание (конструктор) → внедрение зависимостей → `*Aware`-колбэки → `BeanPostProcessor.postProcessBeforeInitialization` (здесь `CommonAnnotationBeanPostProcessor` вызывает `@PostConstruct`) → `InitializingBean.afterPropertiesSet` → `init-method` → `postProcessAfterInitialization` — **здесь** `AbstractAutoProxyCreator` оборачивает бин в AOP-прокси (`@Transactional`, `@Async`, `@Cacheable`). Значит, в `@PostConstruct` прокси ещё нет и вы работаете с «голым» объектом (задача 16). При остановке: `@PreDestroy` → `DisposableBean.destroy` → `destroy-method`.

### 6. @Value vs @ConfigurationProperties
`@Value("${api.timeout:5s}")` — точечно, поддерживает SpEL, но нет типобезопасной группы, валидации, метаданных для IDE, сложно с вложенными структурами. `@ConfigurationProperties(prefix = "clients.fares")` на record/классе: типизированная группа, relaxed binding (`timeout-ms`, `timeoutMs`, `TIMEOUT_MS` в env → одно свойство), конвертация `Duration`/`DataSize`, `@Validated` + `@NotNull/@Min` — приложение **не стартует** с невалидным конфигом (fail fast). Для клиента внешнего API — однозначно `@ConfigurationProperties` (record + конструкторный биндинг, `@EnableConfigurationProperties`/`@ConfigurationPropertiesScan`).

### 7. Приоритет свойств
С аргументом — **4s**; без него — **3s**. Порядок (сверху важнее): аргументы командной строки → `SPRING_APPLICATION_JSON` → системные свойства Java (`-D`) → переменные окружения → `application-{profile}` вне jar → `application-{profile}` внутри jar → `application` вне jar → внутри jar → `@PropertySource` → значения по умолчанию. Профильный файл перекрывает базовый, а env перекрывает оба — так в Kubernetes конфиг переопределяется через env/ConfigMap.

### 8. Prototype в singleton
Prototype создаётся **один раз** — в момент внедрения в singleton `ReportService`. Все запросы делят один `ReportBuilder` → строки отчётов копятся и перемешиваются между пользователями + гонки на `ArrayList`. Исправления:
1. `ObjectProvider<ReportBuilder> provider` → `provider.getObject()` на каждый вызов (рекомендуется).
2. `@Lookup` метод (Spring переопределит его через CGLIB).
3. `@Scope(value = "prototype", proxyMode = ScopedProxyMode.TARGET_CLASS)` — осторожно: **каждый вызов метода** на прокси создаёт новый экземпляр, `add` и `render` попадут в разные объекты!
И честный 4-й: `ReportBuilder` — не бин, а `new ReportBuilder()` внутри метода.

### 9. Прокси
- JDK dynamic proxy: реализует **интерфейсы** бина; проксируются только методы интерфейса; инжектировать по классу реализации нельзя (`BeanNotOfRequiredTypeException`).
- CGLIB: генерирует **подкласс**; нельзя проксировать `final` класс (ошибка при старте) и `final`/`private`/`static` методы (тихо не перехватываются).
- Spring Boot 2.0+ по умолчанию `spring.aop.proxy-target-class=true` → CGLIB даже при наличии интерфейса.
- `getClass()` → `TicketService$$SpringCGLIB$$0` (Spring 6; раньше `$$EnhancerBySpringCGLIB$$`). Реальный класс: `AopUtils.getTargetClass(bean)`.
- В обоих случаях перехватываются только вызовы **через прокси** (снаружи), не `this.method()`.

### 10. Self-invocation с @Cacheable
`DB lookup MSQ-MOW` напечатается **дважды** (на каждый вызов `getTariffs`) — кэш не работает. `this::getTariff` вызывает метод у самого объекта, минуя прокси, где живёт `CacheInterceptor`. Исправления:
1. Вынести кэшируемый метод в **отдельный бин** (`TariffLookup`) — лучший вариант, чистая архитектура.
2. Самовнедрение `@Lazy @Autowired TariffService self;` / `ObjectProvider<TariffService>` и вызов `self.getTariff()` — работает, но «пахнет» и скрывает проблему.
3. `AopContext.currentProxy()` + `@EnableAspectJAutoProxy(exposeProxy = true)` — привязка к Spring API в бизнес-коде.
4. AspectJ compile/load-time weaving (`mode = AdviceMode.ASPECTJ`) — перехватывает и внутренние вызовы, но усложняет сборку.
То же самое для `@Transactional`, `@Async`, `@Retryable`, `@PreAuthorize` — см. блок 5.

### 11. AOP
Aspect — модуль сквозной логики; advice — код (`@Before`, `@AfterReturning`, `@AfterThrowing`, `@After`, `@Around`); pointcut — выражение, выбирающее точки; join point — точка выполнения (в Spring AOP — только вызов метода бина); weaving — связывание (в Spring — в рантайме через прокси).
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
(Если аннотация в другом пакете — полное имя в pointcut.) Порядок — `@Order`/`Ordered`: меньшее значение = внешний слой. `@Retryable` должен быть **снаружи** `@Transactional`: каждая попытка — новая транзакция. Если ретрай внутри транзакции, повтор идёт в той же (уже помеченной rollback-only или с устаревшим снимком/persistence context) транзакции и бессмысленен — особенно для `OptimisticLockException`.

### 12. Циклическая зависимость
Конструкторный цикл → `BeanCurrentlyInCreationException` (Spring не может создать ни один объект первым). С полями до Boot 2.5 Spring решал цикл через «ранние ссылки» (кэш singleton-фабрик третьего уровня — бин отдаётся до завершения инициализации). С **Spring Boot 2.6** циклы запрещены по умолчанию (`spring.main.allow-circular-references=false`) — старт падает с описанием цикла. Правильно: пересмотреть дизайн — выделить третий сервис с общей логикой, развернуть зависимость через события (`ApplicationEventPublisher`), интерфейс-колбэк. `@Lazy` на параметре конструктора (внедрит ленивый прокси) — костыль, но работает.

### 13. Автоконфигурация
`@SpringBootApplication` = `@SpringBootConfiguration` (`@Configuration`) + `@EnableAutoConfiguration` + `@ComponentScan` (пакет класса и вложенные). `@EnableAutoConfiguration` через `AutoConfigurationImportSelector` читает список классов из `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` во всех jar'ах (Boot 2.7+; в Boot 3 регистрация автоконфигураций через `spring.factories` удалена). Классы помечены `@AutoConfiguration` и условиями:
- `@ConditionalOnClass(DataSource.class)` — класс есть в classpath (зависимость подключена);
- `@ConditionalOnMissingBean` — создать бин, только если пользователь не объявил свой → **back-off**: ваш бин побеждает;
- `@ConditionalOnProperty(prefix="app.audit", name="enabled", havingValue="true", matchIfMissing=true)`.
Диагностика: запуск с `--debug` (Conditions Evaluation Report: positive/negative matches), `/actuator/conditions`, `spring.autoconfigure.exclude` или `@SpringBootApplication(exclude = ...)` для отключения.

### 14. Свой starter
- Модули: `company-platform-autoconfigure` (код и условия) + `company-platform-starter` (пустой pom, тянет autoconfigure и нужные зависимости). Для небольших — один модуль.
- `@AutoConfiguration` классы: `AuditAutoConfiguration` (`@ConditionalOnWebApplication`, регистрирует фильтр), `JacksonCustomizerAutoConfiguration` (лучше `Jackson2ObjectMapperBuilderCustomizer`, чем свой `ObjectMapper`, чтобы не сломать Boot-настройку), `AuthClientAutoConfiguration` с `@ConfigurationProperties("company.auth")`.
- Каждый бин — `@ConditionalOnMissingBean` (сервис может переопределить), фичи — `@ConditionalOnProperty(... matchIfMissing = true)` для отключения; порядок — `@AutoConfiguration(after = JacksonAutoConfiguration.class)`.
- Регистрация в `META-INF/spring/...AutoConfiguration.imports`; `spring-boot-configuration-processor` для метаданных свойств; тесты через `ApplicationContextRunner` (проверка условий без полного старта).

### 15. BPP vs BFPP
- `BeanFactoryPostProcessor` работает с **определениями** бинов (BeanDefinition) до создания любых бинов: `PropertySourcesPlaceholderConfigurer` (подставляет `${...}`), `ConfigurationClassPostProcessor` (разбирает `@Configuration`, `@ComponentScan`, `@Import` — это `BeanDefinitionRegistryPostProcessor`).
- `BeanPostProcessor` работает с **экземплярами** после создания: `AutowiredAnnotationBeanPostProcessor` (`@Autowired`, `@Value`), `CommonAnnotationBeanPostProcessor` (`@PostConstruct`), `AbstractAutoProxyCreator` (AOP-прокси).
- `static @Bean` для BFPP: иначе для вызова метода Spring должен рано создать экземпляр конфигурационного класса — до того, как отработают BPP → в этой конфигурации не будут работать `@Autowired`/`@Value`, и Spring пишет предупреждение.

### 16. @PostConstruct + @Transactional
Две причины сразу: (1) `@PostConstruct` вызывается **до** создания прокси (в `postProcessBeforeInitialization`), (2) `loadAll()` — self-invocation через `this`. Транзакции и сессии нет → lazy-коллекция падает. Правильно: прогрев по `ApplicationReadyEvent` (или `ApplicationRunner`/`SmartLifecycle`) в **отдельном бине**, который вызывает `cacheWarmer.loadAll()` через прокси. Плюс сам запрос лучше писать с `JOIN FETCH`/`@EntityGraph`, а не трогать lazy-коллекции в цикле (N+1, блок 5).

### 17. События
Верно: **A, C**.
- B — неверно: listener синхронный, исключение пролетит в `publishEvent` и может откатить транзакцию публикующего.
- D — неверно: без активной транзакции событие **молча отбрасывается**, если не указан `fallbackExecution = true`.
- E — неверно: после коммита приложение может упасть до отправки, или Kafka недоступна → событие потеряно (БД закоммичена, сообщения нет). Гарантию даёт **transactional outbox** (запись события в той же транзакции + отдельный relay/Debezium, блок 9). Ещё ловушка: в `AFTER_COMMIT` транзакция уже завершена — запись в БД из listener'а требует `@Transactional(propagation = REQUIRES_NEW)`.

### 18. @Async
Нужно: `@EnableAsync`, вызов через прокси (не `this`), public-метод, возврат `void` или `Future`/`CompletableFuture`. Executor: Spring Boot автоконфигурирует `ThreadPoolTaskExecutor` (`applicationTaskExecutor`, `spring.task.execution.pool.*`; по умолчанию core 8 и **неограниченная очередь**), при `spring.threads.virtual.enabled=true` — виртуальные потоки. Без Boot — `SimpleAsyncTaskExecutor` (новый поток на задачу). Исключения: в `void` → `AsyncUncaughtExceptionHandler` (по умолчанию только лог); в `CompletableFuture` → future завершается исключением, его надо обработать. Ловушки: транзакция вызывающего **не** распространяется на async-метод (другой поток — свой `ThreadLocal`); MDC/SecurityContext теряются (`TaskDecorator`, `DelegatingSecurityContextAsyncTaskExecutor`); при остановке задачи в очереди теряются.

### 19. refresh()
`AbstractApplicationContext.refresh()`: prepareRefresh (окружение, property sources) → obtainFreshBeanFactory (загрузка определений) → prepareBeanFactory → **invokeBeanFactoryPostProcessors** (`ConfigurationClassPostProcessor` сканирует компоненты, обрабатывает `@Configuration`, автоконфигурации и условия) → registerBeanPostProcessors → initMessageSource, initApplicationEventMulticaster → onRefresh (в Boot — создание встроенного Tomcat) → registerListeners → **finishBeanFactoryInitialization** (создание всех не-lazy singleton'ов: конструктор → DI → init → прокси) → finishRefresh (старт `SmartLifecycle`-бинов: Kafka listener-контейнеры, планировщики, приём HTTP-соединений; `ContextRefreshedEvent`). Затем Spring Boot выполняет `ApplicationRunner/CommandLineRunner` и публикует `ApplicationReadyEvent` (readiness = ACCEPTING_TRAFFIC).

### 20. Состояние в singleton
`TicketValidator` — singleton, поле `errors` разделяют все потоки: поток A очищает список и добавляет свои ошибки, поток B в это время делает `clear()` и добавляет свои → A возвращает **ссылку на тот же список**, который сериализуется в JSON, пока B его модифицирует → чужие ошибки или `ConcurrentModificationException`. Правило: бины-сервисы stateless; состояние — в локальных переменных или возвращаемых объектах: `List<String> errors = new ArrayList<>();` внутри метода. Thread-safe поля допустимы только для настоящего общего состояния (кэш, счётчик) с правильной синхронизацией.

### 21. final-метод в CGLIB-прокси
- CGLIB создаёт подкласс, переопределяющий методы и делегирующий целевому бину (настоящий объект и прокси — **два разных объекта**).
- Конструктор не вызывается дважды: с Spring 4 экземпляр прокси создаётся через **Objenesis** без вызова конструктора.
- `final`-метод нельзя переопределить → вызов идёт в код метода **на экземпляре прокси**, минуя interceptor → транзакции нет, никакой ошибки при старте (максимум info/debug-сообщение в логе о том, что final-метод не может быть проксирован).
- Поля прокси не инициализированы (Objenesis, DI делается в целевой бин) → обращение к внедрённому `repo` внутри final-метода даёт **NullPointerException**. Классическая загадка «в тесте работает, в приложении NPE». Особенно актуально для Kotlin: классы и методы final по умолчанию (поэтому есть плагин `kotlin-spring`/allopen).

### 22. Стратегии по ключу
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
Можно внедрять `Map<String, PaymentProvider>` (ключ — имя бина), но явный `code()` надёжнее имени бина. Новый провайдер = новый `@Component`. Проверка при старте → fail fast вместо ошибки на первом платеже.

### 23. Lazy initialization
Бины создаются при первом обращении: быстрее старт (удобно в dev/тестах, serverless). Цена: ошибки конфигурации (нет бина, кривое свойство) всплывают **на первом запросе в проде**, а не при деплое; первый запрос медленный (создание бинов, иногда пулов соединений); прокси-обёртки. `@Lazy` на точке внедрения уместен для разрыва цикла или для тяжёлой редко используемой зависимости (например, клиент к LLM, который нужен в одном отчёте).

### 24. Actuator
- **Liveness** — «процесс жив и не в безнадёжном состоянии»; провал → Kubernetes **перезапускает** под. Внешние зависимости сюда **не включать**: упала БД → рестарт всех подов ничего не исправит и создаст лавину.
- **Readiness** — «готов принимать трафик»; провал → под убирают из балансировки, без рестарта. Сюда — то, без чего сервис бесполезен (своя БД; прогрев кэша), но **не** необязательные внешние API (LLM, рекомендации) — для них деградация и circuit breaker.
- Spring Boot: `management.endpoint.health.probes.enabled=true` → `/actuator/health/liveness`, `/readiness`; группы через `management.endpoint.health.group.readiness.include=db,...`.
- Защита: наружу только `health`/`info` (`management.endpoints.web.exposure.include`), отдельный порт `management.server.port`, недоступный извне кластера, Spring Security для остального; `show-details=when_authorized`. Открытые `/env`, `/heapdump` — утечка секретов.

### 25. Graceful shutdown
Последовательность: SIGTERM → Kubernetes **одновременно** убирает под из Endpoints и шлёт сигнал — поэтому нужен `preStop` с короткой паузой (`sleep 5–10`), чтобы балансировщики перестали слать трафик. Spring Boot: `server.shutdown=graceful` — новые запросы не принимаются, текущие дорабатываются до `spring.lifecycle.timeout-per-shutdown-phase` (по умолчанию 30s); readiness переходит в `REFUSING_TRAFFIC`. `SmartLifecycle`-бины останавливаются по фазам: Kafka listener-контейнеры дообрабатывают текущий poll и **коммитят офсеты** (`ConcurrentMessageListenerContainer` + `shutdownTimeout`), consumer покидает группу → ребаланс. Пулы `@Async` — `awaitTermination`. `terminationGracePeriodSeconds` (по умолчанию 30) должен быть больше preStop + timeout фазы, иначе SIGKILL. Сообщения, обработанные, но не закоммиченные, придут повторно другому консьюмеру → **идемпотентная обработка** обязательна (блок 9).
