# object-storage-s3

S3 API. Образ MinIO здесь не скачать, тесты идут в Adobe S3Mock; клиент — AWS SDK, его же можно направить на MinIO. Просрочку подписи S3Mock не отвергает, тест фиксирует параметры подписи и живой PUT/GET. `./mvnw -pl object-storage-s3 test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.
