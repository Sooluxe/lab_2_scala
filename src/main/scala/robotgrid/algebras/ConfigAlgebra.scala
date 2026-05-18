package robotgrid.algebras

import robotgrid.{Direction, Pos}

trait ConfigAlgebra[F[_]]:
  def canMove(pos: Pos, dir: Direction): F[Boolean]
  def energyCost(action: String): F[Int]
  def nextPos(pos: Pos, dir: Direction): F[Pos]
  def isBlocked(cell: Pos): F[Boolean]
  def insideGrid(cell: Pos): F[Boolean]
  def gridSize: F[(Int, Int)]
  def obstacles: F[Set[Pos]]
  def maxEnergy: F[Int]
