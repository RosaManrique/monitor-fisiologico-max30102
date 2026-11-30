# Monitor Fisiológico MAX30102

Prototipo de monitoreo fisiológico que adquiere señales ópticas mediante un sensor **MAX30102** conectado a un **ESP32-S3**, calcula estimaciones de frecuencia cardíaca (BPM) y saturación de oxígeno (SpO₂), y envía las mediciones a un sistema de escritorio desarrollado en Java.

El sistema integra adquisición de datos, comunicación Wi-Fi, una API REST, persistencia en MySQL y una interfaz gráfica para administrar pacientes, sesiones e historial de mediciones.

> **Aviso importante:** este proyecto es un prototipo académico y educativo. No es un dispositivo médico ni está validado para diagnóstico, tratamiento o decisiones clínicas. Los valores de BPM y SpO₂ son estimaciones que pueden verse afectados por el movimiento, la posición del dedo, el contacto con el sensor, la iluminación y la calidad de la señal.

## Tabla de contenido

- [Características](#características)
- [Arquitectura general](#arquitectura-general)
- [Tecnologías utilizadas](#tecnologías-utilizadas)
- [Hardware y conexiones](#hardware-y-conexiones)
- [Estructura del repositorio](#estructura-del-repositorio)
- [Requisitos previos](#requisitos-previos)
- [Configuración de MySQL](#configuración-de-mysql)
- [Configuración del backend](#configuración-del-backend)
- [Configuración del ESP32-S3](#configuración-del-esp32-s3)
- [Ejecución del sistema](#ejecución-del-sistema)
- [Flujo de funcionamiento](#flujo-de-funcionamiento)
- [API principal](#api-principal)
- [Datos almacenados](#datos-almacenados)
- [Solución de problemas](#solución-de-problemas)
- [Seguridad y publicación](#seguridad-y-publicación)
- [Alcance y limitaciones](#alcance-y-limitaciones)

## Características

- Lectura de las señales infrarroja (IR) y roja del sensor MAX30102.
- Procesamiento de las muestras para obtener estimaciones de BPM y SpO₂.
- Detección de la colocación del dedo mediante un umbral de señal configurado en el firmware.
- Comunicación entre el ESP32-S3 y el backend mediante Wi-Fi y solicitudes HTTP.
- Registro y consulta de pacientes.
- Creación y finalización de sesiones de monitoreo.
- Asociación de las mediciones con el dispositivo y la sesión activa.
- Almacenamiento de pacientes, sesiones y mediciones en MySQL.
- Panel de escritorio con indicadores, gráficos de tendencia y tabla de mediciones.
- Consulta del historial de mediciones por sesión.

## Arquitectura general

```text
┌──────────────────────────┐
│       MAX30102           │
│   Señales roja e IR      │
└────────────┬─────────────┘
             │ I²C
             │ SDA: GPIO 8 / SCL: GPIO 9
             ▼
┌──────────────────────────┐
│         ESP32-S3         │
│ Lectura y procesamiento  │
│ BPM y SpO₂ estimados     │
└────────────┬─────────────┘
             │ Wi-Fi / HTTP
             ▼
┌──────────────────────────┐
│     API REST (Java)      │
│       Spring Boot        │
│       Puerto 8081        │
└────────────┬─────────────┘
             │ JPA / JDBC
             ▼
┌──────────────────────────┐
│          MySQL           │
│ pacientes, sessions,     │
│ measurements             │
└──────────────────────────┘

┌──────────────────────────┐
│ Aplicación de escritorio │
│       JavaFX             │
│ Panel, pacientes,        │
│ sesiones e historial     │
└────────────┬─────────────┘
             │ HTTP (localhost:8081)
             └──────────────► API REST
```

El ESP32-S3 obtiene las muestras del MAX30102 y se comunica con la API por la red local. El backend valida la sesión y registra las mediciones en MySQL. La aplicación JavaFX consulta la API para mostrar la información y gestionar pacientes y sesiones.

## Tecnologías utilizadas

| Componente | Tecnología |
|---|---|
| Microcontrolador | ESP32-S3 |
| Sensor | MAX30102 |
| Comunicación del sensor | I²C |
| Comunicación con el servidor | Wi-Fi y HTTP/JSON |
| Backend | Java y Spring Boot |
| API | REST |
| Persistencia | Spring Data JPA / Hibernate |
| Base de datos | MySQL |
| Interfaz de escritorio | JavaFX |
| Entorno de desarrollo | NetBeans y Maven |
| Control de versiones | Git y GitHub |

## Hardware y conexiones

El sensor MAX30102 se comunica con el ESP32-S3 mediante I²C.

| MAX30102 | ESP32-S3 |
|---|---|
| SDA | GPIO 8 |
| SCL | GPIO 9 |
| VIN/VCC | Alimentación compatible con el módulo utilizado |
| GND | GND |

**Importante:** verifica la serigrafía y las especificaciones de tu módulo MAX30102 antes de conectarlo. Utiliza una alimentación compatible con la placa; no apliques una tensión superior a la permitida.

## Estructura del repositorio

La estructura principal del proyecto es la siguiente. Las clases auxiliares del backend se organizan dentro del paquete `com.proyecto.monitor`.

```text
monitor-fisiologico-max30102/
├── arduino/
│   ├── ESP32S3_MAX30102_WIFI.ino
│   └── README.md
├── src/
│   └── main/
│       ├── java/
│       │   └── com/proyecto/monitor/
│       │       ├── MonitorFisiologicoApplication.java
│       │       └── desktop/
│       │           └── MonitorDesktopApp.java
│       └── resources/
│           └── application.properties
├── pom.xml
├── .gitignore
└── README.md
```

- `arduino/ESP32S3_MAX30102_WIFI.ino`: firmware para el ESP32-S3 y el sensor MAX30102.
- `arduino/README.md`: indicaciones específicas para cargar y configurar el firmware.
- `src/main/java/com/proyecto/monitor/`: backend Spring Boot y clases asociadas (controladores, entidades y repositorios).
- `src/main/java/com/proyecto/monitor/desktop/MonitorDesktopApp.java`: interfaz gráfica JavaFX.
- `src/main/resources/application.properties`: configuración local del backend, incluida la conexión a MySQL.
- `pom.xml`: dependencias y configuración Maven.
- `.gitignore`: archivos locales y generados que no deben versionarse.

## Requisitos previos

Antes de ejecutar el proyecto, instala y configura:

1. **Java JDK** compatible con la configuración del proyecto. El proyecto compila con nivel de lenguaje Java 21 y la configuración de JavaFX utilizada requiere un JDK compatible con esa versión de JavaFX. En el entorno de desarrollo donde se probó se utilizó JDK 26.
2. **Apache Maven** 3.9.x o compatible.
3. **MySQL Server** y una herramienta para administrar la base de datos, como MySQL Workbench.
4. **NetBeans** u otro IDE compatible con proyectos Maven.
5. **Arduino IDE** o un entorno compatible para cargar el firmware al ESP32-S3.
6. Controladores USB necesarios para reconocer la placa ESP32-S3.

Comprueba las instalaciones desde una terminal:

```bash
java -version
mvn -version
```

## Configuración de MySQL

1. Inicia el servicio de MySQL.
2. Crea la base de datos que utilizará el proyecto:

```sql
CREATE DATABASE monitor_fisiologico;
```

3. Abre `src/main/resources/application.properties` y configura la URL, el usuario y la contraseña de tu instalación local. Por ejemplo:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/monitor_fisiologico?serverTimezone=UTC
spring.datasource.username=TU_USUARIO_MYSQL
spring.datasource.password=TU_CONTRASEÑA_MYSQL
server.port=8081
```

Conserva las demás propiedades que ya necesite el proyecto. La estrategia de creación o actualización de tablas depende de la configuración JPA/Hibernate del archivo `application.properties`; revisa esa configuración antes de cambiarla.

**No publiques credenciales reales.** Mantén tus contraseñas en la configuración local y utiliza variables de entorno o un archivo local excluido de Git para cualquier despliegue compartido.

## Configuración del backend

El backend se ejecuta desde la clase principal:

```text
com.proyecto.monitor.MonitorFisiologicoApplication
```

En NetBeans:

1. Abre el proyecto Maven.
2. Verifica la conexión a MySQL y la configuración de `application.properties`.
3. Abre `MonitorFisiologicoApplication.java`.
4. Ejecuta la clase como aplicación Java.
5. Comprueba que Spring Boot haya iniciado en el puerto `8081`.

La dirección local del backend es:

```text
http://localhost:8081
```

El equipo donde se ejecuta el backend debe permitir conexiones entrantes al puerto `8081` desde la red local para que el ESP32-S3 pueda enviar datos.

## Configuración del ESP32-S3

El firmware se encuentra en:

```text
arduino/ESP32S3_MAX30102_WIFI.ino
```

Antes de cargarlo, configura localmente:

- El nombre de la red Wi-Fi (`SSID`).
- La contraseña de esa red.
- La dirección IPv4 del computador que ejecuta Spring Boot.
- Los endpoints del backend, conservando las rutas de la API.

Las direcciones utilizadas por el firmware son:

```text
POST http://<IP_DEL_COMPUTADOR>:8081/api/v1/measurements
GET  http://<IP_DEL_COMPUTADOR>:8081/api/v1/sessions/active
```

Reemplaza `<IP_DEL_COMPUTADOR>` por la dirección IPv4 actual del equipo en la red local. Puedes consultarla en Windows ejecutando `ipconfig` en CMD. Si cambias de red Wi-Fi, verifica nuevamente la IP y actualiza el firmware.

Consideraciones de red:

- El ESP32-S3 y el computador deben estar conectados a la misma red local.
- Utiliza una red de 2.4 GHz compatible con la placa.
- Verifica que el router no tenga activado el aislamiento entre clientes.
- Permite el tráfico local al puerto TCP `8081` en el firewall del computador.
- La dirección IP del computador puede cambiar al reconectarse a la red.

En el código del firmware, el dispositivo se identifica como `ESP32S3-01`. El sensor utiliza SDA en GPIO 8 y SCL en GPIO 9.

### Cargar el firmware

1. Abre el archivo `.ino` en Arduino IDE.
2. Instala las librerías que el propio sketch requiera.
3. Selecciona la placa ESP32-S3 y el puerto COM correspondiente.
4. Configura las credenciales y la IP local sin incluirlas en los commits.
5. Compila y carga el programa.
6. Abre el Monitor Serie para comprobar la conexión Wi-Fi y la lectura del sensor.

Consulta también [`arduino/README.md`](arduino/README.md) para las instrucciones específicas del firmware.

## Ejecución del sistema

El orden recomendado es iniciar primero MySQL, después el backend y, finalmente, la interfaz y el dispositivo.

### 1. Iniciar MySQL

Asegúrate de que el servicio MySQL esté activo y que exista la base de datos `monitor_fisiologico`.

### 2. Iniciar el backend

Ejecuta `MonitorFisiologicoApplication.java` desde NetBeans. Comprueba en la salida del IDE que Spring Boot haya iniciado correctamente en el puerto `8081`.

### 3. Iniciar la aplicación JavaFX

Desde CMD o una terminal, sitúate en la carpeta raíz del proyecto y ejecuta:

```bash
mvn javafx:run
```

También puedes abrir el proyecto en NetBeans y ejecutar el objetivo Maven `javafx:run`. La aplicación de escritorio utiliza el backend local mediante:

```text
http://localhost:8081
```

Si Maven no se reconoce como comando, agrega la carpeta `bin` de Maven al `PATH` o ejecuta Maven utilizando la ruta completa a `mvn.cmd` en Windows.

### 4. Iniciar una sesión de monitoreo

1. Registra o selecciona un paciente en la sección **Pacientes**.
2. Crea una sesión desde la sección **Sesiones**.
3. Comprueba que la sesión aparezca como activa.
4. Conecta el ESP32-S3 y coloca el dedo sobre el sensor de forma estable.
5. Revisa el panel para observar las mediciones recibidas.
6. Finaliza la sesión cuando termine la prueba.
7. Consulta las mediciones guardadas desde **Historial**, utilizando el identificador de la sesión.

La API verifica que la sesión asociada esté activa antes de guardar una nueva medición. Por ello, inicia una sesión desde la aplicación antes de probar la transmisión del dispositivo.

## Flujo de funcionamiento

1. El MAX30102 obtiene muestras ópticas de sus canales rojo e infrarrojo.
2. El ESP32-S3 recopila y procesa las muestras mediante el algoritmo utilizado en el firmware.
3. El firmware estima BPM y SpO₂ cuando la señal permite calcularlos y determina la validez de los resultados.
4. El ESP32-S3 consulta el endpoint de sesión activa y transmite las mediciones al backend por HTTP en formato JSON.
5. Spring Boot recibe la información, valida la sesión y registra los datos en MySQL.
6. La aplicación JavaFX consulta la API y actualiza el panel, los gráficos y la tabla de mediciones.

El firmware utiliza un umbral de señal para detectar la presencia del dedo. La ausencia de una lectura válida no significa necesariamente que exista un problema de salud: puede deberse a la posición del dedo, movimiento o calidad insuficiente de la señal.

## API principal

Las rutas principales utilizadas por el dispositivo son:

| Método | Endpoint | Función |
|---|---|---|
| `GET` | `/api/v1/sessions/active` | Consulta si existe una sesión activa y obtiene sus datos. |
| `POST` | `/api/v1/measurements` | Envía una medición del ESP32-S3 para validación y almacenamiento. |

La consulta de sesión activa devuelve un indicador `active`. Cuando existe una sesión activa, también incluye información como el identificador de sesión y los datos del paciente.

Ejemplo ilustrativo de respuesta cuando no hay una sesión activa:

```json
{
  "active": false
}
```

Ejemplo ilustrativo de respuesta cuando sí existe una sesión activa:

```json
{
  "active": true,
  "sessionId": 1,
  "patientId": 1,
  "patientName": "Paciente de prueba"
}
```

Los identificadores y valores de estos ejemplos son ficticios. Para conocer los demás endpoints de pacientes, sesiones e historial, revisa los controladores del backend.

## Datos almacenados

La base de datos del proyecto utiliza estas entidades principales:

| Tabla | Descripción |
|---|---|
| `patients` | Información de los pacientes registrados. |
| `sessions` | Sesiones de monitoreo y su estado. |
| `measurements` | Mediciones recibidas del dispositivo y su asociación con una sesión. |

Entre los datos que puede incluir una medición se encuentran:

- Identificador del dispositivo (`deviceId`).
- Tiempo de funcionamiento del microcontrolador (`uptimeMs`).
- Valores crudos de los canales rojo e infrarrojo (`redRaw` e `irRaw`).
- BPM y SpO₂ estimados (`bpm` y `spo2`).
- Indicadores de validez de BPM y SpO₂ (`validBpm` y `validSpo2`).
- Fecha y hora de recepción (`receivedAt`).
- Referencia a la sesión correspondiente.

## Solución de problemas

| Problema | Qué revisar |
|---|---|
| El ESP32-S3 no se conecta al Wi-Fi | Comprueba SSID, contraseña, cobertura y compatibilidad con una red de 2.4 GHz. |
| El backend no recibe mediciones | Verifica que Spring Boot esté activo, que la IP configurada en el firmware sea la actual y que el puerto `8081` no esté bloqueado. |
| La API indica que no hay sesión activa | Crea una sesión desde la aplicación antes de enviar mediciones. |
| La aplicación JavaFX no muestra datos | Comprueba que el backend esté activo y que la aplicación apunte a `http://localhost:8081`. Revisa también que existan mediciones asociadas a la sesión consultada. |
| Maven no reconoce `javafx:run` | Ejecuta el comando desde la raíz del proyecto y comprueba la instalación de Maven y el JDK configurado. |
| No se detecta el dedo | Coloca el dedo de forma estable sobre el sensor y revisa alimentación, conexiones I²C y calidad de la señal. |
| BPM o SpO₂ aparecen inválidos o inestables | Reduce el movimiento, mejora el contacto con el sensor y repite la prueba. No interpretes una lectura aislada como un resultado médico. |
| MySQL no permite iniciar el backend | Comprueba que el servicio esté activo, que la base de datos exista y que las credenciales locales sean correctas. |

## Seguridad y publicación

Antes de subir cambios a GitHub:

- No incluyas contraseñas Wi-Fi, credenciales de MySQL, tokens ni claves privadas.
- Reemplaza las credenciales locales del firmware por marcadores de posición en los archivos versionados.
- No publiques contraseñas reales en `application.properties`.
- Revisa `git status` y los archivos que vas a confirmar antes de ejecutar `git commit` y `git push`.
- Recuerda que borrar una contraseña del archivo actual no la elimina de commits anteriores. Si una credencial llegó a publicarse, cámbiala y limpia el historial del repositorio antes de volver a compartirlo.

## Alcance y limitaciones

Este proyecto se centra en la adquisición de señales PPG mediante el MAX30102 y en el registro y visualización de estimaciones de BPM y SpO₂. **No adquiere ni registra electrocardiogramas (ECG)** y no incluye módulos de análisis de variabilidad de frecuencia cardíaca (HRV).

Los resultados dependen de la calidad de la señal óptica y del montaje. El sensor y el algoritmo pueden producir valores no válidos o fluctuantes; por tanto, las mediciones son adecuadas para demostración y aprendizaje, no para evaluación clínica.

## Repositorio

Código fuente del proyecto: [monitor-fisiologico-max30102](https://github.com/RosaManrique/monitor-fisiologico-max30102)
