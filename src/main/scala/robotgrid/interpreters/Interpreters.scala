package robotgrid

import robotgrid.algebras.*

final case class Algebras[F[_]](
  cfg:     ConfigAlgebra[F],
  state:   StateAlgebra[F],
  log:     LogAlgebra[F],
  console: ConsoleAlgebra[F],
)

object Interpreters:
  def make(cfg: RobotConfig): Algebras[AppF] =
    Algebras(
      cfg     = ConfigInterpreter(cfg),
      state   = StateInterpreter,
      log     = LogInterpreter,
      console = ConsoleInterpreter,
    )
