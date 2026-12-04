import scala.compiletime.error
import java.util.Locale

// 1. Type Class contravariante para formateo seguro (Seccion 6)
trait Formateable[-A]:
  def formatear(valor: A): String

object Formateable:
  given Formateable[Valor] with
    def formatear(valor: Valor): String = valor match
      case Valor.Numero(v) => if v.isWhole then v.toLong.toString else v.toString
      case Valor.Texto(v)  => s"'$v'"

  given Formateable[Condicion] with
    def formatear(valor: Condicion): String = valor match
      case Condicion.Igual(c, v)      => s"Igual($c, ${summon[Formateable[Valor]].formatear(v)})"
      case Condicion.Distinto(c, v)   => s"Distinto($c, ${summon[Formateable[Valor]].formatear(v)})"
      case Condicion.Mayor(c, v)      => s"Mayor($c, $v)"
      case Condicion.Menor(c, v)      => s"Menor($c, $v)"
      case Condicion.MayorIgual(c, v) => s"MayorIgual($c, $v)"
      case Condicion.MenorIgual(c, v) => s"MenorIgual($c, $v)"
      case Condicion.Y(i, d)          => s"Y(${formatear(i)}, ${formatear(d)})"
      case Condicion.O(i, d)          => s"O(${formatear(i)}, ${formatear(d)})"

  given Formateable[Tabla] with
    def formatear(tabla: Tabla): String =
      val anchos = tabla.columnas.map { col =>
        val max_dato = tabla.filas.flatMap(_.columna(col)).map(_.length).maxOption.getOrElse(0)
        math.max(col.length, max_dato)
      }
      def formatear_fila(celdas: List[String]): String =
        celdas.zip(anchos).map((txt, ancho) => txt.padTo(ancho, ' ')).mkString(" | ")

      val cabecera = formatear_fila(tabla.columnas)
      val separador = anchos.map("-" * _).mkString("-+-")
      val cuerpo = tabla.filas.map(f => formatear_fila(tabla.columnas.map(c => f.columna(c).getOrElse(""))))
      (cabecera :: separador :: cuerpo).mkString("\n")

  given Formateable[Either[String, Tabla]] with
    def formatear(resultado: Either[String, Tabla]): String = resultado match
      case Right(tabla)  => summon[Formateable[Tabla]].formatear(tabla)
      case Left(mensaje) => s"fallo -> $mensaje"

// 2. Metodos de extension y DSL fluido
object DslCsv:
  private def formatear_numero(valor: Double): String =
    val redondeado = BigDecimal(valor).setScale(2, BigDecimal.RoundingMode.HALF_UP)
    if redondeado.isWhole then redondeado.toBigInt.toString
    else redondeado.toString

  extension [A](valor: A)
    def renderizar(using f: Formateable[A]): String =
      f.formatear(valor)

  extension (texto: String)
    def leer_csv: Either[String, Tabla] =
      LectorCsv.desde_archivo(texto)

    def parsear_csv: Either[String, Tabla] =
      LectorCsv.desde_texto(texto)

    def analizar_condicion: Either[String, Condicion] =
      ParserCondicion.analizar(texto)

  extension (tabla: Tabla)
    def filtrar(regla: String): Either[String, Tabla] =
      ParserCondicion.analizar(regla).map(cond => filtrar_cond(cond))

    def filtrar_cond(condicion: Condicion): Tabla =
      val nuevas_filas = tabla.filas.filter(f => EvaluadorCondicion.cumple(f, condicion))
      tabla.copy(filas = nuevas_filas)

    def transformar(columna: String)(funcion: Double => Double): Either[String, Tabla] =
      if !tabla.columnas.contains(columna) then
        Left(s"error: la columna '$columna' no existe")
      else
        val filas_actualizadas = tabla.filas.foldLeft[Either[String, List[Fila]]](Right(Nil)) {
          case (Left(err), _) => Left(err)
          case (Right(acumulado), fila) =>
            fila.numero(columna) match
              case None =>
                val crudo = fila.columna(columna).getOrElse("")
                Left(s"error: valor no numerico '$crudo' en columna '$columna'")
              case Some(num) =>
                val nuevo_texto = formatear_numero(funcion(num))
                val nuevos_datos = fila.datos.updated(columna, nuevo_texto)
                Right(acumulado :+ Fila(nuevos_datos))
        }
        filas_actualizadas.map(filas => tabla.copy(filas = filas))

    def seleccionar(columnas_elegidas: String*): Either[String, Tabla] =
      val faltantes = columnas_elegidas.filterNot(tabla.columnas.contains)
      if faltantes.nonEmpty then
        Left(s"error: columnas inexistentes: ${faltantes.mkString(", ")}")
      else
        val lista_cols = columnas_elegidas.toList
        val nuevas_filas = tabla.filas.map(f => Fila(lista_cols.map(c => c -> f.datos(c)).toMap))
        Right(Tabla(lista_cols, nuevas_filas))

  // Encadenamiento fluido sobre Either[String, Tabla]
  extension (resultado: Either[String, Tabla])
    def filtrar(regla: String): Either[String, Tabla] =
      resultado.flatMap(_.filtrar(regla))

    def filtrar_cond(condicion: Condicion): Either[String, Tabla] =
      resultado.map(_.filtrar_cond(condicion))

    def transformar(columna: String)(funcion: Double => Double): Either[String, Tabla] =
      resultado.flatMap(_.transformar(columna)(funcion))

    def seleccionar(columnas_elegidas: String*): Either[String, Tabla] =
      resultado.flatMap(_.seleccionar(columnas_elegidas*))

  // Operadores infijos para construir condiciones directamente como AST
  extension (izq: Condicion)
    infix def y(der: Condicion): Condicion = Condicion.Y(izq, der)
    infix def o(der: Condicion): Condicion = Condicion.O(izq, der)

  // 3. Metaprogramacion ligera en tiempo de compilacion (inline)
  inline def cargar_csv_seguro(inline ruta: String): Either[String, Tabla] =
    inline if ruta == "" then
      error("error de compilacion: la ruta del archivo csv no puede estar vacia")
    else
      LectorCsv.desde_archivo(ruta)