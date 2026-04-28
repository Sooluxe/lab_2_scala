package interpreter

import algebra.Console
import cats.effect.IO
import java.io.EOFException

// единственный интерпретатор Console — на cats.effect.IO напрямую.
// поскольку сама алгебра Console уже без F (стиль #1), здесь просто
// заполняем пустоты конкретными вызовами IO.readLine / IO.println
//
// EOFException ловим: при piped stdin (как в тестах) после исчерпания
// строк IO.readLine кидает EOF — превращаем его в None,
// диспатчер обработает None как «выход»
object LiveConsole:
  def make: Console = new Console:
    def readLine: IO[Option[String]] =
      IO.readLine.map(Some(_)).recover { case _: EOFException => None }
    def putLine(line: String): IO[Unit] = IO.println(line)
