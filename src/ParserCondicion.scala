import scala.util.parsing.combinator.RegexParsers

object ParserCondicion extends RegexParsers:

  def expresion: Parser[Condicion] =
    disyuncion

  def disyuncion: Parser[Condicion] =
    conjuncion ~ rep("""\bo\b""".r ~> conjuncion) ^^ { case primero ~ resto =>
      resto.foldLeft(primero)((acumulado, siguiente) => Condicion.O(acumulado, siguiente))
    }

  def conjuncion: Parser[Condicion] =
    atomo ~ rep("""\by\b""".r ~> atomo) ^^ { case primero ~ resto =>
      resto.foldLeft(primero)((acumulado, siguiente) => Condicion.Y(acumulado, siguiente))
    }

  def atomo: Parser[Condicion] =
    "(" ~> expresion <~ ")"
      | comparacion_numerica
      | comparacion_igualdad

  def comparacion_numerica: Parser[Condicion] =
    identificador ~ (">=" | "<=" | ">" | "<") ~ numero ^^ {
      case col ~ ">=" ~ num => Condicion.MayorIgual(col, num)
      case col ~ "<=" ~ num => Condicion.MenorIgual(col, num)
      case col ~ ">"  ~ num => Condicion.Mayor(col, num)
      case col ~ _    ~ num => Condicion.Menor(col, num)
    }

  def comparacion_igualdad: Parser[Condicion] =
    identificador ~ ("==" | "!=") ~ valor ^^ {
      case col ~ "==" ~ v => Condicion.Igual(col, v)
      case col ~ _    ~ v => Condicion.Distinto(col, v)
    }

  def valor: Parser[Valor] =
    numero ^^ (n => Valor.Numero(n))
      | texto_comillas ^^ (t => Valor.Texto(t))

  def numero: Parser[Double] =
    """-?\d+(\.\d+)?""".r ^^ (_.toDouble)

  def texto_comillas: Parser[String] =
    """'[^']*'""".r ^^ (s => s.substring(1, s.length - 1))

  def identificador: Parser[String] =
    """(?!\b(?:y|o)\b)[a-z_][a-z0-9_]*""".r

  def analizar(entrada: String): Either[String, Condicion] =
    parseAll(expresion, entrada) match
      case Success(condicion, _) =>
        Right(condicion)
      case fallo: NoSuccess =>
        Left(s"error de sintaxis en columna ${fallo.next.pos.column}: ${fallo.msg}")