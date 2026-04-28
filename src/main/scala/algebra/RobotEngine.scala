package algebra

import domain.*

// ещё один классический TF: главная бизнес-логика робота.
// почему НЕ нестабильный (как ConfigProvider):
//   движок постоянно композируется с Logger[F] и обычным F-кодом
//   в Main. если бы у него был type-member F, нам бы пришлось всюду
//   писать engine.F[A] и протаскивать рефайнменты. с параметром F
//   проще: RobotEngine[IO] и всё, остальное складывается естественно.
//
// почему НЕ «без F» (как Console):
//   движок заменяет State-монаду — он владеет состоянием робота. для
//   тестов хочется иметь альтернативный интерпретатор (например на
//   cats.data.State или на in-memory Ref в Sync[F]) — параметрическое
//   F даёт такую возможность бесплатно.
//
// каждая «опасная» операция возвращает Either[String, Unit]:
//   Left  — отказ (стена, нет энергии, пустой инвентарь);
//   Right — успех. лог при этом пишется через Logger параллельно.
//   так отказы — данные, а не выкинутые исключения
trait RobotEngine[F[_]]:
  def state: F[RobotState]                              // прочитать снэпшот
  def move(dir: Direction): F[Either[String, Unit]]
  def pickItem: F[Either[String, Unit]]
  def recharge: F[Unit]                                  // зарядка не может провалиться
  def dropItem: F[Either[String, Unit]]
