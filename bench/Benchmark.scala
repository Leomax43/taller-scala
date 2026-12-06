import DslCsv.*
import Operadores.*
import java.util.Locale
import scala.collection.mutable.ListBuffer

object BenchmarkUtil:

  private val ciudades = Array("La Serena", "Coquimbo", "Ovalle", "Vicuna")
  private val columnas = List("nombre", "edad", "ciudad", "sueldo")

  def generar_datos(n: Int): (Tabla, List[Map[String, String]]) =
    val filas_buf = ListBuffer.empty[Fila]
    val mapas_buf = ListBuffer.empty[Map[String, String]]
    var i = 0
    while i < n do
      val mapa = Map(
        "nombre" -> s"Persona_$i",
        "edad"   -> (16 + (i % 50)).toString,
        "ciudad" -> ciudades(i % ciudades.length),
        "sueldo" -> (400000 + (i % 20) * 50000).toString
      )
      filas_buf += Fila(mapa)
      mapas_buf += mapa
      i += 1
    (Tabla(columnas, filas_buf.toList), mapas_buf.toList)

  private def redondear_sueldo(valor: Double): String =
    val redondeado = BigDecimal(valor).setScale(2, BigDecimal.RoundingMode.HALF_UP)
    if redondeado.isWhole then redondeado.toBigInt.toString
    else redondeado.toString

  def pipeline_tradicional(filas: List[Map[String, String]]): List[Map[String, String]] =
    val resultado = ListBuffer.empty[Map[String, String]]
    val it = filas.iterator
    while it.hasNext do
      val fila = it.next()
      val edad_opt = fila.get("edad").flatMap(_.toDoubleOption)
      val ciudad_opt = fila.get("ciudad")
      if edad_opt.exists(_ > 18.0) && ciudad_opt.contains("La Serena") then
        val sueldo_opt = fila.get("sueldo").flatMap(_.toDoubleOption)
        sueldo_opt.foreach { s =>
          val nuevo_sueldo = redondear_sueldo(s * 1.15)
          resultado += Map(
            "nombre" -> fila.getOrElse("nombre", ""),
            "edad"   -> fila.getOrElse("edad", ""),
            "ciudad" -> fila.getOrElse("ciudad", ""),
            "sueldo" -> nuevo_sueldo
          )
        }
    resultado.toList

  def medir_ms(repeticiones: Int)(bloque: => Int): (Double, Int) =
    var total_ns = 0L
    var ultimo = 0
    var r = 0
    while r < repeticiones do
      val inicio = System.nanoTime()
      ultimo = bloque
      val fin = System.nanoTime()
      total_ns += (fin - inicio)
      r += 1
    ((total_ns.toDouble / repeticiones) / 1_000_000.0, ultimo)

  def fmt(valor: Double, decimales: Int = 2): String =
    String.format(Locale.US, s"%.${decimales}f", valor)

@main def benchmark(): Unit =
  import BenchmarkUtil.*
  println("=== Benchmark Reproducible - Mini-DSL CSV en Scala 3 ===")
  println(s"Java   : ${System.getProperty("java.version")} (${System.getProperty("java.vm.name")})")
  println(s"SO     : ${System.getProperty("os.name")} ${System.getProperty("os.arch")}")
  println(s"Nucleos: ${Runtime.getRuntime.availableProcessors()}")
  println()

  val iteraciones_ast = 100_000
  val warmup_ast = 10_000
  val consultas = Array(
    "edad > 18 y ciudad == 'La Serena'",
    "edad > 19 y ciudad == 'La Serena'"
  )

  var checksum = 0L

  var w = 0
  while w < warmup_ast do
    ParserCondicion.analizar(consultas(w & 1)).foreach(c => checksum += c.hashCode)
    val c_int = col("edad") > (18 + (w & 1)) && col("ciudad") === "La Serena"
    checksum += c_int.hashCode
    w += 1

  val inicio_ext = System.nanoTime()
  var i = 0
  while i < iteraciones_ast do
    ParserCondicion.analizar(consultas(i & 1)) match
      case Right(c) => checksum += c.hashCode
      case Left(_)  => ()
    i += 1
  val ms_ast_ext = (System.nanoTime() - inicio_ext) / 1_000_000.0
  val us_ast_ext = (ms_ast_ext * 1000.0) / iteraciones_ast

  val inicio_int = System.nanoTime()
  var j = 0
  while j < iteraciones_ast do
    val c = col("edad") > (18 + (j & 1)) && col("ciudad") === "La Serena"
    checksum += c.hashCode
    j += 1
  val ms_ast_int = (System.nanoTime() - inicio_int) / 1_000_000.0
  val us_ast_int = (ms_ast_int * 1000.0) / iteraciones_ast

  val speedup_ast = ms_ast_ext / ms_ast_int

  println("--- 1. Construccion del AST (100.000 iteraciones, tras warm-up de 10.000) ---")
  println(f"${"Enfoque"}%-30s | ${"Total (ms)"}%12s | ${"Promedio (us)"}%14s")
  println("-" * 62)
  println(f"${"DSL externo (RegexParsers)"}%-30s | ${fmt(ms_ast_ext)}%12s | ${fmt(us_ast_ext, 4)}%14s")
  println(f"${"DSL interno (col + ops)"}%-30s | ${fmt(ms_ast_int)}%12s | ${fmt(us_ast_int, 4)}%14s")
  println(s"Factor de aceleracion (DSL interno vs externo): ${fmt(speedup_ast, 1)}x\n")

  val consulta_pipe = "edad > 18 y ciudad == 'La Serena'"
  val cond_pipe = col("edad") > 18 && col("ciudad") === "La Serena"
  val tamanos = List(1_000, 10_000, 100_000)

  println("--- 2. Pipeline completo (filtrar + transformar + seleccionar) ---")
  println(f"${"Filas"}%10s | ${"DSL externo (ms)"}%17s | ${"DSL interno (ms)"}%17s | ${"Filas result."}%13s")
  println("-" * 66)

  var mapas_100k: List[Map[String, String]] = Nil
  var ms_ext_100k = 0.0
  var ms_int_100k = 0.0
  var filas_100k = 0

  for n <- tamanos do
    val (tabla, mapas) = generar_datos(n)
    if n == 100_000 then
      mapas_100k = mapas

    var r = 0
    while r < 3 do
      val _ = tabla.filtrar(consulta_pipe).transformar("sueldo")(_ * 1.15).seleccionar("nombre", "edad", "ciudad", "sueldo")
      val _ = tabla.filtrar_cond(cond_pipe).transformar("sueldo")(_ * 1.15).seleccionar("nombre", "edad", "ciudad", "sueldo")
      r += 1

    val reps = if n >= 100_000 then 5 else 10
    val (ms_ext, n_ext) = medir_ms(reps) {
      tabla
        .filtrar(consulta_pipe)
        .transformar("sueldo")(_ * 1.15)
        .seleccionar("nombre", "edad", "ciudad", "sueldo")
        .map(_.filas.length)
        .getOrElse(0)
    }
    val (ms_int, n_int) = medir_ms(reps) {
      tabla
        .filtrar_cond(cond_pipe)
        .transformar("sueldo")(_ * 1.15)
        .seleccionar("nombre", "edad", "ciudad", "sueldo")
        .map(_.filas.length)
        .getOrElse(0)
    }
    assert(n_ext == n_int, s"Conteo distinto: $n_ext vs $n_int")
    if n == 100_000 then
      ms_ext_100k = ms_ext
      ms_int_100k = ms_int
      filas_100k = n_int

    println(f"$n%10d | ${fmt(ms_ext)}%17s | ${fmt(ms_int)}%17s | $n_int%13d")
  println()

  var w2 = 0
  while w2 < 3 do
    checksum += pipeline_tradicional(mapas_100k).length
    w2 += 1

  val (ms_trad_100k, filas_trad) = medir_ms(5) {
    pipeline_tradicional(mapas_100k).length
  }
  assert(filas_trad == filas_100k, s"Conteo distinto vs tradicional: $filas_trad vs $filas_100k")

  println("--- 3. Comparativa sobre 100.000 filas: DSL vs Scala tradicional ---")
  println(f"${"Enfoque"}%-34s | ${"Tiempo (ms)"}%12s | ${"Overhead"}%10s | ${"Filas"}%8s")
  println("-" * 73)
  println(f"${"Scala tradicional (ListBuffer)"}%-34s | ${fmt(ms_trad_100k)}%12s | ${"1.00x"}%10s | $filas_trad%8d")
  println(f"${"Mini-DSL interno (col + ops)"}%-34s | ${fmt(ms_int_100k)}%12s | ${fmt(ms_int_100k / ms_trad_100k) + "x"}%10s | $filas_100k%8d")
  println(f"${"Mini-DSL externo (RegexParsers)"}%-34s | ${fmt(ms_ext_100k)}%12s | ${fmt(ms_ext_100k / ms_trad_100k) + "x"}%10s | $filas_100k%8d")
  println()
  println(s"(checksum anti-DCE: $checksum)")
