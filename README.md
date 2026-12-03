# Sistema de Gestión y Venta de Boletos para un Cine

Universidad Autónoma de Yucatán · Facultad de Matemáticas  
Construcción de Software · Equipo 5 · Entrega 3 · Versión 1.0

Aplicación de consola para consultar la cartelera, elegir asientos y comprar boletos. El personal puede vender en mostrador, consultar y cancelar compras por folio, registrar películas y funciones y consultar la ocupación.

## Ejecutar

Instala JDK 21 y Maven. Abre una terminal UTF-8 en la carpeta que contiene `pom.xml` y ejecuta:

```sh
mvn clean package
java -jar target/cine-equipo5-1.0.jar
```

Maven compila el código, ejecuta las pruebas y crea el JAR en `target/`. Al abrirse por primera vez, el programa crea `cine.csv` con una sala de 32 asientos y una función de ese día. Las siguientes ejecuciones recuperan los datos guardados en el mismo archivo.

La cuenta de ejemplo para taquilla es `taquilla` con clave `CineDemo2026`. Para comprar como cliente, introduce `1`, `1`, `1`, `A1,B2` y `S`.

## Configuración

`cine.properties` indica la ruta del CSV y la zona horaria del cine. Las rutas relativas se toman desde la carpeta de ese archivo. Para compartir datos entre terminales, configura la misma ruta y zona horaria, y usa un directorio existente con soporte para bloqueos y reemplazo atómico.

La carga personalizada permite definir cuentas y salas para un CSV nuevo. Se ejecuta antes de abrir por primera vez la configuración elegida:

```sh
java -jar target/cine-equipo5-1.0.jar cine.properties --inicializar
```

Ingresa cada usuario y contraseña. Pulsa Enter cuando se pida otro usuario para pasar a las salas. Escribe, por ejemplo, `1,4,8;2,4,20`, o pulsa Enter para usar una sala de 4 filas y 8 columnas.

## Pruebas y documentación

- `mvn test` ejecuta JUnit.
- `python verificacion/caja_negra.py --resultados caja-negra-local.json` ejecuta las pruebas de consola sobre el JAR compilado.
- `java -cp target/cine-equipo5-1.0.jar verificacion/MedirRendimiento.java medicion-temporal.csv` mide las operaciones sobre un CSV nuevo.
- [Javadoc](docs/index.html), [diagrama de clases](documentacion/DiagramaClases_Equipo.pdf), [matriz](documentacion/Trazabilidad.md), [plan imprimible](documentacion/Plan_y_Matriz_Equipo5.pdf) y [evidencias](documentacion/Evidencias.md).

El código fuente está en `src/main/` y las pruebas JUnit en `src/test/`. Los menús llaman a los servicios. La persistencia guarda una instantánea completa en un CSV UTF-8, con bloqueo compartido para consultar y exclusivo para actualizar. Las escrituras se validan antes de reemplazar el archivo de forma atómica. Las contraseñas se guardan como hash PBKDF2 con sal.

## Aportes por integrante

La columna **Proyecto de avance** recoge los aportes que registra el README original. La columna **Versión final** reúne los cambios implementados en el módulo que corresponde a cada integrante, junto con sus pruebas. La asignación de estos cambios al módulo se basa en los documentos de las entregas.

| Integrante | Proyecto de avance | Versión final |
| --- | --- | --- |
| **Domínguez Franco César Adrián** | Preparó los repositorios y la lectura y escritura de los CSV temporales. | El módulo de persistencia pasó a guardar el estado del cine en un único CSV UTF-8. El módulo incluye la creación automática en el primer arranque, la ruta configurable, la validación de registros y referencias, los bloqueos entre terminales y el reemplazo atómico. Su verificación cubre la reapertura, el vencimiento del bloqueo y la conservación del archivo ante fallos de escritura. |
| **Ek May Víctor Saúl** | Implementó el alta de películas y el modelo de funciones para la cartelera. | El catálogo incorpora la baja lógica de películas y la programación de funciones con hora de término calculada, control de empalmes por sala y consulta por fecha. Las pruebas abarcan horarios contiguos, dos altas simultáneas y el rechazo de nuevas funciones para una película inactiva. |
| **Lizama Solís Edrei Enrique** | Implementó el mapa, la selección de asientos, el cálculo del importe, la compra del cliente y la emisión del boleto con folio. | El módulo de venta incorpora la venta en mostrador, la consulta de disponibilidad y la revalidación al confirmar una compra. Sus pruebas cubren la venta de varios asientos como una sola operación y la competencia de cinco terminales por un mismo lugar. |
| **Ojeda Vales Leonardo** | Preparó los menús, la presentación de la cartelera, la validación de entradas y el acceso del trabajador con contraseña protegida por hash y sal. | El módulo de consola conecta todas las opciones de taquilla, controla el acceso por sesión e incluye la carga personalizada de cuentas y salas. Sus pruebas cubren el acceso válido, el rechazo de credenciales, el cierre de sesión y las entradas inválidas. |
| **Yupit Collí Rodrigo Irineo** | Implementó la consulta por folio y participó en la integración y las pruebas del prototipo. | El módulo de folios incorpora la cancelación completa, la liberación de asientos y la consulta de compras canceladas. La protección del historial impide borrar funciones con compras registradas. Las pruebas de integración verifican la consulta desde otra terminal y el resultado cuando coinciden una venta y una eliminación. |

Las pruebas, la matriz de trazabilidad y la documentación se organizan por módulo. El diagrama de clases y el plan de caja negra reúnen la integración del proyecto.
