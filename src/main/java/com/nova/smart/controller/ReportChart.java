package com.nova.smart.controller;

import static com.nova.smart.util.Rules.decimal;
import static com.nova.smart.util.Rules.text;

import javafx.collections.FXCollections;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Projects the filtered detail rows onto unit-aware chart series. */
final class ReportChart {
    private ReportChart() {}

    static XYChart<String, Number> create(
            String kind, List<Map<String, Object>> rows, LocalDate reference) {
        var categories = new CategoryAxis();
        var amounts = new NumberAxis();
        XYChart<String, Number> chart =
                kind.equals("price")
                        ? new LineChart<>(categories, amounts)
                        : new BarChart<>(categories, amounts);
        chart.setAnimated(false);
        chart.setMinHeight(85);
        chart.setMinWidth(0);
        var series = new LinkedHashMap<String, Map<String, BigDecimal>>();
        for (var row : rows) {
            String label = text(row, "label");
            if (kind.equals("stock")) {
                add(series, "Tồn thực tế", text(row, "unit"), decimal(row.get("stock")));
                add(series, "Có thể bán", text(row, "unit"), decimal(row.get("sellable")));
            } else if (kind.equals("expiry")) {
                long days =
                        ChronoUnit.DAYS.between(
                                reference,
                                LocalDate.parse(row.get("expires_on").toString().substring(0, 10)));
                String bucket =
                        days < 0
                                ? "Đã hết hạn"
                                : days <= 7
                                        ? "0–7 ngày"
                                        : days <= 30 ? "8–30 ngày" : "Trên 30 ngày";
                add(series, text(row, "unit"), bucket, decimal(row.get("value")));
            } else {
                String name =
                        kind.equals("price")
                                ? text(row, "product_code") + " · " + text(row, "name")
                                : "Giá trị";
                series.computeIfAbsent(name, unused -> new LinkedHashMap<>())
                        .put(label, decimal(row.get("value")));
            }
        }
        if (kind.equals("expiry"))
            categories.setCategories(
                    FXCollections.observableArrayList(
                            "Đã hết hạn", "0–7 ngày", "8–30 ngày", "Trên 30 ngày"));
        if (kind.equals("price")) {
            TreeSet<String> times = new TreeSet<>();
            series.values().forEach(points -> times.addAll(points.keySet()));
            categories.setCategories(FXCollections.observableArrayList(times));
        }
        series.forEach(
                (name, points) -> {
                    XYChart.Series<String, Number> line = new XYChart.Series<>();
                    line.setName(name);
                    points.forEach(
                            (key, value) -> line.getData().add(new XYChart.Data<>(key, value)));
                    chart.getData().add(line);
                });
        chart.setLegendVisible(series.size() > 1 || kind.equals("expiry"));
        amounts.setLabel(
                switch (kind) {
                    case "revenue", "price", "supplier" -> "VND";
                    case "damage" -> "% hỏng";
                    default -> "Số lượng";
                });
        return chart;
    }

    private static void add(
            Map<String, Map<String, BigDecimal>> series,
            String name,
            String label,
            BigDecimal value) {
        // Stock and expiry totals keep incompatible units separate.
        series.computeIfAbsent(name, unused -> new LinkedHashMap<>())
                .merge(label, value, BigDecimal::add);
    }
}
