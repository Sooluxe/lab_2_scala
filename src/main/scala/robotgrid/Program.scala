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
      _    <-
        if !ok then
          for
            obs <- cfg.obstacles
            reason = if obs.contains(to) then "препятствие" else "граница поля"
            _   <- log.logFailedMove(from, dir, reason)
            _   <- printLogs
            _   <- console.putStrLn(renderError(RobotError.Blocked(from, dir, reason)))
          yield ()
        else if e < cost then
          for
            _ <- log.logFailedMove(from, dir, "недостаточно энергии")
            _ <- printLogs
            _ <- console.putStrLn(renderError(RobotError.OutOfEnergy("move", e, cost)))
          yield ()
        else
          for
            _    <- state.move(to, cost)
            eNew <- state.currentEnergy
            _    <- log.logMove(from, dir, to, cost)
            _    <- log.logEnergy(e, eNew)
            _    <- printLogs
          yield ()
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
      _     <-
        if !items.contains(pos) then
          for
            _ <- log.logPickFail(pos, "нет предмета")
            _ <- printLogs
            _ <- console.putStrLn(renderError(RobotError.NoItemHere(pos)))
          yield ()
        else if e < cost then
          for
            _ <- log.logPickFail(pos, "недостаточно энергии")
            _ <- printLogs
            _ <- console.putStrLn(renderError(RobotError.OutOfEnergy("pick", e, cost)))
          yield ()
        else
          for
            picked <- state.pickItem(cost)
            eNew   <- state.currentEnergy
            _      <- picked match
                        case Some(item) =>
                          log.logPick(pos, item, cost) >>
                          log.logEnergy(e, eNew) >>
                          printLogs
                        case None => Monad[F].pure(())
          yield ()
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
                   case None       => log.logDropFail >> printLogs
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
      (w, h) = size
      mapStr =
        (0 until h).map { y =>
          (0 until w).map { x =>
            val p = Pos(x, y)
            if      p == pos          then "R"
            else if obs.contains(p)   then "X"
            else if items.contains(p) then "*"
            else                           "."
          }.mkString(" ")
        }.map(row => s"  $row").mkString("\n")
      status =
        s"""Статус:
           |  позиция : $pos
           |  энергия : $e/$maxE
           |  собрано : ${if col.isEmpty then "—" else col.map(_.name).mkString(", ")}
           |  на карте: ${if items.isEmpty then "—" else items.values.map(_.name).mkString(", ")}""".stripMargin
      _ <- console.putStrLn(s"\nКарта (R=робот, X=стена, *=предмет):\n$mapStr\n\n$status")
    yield ()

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
