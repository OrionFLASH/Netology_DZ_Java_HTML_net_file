# Учебный проект: формы и форматы передачи данных (02_forms)

Учебный HTTP-сервер на Java (Maven), реализующий задание Нетологии «1.2. Формы и форматы передачи данных»: обработка Query String, тела `x-www-form-urlencoded` и `multipart/form-data`.

Формулировка задачи и техническое задание — в каталоге [Docs/02_forms/](Docs/02_forms/README.md).

## Назначение проекта

- Один репозиторий с реализацией задания **02_forms** из курса «Web, Spring & Spring MVC».
- Код размещён в корне Maven-проекта (одно задание — без подкаталогов по задачам).
- Исходные формулировки заданий и материалы лежат в каталоге `Docs/`.

## Структура проекта

```
.
├── Docs/                    # Исходные задания и материалы
│   └── 02_forms/
│       └── README.md        # Текст задания 02_forms
├── src/main/java/ru/netology/forms/
│   ├── Main.java            # Точка входа, регистрация хендлеров, запуск сервера
│   ├── Server.java          # HTTP-сервер, пул потоков, поиск хендлера по пути без Query
│   ├── Handler.java         # Интерфейс обработчика запроса
│   ├── Request.java         # Модель запроса: Query, x-www-form-urlencoded, multipart
│   ├── Part.java            # Часть multipart (поле или файл)
│   └── MultipartParser.java # Разбор multipart/form-data (Commons FileUpload)
├── pom.xml
├── .gitignore
└── README.md
```

- **Маршрутизация:** хендлеры регистрируются в `Main` через `server.addHandler("GET"|"POST", path, handler)`. Поиск хендлера выполняется по **пути без Query String** (например, путь `/messages` обрабатывает и `/messages?last=10`).
- **Шаблоны и статика:** в задании только HTTP-сервер без HTML-шаблонов и статических файлов.

## Установка и запуск

### Требования

- Java 17+
- Maven 3.6+

### Установка зависимостей и сборка

```bash
mvn clean compile
```

### Запуск сервера

```bash
mvn exec:java
```

Сервер слушает порт **9999**.

### URL для проверки

- **GET с Query:**  
  `http://localhost:9999/messages?last=10`  
  Ожидание: ответ с текстом вида `GET /messages. Query last=10`.

- **POST x-www-form-urlencoded:**  
  ```bash
  curl -X POST -d "text=hello" http://localhost:9999/messages
  ```  
  Ожидание: ответ с текстом вида `POST /messages. text=hello`.

- **POST multipart/form-data:**  
  ```bash
  curl -X POST -F "text=multipart" http://localhost:9999/messages
  ```  
  Ожидание: ответ с текстом вида `POST /messages. text=multipart`.

## Основные сценарии тестирования

1. **Query-параметры:** GET `/messages?last=10` — хендлер получает путь `/messages` и параметр `last=10` через `request.getQueryParam("last")` и `request.getQueryParams()`.
2. **Хендлер по пути без Query:** один и тот же хендлер для `/messages` срабатывает и для `/messages?last=10`.
3. **x-www-form-urlencoded:** POST с телом `text=hello` — в хендлере доступны `request.getPostParam("text")` и `request.getPostParams()`.
4. **multipart/form-data:** POST с полем и/или файлом — в хендлере доступны `request.getPart("text")`, `request.getParts()`, различение полей и файлов через `Part.isFile()` и `Part.getFilename()`.

## Реализованная функциональность

- **Query (обязательно):** подключён Apache HttpComponents (httpcore5), разбор Query String через `URLEncodedUtils`, методы `Request.getQueryParam(String name)` и `Request.getQueryParams()`. Поиск хендлера только по пути (без query).
- **x-www-form-urlencoded (со звёздочкой):** разбор тела через `WWWFormCodec`, методы `Request.getPostParam(String name)` и `Request.getPostParams()` с учётом нескольких значений одного имени.
- **multipart/form-data (со звёздочкой):** разбор через Apache Commons FileUpload, методы `Request.getPart(String name)` и `Request.getParts()`, класс `Part` с признаком файла и именем файла.

## Основные классы, методы и переменные

| Элемент | Назначение | Пример использования |
|--------|------------|----------------------|
| `Request.getPath()` | Путь запроса без Query String (для сопоставления с хендлерами) | `request.getPath()` → `"/messages"` |
| `Request.getQueryParam(String name)` | Первое значение параметра Query String с именем `name` | `request.getQueryParam("last")` → `Optional.of("10")` |
| `Request.getQueryParams()` | Все параметры Query: имя → список значений | `request.getQueryParams().get("last")` → `["10"]` |
| `Request.getPostParam(String name)` | Первое значение параметра тела (x-www-form-urlencoded) | `request.getPostParam("text")` → `Optional.of("hello")` |
| `Request.getPostParams()` | Все параметры тела: имя → список значений | `request.getPostParams()` |
| `Request.getPart(String name)` | Первая часть multipart с именем `name` | `request.getPart("file")` → `Optional<Part>` |
| `Request.getParts()` | Все части multipart (поля и файлы) | `request.getParts()` |
| `Part.isFile()` | Является ли часть загруженным файлом | `part.isFile()` → `true`/`false` |
| `Part.getFilename()` | Имя файла (для файловых частей) | `part.getFilename()` → `Optional.of("file.txt")` |
| `Part.getContent()` | Содержимое части в байтах | `part.getContent()` |
| `Server.addHandler(String method, String path, Handler handler)` | Регистрация обработчика по методу и пути | `server.addHandler("GET", "/messages", handler)` |
| `Server.listen(int port)` | Запуск сервера на порту | `server.listen(9999)` |
| `Handler.handle(Request request, BufferedOutputStream responseStream)` | Обработка запроса и запись ответа | реализация в лямбде или классе |

## История версий

- **1.0** — реализация задания 02_forms: Query, x-www-form-urlencoded, multipart/form-data; Maven-проект, сервер с пулом потоков и хендлерами по методу и пути.
