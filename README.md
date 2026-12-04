# Mini-DSL para Filtrado y Transformación de CSV en Scala 3

Prototipo funcional desarrollado para el **Taller 2 de Lenguajes de Programación** (Universidad Católica del Norte).  
Implementa un Lenguaje de Dominio Específico (DSL) fluido para leer archivos CSV, filtrar registros mediante consultas escritas en lenguaje natural/lógico, transformar columnas numéricas y seleccionar campos, aprovechando las capacidades de extensibilidad sintáctica y el sistema de tipos de **Scala 3**.

## Características principales

* **Parser Combinators (`RegexParsers`):** Analizador sintáctico formal que convierte reglas de texto (como `"edad > 18 y ciudad == 'La Serena'"`) en un Árbol de Sintaxis Abstracta (`Condicion`), respetando la precedencia lógica (`y` sobre `o`) y el uso de paréntesis.
* **AST y Evaluación de Tablas:** Modelo inmutable (`Tabla`, `Fila`, `Condicion`, `Valor`) con manejo controlado de errores mediante `Either[String, Tabla]`, evitando excepciones no controladas en tiempo de ejecución.
* **Métodos de Extensión (`extension`) y Pipeline Fluido:** Interfaz sintáctica que permite encadenar `.leer_csv`, `.filtrar`, `.transformar` y `.seleccionar` directamente desde un `String` o sobre resultados `Either`.
* **Operadores Infijos sobre el AST:** Construcción directa de reglas compuestas usando `y` / `o` sobre nodos `Condicion`.
* **Type Class Contravariante (`Formateable[-A]`):** Renderizado seguro en tiempo de compilación (`given` / `using`) para imprimir tablas alineadas, árboles AST y mensajes de error.
* **Metaprogramación Ligera (`inline`):** Validación en tiempo de compilación (`cargar_csv_seguro`) que impide compilar si se entrega una ruta de archivo vacía.
* **Pruebas Unitarias (`MUnit`):** Suite de 12 pruebas que verifican parseo de CSV, precedencia lógica, transformaciones con precisión decimal (`BigDecimal`), selección de columnas, Type Classes y casos de error.

## Gramática de Condiciones (BNF)

```bnf
<expresion>            ::= <disyuncion>
<disyuncion>           ::= <conjuncion> ( "o" <conjuncion> )*
<conjuncion>           ::= <atomo> ( "y" <atomo> )*
<atomo>                ::= "(" <expresion> ")"
                         | <comparacion_numerica>
                         | <comparacion_igualdad>

<comparacion_numerica> ::= <id> ( ">=" | "<=" | ">" | "<" ) <numero>
<comparacion_igualdad> ::= <id> ( "==" | "!=" ) ( <numero> | <texto> )
```

## Estructura del proyecto

```text
taller-scala/
├── project.scala              # Configuración de Scala 3 y dependencias
├── datos.csv                  # Archivo de datos de prueba
├── README.md                  # Documentación del repositorio
├── src/
│   ├── Modelo.scala           # Estructuras Tabla/Fila, AST Condicion, Evaluador y LectorCsv
│   ├── ParserCondicion.scala  # Parser Combinator con RegexParsers
│   ├── DslCsv.scala           # Métodos de extensión, Type Class Formateable e inline
│   └── Main.scala             # Demostración ejecutable del prototipo
└── test/
    └── Pruebas.test.scala     # Suite de pruebas unitarias (MUnit)
```

## Requisitos previos

* **Java JDK 17** o superior.
* **Scala CLI** (instalable vía Coursier o `winget install virtuslab.scalacli`).

## Cómo ejecutar el proyecto

Desde la carpeta raíz del repositorio:

1. **Compilar el proyecto:**
   ```bash
   scala-cli compile .
   ```

2. **Ejecutar la demostración principal:**
   ```bash
   scala-cli run .
   ```

3. **Ejecutar la suite de pruebas unitarias:**
   ```bash
   scala-cli test .
   ```

## Ejemplos de uso del DSL

```scala
import DslCsv.*

// 1. Pipeline completo: leer, filtrar, transformar y seleccionar
val resultado = "datos.csv"
  .leer_csv
  .filtrar("edad > 18 y ciudad == 'La Serena'")
  .transformar("sueldo")(x => x * 1.15)
  .seleccionar("nombre", "edad", "ciudad", "sueldo")

println(resultado.renderizar)

// 2. Construcción de reglas con operadores infijos sobre el AST
val regla = Condicion.MayorIgual("sueldo", 900000) y
            Condicion.Distinto("ciudad", Valor.Texto("Ovalle"))

val filtrado = "datos.csv".leer_csv.filtrar_cond(regla)
println(filtrado.renderizar)

// 3. Carga validada en tiempo de compilación (inline)
val menores = cargar_csv_seguro("datos.csv").filtrar("edad < 18")
println(menores.renderizar)
```

## Equipo de trabajo

* **Asignatura:** Lenguajes de Programación — 2° Semestre 2026
* **Docente:** Prof. Paul Leger | **Ayudante:** Monserratt Aravena
* **Integrantes:**
  * [Nombre Integrante 1]
  * [Nombre Integrante 2]
  * Maximiliano Pastén Nayem