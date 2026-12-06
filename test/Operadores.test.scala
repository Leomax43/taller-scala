import DslCsv.*
import Operadores.*

class PruebasOperadores extends munit.FunSuite:

  val csv_prueba: String =
    """nombre,edad,ciudad,sueldo
      |Ana,25,La Serena,850000
      |Luis,17,Coquimbo,450000
      |Carla,32,La Serena,1200000
      |Pedro,19,Ovalle,600000
      |Sofia,28,Coquimbo,950000
      |Diego,16,La Serena,400000
      |""".stripMargin

  test("cada operador de columna genera su nodo del AST") {
    assertEquals(col("edad") > 18, Condicion.Mayor("edad", 18))
    assertEquals(col("edad") < 18.5, Condicion.Menor("edad", 18.5))
    assertEquals(col("edad") >= 18, Condicion.MayorIgual("edad", 18))
    assertEquals(col("edad") <= 18, Condicion.MenorIgual("edad", 18))
    assertEquals(col("ciudad") === "Ovalle", Condicion.Igual("ciudad", Valor.Texto("Ovalle")))
    assertEquals(col("edad") === 25, Condicion.Igual("edad", Valor.Numero(25)))
    assertEquals(col("ciudad") =!= "Ovalle", Condicion.Distinto("ciudad", Valor.Texto("Ovalle")))
  }

  test("equivalencia: el texto del parser y los operadores dan el mismo AST") {
    assertEquals(
      "edad > 18 y ciudad == 'La Serena'".analizar_condicion,
      Right(col("edad") > 18 && col("ciudad") === "La Serena")
    )
    assertEquals(
      "(ciudad == 'Coquimbo' o ciudad == 'Ovalle') y edad >= 18".analizar_condicion,
      Right((col("ciudad") === "Coquimbo" || col("ciudad") === "Ovalle") && col("edad") >= 18)
    )
  }

  test("precedencia: && se agrupa antes que ||, igual que y antes que o en el parser") {
    assertEquals(
      "ciudad == 'Ovalle' o ciudad == 'Coquimbo' y edad >= 18".analizar_condicion,
      Right(col("ciudad") === "Ovalle" || col("ciudad") === "Coquimbo" && col("edad") >= 18)
    )
  }

  test("contratiempo: y / o tienen la misma precedencia en Scala y se agrupan de izquierda a derecha") {
    val a = col("edad") > 1
    val b = col("edad") > 2
    val c = col("edad") > 3
    assertEquals(a o b y c, Condicion.Y(Condicion.O(a, b), c))
  }

  test("pipeline completo con operadores, transformar y seleccionar") {
    val resultado = csv_prueba
      .parsear_csv
      .filtrar_cond(col("edad") >= 18 && col("ciudad") =!= "Ovalle")
      .transformar("sueldo")(x => x * 1.15)
      .seleccionar("nombre", "sueldo")

    val filas = resultado.toOption.get.filas.map(f => (f.datos("nombre"), f.datos("sueldo")))
    assertEquals(filas, List(("Ana", "977500"), ("Carla", "1380000"), ("Sofia", "1092500")))
  }

  test("columna creada con columna(...) para nombres que cambian") {
    val nombre = "edad"
    assertEquals(columna(nombre) > 18, col("edad") > 18)
  }

  test("seguridad de tipos: > con texto no compila") {
    val errores = compileErrors("""col("ciudad") > "A"""")
    assert(errores.contains("solo se aceptan Int o Double"), errores)
  }

  test("seguridad de tipos: === con Boolean no compila") {
    val errores = compileErrors("""col("edad") === true""")
    assert(errores.contains("solo se aceptan Int, Double o String"), errores)
  }

  test("macro: nombre de columna invalido no compila") {
    assert(compileErrors("""col("Ciudad")""").contains("nombre de columna invalido"))
    assert(compileErrors("""col("mi columna")""").contains("nombre de columna invalido"))
    assert(compileErrors("""col("y")""").contains("nombre de columna invalido"))
  }

  test("macro: col con un nombre que no es fijo no compila") {
    val errores = compileErrors("""{ val n = "edad"; col(n) }""")
    assert(errores.contains("texto fijo"), errores)
  }

  test("columna inexistente en el filtro ahora es un error y no una tabla vacia") {
    assertEquals(
      csv_prueba.parsear_csv.filtrar("edadd > 18"),
      Left("error: columnas inexistentes en la condicion: edadd")
    )
    assertEquals(
      csv_prueba.parsear_csv.filtrar_cond(columna("bono") > 10 || columna("bono2") > 1),
      Left("error: columnas inexistentes en la condicion: bono, bono2")
    )
  }

  test("casos de error: cabecera con columnas repetidas o sin nombre") {
    assertEquals("a,a\n1,2".parsear_csv, Left("error: hay columnas repetidas en la cabecera"))
    assertEquals("a,,c\n1,2,3".parsear_csv, Left("error: hay columnas sin nombre en la cabecera"))
  }

  test("macro: identificadores que empiezan con y/o son validos en col(...)") {
    assertEquals(col("origen") === "Chile", Condicion.Igual("origen", Valor.Texto("Chile")))
    assertEquals(col("year") > 2020, Condicion.Mayor("year", 2020.0))
  }

  test("operadores sobrecargados con numeros negativos y decimales") {
    assertEquals(col("saldo") < -50, Condicion.Menor("saldo", -50.0))
    assertEquals(col("sueldo") >= 100.5, Condicion.MayorIgual("sueldo", 100.5))
  }