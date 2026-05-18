package robotgrid

import robotgrid.algebras.StateAlgebra

object StateInterpreter extends StateAlgebra[AppF]:

  def move(to: Pos, cost: Int): AppF[Unit] =
    stateModify(s => s.copy(pos = to, energy = s.energy - cost))

  def pickItem(cost: Int): AppF[Option[Item]] =
    s =>
      s.itemsOnMap.get(s.pos) match
        case None       => (s, None)
        case Some(item) =>
          val newSt = s.copy(
            energy     = s.energy - cost,
            collected  = s.collected :+ item,
            itemsOnMap = s.itemsOnMap - s.pos,
          )
          (newSt, Some(item))

  def dropItem: AppF[Option[Item]] =
    s =>
      s.collected.lastOption match
        case None       => (s, None)
        case Some(item) =>
          val newSt = s.copy(
            collected  = s.collected.dropRight(1),
            itemsOnMap = s.itemsOnMap + (s.pos -> item),
          )
          (newSt, Some(item))

  def recharge(maxEnergy: Int): AppF[Int] =
    s =>
      val gained = maxEnergy - s.energy
      (s.copy(energy = maxEnergy), gained)

  def currentPos: AppF[Pos]                  = stateInspect(_.pos)
  def currentEnergy: AppF[Int]               = stateInspect(_.energy)
  def collected: AppF[Vector[Item]]          = stateInspect(_.collected)
  def itemsOnMap: AppF[Map[Pos, Item]]       = stateInspect(_.itemsOnMap)
