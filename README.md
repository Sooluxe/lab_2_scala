# ФП Лаба 2 — Робот на сетке (Tagless Final)

Та же предметная область что и в лабе 1 (вариант 3 — робот на сетке),
но полностью на **Tagless Final** с использованием **Cats** + **Cats Effect 3**.
Никаких своих монад.

## Запуск

```bash
sbt run
```

## Структура

```
src/main/scala/
  domain/Types.scala                    — чистый домен, без F
  algebra/
    Console.scala                        — БЕЗ F (concrete IO)
    Logger.scala                         — С F[_] (классический TF)
    ConfigProvider.scala                 — НЕСТАБИЛЬНЫЙ (path-dependent F)
    RobotEngine.scala                    — С F[_] (классический TF)
  menu/Menu.scala                        — данные, generic over F[_]
  interpreter/
    LiveConsole.scala
    LiveLogger.scala
    LiveConfigProvider.scala
    LiveRobotEngine.scala
  scenario/Main.scala                    — IOApp, конкретный IO
```

## Три стиля Tagless Final, обоснованно

### 1. `Console` — без F (`trait Console { def readLine: IO[String] }`)

Это граница с миром: stdin/stdout. Программа в самом конце коммитится
в `cats.effect.IO` через `IOApp`, абстрагировать на этом уровне — лишняя
церемония. Тестировать ввод-вывод через мок-консоль здесь не нужно,
поэтому полиморфизм по F не даёт никакой выгоды.

### 2. `Logger`, `RobotEngine` — c `F[_]` (классический TF)

Классическая форма с параметром `F[_]`. Эти алгебры:

- используются из множества мест и должны композироваться через `Monad`/`FlatMap`;
- имеют тривиальную in-memory имплементацию для тестов
  (Logger → Vector в Ref, RobotEngine → State-моделирование);
- не привязаны к конкретному рантайму.

Параметрическая F здесь даёт максимум гибкости.

### 3. `ConfigProvider` — нестабильный F (path-dependent type member)

```scala
trait ConfigProvider:
  type F[_]                             // F — тип-член, не параметр
  def cfg: F[Config]
  def canMove(pos: Pos, dir: Direction): F[Boolean]
  ...

object ConfigProvider:
  type Aux[G[_]] = ConfigProvider { type F[X] = G[X] }
```

`ConfigProvider` — самодостаточный модуль. Его эффект определяется при
создании (`LiveConfigProvider.make[G]`) и **инкапсулирован внутри**:
внешний код не обязан тащить параметр F через свои сигнатуры, он просто
работает с `cp.F[A]`. Когда композиция с конкретным эффектом всё-таки
нужна (например в `LiveRobotEngine`), используется рефайнмент `Aux[G]`,
который раскрывает связь `cp.F = G`.

Это типичный паттерн модульного DI: компонент сам владеет своим эффектом.

## Соответствие требованиям лабы

| Требование лабы (вариант 3) | Реализация в TF                                              |
|-----------------------------|--------------------------------------------------------------|
| Reader: `canMove`, `energyCost`, `isBlocked`, `insideGrid` | алгебра `ConfigProvider`              |
| Writer: лог шагов, неудач, подбора, энергии                 | алгебра `Logger`                     |
| State: позиция, энергия, инвентарь, карта, переходы         | алгебра `RobotEngine` поверх `Ref`   |
| IO: команды up/down/left/right/pick/recharge/exit          | `Console` + меню как данные          |

Меню реализовано как дерево `Menu`/`MenuItem`/`MenuAction`, диспатчер
один и не знает о конкретных командах (OCP).
