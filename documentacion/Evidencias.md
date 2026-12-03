# Evidencias de verificación

Versión 1.0 · 3 de diciembre de 2026 · Windows · Java 21 · Maven 3.9.11.

## Caja negra y JUnit

- 19 casos de consola aprobados. Entradas, salidas y estados en Resultados_Caja_Negra.json.
- Maven clean package: 25 pruebas JUnit, 0 fallos, 0 errores, 0 omitidas, BUILD SUCCESS. Se usaron dependencias locales de Maven.
- Retención deliberada por otro proceso: 10.0032 s alrededor de la apertura, incluida la resolución de ruta y propagación del error. El plazo de sondeo es 10 s.
- 10 compras y 10 cancelaciones con fallos inyectados, bytes intactos y reapertura verificada.
- Javadoc de Java 21 generado con -Xdoclint:missing, sin advertencias.

- Cinco procesos iniciaron a la vez sin CSV. Se publicó una sola carga inicial, se registró una compra y la reapertura conservó los bytes del CSV.

## Rendimiento local

| Operación | Dentro del límite | P95 (ms) | Máximo (ms) |
| --- | --- | --- | --- |
| Cartelera | 50/50 | 28.513 | 35.030 |
| Mapa | 50/50 | 31.592 | 34.491 |
| Folio | 50/50 | 32.852 | 33.522 |
| Funciones por fecha | 50/50 | 32.377 | 34.457 |
| Compra de diez asientos | 50/50 | 28.513 | 33.328 |
| Cancelación | 50/50 | 18.183 | 41.415 |
| Alta de función | 50/50 | 17.044 | 17.242 |

200 envíos en 39.813 s, incluidas 50 eliminaciones de preparación.

Las mediciones de consultas y escrituras usan cuatro instancias de servicio en una JVM. Las escrituras mantienen entre 39 y 40 funciones y un fondo de 100 asientos vigentes. Los registros históricos crecen a lo largo de la prueba.

Las cinco terminales, las altas empalmadas y la venta frente a eliminación se probaron en procesos Java independientes sobre disco local. Ubuntu y el montaje compartido entre equipos quedaron fuera de esta ejecución.

CP-03 falló en la primera corrida porque el guion buscaba una palabra genérica en los mensajes de rechazo. Se sustituyó por comprobaciones de cada mensaje observado y se repitió la corrida. La ejecución final registró 19 aprobados.

Referencias. Equipo5_ERS_PF_v1.1 e Instrucciones Entrega 3. Ambos PDF están incluidos en documentacion/fuentes.

