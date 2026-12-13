# Блок 8. Тестирование

> **Цель блока:** уверенно писать и обсуждать unit- и интеграционные тесты: JUnit 5, Mockito (и его ловушки), Spring test slices, Testcontainers; уметь тестировать конкурентность, Kafka, внешние HTTP-интеграции и объяснять стратегию тестирования сервиса.
>
> **Нужно для вакансий Novera:** все (JUnit 5 — в Java / AI Engineer, «тесты, CI/CD» — в AI Product Engineer), Java Backend Developer (CI в GitLab).
>
> **Время:** 60–75 минут. **Приоритет:** P1.
>
> **Привычка ответа:** *что произойдёт → почему → варианты → компромиссы.*

Обозначения: **[Открытый]**, **[Тест]**, **[Код]**, **[Баг]**, **[Дизайн]**, **[Дожим]**.

## Уровень 1 — база

### 1. [Открытый] Пирамида тестов
Что такое пирамида тестов? Чем unit-тест отличается от интеграционного и e2e? Почему в микросервисах часто говорят о «ромбе»/«трофее» — больше интеграционных тестов?

### 2. [Тест] Жизненный цикл JUnit 5
Какие утверждения верны?
- A) По умолчанию JUnit 5 создаёт новый экземпляр тестового класса для каждого тестового метода.
- B) `@BeforeAll` метод должен быть `static` (при lifecycle по умолчанию).
- C) Порядок выполнения тестовых методов гарантированно совпадает с порядком в файле.
- D) `@BeforeEach` выполняется перед каждым `@Test`, `@ParameterizedTest` и `@RepeatedTest` вызовом.
- E) `@Disabled` и `@Tag` — это одно и то же.

### 3. [Код] Параметризованный тест
Напишите параметризованный тест для `PriceCalculator.finalPrice(BigDecimal base, int discountPercent)`: (100, 0) → 100.00, (100, 10) → 90.00, (99.99, 15) → 84.99 (HALF_UP), отрицательная скидка → `IllegalArgumentException`.

### 4. [Код] Mockito: spy
```java
List<String> spy = Mockito.spy(new ArrayList<>());
Mockito.when(spy.get(0)).thenReturn("x");
System.out.println(spy.get(0));
```
Что произойдёт? Как правильно застаббить spy? Чем mock отличается от spy?

### 5. [Код] Матчеры
```java
when(tariffRepo.find(anyString(), 2026)).thenReturn(Optional.of(tariff));
```
Что не так? Как исправить?

### 6. [Код] ArgumentCaptor и verify
Сервис `BookingService.book(...)` должен отправить событие `SeatBooked` с правильным `seatId` и `orderId` в `EventPublisher`. Напишите тест с Mockito, проверяющий содержимое события. Почему злоупотреблять `verifyNoMoreInteractions` — плохо?

## Уровень 2 — middle

### 7. [Тест] Strict stubs
С `@ExtendWith(MockitoExtension.class)` тест упал с `UnnecessaryStubbingException`. Что это значит?
- A) Ошибка в Mockito, нужно понизить версию.
- B) В тесте есть стаб `when(...)`, который не был использован тестируемым кодом — тест, вероятно, проверяет не то, что задумано.
- C) Нужно добавить `lenient()` ко всем стабам.
- D) Мок создан, но не внедрён.

### 8. [Открытый] Spring test slices
Что поднимают `@SpringBootTest`, `@WebMvcTest`, `@DataJpaTest`, `@JsonTest`, `@RestClientTest`? Когда что использовать? Что заменило `@MockBean` в Spring Boot 3.4+?

### 9. [Код] @WebMvcTest
Напишите тест контроллера `POST /tickets`: валидный запрос → 201 и `Location`; невалидный (пустой `route`) → 400 с Problem Details. Сервисный слой замокан.

### 10. [Баг] Зелёный @DataJpaTest, красный прод
```java
@DataJpaTest
class TicketRepoTest {
    @Autowired TicketRepository repo;
    @Test void savesTicket() {
        repo.save(new Ticket(null, "MSQ-MOW", null));   // price NOT NULL в схеме прода
        assertThat(repo.findAll()).hasSize(1);
    }
}
```
Тест зелёный, а в проде — ошибка ограничения. Назовите минимум три причины, почему тест «врёт». Как исправить?

### 11. [Баг] @Transactional в тесте с реальным HTTP
```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Transactional
class BookingApiTest {
    @Autowired TestRestTemplate http;
    @Autowired SeatRepository seats;
    @Test void booksSeat() {
        seats.save(new Seat(7L, FREE));
        ResponseEntity<String> r = http.postForEntity("/seats/7/book", req, String.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
```
Сервер отвечает 404 «seat not found». Почему? И почему данные между тестами «протекают»?

### 12. [Открытый] Testcontainers
Зачем Testcontainers, если есть H2/embedded Kafka? Как подключить PostgreSQL-контейнер в Spring Boot 3.1+ (`@ServiceConnection`)? Как ускорить: singleton-контейнер, reuse? Что нужно в CI (GitLab) для запуска Docker?

### 13. [Открытый] Кэш контекста Spring
Почему набор из 300 интеграционных тестов выполняется 15 минут, хотя каждый тест быстрый? Как Spring кэширует контекст и что ломает кэш?

### 14. [Код] Тест на гонку при бронировании
Напишите интеграционный тест (PostgreSQL в Testcontainers), который доказывает, что при 20 одновременных попытках забронировать одно место ровно одна успешна. Как обеспечить, что потоки действительно стартуют одновременно?

### 15. [Код] Тест Kafka-консьюмера на идемпотентность
Как протестировать, что повторная доставка одного и того же сообщения не приводит к двойному зачислению? Почему `Thread.sleep(5000)` — плохая идея и чем заменить?

### 16. [Открытый] Время в тестах
Как тестировать логику «бронь истекает через 15 минут» без ожидания? Почему `LocalDateTime.now()` в коде мешает тестам?

### 17. [Код] WireMock: таймауты и ретраи
Как с WireMock проверить, что клиент к платёжному провайдеру: (а) ретраит 503 три раза с backoff, (б) не ретраит 400, (в) падает по таймауту за 2 с, если провайдер отвечает 10 с?

## Уровень 3 — глубина

### 18. [Баг] Тесты, которые ничего не проверяют
Найдите, почему каждый тест всегда зелёный:
```java
@Test void t1() {
    assertThat(service.calculate(order));                        // (1)
}
@Test void t2() {
    try { service.cancel(paidOrder); fail("expected exception"); }
    catch (Throwable e) { /* ok */ }                             // (2)
}
@Test void t3() {
    CompletableFuture.runAsync(() -> assertEquals(5, service.count())); // (3)
}
@Test void t4() {
    List<Ticket> result = service.findExpired();
    result.forEach(t -> assertThat(t.isExpired()).isTrue());     // (4)
}
```

### 19. [Открытый] Покрытие и mutation testing
Покрытие 90% — значит ли это, что тесты хорошие? Что такое mutation testing (PIT) и что он показывает?

### 20. [Открытый] Flaky-тесты
Назовите 6 частых причин нестабильных тестов и способы лечения.

### 21. [Открытый] Тестирование LLM-функций
Как тестировать сервис, который вызывает LLM (классификация обращений, извлечение полей из документа)? Что тестируется unit-тестами детерминированно, а что — eval-набором? (Подробно — блок 14.)

### 22. [Дизайн] Стратегия тестирования пайплайна
Пайплайн обработки билетов: Kafka-консьюмер → загрузка в S3 → хранимая процедура в БД → outbox → публикация события. Предложите стратегию: какие тесты на каком уровне, что мокать, что поднимать в контейнерах, какие сценарии сбоев обязательно покрыть.

### 23. [Дожим] «Как вы тестируете?»
«Что вы мокаете, а что нет?» → «Мок репозитория в сервисном тесте — нормально?» → «Тест на моках зелёный, а SQL-запрос с ошибкой — как поймать?» → «Как долго идёт ваш CI и что вы сделаете, если 40 минут?»

---

## Ответы и разбор {: .answers}

### 1. Пирамида
Много быстрых unit-тестов (логика в изоляции), меньше интеграционных (компонент + реальная БД/брокер/HTTP), мало e2e (вся система, медленные и хрупкие). В микросервисах значимая часть логики — это взаимодействие с БД, брокером, другими сервисами; unit-тесты на моках этого не проверяют → «трофей» (Kent C. Dodds) / «сота» (Spotify): основная масса — интеграционные тесты сервиса с реальной инфраструктурой в контейнерах, unit — для сложной доменной логики, контрактные — для API между сервисами, e2e — несколько ключевых сценариев.

### 2. Жизненный цикл
Верно: **A, B, D**. C — нет: порядок детерминированный, но не очевидный (`@TestMethodOrder` для явного порядка; тесты не должны зависеть от порядка). B — `static` не нужен при `@TestInstance(PER_CLASS)`. E — нет: `@Disabled` отключает, `@Tag` — для фильтрации при запуске (например, `slow`, `integration`).

### 3. Параметризованный тест
```java
class PriceCalculatorTest {
    private final PriceCalculator calc = new PriceCalculator();

    @ParameterizedTest(name = "{0} - {1}% = {2}")
    @CsvSource({ "100, 0, 100.00", "100, 10, 90.00", "99.99, 15, 84.99" })
    void finalPrice(BigDecimal base, int discount, BigDecimal expected) {
        assertThat(calc.finalPrice(base, discount)).isEqualByComparingTo(expected);
    }

    @Test
    void negativeDiscountRejected() {
        assertThatThrownBy(() -> calc.finalPrice(new BigDecimal("100"), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
```
`isEqualByComparingTo` — сравнение `BigDecimal` через `compareTo` (иначе `100` ≠ `100.00` по `equals`, блок 1). 99.99 × 0.85 = 84.9915 → 84.99 при HALF_UP. Для сложных аргументов — `@MethodSource`.

### 4. spy
`IndexOutOfBoundsException`: у spy `when(spy.get(0))` **вызывает реальный метод** `get(0)` на пустом списке ещё до стаббинга. Правильно: `doReturn("x").when(spy).get(0);`. Mock — пустышка, все методы возвращают значения по умолчанию (null, 0, пустые коллекции); spy — обёртка над реальным объектом, реальные методы вызываются, если не застаблены. Spy — признак кода, который трудно тестировать (частичная подмена), используйте редко.

### 5. Матчеры
`InvalidUseOfMatchersException`: если хотя бы один аргумент — матчер, **все** должны быть матчерами. Исправление: `when(tariffRepo.find(anyString(), eq(2026)))`. Причина: матчеры регистрируются в стеке Mockito в порядке вызова и сопоставляются с аргументами по позиции; «сырое» значение не регистрируется.

### 6. ArgumentCaptor
```java
@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
    @Mock SeatRepository seats;
    @Mock EventPublisher publisher;
    @InjectMocks BookingService service;
    @Captor ArgumentCaptor<SeatBooked> eventCaptor;

    @Test
    void publishesSeatBooked() {
        when(seats.tryBook(7L, 42L)).thenReturn(1);
        service.book(7L, 42L);
        verify(publisher).publish(eventCaptor.capture());
        assertThat(eventCaptor.getValue())
                .extracting(SeatBooked::seatId, SeatBooked::orderId)
                .containsExactly(7L, 42L);
    }
}
```
`verifyNoMoreInteractions` везде делает тесты хрупкими: любое безобидное изменение реализации (логирование через мок, дополнительный вызов чтения) ломает десятки тестов. Проверяйте значимые взаимодействия (команды/побочные эффекты), а не каждый вызов.

### 7. Strict stubs
Ответ: **B**. `MockitoExtension` по умолчанию использует строгий режим: неиспользованный стаб означает лишний код в тесте или что тест идёт не по той ветке (например, аргументы не совпали и метод вернул `null`). Исправить тест; `lenient()` — точечно и осознанно (общий setup для нескольких тестов).

### 8. Test slices
- `@SpringBootTest` — весь контекст (опционально с реальным сервером `RANDOM_PORT`), медленно, для интеграционных тестов.
- `@WebMvcTest(Controller.class)` — только MVC-слой: контроллеры, `@ControllerAdvice`, фильтры, конвертеры, Jackson, Spring Security; сервисы — моки; `MockMvc`.
- `@DataJpaTest` — JPA: сущности, репозитории, `TestEntityManager`, транзакция с откатом после каждого теста; по умолчанию подменяет DataSource на встроенную БД.
- `@JsonTest` — сериализация/десериализация (`JacksonTester`).
- `@RestClientTest` — HTTP-клиенты с `MockRestServiceServer`.
`@MockBean`/`@SpyBean` объявлены устаревшими в Spring Boot 3.4 — замена `@MockitoBean`/`@MockitoSpyBean` из Spring Framework 6.2 (`org.springframework.test.context.bean.override.mockito`).

### 9. @WebMvcTest
```java
@WebMvcTest(TicketController.class)
class TicketControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean TicketService service;

    @Test
    void createsTicket() throws Exception {
        when(service.create(any())).thenReturn(new TicketResponse(15L, "MSQ-MOW"));
        mvc.perform(post("/tickets").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"route":"MSQ-MOW","price":100.00}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/tickets/15")))
                .andExpect(jsonPath("$.id").value(15));
    }

    @Test
    void rejectsBlankRoute() throws Exception {
        mvc.perform(post("/tickets").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"route":"","price":100.00}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("route"));
        verifyNoInteractions(service);
    }
}
```
Если подключён Spring Security — запросы нужно аутентифицировать (`with(user(...))`, `with(csrf())`) или тест получит 401/403.

### 10. Зелёный @DataJpaTest
1. **Нет flush:** `save` с IDENTITY выполнит INSERT сразу, но с SEQUENCE INSERT отложен до flush, а тест откатывается без flush → ограничения БД вообще не проверялись. Нужен `saveAndFlush`/`em.flush()`.
2. **Другая БД и схема:** встроенная H2 + схема из `ddl-auto=create-drop` по сущностям (где у `price` нет `nullable = false`), а не реальные миграции Flyway/Liquibase с `NOT NULL`. Диалект H2 ≠ PostgreSQL (другие типы, `ON CONFLICT`, jsonb, блокировки).
3. **Транзакция теста скрывает проблемы:** lazy-загрузка работает (сессия открыта), первый уровень кэша возвращает тот же объект без запроса к БД.
Исправление: Testcontainers PostgreSQL + `@AutoConfigureTestDatabase(replace = NONE)` (или `@ServiceConnection`), Flyway-миграции в тестах, `ddl-auto=validate`, явный flush/clear перед проверками (`em.flush(); em.clear();`), отдельные тесты без транзакции для проверки границ.

### 11. @Transactional с RANDOM_PORT
Тестовая транзакция живёт в потоке теста; HTTP-запрос обрабатывает **другой поток** сервера со своей транзакцией и своим соединением. `seats.save` не закоммичен (откатится в конце теста) → сервер его не видит (READ COMMITTED) → 404. А изменения, которые сделал сервер, **закоммичены** в его собственной транзакции и не откатываются после теста → «протекают» в следующие тесты. Исправление: без `@Transactional` на таких тестах; подготовка данных с коммитом (`TransactionTemplate`/репозиторий без внешней транзакции) и очистка (`@Sql` с truncate, `@AfterEach`), или уникальные данные на тест.

### 12. Testcontainers
H2/embedded брокеры — другая реализация: другие SQL-диалекты, нет pgvector/jsonb/`SKIP LOCKED`-нюансов, другое поведение изоляции, embedded Kafka ≠ реальный кластер. Testcontainers поднимает **тот же** образ, что в проде.
```java
@SpringBootTest
@Testcontainers
class IntegrationTest {
    @Container @ServiceConnection
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:17-alpine");
    @Container @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.8.0");
}
```
`@ServiceConnection` (Boot 3.1+) сам прописывает URL/логин в контекст (раньше — `@DynamicPropertySource`). Для MinIO/S3 — `MinIOContainer` или LocalStack + `@DynamicPropertySource`. Ускорение: **singleton-контейнеры** — статические контейнеры в общем базовом классе, стартуют один раз на JVM (и не ломают кэш контекста); `testcontainers.reuse.enable=true` + `.withReuse(true)` для локальной разработки (не в CI); Boot 3.1+ — контейнеры можно объявлять бинами в `@TestConfiguration`. CI: GitLab runner с Docker (docker executor + сервис `docker:dind` и `DOCKER_HOST`, или проброс сокета), либо Testcontainers Cloud.

### 13. Кэш контекста
Spring кэширует ApplicationContext по ключу конфигурации теста (классы конфигурации, профили, свойства, `@MockitoBean`-набор, инициализаторы и т.д.). Одинаковая конфигурация → контекст переиспользуется. Ломают кэш: разные наборы `@MockitoBean` в разных классах (каждая комбинация — новый контекст), разные `@TestPropertySource`/профили, `@DirtiesContext` (контекст выбрасывается). 300 тестов × 30 новых контекстов × 20 с = много минут; плюс старые контексты держат пулы соединений и Kafka-консьюмеры (лимит кэша — 32 по умолчанию). Лечение: общий базовый класс с единым набором моков и контейнеров, минимум `@DirtiesContext`, slices там, где нужен только слой; логирование `org.springframework.test.context.cache=DEBUG` показывает hit/miss.

### 14. Тест на гонку
```java
@Test
void onlyOneBookingWins() throws Exception {
    long seatId = createFreeSeat();
    int threads = 20;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch ready = new CountDownLatch(threads);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<Boolean>> results = new ArrayList<>();
    for (int i = 0; i < threads; i++) {
        long orderId = i;
        results.add(pool.submit(() -> {
            ready.countDown();
            start.await();                     // все стартуют одновременно
            try { bookingService.book(seatId, orderId); return true; }
            catch (SeatTakenException e) { return false; }
        }));
    }
    ready.await();
    start.countDown();
    int success = 0;
    for (Future<Boolean> f : results) if (f.get(10, TimeUnit.SECONDS)) success++;   // get() пробросит неожиданные исключения
    pool.shutdown();
    assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
    assertThat(success).isEqualTo(1);
    assertThat(seatRepo.findById(seatId).orElseThrow().getStatus()).isEqualTo(BOOKED);
}
```
Ключевое: тест **без** `@Transactional` (каждый поток — своя транзакция), реальный PostgreSQL, пул соединений ≥ числа потоков, два латча для одновременного старта, результаты через `Future.get` (не `ArrayList` из потоков — блок 2!), проверка состояния БД. Проверьте, что тест **падает** на наивной реализации (check-then-act) — иначе он ничего не доказывает. Можно повторять `@RepeatedTest(20)`.

### 15. Тест идемпотентности консьюмера
Поднять Kafka и PostgreSQL в Testcontainers; отправить **одно и то же** сообщение (тот же `eventId`) дважды (и ещё вариант — параллельно в два консьюмера/потока, вызывая обработчик напрямую); дождаться обработки и проверить, что баланс увеличился один раз и в `processed_event` одна запись.
Ожидание: `Thread.sleep` либо слишком короткий (flaky), либо слишком длинный (медленный CI). Использовать **Awaitility**:
```java
await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(200))
       .untilAsserted(() -> assertThat(accountRepo.balance(acc)).isEqualByComparingTo("100.00"));
```
Для проверки «ничего не произошло повторно» — дождаться обработки второго сообщения по наблюдаемому признаку (офсет группы закоммичен, лог/метрика «duplicate skipped»), а затем проверить отсутствие эффекта; или `during(...)` в Awaitility.

### 16. Время
Внедрять `java.time.Clock` (бин `Clock.systemUTC()`), в коде — `LocalDateTime.now(clock)`/`Instant.now(clock)`; в тесте — `Clock.fixed(...)` или изменяемый тестовый clock, который можно «сдвинуть» на 16 минут. `now()` без Clock делает результат зависимым от реального времени (тесты падают в полночь/при смене часового пояса CI, требуют `sleep`). Для БД-логики (`now()` в SQL) — передавать время параметром или тестировать с контролируемыми данными. Планировщики — вызывать метод джобы напрямую.

### 17. WireMock
```java
// (а) 503 два раза, затем 200 — сценарий
stubFor(post("/charge").inScenario("retry").whenScenarioStateIs(STARTED)
        .willReturn(aResponse().withStatus(503)).willSetStateTo("second"));
stubFor(post("/charge").inScenario("retry").whenScenarioStateIs("second")
        .willReturn(aResponse().withStatus(503)).willSetStateTo("third"));
stubFor(post("/charge").inScenario("retry").whenScenarioStateIs("third")
        .willReturn(okJson("{\"status\":\"OK\"}")));
client.charge(req);
verify(3, postRequestedFor(urlEqualTo("/charge"))
        .withHeader("Idempotency-Key", equalTo(req.idempotencyKey())));
// (б) 400 — один вызов
stubFor(post("/charge").willReturn(aResponse().withStatus(400)));
assertThatThrownBy(() -> client.charge(req)).isInstanceOf(PaymentRejectedException.class);
verify(1, postRequestedFor(urlEqualTo("/charge")));
// (в) таймаут
stubFor(post("/charge").willReturn(okJson("{}").withFixedDelay(10_000)));
assertTimeoutPreemptively(Duration.ofSeconds(4), () ->
        assertThatThrownBy(() -> client.charge(req)).hasRootCauseInstanceOf(SocketTimeoutException.class));
```
(В (в) учитывайте, что ретраи по таймауту умножат время — проверяйте общую длительность.) Также полезны `withFault(Fault.CONNECTION_RESET_BY_PEER)` и проверка заголовка идемпотентности при повторах. В Boot — `@EnableWireMock` (wiremock-spring-boot) или WireMock-контейнер.

### 18. Пустые тесты
1. AssertJ `assertThat(x)` без условия — ничего не проверяет (с Mockito-подобным линтером/ErrorProne ловится).
2. `catch (Throwable)` ловит и `AssertionError` от `fail(...)` → тест зелёный, даже если исключения не было. Использовать `assertThrows`/`assertThatThrownBy`.
3. Проверка в другом потоке: тест завершается до выполнения, а `AssertionError` в `runAsync` уходит в future и теряется (блок 2!). Нужно `.join()` или Awaitility.
4. Пустой список → `forEach` не выполнит ни одной проверки. Сначала `assertThat(result).isNotEmpty()` / `allMatch`/`hasSize`.
Вывод: убедитесь, что тест может **упасть** (сломайте код — тест должен покраснеть).

### 19. Покрытие и mutation testing
Покрытие показывает, какие строки **выполнялись**, а не что проверялось: тест без assert даёт 100%. Mutation testing (PIT/Pitest) вносит в байткод мелкие изменения (инвертирует условие, `<` на `<=`, убирает вызов, возвращает null) и запускает тесты: если тесты не упали — мутант «выжил» → эта логика фактически не проверена. Mutation score — честнее метрика качества; дорогое по времени, запускают на изменённых модулях/ночью.

### 20. Flaky-тесты
1. Время и `sleep` → Clock, Awaitility. 2. Порядок тестов и общее состояние (статические поля, данные в БД) → изоляция, очистка, уникальные данные. 3. Асинхронность (Kafka, `@Async`) без ожидания условия → Awaitility. 4. Гонки в самом коде → это реальный баг, не тест (чинить код). 5. Порты/сеть/внешние сервисы → случайные порты, контейнеры, WireMock вместо реальных API. 6. Недетерминированный порядок (`HashMap`, `SELECT` без `ORDER BY`) → явная сортировка или `containsExactlyInAnyOrder`. 7. Ресурсы CI (медленные раннеры, таймауты) → разумные таймауты. Процесс: карантин и тикет, а не бесконечный «перезапуск пайплайна».

### 21. Тестирование LLM-функций
Детерминированно (unit/integration): построение промпта (шаблон, подстановка контекста, усечение по токенам), парсинг и **валидация** structured output (JSON Schema, неверный JSON → ретрай/ошибка), маршрутизация tool calls, обработка ошибок провайдера (429, таймаут, обрыв стрима) — LLM-клиент замокан или WireMock с записанными ответами. Качество модели — **eval-набор**: размеченные примеры (вход → ожидаемые поля/класс), метрики (accuracy/F1 для классификации, exact match полей, для RAG — faithfulness/relevance, LLM-as-judge с калибровкой), запуск в CI при изменении промпта/модели с порогом регрессии; temperature = 0 снижает, но не устраняет недетерминизм. Плюс тесты безопасности: prompt injection кейсы. Подробно — блок 14.

### 22. Стратегия для пайплайна
- **Unit:** разбор и валидация входящих сообщений (форматы, граничные случаи), маппинг, логика ретраев/классификации ошибок (retryable vs DLT), формирование S3-ключей (детерминированность).
- **Интеграционные (Testcontainers: Kafka, PostgreSQL, MinIO):** счастливый путь end-to-end внутри сервиса: сообщение → объект в MinIO → запись в БД через хранимую процедуру (её тоже тестируем — миграции применяются в контейнер) → строка в outbox → relay публикует событие в выходной топик (читаем тестовым консьюмером).
- **Сценарии сбоев (обязательно):** дубль сообщения → один билет; падение после загрузки в S3 до БД → повтор не создаёт второй объект/билет; ошибка БД → офсет не закоммичен, сообщение повторяется; «ядовитое» сообщение → DLT после N попыток, остальные сообщения партиции продолжают обрабатываться; недоступность MinIO (остановить контейнер/Toxiproxy) → ретраи и восстановление; ребаланс (два консьюмера) → без дублей; relay упал после публикации до отметки → повторная публикация, downstream дедуплицирует.
- **Контрактные:** схема выходного события (Avro/JSON Schema + Schema Registry совместимость).
- **Хранимые процедуры:** тесты на уровне БД (pgTAP или JUnit + контейнер) — их логика тоже код.
- Нагрузочный тест на лаг консьюмера (опционально).

### 23. «Как вы тестируете?»
Мокаю то, что за границей сервиса и неконтролируемо (внешние HTTP API — WireMock, LLM-провайдеры), и тяжёлые зависимости в unit-тестах доменной логики. Не мокаю свою БД и брокер в интеграционных тестах — их поведение (SQL, транзакции, ограничения) и есть то, что ломается. Мок репозитория в сервисном unit-тесте нормален для проверки бизнес-ветвлений, но **не** доказывает, что запрос верный — это проверяет интеграционный тест репозитория с реальным PostgreSQL. CI 40 минут: распараллелить (Gradle/Maven forks, параллельные job'ы GitLab), исправить кэш контекста и singleton-контейнеры, кэшировать зависимости и Docker-образы, запускать медленные suite по тегам (полный — на merge request в main/ночью), убрать `sleep`, выкинуть дублирующие e2e.
