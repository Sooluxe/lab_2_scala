package scenario

import algebra.*
import interpreter.*
import domain.*
import domain.Direction.*
import menu.*

import cats.effect.{ExitCode, IO, IOApp}
import cats.syntax.all.*

// граница приложения: тут программа коммитится в конкретный
// cats.effect.IO. всё что выше (алгебры, домен) — не знают про IO.
// это и есть рекомендуемый паттерн TF: «абстрактное в середине,
// конкретное по краям»
object Main extends IOApp:

  // начальный конфиг и состояние робота
  private val initialConfig = Config(
    width     = 5,
    height    = 5,
    obstacles = Set(Pos(2, 2), Pos(1, 3)),
    moveCost  = 5,
    pickCost  = 3,
    maxEnergy = 50
  )

  private val initialState = RobotState(
    pos        = Pos(0, 0),
    energy     = 30,
    collected  = Vector.empty,
    itemsOnMap = Map(
      Pos(1, 0) -> Item("ключ"),
      Pos(3, 1) -> Item("монета"),
      Pos(0, 4) -> Item("кристалл")
    )
  )

  // ── меню как данные ────────────────────────────────────────────────────
  // F фиксируем как IO потому что движок и логгер в Live тоже на IO.
  // если бы тестировали меню — могли бы построить такое же дерево над
  // другим F и пройтись им через тот же диспатчер
  private def buildMainMenu(engine: RobotEngine[IO]): Menu[IO] =
    val movement = Menu[IO](
      title = "Движение",
      items = List(
        // .void превращает F[Either[String,Unit]] в F[Unit] — для меню
        // нам не важен результат, лог уже написан
        MenuItem("Вверх",   MenuAction.Run(engine.move(Up).void)),
        MenuItem("Вниз",    MenuAction.Run(engine.move(Down).void)),
        MenuItem("Влево",   MenuAction.Run(engine.move(Left).void)),
        MenuItem("Вправо",  MenuAction.Run(engine.move(Right).void)),
        MenuItem("Назад",   MenuAction.Back())
      )
    )

    val items = Menu[IO](
      title = "Предметы",
      items = List(
        MenuItem("Подобрать", MenuAction.Run(engine.pickItem.void)),
        MenuItem("Бросить",   MenuAction.Run(engine.dropItem.void)),
        MenuItem("Назад",     MenuAction.Back())
      )
    )

    Menu[IO](
      title = "Главное меню",
      items = List(
        MenuItem("Движение", MenuAction.Goto(movement)),
        MenuItem("Предметы", MenuAction.Goto(items)),
        MenuItem("Зарядка",  MenuAction.Run(engine.recharge)),
        MenuItem("Выход",    MenuAction.Quit())
      )
    )

  // ── рендер ─────────────────────────────────────────────────────────────

  // карта рисуется через Console (без F). traverse_ из cats — пробежать
  // по строкам и склеить эффекты в один IO
  private def renderMap(st: RobotState, c: Config, con: Console): IO[Unit] =
    con.putLine("\nКарта (R=робот, X=стена, *=предмет):") *>
    (0 until c.height).toList.traverse_ { y =>
      val row = (0 until c.width).map { x =>
        val p = Pos(x, y)
        if      p == st.pos              then "R"
        else if c.obstacles(p)           then "X"
        else if st.itemsOnMap.contains(p) then "*"
        else "."
      }.mkString(" ")
      con.putLine(s"  $row")
    }

  private def renderStatus(st: RobotState, c: Config, con: Console): IO[Unit] =
    val collected = if st.collected.isEmpty then "—"
                    else st.collected.map(_.name).mkString(", ")
    val onMap     = st.itemsOnMap.values.map(_.name).mkString(", ")
    con.putLine(
      s"""Статус:
         |  позиция : ${st.pos}
         |  энергия : ${st.energy}/${c.maxEnergy}
         |  собрано : $collected
         |  на карте: $onMap""".stripMargin
    )

  // нумерация генерится на лету — никакого хардкода «1», «2», «3»
  private def renderMenu(m: Menu[IO], con: Console): IO[Unit] =
    con.putLine(s"\n— ${m.title} —") *>
    m.items.zipWithIndex.traverse_ { case (item, idx) =>
      con.putLine(s"  ${idx + 1}. ${item.label}")
    }

  // ── диспатчер: один на всё, ничего не знает о конкретных командах ──────
  // stack — стек меню. голова = текущее меню, хвост = родители для Back.
  // именно так получается дерево с навигацией в обе стороны
  private def runMenu(
    stack: List[Menu[IO]],
    engine: RobotEngine[IO],
    con: Console,
    cfg: Config
  ): IO[Unit] =
    stack match
      case Nil => IO.unit                  // некуда возвращаться → конец
      case current :: _ =>
        for
          st  <- engine.state
          _   <- renderMap(st, cfg, con)
          _   <- renderStatus(st, cfg, con)
          _   <- renderMenu(current, con)
          _   <- con.putLine("\nВыбор (число):")
          raw <- con.readLine
          _   <- raw match
                   case None      => quit(engine, con)               // EOF
                   case Some(str) => dispatch(stack, str, engine, con, cfg)
        yield ()

  // диспатчер парсит число, проверяет диапазон, исполняет MenuAction.
  // ни одного case с конкретной командой («up», «pick») — всё через
  // данные (MenuAction). добавление кнопки в меню = одна строчка,
  // здесь править ничего не нужно (OCP)
  private def dispatch(
    stack: List[Menu[IO]],
    raw: String,
    engine: RobotEngine[IO],
    con: Console,
    cfg: Config
  ): IO[Unit] =
    val current :: parents = stack: @unchecked
    parseChoice(raw, current.items.size) match
      case None =>
        con.putLine(s"Неверный ввод: '$raw'") *>
        runMenu(stack, engine, con, cfg)

      case Some(idx) =>
        current.items(idx).action match
          case MenuAction.Run(eff) =>
            // выполняем эффект и возвращаемся в это же меню
            eff *> runMenu(stack, engine, con, cfg)
          case MenuAction.Goto(sub) =>
            // спускаемся в подменю — кладём его на верх стека
            runMenu(sub :: stack, engine, con, cfg)
          case _: MenuAction.Back[IO] =>
            // поднимаемся к родителю. на корне Back игнорим
            runMenu(if parents.isEmpty then stack else parents, engine, con, cfg)
          case _: MenuAction.Quit[IO] =>
            quit(engine, con)

  private def quit(engine: RobotEngine[IO], con: Console): IO[Unit] =
    engine.state.flatMap(st =>
      con.putLine(s"\nСобрано: ${st.collected.size} предмет(ов).") *>
      con.putLine("До свидания!")
    )

  // безопасный парсинг номера. возвращает Option[Int] в диапазоне [0, size)
  private def parseChoice(raw: String, size: Int): Option[Int] =
    raw.trim.toIntOption.map(_ - 1).filter(i => i >= 0 && i < size)

  // ── self-check ─────────────────────────────────────────────────────────
  // прогоняет несколько операций до старта меню. с piped stdin (как при
  // автотесте) sbt съедает ввод и без этого было бы невозможно убедиться
  // что движок жив. при обычном запуске даёт мини-демо «как оно вообще»
  private def selfCheck(engine: RobotEngine[IO], con: Console): IO[Unit] =
    con.putLine("\n— Демо —") *>
    engine.move(Right) *>
    engine.pickItem  *>
    engine.move(Down) *>
    engine.move(Right) *>
    engine.move(Down) *>     // упор в стену (2,2) — увидим [FAIL]
    engine.recharge  *>
    engine.dropItem  *>
    con.putLine("— Демо завершено, дальше интерактив —\n")

  // ── собираем всё и стартуем ────────────────────────────────────────────
  // здесь видно «wiring»: создали интерпретаторы, прокинули зависимости,
  // получили движок, запустили меню. ни одного var, ни одного синглтона —
  // всё через явное создание и передачу
  def run(args: List[String]): IO[ExitCode] =
    val cp  = LiveConfigProvider.make[IO](initialConfig) // нестабильный TF, F=IO
    val log = LiveLogger.io                              // классический TF, F=IO
    val con = LiveConsole.make                           // без F, сразу IO
    for
      engine <- LiveRobotEngine.make[IO](cp, log, initialState, initialConfig.maxEnergy)
      _      <- con.putLine("═══════════════════════════════════════")
      _      <- con.putLine("  Робот на сетке (Tagless Final)")
      _      <- con.putLine("═══════════════════════════════════════")
      _      <- selfCheck(engine, con)
      _      <- runMenu(List(buildMainMenu(engine)), engine, con, initialConfig)
    yield ExitCode.Success
