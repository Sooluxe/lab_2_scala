package interpreter

import algebra.ConfigProvider
import domain.*
import cats.effect.Sync
import cats.syntax.all.*

// интерпретатор для нестабильного TF: type member F фиксируется через
// рефайнмент Aux[G]. снаружи возвращаем ConfigProvider.Aux[G] — это
// позволяет вызывающему уверенно композировать cp.canMove с другими G[A]
//
// почему .make[G]: Sync — нам нужен Sync.delay для канонического
// заворачивания чистых вычислений в эффект (нам этого хватает,
// для конфига не нужно ничего тяжелее)
object LiveConfigProvider:
  def make[G[_]: Sync](c: Config): ConfigProvider.Aux[G] = new ConfigProvider:
    type F[X] = G[X]                       // ← фиксируем нестабильный F = G

    val cfg: G[Config] = c.pure[G]

    // canMove запрашивает три вещи: в границах ли, не препятствие ли,
    // и сразу комбинирует их — внешний код получает один Boolean
    def canMove(pos: Pos, dir: Direction): G[Boolean] =
      Sync[G].delay {
        val n = stepTo(pos, dir)
        n.x >= 0 && n.x < c.width &&
        n.y >= 0 && n.y < c.height &&
        !c.obstacles.contains(n)
      }

    def isBlocked(cell: Pos): G[Boolean] =
      c.obstacles.contains(cell).pure[G]

    def insideGrid(cell: Pos): G[Boolean] =
      (cell.x >= 0 && cell.x < c.width && cell.y >= 0 && cell.y < c.height).pure[G]

    def energyCost(action: String): G[Int] =
      val n = action match
        case "move" => c.moveCost
        case "pick" => c.pickCost
        case _      => 0
      n.pure[G]

    // чисто арифметика, прятать в G смысла нет
    def nextPos(pos: Pos, dir: Direction): Pos = stepTo(pos, dir)

  // приватный хелпер — без F, чтобы не дублировать одинаковую формулу
  // в canMove и в nextPos
  private def stepTo(pos: Pos, dir: Direction): Pos = dir match
    case Direction.Up    => pos.copy(y = pos.y - 1)
    case Direction.Down  => pos.copy(y = pos.y + 1)
    case Direction.Left  => pos.copy(x = pos.x - 1)
    case Direction.Right => pos.copy(x = pos.x + 1)
