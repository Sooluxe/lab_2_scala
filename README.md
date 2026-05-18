# ЛР2: Tagless Final — Вариант 3. Робот на сетке

## Запуск

```bash
sbt run
```

Требования: JDK 17+, sbt 1.9+.

---

## Структура проекта

```
src/main/scala/robotgrid/
├── Domain.scala              # доменные типы: Pos, Direction, Item, RobotConfig, RobotState
├── Monad.scala               # собственный минимальный Monad[F[_]] + extension-синтаксис
├── AppF.scala                # type AppF[A] = RobotState => (RobotState, A) + given Monad[AppF]
├── RobotError.scala          # enum ошибок + тайпклассы-конструкторы
├── Menu.scala                # MenuLeaf[F], MenuTreeNode[F], UserInteraction[F]
├── Program.scala             # бизнес-логика, полиморфна над F[_]
├── Main.scala                # точка входа: сборка + конкретизация F = AppF
├── algebras/
│   ├── ConfigAlgebra.scala   # Reader-алгебра: размеры, стены, стоимости
│   ├── StateAlgebra.scala    # State-алгебра: позиция, энергия, инвентарь
│   ├── LogAlgebra.scala      # Writer-алгебра: накопление и слив лога
│   └── ConsoleAlgebra.scala  # IO-алгебра: ввод-вывод
└── interpreters/
    ├── Interpreters.scala    # сборка Algebras
    ├── ConfigInterpreter.scala
    ├── StateInterpreter.scala
    ├── LogInterpreter.scala
    └── ConsoleInterpreter.scala
```

---

## Три варианта Tagless Final и где они применены

### 1. С `F[_]` — полиморфизм над эффектом (`Program.scala`)

```scala
def moveFlow[F[_]](dir: Direction)(using
  cfg:     ConfigAlgebra[F],
  state:   StateAlgebra[F],
  log:     LogAlgebra[F],
  console: ConsoleAlgebra[F],
)(using Monad[F]): F[Unit]
```

Функции `Program` не знают, что такое `AppF`. Они работают с любым `F`,
у которого есть `Monad[F]` и нужные алгебры. В тестах можно подставить
другой интерпретер без изменения бизнес-логики.

### 2. Без монадных трансформеров (`AppF.scala`)

Вместо стека `StateT[WriterT[ReaderT[IO, Env, *], Log, *], State, *]` —
один type alias:

```scala
type AppF[A] = RobotState => (RobotState, A)
```

Конфиг хранится замыканием в `ConfigInterpreter`, лог хранится в поле
`logs: List[String]` внутри `RobotState`. Reader/Writer/State из лабы 1
свёрнуты в одну State-монаду без трансформеров.

### 3. С нестабильными эффектами (`ConsoleInterpreter`, `Program.menu`)

`ConsoleAlgebra[F]` изолирует нестабильные (volatile) эффекты ввода-вывода.
`scala.io.StdIn.readLine()` — каждый вызов даёт новый результат. `Program.menu`
использует её через алгебру, не зная о `AppF` напрямую.

---

## Параметры робота (RobotConfig.default)

| Параметр        | Значение                          |
|-----------------|-----------------------------------|
| Размер поля     | 5×5                               |
| Стены           | (2,2), (1,3)                      |
| Энергия за шаг  | 5                                 |
| Энергия за подбор | 3                               |
| Максимум энергии | 50                               |
| Стартовая энергия | 30                              |

## Карта

```
. * . . .    (0,0) — старт робота R
. . . . .    *     — предметы: ключ(1,0), монета(3,1), кристалл(0,4)
. . X . .    X     — стены: (2,2) и (1,3)
. X . . .
* . . . .
```

## Меню

```
=== Робот: pos=(0,0) | энергия=30 | собрано=0 ===
  1) Движение          → подменю (Вверх / Вниз / Влево / Вправо)
  2) Предметы          → подменю (Подобрать / Бросить)
  3) Зарядка
  4) Показать карту
  0) Выход
```
