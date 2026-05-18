package robotgrid.algebras

import robotgrid.{Item, Pos}

trait StateAlgebra[F[_]]:
  def move(to: Pos, cost: Int): F[Unit]
  def pickItem(cost: Int): F[Option[Item]]
  def dropItem: F[Option[Item]]
  def recharge(maxEnergy: Int): F[Int]

  def currentPos: F[Pos]
  def currentEnergy: F[Int]
  def collected: F[Vector[Item]]
  def itemsOnMap: F[Map[Pos, Item]]
