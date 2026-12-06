import scala.io.Source
import scala.util.Using

case class Fila(datos: Map[String, String]):
  def columna(nombre: String): Option[String] =
    datos.get(nombre)

  def numero(nombre: String): Option[Double] =
    datos.get(nombre).flatMap(_.toDoubleOption)

case class Tabla(columnas: List[String], filas: List[Fila])

enum Valor:
  case Numero(valor: Double)
  case Texto(valor: String)

enum Condicion:
  case Igual(columna: String, valor: Valor)
  case Distinto(columna: String, valor: Valor)
  case Mayor(columna: String, valor: Double)
  case Menor(columna: String, valor: Double)
  case MayorIgual(columna: String, valor: Double)
  case MenorIgual(columna: String, valor: Double)
  case Y(izq: Condicion, der: Condicion)
  case O(izq: Condicion, der: Condicion)

object EvaluadorCondicion:
  def cumple(fila: Fila, condicion: Condicion): Boolean =
    condicion match
      case Condicion.Igual(col, Valor.Numero(v)) =>
        fila.numero(col).contains(v)
      case Condicion.Igual(col, Valor.Texto(v)) =>
        fila.columna(col).contains(v)
      case Condicion.Distinto(col, Valor.Numero(v)) =>
        fila.numero(col).exists(_ != v)
      case Condicion.Distinto(col, Valor.Texto(v)) =>
        fila.columna(col).exists(_ != v)
      case Condicion.Mayor(col, v) =>
        fila.numero(col).exists(_ > v)
      case Condicion.Menor(col, v) =>
        fila.numero(col).exists(_ < v)
      case Condicion.MayorIgual(col, v) =>
        fila.numero(col).exists(_ >= v)
      case Condicion.MenorIgual(col, v) =>
        fila.numero(col).exists(_ <= v)
      case Condicion.Y(izq, der) =>
        cumple(fila, izq) && cumple(fila, der)
      case Condicion.O(izq, der) =>
        cumple(fila, izq) || cumple(fila, der)

object LectorCsv:
  def desde_texto(contenido: String): Either[String, Tabla] =
    val lineas = contenido.split("\\r?\\n").map(_.trim).filter(_.nonEmpty).toList
    lineas match
      case Nil =>
        Left("error: el contenido csv esta vacio")
      case cabecera :: cuerpo =>
        val columnas = cabecera.split(",", -1).map(_.trim).toList
        if columnas.exists(_.isEmpty) then
          Left("error: hay columnas sin nombre en la cabecera")
        else if columnas.distinct.length != columnas.length then
          Left("error: hay columnas repetidas en la cabecera")
        else
          leer_filas(columnas, cuerpo)

  // Lee las filas despues de la cabecera, revisando que cada una tenga todas las columnas
  private def leer_filas(columnas: List[String], cuerpo: List[String]): Either[String, Tabla] =
    val filas_resultado = cuerpo.zipWithIndex.foldLeft[Either[String, List[Fila]]](Right(Nil)) {
      case (Left(err), _) => Left(err)
      case (Right(acumulado), (linea, indice)) =>
        val valores = linea.split(",", -1).map(_.trim).toList
        if valores.length != columnas.length then
          Left(s"error: la fila ${indice + 2} tiene ${valores.length} columnas y se esperaban ${columnas.length}")
        else
          val mapa = columnas.zip(valores).toMap
          Right(Fila(mapa) :: acumulado)
    }
    filas_resultado.map(filas => Tabla(columnas, filas.reverse))

  def desde_archivo(ruta: String): Either[String, Tabla] =
    Using(Source.fromFile(ruta, "UTF-8"))(_.mkString)
      .toEither
      .left
      .map(err => s"error al leer archivo '$ruta': ${err.getMessage}")
      .flatMap(desde_texto)