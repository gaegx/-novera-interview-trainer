# object-storage-s3

S3 API. Образ MinIO здесь не скачать, тесты идут в Adobe S3Mock; клиент — AWS SDK, его же можно направить на MinIO. Просрочку подписи S3Mock не отвергает, тест фиксирует параметры подписи и живой PUT/GET. `./mvnw -pl object-storage-s3 test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Большой объект

Условие: [exercises/01-multipart](exercises/01-multipart/).

### Где решать

- Файл: `object-storage-s3/src/main/java/dev/novera/trainer/s3/BlobStore.java`
- Класс: `BlobStore`
- Методы: `uploadMultipart` — бросает `UnsupportedOperationException("exercise")`
- Тест: `BlobStoreTest`
- Команда: `./mvnw -pl object-storage-s3 test -Dtest=BlobStoreTest`

## 02. Подписанный URL

Условие: [exercises/02-presigned](exercises/02-presigned/).

### Где решать

- Файл: `object-storage-s3/src/main/java/dev/novera/trainer/s3/BlobStore.java`
- Класс: `BlobStore`
- Методы: `presignPut` — бросает `UnsupportedOperationException("exercise")`
- Тест: `BlobStoreTest`
- Команда: `./mvnw -pl object-storage-s3 test -Dtest=BlobStoreTest`

## 03. Идемпотентная загрузка

Условие: [exercises/03-content-hash](exercises/03-content-hash/).

### Где решать

- Файл: `object-storage-s3/src/main/java/dev/novera/trainer/s3/BlobStore.java`
- Класс: `BlobStore`
- Методы: `uploadByHash` — бросает `UnsupportedOperationException("exercise")`
- Тест: `BlobStoreTest`
- Команда: `./mvnw -pl object-storage-s3 test -Dtest=BlobStoreTest`

## 04. Сироты в бакете

Условие: [exercises/04-orphan-cleanup](exercises/04-orphan-cleanup/).

### Где решать

- Файл: `object-storage-s3/src/main/java/dev/novera/trainer/s3/BlobStore.java`
- Класс: `BlobStore`
- Методы: `cleanup` — бросает `UnsupportedOperationException("exercise")`
- Тест: `BlobStoreTest`
- Команда: `./mvnw -pl object-storage-s3 test -Dtest=BlobStoreTest`
