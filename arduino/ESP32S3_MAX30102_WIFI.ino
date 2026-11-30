
#include <Wire.h>
#include "MAX30105.h"
#include "spo2_algorithm.h"
#include <WiFi.h>
#include <HTTPClient.h>

// ==========================================
// 1. CONFIGURACION WIFI Y SERVIDOR
// ==========================================

const char* WIFI_SSID ="Galaxy S24+ 1CFC";
const char* WIFI_PASSWORD = "juanjo0816";


// Servidor Spring Boot
const char* SERVER_URL =
  "http://10.250.79.90:8081/api/v1/measurements";


// Consultar sesion activa
const char* ACTIVE_SESSION_URL =
  "http://10.250.79.90:8081/api/v1/sessions/active";

const char* DEVICE_ID = "ESP32S3-01";

// Sesion actual. 0 significa que no hay sesion activa.
long currentSessionId = 0;

// Consultar sesion cada cinco segundos
const unsigned long SESSION_CHECK_INTERVAL_MS = 5000;

unsigned long lastSessionCheck = 0;

// ==========================================
// 2. CONFIGURACION DE PINES
// ==========================================

#define SDA_PIN 8
#define SCL_PIN 9

// ==========================================
// 3. CONFIGURACION MAX30102
// ==========================================

MAX30105 sensor;

#define BUFFER_LENGTH 100
#define NEW_SAMPLES 25

uint32_t redBuffer[BUFFER_LENGTH];
uint32_t irBuffer[BUFFER_LENGTH];

int bufferIndex = 0;

uint32_t redRaw = 0;
uint32_t irRaw = 0;

bool max30102Ready = false;

// ==========================================
// 4. VARIABLES BPM Y SPO2
// ==========================================

int32_t spo2 = -1;
int32_t heartRate = -1;

int8_t validSPO2 = 0;
int8_t validHeartRate = 0;

bool validBpm = false;
bool validSpo2 = false;

const uint32_t FINGER_THRESHOLD = 50000;

// ==========================================
// 5. VARIABLES WIFI
// ==========================================

const unsigned long SEND_INTERVAL_MS = 3000;

unsigned long lastSend = 0;
unsigned long lastReconnect = 0;

// ==========================================
// 6. CONEXION WIFI
// ==========================================

void connectWiFi() {

  WiFi.mode(WIFI_STA);

  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);

  Serial.print("Conectando a WiFi");

  unsigned long start = millis();

  while (WiFi.status() != WL_CONNECTED &&
         millis() - start < 20000) {

    delay(500);
    Serial.print(".");
  }

  Serial.println();

  if (WiFi.status() == WL_CONNECTED) {

    Serial.println("WiFi conectado.");

    Serial.print("IP ESP32-S3: ");
    Serial.println(WiFi.localIP());

  } else {

    Serial.println("ERROR: No se pudo conectar a WiFi.");
  }
}

// ==========================================
// 7. CONSULTAR SESION ACTIVA
// ==========================================

bool fetchActiveSession() {

  if (WiFi.status() != WL_CONNECTED) {

    currentSessionId = 0;
    return false;
  }

  HTTPClient http;

  if (!http.begin(ACTIVE_SESSION_URL)) {

    Serial.println("No se pudo iniciar consulta de sesion.");

    currentSessionId = 0;
    return false;
  }

  http.setConnectTimeout(1500);
  http.setTimeout(1500);

  int httpCode = http.GET();

  if (httpCode != 200) {

    Serial.print("Error consultando sesion. HTTP: ");
    Serial.println(httpCode);

    http.end();

    currentSessionId = 0;
    return false;
  }

  String response = http.getString();

  http.end();

  // Buscar campo active

  int activeKey = response.indexOf("\"active\"");

  if (activeKey < 0) {

    Serial.println("Respuesta de sesion no valida.");

    currentSessionId = 0;
    return false;
  }

  int activeColon = response.indexOf(':', activeKey);

  if (activeColon < 0) {

    currentSessionId = 0;
    return false;
  }

  String activeValue = response.substring(activeColon + 1);

  activeValue.trim();

  // No existe una sesion activa

  if (!activeValue.startsWith("true")) {

    if (currentSessionId != 0) {
      Serial.println("La sesion anterior ya no esta activa.");
    }

    currentSessionId = 0;

    Serial.println("No hay sesion activa.");

    return false;
  }

  // Buscar identificador de la sesion

  int sessionKey = response.indexOf("\"sessionId\"");

  if (sessionKey < 0) {

    Serial.println("No se encontro sessionId.");

    currentSessionId = 0;
    return false;
  }

  int colon = response.indexOf(':', sessionKey);

  if (colon < 0) {

    currentSessionId = 0;
    return false;
  }

  int idStart = colon + 1;

  while (idStart < response.length() &&
         (response.charAt(idStart) == ' ' ||
          response.charAt(idStart) == '\n' ||
          response.charAt(idStart) == '\r')) {

    idStart++;
  }

  int idEnd = idStart;

  while (idEnd < response.length() &&
         isDigit(response.charAt(idEnd))) {

    idEnd++;
  }

  if (idEnd == idStart) {

    Serial.println("ID de sesion no valido.");

    currentSessionId = 0;
    return false;
  }

  long newSessionId =
      response.substring(idStart, idEnd).toInt();

  if (newSessionId <= 0) {

    currentSessionId = 0;
    return false;
  }

  // Actualizar identificador

  if (currentSessionId != newSessionId) {

    currentSessionId = newSessionId;

    Serial.println();
    Serial.println("================================");
    Serial.println("NUEVA SESION ACTIVA DETECTADA");

    Serial.print("Session ID: ");
    Serial.println(currentSessionId);

    Serial.println("================================");
  }

  return true;
}

// ==========================================
// 8. INICIALIZAR MAX30102
// ==========================================

void initializeMAX30102() {

  Serial.println("Iniciando MAX30102...");

  if (!sensor.begin(Wire, I2C_SPEED_STANDARD)) {

    Serial.println("ERROR: MAX30102 no detectado.");

    max30102Ready = false;
    return;
  }

  sensor.setup(
    60,
    4,
    2,
    100,
    411,
    4096
  );

  sensor.setPulseAmplitudeRed(60);
  sensor.setPulseAmplitudeIR(60);
  sensor.setPulseAmplitudeGreen(0);

  max30102Ready = true;

  Serial.println("MAX30102 detectado y listo.");
}

// ==========================================
// 9. CALCULAR BPM Y SPO2
// ==========================================

void calculateOximetry() {

  uint64_t irSum = 0;

  for (int i = 0; i < BUFFER_LENGTH; i++) {
    irSum += irBuffer[i];
  }

  uint32_t irMean = irSum / BUFFER_LENGTH;

  validBpm = false;
  validSpo2 = false;

  validHeartRate = 0;
  validSPO2 = 0;

  heartRate = -1;
  spo2 = -1;

  if (irMean < FINGER_THRESHOLD) {

    Serial.println("Dedo no detectado.");

    return;
  }

  maxim_heart_rate_and_oxygen_saturation(
    irBuffer,
    BUFFER_LENGTH,
    redBuffer,
    &spo2,
    &validSPO2,
    &heartRate,
    &validHeartRate
  );

  if (validHeartRate &&
      heartRate >= 30 &&
      heartRate <= 220) {

    validBpm = true;

  } else {

    heartRate = -1;
  }

  if (validSPO2 &&
      spo2 >= 70 &&
      spo2 <= 100) {

    validSpo2 = true;

  } else {

    spo2 = -1;
  }

  Serial.println();
  Serial.println("======= RESULTADOS MAX30102 =======");

  Serial.print("Promedio IR: ");
  Serial.println(irMean);

  Serial.print("BPM: ");

  if (validBpm) {
    Serial.println(heartRate);
  } else {
    Serial.println("No valido");
  }

  Serial.print("SpO2: ");

  if (validSpo2) {

    Serial.print(spo2);
    Serial.println("%");

  } else {

    Serial.println("No valido");
  }

  Serial.println("===================================");
}

// ==========================================
// 10. LEER MUESTRAS MAX30102
// ==========================================

void readMAX30102() {

  if (!max30102Ready) {
    return;
  }

  sensor.check();

  while (sensor.available()) {

    redRaw = sensor.getRed();
    irRaw = sensor.getIR();

    redBuffer[bufferIndex] = redRaw;
    irBuffer[bufferIndex] = irRaw;

    sensor.nextSample();

    bufferIndex++;

    if (bufferIndex >= BUFFER_LENGTH) {

      calculateOximetry();

      for (int i = NEW_SAMPLES;
           i < BUFFER_LENGTH;
           i++) {

        redBuffer[i - NEW_SAMPLES] = redBuffer[i];

        irBuffer[i - NEW_SAMPLES] = irBuffer[i];
      }

      bufferIndex = BUFFER_LENGTH - NEW_SAMPLES;
    }
  }
}

// ==========================================
// 11. ENVIAR MEDICIONES A SPRING BOOT
// ==========================================

void sendMeasurement() {

  // Comprobar que exista una sesion activa

  if (currentSessionId <= 0) {

    Serial.println(
      "Medicion no enviada: no hay sesion activa."
    );

    return;
  }

  if (WiFi.status() != WL_CONNECTED) {

    Serial.println("WiFi desconectado.");

    return;
  }

  HTTPClient http;

  if (!http.begin(SERVER_URL)) {

    Serial.println("No se pudo iniciar HTTP.");

    return;
  }

  http.setConnectTimeout(1000);
  http.setTimeout(1000);

  http.addHeader(
    "Content-Type",
    "application/json"
  );

  int bpmToSend = validBpm ? heartRate : -1;
  int spo2ToSend = validSpo2 ? spo2 : -1;

  String payload;

  payload.reserve(400);

  payload = "{";

  payload += "\"deviceId\":\"";
  payload += DEVICE_ID;

  payload += "\",\"uptimeMs\":";
  payload += String(millis());

  payload += ",\"redRaw\":";
  payload += String((unsigned long)redRaw);

  payload += ",\"irRaw\":";
  payload += String((unsigned long)irRaw);

  payload += ",\"bpm\":";
  payload += String(bpmToSend);

  payload += ",\"spo2\":";
  payload += String(spo2ToSend);

  payload += ",\"validBpm\":";
  payload += (validBpm ? "true" : "false");

  payload += ",\"validSpo2\":";
  payload += (validSpo2 ? "true" : "false");

  // ID dinamico de la sesion activa

  payload += ",\"sessionId\":";
  payload += String(currentSessionId);

  payload += "}";

  Serial.println();
  Serial.println("ENVIANDO AL BACKEND MAX30102:");

  Serial.println(payload);

  Serial.print("Sesion asociada: ");
  Serial.println(currentSessionId);

  int httpCode = http.POST(payload);

  if (httpCode > 0) {

    Serial.print("Respuesta HTTP: ");
    Serial.println(httpCode);

    Serial.print("Servidor: ");
    Serial.println(http.getString());

  } else {

    Serial.print("Error HTTP: ");
    Serial.println(http.errorToString(httpCode));
  }

  http.end();
}

// ==========================================
// 12. CONFIGURACION INICIAL
// ==========================================

void setup() {

  Serial.begin(115200);

  delay(1000);

  Serial.println();
  Serial.println("====================================");
  Serial.println("   MONITOREO MAX30102 ESP32-S3");
  Serial.println("====================================");

  Wire.begin(SDA_PIN, SCL_PIN, 100000);

  initializeMAX30102();

  connectWiFi();

  // Consultar la sesion activa al iniciar

  if (WiFi.status() == WL_CONNECTED) {

    fetchActiveSession();
  }

  lastSessionCheck = millis();
  lastSend = millis();

  Serial.println("Sistema MAX30102 iniciado.");
}

// ==========================================
// 13. BUCLE PRINCIPAL
// ==========================================

void loop() {

  // Leer continuamente el MAX30102

  readMAX30102();

  // Gestion de conexion WiFi

  if (WiFi.status() != WL_CONNECTED) {

    currentSessionId = 0;

    if (millis() - lastReconnect >= 10000) {

      lastReconnect = millis();

      Serial.println("Intentando reconectar WiFi...");

      WiFi.reconnect();
    }

  } else {

    // Consultar si existe una sesion activa

    if (millis() - lastSessionCheck >=
        SESSION_CHECK_INTERVAL_MS) {

      lastSessionCheck = millis();

      fetchActiveSession();
    }
  }

  // Enviar mediciones cada tres segundos

  if (millis() - lastSend >= SEND_INTERVAL_MS) {

    lastSend = millis();

    sendMeasurement();
  }
}
