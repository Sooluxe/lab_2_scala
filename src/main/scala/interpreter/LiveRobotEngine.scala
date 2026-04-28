package interpreter

import algebra.{ConfigProvider, Logger, RobotEngine}
import domain.*
import cats.effect.{Ref, Sync}
import cats.syntax.all.*

// движок собирается полиморфно по F[_]: Sync.
// Sync нужен по двум причинам:
//   1. Ref.of[F, RobotState] — для атомарного хранения состояния
//      (это и есть замена State-монаде из лабы 1)
//   2. композировать cp.* и log.* в одну цепочку через for-comprehension
//
// принимаем cp типизированным как Aux[F] — нам критично знать что cp.F = F,
// иначе cp.canMove(...) и log.info(...) не сложатся в один for
object LiveRobotEngine:

  def make[F[_]: Sync](
    cp: ConfigProvider.Aux[F],
    log: Logger[F],
    initial: RobotState,
    maxEnergy: Int
  ): F[RobotEngine[F]] =
    // создаём Ref с начальным состоянием — он живёт внутри замыкания,
    // снаружи никто его не трогает. инкапсуляция мутабельности
    Ref.of[F, RobotState](initial).map { ref =>
      new RobotEngine[F]:

        val state: F[RobotState] = ref.get

        // движение: проверяем границы, препятствие, энергию, потом
        // обновляем Ref и логируем. отказ возвращается как Left(reason)
        def move(dir: Direction): F[Either[String, Unit]] =
          val target = (st: RobotState) => cp.nextPos(st.pos, dir)
          for
            st      <- ref.get
            cost    <- cp.energyCost("move")
            inside  <- cp.insideGrid(target(st))
            blocked <- cp.isBlocked(target(st))
            res     <- moveBranch(st, dir, target(st), cost, inside, blocked)
          yield res

        // ветвление вынесли в отдельный метод чтобы не утопить for-comprehension.
        // никаких throw — все «исключения» как часть значения (Left)
        private def moveBranch(
          st: RobotState, dir: Direction, target: Pos,
          cost: Int, inside: Boolean, blocked: Boolean
        ): F[Either[String, Unit]] =
          if !inside then
            log.fail(s"шаг $dir из ${st.pos}: граница").as(Left("граница"))
          else if blocked then
            log.fail(s"шаг $dir из ${st.pos}: препятствие").as(Left("препятствие"))
          else if st.energy < cost then
            log.fail(s"шаг $dir: недостаточно энергии").as(Left("энергия"))
          else
            val newE = st.energy - cost
            // .update атомарно меняет состояние,
            // *> склеивает с логированием
            ref.update(s => s.copy(pos = target, energy = newE)) *>
              log.info(s"шаг $dir: ${st.pos} -> $target, энергия ${st.energy} -> $newE")
                .as(Right(()))

        // подбор: проверяем что предмет есть и хватает энергии
        def pickItem: F[Either[String, Unit]] =
          for
            st   <- ref.get
            cost <- cp.energyCost("pick")
            res  <- st.itemsOnMap.get(st.pos) match
                      case None =>
                        log.warn(s"нет предмета на ${st.pos}").as(Left("нет предмета"))
                      case Some(_) if st.energy < cost =>
                        log.fail("подбор: недостаточно энергии").as(Left("энергия"))
                      case Some(item) =>
                        val newE = st.energy - cost
                        ref.update(s =>
                          s.copy(
                            energy     = newE,
                            collected  = s.collected :+ item,
                            itemsOnMap = s.itemsOnMap - s.pos
                          )
                        ) *>
                        log.info(s"подобран '${item.name}' на ${st.pos}, энергия ${st.energy} -> $newE")
                          .as(Right(()))
          yield res

        // зарядка не может провалиться, поэтому возвращаем Unit а не Either
        val recharge: F[Unit] =
          for
            st <- ref.get
            _  <- ref.update(_.copy(energy = maxEnergy))
            _  <- log.info(s"зарядка: ${st.energy} -> $maxEnergy")
          yield ()

        // сброс: бросаем последний собранный на текущую клетку
        val dropItem: F[Either[String, Unit]] =
          for
            st  <- ref.get
            res <- st.collected.lastOption match
                     case None =>
                       log.warn("инвентарь пуст").as(Left("инвентарь пуст"))
                     case Some(item) =>
                       ref.update(s =>
                         s.copy(
                           collected  = s.collected.dropRight(1),
                           itemsOnMap = s.itemsOnMap + (s.pos -> item)
                         )
                       ) *>
                       log.info(s"брошен '${item.name}' на ${st.pos}").as(Right(()))
          yield res
    }
