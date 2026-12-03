# Matriz de trazabilidad · Equipo 5

ERS 1.1 · Programa 1.0 · Ejecución del 3 de diciembre de 2026.

| Requisito | Descripción | Clase(s) | Método(s) o archivo | Casos o evidencia | Estado |
| --- | --- | --- | --- | --- | --- |
| RF-01 | Cartelera del día | VentaServicio, MenuCine | cartelera, cartelera | CP-01, CP-13 | Cumplido |
| RF-02 | Mapa y símbolos | MenuCine, VentaServicio | mapa, flujoCompra | CP-01, CP-18 | Cumplido |
| RF-03 | Selección y resumen | VentaServicio, SeleccionAsientos, Seleccion | seleccionar, interpretar, total | CP-02, CP-03, CP-18 | Cumplido |
| RF-04 | Confirmación de cliente | VentaServicio, AlmacenCsv | confirmar, registrar | CP-02, CP-03, CP-19 | Cumplido |
| RF-05 | Boleto persistido | MenuCine, VentaServicio, AlmacenCsv | imprimirBoleto, leerBoleto, boleto | CP-02, CP-05 | Cumplido |
| RF-06 | Inicio de sesión | PersonalServicio, Clave | entrar, verificar | CP-04 | Cumplido |
| RF-07 | Autorización y salida | MenuCine, PersonalServicio | menuTrabajador, exigirSesion, salir | CP-04, PV-05 | Cumplido |
| RF-08 | Venta de taquilla | PersonalServicio, MenuCine | funcionesEnVenta, confirmar, vender | CP-09 | Cumplido |
| RF-09 | Consulta por folio | PersonalServicio, VentaServicio, AlmacenCsv | consultar, leerBoleto, boleto | CP-05, CP-06 | Cumplido |
| RF-10 | Cancelación indivisible | PersonalServicio, AlmacenCsv, Instantanea | cancelar, ocupados | CP-06, PV-04 | Cumplido |
| RF-11 | Alta de película | PersonalServicio, AlmacenCsv | registrarPelicula, agregarPelicula | CP-07 | Cumplido |
| RF-12 | Baja lógica de película | PersonalServicio, AlmacenCsv | baja, agregarFuncion | CP-07, PV-05 | Cumplido |
| RF-13 | Alta y control de empalmes | PersonalServicio, AlmacenCsv, Instantanea | registrarFuncion, agregarFuncion, empalme | CP-08, CP-15 | Cumplido |
| RF-14 | Funciones por fecha | PersonalServicio, MenuCine | funciones, consultarFunciones | CP-08 | Cumplido |
| RF-15 | Borrado de función sin compras | PersonalServicio, AlmacenCsv | eliminar | CP-09, CP-16 | Cumplido |
| RF-16 | Disponibilidad en taquilla | PersonalServicio, Disponibilidad, MenuCine | disponibilidad, libres, mapa | CP-06, CP-09 | Cumplido |
| RF-17 | Exclusión de venta doble | AlmacenCsv, Instantanea | bajoBloqueo, registrar, ocupados | CP-14, CP-17 | Cumplido localmente |
| RF-18 | Compra de todos los asientos o ninguno | AlmacenCsv, ArchivoCsv | registrar, guardar | CP-02, CP-16, CP-17, CP-19, PV-04 | Cumplido localmente |
| RF-19 | Hash y sal | Clave, Main, Instantanea | crear, credencial, cargar | CP-10, PV-05 | Cumplido |
| RF-20 | Persistencia tras reinicio | Main, AlmacenCsv, ArchivoCsv | iniciar, ejecutar, guardar | CP-05, CP-11, CP-17 | Cumplido localmente |
| RNF-01 | Consultas en ≤2 s | MedirRendimiento, VentaServicio, PersonalServicio | medirConsultas, cartelera, mapa, consultar, funciones | PV-01 | Verificado en servicio local |
| RNF-02 | Escrituras en ≤3 s | MedirRendimiento, PersonalServicio | medirEscrituras, confirmar, cancelar, registrarFuncion | PV-02 | Verificado en servicio local |
| RNF-03 | Cinco terminales y plazo de bloqueo | AlmacenCsv, AtomicidadTest | bajoBloqueo, esperaAcotadaConBloqueoExternoYArchivoIntacto | CP-14, PV-03 | Verificado localmente |
| RNF-04 | Volumen de referencia | MedirRendimiento | crearCarga, medirConsultas, medirEscrituras | PV-01, PV-02 | Verificado en servicio local |
| RNF-05 | Integridad de ventas | AlmacenCsv, Instantanea | registrar, ocupados, cargar | CP-14, CP-17 | Cumplido localmente |
| RNF-06 | Atomicidad ante fallos | ArchivoCsv, AtomicidadTest | guardar, diezFallosDeCompraYDiezDeCancelacionConservanElCsv | PV-04 | Cumplido localmente |
| RNF-07 | Entradas inválidas | MenuCine, SeleccionAsientos | intentar, identificador, interpretar | CP-03, CP-04, CP-05, CP-08, CP-12 | Cumplido en casos ejecutados |
| RNF-08 | Protección de contraseñas | Clave, Instantanea | derivar, cargar | CP-10, PV-05 | Cumplido |
| RNF-09 | Validez del CSV | ArchivoCsv, Instantanea | fila, leer, cargar | CP-07, CP-11, PV-04 | Cumplido |
| RNF-10 | Control de acceso | PersonalServicio, MenuCine | exigirSesion, menuTrabajador | CP-04, PV-05 | Cumplido |
| RNF-11 | Navegación por menús | MenuCine | ejecutar, cliente, flujoCompra, menuTrabajador | CP-01, CP-02, CP-04 | Cumplido |
| RNF-12 | Mensajes con motivo y siguiente acción | MenuCine y servicios | intentar, linea, entrar, leerBoleto | CP-03, CP-04, CP-08, CP-12 | Parcial. Mensajes literales de autenticación y folio indican el motivo |
| RNF-13 | Pantallas de hasta 80 columnas | MenuCine | linea, mapa | CP-12, CP-18 | Cumplido en casos ejecutados |
| RNF-14 | Windows, Ubuntu y montaje compartido | Main, AlmacenCsv, ArchivoCsv | iniciar, bajoBloqueo, guardar | CP-01 a CP-03, CP-14, PV-03, PV-06 | Pendiente de Ubuntu y pruebas en montaje entre equipos |
| RNF-15 | Configuración externa | Main | iniciar, cine.properties | CP-13 | Cumplido |
| RNF-16 | Separación por paquetes | MenuCine, VentaServicio, PersonalServicio | src/main y dependencias de consola | PV-07 | Cumplido |
| RNF-17 | Javadoc público | Clases de src/main | docs/index.html y comando Javadoc | PV-08 | Cumplido |
| RNF-18 | Pruebas de la capa de servicio | VentaServicioTest, PersonalServicioTest, FlujoPersonalTest | src/test/servicio, reporte de Surefire | PV-05 | Cumplido localmente |
| RNF-19 | Compilación en un comando | Maven | pom.xml, mvn clean package | PV-06 | Verificado con JDK 21 y Maven en Windows |
| RNF-20 | Interfaz en español | MenuCine, Main, servicios | ejecutar, imprimirBoleto, mensajes | CP-01 a CP-09, CP-18, CP-19 | Cumplido en casos ejecutados |
| RNF-21 | Dependencias y procedencia | Maven y equipo | pom.xml, revisión del repositorio base | PV-07 | Dependencias verificadas. Procedencia histórica sin verificar |
| RNF-22 | Caja negra y cobertura de la ERS | Guion de caja negra | verificacion/caja_negra.py y plan | CP-01 a CP-19 | Cumplido en entorno local |

Los casos CP y PV se describen en el [plan imprimible](Plan_y_Matriz_Equipo5.pdf).
