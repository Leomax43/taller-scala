import DslCsv.*

class Pruebas extends munit.FunSuite:

  val csv_prueba: String =
    """nombre,edad,ciudad,sueldo
      |Ana,25,La Serena,850000
      |Luis,17,Coquimbo,450000
      |Carla,32,La Serena,1200000
      |Pedro,19,Ovalle,600000
      |Sofia,28,Coquimbo,950000
      |Diego,16,La Serena,400000
      |""".stripMargin

  test("parseo basico de csv desde texto") {
    val resultado = csv_prueba.parsear_csv
    assert(resultado.isRight)
    assertEquals(resultado.toOption.get.columnas, List("nombre", "edad", "ciudad", "sueldo"))
    assertEquals(resultado.toOption.get.filas.length, 6)
  }

  test("filtrado simple con operador numerico y texto") {
    val resultado = csv_prueba
      .parsear_csv
      .filtrar("edad > 18 y ciudad == 'La Serena'")

    val nombres = resultado.toOption.get.filas.flatMap(_.columna("nombre"))
    assertEquals(nombres, List("Ana", "Carla"))
  }

  test("precedencia logica: 'y' tiene mayor prioridad que 'o'") {
    val resultado = csv_prueba
      .parsear_csv
      .filtrar("ciudad == 'Ovalle' o ciudad == 'Coquimbo' y edad >= 18")

    val nombres = resultado.toOption.get.filas.flatMap(_.columna("nombre"))
    assertEquals(nombres, List("Pedro", "Sofia"))
  }

  test("precedencia alterada con parentesis") {
    val resultado = csv_prueba
      .parsear_csv
      .filtrar("(ciudad == 'Coquimbo' o ciudad == 'Ovalle') y edad < 20")

    val nombres = resultado.toOption.get.filas.flatMap(_.columna("nombre"))
    assertEquals(nombres, List("Luis", "Pedro"))
  }

  test("transformacion numerica de columna") {
    val resultado = csv_prueba
      .parsear_csv
      .filtrar("nombre == 'Ana'")
      .transformar("sueldo")(x => x * 1.15)

    val sueldo_nuevo = resultado.toOption.get.filas.head.columna("sueldo")
    assertEquals(sueldo_nuevo, Some("977500"))
  }

  test("seleccion de columnas especificas") {
    val resultado = csv_prueba
      .parsear_csv
      .filtrar("nombre == 'Carla'")
      .seleccionar("nombre", "sueldo")

    val tabla = resultado.toOption.get
    assertEquals(tabla.columnas, List("nombre", "sueldo"))
    assertEquals(tabla.filas.head.datos, Map("nombre" -> "Carla", "sueldo" -> "1200000"))
  }

  test("operadores infijos sobre AST de condiciones") {
    val regla = Condicion.Mayor("edad", 25) y Condicion.Distinto("ciudad", Valor.Texto("Coquimbo"))
    val resultado = csv_prueba.parsear_csv.filtrar_cond(regla)

    val nombres = resultado.toOption.get.filas.flatMap(_.columna("nombre"))
    assertEquals(nombres, List("Carla"))
  }

  test("renderizado seguro con Type Class Formateable") {
    val ast = "edad >= 18 y ciudad == 'La Serena'".analizar_condicion.toOption.get
    assertEquals(ast.renderizar, "Y(MayorIgual(edad, 18.0), Igual(ciudad, 'La Serena'))")

    val fallo = "no_existe.csv".leer_csv.renderizar
    assert(fallo.startsWith("fallo -> error al leer archivo"))
  }

  test("validacion en tiempo de compilacion con inline sobre datos.csv") {
    val resultado = cargar_csv_seguro("datos.csv").filtrar("edad < 18")
    val nombres = resultado.toOption.get.filas.flatMap(_.columna("nombre"))
    assertEquals(nombres, List("Luis", "Diego"))
  }

  test("casos de error: sintaxis invalida y palabras reservadas") {
    assert("edad >> 18".analizar_condicion.isLeft)
    assert("y == 10".analizar_condicion.isLeft)
    assert("".analizar_condicion.isLeft)
  }

  test("casos de error: columna inexistente o no numerica") {
    assertEquals(
      csv_prueba.parsear_csv.transformar("bono")(_ + 10),
      Left("error: la columna 'bono' no existe")
    )
    assertEquals(
      csv_prueba.parsear_csv.transformar("nombre")(_ * 2),
      Left("error: valor no numerico 'Ana' en columna 'nombre'")
    )
  }

  test("casos de error: csv mal formado o vacio") {
    assert("".parsear_csv.isLeft)
    val mal_formado = "a,b\n1,2,3"
    assert(mal_formado.parsear_csv.isLeft)
  }

  test("validacion en tiempo de compilacion: cargar_csv_seguro rechaza ruta vacia o en blanco") {
    val err_vacia = compileErrors("""cargar_csv_seguro("")""")
    assert(err_vacia.contains("no puede estar vacia"), err_vacia)

    val err_blanca = compileErrors("""cargar_csv_seguro("   ")""")
    assert(err_blanca.contains("no puede estar en blanco"), err_blanca)
  }

  test("seguridad de tipos: Formateable rechaza tipos sin given") {
    val errores = compileErrors("123.renderizar")
    assert(errores.contains("no existe un Formateable definido para el tipo Int"), errores)
  }

  test("casos de error: transformar con NaN o infinito (division por cero)") {
    val res_inf = csv_prueba.parsear_csv.transformar("sueldo")(_ / 0.0)
    assert(res_inf.isLeft)
    assert(res_inf.left.exists(_.contains("resultado numerico invalido")))

    val res_nan = csv_prueba.parsear_csv.transformar("sueldo")(x => (x - x) / 0.0)
    assert(res_nan.isLeft)
    assert(res_nan.left.exists(_.contains("resultado numerico invalido")))
  }

  test("casos de error: seleccionar columna inexistente o sin argumentos") {
    assertEquals(
      csv_prueba.parsear_csv.seleccionar("nombre", "bono"),
      Left("error: columnas inexistentes: bono")
    )
    assertEquals(
      csv_prueba.parsear_csv.seleccionar(),
      Left("error: debe seleccionar al menos una columna")
    )
  }

  test("parser externo: operador numerico sobre texto, negativos, decimales e identificadores con y/o") {
    assert("ciudad > 'La Serena'".analizar_condicion.isLeft)
    assertEquals("saldo < -50".analizar_condicion, Right(Condicion.Menor("saldo", -50.0)))
    assertEquals("sueldo >= 100.5".analizar_condicion, Right(Condicion.MayorIgual("sueldo", 100.5)))
    assertEquals("origen == 'Chile'".analizar_condicion, Right(Condicion.Igual("origen", Valor.Texto("Chile"))))
    assertEquals("year > 2020".analizar_condicion, Right(Condicion.Mayor("year", 2020.0)))
  }

  test("renderizado de Tabla con filas y tabla vacia tras filtrar sin coincidencias") {
    val con_filas = csv_prueba
      .parsear_csv
      .filtrar("nombre == 'Ana'")
      .seleccionar("nombre", "edad")
      .renderizar

    val esperado_con_filas = List(
      "nombre | edad",
      "-------+-----",
      "Ana    | 25  "
    ).mkString("\n")
    assertEquals(con_filas, esperado_con_filas)

    val tabla_vacia = csv_prueba
      .parsear_csv
      .filtrar("edad > 99")
      .seleccionar("nombre", "edad")
      .renderizar

    val esperado_vacia = List(
      "nombre | edad",
      "-------+-----"
    ).mkString("\n")
    assertEquals(tabla_vacia, esperado_vacia)
  }