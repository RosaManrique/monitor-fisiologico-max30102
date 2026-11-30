
package com.proyecto.monitor.desktop;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class MonitorDesktopApp extends Application {

    private static final String BASE_URL =
            "http://localhost:8081";

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final JsonMapper mapper =
            JsonMapper.builder().build();

    private BorderPane root;
    private Label statusLabel;

    private Label bpmValue;
    private Label spo2Value;

    private Timeline dashboardRefresh;

    private TextField dashboardSessionInput;

    private TableView<MeasurementRow> dashboardTable;

    private LineChart<String, Number> bpmChart;
    private LineChart<String, Number> spo2Chart;

    // ==========================================
    // INICIO DE LA APLICACION
    // ==========================================

    @Override
    public void start(Stage stage) {

        root = new BorderPane();

        statusLabel = new Label(
                "Sistema iniciado. Esperando consultas."
        );

        statusLabel.setMaxWidth(Double.MAX_VALUE);
        statusLabel.setPadding(new Insets(12));

        statusLabel.setStyle(
                "-fx-background-color: #e2e8f0;" +
                "-fx-text-fill: #334155;" +
                "-fx-font-size: 12px;"
        );

        root.setLeft(createSidebar());
        root.setBottom(statusLabel);

        showDashboard();

        Scene scene = new Scene(root, 1200, 760);

        stage.setTitle("Monitor Fisiologico - MAX30102");
        stage.setScene(scene);

        stage.setMinWidth(950);
        stage.setMinHeight(650);

        stage.setOnCloseRequest(event ->
                stopDashboardRefresh()
        );

        stage.show();
    }

    // ==========================================
    // MENU LATERAL
    // ==========================================

    private VBox createSidebar() {

        Label logo = new Label("MONITOR\nFISIOLOGICO");

        logo.setStyle(
                "-fx-font-size: 20px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: white;"
        );

        Label subtitle = new Label(
                "Monitoreo MAX30102"
        );

        subtitle.setStyle(
                "-fx-text-fill: #cbd5e1;" +
                "-fx-font-size: 11px;"
        );

        Button dashboardButton =
                navigationButton("⌂   Panel", this::showDashboard);

        Button patientsButton =
                navigationButton("♙   Pacientes", this::showPatients);

        Button sessionsButton =
                navigationButton("▤   Sesiones", this::showSessions);

        Button historyButton =
                navigationButton("◷   Historial", this::showHistory);

        VBox menu = new VBox(
                12,
                logo,
                subtitle,
                new Separator(),
                dashboardButton,
                patientsButton,
                sessionsButton,
                historyButton
        );

        menu.setPadding(new Insets(25, 15, 25, 15));
        menu.setPrefWidth(205);

        menu.setStyle(
                "-fx-background-color: #17365D;"
        );

        return menu;
    }

    private Button navigationButton(
            String text,
            Runnable action) {

        Button button = new Button(text);

        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setPrefHeight(42);

        button.setStyle(
                "-fx-background-color: transparent;" +
                "-fx-text-fill: white;" +
                "-fx-font-size: 14px;" +
                "-fx-cursor: hand;"
        );

        button.setOnAction(event -> action.run());

        return button;
    }

    // ==========================================
    // UTILIDADES DE PANTALLAS
    // ==========================================

    private VBox createPage(
            String title,
            String description) {

        Label heading = new Label(title);

        heading.setStyle(
                "-fx-font-size: 25px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #17365D;"
        );

        Label subtitle = new Label(description);

        subtitle.setStyle(
                "-fx-font-size: 13px;" +
                "-fx-text-fill: #64748b;"
        );

        VBox page = new VBox(18, heading, subtitle);

        page.setPadding(new Insets(28));

        page.setStyle(
                "-fx-background-color: #f3f6fb;"
        );

        return page;
    }

    private void setStatus(String message, boolean success) {

        statusLabel.setText(message);

        statusLabel.setStyle(
                "-fx-padding: 12px;" +
                "-fx-font-size: 12px;" +
                (success
                    ? "-fx-background-color: #dcfce7;" +
                      "-fx-text-fill: #166534;"
                    : "-fx-background-color: #fee2e2;" +
                      "-fx-text-fill: #991b1b;")
        );
    }

    // ==========================================
    // CONEXION HTTP CON SPRING BOOT
    // ==========================================

    private JsonNode api(
            String method,
            String path,
            Object body) throws Exception {

        HttpRequest.Builder builder =
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + path))
                        .timeout(Duration.ofSeconds(10));

        if ("GET".equals(method)) {

            builder.GET();

        } else if ("PATCH".equals(method)) {

            builder.method(
                    "PATCH",
                    HttpRequest.BodyPublishers.noBody()
            );

        } else {

            String json = mapper.writeValueAsString(body);

            builder.header(
                    "Content-Type",
                    "application/json"
            );

            builder.method(
                    method,
                    HttpRequest.BodyPublishers.ofString(json)
            );
        }

        HttpResponse<String> response =
                client.send(
                        builder.build(),
                        HttpResponse.BodyHandlers.ofString()
                );

        if (response.statusCode() < 200 ||
                response.statusCode() >= 300) {

            throw new RuntimeException(
                    "HTTP " + response.statusCode()
                    + ": " + response.body()
            );
        }

        String responseBody = response.body();

        return mapper.readTree(
                responseBody == null || responseBody.isBlank()
                        ? "{}"
                        : responseBody
        );
    }

    private void apiAsync(
            String method,
            String path,
            Object body,
            Consumer<JsonNode> success) {

        CompletableFuture.runAsync(() -> {

            try {

                JsonNode result = api(method, path, body);

                Platform.runLater(() -> success.accept(result));

            } catch (Exception e) {

                Platform.runLater(() ->
                        setStatus(
                                "Error: " + e.getMessage(),
                                false
                        )
                );
            }
        });
    }

    private String jsonText(JsonNode node, String field) {

        JsonNode value = node.path(field);

        if (value.isMissingNode() || value.isNull()) {
            return "--";
        }

        return value.asText();
    }

    // ==========================================
    // SECCION 1: PANEL PRINCIPAL
    // ==========================================

    private void showDashboard() {

        stopDashboardRefresh();

        VBox page = createPage(
                "Panel de monitoreo",
                "Visualizacion de frecuencia cardiaca y saturacion de oxigeno"
        );

        dashboardSessionInput = new TextField("1");
        dashboardSessionInput.setPrefWidth(100);

        Button updateButton =
                new Button("Actualizar mediciones");

        updateButton.setOnAction(event ->
                refreshDashboardNow()
        );

        HBox controls = new HBox(
                12,
                new Label("ID de sesion:"),
                dashboardSessionInput,
                updateButton
        );

        controls.setAlignment(Pos.CENTER_LEFT);

        bpmValue = new Label("--");
        spo2Value = new Label("--");

        HBox cards = new HBox(
                15,
                createMetricCard(
                        "FRECUENCIA CARDIACA",
                        bpmValue,
                        "#dbeafe"
                ),
                createMetricCard(
                        "SPO2 ESTIMADA",
                        spo2Value,
                        "#dcfce7"
                )
        );

        cards.getChildren().forEach(node ->
                HBox.setHgrow(node, Priority.ALWAYS)
        );

        // Tabla principal

        dashboardTable = createMeasurementTable();

        // Grafica de BPM

        bpmChart = createTrendChart(
                "Evolucion de BPM",
                "Frecuencia cardiaca (BPM)"
        );

        // Grafica de SpO2

        spo2Chart = createTrendChart(
                "Evolucion de SpO2",
                "Saturacion estimada (%)"
        );

        // Organizar graficas

        HBox charts = new HBox(
                15,
                bpmChart,
                spo2Chart
        );

        charts.getChildren().forEach(node ->
                HBox.setHgrow(node, Priority.ALWAYS)
        );

        Label tableTitle =
                new Label("ULTIMAS MEDICIONES");

        tableTitle.setStyle(
                "-fx-font-size: 17px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #17365D;"
        );

        Label notice = new Label(
                "Las lecturas de BPM y SpO2 son estimaciones " +
                "experimentales obtenidas mediante el MAX30102. " +
                "No sustituyen mediciones de equipos medicos certificados."
        );

        notice.setWrapText(true);

        page.getChildren().addAll(
                controls,
                cards,
                charts,
                tableTitle,
                dashboardTable,
                notice
        );

        ScrollPane scrollPane = new ScrollPane(page);

        scrollPane.setFitToWidth(true);

        scrollPane.setHbarPolicy(
                ScrollPane.ScrollBarPolicy.NEVER
        );

        root.setCenter(scrollPane);

        // Primera consulta inmediata

        refreshDashboardNow();

        // Actualizacion automatica

        startDashboardAutoRefresh();
    }

    // ==========================================
    // TARJETAS DE MEDICIONES
    // ==========================================

    private VBox createMetricCard(
            String title,
            Label value,
            String background) {

        Label heading = new Label(title);

        heading.setStyle(
                "-fx-font-size: 11px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #475569;"
        );

        value.setStyle(
                "-fx-font-size: 26px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #17365D;"
        );

        VBox card = new VBox(13, heading, value);

        card.setPadding(new Insets(22));
        card.setMinWidth(180);
        card.setMinHeight(115);
        card.setMaxWidth(Double.MAX_VALUE);

        card.setStyle(
                "-fx-background-color: " + background + ";" +
                "-fx-background-radius: 12px;"
        );

        return card;
    }

    // ==========================================
    // GRAFICAS BPM Y SPO2
    // ==========================================

    private LineChart<String, Number> createTrendChart(
            String title,
            String verticalLabel) {

        CategoryAxis xAxis = new CategoryAxis();

        xAxis.setLabel("Hora de medicion");

        NumberAxis yAxis = new NumberAxis();

        yAxis.setLabel(verticalLabel);
        yAxis.setForceZeroInRange(false);

        LineChart<String, Number> chart =
                new LineChart<>(xAxis, yAxis);

        chart.setTitle(title);
        chart.setAnimated(false);
        chart.setCreateSymbols(true);
        chart.setLegendVisible(false);

        chart.setPrefHeight(260);
        chart.setMinHeight(230);
        chart.setMinWidth(380);

        return chart;
    }

    // ==========================================
    // SECCION 2: PACIENTES
    // ==========================================

    private void showPatients() {

        stopDashboardRefresh();

        VBox page = createPage(
                "Gestion de pacientes",
                "Registrar y consultar participantes"
        );

        TextField nameInput = new TextField();
        nameInput.setPromptText("Nombre del paciente");
        nameInput.setPrefWidth(240);

        TextField ageInput = new TextField();
        ageInput.setPromptText("Edad");
        ageInput.setPrefWidth(100);

        Button registerButton =
                new Button("Registrar paciente");

        Button refreshButton =
                new Button("Actualizar lista");

        HBox form = new HBox(
                12,
                nameInput,
                ageInput,
                registerButton,
                refreshButton
        );

        form.setAlignment(Pos.CENTER_LEFT);

        TableView<PatientRow> table =
                new TableView<>();

        table.getColumns().addAll(
                column("ID", "id"),
                column("Nombre", "name"),
                column("Edad", "age")
        );

        table.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY
        );

        table.setPrefHeight(460);

        registerButton.setOnAction(event -> {

            String name = nameInput.getText().trim();

            if (name.isBlank()) {

                setStatus(
                        "El nombre es obligatorio.",
                        false
                );

                return;
            }

            Map<String, Object> body = new LinkedHashMap<>();

            body.put("name", name);

            try {

                if (!ageInput.getText().isBlank()) {

                    int age = Integer.parseInt(
                            ageInput.getText().trim()
                    );

                    if (age < 0) {
                        throw new NumberFormatException();
                    }

                    body.put("age", age);
                }

            } catch (NumberFormatException e) {

                setStatus(
                        "Introduce una edad valida.",
                        false
                );

                return;
            }

            apiAsync(
                    "POST",
                    "/api/v1/patients",
                    body,
                    response -> {

                        nameInput.clear();
                        ageInput.clear();

                        setStatus(
                                "Paciente registrado. ID: "
                                + response.path("id").asText(),
                                true
                        );

                        loadPatients(table);
                    }
            );
        });

        refreshButton.setOnAction(event ->
                loadPatients(table)
        );

        page.getChildren().addAll(
                form,
                new Label("Participantes registrados"),
                table
        );

        root.setCenter(page);

        loadPatients(table);
    }

    private void loadPatients(TableView<PatientRow> table) {

        apiAsync(
                "GET",
                "/api/v1/patients",
                null,
                data -> {

                    List<PatientRow> rows = new ArrayList<>();

                    if (data.isArray()) {

                        for (JsonNode item : data) {

                            rows.add(
                                    new PatientRow(
                                            jsonText(item, "id"),
                                            jsonText(item, "name"),
                                            jsonText(item, "age")
                                    )
                            );
                        }
                    }

                    table.setItems(
                            FXCollections.observableArrayList(rows)
                    );

                    setStatus(
                            "Pacientes consultados: " + rows.size(),
                            true
                    );
                }
        );
    }

    // ==========================================
    // SECCION 3: SESIONES
    // ==========================================

    private void showSessions() {

        stopDashboardRefresh();

        VBox page = createPage(
                "Gestion de sesiones",
                "Iniciar y finalizar sesiones de monitoreo"
        );

        TextField patientIdInput = new TextField("1");
        patientIdInput.setPrefWidth(100);

        Button createButton =
                new Button("Iniciar sesion");

        Button finishButton =
                new Button("Finalizar sesion seleccionada");

        Button refreshButton =
                new Button("Actualizar");

        HBox controls = new HBox(
                12,
                new Label("ID del paciente:"),
                patientIdInput,
                createButton,
                finishButton,
                refreshButton
        );

        controls.setAlignment(Pos.CENTER_LEFT);

        TableView<SessionRow> table =
                new TableView<>();

        table.getColumns().addAll(
                column("ID", "id"),
                column("Paciente ID", "patientId"),
                column("Paciente", "patientName"),
                column("Inicio", "startTime"),
                column("Finalizacion", "endTime"),
                column("Estado", "status")
        );

        table.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY
        );

        table.setPrefHeight(430);

        createButton.setOnAction(event -> {

            try {

                long patientId = Long.parseLong(
                        patientIdInput.getText().trim()
                );

                if (patientId <= 0) {
                    throw new NumberFormatException();
                }

                Map<String, Object> body =
                        Map.of("patientId", patientId);

                apiAsync(
                        "POST",
                        "/api/v1/sessions",
                        body,
                        response -> {

                            setStatus(
                                    "Sesion creada. ID: "
                                    + response.path("id").asText(),
                                    true
                            );

                            loadSessions(table);
                        }
                );

            } catch (NumberFormatException e) {

                setStatus(
                        "Introduce un ID de paciente valido.",
                        false
                );
            }
        });

        finishButton.setOnAction(event -> {

            SessionRow selected =
                    table.getSelectionModel().getSelectedItem();

            if (selected == null) {

                setStatus(
                        "Selecciona una sesion de la tabla.",
                        false
                );

                return;
            }

            if (!"ACTIVE".equals(selected.getStatus())) {

                setStatus(
                        "La sesion ya esta finalizada.",
                        false
                );

                return;
            }

            apiAsync(
                    "PATCH",
                    "/api/v1/sessions/" + selected.getId() + "/finish",
                    null,
                    response -> {

                        setStatus(
                                "Sesion finalizada correctamente.",
                                true
                        );

                        loadSessions(table);
                    }
            );
        });

        refreshButton.setOnAction(event ->
                loadSessions(table)
        );

        Label instruction = new Label(
                "Para finalizar una sesion, selecciona primero su fila."
        );

        page.getChildren().addAll(
                controls,
                instruction,
                table
        );

        root.setCenter(page);

        loadSessions(table);
    }

    private void loadSessions(TableView<SessionRow> table) {

        apiAsync(
                "GET",
                "/api/v1/sessions",
                null,
                data -> {

                    List<SessionRow> rows = new ArrayList<>();

                    if (data.isArray()) {

                        for (JsonNode item : data) {

                            rows.add(
                                    new SessionRow(
                                            jsonText(item, "id"),
                                            jsonText(item, "patientId"),
                                            jsonText(item, "patientName"),
                                            jsonText(item, "startTime"),
                                            jsonText(item, "endTime"),
                                            jsonText(item, "status")
                                    )
                            );
                        }
                    }

                    table.setItems(
                            FXCollections.observableArrayList(rows)
                    );

                    setStatus(
                            "Sesiones consultadas: " + rows.size(),
                            true
                    );
                }
        );
    }

    // ==========================================
    // SECCION 4: HISTORIAL
    // ==========================================

    private void showHistory() {

        stopDashboardRefresh();

        VBox page = createPage(
                "Historial de mediciones",
                "Consultar las mediciones almacenadas por sesion"
        );

        TextField sessionInput = new TextField("1");
        sessionInput.setPrefWidth(100);

        Button searchButton =
                new Button("Consultar historial");

        HBox controls = new HBox(
                12,
                new Label("ID de sesion:"),
                sessionInput,
                searchButton
        );

        controls.setAlignment(Pos.CENTER_LEFT);

        TableView<MeasurementRow> table =
                createMeasurementTable();

        searchButton.setOnAction(event -> {

            try {

                long sessionId = Long.parseLong(
                        sessionInput.getText().trim()
                );

                if (sessionId <= 0) {
                    throw new NumberFormatException();
                }

                loadMeasurements(
                        sessionId,
                        table,
                        false
                );

            } catch (NumberFormatException e) {

                setStatus(
                        "Introduce un ID de sesion valido.",
                        false
                );
            }
        });

        page.getChildren().addAll(
                controls,
                new Label("Registros almacenados"),
                table
        );

        root.setCenter(page);
    }

    // ==========================================
    // CONSULTAR MEDICIONES
    // ==========================================

    private void refreshDashboardNow() {

        if (dashboardSessionInput == null ||
                dashboardTable == null) {
            return;
        }

        try {

            long sessionId = Long.parseLong(
                    dashboardSessionInput.getText().trim()
            );

            if (sessionId <= 0) {
                throw new NumberFormatException();
            }

            loadMeasurements(
                    sessionId,
                    dashboardTable,
                    true
            );

        } catch (NumberFormatException e) {

            setStatus(
                    "Introduce un ID de sesion valido.",
                    false
            );
        }
    }

    // ==========================================
    // ACTUALIZACION AUTOMATICA
    // ==========================================

    private void startDashboardAutoRefresh() {

        stopDashboardRefresh();

        dashboardRefresh = new Timeline(
                new KeyFrame(
                        javafx.util.Duration.seconds(5),
                        event -> refreshDashboardNow()
                )
        );

        dashboardRefresh.setCycleCount(
                Timeline.INDEFINITE
        );

        dashboardRefresh.play();
    }

    private void stopDashboardRefresh() {

        if (dashboardRefresh != null) {

            dashboardRefresh.stop();

            dashboardRefresh = null;
        }
    }

    // ==========================================
    // ACTUALIZAR GRAFICAS BPM Y SPO2
    // ==========================================

    private void updateTrendCharts(JsonNode data) {

        XYChart.Series<String, Number> bpmSeries =
                new XYChart.Series<>();

        XYChart.Series<String, Number> spo2Series =
                new XYChart.Series<>();

        bpmSeries.setName("BPM");
        spo2Series.setName("SpO2");

        if (!data.isArray() || data.isEmpty()) {

            bpmChart.getData().clear();
            spo2Chart.getData().clear();

            return;
        }

        // El servidor devuelve los registros mas recientes primero.
        // Tomamos los 20 mas recientes y los recorremos cronologicamente.

        int firstIndex = Math.min(19, data.size() - 1);

        for (int i = firstIndex; i >= 0; i--) {

            JsonNode item = data.get(i);

            String id = item.path("id").asText("--");

            String timestamp =
                    item.path("receivedAt").asText("");

            String time = timestamp.length() >= 19
                    ? timestamp.substring(11, 19)
                    : timestamp;

            String label = time + " (#" + id + ")";

            boolean validBpm =
                    item.path("validBpm").asBoolean(false);

            boolean validSpo2 =
                    item.path("validSpo2").asBoolean(false);

            double bpm =
                    item.path("bpm").asDouble(-1);

            double spo2 =
                    item.path("spo2").asDouble(-1);

            // Solo mostrar BPM validos

            if (validBpm && bpm > 0) {

                bpmSeries.getData().add(
                        new XYChart.Data<>(label, bpm)
                );
            }

            // Solo mostrar SpO2 validas

            if (validSpo2 && spo2 >= 70 && spo2 <= 100) {

                spo2Series.getData().add(
                        new XYChart.Data<>(label, spo2)
                );
            }
        }

        bpmChart.getData().setAll(bpmSeries);

        spo2Chart.getData().setAll(spo2Series);
    }

    // ==========================================
    // CARGAR MEDICIONES DE UNA SESION
    // ==========================================

    private void loadMeasurements(
            long sessionId,
            TableView<MeasurementRow> table,
            boolean updateCards) {

        apiAsync(
                "GET",
                "/api/v1/measurements/session/" + sessionId,
                null,
                data -> {

                    if (!data.isArray()) {

                        setStatus(
                                "La respuesta del servidor no es valida.",
                                false
                        );

                        return;
                    }

                    List<MeasurementRow> rows =
                            new ArrayList<>();

                    for (JsonNode item : data) {

                        boolean validBpm =
                                item.path("validBpm").asBoolean(false);

                        boolean validSpo2 =
                                item.path("validSpo2").asBoolean(false);

                        String bpm = validBpm
                                ? item.path("bpm").asText() + " BPM"
                                : "No valida";

                        String spo2 = validSpo2
                                ? item.path("spo2").asText() + " %"
                                : "No valida";

                        rows.add(
                                new MeasurementRow(
                                        jsonText(item, "id"),
                                        bpm,
                                        spo2,
                                        jsonText(item, "redRaw"),
                                        jsonText(item, "irRaw"),
                                        jsonText(item, "receivedAt")
                                )
                        );
                    }

                    // Actualizar tabla

                    if (table != null) {

                        table.setItems(
                                FXCollections.observableArrayList(rows)
                        );
                    }

                    // Actualizar las graficas

                    if (updateCards) {

                        updateTrendCharts(data);
                    }

                    // Actualizar tarjetas del panel

                    if (updateCards && !data.isEmpty()) {

                        JsonNode latest = data.get(0);

                        if (bpmValue != null) {

                            bpmValue.setText(
                                    latest.path("validBpm").asBoolean(false)
                                            ? latest.path("bpm").asText() + " BPM"
                                            : "No disponible"
                            );
                        }

                        if (spo2Value != null) {

                            spo2Value.setText(
                                    latest.path("validSpo2").asBoolean(false)
                                            ? latest.path("spo2").asText() + " %"
                                            : "No disponible"
                            );
                        }

                    } else if (updateCards) {

                        if (bpmValue != null) {
                            bpmValue.setText("Sin datos");
                        }

                        if (spo2Value != null) {
                            spo2Value.setText("Sin datos");
                        }
                    }

                    setStatus(
                            "Sesion " + sessionId
                            + " | Mediciones consultadas: "
                            + rows.size(),
                            true
                    );
                }
        );
    }

    // ==========================================
    // TABLA DE MEDICIONES
    // ==========================================

    private TableView<MeasurementRow>
            createMeasurementTable() {

        TableView<MeasurementRow> table =
                new TableView<>();

        table.getColumns().addAll(
                column("ID", "id"),
                column("BPM", "bpm"),
                column("SpO2", "spo2"),
                column("RED (crudo)", "redRaw"),
                column("IR (crudo)", "irRaw"),
                column("Fecha de recepcion", "receivedAt")
        );

        table.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY
        );

        table.setPrefHeight(390);

        table.setPlaceholder(
                new Label("No hay mediciones disponibles.")
        );

        return table;
    }

    // ==========================================
    // COLUMNAS GENERICAS
    // ==========================================

    private <T> TableColumn<T, String> column(
            String title,
            String property) {

        TableColumn<T, String> column =
                new TableColumn<>(title);

        column.setCellValueFactory(
                new PropertyValueFactory<>(property)
        );

        return column;
    }

    // ==========================================
    // MODELOS DE TABLAS
    // ==========================================

    public static class PatientRow {

        private final String id;
        private final String name;
        private final String age;

        public PatientRow(
                String id,
                String name,
                String age) {

            this.id = id;
            this.name = name;
            this.age = age;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public String getAge() {
            return age;
        }
    }

    public static class SessionRow {

        private final String id;
        private final String patientId;
        private final String patientName;
        private final String startTime;
        private final String endTime;
        private final String status;

        public SessionRow(
                String id,
                String patientId,
                String patientName,
                String startTime,
                String endTime,
                String status) {

            this.id = id;
            this.patientId = patientId;
            this.patientName = patientName;
            this.startTime = startTime;
            this.endTime = endTime;
            this.status = status;
        }

        public String getId() {
            return id;
        }

        public String getPatientId() {
            return patientId;
        }

        public String getPatientName() {
            return patientName;
        }

        public String getStartTime() {
            return startTime;
        }

        public String getEndTime() {
            return endTime;
        }

        public String getStatus() {
            return status;
        }
    }

    public static class MeasurementRow {

        private final String id;
        private final String bpm;
        private final String spo2;
        private final String redRaw;
        private final String irRaw;
        private final String receivedAt;

        public MeasurementRow(
                String id,
                String bpm,
                String spo2,
                String redRaw,
                String irRaw,
                String receivedAt) {

            this.id = id;
            this.bpm = bpm;
            this.spo2 = spo2;
            this.redRaw = redRaw;
            this.irRaw = irRaw;
            this.receivedAt = receivedAt;
        }

        public String getId() {
            return id;
        }

        public String getBpm() {
            return bpm;
        }

        public String getSpo2() {
            return spo2;
        }

        public String getRedRaw() {
            return redRaw;
        }

        public String getIrRaw() {
            return irRaw;
        }

        public String getReceivedAt() {
            return receivedAt;
        }
    }

    // ==========================================
    // MAIN
    // ==========================================

    public static void main(String[] args) {
        launch(args);
    }
}
