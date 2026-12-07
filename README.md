# ReviewClassifier — Сервис классификации тональности отзывов (Вариант 1)

Проект выполнен в соответствии со слоистой / гексагональной архитектурой и включает набор **Unit-** и **Integration-тестов** без внешних зависимостей (стандартный JDK 17+).

## Структура проекта
```text
review-classifier/
├── src/
│   ├── main/java/com/innopolis/reviewclassifier/
│   │   ├── Main.java                                      # Точка входа, DI, загрузка ENV, старт HttpServer
│   │   ├── domain/                                        # Сущности и интерфейсы портов
│   │   ├── application/                                   # Бизнес-логика (ClassifyReviewUseCase)
│   │   └── adapters/
│   │       ├── inbound/ReviewHttpHandler.java             # REST API контроллер
│   │       └── outbound/                                  # Адаптеры модели, маскирования ПДн, логов и службы качества
│   └── test/java/com/innopolis/reviewclassifier/
│       ├── TestRunner.java                                # Единый запускатель всех тестов через консоль
│       ├── unit/
│       │   ├── RegexPIISanitizerTest.java                 # Unit-тесты маскирования ПДн (152-ФЗ)
│       │   └── ClassifyReviewUseCaseTest.java             # Unit-тесты бизнес-логики с моками/заглушками (FIRST)
│       └── integration/
│           └── ReviewApiIntegrationTest.java              # Интеграционные тесты HTTP API + проверка файла логов
└── README.md
```

## 1. Запуск Unit- и Integration-тестов

### Windows (`cmd.exe`):
```cmd
mkdir out
dir /s /B src\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -cp out com.innopolis.reviewclassifier.TestRunner
```

### Linux / macOS / Git Bash:
```bash
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name "*.java")
java -cp out com.innopolis.reviewclassifier.TestRunner
```

## 2. Запуск HTTP-сервера
```cmd
java -cp out com.innopolis.reviewclassifier.Main
```
