package robotgrid

import robotgrid.algebras.ConfigAlgebra

final class ConfigInterpreter(cfg: RobotConfig) extends ConfigAlgebra[AppF]:

  def canMove(pos: Pos, dir: Direction): AppF[Boolean] =
    val next = computeNext(pos, dir)
    statePure(isInside(next) && !cfg.obstacles.contains(next))

  def energyCost(action: String): AppF[Int] =
    val c = action match
      case "move" => cfg.moveCost
      case "pick" => cfg.pickCost
      case _      => 0
    statePure(c)

  def nextPos(pos: Pos, dir: Direction): AppF[Pos] =
    statePure(computeNext(pos, dir))

  def isBlocked(cell: Pos): AppF[Boolean] =
    statePure(cfg.obstacles.contains(cell))

  def insideGrid(cell: Pos): AppF[Boolean] =
    statePure(isInside(cell))

  def gridSize: AppF[(Int, Int)] =
    statePure((cfg.width, cfg.height))

  def obstacles: AppF[Set[Pos]] =
    statePure(cfg.obstacles)

  def maxEnergy: AppF[Int] =
    statePure(cfg.maxEnergy)

  private def computeNext(pos: Pos, dir: Direction): Pos =
    dir match
      case Direction.Up    => pos.copy(y = pos.y - 1)
      case Direction.Down  => pos.copy(y = pos.y + 1)
      case Direction.Left  => pos.copy(x = pos.x - 1)
      case Direction.Right => pos.copy(x = pos.x + 1)

  private def isInside(cell: Pos): Boolean =
    cell.x >= 0 && cell.x < cfg.width &&
    cell.y >= 0 && cell.y < cfg.height
