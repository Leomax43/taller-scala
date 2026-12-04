import DslCsv.*

@main def iniciar(): Unit =
  println("=== Prototipo Mini-DSL para CSV en Scala 3 ===\n")

  // 1. Flujo principal: leer, filtrar con parser, transformar y seleccionar
  println("--- 1. Pipeline fluido sobre datos.csv ---")
  val consulta = "edad > 18 y ciudad == 'La Serena'"
  println(s"regla     : $consulta")
  consulta.analizar_condicion.foreach(ast => println(s"ast       : ${ast.renderizar}\n"))

  val resultado = "datos.csv"
    .leer_csv
    .filtrar(consulta)
    .transformar("sueldo")(x => x * 1.15)
    .seleccionar("nombre", "edad", "ciudad", "sueldo")

  println(resultado.renderizar)
  println()

  // 2. Consulta compuesta con precedencia (y / o / parentesis)
  println("--- 2. Precedencia logica con parentesis ---")
  val consulta_compleja = "(ciudad == 'Coquimbo' o ciudad == 'Ovalle') y edad >= 18"
  println(s"regla     : $consulta_compleja")
  consulta_compleja.analizar_condicion.foreach(ast => println(s"ast       : ${ast.renderizar}\n"))

  val resultado_complejo = "datos.csv"
    .leer_csv
    .filtrar(consulta_compleja)
    .seleccionar("nombre", "edad", "ciudad")

  println(resultado_complejo.renderizar)
  println()

  // 3. Construccion de condiciones con operadores infijos sobre el AST
  println("--- 3. DSL interno con operadores infijos (y / o) ---")
  val regla_ast = Condicion.MayorIgual("sueldo", 900000) y Condicion.Distinto("ciudad", Valor.Texto("Ovalle"))
  println(s"ast       : ${regla_ast.renderizar}\n")

  val resultado_ast = "datos.csv"
    .leer_csv
    .filtrar_cond(regla_ast)
    .seleccionar("nombre", "ciudad", "sueldo")

  println(resultado_ast.renderizar)
  println()

  // 4. Metaprogramacion ligera en tiempo de compilacion (inline)
  println("--- 4. Carga validada en tiempo de compilacion (inline) ---")
  val carga_segura = cargar_csv_seguro("datos.csv").filtrar("edad < 18")
  println(carga_segura.renderizar)
  println()
  // Nota: si descomentas la siguiente linea, el proyecto NO compila:
  // val fallo_compilacion = cargar_csv_seguro("")

  // 5. Casos de error controlados
  println("--- 5. Manejo controlado de errores ---")
  println("archivo inexistente : " + "no_existe.csv".leer_csv.renderizar)
  println("sintaxis invalida   : " + "datos.csv".leer_csv.filtrar("edad >> 18").renderizar)
  println("columna inexistente : " + "datos.csv".leer_csv.transformar("bono")(_ + 100).renderizar)
  println("columna no numerica : " + "datos.csv".leer_csv.transformar("nombre")(_ * 2).renderizar)