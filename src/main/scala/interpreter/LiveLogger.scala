package interpreter

import algebra.Logger
import cats.effect.IO

// IO-интерпретатор: тупо пишет в stdout с тегом уровня.
// для тестов рядом мог бы лежать LoggerInMemory на Ref[F, Vector[String]] —
// именно ради такой подмены и нужен параметрический F[_] в алгебре.
// в этой лабе альтернативный интерпретатор не нужен, поэтому дед-кода нет
object LiveLogger:
  def io: Logger[IO] = new Logger[IO]:
    def info(msg: String): IO[Unit]    = IO.println(s"[INFO] $msg")
    def warn(msg: String): IO[Unit]    = IO.println(s"[WARN] $msg")
    def fail(reason: String): IO[Unit] = IO.println(s"[FAIL] $reason")
