# Transfer Service

Часть проекта Mini Bank: микросервис клиентов, счетов и операций по счетам. Работает вместе с [Accounts Service](https://github.com/likon9/accounts-service).

## Ключевые моменты

- Переводы с комиссией (0.5%, от 0.10 до 5.00) и лимитами на перевод и на сутки
- Идемпотентность по заголовку `Idempotency-Key`
- Нет распределённой транзакции: ошибки обрабатываются статусами и компенсацией (`reverse`)
- Планировщик дозавершает зависшие переводы
- История, статистика по дням, отмена и повтор неудавшихся переводов
- Документация API в Swagger UII

## Стек

Java 17, Spring Boot, Spring Data JPA, PostgreSQL, MapStruct, Lombok, Swagger (springdoc-openapi)

## Реализованы эндпоинты

Базовый путь: `/api/v1`

| Метод | Путь | Описание |
|---|---|---|
| POST | `/transfers` | создать перевод (заголовок `Idempotency-Key`) |
| GET | `/transfers/{transferId}` | получить перевод |
| GET | `/transfers` | история переводов (фильтры `accountId`, `status`, `from`, `to`, пагинация) |
| POST | `/transfers/{transferId}/cancel` | отменить перевод в статусе `PENDING` |
| GET | `/accounts/{accountId}/transfers` | переводы по счёту (`direction`: `IN`, `OUT`, `ALL`) |
| GET | `/limits/{accountId}` | лимиты и использованный остаток за сутки |
| PUT | `/limits/{accountId}` | изменить лимиты |
| GET | `/fees/calculate` | рассчитать комиссию без создания перевода |
| GET | `/transfers/stats` | статистика переводов по дням за период |
| POST | `/transfers/{transferId}/retry` | повторить неудавшийся перевод |
