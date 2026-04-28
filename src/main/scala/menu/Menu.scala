package menu

// меню как ДАННЫЕ (не код), параметризованные эффектом F[_].
// добавление новой команды = одна новая запись в List(...) — диспатчер
// не меняется. это OCP: open for extension, closed for modification.
//
// рекурсия через MenuAction.Goto(sub: Menu[F]) даёт дерево подменю.
// эта же структура переиспользуется на любом F — например для тестов
// можно построить меню над cats.Id или над Writer[Vector[String], *]

enum MenuAction[F[_]]:
  // запустить эффект (выполнить операцию робота)
  case Run [F[_]](action: F[Unit]) extends MenuAction[F]
  // войти в подменю — рекурсия даёт дерево
  case Goto[F[_]](sub: Menu[F])    extends MenuAction[F]
  // вернуться к родителю в стеке меню
  case Back[F[_]]()                extends MenuAction[F]
  // выйти из программы
  case Quit[F[_]]()                extends MenuAction[F]

// один пункт меню. номер не хранится — он генерируется по позиции при выводе
final case class MenuItem[F[_]](label: String, action: MenuAction[F])

// меню = заголовок + упорядоченный список пунктов
final case class Menu[F[_]](title: String, items: List[MenuItem[F]])
