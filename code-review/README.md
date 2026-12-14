# code-review

Ревью сервиса перевода и доработка под новое требование. `./mvnw -pl code-review test`.

На `main` код перевода уже написан и компилируется, но в нём намеренные ошибки: тесты красные, пока не исправлены точность денег, повтор по одному ключу и гонка двух списаний. Эталон — ветка `solutions`.

`Gate.pass()` внутри перевода — крючок теста. Его не удаляйте: в исправленном коде он стоит до захвата блокировок строк.

## 01. Ревью сервиса перевода

Условие: [exercises/01-transfer-review](exercises/01-transfer-review/).

### Где решать

- Файл: `code-review/src/main/java/dev/novera/trainer/codereview/transfer/TransferController.java`
- Класс: `TransferController`
- Файл: `code-review/src/main/java/dev/novera/trainer/codereview/transfer/TransferService.java`
- Класс: `TransferService`
- Методы: `transfer`, `history` — заглушки `UnsupportedOperationException("exercise")` нет, код нужно исправить
- Тест: `TransferReviewTest`
- Команда: `./mvnw -pl code-review test -Dtest=TransferReviewTest`

## 02. Суточный лимит

Условие: [exercises/02-daily-limit](exercises/02-daily-limit/).

### Где решать

- Файл: `code-review/src/main/java/dev/novera/trainer/codereview/transfer/DailyLimitTransfer.java`
- Класс: `DailyLimitTransfer`
- Методы: `transfer` — бросает `UnsupportedOperationException("exercise")`
- Тест: `DailyLimitTransferTest`
- Команда: `./mvnw -pl code-review test -Dtest=DailyLimitTransferTest`
