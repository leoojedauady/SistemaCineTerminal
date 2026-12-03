"""Ejecuta el JAR como usuario de consola. Python no es dependencia del programa."""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from pathlib import Path
import base64
import csv
import json
import os
import subprocess
import tempfile
import time

RAIZ = Path(__file__).resolve().parents[1]
JAR = RAIZ / 'target/cine-equipo5-1.0.jar'
JAVA = str(Path(os.environ['JAVA_HOME']) / 'bin' / 'java') if 'JAVA_HOME' in os.environ else 'java'
ACCESO = ['2', 'taquilla', 'CineDemo2026']
RESULTADOS = []

class Escenario:
    """Reúne entradas y salidas sin acceder a las clases del programa."""

    def __init__(self, carpeta):
        self.carpeta = carpeta
        carpeta.mkdir()
        self.config = carpeta / 'cine.properties'
        self.csv = carpeta / 'cine.csv'
        self.config.write_text('csv=cine.csv\nzona=America/Mexico_City\n', encoding='utf-8')
        self.comando = [JAVA, '-jar', str(JAR), str(self.config)]
        self.salidas = 0

    def ejecutar(self, entradas=(), modo=None):
        return subprocess.run(self.comando + ([modo] if modo else []),
                              input='\n'.join(entradas) + '\n', capture_output=True,
                              encoding='utf-8', timeout=25)

    def iniciar(self):
        assert not self.csv.exists()
        salida = self.ejecutar(['0'])
        assert salida.returncode == 0 and self.csv.is_file(), salida.stderr

    def consola(self, *entradas):
        salida = self.ejecutar(entradas)
        assert salida.returncode == 0, salida.stderr
        assert not salida.stderr, salida.stderr
        return salida.stdout

    def filas(self, tipo):
        with self.csv.open(encoding='utf-8', newline='') as flujo:
            return [fila for fila in csv.reader(flujo) if fila[0] == tipo]

    def esperar(self, entradas, marca):
        """Deja una terminal detenida en un indicador visible antes de confirmar."""
        self.salidas += 1
        ruta = self.carpeta / ('terminal-%d.txt' % self.salidas)
        with ruta.open('wb') as salida:
            proceso = subprocess.Popen(self.comando, stdin=subprocess.PIPE, stdout=salida,
                                       stderr=subprocess.STDOUT, encoding='utf-8')
        proceso.stdin.write('\n'.join(entradas) + '\n')
        proceso.stdin.flush()
        limite = time.monotonic() + 15
        while time.monotonic() < limite and proceso.poll() is None:
            if marca in ruta.read_text(encoding='utf-8', errors='replace'):
                return proceso, ruta
            time.sleep(.02)
        proceso.kill()
        proceso.communicate()
        raise AssertionError('No apareció %s en %s' % (marca, ruta.read_text(encoding='utf-8')))

    @staticmethod
    def finalizar(terminal, entradas):
        proceso, ruta = terminal
        proceso.communicate('\n'.join(entradas) + '\n', timeout=25)
        assert proceso.returncode == 0
        return ruta.read_text(encoding='utf-8')

def exigir(salida, *textos):
    for texto in textos:
        assert texto in salida, 'Falta %r. Salida:\n%s' % (texto, salida)
    return ' / '.join(textos)

def ejecutar(id_, requisitos, pre, entrada, esperado, prueba):
    try:
        obtenido = prueba()
        estado = 'Aprobado'
    except Exception as error:
        obtenido = str(error)
        estado = 'Fallido'
    RESULTADOS.append(dict(id=id_, requisitos=requisitos, pre=pre, entrada=entrada,
                           esperado=esperado, obtenido=obtenido, estado=estado))
    print(id_, estado, obtenido[:250], flush=True)

def principal(carpeta):
    e = Escenario(carpeta / 'principal')
    e.iniciar()
    fecha = datetime.strptime(e.filas('funcion')[0][4][:10], '%Y-%m-%d')
    futuro = (fecha + timedelta(days=1)).strftime('%d/%m/%Y')
    hoy = fecha.strftime('%d/%m/%Y')
    ejecutar('CP-01', 'RF-01, RF-02', 'Demo, sala con 32 lugares libres',
             'Cliente, cartelera, 99, 1, A1', 'Cartelera, ID rechazado y mapa con [ ] y [*].',
             lambda: exigir(e.consola('1','1','99','1','A1','N','0','0'),
                            'Viaje al cenote','32 disponibles','La función no existe','[ ]','[*]'))
    ejecutar('CP-02', 'RF-03, RF-04, RF-05, RF-18, RNF-11', 'Demo sin ventas',
             '1, 1, 1, A1,B2, S', 'Boleto emitido en cinco entradas, con dos asientos, total de $140.00.',
             lambda: exigir(e.consola('1','1','1','A1,B2','S'),'BOLETO','Folio: 1','Asiento A1','Asiento B2','IMPORTE TOTAL: $140.00'))
    def seleccion():
        antes = e.csv.read_bytes()
        salida = e.consola('1','1','1','D9','B3,B3','A1','A2','N','0','0')
        assert e.csv.read_bytes() == antes
        return exigir(salida,'Asiento inválido','Hay asientos repetidos','está ocupado',
                      'No se registró ninguna compra.') + ' / CSV idéntico.'
    ejecutar('CP-03', 'RF-03, RF-04, RNF-12', 'A1 vendido',
             'D9, B3,B3, A1, A2, N', 'Rechaza fuera de rango, repetidos y ocupados. N deja intacto el CSV.', seleccion)
    def acceso():
        salida = e.consola('2','otro','mal','2','taquilla','mal',*ACCESO,'0','1','9','0','0')
        assert salida.count('Usuario o contraseña incorrectos') == 2
        assert salida.count('MENÚ DE TRABAJADOR') == 1
        return exigir(salida,'0. Cerrar sesión','Opción inválida. Elige 0 o 1.')
    ejecutar('CP-04', 'RF-06, RF-07, RNF-10', 'Demo con cuenta inicial',
             'Usuario inexistente, clave incorrecta, acceso válido, cerrar y elegir 9 como cliente',
             'Dos rechazos idénticos, un acceso y retorno al menú de cliente.', acceso)
    ejecutar('CP-05', 'RF-09, RF-20', 'Compra 1 guardada, ejecutar otro proceso',
             'Taquilla, consulta 1; consulta 999 y consulta X',
             'Compra vigente con fecha, asiento y precio. Folio inexistente y texto rechazados.',
             lambda: exigir(e.consola(*ACCESO,'2','1','2','999','2','X','0','0'),
                            'Fecha de compra:','Vigente','Asiento B2','No existe una compra','Número inválido'))
    ejecutar('CP-06', 'RF-10, RF-16', 'Compra 1 con A1 y B2',
             'Taquilla, cancelar 1 con N, luego S, volver a cancelar y consultar mapa',
             'La cancelación libera dos asientos; la segunda se rechaza.',
             lambda: exigir(e.consola(*ACCESO,'3','1','N','3','1','S','3','1','S','9','1','0','0'),
                            'Folio 1 cancelado. Asientos liberados: A1, B2','ya está cancelada',
                            'Ocupados: 0 | Disponibles: 32'))
    def peliculas():
        salida = e.consola(*ACCESO,'4','La "Luna", otra vez','1','A','4','Maratón','600','B',
                           '4','Mala','601','B','5','2','S','6','2','1',futuro,'10:00','12.50','0','0')
        assert any(r[2] == 'La "Luna", otra vez' and r[-1] == 'inactiva' for r in e.filas('pelicula'))
        return exigir(salida,'ID 2','ID 3','1 a 600','Película 2 inactiva','La película no está activa')
    ejecutar('CP-07', 'RF-11, RF-12, RNF-09', 'Catálogo inicial',
             'Alta con comas y comillas, duraciones 1, 600, 601. Baja de 2 y alta de una función con 2.',
             'Dos altas, rechazo de 601, título conservado y baja que impide programar.', peliculas)
    ejecutar('CP-08', 'RF-13, RF-14', 'Sala 1 y película 1 de 105 minutos',
             'Programar mañana 10:00, 10:30 y 11:45. Consultar mañana, 31/02 y 01/01/2000.',
             'Final 11:45, empalme rechazado, adyacente aceptado, consulta válida y errores en fechas.',
             lambda: exigir(e.consola(*ACCESO,'6','1','1',futuro,'10:00','35.00',
                  '6','1','1',futuro,'10:30','35.00','6','1','1',futuro,'11:45','35.00',
                  '7',futuro,'7','31/02/2026','7','01/01/2000','0','0'),
                  'Función 2 registrada','11:45','Empalme con la función 2','Función 3 registrada',
                  'Boletos vendidos: 0','Fecha u hora inválida','No hay funciones registradas'))
    ejecutar('CP-09', 'RF-08, RF-15, RF-16', 'Funciones mañana 2 y 3; función 1 con historial cancelado',
             'Vender A1 de función 2, intentar borrar 1 y 2, borrar 3, consultar ocupación 2.',
             'Venta futura, protección con historial de ambos estados; 3 eliminada y 1 ocupado.',
             lambda: exigir(e.consola(*ACCESO,'1','2','A1','S','8','1','S','8','2','S','8','3','S','9','2','0','0'),
                            'Folio: 2','tiene historial','Función 3 eliminada',
                            'Ocupados: 1 | Disponibles: 31'))
    def credencial():
        r = e.filas('trabajador')[0]
        assert len(base64.b64decode(r[2])) == 32 and len(base64.b64decode(r[3])) >= 16
        assert b'CineDemo2026' not in e.csv.read_bytes()
        return 'Hash Base64 de 32 bytes, sal de 16 bytes y clave ausente del CSV.'
    ejecutar('CP-10', 'RF-19, RNF-08', 'Cuenta demo cargada',
             'Inspeccionar la fila trabajador del CSV y decodificar Base64',
             'Sal de al menos 16 bytes, hash presente y clave ausente.', credencial)
    def corrupcion():
        datos = e.csv.read_bytes()
        invalido = datos + b'"registro_desconocido","1"\n'
        e.csv.write_bytes(invalido)
        try:
            resultado = e.ejecutar(['0'])
            assert resultado.returncode == 1 and e.csv.read_bytes() == invalido
            return exigir(resultado.stderr, 'CSV inválido') + ' / bytes intactos.'
        finally:
            e.csv.write_bytes(datos)
    ejecutar('CP-11', 'RNF-09, RF-20', 'Copia de prueba del CSV válido',
             'Añadir tipo inválido e iniciar', 'Error de estructura y CSV intacto.', corrupcion)
    def invalidas():
        opciones = ['', 'X', '999', '!', 'Z' * 101] * 6
        salida = e.consola(*opciones,'0')
        assert salida.count('Opción inválida') == 30
        assert max(map(len,salida.splitlines())) <= 80
        return '30 rechazos, cierre normal al elegir 0 y líneas de máximo 80 caracteres.'
    ejecutar('CP-12', 'RNF-07, RNF-12, RNF-13, RNF-20', 'Menú principal accesible',
             '30 entradas inválidas, luego 0', '30 rechazos controlados y cierre normal.', invalidas)
    def otro_csv():
        otra = Escenario(carpeta / 'alterno')
        resultado = otra.ejecutar(['otro','ClaveAlterna'], '--inicializar')
        assert resultado.returncode == 0
        e.config.write_text('csv=../alterno/cine.csv\nzona=America/Mexico_City\n', encoding='utf-8')
        assert 'No hay funciones programadas para hoy' in e.consola('1','1','0','0')
        antes = otra.csv.read_bytes()
        e.config.write_text('csv=../alterno/cine.csv\nzona=Invalida/Zona\n', encoding='utf-8')
        resultado = e.ejecutar(['0'])
        assert resultado.returncode == 1 and otra.csv.read_bytes() == antes
        e.config.write_text('csv=no-existe/cine.csv\nzona=America/Mexico_City\n', encoding='utf-8')
        ausente = e.ejecutar(['0'])
        assert ausente.returncode == 1 and 'No se puede abrir la ruta del CSV' in ausente.stderr
        return exigir(resultado.stderr,'Zona inválida') + ' / CSV alterno aplicado; ruta inexistente rechazada.'
    ejecutar('CP-13', 'RF-01, RNF-15', 'Dos CSV con carteleras distintas',
             'Cambiar ruta, después zona inválida y archivo inexistente',
             'Cartelera vacía del CSV alterno, errores de configuración y conservación de datos.', otro_csv)

def competir(carpeta):
    def carrera_asientos():
        e = Escenario(carpeta / 'asientos')
        e.iniciar()
        for columna in range(1, 6):
            terminales = [e.esperar(['1','1','1',f'A{columna}'], '¿Confirmar compra?') for _ in range(5)]
            with ThreadPoolExecutor(max_workers=5) as hilos:
                salidas = list(hilos.map(lambda t: e.finalizar(t,['S','0','0','0']),terminales))
            assert sum('BOLETO' in s for s in salidas) == 1
            assert sum('ya está vendido' in s for s in salidas) == 4
        filas = e.filas('asiento_vendido')
        assert len(filas) == len({(r[2],r[3]) for r in filas}) == 5
        return '5 rondas con 1 boleto y 4 rechazos cada una. Cinco asientos distintos registrados.'
    ejecutar('CP-14', 'RF-17, RNF-03, RNF-05', 'Cinco procesos por ronda, selección sin reservar',
             'Enviar S en las cinco terminales para el mismo asiento. Repetir con A1 a A5.',
             'Cada ronda produce una compra y cuatro rechazos al confirmar.', carrera_asientos)
    def carrera_funciones():
        e = Escenario(carpeta / 'horarios')
        e.iniciar()
        futuro = (datetime.fromisoformat(e.filas('funcion')[0][4]) + timedelta(days=1)).strftime('%d/%m/%Y')
        terminales = [e.esperar([*ACCESO, '6','1','1',futuro,hora], 'Precio (')
                      for hora in ['10:00','10:15']]
        with ThreadPoolExecutor(max_workers=2) as hilos:
            salidas = list(hilos.map(lambda t: e.finalizar(t,['35.00','0','0']),terminales))
        assert sum('registrada. Término' in s for s in salidas) == 1
        assert sum('Empalme' in s for s in salidas) == 1
        assert len(e.filas('funcion')) == 2
        return 'Una alta, un rechazo de empalme y un único horario nuevo en el CSV.'
    ejecutar('CP-15', 'RF-13, RNF-22', 'Dos terminales autenticadas',
             'Completar casi simultáneamente altas de 10:00 y 10:15 de la misma sala.',
             'Exactamente una de las funciones se registra.', carrera_funciones)
    def carrera_eliminar():
        e = Escenario(carpeta / 'eliminar')
        e.iniciar()
        venta = e.esperar(['1','1','1','A1'], '¿Confirmar compra?')
        baja = e.esperar([*ACCESO,'8','1'], '¿Eliminar la función?')
        with ThreadPoolExecutor(max_workers=2) as hilos:
            salidas = list(hilos.map(lambda t: e.finalizar(t,['S','0','0','0']),[venta,baja]))
        compras = e.filas('compra')
        funciones = e.filas('funcion')
        if compras:
            assert len(funciones) == 1 and compras[0][2] == funciones[0][1]
            assert 'BOLETO' in salidas[0] and 'tiene historial' in salidas[1]
            return 'Ganó la compra. Función conservada y borrado rechazado.'
        assert not funciones and 'no existe' in salidas[0] and 'eliminada' in salidas[1]
        return 'Ganó el borrado. Función eliminada, venta rechazada y ninguna compra.'
    ejecutar('CP-16', 'RF-15, RF-18, RNF-22', 'Compra y eliminación detenidas en la confirmación',
             'Enviar S a la compra y a la eliminación de la misma función.',
             'Compra con su función o eliminación sin compra.', carrera_eliminar)
    def grupo():
        e = Escenario(carpeta / 'grupo')
        e.iniciar()
        grupo = e.esperar(['1','1','1','A1,A2,A3'], '¿Confirmar compra?')
        exigir(e.consola('1','1','1','A2','S'),'BOLETO')
        salida = e.finalizar(grupo,['S','0','0','0'])
        assert 'ya está vendido' in salida
        assert len(e.filas('asiento_vendido')) == 1 and e.filas('asiento_vendido')[0][3] == '2'
        return 'A2 se vendió. La compra en grupo se rechazó sin reservar A1 ni A3.'
    ejecutar('CP-17', 'RF-17, RF-18, RF-20', 'Dos procesos con el mismo CSV',
             'Preparar A1,A2,A3; vender A2 desde otro proceso; confirmar el grupo.',
             'Rechazo del grupo, consulta actualizada y un único asiento vendido.', grupo)

def limites(carpeta):
    def ancho():
        e = Escenario(carpeta / 'ancho')
        e.iniciar()
        with e.csv.open('a', encoding='utf-8', newline='') as flujo:
            escritor = csv.writer(flujo)
            for fila in 'ABCD':
                escritor.writerows(('asiento', 1, fila, c) for c in range(9, 21))
        salida = e.consola('1','1','1','D20','N','0','0')
        ancho = max(map(len, salida.splitlines()))
        assert ancho <= 80 and '[*]' in salida and '80 disponibles' in salida
        return f'Mapa de 20 columnas con selección D20 y ancho máximo de {ancho} caracteres.'
    ejecutar('CP-18', 'RF-02, RF-03, RNF-13, RNF-20', 'CSV válido con 80 asientos y 20 columnas',
             'Abrir mapa, elegir D20 y responder N', 'Selecciona el último lugar y ocupa hasta 80 columnas.', ancho)
    def tarde():
        e = Escenario(carpeta / 'tarde')
        e.iniciar()
        with e.csv.open(encoding='utf-8', newline='') as flujo:
            filas = list(csv.reader(flujo))
        for fila in filas:
            if fila[0] == 'funcion':
                dia = datetime.fromisoformat(fila[4]).replace(hour=0,minute=0,second=0,microsecond=0)
                fila[4] = dia.isoformat()
                fila[5] = (dia + timedelta(minutes=105)).isoformat()
        with e.csv.open('w', encoding='utf-8', newline='') as flujo:
            csv.writer(flujo).writerows(filas)
        antes = e.csv.read_bytes()
        salida = e.consola('1','1','1','A1','S')
        assert e.csv.read_bytes() == antes
        return exigir(salida,'La función ya comenzó') + ' / CSV idéntico.'
    ejecutar('CP-19', 'RF-04, RF-18', 'Función de hoy iniciada a medianoche',
             'Elegir A1 y confirmar', 'Rechaza la función iniciada y el CSV queda idéntico.', tarde)

if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--resultados', type=Path, required=True)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix='cine-caja-') as temp:
        principal(Path(temp))
        competir(Path(temp))
        limites(Path(temp))
    args.resultados.write_text(json.dumps(RESULTADOS, ensure_ascii=False, indent=2), encoding='utf-8')
    raise SystemExit(any(c['estado'] != 'Aprobado' for c in RESULTADOS))

