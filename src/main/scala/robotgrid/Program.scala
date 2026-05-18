package robotgrid

import robotgrid.Monad.*
import robotgrid.algebras.*

object Program:

  def moveFlow[F[_]](dir: Direction)(using
    cfg:     ConfigAlgebra[F],
    state:   StateAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    for
      from <- state.currentPos
      to   <- cfg.nextPos(from, dir)
      ok   <- cfg.canMove(from, dir)
      cost <- cfg.energyCost("move")
      e    <- state.currentEnergy
      _    <- if !ok            then rejectBlocked(from, dir, to)
              else if e < cost  then rejectOutOfEnergy("move", from, dir, e, cost)
              else                   executeMove(from, dir, to, cost, e)
    yield ()

  private def rejectBlocked[F[_]](from: Pos, dir: Direction, to: Pos)(using
    cfg:     ConfigAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    for
      obs   <- cfg.obstacles
      reason = if obs.contains(to) then "препятствие" else "граница поля"
      _     <- log.logFailedMove(from, dir, reason)
      _     <- printLogs
      _     <- console.putStrLn(renderError(RobotError.Blocked(from, dir, reason)))
    yield ()

  private def rejectOutOfEnergy[F[_]](action: String, from: Pos, dir: Direction, have: Int, need: Int)(using
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    log.logFailedMove(from, dir, "недостаточно энергии") >>
    printLogs >>
    console.putStrLn(renderError(RobotError.OutOfEnergy(action, have, need)))

  private def executeMove[F[_]](from: Pos, dir: Direction, to: Pos, cost: Int, energyBefore: Int)(using
    state:   StateAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    for
      _    <- state.move(to, cost)
      eNew <- state.currentEnergy
      _    <- log.logMove(from, dir, to, cost)
      _    <- log.logEnergy(energyBefore, eNew)
      _    <- printLogs
    yield ()

  def pickFlow[F[_]](using
    cfg:     ConfigAlgebra[F],
    state:   StateAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    for
      pos   <- state.currentPos
      items <- state.itemsOnMap
      cost  <- cfg.energyCost("pick")
      e     <- state.currentEnergy
      _     <- if !items.contains(pos) then rejectNoItem(pos)
               else if e < cost        then rejectPickOutOfEnergy(pos, e, cost)
               else                         executePick(pos, cost, e)
    yield ()

  private def rejectNoItem[F[_]](pos: Pos)(using
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    log.logPickFail(pos, "нет предмета") >>
    printLogs >>
    console.putStrLn(renderError(RobotError.NoItemHere(pos)))

  private def rejectPickOutOfEnergy[F[_]](pos: Pos, have: Int, need: Int)(using
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    log.logPickFail(pos, "недостаточно энергии") >>
    printLogs >>
    console.putStrLn(renderError(RobotError.OutOfEnergy("pick", have, need)))

  private def executePick[F[_]](pos: Pos, cost: Int, energyBefore: Int)(using
    state:   StateAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    for
      picked <- state.pickItem(cost)
      eNew   <- state.currentEnergy
      _      <- picked match
                  case Some(item) =>
                    log.logPick(pos, item, cost) >>
                    log.logEnergy(energyBefore, eNew) >>
                    printLogs
                  case None => Monad[F].pure(())
    yield ()

  def dropFlow[F[_]](using
    state:   StateAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    for
      pos     <- state.currentPos
      dropped <- state.dropItem
      _       <- dropped match
                   case Some(item) => log.logDrop(pos, item) >> printLogs
                   case None       => log.logDropFail       >> printLogs
    yield ()

  def rechargeFlow[F[_]](using
    cfg:     ConfigAlgebra[F],
    state:   StateAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    for
      maxE   <- cfg.maxEnergy
      gained <- state.recharge(maxE)
      _      <- log.logRecharge(gained, maxE)
      _      <- printLogs
    yield ()

  def showMapFlow[F[_]](using
    cfg:     ConfigAlgebra[F],
    state:   StateAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    for
      size  <- cfg.gridSize
      obs   <- cfg.obstacles
      pos   <- state.currentPos
      items <- state.itemsOnMap
      e     <- state.currentEnergy
      maxE  <- cfg.maxEnergy
      col   <- state.collected
      _     <- console.putStrLn(renderMap(size, obs, pos, items, e, maxE, col))
    yield ()

  private def renderMap(
    size:  (Int, Int),
    obs:   Set[Pos],
    pos:   Pos,
    items: Map[Pos, Item],
    e:     Int,
    maxE:  Int,
    col:   Vector[Item],
  ): String =
    val (w, h) = size
    val grid =
      (0 until h).map { y =>
        (0 until w).map { x =>
          val p = Pos(x, y)
          if      p == pos          then "R"
          else if obs.contains(p)   then "X"
          else if items.contains(p) then "*"
          else                           "."
        }.mkString(" ")
      }.map(row => s"  $row").mkString("\n")
    val status =
      s"""Статус:
         |  позиция : $pos
         |  энергия : $e/$maxE
         |  собрано : ${if col.isEmpty then "—" else col.map(_.name).mkString(", ")}
         |  на карте: ${if items.isEmpty then "—" else items.values.map(_.name).mkString(", ")}""".stripMargin
    s"\nКарта (R=робот, X=стена, *=предмет):\n$grid\n\n$status"

  def statusTitle[F[_]](using state: StateAlgebra[F])(using Monad[F]): F[String] =
    for
      pos <- state.currentPos
      e   <- state.currentEnergy
      col <- state.collected
    yield s"Робот: pos=$pos | энергия=$e | собрано=${col.size}"

  private def printLogs[F[_]](using log: LogAlgebra[F], console: ConsoleAlgebra[F])(using Monad[F]): F[Unit] =
    for
      lines <- log.take
      _     <- lines.foldLeft(Monad[F].pure(())) { (acc, line) =>
                 acc >> console.putStrLn(line)
               }
    yield ()

  def buildMenu[F[_]](using
    cfg:     ConfigAlgebra[F],
    state:   StateAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): MenuTreeNode[F] =
    val movement = MenuTreeNode[F](
      name     = "Движение",
      titleF   = Monad[F].pure("Движение"),
      children = Seq(
        MenuLeaf[F]("Вверх",  () => moveFlow(Direction.Up)),
        MenuLeaf[F]("Вниз",   () => moveFlow(Direction.Down)),
        MenuLeaf[F]("Влево",  () => moveFlow(Direction.Left)),
        MenuLeaf[F]("Вправо", () => moveFlow(Direction.Right)),
      ),
    )
    val items = MenuTreeNode[F](
      name     = "Предметы",
      titleF   = Monad[F].pure("Предметы"),
      children = Seq(
        MenuLeaf[F]("Подобрать", () => pickFlow),
        MenuLeaf[F]("Бросить",   () => dropFlow),
      ),
    )
    MenuTreeNode[F](
      name     = "root",
      titleF   = statusTitle[F],
      children = Seq(
        movement,
        items,
        MenuLeaf[F]("Зарядка",        () => rechargeFlow),
        MenuLeaf[F]("Показать карту", () => showMapFlow),
      ),
    )

  def menu[F[_]](using
    cfg:     ConfigAlgebra[F],
    state:   StateAlgebra[F],
    log:     LogAlgebra[F],
    console: ConsoleAlgebra[F],
  )(using Monad[F]): F[Unit] =
    buildMenu[F].userInteractionLoop
