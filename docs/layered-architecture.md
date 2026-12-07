# Схема слоёв (Layered Architecture)

## Архитектурная диаграмма

Сервис спроектирован в стиле **Layered Architecture с применением паттерна Ports & Adapters (Hexagonal)**, что обеспечивает изоляцию бизнес-логики от внешних зависимостей и деталей инфраструктуры.

```mermaid
flowchart LR
    subgraph L1["Слой входа (Input Layer)"]
        Ctrl["REST Controller<br/>(POST /api/v1/reviews/classify,<br/>GET /metrics, GET /health)"]
    end

    subgraph L2["Слой бизнес-логики (Application / Domain Layer)"]
        UC["Classification Use Case<br/>(Валидация, оркестрация,<br/>правила critical, fallback)"]
    end

    subgraph L3["Слой интерфейсов (Ports)"]
        ISan["PIISanitizer (Port)"]
        IMod["ModelAdapter (Port)"]
        IQual["QualityServiceClient (Port)"]
        ILog["Logger (Port)"]
        IMet["Metrics (Port)"]
    end

    subgraph L4["Слой адаптеров (Adapters / Implementations)"]
        San["RegexPIISanitizer<br/>(Маскирование ФИО, тел., email)"]
        Mod["SentimentModelAdapter<br/>(Singleton-загрузка весов из ENV)"]
        Qual["RestQualityClient<br/>(Отправка тикетов с retry)"]
        Log["StructuredStdoutLogger<br/>(JSON-логи в stdout без ПДн)"]
        Met["PrometheusMetricsAdapter<br/>(Счётчики классов и latency)"]
    end

    Ctrl --> UC
    UC --> ISan
    UC --> IMod
    UC --> IQual
    UC --> ILog
    UC --> IMet

    ISan -.->|реализует| San
    IMod -.->|реализует| Mod
    IQual -.->|реализует| Qual
    ILog -.->|реализует| Log
    IMet -.->|реализует| Met
```

## Устранение недостатков прототипа `ReviewClassifier.java` по слоям

| № | Проблема в прототипе `ReviewClassifier.java` | Слой / Компонент решения | Как проблема устраняется |
| :- | :--- | :--- | :--- |
| **1** | **Жёстко зашитые пути Windows** (`C:\models\...`, `C:\logs\...`) | Слой адаптеров (`SentimentModelAdapter`, `StructuredStdoutLogger`) | Путь к файлу модели и параметры считываются из переменных окружения (`ENV`). Логи пишутся в стандартный поток вывода (`stdout`), а не в локальный файл на диске (`NFR-02`). |
| **2** | **Утечка персональных данных (152-ФЗ)** — вывод сырого текста с телефоном и именем в консоль и `reviews.log` | Слой бизнес-логики + `RegexPIISanitizer` + `StructuredStdoutLogger` | Перед любым логированием входящий текст проходит через `PIISanitizer`, который заменяет телефоны, email и ФИО на маски (`[PHONE]`, `[EMAIL]`, `[NAME]`) (`FR-02`). |
| **3** | **Несоответствие бизнес-логике** — модель возвращает только `positive` / `negative`, нет статуса `critical` и отправки в службу качества | Слой бизнес-логики (`ClassificationUseCase`) + `RestQualityClient` | Оркестратор комбинирует базовый ответ модели (`negative`) с оценкой в звёздах (1–2) и ключевыми словами («брак», «не доставили»), присваивает статус `critical` и отправляет тикет в службу качества (`FR-03`, `FR-04`, `DEC-01`). |
| **4** | **Отсутствие обработки ошибок и утечка ресурсов** (`NullPointerException`, незакрываемый `FileWriter` при сбое записи) | Слой входа (`REST Controller`) + `ClassificationUseCase` + отказ от `FileWriter` | Введена строгая валидация входных данных (`FR-06`), таймаут обращения к модели (3 с) с контролируемой деградацией в статус `unclassified` (`FR-05`), а отказ от локальных файловых потоков исключает утечку дескрипторов (`NFR-03`). |
| **5** | **Отсутствие наблюдаемости** — нет метрик скорости работы и распределения классов | Слой входа (`/metrics`, `/health`) + `PrometheusMetricsAdapter` | Сервис экспортирует счётчики запросов по статусам (`positive`, `negative`, `critical`, `unclassified`) и гистограмму задержек для мониторинга и контроля деградации модели (`NFR-04`). |
