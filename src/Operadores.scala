import scala.annotation.implicitNotFound

// 1. Type Classes que deciden con que valores se puede comparar una columna (Seccion 6)
// Si no hay given para un tipo, la comparacion no compila
@implicitNotFound("error: no se puede usar ${A} con >, <, >= o <=. solo se aceptan Int o Double")
trait Numerico[A]:
  def a_double(valor: A): Double

object Numerico:
  given Numerico[Int] with
    def a_double(valor: Int): Double = valor.toDouble

  given Numerico[Double] with
    def a_double(valor: Double): Double = valor

@implicitNotFound("error: no se puede comparar una columna con ${A}. solo se aceptan Int, Double o String")
trait ValorCsv[A]:
  def a_valor(valor: A): Valor

object ValorCsv:
  given ValorCsv[Int] with
    def a_valor(valor: Int): Valor = Valor.Numero(valor.toDouble)

  given ValorCsv[Double] with
    def a_valor(valor: Double): Valor = Valor.Numero(valor)

  given ValorCsv[String] with
    def a_valor(valor: String): Valor = Valor.Texto(valor)

// 2. Columna con operadores sobrecargados que arman nodos del AST Condicion
// Se usa === y =!= porque == no se puede redefinir (viene de Any)
case class Columna(nombre: String):
  def >[A](valor: A)(using n: Numerico[A]): Condicion =
    Condicion.Mayor(nombre, n.a_double(valor))

  def <[A](valor: A)(using n: Numerico[A]): Condicion =
    Condicion.Menor(nombre, n.a_double(valor))

  def >=[A](valor: A)(using n: Numerico[A]): Condicion =
    Condicion.MayorIgual(nombre, n.a_double(valor))

  def <=[A](valor: A)(using n: Numerico[A]): Condicion =
    Condicion.MenorIgual(nombre, n.a_double(valor))

  def ===[A](valor: A)(using v: ValorCsv[A]): Condicion =
    Condicion.Igual(nombre, v.a_valor(valor))

  def =!=[A](valor: A)(using v: ValorCsv[A]): Condicion =
    Condicion.Distinto(nombre, v.a_valor(valor))

object Operadores:
  // col revisa el nombre de la columna al compilar (ver Macros.scala)
  inline def col(inline nombre: String): Columna =
    ${ Macros.validar_columna('nombre) }

  // Para nombres que se conocen recien al ejecutar (no se valida al compilar)
  def columna(nombre: String): Columna =
    Columna(nombre)

  // && y || respetan la precedencia de siempre: && se agrupa antes que ||
  // (y / o son palabras, por eso en Scala tienen la misma precedencia entre si)
  extension (izq: Condicion)
    def &&(der: Condicion): Condicion = Condicion.Y(izq, der)
    def ||(der: Condicion): Condicion = Condicion.O(izq, der)