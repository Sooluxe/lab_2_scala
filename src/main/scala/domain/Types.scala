package domain

// чистый домен: только данные, никаких эффектов и F[_].
// он одинаково подходит для Live-интерпретатора и для тестов —
// потому что не привязан ни к какой монаде. это и есть смысл TF:
// логика отделена от средства её исполнения

// клетка на сетке
final case class Pos(x: Int, y: Int)

// четыре направления
enum Direction:
  case Up, Down, Left, Right

// то что лежит на карте и собирается роботом
final case class Item(name: String)

// окружение мира (раньше было «средой» для Reader, тут просто данные,
// которые отдаёт ConfigProvider)
final case class Config(
  width: Int,
  height: Int,
  obstacles: Set[Pos],  // клетки-стены, по которым нельзя пройти
  moveCost: Int,        // энергия за шаг
  pickCost: Int,        // энергия за подбор
  maxEnergy: Int        // потолок батарейки
)

// иммутабельный снимок состояния. движок хранит его в Ref
// и атомарно обновляет — поэтому State-монада не нужна,
// её роль полностью покрыта Ref+IO
final case class RobotState(
  pos: Pos,
  energy: Int,
  collected: Vector[Item],
  itemsOnMap: Map[Pos, Item]
)
