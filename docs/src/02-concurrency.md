# Блок 2. Многопоточность

> **Цель блока:** понимать Java Memory Model (видимость, атомарность, happens-before), уверенно работать с executors, `CompletableFuture`, блокировками, конкурентными коллекциями и виртуальными потоками — и замечать типичные гонки в коде.
>
> **Нужно для вакансий Novera:** Java Backend Developer, Java / AI Engineer (параллельные вызовы LLM/API), Java + React Developer (WebFlux vs потоки), AI Product Engineer (параллельные интеграции).
>
> **Время:** 80–90 минут. **Приоритет:** P1.
>
> **Слабое место из мок-интервью:** небезопасный `ArrayList` в `ExecutorService`, отсутствие `awaitTermination`, обработка исключений в `CompletableFuture`. Задачи 5, 6, 12, 13 — обязательны.
>
> **Привычка ответа:** *что произойдёт → почему → варианты → компромиссы.*

Обозначения: **[Открытый]**, **[Тест]**, **[Код]**, **[Баг]**, **[Дизайн]**, **[Дожим]**.

## Уровень 1 — база

### 1. [Код] run() vs start()
```java
Thread t = new Thread(() ->
        System.out.println("in " + Thread.currentThread().getName()), "worker");
t.run();
t.start();
t.join();
t.start(); // (*)
```
Что выведется? Что будет в строке `(*)`?

### 2. [Код] volatile-счётчик
```java
class Counter {
    private volatile int value;
    void inc() { value++; }
    int get() { return value; }
}
// два потока по 1_000_000 раз вызывают inc(), затем join обоих
```
Сколько будет в `get()`? Почему `volatile` не помог? Три способа исправить.

### 3. [Открытый] synchronized
На каком объекте берётся монитор у `synchronized void a()`, `static synchronized void b()`, `synchronized (this)`? Что такое реентерабельность и зачем она нужна? Блокируют ли друг друга `a()` и `b()`?

### 4. [Тест] happens-before
Какие пары **гарантируют** happens-before?
- A) Запись в `volatile`-поле → последующее чтение того же поля другим потоком.
- B) `unlock` монитора → последующий `lock` **того же** монитора.
- C) `unlock` монитора A → `lock` монитора B.
- D) Действия до `thread.start()` → действия в запущенном потоке.
- E) Действия потока → успешный возврат из `thread.join()` в другом потоке.
- F) Запись в обычное поле → чтение его же через `Thread.sleep(100)` в другом потоке.

### 5. [Баг] Результаты из пула (слабое место)
```java
List<Integer> results = new ArrayList<>();
ExecutorService pool = Executors.newFixedThreadPool(8);
for (int i = 0; i < 100_000; i++) {
    int n = i;
    pool.submit(() -> results.add(n * n));
}
pool.shutdown();
System.out.println(results.size());
```
Найдите **все** проблемы. Что напечатается? Почему в логах может не быть ни одного исключения, хотя внутри `ArrayList` они были? Предложите 3 исправления и выберите лучшее.

### 6. [Код] submit vs execute: куда деваются исключения
```java
ExecutorService ex = Executors.newSingleThreadExecutor();
ex.submit(() -> { throw new RuntimeException("lost"); });
ex.execute(() -> { throw new RuntimeException("visible"); });
ex.shutdown();
```
Что появится в консоли? Почему?

### 7. [Открытый] Корректное завершение пула
Чем отличаются `shutdown()`, `shutdownNow()`, `awaitTermination()`? Напишите правильный шаблон остановки пула при остановке приложения. Что делает `shutdownNow` с уже выполняющимися задачами?

## Уровень 2 — middle

### 8. [Баг] Double-checked locking
```java
class Config {
    private static Config instance;
    private final Map<String, String> props;
    private Config() { props = loadFromDisk(); }
    static Config get() {
        if (instance == null) {
            synchronized (Config.class) {
                if (instance == null) instance = new Config();
            }
        }
        return instance;
    }
}
```
Что не так с точки зрения JMM? Спасает ли здесь то, что `props` — `final`? Как исправить (2 способа)?

### 9. [Открытый] CAS, Atomic*, LongAdder
Как работает `AtomicInteger.incrementAndGet()`? Что такое проблема ABA и когда она реально важна? Когда `LongAdder` лучше `AtomicLong` и чем он платит?

### 10. [Баг] check-then-act на ConcurrentHashMap
```java
ConcurrentHashMap<String, Integer> counts = new ConcurrentHashMap<>();
ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();

void hit(String user) {
    Integer c = counts.get(user);
    counts.put(user, c == null ? 1 : c + 1);
}
Session session(String user) {
    if (!sessions.containsKey(user)) sessions.put(user, new Session(user)); // дорогой конструктор
    return sessions.get(user);
}
```
«Это же ConcurrentHashMap, он потокобезопасный!» — почему код всё равно с гонками? Исправьте. Какие ограничения у функции в `computeIfAbsent`?

### 11. [Тест] ThreadPoolExecutor
`new ThreadPoolExecutor(4, 16, 60, SECONDS, new LinkedBlockingQueue<>())`. Пришло 1000 задач одновременно. Сколько будет потоков?
- A) 16 — пул вырастет до максимума.
- B) 4 — остальные задачи встанут в неограниченную очередь.
- C) 1000 — по потоку на задачу.
- D) Будет `RejectedExecutionException`.

Дожим: в каком порядке TPE выбирает «создать поток / поставить в очередь / отклонить»? Чем опасны `Executors.newFixedThreadPool` и `newCachedThreadPool`? Что такое `CallerRunsPolicy`?

### 12. [Код] Исключения в CompletableFuture (слабое место)
```java
CompletableFuture<Integer> cf = CompletableFuture
        .supplyAsync(() -> 10)
        .thenApply(x -> x / 0)
        .thenApply(x -> { System.out.println("step2"); return x + 1; })
        .exceptionally(ex -> {
            System.out.println("ex: " + ex.getClass().getSimpleName());
            return -1;
        })
        .whenComplete((v, ex) -> System.out.println("done " + v + " " + ex));
System.out.println(cf.join());
```
Что напечатается и в каком порядке? Напечатается ли `step2`? Какой класс исключения увидит `exceptionally`?

### 13. [Код] get vs join, whenComplete не «лечит»
```java
CompletableFuture<Integer> f = CompletableFuture
        .supplyAsync(() -> 1)
        .thenApply(x -> { if (x == 1) throw new IllegalArgumentException("bad"); return x; })
        .whenComplete((v, ex) -> System.out.println("wc " + v + " " + ex));
try { f.get(); } catch (ExecutionException e) { System.out.println("get: " + e.getCause()); }
try { f.join(); } catch (CompletionException e) { System.out.println("join: " + e.getCause()); }
```
Что выведется? Чем различаются `exceptionally`, `handle`, `whenComplete`? Что будет, если вообще никто не вызовет `join/get` у упавшего future?

### 14. [Открытый] Где выполняются стадии CompletableFuture
В каком потоке выполнится `thenApply` — а `thenApplyAsync` без executor? Почему опасно делать блокирующие HTTP/JDBC-вызовы в `supplyAsync(() -> ...)` без второго аргумента? Как задать таймаут на стадию (Java 9+)?

### 15. [Дизайн] Параллельный вызов трёх сервисов
Для экрана заказа нужно параллельно получить: пользователя (200 мс), тарифы (300 мс), рекомендации от LLM (до 5 с, необязательны). Общий SLA — 1 с. Напишите код на `CompletableFuture`: обязательные данные должны быть, рекомендации — если успели, иначе пустой список.

### 16. [Открытый] ReentrantLock vs synchronized
Что даёт `ReentrantLock`, чего нет у `synchronized`? Почему `unlock()` обязательно в `finally`? Что такое fair lock и почему по умолчанию он выключен? Когда `ReadWriteLock`/`StampedLock`?

### 17. [Баг] Дедлок при переводе
```java
void transfer(Account from, Account to, long amount) {
    synchronized (from) {
        synchronized (to) {
            from.withdraw(amount);
            to.deposit(amount);
        }
    }
}
```
Как получить дедлок? 4 условия Коффмана. Два способа исправить. Как обнаружить дедлок в проде?

### 18. [Открытый] wait/notify
Почему `wait()` вызывают в цикле `while`, а не в `if`? Почему `wait/notify` можно вызывать только под монитором? `notify` vs `notifyAll`? Что используют вместо этого в современном коде?

### 19. [Баг] ThreadLocal в пуле
```java
private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();
void handle(Request r) {
    CURRENT_TENANT.set(r.tenantId());
    process(r);   // где-то глубоко читает CURRENT_TENANT.get()
}
```
Что пойдёт не так в Tomcat-пуле потоков? Как это связано с `MDC` в логах? Что с этим кодом будет при переходе на `CompletableFuture.supplyAsync` и на виртуальные потоки?

### 20. [Баг] Обработка InterruptedException
```java
while (running) {
    try {
        Task t = queue.take();
        process(t);
    } catch (InterruptedException e) {
        log.warn("interrupted", e);
    }
}
```
Что не так? Как правильно?

## Уровень 3 — глубина

### 21. [Открытый] Виртуальные потоки
Как устроены виртуальные потоки (Java 21)? Что такое carrier thread, mount/unmount, pinning? Почему их не нужно пулить? Как ограничить нагрузку на БД, если виртуальных потоков 10 000, а пул соединений 20? Что изменилось с pinning в Java 24? Есть ли смысл в Java 17-проекте?

### 22. [Тест] Синхронизаторы
Сопоставьте задачу и инструмент: `CountDownLatch`, `CyclicBarrier`, `Semaphore`, `Phaser`.
1. Не более 10 одновременных вызовов внешнего API.
2. Главный поток ждёт, пока 5 воркеров прогреют кэш (один раз).
3. N потоков симуляции синхронизируются после каждого шага, многократно.
4. Динамическое число участников, многофазная обработка.

### 23. [Баг] SimpleDateFormat
```java
private static final SimpleDateFormat FMT = new SimpleDateFormat("yyyy-MM-dd");
String format(Date d) { return FMT.format(d); }
```
Почему в многопоточном сервисе это даёт «чужие» даты или `NumberFormatException`? Как правильно?

### 24. [Код] Parallel stream с побочным эффектом
```java
List<Integer> out = new ArrayList<>();
IntStream.range(0, 10_000).parallel().forEach(out::add);
System.out.println(out.size());
List<Integer> ok = IntStream.range(0, 10_000).parallel().boxed().toList();
System.out.println(ok.size() + " " + ok.get(0));
```
Что выведется? Где выполняется параллельный стрим и почему блокирующий IO в нём — плохая идея?

### 25. [Дизайн] Массовая обработка с лимитом
Нужно обработать 10 000 билетов: для каждого вызвать внешний API (≈ 300 мс, лимит провайдера — 50 запросов/с и не более 20 одновременных), собрать результаты, неуспешные — в повторную обработку. Опишите решение: пул/семафор/rate limiter, таймауты, обработка ошибок, где хранить прогресс, что будет при рестарте приложения посередине.

### 26. [Дожим] Счётчик просмотров
«Нужно считать просмотры объявлений в сервисе» → «synchronized-метод?» → «а под 20k RPS?» → «у нас 6 инстансов» → «а если Redis упал?» → «нужна точность до единицы для биллинга?» Проведите рассуждение от одного JVM до кластера.

---

## Ответы и разбор {: .answers}

### 1. run() vs start()
`in main`, затем `in worker`, затем **`IllegalThreadStateException`** в `(*)`. `run()` — обычный вызов метода в текущем потоке. `start()` создаёт поток ОС и вызывает `run()` в нём. Поток нельзя запустить повторно (состояние уже `TERMINATED`, допустим переход только из `NEW`).
Состояния: `NEW → RUNNABLE ↔ BLOCKED/WAITING/TIMED_WAITING → TERMINATED`. `BLOCKED` — ждёт монитор; `WAITING` — `wait()/join()/park()`.

### 2. volatile-счётчик
Результат **меньше 2 000 000** (недетерминированно). `value++` — три операции: read → add → write. Два потока читают одно значение, оба пишут +1 → один инкремент потерян (это и есть *lost update* в миниатюре). `volatile` даёт **видимость** и запрет переупорядочивания, но не атомарность составной операции.
Исправления: `AtomicInteger.incrementAndGet()` (CAS); `synchronized` на `inc/get`; `LongAdder` при высокой конкуренции. (В БД аналог — атомарный `UPDATE ... SET v = v + 1`, блок 6.)

### 3. synchronized
- `synchronized void a()` — монитор `this`.
- `static synchronized void b()` — монитор `Config.class` (объект `Class`).
- `a()` и `b()` **не блокируют** друг друга — разные мониторы. Частая ошибка — считать, что static-метод защищает instance-данные.
- Реентерабельность: поток, держащий монитор, может войти повторно (счётчик входов). Без неё вызов одного `synchronized`-метода из другого дедлочил бы сам себя, как и вызов `super.method()`.
- Выход из блока (включая исключение) освобождает монитор и создаёт happens-before для следующего захвата.

### 4. happens-before
Верно: **A, B, D, E**. C — разные мониторы не связаны. F — `sleep` не создаёт никаких гарантий; код «работает» случайно (или вечно не видит изменения после JIT-оптимизаций вроде выноса чтения из цикла). Дополнительно: запуск/завершение, `final`-поля после корректного конструктора, операции `java.util.concurrent` (например, `put` в `BlockingQueue` → `take`; `submit` → начало задачи; завершение задачи → `Future.get()`).

### 5. Результаты из пула
Проблем как минимум четыре:
1. **`ArrayList` не потокобезопасен:** параллельный `add` теряет элементы (`size++` не атомарен, два потока пишут в один слот) и может бросить `ArrayIndexOutOfBoundsException` при одновременном росте массива.
2. **`shutdown()` не ждёт:** он лишь запрещает новые задачи. `println` выполняется сразу → печатается случайное число, обычно сильно меньше 100 000 (в прогоне: 6 700 / 28 851 / 81 646, и даже после ожидания — ~92–99 тысяч из-за п.1).
3. **Исключения проглочены:** `submit` оборачивает задачу в `FutureTask`, исключение сохраняется внутри `Future` и всплывёт только при `get()`. Future мы выбросили → AIOOBE «исчезли».
4. Нет видимости: даже без гонок чтение `results` из main без happens-before (без `awaitTermination`/`get`) не гарантирует, что мы увидим записи.

Исправления:
- (лучшее) задачи **возвращают** значения, а собирает один поток: `List<Future<Integer>> fs = pool.invokeAll(tasks)` → `f.get()` (получаем и результаты, и исключения), либо `CompletableFuture.supplyAsync(..., pool)` + `allOf` + `join`.
- Потокобезопасная коллекция (`ConcurrentLinkedQueue`, `Collections.synchronizedList`) + `shutdown()` + `awaitTermination(timeout)` с проверкой возвращаемого boolean.
- Для чисто вычислительной задачи — `IntStream.range(...).parallel().map(...).boxed().toList()`.

**Сильный ответ** проговаривает все четыре пункта, а не только «нужен synchronizedList».

### 6. submit vs execute
В консоли будет только стек-трейс **`visible`** (`Exception in thread "pool-1-thread-1" ...`). `execute` запускает `Runnable` напрямую → исключение уходит в `UncaughtExceptionHandler` потока (поток пула умирает и заменяется новым). `submit` оборачивает в `FutureTask`, который ловит `Throwable` и сохраняет в Future → без `get()` ошибка теряется. Практика: всегда обрабатывать Future или логировать внутри задачи; можно переопределить `ThreadPoolExecutor.afterExecute`.

### 7. Остановка пула
- `shutdown()` — новые задачи не принимаются, очередь дорабатывается; не блокирует.
- `shutdownNow()` — не принимает новые, **возвращает** невыполненные задачи из очереди, всем рабочим потокам делает `interrupt()`. Задача остановится, только если реагирует на прерывание (блокирующие вызовы, проверка `isInterrupted`).
- `awaitTermination(t)` — блокирует до завершения или таймаута, возвращает boolean.
```java
pool.shutdown();
try {
    if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
        List<Runnable> dropped = pool.shutdownNow();
        log.warn("Dropped {} tasks", dropped.size());
        if (!pool.awaitTermination(10, TimeUnit.SECONDS)) log.error("Pool did not terminate");
    }
} catch (InterruptedException e) {
    pool.shutdownNow();
    Thread.currentThread().interrupt();
}
```
В Spring это делает `ThreadPoolTaskExecutor` (`setWaitForTasksToCompleteOnShutdown`, `setAwaitTerminationSeconds`) при graceful shutdown. Java 19+: `ExecutorService` — `AutoCloseable` (`close()` = shutdown + ожидание).

### 8. Double-checked locking
`instance = new Config()` — это: выделить память → выполнить конструктор → записать ссылку. Без `volatile` JIT/CPU могут переупорядочить запись ссылки до завершения конструктора; другой поток на первой (несинхронизированной) проверке увидит `instance != null` и прочитает недоинициализированный объект.
`final`-поле частично спасает: по JMM (семантика freeze) любой поток, получивший ссылку на объект, увидит корректные значения его `final`-полей **и всё, что через них достижимо** на момент конца конструктора. Поэтому именно этот класс формально безопасен — но это хрупко: стоит добавить одно не-final поле, и гарантия для него пропадает. Есть и тонкость: в коде два «гоночных» чтения `instance` (в `if` и в `return`), JMM допускает, что первое увидит объект, а второе — `null` (лечится чтением в локальную переменную). Правильно:
1. `private static volatile Config instance;` (Java 5+).
2. Holder idiom: `private static class Holder { static final Config I = new Config(); }` — ленивость и потокобезопасность гарантирует инициализация класса JVM. Либо `enum`-синглтон. В Spring — просто singleton-бин.

### 9. CAS и атомики
`incrementAndGet` — цикл: прочитать значение, вычислить новое, `compareAndSet(old, new)` (инструкция `LOCK CMPXCHG` на x86); если кто-то успел изменить — повторить. Неблокирующий, но под сильной конкуренцией много неудачных попыток и «пинг-понг» кэш-линии.
**ABA:** значение было A, стало B, снова A — CAS считает, что ничего не менялось. Для счётчика неважно; важно для lock-free структур со ссылками (узел удалили и переиспользовали). Решение: `AtomicStampedReference` (версия рядом со ссылкой) — та же идея, что `@Version` в БД.
**LongAdder:** набор ячеек (`Cell[]`), потоки инкрементируют разные ячейки, `sum()` складывает. Почти без конфликтов при записи. Платит памятью и тем, что `sum()` — не атомарный снимок (подходит для метрик, не для «выдать уникальный номер»).

### 10. check-then-act на CHM
Каждая отдельная операция CHM атомарна, но **пара** `get` + `put` — нет: два потока читают `c = 5`, оба пишут 6 → потерянный инкремент. `containsKey` + `put`: два потока создадут две сессии, одна перезапишет другую, разные потоки получат разные объекты. Это тот же *check-then-act*, что и в идемпотентности консьюмеров (блок 9) — лечится атомарной операцией, а не «проверкой перед вставкой».
```java
counts.merge(user, 1, Integer::sum);
Session s = sessions.computeIfAbsent(user, Session::new);
```
Ограничения `computeIfAbsent`: функция выполняется под блокировкой корзины — должна быть **короткой**, без IO и **не модифицировать ту же map** (в Java 9+ при рекурсивной модификации — `IllegalStateException: Recursive update`, в Java 8 мог быть бесконечный цикл). Если вернула `null` — запись не создаётся. Для дорогой загрузки — кэш с асинхронной загрузкой (Caffeine) или `computeIfAbsent(k, x -> new FutureTask/CompletableFuture)`.

### 11. ThreadPoolExecutor
Ответ: **B — 4 потока**. Алгоритм `execute`: (1) потоков < core → создать новый; (2) иначе `queue.offer()`; (3) очередь отказала (заполнена) → создать поток, пока < max; (4) иначе → `RejectedExecutionHandler`. С неограниченной `LinkedBlockingQueue` `offer` никогда не отказывает → max не достигается никогда, очередь растёт до OOM.
- `newFixedThreadPool(n)` — неограниченная очередь (риск OOM при медленном потребителе).
- `newCachedThreadPool()` — `SynchronousQueue` и max = `Integer.MAX_VALUE` → тысячи потоков при всплеске.
- Политики: `AbortPolicy` (по умолчанию, исключение), `CallerRunsPolicy` (задачу выполняет вызывающий поток → естественный backpressure), `DiscardPolicy`, `DiscardOldestPolicy`.
Хорошая практика: ограниченная очередь + осмысленная политика + метрики пула (Micrometer `ExecutorServiceMetrics`).

### 12. Исключения в CompletableFuture
Вывод:
```
ex: CompletionException
done -1 null
-1
```
`step2` **не печатается**: стадия, получившая исключение, пропускает свою функцию и передаёт исключение дальше по цепочке до первого обработчика (`exceptionally/handle/whenComplete`). `exceptionally` получает **`CompletionException`**, обёртку над `ArithmeticException` (исключения из стадий оборачиваются; даже исключение, брошенное прямо в `supplyAsync`, приходит в обработчик обёрнутым). Поэтому в обработчике разворачивайте: `Throwable cause = ex instanceof CompletionException ? ex.getCause() : ex;`. После `exceptionally` future нормальный со значением −1, поэтому `whenComplete` видит `v = -1, ex = null`.

### 13. get vs join
```
wc null java.util.concurrent.CompletionException: java.lang.IllegalArgumentException: bad
get: java.lang.IllegalArgumentException: bad
join: java.lang.IllegalArgumentException: bad
```
- `get()` — checked `ExecutionException` (+ `InterruptedException`), причина в `getCause()`.
- `join()` — unchecked `CompletionException`.
- `whenComplete` — **наблюдает**, но не меняет результат: future остаётся упавшим.
- `exceptionally(fn)` — восстановление только при ошибке; `handle((v, ex) -> ...)` — всегда, может заменить и значение, и ошибку; `whenComplete` — побочный эффект (логирование). Java 12+: `exceptionallyCompose`.
- Если никто не вызвал `join/get` и нет обработчика — исключение **тихо теряется** (нет аналога uncaught handler). Поэтому в конце цепочки «fire-and-forget» всегда ставьте логирующий `whenComplete`/`exceptionally`.

### 14. Потоки стадий
- `thenApply`: если предыдущая стадия уже завершена — в **вызывающем** потоке (том, кто вызвал `thenApply`); если ещё нет — в потоке, который её завершит. Недетерминированно.
- `thenApplyAsync(fn)` без executor и `supplyAsync(supplier)` — в `ForkJoinPool.commonPool()` (размер = ядра − 1). Блокирующие IO-вызовы занимают его потоки → голодание всех, кто его использует (parallel streams, другие CF). Поэтому для IO — свой executor: `supplyAsync(() -> call(), ioPool)`.
- Таймауты Java 9+: `orTimeout(1, SECONDS)` (завершит `TimeoutException`), `completeOnTimeout(default, 1, SECONDS)`. Важно: таймаут **не отменяет** реальную работу (HTTP-запрос продолжится) — нужен ещё таймаут в самом клиенте.

### 15. Параллельный вызов трёх сервисов
```java
CompletableFuture<User> userF = CompletableFuture.supplyAsync(() -> userClient.get(id), ioPool)
        .orTimeout(800, TimeUnit.MILLISECONDS);
CompletableFuture<List<Fare>> faresF = CompletableFuture.supplyAsync(() -> fareClient.get(id), ioPool)
        .orTimeout(800, TimeUnit.MILLISECONDS);
CompletableFuture<List<Rec>> recsF = CompletableFuture.supplyAsync(() -> llm.recommend(id), ioPool)
        .completeOnTimeout(List.of(), 700, TimeUnit.MILLISECONDS)
        .exceptionally(ex -> { log.warn("recs failed", ex); return List.of(); });

OrderScreen screen = CompletableFuture.allOf(userF, faresF, recsF)
        .thenApply(v -> new OrderScreen(userF.join(), faresF.join(), recsF.join()))
        .join(); // обязательный сбой → CompletionException → 5xx/деградация выше
```
Ключевое: необязательная зависимость деградирует до дефолта, обязательная — падает быстро; общий бюджет < SLA; IO в отдельном пуле; HTTP-клиент с собственными connect/read таймаутами, чтобы «брошенные» запросы не копились. Дожим: `allOf` ждёт **все** — если `userF` упал сразу, `allOf` всё равно ждёт остальные (кроме исключения); можно добавить fail-fast через `anyOf` с упавшими.

### 16. ReentrantLock
Даёт: `tryLock()` и `tryLock(timeout)` (избежать дедлока), `lockInterruptibly()`, несколько `Condition` на один лок, fair-режим, диагностику (`getQueueLength`). `synchronized` освобождается автоматически, `Lock` — нет: исключение без `finally { lock.unlock(); }` оставит лок навсегда. Fair-лок выдаёт доступ в порядке очереди, но резко снижает пропускную способность (нет «барж»-захвата, больше переключений контекста) — по умолчанию unfair. `ReadWriteLock` — много читателей/редкие писатели (осторожно: write starvation, накладные расходы выше `synchronized` при коротких секциях); `StampedLock` — оптимистичное чтение без блокировки (`tryOptimisticRead` + `validate`), не реентерабельный.

### 17. Дедлок
Поток 1: `transfer(A, B)` берёт A, ждёт B; поток 2: `transfer(B, A)` берёт B, ждёт A. Условия Коффмана: взаимное исключение, удержание с ожиданием, отсутствие вытеснения, циклическое ожидание. Лечим, разрушая цикл:
1. **Упорядочивание блокировок:** всегда брать сначала лок с меньшим `id` (в БД то же самое — обновлять строки в порядке id, иначе Postgres поймает `deadlock detected`).
2. `tryLock` с таймаутом и откатом/повтором.
Обнаружение: `jstack <pid>` / thread dump показывает `Found one Java-level deadlock`; `ThreadMXBean.findDeadlockedThreads()`; в Spring Boot — `/actuator/threaddump`.

### 18. wait/notify
- `while`: **spurious wakeup** (JVM вправе разбудить без notify) и, главное, к моменту пробуждения условие мог «съесть» другой поток. Проверяем условие после каждого пробуждения.
- Под монитором: иначе `IllegalMonitorStateException`; монитор защищает само условие от гонки «проверил → пока засыпал, пришёл notify → вечный сон» (lost wakeup). `wait()` атомарно отпускает монитор и засыпает.
- `notify` будит один произвольный поток (может разбудить «не того» → зависание), `notifyAll` — всех, безопаснее.
- Сейчас: `BlockingQueue`, `Condition` из `Lock`, `CountDownLatch`, `CompletableFuture`.

### 19. ThreadLocal в пуле
Потоки Tomcat переиспользуются: без `remove()` следующий запрос в этом потоке увидит **tenant предыдущего** → утечка данных между клиентами (security-инцидент) + утечка памяти (значение живёт, пока жив поток; при редеплое в контейнере — утечка ClassLoader). Правильно: `try { set(); process(); } finally { CURRENT_TENANT.remove(); }` или фильтр, который это делает. `MDC` (SLF4J) — тот же ThreadLocal: если не чистить, `traceId` «прилипает» к чужим логам. При `supplyAsync` значение **не переносится** в другой поток — его надо явно передать (или `TaskDecorator`, context-propagation Micrometer). Виртуальные потоки поддерживают ThreadLocal, но их миллионы → дорогие значения в ThreadLocal умножаются; Java 21+ предлагает `ScopedValue` (preview).

### 20. InterruptedException
Проглатывание прерывания: `take()` при прерывании сбрасывает флаг и бросает исключение; мы логируем и продолжаем цикл → поток **невозможно остановить** через `shutdownNow()`/`interrupt()`, graceful shutdown зависает. Правильно:
```java
} catch (InterruptedException e) {
    Thread.currentThread().interrupt(); // восстановить флаг
    break;                              // или return — выйти из цикла
}
```
Правило: либо пробросить `InterruptedException` выше, либо восстановить флаг.

### 21. Виртуальные потоки
- Виртуальный поток — объект в куче со стеком-продолжением (continuation). Его исполняют **carrier**-потоки (платформенные, `ForkJoinPool` размером ≈ числу ядер). При блокирующей операции (сокет, `LockSupport.park`, `sleep`, `BlockingQueue`) JDK **размонтирует** виртуальный поток: стек копируется в кучу, carrier свободен для других. По готовности — монтируется обратно (возможно на другой carrier).
- **Pinning** (Java 21–23): внутри `synchronized` или native-кадра размонтирование невозможно → блокировка держит carrier. При малом числе carrier — деградация до «пула на 8 потоков» и даже дедлоки. Диагностика: `-Djdk.tracePinnedThreads`, JFR `jdk.VirtualThreadPinned`. Лечение — `ReentrantLock` вместо `synchronized` вокруг IO. **Java 24 (JEP 491)** убрал pinning для `synchronized` (остался для native/FFM).
- Пулить не нужно: создание дешёвое (сотни байт), пул смысла не имеет — `Executors.newVirtualThreadPerTaskExecutor()`.
- Ограничение ресурсов: виртуальные потоки не делают БД быстрее; 10 000 потоков выстроятся в очередь за 20 соединениями HikariCP (`connectionTimeout`!). Лимит — `Semaphore`, bulkhead, rate limiter.
- Для CPU-bound задач выигрыша нет. В Spring Boot 3.2+ — `spring.threads.virtual.enabled=true` (Tomcat, `@Async`, планировщики).
- **Java 17:** виртуальных потоков нет (появились как preview в 19, стандарт в 21). Честный ответ: «в 17 — пулы/реактивщина; при переходе на 21 — виртуальные потоки для IO-bound».

### 22. Синхронизаторы
1 — `Semaphore(10)`; 2 — `CountDownLatch(5)` (одноразовый); 3 — `CyclicBarrier(N)` (переиспользуемый, barrier action); 4 — `Phaser` (регистрация/дерегистрация участников).

### 23. SimpleDateFormat
`SimpleDateFormat` хранит промежуточное состояние в полях (внутренний `Calendar`) → потоки портят друг другу данные: неверные даты, `NumberFormatException`, `ArrayIndexOutOfBoundsException`. Правильно: `java.time.format.DateTimeFormatter` (неизменяемый, потокобезопасный) + `LocalDate/Instant`. Обходные пути (ThreadLocal<SimpleDateFormat>, synchronized) — устаревшие.

### 24. Parallel stream
Первая строка — **недетерминированно**: чаще меньше 10 000 или `ArrayIndexOutOfBoundsException` (гонка в `ArrayList`). Вторая — `10000 0`: сбор через collector безопасен, `toList()` сохраняет порядок источника (encounter order), даже в параллельном режиме. Параллельные стримы выполняются в `ForkJoinPool.commonPool()` (общем для всего приложения), поэтому блокирующий IO в них «съедает» общий пул; выигрыш есть только для CPU-bound задач на больших данных с дешёвым разбиением (массивы, `ArrayList`, `range`), а не `LinkedList`/IO.

### 25. Массовая обработка с лимитом
Сильное решение:
- **Прогресс в БД**, а не в памяти: таблица `ticket_jobs(status NEW/IN_PROGRESS/DONE/FAILED, attempts, next_attempt_at, locked_until)`. Воркеры забирают пачки через `SELECT ... FOR UPDATE SKIP LOCKED LIMIT 100` (блок 6) — переживает рестарт и масштабируется на несколько инстансов.
- Параллелизм: пул из 20 потоков (или виртуальные потоки + `Semaphore(20)`) = ограничение одновременности.
- Скорость: rate limiter 50/с (Resilience4j `RateLimiter`, Guava; в кластере — общий лимит в Redis). Заметьте: 20 одновременных × 300 мс ≈ 66 rps → упрёмся именно в rate limit.
- Каждый вызов с таймаутом (connect/read), ретраи с экспоненциальным backoff + jitter только для ретраибельных ошибок (5xx, таймаут, 429 c `Retry-After`), не для 4xx.
- Идемпотентность: передавать `Idempotency-Key = ticketId`, чтобы повтор после таймаута не создал дубль на стороне провайдера.
- Неудачи после N попыток → `FAILED` + алерт/DLQ. Рестарт: записи `IN_PROGRESS` с истёкшим `locked_until` подхватываются заново (вот зачем идемпотентность).
- Время: 10 000 / 50 rps ≈ 200 с — озвучить расчёт.

### 26. Счётчик просмотров
1. Один JVM, низкая нагрузка: `AtomicLong` (а не `synchronized`).
2. 20k RPS, высокая конкуренция: `LongAdder` в памяти + периодический сброс агрегата в БД батчем (`UPDATE ads SET views = views + :delta`), не по одному UPDATE на просмотр (горячая строка, блокировки).
3. 6 инстансов: локальный агрегат на каждом + сброс дельты (атомарный инкремент в БД складывает правильно) или `INCRBY` в Redis.
4. Redis упал: при `INCR` до сброса в БД теряем часть счётчиков; приемлемо для аналитики, нет — для биллинга. Варианты: fallback на локальную агрегацию, Redis AOF (блок 10).
5. Точность для биллинга: события в Kafka (`ad-viewed` с ключом adId) → консьюмер агрегирует с дедупликацией по eventId → exactly-once на уровне результата. Компромисс: точность и аудит vs латентность и стоимость.
