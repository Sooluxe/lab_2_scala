package robotgrid

import robotgrid.algebras.LogAlgebra

object LogInterpreter extends LogAlgebra[AppF]:

  def add(message: String): AppF[Unit] =
    stateModify(s => s.copy(logs = s.logs :+ message))

  def take: AppF[List[String]] =
    s => (s.copy(logs = List.empty), s.logs)

  def logMove(from: Pos, dir: Direction, to: Pos, cost: Int): AppF[Unit] =
    add(s"[MOVE] $from -> ${dir.label} -> $to  (энергия: -$cost)")

  def logFailedMove(from: Pos, dir: Direction, reason: String): AppF[Unit] =
    add(s"[FAIL] ${dir.label} из $from отклонён: $reason")

  def logPick(pos: Pos, item: Item, cost: Int): AppF[Unit] =
    add(s"[PICK] подобран ${item.summary} на $pos  (энергия: -$cost)")

  def logPickFail(pos: Pos, reason: String): AppF[Unit] =
    add(s"[FAIL] подбор на $pos отклонён: $reason")

  def logEnergy(before: Int, after: Int): AppF[Unit] =
    add(s"[NRG]  энергия: $before -> $after")

  def logRecharge(amount: Int, after: Int): AppF[Unit] =
    add(s"[CHG]  зарядка +$amount, теперь $after")

  def logDrop(pos: Pos, item: Item): AppF[Unit] =
    add(s"[DROP] брошен ${item.summary} на $pos")

  def logDropFail: AppF[Unit] =
    add("[FAIL] нечего бросать — инвентарь пуст")
