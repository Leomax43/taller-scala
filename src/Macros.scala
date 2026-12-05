import scala.quoted.*

// 3. Macro que revisa el nombre de una columna en tiempo de compilacion
// Usa la misma regla que el parser: minusculas, digitos y _, y no puede ser "y" ni "o"
object Macros:
  private val patron_nombre = "[a-z_][a-z0-9_]*".r

  def validar_columna(nombre: Expr[String])(using Quotes): Expr[Columna] =
    import quotes.reflect.report
    nombre.value match
      case Some(texto) if patron_nombre.matches(texto) && texto != "y" && texto != "o" =>
        '{ Columna(${ Expr(texto) }) }
      case Some(texto) =>
        report.errorAndAbort(
          s"error: nombre de columna invalido '$texto'. use minusculas, digitos o _ (y no 'y' ni 'o')",
          nombre
        )
      case None =>
        report.errorAndAbort(
          "error: col necesita un texto fijo. para nombres que cambian use columna(...)",
          nombre
        )