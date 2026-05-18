package robotgrid

enum RobotError:
  case Blocked(from: Pos, dir: Direction, reason: String)
  case OutOfEnergy(action: String, have: Int, need: Int)
  case NoItemHere(at: Pos)
  case InventoryEmpty
  case InvalidInput(raw: String)

trait BlockedError[E]:
  def blocked(from: Pos, dir: Direction, reason: String): E

trait OutOfEnergyError[E]:
  def outOfEnergy(action: String, have: Int, need: Int): E

trait NoItemHereError[E]:
  def noItemHere(at: Pos): E

trait InventoryEmptyError[E]:
  def inventoryEmpty: E

given BlockedError[RobotError] with
  def blocked(from: Pos, dir: Direction, reason: String): RobotError =
    RobotError.Blocked(from, dir, reason)

given OutOfEnergyError[RobotError] with
  def outOfEnergy(action: String, have: Int, need: Int): RobotError =
    RobotError.OutOfEnergy(action, have, need)

given NoItemHereError[RobotError] with
  def noItemHere(at: Pos): RobotError = RobotError.NoItemHere(at)

given InventoryEmptyError[RobotError] with
  def inventoryEmpty: RobotError = RobotError.InventoryEmpty

def renderError(e: RobotError): String = e match
  case RobotError.Blocked(from, dir, reason) =>
    s"шаг ${dir.label} из $from отклонён: $reason"
  case RobotError.OutOfEnergy(action, have, need) =>
    s"недостаточно энергии для '$action': есть $have, нужно $need"
  case RobotError.NoItemHere(at) =>
    s"на клетке $at нет предмета"
  case RobotError.InventoryEmpty =>
    "инвентарь пуст"
  case RobotError.InvalidInput(raw) =>
    s"неверный ввод: '$raw'"
