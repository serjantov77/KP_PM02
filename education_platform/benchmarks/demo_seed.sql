-- SQL Editor DBeaver: выполнить весь скрипт в базе education_platform после Flyway V1.
-- Данные и учётные записи предназначены для закрытой учебной демонстрации.
-- Учётные записи: admin, student01 … student29.
-- При ошибке в DBeaver выполните ROLLBACK в том же соединении.
BEGIN ISOLATION LEVEL READ COMMITTED;
-- Использовать активную схему с таблицами Flyway (для этой версии kp_thymeleaf).
SELECT set_config('search_path', format('pg_catalog, %I', current_schema()), true);
SET LOCAL lock_timeout = '5s';

DO $demo$
DECLARE
    demo_names constant text[] := ARRAY[
        'Гилязов Ильмаз Илнурович',
        'Гилязов Ильмаз Илнурович',
        'Громова Елена Вадимовна',
        'Смирнов Алексей Петрович',
        'Морозова Мария Игоревна',
        'Гарипов Тимур Ринатович',
        'Никитина Вера Андреевна',
        'Мельников Илья Денисович',
        'Волкова Елизавета Олеговна',
        'Андреев Михаил Юрьевич',
        'Каримова Алина Рустемовна',
        'Петров Антон Викторович',
        'Кузнецова Полина Алексеевна',
        'Орлов Матвей Иванович',
        'Фёдорова Дарья Михайловна',
        'Ковалёв Георгий Ильич',
        'Иванова Анна Павловна',
        'Тихонов Даниил Олегович',
        'Богданова Ева Константиновна',
        'Ахметов Марат Айдарович',
        'Захарова Софья Витальевна',
        'Белов Никита Романович',
        'Павлова Валерия Артуровна',
        'Ермаков Владислав Игоревич',
        'Лебедева Алиса Максимовна',
        'Мартынов Кирилл Сергеевич',
        'Соколова Анастасия Петровна',
        'Александров Егор Антонович',
        'Сафина Дина Рамилевна',
        'Лазарев Андрей Борисович'
    ];
    demo_hashes constant text[] := ARRAY[
        '$2a$10$qjU49ea0w3fp97O2XyFHd.CjkeYxa7PKnf3.ZVH8qvStkQ75eadfS',
        '$2a$10$vhJcJPpt8uVNB7J3ib7MvujaqX5FpTrJUsXE9CN.aGi8WJ4ARpMnu',
        '$2a$10$S1c7TUvYJovkqPqrIuWpxeGhiqok7SjvlRPSRX3R2XnOCSVf7I0pK',
        '$2a$10$CdbbqOTyvckPGmXk7VvrdOBoxshHty0TOSfMvX/WtiaTbskEYqBRu',
        '$2a$10$ksDRR34dyl5WZ1dlOZ8b8euZonZJYdWaLcFkmbSuN4qzHfo/VAjfu',
        '$2a$10$KUzFMI3YrSivFYdUdRdhWuRdWRazYvvpUZTt0xf36Mr4wTwtlGSQm',
        '$2a$10$gZxjXnSy/fWgPffz59LEJu4E.8.yoxYxUcqH1RdwLyabjIQSvGzSm',
        '$2a$10$M2r7eJQGnnYSQ00ZQdBhQuaeqb/QUJmbBAdikGI/Fs33eNzdamhuW',
        '$2a$10$XcPTmC4LZLBcP4rVcTbBluo5JJFgzTpkJ9BSAMUvYQXuUQm/w74.C',
        '$2a$10$HNDI5Cd6jvu7YLdjamPg..IBzY/8F65FvwGnwNmQlqSStQiOoPQne',
        '$2a$10$bBq3ZcF1Txjapy1CE9A09eLGRlLSYy2X83RMkV3Yt/YQX4rrhdwSK',
        '$2a$10$t7SN4D7elvWU4P2q71OkCuuBr9xGH.z93/hvvVv3EZoQWzbd7LhQG',
        '$2a$10$r1qyFwBumakudNbRpWJTBOFql/rsTXr3V3o/nxD0kDZwME6y.cJ/m',
        '$2a$10$9TgiPXAxSfglgxKYMIjxg.41PkjXQkOGrKO59Jt3/4UJjB28x8a5i',
        '$2a$10$FZhQq/fEr6b5oTPm4KAEiOhS.cjQma3CKvFvZ.PLGiwEi5rB3v2w.',
        '$2a$10$fKovtS3mapygcNWW6FNNqOgmjx9L4.eHLju923rV2GeG16f/mhY3q',
        '$2a$10$sVFWXwnHD6VKrMsqgwjIRespYsTtOeAueK3V2n8g..svy1RE6lQDO',
        '$2a$10$Q2dqt/Ko2ozf2WjfXWRj0O5QvzrztoFrdZpE921ahkZR4AK.7Sime',
        '$2a$10$GFOBEBJS4RNdKGJxEYJZT.lb0Vw6BBWzaTHPQH/9ir/nh3jDv8gY6',
        '$2a$10$Dq08hLzwg4bdzBcdZkhxEe30waSxjbRRqwB1xMbI8akEP8QMGQyyq',
        '$2a$10$EraiNFNNIF00vzzsu4cPCODT6OF9rE/iAygTKdNlGRBiiYdUT3wG.',
        '$2a$10$qIRH.13CIN8Dh9BHKCt2Decngb2hGfy/3OJAcjB9z8Vur5vXMgbRO',
        '$2a$10$RdTrBACvzH5WsHdXNxzQJele4gthcfTnw9yIxn.YdA.qsjOdM/bvK',
        '$2a$10$YpZWsntbLHF9Ls6K48my8ukiizPbM0G0n23E2F0v4y5Iv6hOLn/ya',
        '$2a$10$CeIeEvWwkocysaZKRk5jQO61kNB679Rav2me7iXg9QlibHR2aOaTi',
        '$2a$10$T0iwjSc1Gdp/iB9RjedTkutvl04FIwutp5WOn1SCnSdOKeJTGCj0.',
        '$2a$10$Jo/hTsvyX1RIemZ.1ay8COXGSaxRKZlKA0/UNuT.cKIPFDePHGwNa',
        '$2a$10$XgAuV/78Uaj0hEs/4.5BrefP.lUGRXMEoCowrcwC7sMMAT.0Pgy3K',
        '$2a$10$ZlUt2AxGJuu2KA0ywlGwF.duSNc.pXOizpjZkRrXE9Ea4nP3aLeNS',
        '$2a$10$F/.yndLorMW/XMOwxqun4Occj3o..onXYLTYzUsDuzTo9mb9tggti'
    ];
    -- Точный набор Character.isWhitespace для Java String.strip().
    java_space constant text := U&'\0009\000A\000B\000C\000D\001C\001D\001E\001F\0020\1680\2000\2001\2002\2003\2004\2005\2006\2008\2009\200A\2028\2029\205F\3000';
    course_ids bigint[] := array_fill(NULL::bigint, ARRAY[10]);
    published_slots constant int[] := ARRAY[1,2,3,4,5,6,7,10];
    course_titles constant text[] := ARRAY[
        'Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных', 'JOIN и агрегатные функции',
        'Подзапросы и CTE', 'Индексы и оптимизация SQL', 'Основы Java',
        'Объектно-ориентированная Java', 'Коллекции Java', 'Практика SQL и Java'
    ];
    -- По одному разобранному примеру на урок: код, ожидаемый результат и объяснение.
    -- Порядок соответствует слотам курсов и позициям уроков.
    worked constant text[][] := ARRAY[
        ['SELECT 8 + 4;', '12', 'Сначала вычисляется выражение, а затем SQL выводит одну строку без обращения к таблице.'],
        ['SELECT (4 + 2) * 3;', '18', 'Скобки заставляют сначала сложить числа. Без скобок умножение выполнилось бы раньше сложения.'],
        ['SELECT 9 / 4;', '2', 'Оба операнда имеют целый тип. Частное приводится к целому с округлением к нулю.'],
        ['SELECT 9::numeric / 4;', '2,25 (числовое значение)', 'Один аргумент имеет тип numeric, поэтому дробная часть сохраняется.'],
        ['SELECT upper(''java'');', 'JAVA', 'Функция возвращает новое текстовое значение в верхнем регистре.'],
        ['SELECT ''Java'' || '' 21'';', 'Java 21', 'Оператор соединяет строки дословно. Пробел входит во второй литерал.'],
        ['SELECT 7 > 10;', 'false', 'Оператор сравнивает два числа и возвращает булево значение.'],
        ['SELECT 42 IS NULL, NULL IS NULL;', 'false и true', 'Проверка IS NULL всегда отвечает на вопрос о наличии значения. Сравнение через = работает иначе.'],
        ['SELECT n FROM (VALUES (7), (9)) AS x(n) WHERE n > 7;', '9', 'Псевдоним x(n) даёт имя набору и столбцу. WHERE пропускает только строку, для которой условие истинно.'],
        ['SELECT n FROM (VALUES (9), (3), (6)) AS x(n) ORDER BY n DESC LIMIT 1;', '9', 'Сначала строки упорядочиваются от большего к меньшему, затем LIMIT оставляет первую.'],
        ['SELECT ''17''::integer + 1;', '18', 'Приведение выполняется до сложения. Строку с посторонними символами к integer привести нельзя.'],
        ['SELECT round(6.784, 2);', '6,78 (числовое значение)', 'Второй аргумент задаёт число знаков после запятой. Здесь третья десятичная цифра не увеличивает вторую.'],
        ['SELECT DATE ''2026-11-29'' + 3;', '2026-12-02', 'Прибавление календарных дней учитывает переход между месяцами.'],
        ['SELECT DATE ''2026-11-01'' + INTERVAL ''30 minutes'';', '2026-11-01 00:30:00', 'Дата становится отметкой времени с исходным временем 00:00. Интервал добавляет тридцать минут.'],
        ['SELECT EXTRACT(DAY FROM DATE ''2026-12-09'');', '9', 'DAY извлекает день месяца. Для извлечения номера месяца используют MONTH.'],
        ['SELECT date_trunc(''month'', TIMESTAMP ''2026-10-12 08:15:00'');', '2026-10-01 00:00:00', 'Усечение возвращает начало месяца с сохранением типа даты и времени.'],
        ['SELECT ''{"language":"Java"}''::jsonb ->> ''language'';', 'Java', 'Две угловые скобки в операторе означают выдачу текста без JSON-кавычек.'],
        ['SELECT ''{"attempts":2}''::jsonb ? ''score'';', 'false', 'Ключ score отсутствует на верхнем уровне. Значение другого ключа на результат не влияет.'],
        ['SELECT cardinality(ARRAY[2, 4, 4, 8]);', '4', 'Повторы считаются. Функция измеряет размер массива, а не количество различных элементов.'],
        ['SELECT 7 = ANY(ARRAY[3, 5, 9]);', 'false', 'Результат был бы true, если бы хотя бы одно сравнение с элементом массива было истинным.'],
        ['SELECT count(DISTINCT id) FROM (VALUES (3), (3), (8)) AS u(id);', '2', 'DISTINCT убирает повтор значения 3 перед подсчётом.'],
        ['SELECT count(*) FROM (VALUES (3), (3), (8)) AS u(id);', '3', 'Все строки учитываются. Сравнение с количеством различных ID обнаруживает повторы.'],
        ['SELECT EXISTS (SELECT 1 FROM (VALUES (5), (7)) AS c(id) WHERE id = 5);', 'true', 'Достаточно одной строки с родительским ID. Содержимое списка SELECT внутри EXISTS неважно.'],
        ['SELECT NOT EXISTS (SELECT 1 FROM (VALUES (5), (7)) AS c(id) WHERE id = 9);', 'true', 'Отсутствие строки делает EXISTS ложным, а NOT EXISTS истинным.'],
        ['SELECT COALESCE(NULL, ''Без названия'');', 'Без названия', 'COALESCE возвращает первый аргумент, который не равен NULL.'],
        ['SELECT NULLIF(''черновик'', ''черновик'');', 'NULL', 'При равных аргументах NULLIF возвращает отсутствие значения, а при разных — первый аргумент.'],
        ['SELECT split_part(''java,sql'', '','', 2);', 'sql', 'Нумерация частей начинается с единицы. Вторая часть идёт после разделителя.'],
        ['SELECT count(*) FROM (VALUES (''sql''), (''java''), (''git'')) AS tags(tag);', '3', 'Каждый тег представлен собственной строкой, которую впоследствии можно связать с курсом.'],
        ['SELECT count(*) FILTER (WHERE ok) FROM (VALUES (false), (true), (false)) AS votes(ok);', '1', 'Фильтр агрегата считает только истинные записи. Все исходные строки по-прежнему существуют.'],
        ['SELECT sum(n) FROM (VALUES (5), (6)) AS facts(n);', '11', 'Сумма получена из двух исходных фактов. При изменении факта сохранённая копия суммы может устареть.'],
        ['SELECT count(*) FROM (VALUES (1), (3)) AS a(id) JOIN (VALUES (3)) AS b(id) ON a.id = b.id;', '1', 'Ключ 3 присутствует с обеих сторон. Ключ 1 не образует пары.'],
        ['SELECT count(*) FROM (VALUES (4), (6)) AS a(id) JOIN (VALUES (9)) AS b(id) ON a.id = b.id;', '0', 'Пересечение ключей пусто, но агрегат COUNT всё равно выдаёт одну строку.'],
        ['SELECT count(*) FROM (VALUES (3), (5)) AS a(id) LEFT JOIN (VALUES (5)) AS b(id) ON a.id = b.id;', '2', 'Строка для ключа 3 сохраняется с NULL в столбцах b. Её тоже считает COUNT(*).'],
        ['SELECT count(b.id) FROM (VALUES (3), (5)) AS a(id) LEFT JOIN (VALUES (5)) AS b(id) ON a.id = b.id;', '1', 'Ключ правой стороны отсутствует у одной строки. COUNT(b.id) пропускает NULL.'],
        ['SELECT avg(n) FROM (VALUES (4), (8), (NULL)) AS x(n);', '6', 'Делим сумму 12 на два известных значения. NULL не превращается в ноль.'],
        ['SELECT max(n) - min(n) FROM (VALUES (1), (3), (9)) AS x(n);', '8', 'Агрегаты находят границы независимо от порядка строк. Разница равна 9 − 1.'],
        ['SELECT k, count(*) FROM (VALUES (3), (4), (3)) AS x(k) GROUP BY k ORDER BY k;', '(3, 2) и (4, 1)', 'Первая группа получает две строки, вторая — одну. ORDER BY здесь отвечает только за порядок выдачи.'],
        ['SELECT k FROM (VALUES (7), (7), (9)) AS x(k) GROUP BY k HAVING count(*) > 1;', '7', 'HAVING исключает группы после того, как для них получено количество строк.'],
        ['SELECT count(*) FILTER (WHERE n > 0) FROM (VALUES (-1), (3), (6)) AS x(n);', '2', 'В агрегат попадают положительные значения 3 и 6.'],
        ['SELECT count(DISTINCT n) FROM (VALUES (4), (4), (7), (7)) AS x(n);', '2', 'В аргументе агрегата остаются 4 и 7.'],
        ['SELECT (SELECT 6) * 2;', '12', 'Внутренний SELECT даёт одно значение. Внешнее выражение использует его как операнд.'],
        ['SELECT 5 > (SELECT max(n) FROM (VALUES (2), (7)) AS x(n));', 'false', 'Подзапрос возвращает максимум 7, затем выполняется сравнение.'],
        ['SELECT EXISTS (SELECT 1 FROM (VALUES (3), (8)) AS x(n) WHERE n = 8);', 'true', 'Во вложенной выборке есть строка с 8, поэтому проверка проходит.'],
        ['SELECT NOT EXISTS (SELECT 1 FROM (VALUES (3), (8)) AS x(n) WHERE n = 3);', 'false', 'Строка с 3 найдена. NOT меняет истинный результат EXISTS на ложный.'],
        ['WITH numbers(n) AS (VALUES (5), (9)) SELECT sum(n) FROM numbers;', '14', 'Имя numbers доступно основному SELECT только в пределах этой инструкции.'],
        ['WITH numbers(n) AS (VALUES (5), (9)) SELECT count(*) FROM numbers WHERE n > 6;', '1', 'Основной запрос отбирает значение 9 из именованного набора.'],
        ['WITH base(n) AS (VALUES (4)), doubled(n) AS (SELECT n * 2 FROM base) SELECT n FROM doubled;', '8', 'Второй CTE читает base. Итоговый SELECT обращается к результату преобразования.'],
        ['WITH base(n) AS (VALUES (4), (5)), doubled(n) AS (SELECT n * 2 FROM base) SELECT sum(n) FROM doubled;', '18', 'Сначала получаем 8 и 10, затем агрегируем значения.'],
        ['WITH RECURSIVE seq(n) AS (VALUES (1) UNION ALL SELECT n + 1 FROM seq WHERE n < 5) SELECT max(n) FROM seq;', '5', 'Рекурсия добавляет 2, 3, 4 и 5. При n = 5 условие следующего шага уже ложно.'],
        ['WITH RECURSIVE seq(n) AS (VALUES (1) UNION ALL SELECT n + 1 FROM seq WHERE n < 4) SELECT sum(n) FROM seq;', '10', 'В сумму входят начальная единица и три следующих числа.'],
        ['SELECT id FROM (VALUES (3), (8), (9)) AS x(id) WHERE id = 8;', '8', 'Столбец остаётся без функции или преобразования. Для реальной таблицы это подходящая форма предиката по B-tree.'],
        ['SELECT count(*) FROM (VALUES (2), (6), (8), (9)) AS x(id) WHERE id >= 6 AND id < 9;', '2', 'Нижняя граница включена, верхняя исключена. В диапазоне 6 и 8.'],
        ['SELECT DATE ''2026-12-01'' >= DATE ''2026-12-01'';', 'true', 'Равенство покрывается оператором >=. Запись на нижней границе попадёт в диапазон.'],
        ['SELECT DATE ''2027-01-01'' < DATE ''2027-01-01'';', 'false', 'Строгое сравнение исключает верхнюю границу, поэтому соседние интервалы не перекрываются.'],
        ['SELECT id FROM (VALUES (3, 7), (4, 7)) AS x(id, tick) ORDER BY tick DESC, id DESC LIMIT 1;', '4', 'У времени ничья. Из двух ID первым идёт больший.'],
        ['SELECT id FROM (VALUES (3, 7), (4, 7)) AS x(id, tick) ORDER BY tick DESC, id DESC LIMIT 1 OFFSET 1;', '3', 'OFFSET пропускает строку с 4. Стабильная сортировка делает вторую позицию однозначной.'],
        ['SELECT count(*) FROM (VALUES (true), (false), (false)) AS x(ok) WHERE ok;', '1', 'На реальной таблице предикат WHERE ok позволяет рассмотреть индекс с таким же условием.'],
        ['SELECT count(*) FROM (VALUES (true), (false), (false)) AS x(ok) WHERE NOT ok;', '2', 'Принятые строки сюда не входят. Индекс с условием WHERE ok эту выборку не обслужит.'],
        ['SELECT count(*) FROM generate_series(1, 8) AS s(n) WHERE n = 5;', '1', 'Равенство оставляет одну строку. Скорость реального запроса зависит также от размера таблицы и плана.'],
        ['SELECT count(*) FROM generate_series(1, 8) AS s(n) WHERE n >= 3;', '6', 'Из ряда остаются 3–8. Чем больше доля выбранных строк, тем меньше потенциальная польза индекса.'],
        ['int sum = 6 + 7;', 'sum = 13', 'Литералы без суффикса здесь имеют тип int. Результат тоже int.'],
        ['long total = 2147483647L + 2;', 'total = 2147483649', 'Первый операнд уже long, поэтому сложение выполняется с расширенным диапазоном.'],
        ['int quotient = 23 / 5;', 'quotient = 4', 'Целочисленное деление отбрасывает дробную часть, а не округляет к ближайшему целому.'],
        ['int remainder = 23 % 5;', 'remainder = 3', 'Остаток дополняет четыре полные группы по пять до исходного значения.'],
        ['boolean greater = 3 > 6;', 'greater = false', 'Оператор сравнивает значения, а переменная хранит результат проверки.'],
        ['int biggest = 6 > 3 ? 6 : 3;', 'biggest = 6', 'Условие истинно, поэтому берётся значение сразу после знака вопроса.'],
        ['int length = "Java 21".length();', 'length = 7', 'Пробел также учитывается. Для символов вне BMP length может считать по две единицы UTF-16.'],
        ['boolean same = "Java".equals("JAVA");', 'same = false', 'Метод сравнивает содержимое с учётом регистра.'],
        ['boolean ready = (8 > 3) && (2 == 2);', 'ready = true', 'Обе части истинны. Если левая часть была бы ложной, правая не вычислялась бы.'],
        [E'int divisor = 0;\nboolean safe = (1 < 2) || (10 / divisor > 0);', 'safe = true, исключения нет', 'Правая часть не вычисляется, потому что результат уже определён левой частью.'],
        ['Integer score = Integer.valueOf(18);', 'score = 18', 'Обёртка полезна там, где API ожидает ссылочный объект, например в `List<Integer>`.'],
        ['boolean same = Integer.valueOf(50).equals(Integer.valueOf(50));', 'same = true', 'Равенство определяется по числовому содержимому. Код не зависит от того, совпали ли ссылки.'],
        [E'java.util.List<String> values = java.util.List.of("SQL", "Java");\nint size = values.size();', 'size = 2', 'Код обращается к методу интерфейса List. Знание конкретного класса списка не требуется.'],
        ['boolean empty = java.util.List.of("SQL").isEmpty();', 'empty = false', 'isEmpty уже выражает нужную проверку. Сравнение size с нулём здесь избыточно.'],
        ['boolean sequence = "Java" instanceof CharSequence;', 'sequence = true', 'String реализует CharSequence. Для null проверка instanceof дала бы false.'],
        ['int length = ((CharSequence) "Java").length();', 'length = 4', 'После приведения доступен метод length интерфейса, а содержимое строки сохраняется.'],
        ['boolean missing = java.util.Objects.isNull("SQL");', 'missing = false', 'Строка является объектом. Проверка не оценивает длину или содержимое.'],
        ['boolean same = java.util.Objects.equals(null, null);', 'same = true', 'Статический метод обрабатывает два null без вызова метода у отсутствующего объекта.'],
        ['String topic = new StringBuilder("SQL").toString();', 'topic = "SQL"', 'Построитель возвращает строковое представление текущего содержимого.'],
        ['String topic = new StringBuilder("Java").append(" 21").toString();', 'topic = "Java 21"', 'append изменяет построитель и возвращает его, поэтому следующим вызовом можно получить строку.'],
        ['String first = java.util.List.of("БД", "Код").get(0);', 'first = "БД"', 'Первый элемент находится под индексом 0. Список сохраняет порядок аргументов.'],
        ['String second = java.util.List.of("БД", "Код", "Тесты").get(1);', 'second = "Код"', 'Индекс 1 обозначает второй элемент. Допустимые индексы лежат от нуля до size − 1.'],
        ['boolean present = java.util.Set.of(2, 4, 8).contains(4);', 'present = true', 'Для проверки принадлежности множества не нужно знать индексы или порядок элементов.'],
        ['int size = java.util.Set.of(1, 3, 5, 7).size();', 'size = 4', 'Все четыре значения различны. Повтор аргумента при создании Set.of привёл бы к исключению.'],
        ['Integer count = java.util.Map.of("java", 4).get("java");', 'count = 4', 'Метод ищет пару по ключу. Для отсутствующего ключа get вернул бы null.'],
        ['int count = java.util.Map.of("java", 4).getOrDefault("sql", 2);', 'count = 2', 'Ключа sql нет, поэтому метод возвращает явно заданное запасное значение.'],
        ['boolean present = java.util.Map.of("java", "medium").containsKey("medium");', 'present = false', 'medium хранится как значение, а не как ключ.'],
        ['boolean present = java.util.Map.of("java", "medium").containsValue("medium");', 'present = true', 'При проверке значения ключ java не участвует в сравнении.'],
        ['long count = java.util.stream.IntStream.of(3, 4, 6).filter(n -> n % 2 == 0).count();', 'count = 2', 'Фильтр пропускает 4 и 6. Терминальная операция count возвращает long.'],
        ['int sum = java.util.stream.IntStream.of(2, 5).map(n -> n + 1).sum();', 'sum = 9', 'После преобразования поток содержит 3 и 6. Терминальная операция суммирует эти числа.'],
        ['SELECT 100.0 * 2 / 3;', 'Приблизительно 66,67 % при округлении до двух знаков', 'Десятичный литерал делает вычисление числовым с дробной частью. Запрос не округляет до двух знаков.'],
        ['int percent = 100 * 2 / 3;', 'percent = 66', 'Операнды целые, поэтому дробная часть отбрасывается. Порядок умножения и деления влияет на результат.'],
        ['SELECT char_length(''SQL?'');', '4', 'Знак вопроса — четвёртый символ. Длина в байтах может отличаться для не-ASCII текста.'],
        ['int units = "🚀".length();', 'units = 2', 'Ракета кодируется суррогатной парой. Метод length считает две кодовые единицы, хотя символ один.'],
        ['SELECT COALESCE(NULL, 5);', '5', 'Когда первое значение отсутствует, SQL переходит к следующему аргументу COALESCE.'],
        ['int value = java.util.Optional.<Integer>empty().orElse(7);', 'value = 7', 'Пустой Optional возвращает значение из orElse. Тип Integer указан явно, чтобы сохранить нужный тип результата.'],
        ['SELECT CASE WHEN 4 = 6 THEN ''ACCEPTED'' ELSE ''INCORRECT'' END;', 'INCORRECT', 'Условие ложно, поэтому выбирается ветвь ELSE.'],
        ['String verdict = 4 == 6 ? "ACCEPTED" : "INCORRECT";', 'verdict = "INCORRECT"', 'Java использует == для сравнения чисел. Ложное условие выбирает выражение после двоеточия.'],
        ['SELECT count(*) FROM (VALUES (3), (4), (5)) AS x(n) WHERE n > 3;', '2', 'WHERE оставляет строки с 4 и 5. COUNT(*) считает оставшиеся строки.'],
        ['long count = java.util.stream.IntStream.of(3, 4, 5).filter(n -> n > 3).count();', 'count = 2', 'Фильтр отбирает 4 и 5 как элементы потока. Подсчёт запускает обработку потока.']
    ];
    demo_logins text[];
    new_keys text[];
    new_counts bigint[];
    existing_batch boolean;
    matched_attempts int;
    matched_progress int;
    c record;
    topic record;
    variant record;
    pair record;
    practice record;
    course_id_value bigint;
    lesson_id_value bigint;
    user_id_value bigint;
    expression text;
    first_answer text;
    second_answer text;
    question text;
    previous_code text;
    current_code text;
    correct_first boolean;
    correct_second boolean;
    inserted_progress int;
    source_language text;
    lesson_position int;
    formatted_theory text;
    example_code text;
    example_result text;
    example_explanation text;
BEGIN
    IF current_database() <> 'education_platform' THEN
        RAISE EXCEPTION 'Демонстрационное наполнение требует базу education_platform. Текущая база: %', current_database();
    END IF;

    -- Сериализует проверку маркеров и запись. SELECT других соединений остаётся доступен.
    LOCK TABLE users, courses, lessons, tasks, attempts, progress IN SHARE ROW EXCLUSIVE MODE;
    SELECT ARRAY['admin'] || array_agg(format('student%s', lpad(n::text, 2, '0')) ORDER BY n)
    INTO demo_logins
    FROM generate_series(1, 29) AS series(n);
    SELECT array_agg(md5('kodpraktika.test/education/attempt/' || n)::uuid::text ORDER BY n)
    INTO new_keys FROM generate_series(1, 600) AS series(n);
    new_counts := ARRAY[
        (SELECT count(*) FROM users WHERE login = ANY (demo_logins)),
        (SELECT count(*) FROM courses WHERE title = ANY (course_titles)),
        (SELECT count(*) FROM attempts WHERE idempotency_key = ANY (new_keys))
    ];
    existing_batch := new_counts = ARRAY[30,10,600]::bigint[];
    IF NOT existing_batch AND new_counts <> ARRAY[0,0,0]::bigint[] THEN
        RAISE EXCEPTION 'Неполный набор или конфликт имён. Пользователи, курсы, попытки: %. Изменений нет.', new_counts;
    END IF;
    IF existing_batch THEN
        IF (SELECT count(DISTINCT title) FROM courses WHERE title = ANY (course_titles)) <> 10
            OR (SELECT count(*) FROM users u JOIN unnest(demo_logins) WITH ORDINALITY AS e(login, n) USING (login)
                WHERE u.role = CASE WHEN e.n = 1 THEN 'ADMIN' ELSE 'STUDENT' END
                  AND u.full_name = demo_names[e.n] AND u.password_hash = demo_hashes[e.n]) <> 30 THEN
            RAISE EXCEPTION 'Курсы или учётные записи не совпадают с исходным набором. Изменений нет.';
        END IF;

        -- Каждую попытку сверяем с точным студентом, курсом, уроком и задачей.
        WITH expected AS (
            SELECT idx, 1 + (idx - 1) / 24 AS student, (idx - 1) / 12 % 2 AS stage,
                   (idx - 1) % 12 / 4 AS lesson_step, 1 + (idx - 1) % 4 / 2 AS task_order
            FROM generate_series(1, 600) AS series(idx)
        ), matched AS (
            SELECT a.id, a.user_id, l.course_id
            FROM expected e JOIN attempts a ON a.idempotency_key = new_keys[e.idx]
            JOIN users u ON u.id = a.user_id AND u.login = demo_logins[e.student + 1]
            JOIN tasks t ON t.id = a.task_id AND t.order_num = e.task_order
            JOIN lessons l ON l.id = t.lesson_id AND l.order_num = 1 + (e.student - 1) % 4 + e.lesson_step
            JOIN courses pc ON pc.id = l.course_id AND pc.status = 'PUBLISHED'
                AND pc.title = course_titles[published_slots[1 + (e.student - 1 + 3 * e.stage) % 8]]
        )
        SELECT (SELECT count(*) FROM matched),
               (SELECT count(*) FROM (SELECT DISTINCT user_id, course_id FROM matched) AS pairs
                JOIN progress p USING (user_id, course_id))
        INTO matched_attempts, matched_progress;
        IF (matched_attempts, matched_progress) <> (600, 50) THEN
            RAISE EXCEPTION 'Связи попыток или прогресса не совпадают с ожидаемыми (%, %). Изменений нет.',
                matched_attempts, matched_progress;
        END IF;
    ELSE
        INSERT INTO users (login, full_name, password_hash, role)
        SELECT demo_logins[n], demo_names[n], demo_hashes[n],
               CASE WHEN n = 1 THEN 'ADMIN' ELSE 'STUDENT' END
        FROM generate_subscripts(demo_logins, 1) AS series(n);
    END IF;

    FOR c IN
        SELECT * FROM (VALUES
            (1, 'Основы SQL', 'От выборки отдельных значений до фильтрации, сортировки и обработки NULL. Примеры используют небольшие наборы данных VALUES.', 'SQL'),
            (2, 'PostgreSQL на практике', 'Типы, даты и JSONB в PostgreSQL. Уроки показывают, как явно задавать типы и писать предсказуемые выражения.', 'SQL'),
            (3, 'Проектирование баз данных', 'Ключи, зависимости и нормализация на примере учебного каталога. Задания проверяют свойства моделей без изменения схемы.', 'SQL'),
            (4, 'JOIN и агрегатные функции', 'Соединение небольших отношений, сохранение строк на левой стороне и корректный подсчёт с NULL.', 'SQL'),
            (5, 'Подзапросы и CTE', 'Скалярные подзапросы, EXISTS, многошаговый WITH и рекурсия с явным условием остановки.', 'SQL'),
            (6, 'Индексы и оптимизация SQL', 'Как писать предикаты для B-tree, использовать составные ключи и выбирать данные для постраничной выборки.', 'SQL'),
            (7, 'Основы Java', 'Выражения Java 21, примитивы, целочисленная арифметика, строки и булева логика в коротких фрагментах.', 'JAVA'),
            (8, 'Объектно-ориентированная Java', 'Контракт объекта, значения и ссылки, интерфейсы и безопасная работа с типами на небольших примерах.', 'JAVA'),
            (9, 'Коллекции Java', 'Выбор между списком, множеством и отображением. Примеры используют неизменяемые коллекции стандартной библиотеки.', 'JAVA'),
            (10, 'Практика SQL и Java', 'Смешанный курс связывает расчёты в PostgreSQL и преобразования в Java. Отдельные задания отрабатывают язык своего урока.', 'MIXED')
        ) AS source(slot, title, description, language)
    LOOP
        IF existing_batch THEN
            SELECT id INTO STRICT course_id_value FROM courses WHERE title = course_titles[c.slot];
        ELSE
            INSERT INTO courses (title, description, status)
            VALUES (course_titles[c.slot], c.description,
                    CASE WHEN c.slot = ANY (published_slots) THEN 'PUBLISHED' ELSE 'DRAFT' END)
            RETURNING id INTO course_id_value;
        END IF;
        course_ids[c.slot] := course_id_value;

        -- У каждой темы два урока с разными примерами. В каждом уроке два формата ответа.
        FOR topic IN
            SELECT * FROM (VALUES
                (1,1,'Выражения SELECT','Арифметика и приоритет','SELECT вычисляет список выражений. Скобки задают порядок вычисления, а псевдоним именует выходной столбец.','сложите 2 и 3','2 + 3','умножьте сумму 2 и 3 на 4','(2 + 3) * 4'),
                (1,2,'Числовые литералы','Целочисленное деление','Целочисленное деление в PostgreSQL отбрасывает дробную часть. Приведение одного операнда к numeric сохраняет дробную часть.','разделите 7 на 2 как целые','7 / 2','разделите 7 на 2, приведя 7 к numeric через ::','7::numeric / 2'),
                (1,3,'Текстовые значения','Сборка строки','Одинарные кавычки ограничивают строковый литерал. Оператор || объединяет строки, а upper возвращает строку в верхнем регистре.','примените upper к строке sql','upper(''sql'')','соедините литералы SQL и 101 через ||','''SQL'' || ''101'''),
                (1,4,'Булевы сравнения','Работа с NULL','Неизвестный результат сравнения с NULL отличается от FALSE. Для проверки отсутствия значения используется IS NULL.','сравните 4 с 2 оператором >','4 > 2','проверьте NULL через IS NULL','NULL IS NULL'),
                (1,5,'Отбор строк','Сортировка и LIMIT','WHERE фильтрует строки до вывода результата. LIMIT без ORDER BY не гарантирует, какая строка будет выбрана.','выберите число больше 1 из VALUES (1), (2) как s(n)','(SELECT n FROM (VALUES (1), (2)) AS s(n) WHERE n > 1)','выберите максимальное число из VALUES (2), (5), (1) через ORDER BY n DESC LIMIT 1','(SELECT n FROM (VALUES (2), (5), (1)) AS s(n) ORDER BY n DESC LIMIT 1)'),
                (2,1,'Приведение типов','Округление numeric','Приведение через :: — синтаксис PostgreSQL. У round для numeric можно явно указать число знаков после запятой.','приведите строку 42 к integer через ::','''42''::integer','округлите 12.345 до двух знаков','round(12.345, 2)'),
                (2,2,'Литерал DATE','Прибавление интервала','DATE представляет календарную дату. DATE плюс целое число даёт дату, а DATE плюс interval даёт timestamp.','прибавьте 7 дней целым числом к DATE 2026-11-01','DATE ''2026-11-01'' + 7','прибавьте интервал 2 hours к DATE 2026-11-01','DATE ''2026-11-01'' + INTERVAL ''2 hours'''),
                (2,3,'Извлечение части даты','Округление даты до месяца','EXTRACT возвращает отдельный компонент даты. date_trunc округляет timestamp вниз до границы выбранной единицы.','извлеките MONTH из DATE 2026-11-14','EXTRACT(MONTH FROM DATE ''2026-11-14'')','усеките TIMESTAMP 2026-11-14 08:15:00 до месяца','date_trunc(''month'', TIMESTAMP ''2026-11-14 08:15:00'')'),
                (2,4,'Получение значения JSONB','Проверка ключа JSONB','Оператор ->> извлекает текст, а ? проверяет наличие ключа верхнего уровня. Отсутствие ключа и JSON null — разные состояния.','извлеките name как текст из JSONB {"name":"SQL"}','''{"name":"SQL"}''::jsonb ->> ''name''','проверьте наличие ключа score в JSONB {"score":7}','''{"score":7}''::jsonb ? ''score'''),
                (2,5,'Длина массива PostgreSQL','Проверка элемента массива','ARRAY создаёт массив. cardinality возвращает общее число элементов. = ANY сравнивает скаляр с отдельными элементами массива.','посчитайте элементы ARRAY[10, 20, 30]','cardinality(ARRAY[10, 20, 30])','проверьте наличие 2 в ARRAY[1, 2, 5] через = ANY','2 = ANY(ARRAY[1, 2, 5])'),
                (3,1,'Первичный ключ','Проверка уникальности','Первичный ключ уникален и обязателен. COUNT(DISTINCT ...) позволяет посчитать число различных ненулевых значений перед выбором ключа.','посчитайте различные id в VALUES (1), (1), (2) как u(id)','(SELECT count(DISTINCT id) FROM (VALUES (1), (1), (2)) AS u(id))','посчитайте все строки тех же данных через count(*)','(SELECT count(*) FROM (VALUES (1), (1), (2)) AS u(id))'),
                (3,2,'Проверка внешнего ключа','Поиск отсутствующего родителя','Внешний ключ связывает ребёнка с существующим родителем. EXISTS моделирует проверку наличия соответствующей строки в учебном наборе.','проверьте EXISTS для id 2 в VALUES (1), (2) как c(id)','EXISTS (SELECT 1 FROM (VALUES (1), (2)) AS c(id) WHERE id = 2)','проверьте NOT EXISTS для id 9 в том же наборе','NOT EXISTS (SELECT 1 FROM (VALUES (1), (2)) AS c(id) WHERE id = 9)'),
                (3,3,'Обязательные поля','Пустое значение и NULL','NOT NULL запрещает NULL, но не пустой текст. COALESCE подставляет запасное значение, а NULLIF может превратить пустую строку в NULL.','подставьте DRAFT вместо NULL через COALESCE','COALESCE(NULL, ''DRAFT'')','превратите пустую строку в NULL через NULLIF','NULLIF('''', '''')'),
                (3,4,'Атомарные атрибуты','Отдельные значения отношения','Атомарность зависит от модели. Для поиска и связей отдельные значения тега полезно представлять отдельными строками, а не строкой через запятую.','извлеките первый фрагмент строки sql,java через split_part','split_part(''sql,java'', '','', 1)','посчитайте строки набора VALUES (sql), (java) с текстовыми литералами как tags(tag)','(SELECT count(*) FROM (VALUES (''sql''), (''java'')) AS tags(tag))'),
                (3,5,'Производные значения','Согласование агрегата','Производный показатель можно вычислить из фактов. Если хранить его для быстрого чтения, полезно сверять его с агрегатом исходных данных.','посчитайте TRUE в VALUES (true), (false), (true) через count(*) FILTER (WHERE ok)','(SELECT count(*) FILTER (WHERE ok) FROM (VALUES (true), (false), (true)) AS votes(ok))','получите сумму значений 3 и 4 через SUM по VALUES','(SELECT sum(n) FROM (VALUES (3), (4)) AS facts(n))'),
                (4,1,'Соединение INNER JOIN','Несовпадающие ключи','INNER JOIN сохраняет только пары с совпадением предиката. COUNT(*) показывает число совпавших пар, включая повторные совпадения.','посчитайте пары для VALUES (1), (2) как a(id) и VALUES (2) как b(id), используя JOIN ON a.id = b.id','(SELECT count(*) FROM (VALUES (1), (2)) AS a(id) JOIN (VALUES (2)) AS b(id) ON a.id = b.id)','повторите подсчёт, заменив правый набор на VALUES (3)','(SELECT count(*) FROM (VALUES (1), (2)) AS a(id) JOIN (VALUES (3)) AS b(id) ON a.id = b.id)'),
                (4,2,'Соединение LEFT JOIN','Подсчёт совпадений слева','LEFT JOIN сохраняет строки левой стороны, даже когда совпадения нет. COUNT правого ключа не учитывает подставленный NULL.','посчитайте count(*) для LEFT JOIN наборов a=(1),(2) и b=(2) по a.id = b.id','(SELECT count(*) FROM (VALUES (1), (2)) AS a(id) LEFT JOIN (VALUES (2)) AS b(id) ON a.id = b.id)','посчитайте count(b.id) в том же LEFT JOIN','(SELECT count(b.id) FROM (VALUES (1), (2)) AS a(id) LEFT JOIN (VALUES (2)) AS b(id) ON a.id = b.id)'),
                (4,3,'SUM и AVG','MIN и MAX','Агрегаты вычисляют результат по группе строк. AVG и SUM пропускают NULL, а MIN и MAX выбирают границы среди ненулевых значений.','найдите AVG для VALUES (2), (4), (NULL) как x(n)','(SELECT avg(n) FROM (VALUES (2), (4), (NULL)) AS x(n))','найдите разность MAX и MIN для набора 2, 5, 8','(SELECT max(n) - min(n) FROM (VALUES (2), (5), (8)) AS x(n))'),
                (4,4,'Группировка по значению','Фильтр групп HAVING','GROUP BY формирует группы. HAVING применяется к группам после агрегации и может использовать COUNT(*).','посчитайте строки группы k=1 из VALUES (1), (1), (2) через WHERE и GROUP BY k','(SELECT count(*) FROM (VALUES (1), (1), (2)) AS x(k) WHERE k = 1 GROUP BY k)','верните ключ группы с count(*) > 1 через HAVING в том же наборе','(SELECT k FROM (VALUES (1), (1), (2)) AS x(k) GROUP BY k HAVING count(*) > 1)'),
                (4,5,'Условный подсчёт','Удаление дублей в агрегате','FILTER ограничивает вход только конкретного агрегата. DISTINCT внутри агрегата удаляет повторы его аргумента.','посчитайте положительные числа 2, 0, 3 через FILTER (WHERE n > 0)','(SELECT count(*) FILTER (WHERE n > 0) FROM (VALUES (2), (0), (3)) AS x(n))','посчитайте разные числа из 2, 2, 3 через COUNT(DISTINCT n)','(SELECT count(DISTINCT n) FROM (VALUES (2), (2), (3)) AS x(n))'),
                (5,1,'Скалярный подзапрос','Сравнение с агрегатом','Скалярный подзапрос возвращает один столбец и не больше одной строки. Агрегат без GROUP BY даёт одну результирующую строку.','прибавьте 1 к подзапросу SELECT 4','(SELECT 4) + 1','сравните число 8 с максимальным из 2 и 6 через >','8 > (SELECT max(n) FROM (VALUES (2), (6)) AS x(n))'),
                (5,2,'EXISTS','Антиусловие NOT EXISTS','EXISTS проверяет, возвращает ли подзапрос хотя бы одну строку. Содержимое списка SELECT для проверки существования несущественно.','проверьте наличие n=4 в наборе (2), (4) через EXISTS','EXISTS (SELECT 1 FROM (VALUES (2), (4)) AS x(n) WHERE n = 4)','проверьте отсутствие n=7 через NOT EXISTS на том же наборе','NOT EXISTS (SELECT 1 FROM (VALUES (2), (4)) AS x(n) WHERE n = 7)'),
                (5,3,'Первое выражение WITH','Фильтрация результата CTE','WITH даёт имя промежуточному набору данных в пределах инструкции. Именованные этапы помогают читать запрос слева направо.','объявите WITH numbers(n) AS (VALUES (2), (4)) и посчитайте сумму n','(WITH numbers(n) AS (VALUES (2), (4)) SELECT sum(n) FROM numbers)','используйте тот же CTE и посчитайте числа n > 2','(WITH numbers(n) AS (VALUES (2), (4)) SELECT count(*) FROM numbers WHERE n > 2)'),
                (5,4,'Зависимые CTE','Агрегат после преобразования','Последующий CTE может читать предыдущий. Отдельный этап преобразования позволяет повторно использовать его результат в агрегатах.','создайте base(n) со значением 3 и doubled(n) как SELECT n * 2 FROM base, верните n','(WITH base(n) AS (VALUES (3)), doubled(n) AS (SELECT n * 2 FROM base) SELECT n FROM doubled)','используйте base(n) со значениями 3 и 4, верните сумму удвоенных n','(WITH base(n) AS (VALUES (3), (4)), doubled(n) AS (SELECT n * 2 FROM base) SELECT sum(n) FROM doubled)'),
                (5,5,'Рекурсивный WITH','Условие остановки рекурсии','Рекурсивный CTE объединяет начальную и рекурсивную части через UNION ALL. Ограничение в WHERE рекурсивной части завершает генерацию.','сгенерируйте ряд от 1 до 4 через WITH RECURSIVE seq(n), верните max(n)','(WITH RECURSIVE seq(n) AS (VALUES (1) UNION ALL SELECT n + 1 FROM seq WHERE n < 4) SELECT max(n) FROM seq)','сгенерируйте такой же ряд до 3 и верните sum(n)','(WITH RECURSIVE seq(n) AS (VALUES (1) UNION ALL SELECT n + 1 FROM seq WHERE n < 3) SELECT sum(n) FROM seq)'),
                (6,1,'Равенство и B-tree','Интервал значений','B-tree поддерживает проверки равенства и диапазоны. Сравнение исходного столбца с константами позволяет планировщику рассмотреть обычный индекс.','найдите id равный 2 в VALUES (1), (2), (3) как x(id)','(SELECT id FROM (VALUES (1), (2), (3)) AS x(id) WHERE id = 2)','посчитайте значения в диапазоне id >= 2 AND id < 4 на том же наборе','(SELECT count(*) FROM (VALUES (1), (2), (3)) AS x(id) WHERE id >= 2 AND id < 4)'),
                (6,2,'Предикат по дате','Правая граница диапазона','Полуоткрытый интервал [начало, конец) удобен для времени. Явные границы сохраняют исходный столбец слева от оператора сравнения.','проверьте DATE 2026-11-01 >= DATE 2026-11-01','DATE ''2026-11-01'' >= DATE ''2026-11-01''','проверьте DATE 2026-12-01 < DATE 2026-12-01','DATE ''2026-12-01'' < DATE ''2026-12-01'''),
                (6,3,'Упорядоченная история','Разрешение ничьей по ID','Для стабильной страницы истории при равном времени нужен второй ключ сортировки. ID позволяет сделать порядок однозначным.','выберите последний id по ORDER BY tick DESC, id DESC для VALUES (1,5), (2,5) как x(id,tick) с LIMIT 1','(SELECT id FROM (VALUES (1, 5), (2, 5)) AS x(id, tick) ORDER BY tick DESC, id DESC LIMIT 1)','для тех же строк верните вторую запись через LIMIT 1 OFFSET 1','(SELECT id FROM (VALUES (1, 5), (2, 5)) AS x(id, tick) ORDER BY tick DESC, id DESC LIMIT 1 OFFSET 1)'),
                (6,4,'Частичный индекс','Селективность предиката','Частичный индекс охватывает строки, удовлетворяющие предикату. Планировщик сможет использовать его, если условие запроса подразумевает предикат индекса.','посчитайте строки WHERE ok в VALUES (true), (false), (true) как x(ok)','(SELECT count(*) FROM (VALUES (true), (false), (true)) AS x(ok) WHERE ok)','посчитайте строки WHERE NOT ok на том же наборе','(SELECT count(*) FROM (VALUES (true), (false), (true)) AS x(ok) WHERE NOT ok)'),
                (6,5,'Объём чтения','Пороговая выборка','Селективный фильтр уменьшает число строк, которые нужно обработать. Последовательное сканирование часто дешевле индекса на маленьком отношении.','посчитайте n=3 в generate_series(1, 5) как s(n)','(SELECT count(*) FROM generate_series(1, 5) AS s(n) WHERE n = 3)','посчитайте n >= 2 для того же ряда','(SELECT count(*) FROM generate_series(1, 5) AS s(n) WHERE n >= 2)'),
                (7,1,'Примитивы Java','Длинные целые числа','Суффикс L делает литерал типом long. Тип операции определяется операндами, поэтому расширение результата после вычисления не исправляет переполнение int.','сложите целые 2 и 3','2 + 3','сложите 2147483647L и 1','2147483647L + 1'),
                (7,2,'Целочисленное деление','Остаток от деления','Операторы / и % дают частное и остаток. При целочисленных операндах частное округляется к нулю.','разделите 17 на 5 оператором /','17 / 5','найдите остаток от деления 17 на 5 через %','17 % 5'),
                (7,3,'Сравнение чисел','Тернарное выражение','Сравнения возвращают boolean. Тернарный оператор выбирает ровно одну ветвь на основе значения условия.','проверьте, что 8 больше 4','8 > 4','выберите больший литерал из 8 и 4 при помощи 8 > 4 ? ... : ...','8 > 4 ? 8 : 4'),
                (7,4,'Длина строки','Равенство строк','String.length измеряет число кодовых единиц UTF-16. String.equals сравнивает содержимое, в отличие от сравнения ссылок оператором ==.','получите длину строки "SQL" вызовом length','"SQL".length()','сравните строки "SQL" и "sql" вызовом equals на первой строке','"SQL".equals("sql")'),
                (7,5,'Булева логика','Короткое замыкание','&& вычисляет правую часть только при true слева, а || только при false. Заключите сравнения в скобки в учебной записи.','объедините (4 > 2) и (5 == 5) оператором &&','(4 > 2) && (5 == 5)','объедините (1 > 2) и (3 < 5) оператором ||','(1 > 2) || (3 < 5)'),
                (8,1,'Обёртка Integer','Сравнение объектов','Фабричный метод Integer.valueOf создаёт или возвращает существующую обёртку. Для равенства числовых значений используйте equals.','упакуйте число 42 через Integer.valueOf','Integer.valueOf(42)','сравните обёртки Integer для чисел 42 и 43 через equals','Integer.valueOf(42).equals(Integer.valueOf(43))'),
                (8,2,'Метод интерфейса List','Операция через контракт','Код может обращаться к коллекции через интерфейс. Методы size и isEmpty выражают разные вопросы о состоянии коллекции.','узнайте размер java.util.List.of(4, 8)','java.util.List.of(4, 8).size()','проверьте пустоту java.util.List.of()','java.util.List.of().isEmpty()'),
                (8,3,'Проверка типа','Извлечение значения из объекта','instanceof проверяет совместимость объекта с типом. Явное приведение ссылки позволяет использовать интерфейс известного объекта.','проверьте, является ли строка "код" экземпляром CharSequence','"код" instanceof CharSequence','приведите строку "код" к CharSequence в скобках и вызовите length','((CharSequence) "код").length()'),
                (8,4,'Семантика отсутствия','Равенство с учётом null','Objects.isNull явно проверяет отсутствие ссылки. Objects.equals корректно сравнивает два значения даже при наличии null.','проверьте null через java.util.Objects.isNull','java.util.Objects.isNull(null)','сравните null и строку "draft" через java.util.Objects.equals','java.util.Objects.equals(null, "draft")'),
                (8,5,'Фабрика StringBuilder','Метод построения строки','StringBuilder моделирует изменяемый объект с последовательностью операций. append возвращает сам построитель, а toString создаёт результат.','создайте StringBuilder со строкой "Java" и вызовите toString','new StringBuilder("Java").toString()','создайте StringBuilder со строкой "SQL", добавьте " и Java" и вызовите toString','new StringBuilder("SQL").append(" и Java").toString()'),
                (9,1,'Порядок List','Индекс элемента списка','Список хранит порядок элементов и допускает повторы. Индекс первого элемента равен нулю.','выберите первый элемент java.util.List.of("SQL", "Java") через get','java.util.List.of("SQL", "Java").get(0)','выберите второй элемент того же списка','java.util.List.of("SQL", "Java").get(1)'),
                (9,2,'Проверка в Set','Размер множества','Множество отвечает на вопрос о принадлежности элемента. Set.of отклоняет дубликаты при создании и не обещает порядок итерации.','проверьте число 3 в java.util.Set.of(2, 3, 5) через contains','java.util.Set.of(2, 3, 5).contains(3)','получите размер java.util.Set.of(2, 3, 5)','java.util.Set.of(2, 3, 5).size()'),
                (9,3,'Доступ по ключу Map','Значение по умолчанию','Map связывает ключ со значением. getOrDefault возвращает запасной результат при отсутствующем ключе.','прочитайте значение по ключу "sql" в java.util.Map.of("sql", 2)','java.util.Map.of("sql", 2).get("sql")','получите значение по ключу "java" с умолчанием 0 в том же Map','java.util.Map.of("sql", 2).getOrDefault("java", 0)'),
                (9,4,'Проверка ключа','Проверка значения','containsKey проверяет наличие ключа. containsValue ищет значение и отвечает на другой вопрос, даже если типы ключей и значений совпадают.','проверьте ключ "sql" в java.util.Map.of("sql", "easy")','java.util.Map.of("sql", "easy").containsKey("sql")','проверьте значение "easy" в той же Map','java.util.Map.of("sql", "easy").containsValue("easy")'),
                (9,5,'Фильтрация Stream','Агрегация IntStream','Операции filter и map формируют поток. Терминальные операции count и sum вычисляют итоговый результат.','посчитайте чётные числа в IntStream.of(1, 2, 4) через filter с выражением n % 2 == 0 и count','java.util.stream.IntStream.of(1, 2, 4).filter(n -> n % 2 == 0).count()','удвойте те же числа через map(n -> n * 2) и верните sum','java.util.stream.IntStream.of(1, 2, 4).map(n -> n * 2).sum()'),
                (10,1,'SQL: доля принятых','Java: процент завершения','Доля требует согласования типов. PostgreSQL numeric сохраняет дробь, а Java при делении целых отбрасывает дробную часть.','вычислите 3 из 4 в процентах как 100.0 * 3 / 4','100.0 * 3 / 4','вычислите целый процент 3 из 4 как 100 * 3 / 4','100 * 3 / 4'),
                (10,2,'SQL: длина текста','Java: длина текста','PostgreSQL char_length считает символы по правилам кодировки. Java length возвращает число UTF-16 единиц, поэтому результаты различаются для символов вне BMP.','вычислите char_length литерала Java','char_length(''Java'')','вычислите длину строки "Java" через length','"Java".length()'),
                (10,3,'SQL: запасное значение','Java: запасное значение','При отсутствии данных важно явно определить запасное значение. В SQL используется COALESCE, в Java один из вариантов — Optional.orElse.','верните 0 вместо NULL через COALESCE','COALESCE(NULL, 0)','получите 0 через java.util.Optional.<Integer>empty() и orElse','java.util.Optional.<Integer>empty().orElse(0)'),
                (10,4,'SQL: классификация решения','Java: классификация решения','CASE и тернарный оператор выбирают результат по условию. Строковый литерал оформляется одинарными кавычками в SQL и двойными в Java.','выдайте ACCEPTED через CASE WHEN 7 = 7 THEN ACCEPTED ELSE INCORRECT END, используя строковые литералы для вердиктов','CASE WHEN 7 = 7 THEN ''ACCEPTED'' ELSE ''INCORRECT'' END','выдайте строку "ACCEPTED" или "INCORRECT" через условие 7 == 7 и ?:','7 == 7 ? "ACCEPTED" : "INCORRECT"'),
                (10,5,'SQL: число решений','Java: число решений','Подсчёт зависит от представления. В SQL отбираются подходящие строки, а в Java фильтруются элементы потока перед count.','посчитайте n > 1 в VALUES (1), (2), (3) как x(n) через WHERE','(SELECT count(*) FROM (VALUES (1), (2), (3)) AS x(n) WHERE n > 1)','посчитайте n > 1 в IntStream.of(1, 2, 3) через filter и count','java.util.stream.IntStream.of(1, 2, 3).filter(n -> n > 1).count()')
            ) AS syllabus(slot, position, title_a, title_b, theory, question_a, expression_a, question_b, expression_b)
            WHERE slot = c.slot ORDER BY position
        LOOP
            FOR variant IN
                SELECT * FROM (VALUES
                    (1, topic.title_a, topic.question_a, topic.expression_a),
                    (2, topic.title_b, topic.question_b, topic.expression_b)
                ) AS examples(side, title, prompt, answer_expression)
            LOOP
                lesson_position := (topic.position - 1) * 2 + variant.side;
                source_language := CASE WHEN c.language = 'JAVA' OR (c.language = 'MIXED' AND variant.side = 2)
                                   THEN 'JAVA' ELSE 'SQL' END;
                example_code := worked[(c.slot - 1) * 10 + lesson_position][1];
                example_result := worked[(c.slot - 1) * 10 + lesson_position][2];
                example_explanation := worked[(c.slot - 1) * 10 + lesson_position][3];
                formatted_theory := concat_ws(E'\n\n',
                    CASE WHEN variant.side = 1 THEN '## Основная идея' || E'\n\n' || topic.theory END,
                    '## Разбор примера',
                    '```' || lower(source_language) || E'\n' || example_code || E'\n' || '```',
                    '**Ожидаемый результат:** ' || example_result || '.',
                    example_explanation,
                    CASE WHEN topic.position = 5 THEN '> **Запомните.** В этом тренажёре проверяется форма записи решения.'
                         WHEN topic.position = 3 AND variant.side = 2 THEN
                            '### Перед отправкой' || E'\n\n'
                            || '1. Проверьте, что выражение вычисляет нужное значение.' || E'\n'
                            || '2. Сверьте формат ответа с условием задания.' END
                );

                expression := variant.answer_expression;
                question := 'Запишите решение в указанном формате: ' || variant.prompt || '. ';
                IF source_language = 'JAVA' THEN
                    first_answer := 'return ' || expression || ';';
                    second_answer := 'var result = ' || expression || ';';
                ELSE
                    first_answer := 'SELECT ' || expression || ';';
                    second_answer := 'SELECT ' || expression || ' AS result;';
                END IF;

                IF existing_batch THEN
                    SELECT id INTO lesson_id_value
                    FROM lessons
                    WHERE course_id = course_id_value AND order_num = lesson_position AND title = variant.title;
                    IF NOT FOUND OR
                        (SELECT count(*) FROM tasks t
                         WHERE t.lesson_id = lesson_id_value AND t.language = source_language
                           AND ((t.order_num = 1 AND t.reference_answer = first_answer)
                             OR (t.order_num = 2 AND t.reference_answer = second_answer))) <> 2 THEN
                        RAISE EXCEPTION 'Не удалось однозначно определить урок или его задания. Курс: %, позиция: %.',
                            course_titles[c.slot], lesson_position;
                    END IF;
                    CONTINUE;
                END IF;

                INSERT INTO lessons (course_id, title, order_num, theory_text)
                VALUES (course_id_value, variant.title, lesson_position, formatted_theory)
                RETURNING id INTO lesson_id_value;

                IF source_language = 'JAVA' THEN
                    INSERT INTO tasks (lesson_id, order_num, language, description, difficulty, reference_answer)
                    VALUES (lesson_id_value, 1, 'JAVA', question || 'Используйте один оператор return с пробелами вокруг бинарных операторов и завершите его точкой с запятой.',
                            CASE WHEN topic.position >= 4 THEN 'MEDIUM' ELSE 'EASY' END, first_answer),
                           (lesson_id_value, 2, 'JAVA', question || 'Объявите var result и присвойте ему выражение. Используйте пробелы вокруг бинарных операторов и точку с запятой.',
                            CASE WHEN topic.position >= 4 THEN 'HARD' ELSE 'MEDIUM' END, second_answer);
                ELSE
                    INSERT INTO tasks (lesson_id, order_num, language, description, difficulty, reference_answer)
                    VALUES (lesson_id_value, 1, 'SQL', question || 'Начните с SELECT без псевдонима. Если задача требует подзапроса, заключите его в скобки. Завершите запрос точкой с запятой.',
                            CASE WHEN topic.position >= 4 THEN 'MEDIUM' ELSE 'EASY' END, first_answer),
                           (lesson_id_value, 2, 'SQL', question || 'Выведите одно значение через SELECT, добавив AS result. Подзапрос заключите в скобки. Завершите запрос точкой с запятой.',
                            CASE WHEN topic.position >= 4 THEN 'HARD' ELSE 'MEDIUM' END, second_answer);
                END IF;
            END LOOP;
        END LOOP;
    END LOOP;

    IF existing_batch THEN
        RAISE NOTICE 'Демонстрационный набор уже загружен. Изменений нет.';
        RETURN;
    END IF;

    -- 25 студентов × 2 опубликованных курса × 3 урока × 2 задачи × 2 попытки.
    FOR pair IN
        SELECT student.n, path.stage,
               published_slots[1 + (student.n - 1 + 3 * (path.stage - 1)) % 8] AS course_slot,
               1 + (student.n - 1) % 4 AS first_lesson,
               (student.n * 3 + path.stage) % 4 AS mastered_lessons
        FROM generate_series(1, 25) AS student(n)
        CROSS JOIN generate_series(1, 2) AS path(stage)
    LOOP
        SELECT id INTO STRICT user_id_value FROM users WHERE login = demo_logins[pair.n + 1];
        course_id_value := course_ids[pair.course_slot];
        FOR practice IN
            SELECT t.id, t.order_num AS task_order, t.language, t.reference_answer,
                   l.order_num - pair.first_lesson + 1 AS lesson_step
            FROM lessons l JOIN tasks t ON t.lesson_id = l.id
            WHERE l.course_id = course_id_value AND l.order_num BETWEEN pair.first_lesson AND pair.first_lesson + 2
            ORDER BY l.order_num, t.order_num
        LOOP
            -- Во второй задаче незавершённых уроков нет принятого решения.
            -- После раннего успеха встречается как повторное принятие, так и неверная попытка.
            correct_first := practice.lesson_step <= pair.mastered_lessons
                             AND (pair.n + practice.lesson_step + practice.task_order) % 4 = 0;
            correct_second := CASE WHEN correct_first THEN pair.n % 2 = 0
                ELSE practice.lesson_step <= pair.mastered_lessons OR practice.task_order = 1 END;
            previous_code := CASE WHEN correct_first THEN practice.reference_answer
                WHEN practice.language = 'SQL' AND practice.task_order = 1 THEN 'SELECT NULL;'
                WHEN practice.language = 'SQL' THEN 'SELECT NULL AS result;'
                WHEN practice.task_order = 1 THEN 'return null;' ELSE 'var result = 0;' END;
            current_code := CASE WHEN correct_second THEN E' \r\n' || practice.reference_answer || E'\r\n'
                WHEN practice.language = 'SQL' AND practice.task_order = 1 THEN 'SELECT 0;'
                WHEN practice.language = 'SQL' THEN 'SELECT 0 AS result;'
                WHEN practice.task_order = 1 THEN 'return 0;' ELSE 'var result = -1;' END;
            INSERT INTO attempts (user_id, task_id, submitted_code, is_correct, submitted_at, idempotency_key)
            SELECT user_id_value, practice.id, sample.code,
                   btrim(replace(replace(sample.code, E'\r\n', E'\n'), E'\r', E'\n'), java_space) COLLATE "C"
                     = btrim(replace(replace(practice.reference_answer, E'\r\n', E'\n'), E'\r', E'\n'), java_space),
                   TIMESTAMPTZ '2026-11-02 09:00:00+00'
                     + (pair.n - 1) * INTERVAL '1 day' + (pair.stage - 1) * INTERVAL '5 hours'
                     + (practice.lesson_step - 1) * INTERVAL '40 minutes'
                     + (practice.task_order - 1) * INTERVAL '15 minutes' + sample.n * INTERVAL '4 minutes',
                   new_keys[((pair.n - 1) * 2 + pair.stage - 1) * 12
                        + (practice.lesson_step - 1) * 4 + (practice.task_order - 1) * 2 + sample.n]
            FROM (VALUES (1, previous_code), (2, current_code)) AS sample(n, code);
        END LOOP;
    END LOOP;

    WITH touched_courses AS (
        SELECT DISTINCT a.user_id, l.course_id
        FROM attempts a JOIN tasks t ON t.id = a.task_id JOIN lessons l ON l.id = t.lesson_id
        WHERE a.idempotency_key = ANY (new_keys)
    ), accepted_tasks AS (
        SELECT DISTINCT a.user_id, a.task_id
        FROM attempts a JOIN users u ON u.id = a.user_id
        WHERE u.login = ANY (demo_logins) AND a.is_correct
    ), lesson_completion AS (
        SELECT pairs.user_id, pairs.course_id, l.id AS lesson_id,
               count(t.id) > 0 AND count(t.id) = count(a.task_id) AS completed
        FROM touched_courses pairs
        JOIN courses pc ON pc.id = pairs.course_id AND pc.status = 'PUBLISHED'
        JOIN lessons l ON l.course_id = pairs.course_id
        LEFT JOIN tasks t ON t.lesson_id = l.id
        LEFT JOIN accepted_tasks a ON a.task_id = t.id AND a.user_id = pairs.user_id
        GROUP BY pairs.user_id, pairs.course_id, l.id
    )
    INSERT INTO progress (user_id, course_id, completed_lessons)
    SELECT user_id, course_id, (count(*) FILTER (WHERE completed))::int
    FROM lesson_completion GROUP BY user_id, course_id;

    GET DIAGNOSTICS inserted_progress = ROW_COUNT;
    IF inserted_progress <> 50
        OR (SELECT count(*) FROM lessons WHERE course_id = ANY (course_ids)) <> 100
        OR (SELECT count(*) FROM tasks t JOIN lessons l ON l.id = t.lesson_id WHERE l.course_id = ANY (course_ids)) <> 200
        OR (SELECT count(*) FROM attempts WHERE idempotency_key = ANY (new_keys)) <> 600 THEN
        RAISE EXCEPTION 'Демонстрационный набор не прошёл контроль количества строк.';
    END IF;
END;
$demo$;

COMMIT;
