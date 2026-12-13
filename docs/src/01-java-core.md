# Блок 1. Java Core и коллекции

> **Цель блока:** уверенно объяснять, *как* устроены базовые механизмы Java (equals/hashCode, String pool, autoboxing, исключения, generics, streams) и коллекции изнутри — прежде всего HashMap. Плюс фичи Java 17, которые спрашивают на собеседованиях.
>
> **Нужно для вакансий Novera:** Java Backend Developer, Java / AI Engineer, Java + React Developer (база для всех Java-ролей).
>
> **Время:** 75–90 минут. **Приоритет:** P1.
>
> **Привычка ответа:** *что произойдёт → почему (механизм) → варианты → компромиссы.* Не останавливайтесь на «так нельзя» — объясняйте, что именно сломается.

Обозначения: **[Открытый]** — устный вопрос; **[Тест]** — выбор ответа (возможны ловушки, может быть несколько верных); **[Код]** — что выведет/сделает и почему; **[Баг]** — найди ошибку; **[Дизайн]** — мини-сценарий; **[Дожим]** — уточняющие вопросы интервьюера.

## Уровень 1 — база

### 1. [Открытый] Контракт equals/hashCode
Сформулируйте контракт `equals` и `hashCode`. Что конкретно произойдёт, если класс `Ticket` переопределяет только `equals` (по полю `id`), и вы положите в `HashSet` два разных объекта с одинаковым `id`?

### 2. [Код] String pool
```java
String a = "hi";
String b = "h" + "i";
String c = new String("hi");
final String h = "h";
String d = h + "i";
String h2 = "h";
String e = h2 + "i";
System.out.println(a == b);
System.out.println(a == c);
System.out.println(a == d);
System.out.println(a == e);
System.out.println(a == c.intern());
```

### 3. [Код] Autoboxing и кэш Integer
```java
Integer x = 127, y = 127;
Integer p = 128, q = 128;
Long l = 127L;
System.out.println(x == y);
System.out.println(p == q);
System.out.println(p.equals(q));
System.out.println(l.equals(127));
Integer n = null;
int k = n;   // (*)
```
Что выведут строки и что произойдёт в строке `(*)`?

### 4. [Код] finally и return
```java
static int f() {
    int x = 1;
    try { return x; } finally { x = 2; }
}
static int g() {
    try { throw new IllegalStateException("boom"); }
    finally { return 3; }
}
// System.out.println(f()); System.out.println(g());
```

### 5. [Тест] Исключения
Какие утверждения верны?
- A) `RuntimeException` и её наследники — unchecked; компилятор не требует их объявлять.
- B) `Error` — это checked-исключение.
- C) В try-with-resources, если и тело, и `close()` бросили исключение, наружу уйдёт исключение из `close()`.
- D) Ресурсы в try-with-resources закрываются в порядке, обратном объявлению.
- E) `catch (Exception e)` поймает `OutOfMemoryError`.

### 6. [Открытый] ArrayList vs LinkedList
Сравните сложность операций. Почему на практике `LinkedList` почти никогда не выигрывает, даже при вставках в середину?

### 7. [Код] Удаление в foreach
```java
List<Integer> list = new ArrayList<>(List.of(1, 2, 3));
for (Integer i : list) {
    if (i == 2) list.remove(i);
}
System.out.println(list);
```
А если заменить условие на `i == 1`? Почему результат разный? Как удалять правильно?

### 8. [Тест] Неизменяемые списки (ловушки)
Что произойдёт в каждой строке?
```java
List<Integer> a = Arrays.asList(1, 2, 3);
a.set(0, 10);            // (1)
a.add(4);                // (2)
List<Integer> b = List.of(1, 2, 3);
b.set(0, 10);            // (3)
System.out.println(b.contains(null)); // (4)
List<Integer> c = Stream.of(1, 2).toList();
c.add(3);                // (5)
```

### 9. [Тест] Фичи Java 17
Какие из возможностей являются **стандартными (не preview)** в Java 17?
- A) records
- B) sealed classes
- C) pattern matching для `instanceof`
- D) pattern matching для `switch` (`case Circle c ->`)
- E) text blocks
- F) switch expressions (`->`, `yield`)

## Уровень 2 — middle

### 10. [Открытый] HashMap изнутри
Расскажите, что происходит при `map.put(key, value)` в `HashMap` (Java 8+): вычисление хэша, выбор корзины, коллизии, resize, treeify. Почему ёмкость — степень двойки?

### 11. [Код] Изменяемый ключ
```java
class Key {
    int id;
    Key(int id) { this.id = id; }
    @Override public boolean equals(Object o) { return o instanceof Key k && k.id == id; }
    @Override public int hashCode() { return Integer.hashCode(id); }
}
Map<Key, String> m = new HashMap<>();
Key k = new Key(1);
m.put(k, "A");
k.id = 2;
System.out.println(m.get(k));
System.out.println(m.get(new Key(1)));
System.out.println(m.size());
```

### 12. [Дожим] HashMap: O(1)?
«`get` в HashMap — O(1)?» → «А в худшем случае?» → «Что изменилось в Java 8?» → «Почему порог 8, а не 2?» → «Почему бы не хранить всегда дерево?» → «Что если ключи не `Comparable`?»

### 13. [Открытый] HashMap и многопоточность
Что может сломаться, если несколько потоков пишут в обычный `HashMap`? Чем отличалась проблема в Java 7 и Java 8? Чем заменить?

### 14. [Код] TreeSet и компаратор
```java
Set<String> s = new TreeSet<>(Comparator.comparingInt(String::length));
s.add("ab"); s.add("cd"); s.add("xyz");
System.out.println(s);
System.out.println(s.contains("zz"));
```

### 15. [Баг] Компаратор через вычитание
```java
List<Integer> nums = new ArrayList<>(List.of(Integer.MIN_VALUE, 1, 0));
nums.sort((a, b) -> a - b);
System.out.println(nums);
```
Найдите ошибку и объясните последствия (включая возможное исключение в TimSort на больших данных).

### 16. [Код] record и «неизменяемость»
```java
record Order(String id, List<String> items) {
    Order {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id");
    }
}
List<String> items = new ArrayList<>(List.of("seat-1"));
Order o = new Order("42", items);
items.add("seat-2");
System.out.println(o.items());
System.out.println(o.equals(new Order("42", List.of("seat-1", "seat-2"))));
```
Что выведет? Как сделать record по-настоящему неизменяемым? Что record генерирует, чего в нём нельзя?

### 17. [Код] Generics и PECS
Какие строки не скомпилируются и почему?
```java
List<Integer> ints = new ArrayList<>();
List<Number> nums = ints;                 // (1)
List<? extends Number> ext = ints;        // (2)
ext.add(1);                               // (3)
Number n = ext.get(0);                    // (4)
List<? super Integer> sup = new ArrayList<Number>(); // (5)
sup.add(1);                               // (6)
Integer i = sup.get(0);                   // (7)
```
Объясните PECS и type erasure: почему нельзя `new T()` и `instanceof List<String>`?

### 18. [Код] Ленивость стримов и Collectors.toMap
```java
Stream<String> st = Stream.of("a", "bb", "cc").peek(System.out::println);
System.out.println("--");
Map<Integer, String> m = Stream.of("a", "bb", "cc")
        .collect(Collectors.toMap(String::length, s -> s));
```
Что выведется до `--`? Что произойдёт во второй части? Как починить? Что будет при повторном использовании `st`?

### 19. [Код] Optional.orElse vs orElseGet
```java
static String load() { System.out.println("DB call"); return "fromDb"; }
Optional<String> cached = Optional.of("cached");
String r1 = cached.orElse(load());
String r2 = cached.orElseGet(() -> load());
```
Сколько раз напечатается `DB call`? Какие ещё антипаттерны с `Optional` вы знаете?

### 20. [Код] BigDecimal для денег
```java
System.out.println(new BigDecimal(0.1));
System.out.println(BigDecimal.valueOf(0.1));
System.out.println(new BigDecimal("2.0").equals(new BigDecimal("2.00")));
System.out.println(new BigDecimal("2.0").compareTo(new BigDecimal("2.00")));
Set<BigDecimal> set = new HashSet<>(List.of(new BigDecimal("2.0"), new BigDecimal("2.00")));
System.out.println(set.size());
```
Почему это важно в системе продажи билетов?

## Уровень 3 — глубина

### 21. [Дизайн] LRU-кэш
Реализуйте LRU-кэш на 1000 элементов для справочника тарифов за 5 минут. Затем: как сделать его потокобезопасным и что вы потеряете в производительности?

### 22. [Баг] Симметрия equals
```java
class Point {
    final int x, y;
    Point(int x, int y) { this.x = x; this.y = y; }
    @Override public boolean equals(Object o) {
        if (!(o instanceof Point p)) return false;
        return p.x == x && p.y == y;
    }
    @Override public int hashCode() { return Objects.hash(x, y); }
}
class ColorPoint extends Point {
    final String color;
    ColorPoint(int x, int y, String color) { super(x, y); this.color = color; }
    @Override public boolean equals(Object o) {
        if (!(o instanceof ColorPoint cp)) return false;
        return super.equals(o) && cp.color.equals(color);
    }
}
```
Какое свойство контракта нарушено? Чем это грозит в коллекциях? Варианты решения?

### 23. [Баг] Утечка памяти в «кэше»
```java
class RequestKey {
    final String userId; final String route;
    RequestKey(String u, String r) { userId = u; route = r; }
}
class RateCache {
    private static final Map<RequestKey, Integer> COUNTS = new HashMap<>();
    static void hit(String user, String route) {
        COUNTS.merge(new RequestKey(user, route), 1, Integer::sum);
    }
}
```
Сервис через сутки падает с `OutOfMemoryError`. Найдите минимум три проблемы.

### 24. [Открытый] hashCode = константа
Класс возвращает `hashCode() { return 42; }`. Корректно ли это? Как поведёт себя HashMap на 100 000 ключах до Java 8 и после? Как на это влияет `Comparable` у ключа?

### 25. [Открытый] Конкатенация строк
Что делает компилятор с `s = a + b + c` в Java 9+? Почему `s += x` в цикле на 100 000 итераций всё ещё плохо? Когда `StringBuilder` не нужен?

### 26. [Дожим] sealed + pattern matching в доменной модели
У вас есть результат обработки билета: `Success`, `Rejected(reason)`, `Retry(after)`. Смоделируйте его на Java 17. Интервьюер дожимает: «Чем sealed лучше enum здесь?» → «Что даст компилятор при добавлении нового подтипа?» → «Как это выглядит в Java 21 и что из этого preview в 17?»

---

## Ответы и разбор {: .answers}

### 1. Контракт equals/hashCode
**Контракт:** equals рефлексивен, симметричен, транзитивен, консистентен, `x.equals(null) == false`. Если `a.equals(b)`, то `a.hashCode() == b.hashCode()` (обратное не обязательно).

**Что произойдёт:** `hashCode` унаследован от `Object` (identity-based, у разных объектов почти всегда разный). HashSet сначала ищет корзину по хэшу, и только внутри корзины вызывает `equals`. Два «равных» билета попадут в разные корзины → `equals` даже не вызовется → в сете будут **оба**, `contains(new Ticket(id))` вернёт `false`. Дедупликация молча не работает.

**Типичная ошибка:** «будет исключение» или «equals всё равно сравнит» — нет, до equals дело не доходит.
**Сильный ответ:** называет порядок «hash → корзина → equals», говорит, что для JPA-сущностей equals/hashCode по сгенерированному id опасен (до persist id = null) и что поля в hashCode должны быть неизменяемыми.

### 2. String pool
Вывод: `true, false, true, false, true`.
- `"h" + "i"` — константное выражение, компилятор склеивает в `"hi"` → тот же литерал из пула.
- `new String("hi")` — всегда новый объект в куче.
- `final String h = "h"` — *constant variable*, `h + "i"` тоже константное выражение → пул.
- `h2` не final → конкатенация в рантайме (через `StringConcatFactory`) → новый объект.
- `intern()` возвращает каноничный экземпляр из пула.

**Вывод для собеседования:** строки сравнивать только `equals`. Пул с Java 7 в куче (не в PermGen).

### 3. Autoboxing
`true, false, true, false`, затем **NullPointerException** в `(*)`.
- `Integer.valueOf` кэширует −128..127 (верхнюю границу можно поднять `-XX:AutoBoxCacheMax`) → 127 одинаковые ссылки, 128 — разные.
- `l.equals(127)`: `127` автоупаковывается в `Integer`, а `Long.equals` проверяет `instanceof Long` → `false`. Классическая ловушка с `Map<Long, ...>.get(intValue)` → вечный `null`.
- `int k = n` → `n.intValue()` → NPE. Часто встречается с `map.get(...)` в арифметике и с тернарником `cond ? intValue : integerNull`.

### 4. finally и return
`f()` → **1**: значение `x` вычислено и сохранено до выполнения `finally`; изменение локальной переменной на результат не влияет (для изменяемого объекта мутация была бы видна!).
`g()` → **3**, а исключение **молча проглочено**: `return` в `finally` отменяет «незавершённое» исключение. Поэтому `return`/`throw` в finally — антипаттерн (компилятор/линтеры предупреждают).

### 5. Исключения
Верно: **A, D**.
- B — неверно: `Error` unchecked (checked — `Exception` минус `RuntimeException`).
- C — неверно: наружу уходит исключение **из тела**, а исключение из `close()` добавляется в `getSuppressed()`. В «старом» try/finally было наоборот — исключение из finally затирало исходное.
- E — неверно: `OutOfMemoryError` — `Error`, не `Exception`.

**Сильный ответ:** checked-исключения важны для Spring — по умолчанию `@Transactional` **не** откатывает транзакцию на checked (см. блок 5).

### 6. ArrayList vs LinkedList
| Операция | ArrayList | LinkedList |
|---|---|---|
| get(i) | O(1) | O(n) |
| add в конец | O(1) амортизированно | O(1) |
| вставка/удаление в середине | O(n) сдвиг (`System.arraycopy`) | O(n) поиск + O(1) перелинковка |
| память | массив ссылок | узел ≈ 24–32 байта + 2 ссылки на элемент |

Почему LinkedList проигрывает: чтобы вставить в середину, нужно **дойти** до позиции — O(n) с прыжками по памяти (cache miss на каждом узле). `arraycopy` сдвигает непрерывный блок памяти очень быстро. Плюс overhead памяти и нагрузка на GC. Для очереди/стека лучше `ArrayDeque`. LinkedList оправдан лишь при вставке/удалении через уже имеющийся `ListIterator`.

### 7. Удаление в foreach
С `i == 2` вывод: **`[1, 3]`** — без исключения! С `i == 1` — **`ConcurrentModificationException`**.

Механизм: foreach — это `Iterator`. `hasNext()` проверяет `cursor != size`, а `next()` проверяет `modCount == expectedModCount`. После удаления элемента «2» (предпоследнего) `size` стал 2, `cursor` тоже 2 → `hasNext()` возвращает false, `next()` не вызывается, проверка modCount не срабатывает. При удалении «1» цикл продолжается и `next()` бросает CME.

Обратите внимание: `list.remove(i)` с `Integer i` вызывает `remove(Object)`, а не `remove(int index)` — ещё одна ловушка.

Правильно: `list.removeIf(x -> x == 2)` или явный `Iterator.remove()`. CME — это *fail-fast best effort*, не гарантия потокобезопасности.

### 8. Неизменяемые списки
1. OK — `Arrays.asList` — фиксированный размер, но `set` разрешён (пишет в исходный массив).
2. `UnsupportedOperationException` — менять размер нельзя.
3. `UnsupportedOperationException` — `List.of` полностью неизменяем.
4. **`NullPointerException`** — коллекции `List.of` запрещают null и даже `contains(null)` бросает NPE.
5. `UnsupportedOperationException` — `Stream.toList()` (Java 16+) возвращает неизменяемый список, в отличие от `Collectors.toList()` (на практике `ArrayList`, но без гарантий).

### 9. Java 17
Стандартные: **A (16), B (17), C (16), E (15), F (14)**. **D — preview** в Java 17 (JEP 406), финализирован только в Java 21 (JEP 441), вместе с record patterns.
**Ловушка:** многие уверенно говорят «pattern matching for switch есть в 17» — без `--enable-preview` не скомпилируется.

### 10. HashMap изнутри
1. Таблица `Node<K,V>[] table` создаётся лениво при первом `put` (по умолчанию 16).
2. `hash = h ^ (h >>> 16)`, где `h = key.hashCode()` — подмешиваем старшие биты в младшие, потому что индекс берётся по младшим.
3. Индекс `(n - 1) & hash` — работает как `hash % n` только при `n` = степень двойки, и это быстрее деления.
4. Корзина пуста → кладём узел. Иначе идём по цепочке: совпали `hash` и (`==` или `equals`) ключа → заменяем значение; иначе добавляем в **хвост** (Java 8+).
5. Если в цепочке становится больше 8 узлов (`TREEIFY_THRESHOLD = 8`) — `treeifyBin`; но если таблица меньше 64 (`MIN_TREEIFY_CAPACITY`), вместо дерева делается resize. Обратное превращение в список — при ≤ 6 (`UNTREEIFY_THRESHOLD`) во время resize/удаления.
6. После вставки `if (++size > threshold) resize()`, `threshold = capacity * loadFactor (0.75)`. Resize удваивает таблицу; каждый узел остаётся на индексе `i` или переходит в `i + oldCap` — это решает один бит `hash & oldCap`, поэтому перехэширование дешёвое и порядок внутри корзины сохраняется (lo/hi списки).
7. Ключ `null` допустим один, хэш = 0 → корзина 0.

**Сильный ответ:** упоминает, что при известном объёме стоит задать начальную ёмкость (`HashMap.newHashMap(n)` в Java 19+ или `n / 0.75 + 1`), чтобы избежать серии resize.

### 11. Изменяемый ключ
Вывод: `null`, `null`, `1`.
- `m.get(k)`: хэш теперь от `id = 2` → ищем в другой корзине → пусто → `null`.
- `m.get(new Key(1))`: корзина правильная (хэш от 1), но при сравнении `equals` с хранимым ключом (у которого уже `id = 2`) → false → `null`.
- Запись «потерялась», но занимает память — источник утечек. **Правило:** поля, участвующие в equals/hashCode, неизменяемы (records, final-поля).

### 12. Дожим: O(1)?
- В среднем O(1) при хорошем распределении хэшей.
- Худший случай: все ключи в одной корзине → до Java 8 O(n) (связный список); с Java 8 корзина превращается в красно-чёрное дерево → **O(log n)**.
- Порог 8: при случайных хэшах и load factor 0.75 длина корзины распределена по Пуассону (λ≈0.5), вероятность 8 элементов ≈ 6·10⁻⁸ — дерево нужно только при плохом hashCode или атаке (HashDoS).
- Всегда дерево невыгодно: `TreeNode` примерно вдвое больше обычного узла, вставка дороже, на коротких цепочках список быстрее.
- Ключи не `Comparable`: дерево упорядочивает по хэшу; при равных хэшах пытается `compareTo` (если класс реализует `Comparable` своего же типа), иначе — `tieBreakOrder` (имя класса, `identityHashCode`). Вставка работает, но поиск при одинаковых хэшах может обходить оба поддерева → деградация вплоть до O(n). Поэтому для ключей с плохим распределением полезно `Comparable`.

### 13. HashMap и многопоточность
- **Java 7:** вставка в голову списка; при одновременном resize два потока могли образовать **цикл** в цепочке → `get` уходил в бесконечный цикл, 100% CPU.
- **Java 8+:** вставка в хвост и сохранение порядка при resize убрали цикл, но остались: потерянные записи (два потока пишут в одну пустую корзину — один перезаписывает), неверный `size`, видимость незавершённых изменений (нет happens-before), возможные исключения при одновременной treeify.
- Замена: `ConcurrentHashMap` (CAS для пустой корзины, `synchronized` на голове корзины, без блокировки на чтение, атомарные `compute/merge/putIfAbsent`). `Collections.synchronizedMap` — один монитор на всё, составные операции всё равно надо синхронизировать вручную. `Hashtable` — устарел.

### 14. TreeSet с компаратором
Вывод: `[ab, xyz]`, затем `true`.
TreeSet использует **только компаратор** для равенства, `equals` не вызывается. `"cd"` «равен» `"ab"` (длина 2) → не добавлен. `contains("zz")` → найдено «равное» по длине. Компаратор, *несогласованный с equals*, нарушает общий контракт `Set`. Фикс: `comparingInt(String::length).thenComparing(Comparator.naturalOrder())`.

### 15. Компаратор через вычитание
`Integer.MIN_VALUE - 1` переполняется в `Integer.MAX_VALUE` (положительное) → компаратор говорит, что MIN_VALUE > 1. Результат сортировки неверный (на этих данных — `[0, 1, -2147483648]`, MIN_VALUE окажется в конце), а на больших массивах TimSort может обнаружить нарушение транзитивности и бросить `IllegalArgumentException: Comparison method violates its general contract!`. Фикс: `Integer::compare` или `Comparator.naturalOrder()`.

### 16. record
Вывод: `[seat-1, seat-2]`, затем `true`.
Record хранит **ссылку** на переданный список — неизменяемость поверхностная. `equals` record'а сравнивает компоненты через их `equals`, а `ArrayList.equals(List.of(...))` сравнивает содержимое → `true`.
Фикс: в компактном конструкторе `items = List.copyOf(items);` (копия + запрет null).
Record генерирует: `private final` поля, канонический конструктор, аксессоры `id()` (не `getId()`), `equals/hashCode/toString`. Класс неявно `final`, наследует `java.lang.Record` (нельзя `extends`), можно `implements`, нельзя объявлять нестатические поля вне компонентов. Как JPA-сущность record не подходит (нужен no-args конструктор и мутабельность), а как DTO/проекция — отлично.

### 17. Generics
Не компилируются: **(1), (3), (7)**.
- (1) generics инвариантны: иначе можно было бы положить `Double` в список `Integer`.
- (3) в `? extends Number` нельзя добавлять (кроме `null`) — компилятор не знает точный тип.
- (4) читать как `Number` можно.
- (5), (6) — можно: в `? super Integer` можно класть `Integer`.
- (7) — читаем только как `Object`.

**PECS:** Producer Extends, Consumer Super (`Collections.copy(List<? super T> dest, List<? extends T> src)`).
**Erasure:** параметры типа стираются до границы (`Object`), в рантайме `List<String>` и `List<Integer>` — один класс → нет `instanceof List<String>`, нет `new T()` (нужен `Class<T>`/`Supplier<T>`), нельзя перегрузить `m(List<String>)` и `m(List<Integer>)`. Heap pollution — когда через raw-типы в `List<String>` попало не-String → `ClassCastException` далеко от места ошибки.

### 18. Стримы
До `--` **ничего** не напечатается: промежуточные операции ленивы, без терминальной операции конвейер не выполняется.
Вторая часть: `IllegalStateException: Duplicate key 2 (attempted merging values bb and cc)`. Фикс — merge-функция: `toMap(String::length, s -> s, (a, b) -> a)` или `groupingBy`. Ещё ловушка: `toMap` бросает NPE на **null-значении** (внутри `HashMap.merge`).
Повторное использование `st` после терминальной операции → `IllegalStateException: stream has already been operated upon or closed`.

### 19. orElse vs orElseGet
`DB call` напечатается **один раз** — от `orElse(load())`: аргумент вычисляется всегда, до вызова метода. `orElseGet` принимает `Supplier` и вызывает его только при пустом Optional.
Антипаттерны: `Optional` как поле сущности/параметр метода/в коллекциях; `opt.get()` без проверки; `Optional.of(nullable)` (NPE — нужен `ofNullable`); возвращать `null` вместо `Optional.empty()`; `isPresent()+get()` вместо `map/orElseThrow`.

### 20. BigDecimal
1. `0.1000000000000000055511151231257827021181583404541015625` — точное двоичное значение double.
2. `0.1` — `valueOf` идёт через `Double.toString`.
3. `false` — `equals` учитывает scale (1 ≠ 2).
4. `0` — `compareTo` сравнивает численно.
5. `2` — HashSet использует equals/hashCode (а `TreeSet` дал бы 1!).

Для билетов: деньги никогда не в `double` (ошибки округления накапливаются); `BigDecimal` из строки или `long` в копейках; явный `RoundingMode` при делении (иначе `ArithmeticException` для бесконечных дробей); сравнение — `compareTo`; в БД — `NUMERIC(12,2)`.

### 21. LRU-кэш
```java
class LruCache<K, V> extends LinkedHashMap<K, V> {
    private final int max;
    LruCache(int max) { super(16, 0.75f, true); this.max = max; } // accessOrder = true
    @Override protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
        return size() > max;
    }
}
```
`accessOrder = true` — `get` перемещает элемент в конец двусвязного списка; `removeEldestEntry` вызывается после вставки.
Потокобезопасность: `Collections.synchronizedMap(new LruCache<>(1000))` — **даже `get` модифицирует структуру**, поэтому `ReadWriteLock` с read-lock на `get` здесь **некорректен**. Цена — один глобальный монитор, конкуренция под нагрузкой. В проде — Caffeine (W-TinyLFU, конкурентный, TTL, статистика), его же использует Spring Cache.

### 22. Симметрия equals
Нарушена **симметрия**: `point.equals(colorPoint)` → true (ColorPoint — это Point), а `colorPoint.equals(point)` → false. Плюс `ColorPoint` не переопределил `hashCode` (здесь формально ок, так как равные объекты имеют равные x,y, но это хрупко).
Последствия: `list.contains`, `set.add` дают результат, зависящий от порядка операций/того, чей equals вызвался.
Решения: (1) композиция вместо наследования (`ColorPoint` содержит `Point`) — рецепт Effective Java; (2) `getClass() != o.getClass()` — симметрично, но нарушает LSP; (3) `final` классы / records для value-объектов.

### 23. Утечка памяти
1. `RequestKey` без `equals/hashCode` → каждый вызов создаёт **новый** ключ, map растёт бесконечно (счётчики даже не работают).
2. Статический неограниченный `HashMap` — нет вытеснения/TTL; даже с правильным equals ключей (user × route) неограниченно много.
3. `HashMap` в многопоточном веб-сервере — гонки (см. задачу 13), `merge` не атомарен.
Фикс: record-ключ, `ConcurrentHashMap` + ограничение/TTL (Caffeine `maximumSize` + `expireAfterWrite`), а для rate limiting в кластере — Redis (блок 10).

### 24. hashCode = константа
Корректно (контракт не нарушен), но все ключи в одной корзине. До Java 8: O(n) на операцию, вставка 100k ключей — O(n²) ≈ 5·10⁹ сравнений `equals`. Java 8+: корзина станет деревом → O(log n), **если** ключи `Comparable`; иначе дерево не может их упорядочить (все хэши равны) и поиск деградирует к обходу → близко к O(n). Это и есть защита от HashDoS для `String`-ключей (String — Comparable).

### 25. Конкатенация
Java 9+ (JEP 280): `a + b + c` компилируется в `invokedynamic` → `StringConcatFactory` создаёт оптимальную стратегию в рантайме (заранее считает длину, одно выделение памяти). Но в цикле `s += x` на каждой итерации создаётся **новая строка** с копированием всего накопленного → O(n²) по памяти и времени. В цикле — `StringBuilder` (или `String.join`, `Collectors.joining`). Для одной строки-выражения `StringBuilder` вручную не нужен — компилятор сделает лучше.

### 26. sealed + pattern matching
```java
sealed interface ProcessingResult permits Success, Rejected, Retry {}
record Success(String ticketId) implements ProcessingResult {}
record Rejected(String reason) implements ProcessingResult {}
record Retry(Duration after) implements ProcessingResult {}

// Java 17 (стандарт): instanceof-паттерны
static String describe(ProcessingResult r) {
    if (r instanceof Success s) return "ok " + s.ticketId();
    if (r instanceof Rejected rej) return "rejected: " + rej.reason();
    if (r instanceof Retry rt) return "retry in " + rt.after();
    throw new IllegalStateException();
}
```
- Чем лучше enum: у каждого варианта **свои данные** разных типов (enum-константы — синглтоны с одинаковой структурой).
- Компилятор: в Java 21 `switch (r) { case Success s -> ...; case Rejected(var reason) -> ...; case Retry rt -> ...; }` проверяет **исчерпываемость** без `default` — новый подтип ломает компиляцию во всех switch, а не тихо падает в default. В 17 это preview, а `if-instanceof` цепочка исчерпываемость не проверяет.
- `permits` + `final`/`sealed`/`non-sealed` у наследников; подклассы в том же модуле (или пакете для unnamed module).
