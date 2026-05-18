package robotgrid.algebras

import robotgrid.{Direction, Item, Pos}

trait LogAlgebra[F[_]]:
  def add(message: String): F[Unit]
  def take: F[List[String]]

  def logMove(from: Pos, dir: Direction, to: Pos, cost: Int): F[Unit]
  def logFailedMove(from: Pos, dir: Direction, reason: String): F[Unit]
  def logPick(pos: Pos, item: Item, cost: Int): F[Unit]
  def logPickFail(pos: Pos, reason: String): F[Unit]
  def logEnergy(before: Int, after: Int): F[Unit]
  def logRecharge(amount: Int, after: Int): F[Unit]
  def logDrop(pos: Pos, item: Item): F[Unit]
  def logDropFail: F[Unit]
