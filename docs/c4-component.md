# C4 Component Diagram — Внутреннее устройство API Service

## Назначение диаграммы
Диаграмма компонентов (`C4Component`) детализирует внутреннюю архитектуру контейнера **API Service**, показывая входной контроллер, оркестратор бизнес-логики, порты (интерфейсы) и их конкретные реализации, а также порядок обработки запроса.

```mermaid
C4Component
    title Диаграмма компонентов (C4 Component) — Контейнер API Service

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")

    Container_Ext(store_client, "Система отзывов магазина", "Внешний клиент API")
    Container_Ext(monitoring, "Система мониторинга", "Сборщик метрик")
    Container_Ext(qa_system, "Система службы качества", "Внешний REST API")

    Container_Boundary(api_service_boundary, "API Service") {
        Component(rest_ctrl, "REST Controller", "Input Adapter", "Принимает HTTP-запросы, проверяет API-ключ и JSON")
        Component(use_case, "ClassificationUseCase", "Application Service", "Оркестрирует шаги 2–5, вычисляет critical и fallback")
        Component(qa_client, "RestQualityClient", "Adapter", "Отправляет critical-тикет в службу качества")

        Component(pii_sanitizer, "RegexPIISanitizer", "Adapter", "Маскирует телефоны, email и ФИО")
        Component(model_adapter, "SentimentModelAdapter", "Adapter", "Хранит веса в памяти (Singleton), таймаут 3 с")
        Component(telemetry, "TelemetryAdapter", "Adapter", "Пишет JSON-логи в stdout и обновляет метрики")
    }

    Container_Ext(log_collector, "Log Collector (stdout)", "Поток логов")

    Rel(store_client, rest_ctrl, "1. POST /classify", "HTTPS/JSON")
    Rel(monitoring, rest_ctrl, "GET /metrics", "HTTP")
    Rel(rest_ctrl, use_case, "2. classify()", "In-process")
    Rel(use_case, pii_sanitizer, "3. mask()", "PIISanitizer")
    Rel(use_case, model_adapter, "4. predict()", "ModelAdapter")
    Rel(use_case, qa_client, "5. sendTicket()", "QualityClient")
    Rel(use_case, telemetry, "6. log & observe()", "Logger/Metrics")
    Rel(qa_client, qa_system, "POST /tickets", "HTTPS/JSON")
    Rel(telemetry, log_collector, "JSON-строки", "stdout")
```

## Порядок обработки запроса внутри API Service

1. **Приём и валидация (`REST Controller`):**
   * Принимает запрос `POST /api/v1/reviews/classify`, проверяет заголовок аутентификации и валидирует JSON-схему (обязательность непустого поля `text` и оценки `rating` в диапазоне `1..5`). При ошибке возвращает `HTTP 400`.
2. **Оркестрация (`ClassificationUseCase`):**
   * Получает валидированный DTO от контроллера и запускает пошаговый пайплайн обработки.
3. **Маскирование персональных данных (`PIISanitizer` → `RegexPIISanitizer`):**
   * Очищает текст отзыва от телефонов, email-адресов и ФИО (заменяя их на `[PHONE]`, `[EMAIL]`, `[NAME]`), гарантируя соблюдение 152-ФЗ.
4. **Инференс модели (`ModelAdapter` → `SentimentModelAdapter`):**
   * Вычисляет базовую тональность (`positive` / `negative`) по предзагруженному словарю весов с ограничением по времени ожидания `3 секунды`. При превышении таймаута или сбое модели возвращает статус `unclassified`.
5. **Маршрутизация критических отзывов (`QualityClient` → `RestQualityClient`):**
   * Если базовая тональность `negative` и оценка `1–2 звезды` (или найдены ключевые слова «брак», «не доставили»), присваивает итоговый статус `critical` и отправляет тикет во внешнюю систему службы качества.
6. **Логирование и метрики (`Logger & Metrics` → `TelemetryAdapter`):**
   * Записывает структурированное JSON-событие без ПДн в `stdout` и инкрементирует счётчики классификации и гистограмму времени ответа (`latency`).

## Sequence-диаграмма потока выполнения (основной и альтернативный сценарии)

```mermaid
sequenceDiagram
    autonumber
    participant Store as Система отзывов магазина
    participant Ctrl as REST Controller
    participant UC as ClassificationUseCase
    participant San as PIISanitizer
    participant Adp as ModelAdapter
    participant QA as QualityServiceClient
    participant Tel as Telemetry (Logger & Metrics)

    Store->>Ctrl: POST /api/v1/reviews/classify {review_id, text, rating}
    Ctrl->>Ctrl: Валидация API-ключа и JSON-схемы
    Ctrl->>UC: classify(request)
    UC->>San: mask(raw_text)
    San-->>UC: clean_text ([PHONE], [NAME])
    UC->>Adp: predict(clean_text, timeout=3s)

    alt Модель ответила за < 3 сек
        Adp-->>UC: base_sentiment ("negative" / "positive")
        UC->>UC: Проверка правил critical (rating 1-2 или "брак"/"не доставили")
        opt Итоговый статус == "critical"
            UC->>QA: sendCriticalTicket(review_id, clean_text, rating)
            QA-->>UC: 202 Accepted
        end
    else Таймаут > 3 сек или сбой модели
        Adp-->>UC: ModelTimeout / Error
        UC->>UC: fallback status = "unclassified"
        UC->>Tel: alert("Model timeout / degraded")
    end

    UC->>Tel: log(event без ПДн) + observe(latency_ms)
    UC-->>Ctrl: ClassificationResult(status, latency_ms)
    Ctrl-->>Store: HTTP 200 OK (JSON)
```
