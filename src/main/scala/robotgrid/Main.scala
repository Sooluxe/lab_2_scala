package robotgrid

@main def main(): Unit =
  val alg = Interpreters.make(RobotConfig.default)
  Program.menu[AppF](using alg.cfg, alg.state, alg.log, alg.console)
    .apply(RobotState.initial)
