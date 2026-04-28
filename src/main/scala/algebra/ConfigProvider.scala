package algebra

import domain.*

// ─── СТИЛЬ TF #3: «нестабильный» (path-dependent F через type member) ───────
// ConfigProvider — самодостаточный модуль, который читает конфиг и
// предоставляет вычисленные «вопросы про мир» (canMove, isBlocked и т.д.)
//
// что такое «нестабильный» F:
//   F[_] объявлен НЕ как параметр класса, а как ТИП-ЧЛЕН (type member).
//   снаружи ConfigProvider — это просто trait без параметра, а его F
//   вылазит только через cp.F[A] (path-dependent type).
//
// почему здесь это уместно:
// 1. инкапсуляция эффекта. внешний код не должен тащить F через все свои
//    сигнатуры — он работает с cp.F[A], не зная и не указывая что это IO
// 2. модуль владеет своим эффектом. имплементация LiveConfigProvider при
//    создании сама выбирает F (см. .make[G]) и фиксирует его
// 3. это паттерн модульного DI — компонент получают как готовую штуку,
//    а не как набор F-параметров
//
// заменяет Reader-монаду из лабы 1: вместо «вычисление, ждущее Config»
// теперь «модуль, у которого Config зашит, отдаёт значения через свой F».
// конечный результат тот же — конфиг не передают по цепочке вызовов
trait ConfigProvider:
  type F[_]                                                     // ← вот он, нестабильный
  def cfg: F[Config]
  def canMove(pos: Pos, dir: Direction): F[Boolean]
  def isBlocked(cell: Pos): F[Boolean]
  def insideGrid(cell: Pos): F[Boolean]
  def energyCost(action: String): F[Int]
  def nextPos(pos: Pos, dir: Direction): Pos                    // чистая, F не нужен

object ConfigProvider:
  // refinement-тип: «ConfigProvider, у которого type F = G».
  // нужен в тех местах где нам всё-таки надо знать какой F скрыт внутри
  // (например в LiveRobotEngine, чтобы композировать cp.canMove с другими F[A])
  type Aux[G[_]] = ConfigProvider { type F[X] = G[X] }
