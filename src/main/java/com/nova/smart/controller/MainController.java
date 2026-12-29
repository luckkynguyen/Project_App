package com.nova.smart.controller;

import static com.nova.smart.util.Rules.*;

import com.nova.smart.config.Database;
import com.nova.smart.model.CartItem;
import com.nova.smart.model.EntitySpec;
import com.nova.smart.model.Session;
import com.nova.smart.service.AuthService;
import com.nova.smart.service.CatalogService;
import com.nova.smart.service.InventoryService;
import com.nova.smart.service.ReportService;
import com.nova.smart.service.SalesService;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Desktop presentation: gathers input, invokes services and displays their results. */
public final class MainController {
    @FXML private BorderPane root;
    private Database database;
    private AuthService auth;
    private CatalogService catalog;
    private InventoryService inventory;
    private SalesService sales;
    private ReportService reports;
    private Stage stage;
    private Session session;
    private VBox navigation;
    private final Map<String, Button> routes = new LinkedHashMap<>();
    private final List<CartItem> cart = new ArrayList<>();
    private final Map<String, String> labels = new LinkedHashMap<>();

    public void initializeApplication(Database database, Stage stage) {
        this.database = database;
        this.stage = stage;
        auth = new AuthService(database);
        catalog = new CatalogService(database);
        inventory = new InventoryService(database);
        sales = new SalesService(database);
        reports = new ReportService(database);
        String[][] translations = {
            {"product_id", "ID sản phẩm"},
            {"product_code", "Mã sản phẩm"},
            {"name", "Tên"},
            {"barcode", "Mã vạch"},
            {"current_price", "Giá bán"},
            {"available", "Có thể bán"},
            {"unit", "Đơn vị"},
            {"stock", "Tồn thực tế"},
            {"sellable", "Tồn bán được"},
            {"status", "Trạng thái"},
            {"quantity", "Số lượng"},
            {"unit_price", "Đơn giá"},
            {"discount_amount", "Giảm giá"},
            {"net_amount", "Thành tiền"},
            {"gross_amount", "Trước giảm"},
            {"invoice_code", "Mã hóa đơn"},
            {"sold_at", "Ngày bán"},
            {"net_total", "Tổng thanh toán"},
            {"subtotal", "Tạm tính"},
            {"discount_total", "Tổng giảm"},
            {"amount_received", "Tiền nhận"},
            {"change_amount", "Tiền thừa"},
            {"payment_method", "Thanh toán"},
            {"cashier", "Thu ngân"},
            {"batch_code", "Mã lô"},
            {"expires_on", "Hạn sử dụng"},
            {"manufactured_on", "Ngày sản xuất"},
            {"supplier_lot", "Lô nhà cung cấp"},
            {"category", "Danh mục"},
            {"quantity_type", "Kiểu số lượng"},
            {"receipt_code", "Mã phiếu nhập"},
            {"receipt_date", "Ngày nhập"},
            {"supplier", "Nhà cung cấp"},
            {"confirmed_at", "Ngày xác nhận"},
            {"return_code", "Mã phiếu trả"},
            {"reason", "Lý do"},
            {"condition_status", "Tình trạng"},
            {"refund_amount", "Hoàn tiền"},
            {"returnable", "Còn được trả"},
            {"planned_qty", "Dự kiến"},
            {"delivered_qty", "Đã giao"},
            {"damaged_qty", "Hỏng"},
            {"accepted_qty", "Nhận tốt"},
            {"unit_cost", "Giá nhập"},
            {"count_code", "Mã kiểm kê"},
            {"counted_at", "Ngày kiểm kê"},
            {"system_qty", "Tồn chụp"},
            {"actual_qty", "Đếm thực tế"},
            {"movement_type", "Loại biến động"},
            {"quantity_delta", "Thay đổi"},
            {"occurred_at", "Thời điểm"},
            {"full_name", "Họ tên"},
            {"username", "Đăng nhập"},
            {"role_id", "ID vai trò"},
            {"label", "Nhóm báo cáo"},
            {"value", "Giá trị"},
            {"assessment", "Đánh giá"},
            {"delivered", "Tổng giao"},
            {"damaged", "Tổng hỏng"},
            {"accepted", "Tổng nhận tốt"},
            {"purchase_value", "Giá trị nhập VND"},
            {"receipt_count", "Số phiếu"},
            {"condition", "Phân loại"},
            {"changed_at", "Thời điểm ghi"},
            {"effective_at", "Hiệu lực từ"},
            {"created_at", "Ngày tạo"},
            {"updated_at", "Cập nhật"},
            {"confirmed_at", "Ngày xác nhận"},
            {"supplier_lot", "Lô nhà cung cấp"},
            {"promotion_code", "Mã khuyến mãi"},
            {"eligible_products", "Sản phẩm áp dụng"},
            {"old_price", "Giá cũ"},
            {"new_price", "Giá mới"}
        };
        for (var pair : translations) {
            labels.put(pair[0], pair[1]);
        }
        labels.put("sales_amount", "Doanh số (₫)");
        labels.put("refund", "Hoàn tiền (₫)");
        labels.put("role", "Vai trò");
        for (var spec : EntitySpec.all()) {
            for (var field : spec.fields()) {
                labels.putIfAbsent(field.name(), field.label());
            }
        }
        login();
    }

    private void login() {
        if (session != null) {
            session.end();
        }
        session = null;
        cart.clear();
        root.setLeft(null);
        root.setTop(null);
        root.setBottom(null);
        try {
            javafx.fxml.FXMLLoader loader =
                    new javafx.fxml.FXMLLoader(getClass().getResource("/fxml/login_view.fxml"));
            root.setCenter(loader.load());
            LoginController controller = loader.getController();
            controller.configure(
                    auth,
                    database.isLocal(),
                    identity -> {
                        session = identity;
                        shell();
                    });
        } catch (java.io.IOException error) {
            throw new IllegalStateException(error);
        }
    }

    private void shell() {
        routes.clear();
        navigation = new VBox(3);
        VBox sidebar = new VBox(12);
        sidebar.getStyleClass().add("sidebar");
        Label brand = label("NOVA Smart", "brand");
        Label role = label(roleName(), "brand-sub");
        VBox brandBox = new VBox(2, brand, role);
        sidebar.getChildren().add(brandBox);
        nav("Tổng quan", this::home);
        navSection("Nghiệp vụ");
        switch (session.role()) {
            case "AD" -> {
                nav("Sản phẩm", () -> catalogPage("products"));
                nav("Danh mục", () -> catalogPage("categories"));
                nav("Đơn vị tính", () -> catalogPage("units"));
                nav("Tài khoản & phân quyền", () -> catalogPage("users"));
                navSection("Phân tích");
                nav("Biến động giá", () -> reportPage("price"));
            }
            case "IM" -> {
                nav("Tồn kho & lô hàng", this::inventoryPage);
                nav("Phiếu nhập hàng", this::receiptPage);
                nav("Nhà cung cấp", () -> catalogPage("suppliers"));
                nav("Kiểm kê kho", this::countPage);
                nav("Lịch sử biến động", this::movementPage);
                navSection("Phân tích");
                nav("Chất lượng nhà cung cấp", () -> reportPage("damage"));
                nav("Nhập hàng theo lô", () -> reportPage("received"));
                nav("Lịch sử nhận hàng", () -> reportPage("supplier"));
                nav("Mức tồn kho", () -> reportPage("stock"));
                nav("Cảnh báo hạn dùng", () -> reportPage("expiry"));
            }
            case "SP" -> {
                nav("Bán hàng tại quầy", this::posPage);
                nav("Hóa đơn", this::invoicePage);
                nav("Trả hàng & hoàn tiền", this::returnPage);
            }
            case "SM" -> {
                nav("Chương trình khuyến mãi", () -> catalogPage("promotions"));
                navSection("Phân tích");
                nav("Doanh thu ròng", () -> reportPage("revenue"));
                nav("Sản phẩm bán chạy", () -> reportPage("best"));
            }
            default -> throw new IllegalStateException("Vai trò không hợp lệ.");
        }
        ScrollPane menu = new ScrollPane(navigation);
        menu.setFitToWidth(true);
        menu.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        menu.getStyleClass().add("nav-scroll");
        VBox.setVgrow(menu, Priority.ALWAYS);
        Label identity = label(session.fullName(), "identity");
        identity.setWrapText(true);
        sidebar.getChildren()
                .addAll(
                        menu,
                        new VBox(2, identity, label(session.username(), "brand-sub")),
                        button("Đăng xuất", "logout", this::login));
        root.setLeft(sidebar);
        routes.get("Tổng quan").fire();
    }

    private void navSection(String title) {
        navigation.getChildren().add(label(title.toUpperCase(java.util.Locale.ROOT), "nav-group"));
    }

    private String roleName() {
        return switch (session.role()) {
            case "AD" -> "Quản trị viên";
            case "IM" -> "Quản lý kho";
            case "SP" -> "Nhân viên bán hàng";
            default -> "Quản lý bán hàng";
        };
    }

    private void nav(String title, Runnable action) {
        Button link =
                button(
                        title,
                        "",
                        () -> {
                            selectRoute(title);
                            action.run();
                        });
        routes.put(title, link);
        navigation.getChildren().add(link);
    }

    private void selectRoute(String title) {
        routes.values().forEach(link -> link.getStyleClass().remove("active"));
        Button selected = routes.get(title);
        if (selected != null) selected.getStyleClass().add("active");
    }

    private VBox page(String title, String description) {
        try {
            var loader =
                    new javafx.fxml.FXMLLoader(getClass().getResource("/fxml/workspace_view.fxml"));
            VBox page = loader.load();
            ((Label) loader.getNamespace().get("lblTitle")).setText(title);
            ((Label) loader.getNamespace().get("lblDescription")).setText(description);
            root.setCenter(page);
            return page;
        } catch (java.io.IOException error) {
            throw new IllegalStateException(error);
        }
    }

    private void home() {
        VBox page =
                page(
                        "Xin chào, " + session.fullName(),
                        "Không gian làm việc · " + roleName() + " · " + LocalDate.now());
        String[] shortcuts =
                switch (session.role()) {
                    case "AD" ->
                            new String[] {"Sản phẩm", "Tài khoản & phân quyền", "Biến động giá"};
                    case "IM" ->
                            new String[] {"Phiếu nhập hàng", "Mức tồn kho", "Cảnh báo hạn dùng"};
                    case "SP" ->
                            new String[] {"Bán hàng tại quầy", "Hóa đơn", "Trả hàng & hoàn tiền"};
                    default ->
                            new String[] {
                                "Chương trình khuyến mãi", "Sản phẩm bán chạy", "Doanh thu ròng"
                            };
                };
        HBox cards = new HBox(12);
        for (String title : shortcuts) {
            Button link = button(title + "  →", "shortcut", routes.get(title)::fire);
            link.setMaxWidth(Double.MAX_VALUE);
            link.setWrapText(true);
            HBox.setHgrow(link, Priority.ALWAYS);
            cards.getChildren().add(link);
        }
        var recent =
                switch (session.role()) {
                    case "AD" -> catalog.list(session, "products");
                    case "IM" -> inventory.receipts(session);
                    case "SP" -> sales.invoices(session);
                    default -> catalog.list(session, "promotions");
                };
        String heading =
                switch (session.role()) {
                    case "AD" -> "Sản phẩm mới nhất";
                    case "IM" -> "Phiếu nhập gần đây";
                    case "SP" -> "Hóa đơn gần đây";
                    default -> "Chương trình khuyến mãi";
                };
        var list = table(recent.stream().limit(8).toList());
        String hint =
                switch (session.role()) {
                    case "AD" ->
                            "Giá bán mới có hiệu lực từ thời điểm đã chọn. Hóa đơn đã phát hành giữ"
                                    + " nguyên giá.";
                    case "IM" -> "Xác nhận phiếu nhập để ghi số lượng nhận tốt vào tồn kho.";
                    case "SP" -> "Mở hóa đơn và chọn dòng sản phẩm khi khách cần trả hàng.";
                    default -> "Doanh thu ròng trừ khoản hoàn tiền vào kỳ xác nhận phiếu trả.";
                };
        page.getChildren()
                .addAll(cards, label(heading, "section-title"), list, label(hint, "hint"));
    }

    private TableView<Map<String, Object>> table(List<Map<String, Object>> rows) {
        TableView<Map<String, Object>> table = new TableView<>();
        table.setPlaceholder(label("Chưa có bản ghi phù hợp", "muted"));
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        if (!rows.isEmpty()) {
            var keys = new ArrayList<>(rows.getFirst().keySet());
            List<String> priority =
                    List.of(
                            "name",
                            "product_code",
                            "batch_code",
                            "quantity",
                            "current_price",
                            "available",
                            "unit",
                            "stock",
                            "sellable",
                            "expires_on");
            keys.sort(
                    java.util.Comparator.comparingInt(
                            k -> priority.contains(k) ? priority.indexOf(k) : 100));
            for (String key : keys) {
                if (key.endsWith("_id")
                        || key.equals("index")
                        || List.of(
                                        "password_hash",
                                        "promotion_id",
                                        "created_by",
                                        "confirmed_by",
                                        "cancelled_by",
                                        "cashier_id",
                                        "supplier_id",
                                        "receipt_line_id")
                                .contains(key)) {
                    continue;
                }
                TableColumn<Map<String, Object>, String> column =
                        new TableColumn<>(labels.getOrDefault(key, key));
                column.setCellValueFactory(
                        cell -> new ReadOnlyStringWrapper(display(key, cell.getValue().get(key))));
                column.setPrefWidth(
                        key.equals("name") || key.equals("label")
                                ? 205
                                : key.contains("code")
                                        ? 185
                                        : key.contains("qty")
                                                        || key.equals("quantity")
                                                        || key.equals("stock")
                                                        || key.equals("sellable")
                                                ? 100
                                                : 140);
                table.getColumns().add(column);
            }
        }
        table.setItems(FXCollections.observableArrayList(rows));
        VBox.setVgrow(table, Priority.ALWAYS);
        return table;
    }

    private String display(String key, Object value) {
        if (value instanceof BigDecimal amount)
            return java.text.NumberFormat.getNumberInstance(
                            java.util.Locale.forLanguageTag("vi-VN"))
                    .format(amount);
        if (key.equals("status"))
            return switch (String.valueOf(value)) {
                case "ACTIVE" -> "Hoạt động";
                case "INACTIVE", "LOCKED" -> "Ngừng hoạt động";
                case "COMPLETED" -> "Hoàn tất";
                case "CANCELLED" -> "Đã hủy";
                case "DRAFT" -> "Nháp";
                case "CONFIRMED" -> "Đã xác nhận";
                default -> format(value);
            };
        return format(value);
    }

    private String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal number) {
            return number.stripTrailingZeros().toPlainString();
        }
        return value.toString();
    }

    private VBox search(TableView<Map<String, Object>> table, List<Map<String, Object>> rows) {
        TextField search = new TextField();
        search.setPromptText("Tìm theo mã, tên, ngày, trạng thái…");
        search.setPrefWidth(330);
        ComboBox<String> field = new ComboBox<>();
        field.getItems().add("Tất cả trường");
        if (!rows.isEmpty()) {
            field.getItems()
                    .addAll(
                            rows.getFirst().keySet().stream()
                                    .filter(k -> !k.endsWith("_id") && !k.equals("password_hash"))
                                    .toList());
        }
        javafx.util.StringConverter<String> fieldNames =
                new javafx.util.StringConverter<>() {
                    public String toString(String value) {
                        return value == null ? "" : labels.getOrDefault(value, value);
                    }

                    public String fromString(String value) {
                        return value;
                    }
                };
        field.setConverter(fieldNames);
        field.setValue("Tất cả trường");
        field.setPrefWidth(150);
        ComboBox<String> exact = new ComboBox<>();
        exact.getItems().add("Tất cả giá trị");
        exact.setValue("Tất cả giá trị");
        exact.setPrefWidth(170);
        DatePicker from = new DatePicker();
        from.setPromptText("Từ ngày");
        from.setPrefWidth(145);
        DatePicker to = new DatePicker();
        to.setPromptText("Đến ngày");
        to.setPrefWidth(145);
        ComboBox<String> dateField = new ComboBox<>();
        if (!rows.isEmpty()) {
            for (String key : rows.getFirst().keySet()) {
                if (key.endsWith("_at") || key.endsWith("_date") || key.endsWith("_on")) {
                    dateField.getItems().add(key);
                }
            }
        }
        if (!dateField.getItems().isEmpty()) {
            dateField.setValue(dateField.getItems().getFirst());
        }
        dateField.setPrefWidth(150);
        dateField.setConverter(fieldNames);
        Runnable apply =
                () -> {
                    String q = search.getText().toLowerCase().trim();
                    table.setItems(
                            FXCollections.observableArrayList(
                                    rows.stream()
                                            .filter(
                                                    r -> {
                                                        boolean matches =
                                                                r.values().stream()
                                                                        .anyMatch(
                                                                                v ->
                                                                                        v != null
                                                                                                && v.toString()
                                                                                                        .toLowerCase()
                                                                                                        .contains(
                                                                                                                q));
                                                        if (!field.getValue()
                                                                        .equals("Tất cả trường")
                                                                && exact.getValue() != null
                                                                && !exact.getValue()
                                                                        .equals("Tất cả giá trị")) {
                                                            matches &=
                                                                    format(r.get(field.getValue()))
                                                                            .equals(
                                                                                    exact
                                                                                            .getValue());
                                                        }
                                                        if (dateField.getValue() != null
                                                                && (from.getValue() != null
                                                                        || to.getValue() != null)) {
                                                            LocalDate day =
                                                                    date(
                                                                            r.get(
                                                                                    dateField
                                                                                            .getValue()));
                                                            matches &=
                                                                    day != null
                                                                            && (from.getValue()
                                                                                            == null
                                                                                    || !day
                                                                                            .isBefore(
                                                                                                    from
                                                                                                            .getValue()))
                                                                            && (to.getValue()
                                                                                            == null
                                                                                    || !day.isAfter(
                                                                                            to
                                                                                                    .getValue()));
                                                        }
                                                        return matches;
                                                    })
                                            .toList()));
                };
        field.setOnAction(
                e -> {
                    exact.getItems().setAll("Tất cả giá trị");
                    if (!field.getValue().equals("Tất cả trường")) {
                        exact.getItems()
                                .addAll(
                                        rows.stream()
                                                .map(r -> format(r.get(field.getValue())))
                                                .distinct()
                                                .sorted()
                                                .toList());
                    }
                    exact.setValue("Tất cả giá trị");
                    apply.run();
                });
        exact.setOnAction(e -> apply.run());
        dateField.setOnAction(e -> apply.run());
        from.setOnAction(e -> apply.run());
        to.setOnAction(e -> apply.run());
        search.textProperty().addListener((o, a, b) -> apply.run());
        FlowPane detail = new FlowPane(8, 8, field, exact);
        javafx.scene.control.TitledPane advanced =
                new javafx.scene.control.TitledPane("Lọc chi tiết", detail);
        advanced.setExpanded(false);
        advanced.setAnimated(false);
        advanced.getStyleClass().add("filter-toggle");
        search.setMaxWidth(Double.MAX_VALUE);
        VBox controls = new VBox(4, search, advanced);
        controls.setMaxWidth(350);
        if (!dateField.getItems().isEmpty()) {
            detail.getChildren().addAll(dateField, from, to);
        }
        return controls;
    }

    private Map<String, Object> selected(TableView<Map<String, Object>> table) {
        var row = table.getSelectionModel().getSelectedItem();
        check(row != null, "Chọn một dòng dữ liệu trước.");
        return row;
    }

    private void catalogPage(String name) {
        var spec = EntitySpec.get(name);
        var rows = catalog.list(session, name);
        VBox page =
                page(
                        spec.title(),
                        "Thêm, sửa và tra cứu. Bản ghi có lịch sử sẽ được ngừng hoạt động khi"
                                + " xóa.");
        var table = table(rows);
        HBox actions =
                new HBox(
                        10,
                        search(table, rows),
                        button("+ Thêm", "primary", () -> editMaster(spec, null)),
                        button("Sửa", "", () -> editMaster(spec, selected(table))),
                        button(
                                name.equals("users") ? "Khóa tài khoản" : "Xóa / ngừng",
                                "danger",
                                () -> {
                                    var row = selected(table);
                                    if (confirm(
                                            name.equals("users")
                                                    ? "Khóa tài khoản đã chọn?"
                                                    : "Xóa bản ghi chưa dùng hoặc ngừng hoạt động"
                                                            + " bản ghi có lịch sử?")) {
                                        catalog.delete(session, name, id(row, spec.key()));
                                        catalogPage(name);
                                    }
                                }));
        if (name.equals("suppliers")) {
            actions.getChildren()
                    .add(
                            button(
                                    "Lịch sử nhập",
                                    "",
                                    () -> {
                                        reportPage("supplier", id(selected(table), "supplier_id"));
                                    }));
        }
        if (name.equals("products")) {
            actions.getChildren()
                    .add(
                            button(
                                    "Lịch sử giá",
                                    "",
                                    () -> reportPage("price", id(selected(table), "product_id"))));
            actions.getChildren()
                    .add(button("Đặt giá & hiệu lực", "", () -> priceDialog(selected(table))));
        }
        if (name.equals("users")) {
            actions.getChildren()
                    .add(
                            button(
                                    "Đặt lại mật khẩu",
                                    "",
                                    () -> {
                                        var row = selected(table);
                                        Form form = new Form("Đặt lại mật khẩu");
                                        form.password("password", "Mật khẩu mới");
                                        form.password("confirmation", "Nhập lại mật khẩu");
                                        form.show(
                                                values -> {
                                                    check(
                                                            text(values, "password")
                                                                    .equals(
                                                                            text(
                                                                                    values,
                                                                                    "confirmation")),
                                                            "Hai mật khẩu chưa khớp.");
                                                    catalog.resetPassword(
                                                            session,
                                                            id(row, "user_id"),
                                                            text(values, "password"));
                                                    info("Đã đặt lại mật khẩu.");
                                                });
                                    }));
        }
        page.getChildren()
                .addAll(
                        wrap(actions),
                        table,
                        button("Xuất CSV", "", () -> export(table.getItems())));
    }

    private void editMaster(EntitySpec spec, Map<String, Object> old) {
        Form form = new Form((old == null ? "Thêm " : "Sửa ") + spec.title());
        for (var field : spec.fields()) {
            Object value = old == null ? null : old.get(field.name());
            switch (field.kind()) {
                case "choice" ->
                        form.choice(
                                field.name(),
                                field.label(),
                                field.source().split(","),
                                value == null ? null : value.toString());
                case "ref" ->
                        form.reference(field.name(), field.label(), field.source(), value, false);
                default ->
                        form.text(
                                field.name(),
                                field.label(),
                                value == null
                                        ? (field.kind().equals("datetime")
                                                ? LocalDateTime.now()
                                                        .withSecond(0)
                                                        .withNano(0)
                                                        .toString()
                                                : field.kind().equals("money")
                                                        ? "0"
                                                        : field.name().equals("min_quantity")
                                                                ? "1"
                                                                : "")
                                        : format(value));
            }
        }
        if (spec.table().equals("users")) {
            form.password(
                    "password",
                    old == null ? "Mật khẩu khởi tạo" : "Mật khẩu mới (để trống để giữ)");
        }
        List<CheckBox> productBoxes = new ArrayList<>();
        if (spec.table().equals("promotions")) {
            List<Long> picked =
                    old == null
                            ? List.of()
                            : catalog.promotionProducts(session, id(old, spec.key()));
            VBox products = new VBox(6);
            for (var product : catalog.options(session, "products")) {
                CheckBox box = new CheckBox(text(product, "name"));
                box.setUserData(id(product, "id"));
                box.setSelected(picked.contains(id(product, "id")));
                productBoxes.add(box);
                products.getChildren().add(box);
            }
            form.addNode("Áp dụng cho sản phẩm", products);
        }
        form.show(
                values -> {
                    catalog.save(
                            session,
                            spec.table(),
                            old == null ? null : id(old, spec.key()),
                            values,
                            text(values, "password"),
                            productBoxes.stream()
                                    .filter(CheckBox::isSelected)
                                    .map(b -> (Long) b.getUserData())
                                    .toList());
                    catalogPage(spec.table());
                });
    }

    private void priceDialog(Map<String, Object> product) {
        Form form = new Form("Giá bán · " + product.get("name"));
        form.text("price", "Giá mới (VND)", format(product.get("current_price")));
        form.text(
                "at",
                "Hiệu lực từ (yyyy-MM-dd HH:mm)",
                LocalDateTime.now().withSecond(0).withNano(0).toString());
        form.show(
                v -> {
                    catalog.changePrice(
                            session,
                            id(product, "product_id"),
                            decimal(v.get("price")),
                            LocalDateTime.parse(text(v, "at").replace(' ', 'T')));
                    catalogPage("products");
                });
    }

    private void posPage() {
        VBox page =
                page(
                        "Bán hàng tại quầy",
                        "Giá và ưu đãi được kiểm tra lại khi thanh toán. Quét mã vạch vào ô tìm"
                                + " kiếm.");
        var products = sales.products(session);
        var productTable = table(products);
        var cartTable = table(cart.isEmpty() ? List.of() : sales.quote(session, cart));
        productTable
                .getColumns()
                .removeIf(
                        c ->
                                !List.of("Tên", "Giá bán", "Có thể bán", "Đơn vị")
                                        .contains(c.getText()));
        productTable
                .getColumns()
                .forEach(c -> c.setPrefWidth(c.getText().equals("Tên") ? 210 : 105));
        cartTable
                .getColumns()
                .removeIf(
                        c ->
                                !List.of("Tên", "Số lượng", "Đơn giá", "Giảm giá", "Thành tiền")
                                        .contains(c.getText()));
        cartTable.getColumns().forEach(c -> c.setPrefWidth(c.getText().equals("Tên") ? 175 : 100));
        productTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        cartTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox left =
                new VBox(
                        12,
                        search(productTable, products),
                        productTable,
                        button(
                                "Thêm sản phẩm đã chọn →",
                                "primary",
                                () -> quantityDialog(productTable, false)));
        VBox right = new VBox(12, label("Giỏ hàng", "section-title"), cartTable);
        VBox.setVgrow(cartTable, Priority.ALWAYS);
        HBox cartActions =
                new HBox(
                        8,
                        button(
                                "Đổi số lượng",
                                "",
                                () -> {
                                    var item = selected(cartTable);
                                    TextInputDialog input =
                                            new TextInputDialog(format(item.get("quantity")));
                                    input.setHeaderText("Số lượng mới");
                                    input.showAndWait()
                                            .ifPresent(
                                                    q ->
                                                            safe(
                                                                    () -> {
                                                                        var next =
                                                                                new ArrayList<>(
                                                                                        cart);
                                                                        next.removeIf(
                                                                                c ->
                                                                                        c
                                                                                                        .productId()
                                                                                                == id(
                                                                                                        item,
                                                                                                        "product_id"));
                                                                        next.add(
                                                                                new CartItem(
                                                                                        id(
                                                                                                item,
                                                                                                "product_id"),
                                                                                        decimal(
                                                                                                q)));
                                                                        sales.quote(session, next);
                                                                        cart.clear();
                                                                        cart.addAll(next);
                                                                        posPage();
                                                                    }));
                                }),
                        button(
                                "Bỏ dòng",
                                "danger",
                                () -> {
                                    var item = selected(cartTable);
                                    cart.removeIf(c -> c.productId() == id(item, "product_id"));
                                    posPage();
                                }),
                        button(
                                "Xóa giỏ",
                                "",
                                () -> {
                                    cart.clear();
                                    posPage();
                                }));
        BigDecimal total =
                cartTable.getItems().stream()
                        .map(r -> decimal(r.get("net_amount")))
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        right.getChildren()
                .addAll(
                        cartActions,
                        label("Thanh toán: " + display("net_total", total) + " ₫", "metric"),
                        button("Thanh toán & xuất hóa đơn", "primary", () -> payment(total)));
        left.getStyleClass().add("pos-panel");
        right.getStyleClass().add("pos-panel");
        left.getChildren().add(0, label("Sản phẩm", "section-title"));
        SplitPane split = new SplitPane(left, right);
        split.setDividerPositions(0.5);
        VBox.setVgrow(split, Priority.ALWAYS);
        page.getChildren().add(split);
        productTable.setOnMouseClicked(
                e -> {
                    if (e.getClickCount() == 2) {
                        safe(() -> quantityDialog(productTable, false));
                    }
                });
    }

    private void quantityDialog(TableView<Map<String, Object>> products, boolean ignored) {
        var product = selected(products);
        TextInputDialog input = new TextInputDialog("1");
        input.setHeaderText("Số lượng · " + product.get("name"));
        input.showAndWait()
                .ifPresent(
                        q ->
                                safe(
                                        () -> {
                                            var next = new ArrayList<>(cart);
                                            next.add(
                                                    new CartItem(
                                                            id(product, "product_id"), decimal(q)));
                                            var quote = sales.quote(session, next);
                                            cart.clear();
                                            for (var line : quote) {
                                                cart.add(
                                                        new CartItem(
                                                                id(line, "product_id"),
                                                                decimal(line.get("quantity"))));
                                            }
                                            posPage();
                                        }));
    }

    private void payment(BigDecimal total) {
        check(!cart.isEmpty(), "Giỏ hàng đang trống.");
        String checkoutCode = code("HD");
        Form form = new Form("Thanh toán hóa đơn");
        form.choice("method", "Phương thức", new String[] {"CASH", "CARD"}, "CASH");
        form.text("received", "Tiền nhận (VND)", format(total));
        form.addNode("Cần thanh toán", label(display("net_total", total) + " ₫", "metric"));
        form.show(
                v -> {
                    long invoice =
                            sales.checkout(
                                    session,
                                    List.copyOf(cart),
                                    text(v, "method"),
                                    decimal(v.get("received")),
                                    checkoutCode);
                    cart.clear();
                    routes.get("Hóa đơn").fire();
                    showInvoice(invoice);
                });
    }

    private void invoicePage() {
        var rows = sales.invoices(session);
        VBox page =
                page(
                        "Hóa đơn bán hàng",
                        "Tra cứu hóa đơn, in bản lưu hoặc hủy hóa đơn chưa có trả hàng xác nhận.");
        var table = table(rows);
        page.getChildren()
                .addAll(
                        wrap(
                                new HBox(
                                        10,
                                        search(table, rows),
                                        button(
                                                "Xem / In / Trả hàng",
                                                "primary",
                                                () ->
                                                        showInvoice(
                                                                id(selected(table), "invoice_id"))),
                                        button(
                                                "Hủy hóa đơn",
                                                "danger",
                                                () -> {
                                                    long invoice =
                                                            id(selected(table), "invoice_id");
                                                    reason(
                                                            "Lý do hủy hóa đơn",
                                                            r -> {
                                                                if (confirm(
                                                                        "Hủy hóa đơn và hoàn lại"
                                                                            + " tồn kho đúng một"
                                                                            + " lần?")) {
                                                                    sales.cancel(
                                                                            session, invoice, r);
                                                                    invoicePage();
                                                                }
                                                            });
                                                }))),
                        table,
                        button("Xuất CSV", "", () -> export(table.getItems())));
    }

    private void showInvoice(long invoiceId) {
        var invoice =
                sales.invoices(session).stream()
                        .filter(r -> id(r, "invoice_id") == invoiceId)
                        .findFirst()
                        .orElseThrow();
        var lines = sales.invoiceLines(session, invoiceId);
        var table = table(lines);
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle("Hóa đơn " + invoice.get("invoice_code"));
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox content =
                new VBox(
                        14,
                        label("NOVA Smart · " + invoice.get("invoice_code"), "header"),
                        new Label(
                                invoice.get("sold_at")
                                        + " · "
                                        + invoice.get("status")
                                        + " · "
                                        + invoice.get("payment_method")),
                        table,
                        label(
                                "Tổng: "
                                        + format(invoice.get("net_total"))
                                        + " VND · Nhận: "
                                        + format(invoice.get("amount_received"))
                                        + " · Thừa: "
                                        + format(invoice.get("change_amount")),
                                "metric"),
                        new HBox(
                                10,
                                button(
                                        "In hóa đơn",
                                        "primary",
                                        () ->
                                                print(
                                                        "HÓA ĐƠN · " + invoice.get("invoice_code"),
                                                        invoice,
                                                        lines)),
                                button(
                                        "Tạo phiếu trả dòng đã chọn",
                                        "",
                                        () -> returnDialog(null, selected(table)))));
        content.setPrefSize(960, 520);
        dialog.getDialogPane().setContent(content);
        dialog.showAndWait();
    }

    private void returnPage() {
        var rows = sales.returns(session);
        VBox page =
                page(
                        "Trả hàng & hoàn tiền",
                        "Tạo phiếu trả từ một dòng trên hóa đơn. Chỉ hàng tốt còn hạn được nhập lại"
                                + " kho.");
        var table = table(rows);
        page.getChildren()
                .addAll(
                        wrap(
                                new HBox(
                                        10,
                                        search(table, rows),
                                        button(
                                                "Sửa nháp",
                                                "",
                                                () -> returnDialog(selected(table), null)),
                                        button(
                                                "Xác nhận hoàn tiền",
                                                "primary",
                                                () -> {
                                                    var slip = selected(table);
                                                    if (confirm(
                                                            "Xác nhận trả hàng và ghi nhận hoàn"
                                                                    + " tiền?")) {
                                                        var refund =
                                                                sales.confirmReturn(
                                                                        session,
                                                                        id(slip, "return_id"));
                                                        info(
                                                                "Đã ghi nhận hoàn tiền "
                                                                        + format(refund)
                                                                        + " VND.");
                                                        returnPage();
                                                    }
                                                }),
                                        button(
                                                "Xóa nháp",
                                                "danger",
                                                () -> {
                                                    if (confirm("Xóa phiếu trả nháp?")) {
                                                        sales.deleteReturn(
                                                                session,
                                                                id(selected(table), "return_id"));
                                                        returnPage();
                                                    }
                                                }),
                                        button(
                                                "In phiếu",
                                                "",
                                                () -> {
                                                    var slip = selected(table);
                                                    print("PHIẾU TRẢ HÀNG", slip, List.of());
                                                }))),
                        table,
                        button("Xuất CSV", "", () -> export(table.getItems())));
    }

    private void returnDialog(Map<String, Object> slip, Map<String, Object> line) {
        Form form = new Form("Phiếu trả một dòng hóa đơn");
        long lineId = slip == null ? id(line, "invoice_line_id") : id(slip, "invoice_line_id");
        form.text("quantity", "Số lượng trả", slip == null ? "1" : format(slip.get("quantity")));
        form.text("reason", "Lý do", slip == null ? "" : text(slip, "reason"));
        form.choice(
                "condition",
                "Tình trạng",
                new String[] {"SELLABLE", "DAMAGED", "EXPIRED"},
                slip == null ? "SELLABLE" : text(slip, "condition_status"));
        form.show(
                v -> {
                    sales.saveReturn(
                            session,
                            slip == null ? null : id(slip, "return_id"),
                            lineId,
                            decimal(v.get("quantity")),
                            text(v, "reason"),
                            text(v, "condition"));
                    info("Đã lưu phiếu trả nháp. Chưa hoàn tiền hoặc thay đổi tồn kho.");
                    if (slip != null) {
                        returnPage();
                    }
                });
    }

    private void receiptPage() {
        var rows = inventory.receipts(session);
        VBox page =
                page(
                        "Phiếu nhập hàng",
                        "Ghi số giao và số hỏng từng dòng. Chỉ số nhận tốt được nhập kho khi xác"
                                + " nhận.");
        var table = table(rows);
        page.getChildren()
                .addAll(
                        wrap(
                                new HBox(
                                        10,
                                        search(table, rows),
                                        button("+ Tạo phiếu", "primary", () -> receiptDialog(null)),
                                        button(
                                                "Phân tích nhập hàng",
                                                "",
                                                () ->
                                                        reportPage(
                                                                "supplier",
                                                                table.getSelectionModel()
                                                                                        .getSelectedItem()
                                                                                == null
                                                                        ? null
                                                                        : id(
                                                                                selected(table),
                                                                                "supplier_id"))),
                                        button(
                                                "Xem / Sửa",
                                                "",
                                                () -> receiptDialog(selected(table))),
                                        button(
                                                "Xác nhận nhập kho",
                                                "primary",
                                                () -> {
                                                    if (confirm(
                                                            "Xác nhận phiếu nhập và ghi nhận tồn"
                                                                    + " kho?")) {
                                                        inventory.confirmReceipt(
                                                                session,
                                                                id(selected(table), "receipt_id"));
                                                        receiptPage();
                                                    }
                                                }),
                                        button(
                                                "Xóa nháp",
                                                "danger",
                                                () -> {
                                                    if (confirm("Xóa phiếu nhập nháp?")) {
                                                        inventory.deleteReceipt(
                                                                session,
                                                                id(selected(table), "receipt_id"));
                                                        receiptPage();
                                                    }
                                                }))),
                        table,
                        button("Xuất CSV", "", () -> export(table.getItems())));
    }

    private void receiptDialog(Map<String, Object> receipt) {
        if (receipt != null && !"DRAFT".equals(receipt.get("status"))) {
            var dialog = new Dialog<Void>();
            dialog.initOwner(stage);
            dialog.setTitle("Phiếu nhập " + receipt.get("receipt_code"));
            var detail = table(inventory.receiptLines(session, id(receipt, "receipt_id")));
            detail.getColumns().removeIf(c -> c.getText().equals("Dự kiến"));
            VBox content =
                    new VBox(
                            10,
                            label(
                                    receipt.get("supplier")
                                            + " · "
                                            + receipt.get("receipt_date")
                                            + " · Đã xác nhận",
                                    "section-title"),
                            detail);
            content.setPrefSize(790, 350);
            dialog.getDialogPane().setContent(content);
            dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dialog.showAndWait();
            return;
        }
        List<InventoryService.ReceiptLine> lines = new ArrayList<>();
        if (receipt != null) {
            for (var line : inventory.receiptLines(session, id(receipt, "receipt_id"))) {
                lines.add(
                        new InventoryService.ReceiptLine(
                                id(line, "product_id"),
                                decimal(line.get("planned_qty")),
                                decimal(line.get("delivered_qty")),
                                decimal(line.get("damaged_qty")),
                                decimal(line.get("unit_cost")),
                                text(line, "supplier_lot"),
                                date(line.get("manufactured_on")),
                                date(line.get("expires_on"))));
            }
        }
        Form form =
                new Form(
                        receipt == null
                                ? "Tạo phiếu nhập"
                                : "Phiếu nhập " + receipt.get("receipt_code"));
        form.reference(
                "supplier",
                "Nhà cung cấp",
                "suppliers",
                receipt == null ? null : receipt.get("supplier_id"),
                false);
        form.date(
                "date",
                "Ngày nhập",
                receipt == null ? LocalDate.now() : date(receipt.get("receipt_date")));
        var table = table(receiptRows(lines));
        table.setPrefHeight(250);
        form.addNode("Chi tiết hàng nhập", table);
        form.addNode(
                "Thao tác dòng",
                new HBox(
                        8,
                        button("+ Dòng hàng", "", () -> receiptLineDialog(lines, null, table)),
                        button(
                                "Sửa dòng",
                                "",
                                () -> {
                                    var row = selected(table);
                                    receiptLineDialog(
                                            lines, ((Number) row.get("index")).intValue(), table);
                                }),
                        button(
                                "Bỏ dòng",
                                "danger",
                                () -> {
                                    int index = ((Number) selected(table).get("index")).intValue();
                                    lines.remove(index);
                                    replaceTable(table, receiptRows(lines));
                                })));
        form.show(
                v -> {
                    inventory.saveReceipt(
                            session,
                            receipt == null ? null : id(receipt, "receipt_id"),
                            Long.parseLong(text(v, "supplier")),
                            (LocalDate) v.get("date"),
                            lines);
                    receiptPage();
                });
    }

    private List<Map<String, Object>> receiptRows(List<InventoryService.ReceiptLine> lines) {
        List<Map<String, Object>> rows = new ArrayList<>();
        var productNames = new java.util.HashMap<Long, String>();
        for (var product : catalog.reportOptions(session, "products")) {
            productNames.put(id(product, "id"), text(product, "name"));
        }
        int i = 0;
        for (var line : lines) {
            var row = new LinkedHashMap<String, Object>();
            row.put("index", i++);
            row.put("product_id", line.productId());
            row.put("name", productNames.get(line.productId()));
            row.put("accepted_qty", line.delivered().subtract(line.damaged()));
            row.put("delivered_qty", line.delivered());
            row.put("damaged_qty", line.damaged());
            row.put("unit_cost", line.cost());
            row.put("supplier_lot", line.lot());
            row.put("expires_on", line.expires());
            rows.add(row);
        }
        return rows;
    }

    private void receiptLineDialog(
            List<InventoryService.ReceiptLine> lines,
            Integer index,
            TableView<Map<String, Object>> table) {
        var old = index == null ? null : lines.get(index);
        Form form = new Form("Dòng hàng nhập");
        form.reference(
                "product", "Sản phẩm", "products", old == null ? null : old.productId(), false);
        form.text("delivered", "Số thực giao", old == null ? "1" : format(old.delivered()));
        form.text("damaged", "Số hỏng", old == null ? "0" : format(old.damaged()));
        form.text("cost", "Đơn giá nhập (VND)", old == null ? "0" : format(old.cost()));
        form.text("lot", "Lô nhà cung cấp", old == null ? "" : old.lot());
        form.date("made", "Ngày sản xuất (tùy chọn)", old == null ? null : old.manufactured());
        form.date("expiry", "Hạn dùng (tùy chọn)", old == null ? null : old.expires());
        form.show(
                v -> {
                    var line =
                            new InventoryService.ReceiptLine(
                                    Long.parseLong(text(v, "product")),
                                    old == null ? decimal(v.get("delivered")) : old.planned(),
                                    decimal(v.get("delivered")),
                                    decimal(v.get("damaged")),
                                    decimal(v.get("cost")),
                                    text(v, "lot"),
                                    (LocalDate) v.get("made"),
                                    (LocalDate) v.get("expiry"));
                    if (index == null) {
                        lines.add(line);
                    } else {
                        lines.set(index, line);
                    }
                    replaceTable(table, receiptRows(lines));
                });
    }

    private void replaceTable(
            TableView<Map<String, Object>> target, List<Map<String, Object>> rows) {
        var fresh = table(rows);
        target.getColumns().setAll(fresh.getColumns());
        target.setItems(fresh.getItems());
    }

    private void inventoryPage() {
        var rows = inventory.inventory(session);
        VBox page =
                page(
                        "Tồn kho & lô hàng",
                        "Tồn kho được tính từ sổ biến động. Hàng hết hạn không được tính vào tồn"
                                + " bán được.");
        var table = table(rows);
        page.getChildren()
                .addAll(
                        wrap(
                                new HBox(
                                        10,
                                        search(table, rows),
                                        button("Mức tồn kho", "", () -> reportPage("stock")),
                                        button(
                                                "Kiểm kê lô",
                                                "primary",
                                                () -> countDialog(null, selected(table))),
                                        button(
                                                "Hỏng / hết hạn",
                                                "danger",
                                                () -> writeoffDialog(selected(table))),
                                        button(
                                                "Sửa thông tin lô",
                                                "",
                                                () -> batchDialog(selected(table))),
                                        button(
                                                "Xóa lô chưa dùng",
                                                "",
                                                () -> {
                                                    if (confirm("Xóa lô chưa có giao dịch?")) {
                                                        inventory.deleteBatch(
                                                                session,
                                                                id(selected(table), "batch_id"));
                                                        inventoryPage();
                                                    }
                                                }))),
                        table,
                        button("Xuất CSV", "", () -> export(table.getItems())));
    }

    private void batchDialog(Map<String, Object> batch) {
        Form form = new Form("Thông tin lô " + batch.get("batch_code"));
        form.text("lot", "Lô nhà cung cấp", text(batch, "supplier_lot"));
        form.date("made", "Ngày sản xuất", date(batch.get("manufactured_on")));
        form.date("expiry", "Hạn dùng", date(batch.get("expires_on")));
        form.show(
                v -> {
                    inventory.editBatch(
                            session,
                            id(batch, "batch_id"),
                            text(v, "lot"),
                            (LocalDate) v.get("made"),
                            (LocalDate) v.get("expiry"));
                    inventoryPage();
                });
    }

    private void writeoffDialog(Map<String, Object> batch) {
        Form form = new Form("Xử lý hàng · " + batch.get("batch_code"));
        form.text("quantity", "Số lượng xử lý", "1");
        form.choice(
                "reason", "Phân loại", new String[] {"DAMAGED", "BROKEN", "EXPIRED"}, "DAMAGED");
        form.text("note", "Lý do chi tiết", "");
        form.show(
                v -> {
                    inventory.writeoff(
                            session,
                            id(batch, "batch_id"),
                            decimal(v.get("quantity")),
                            text(v, "reason"),
                            text(v, "note"));
                    inventoryPage();
                });
    }

    private void countPage() {
        var rows = inventory.counts(session);
        VBox page =
                page(
                        "Kiểm kê kho",
                        "Tạo phiếu từ màn hình tồn kho. Phiếu lưu ảnh chụp tồn tại lúc tạo; nếu tồn"
                                + " đã đổi, phải kiểm đếm lại.");
        var table = table(rows);
        page.getChildren()
                .addAll(
                        wrap(
                                new HBox(
                                        10,
                                        search(table, rows),
                                        button(
                                                "Sửa nháp",
                                                "",
                                                () -> countDialog(selected(table), null)),
                                        button(
                                                "Xác nhận chênh lệch",
                                                "primary",
                                                () -> {
                                                    if (confirm(
                                                            "Xác nhận điều chỉnh tồn kho theo kết"
                                                                    + " quả kiểm kê?")) {
                                                        inventory.confirmCount(
                                                                session,
                                                                id(selected(table), "count_id"));
                                                        countPage();
                                                    }
                                                }),
                                        button(
                                                "Xóa nháp",
                                                "danger",
                                                () -> {
                                                    if (confirm("Xóa phiếu kiểm kê nháp?")) {
                                                        inventory.deleteCount(
                                                                session,
                                                                id(selected(table), "count_id"));
                                                        countPage();
                                                    }
                                                }))),
                        table);
    }

    private void countDialog(Map<String, Object> count, Map<String, Object> batch) {
        Form form = new Form("Phiếu kiểm kê");
        form.text(
                "actual",
                "Số đếm thực tế",
                count == null ? format(batch.get("stock")) : format(count.get("actual_qty")));
        form.text("reason", "Lý do chênh lệch", count == null ? "" : text(count, "reason"));
        form.show(
                v -> {
                    inventory.saveCount(
                            session,
                            count == null ? null : id(count, "count_id"),
                            id(count == null ? batch : count, "batch_id"),
                            decimal(v.get("actual")),
                            text(v, "reason"));
                    countPage();
                });
    }

    private void movementPage() {
        var rows = inventory.movements(session);
        VBox page =
                page(
                        "Lịch sử biến động tồn kho",
                        "Sổ phát sinh chỉ thêm mới, lưu nguồn phiếu và người thực hiện.");
        var table = table(rows);
        page.getChildren()
                .addAll(
                        search(table, rows),
                        table,
                        button("Xuất CSV", "", () -> export(table.getItems())));
    }

    private void reportPage(String kind) {
        reportPage(kind, null);
    }

    private void reportPage(String kind, Long selection) {
        String title =
                switch (kind) {
                    case "price" -> "Biến động giá";
                    case "best" -> "Sản phẩm bán chạy";
                    case "revenue" -> "Doanh thu ròng";
                    case "stock" -> "Mức tồn kho";
                    case "damage" -> "Chất lượng nhà cung cấp";
                    case "received" -> "Nhập hàng theo lô";
                    case "supplier" -> "Lịch sử nhận hàng";
                    case "expiry" -> "Cảnh báo hạn dùng";
                    default -> throw new IllegalArgumentException("Báo cáo không hợp lệ.");
                };
        selectRoute(title);
        String description =
                switch (kind) {
                    case "price" ->
                            "Giá đầu kỳ và các lần thay đổi theo thời điểm hiệu lực. Mỗi đường biểu"
                                    + " diễn một sản phẩm.";
                    case "best" ->
                            "Xếp hạng số lượng bán trừ số lượng trả đã xác nhận trong kỳ, theo cùng"
                                    + " đơn vị.";
                    case "stock" ->
                            "So sánh số lượng thực tế với số lượng còn bán được của từng lô.";
                    case "revenue" ->
                            "Doanh số hóa đơn hoàn tất trừ tiền hoàn theo ngày xác nhận trả hàng.";
                    case "damage" ->
                            "Tỷ lệ hỏng trên số lượng giao đã kiểm. Nhà cung cấp đạt khi tỷ lệ"
                                    + " không quá 5%.";
                    case "received" ->
                            "Số lượng nhận tốt trên phiếu đã xác nhận, theo lô nhập và đơn vị.";
                    case "supplier" ->
                            "Số phiếu đã xác nhận và giá trị hàng nhận tốt theo nhà cung cấp.";
                    default ->
                            "Các lô còn tồn được phân theo số ngày đến hạn. Hàng đã hết hạn có nhóm"
                                    + " riêng.";
                };
        VBox page = page(title, description);
        DatePicker from =
                new DatePicker(
                        kind.equals("expiry") ? LocalDate.now() : LocalDate.now().minusDays(29));
        DatePicker to = new DatePicker(LocalDate.now());
        ComboBox<Ref> product =
                reportReference("products", kind.equals("price") ? selection : null);
        ComboBox<Ref> supplier = new ComboBox<>();
        ComboBox<Ref> category = new ComboBox<>();
        ComboBox<Ref> unit = new ComboBox<>();
        ComboBox<Ref> batch = new ComboBox<>();
        TextField days = new TextField("30");
        TextField top = new TextField("10");
        ComboBox<String> interval =
                new ComboBox<>(FXCollections.observableArrayList("Ngày", "Tuần", "Tháng"));
        interval.setValue("Ngày");
        FlowPane filters = new FlowPane(12, 8);
        filters.setAlignment(javafx.geometry.Pos.BOTTOM_LEFT);
        filters.getStyleClass().add("filters");
        if (!kind.equals("stock")) {
            filterField(filters, kind.equals("expiry") ? "Ngày tham chiếu" : "Từ ngày", from);
            filterField(filters, "Đến ngày", to);
        }
        filterField(filters, "Sản phẩm", product);
        if (List.of("damage", "received", "supplier").contains(kind)) {
            supplier = reportReference("suppliers", selection);
            filterField(filters, "Nhà cung cấp", supplier);
        }
        if (List.of("best", "stock", "revenue").contains(kind)) {
            category = reportReference("categories", null);
            filterField(filters, "Danh mục", category);
        }
        if (List.of("stock", "received").contains(kind)) {
            batch = reportReference("batches", null);
            filterField(filters, "Lô nội bộ", batch);
        }
        if (!List.of("price", "revenue").contains(kind)) {
            unit = reportReference("units", null);
            filterField(filters, "Đơn vị", unit);
        }
        if (kind.equals("expiry")) {
            to.setDisable(true);
            Runnable endDate =
                    () -> {
                        try {
                            int horizon = Integer.parseInt(days.getText());
                            to.setValue(
                                    horizon < 0 || from.getValue() == null
                                            ? null
                                            : from.getValue().plusDays(horizon));
                        } catch (RuntimeException invalid) {
                            to.setValue(null);
                        }
                    };
            from.valueProperty().addListener((o, a, b) -> endDate.run());
            days.textProperty().addListener((o, a, b) -> endDate.run());
            endDate.run();
            filterField(filters, "Số ngày tới", days);
        }
        if (kind.equals("best")) {
            if (unit.getItems().size() > 1) unit.getSelectionModel().select(1);
            filterField(filters, "Số sản phẩm", top);
        }
        if (kind.equals("revenue")) filterField(filters, "Kỳ báo cáo", interval);
        var supplierBox = supplier;
        var categoryBox = category;
        var unitBox = unit;
        var batchBox = batch;
        VBox results = new VBox(8);
        VBox.setVgrow(results, Priority.ALWAYS);
        Button view =
                button(
                        "Xem báo cáo",
                        "primary",
                        () -> {
                            String period =
                                    switch (interval.getValue()) {
                                        case "Tháng" -> "MONTH";
                                        case "Tuần" -> "WEEK";
                                        default -> "DAY";
                                    };
                            var f =
                                    new ReportService.Filter(
                                            from.getValue(),
                                            to.getValue(),
                                            refId(product),
                                            refId(supplierBox),
                                            refId(unitBox),
                                            refId(categoryBox),
                                            Integer.parseInt(days.getText()),
                                            Integer.parseInt(top.getText()),
                                            refId(batchBox),
                                            period);
                            var rows = reports.report(session, kind, f);
                            var detail = table(rows);
                            for (var col : detail.getColumns()) {
                                if (col.getText().equals("Giá trị") && kind.equals("revenue"))
                                    col.setText("Doanh thu ròng (₫)");
                                if (col.getText().equals("Nhóm báo cáo") && kind.equals("revenue"))
                                    col.setText("Đầu kỳ");
                            }
                            String summary = rows.size() + " dòng kết quả";
                            if (kind.equals("revenue")) {
                                BigDecimal net =
                                        rows.stream()
                                                .map(r -> decimal(r.get("value")))
                                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                                summary =
                                        "Doanh thu ròng   "
                                                + java.text.NumberFormat.getInstance(
                                                                java.util.Locale.forLanguageTag(
                                                                        "vi-VN"))
                                                        .format(net)
                                                + " ₫";
                            }
                            Region space = new Region();
                            HBox.setHgrow(space, Priority.ALWAYS);
                            Button csv = button("Xuất CSV", "", () -> export(rows));
                            csv.setDisable(rows.isEmpty());
                            HBox heading =
                                    new HBox(12, label(summary, "section-title"), space, csv);
                            heading.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                            results.getChildren().setAll(heading);
                            if (rows.isEmpty()) {
                                results.getChildren().add(detail);
                            } else {
                                var chart = ReportChart.create(kind, rows, f.from());
                                SplitPane split = new SplitPane(chart, detail);
                                split.setOrientation(javafx.geometry.Orientation.VERTICAL);
                                split.setDividerPositions(.55);
                                VBox.setVgrow(split, Priority.ALWAYS);
                                results.getChildren().add(split);
                            }
                        });
        filters.getChildren().add(view);
        page.getChildren().addAll(filters, results);
        view.fire();
    }

    private void filterField(FlowPane filters, String name, javafx.scene.control.Control control) {
        control.setPrefWidth(control instanceof TextField ? 85 : 145);
        Label caption = label(name, "field-caption");
        caption.setLabelFor(control);
        filters.getChildren().add(new VBox(3, caption, control));
    }

    private ComboBox<Ref> reportReference(String table, Long selected) {
        ComboBox<Ref> box = new ComboBox<>();
        box.getItems().add(new Ref(0, "Tất cả"));
        for (var row : catalog.reportOptions(session, table)) {
            box.getItems().add(new Ref(id(row, "id"), text(row, "name")));
        }
        box.getSelectionModel().selectFirst();
        if (selected != null) {
            box.getItems().stream()
                    .filter(ref -> ref.id == selected)
                    .findFirst()
                    .ifPresent(box::setValue);
        }
        return box;
    }

    private Long refId(ComboBox<Ref> box) {
        return box.getValue() == null || box.getValue().id == 0 ? null : box.getValue().id;
    }

    private ComboBox<Ref> referenceBox(String table, Object value, boolean optional) {
        ComboBox<Ref> box = new ComboBox<>();
        box.setPrefWidth(190);
        if (optional) {
            box.getItems().add(new Ref(0, "Tất cả / chọn"));
        }
        for (var row : catalog.options(session, table)) {
            box.getItems().add(new Ref(id(row, "id"), text(row, "name")));
        }
        if (value != null) {
            long id = Long.parseLong(value.toString());
            box.getItems().stream().filter(r -> r.id == id).findFirst().ifPresent(box::setValue);
        } else if (!box.getItems().isEmpty()) {
            box.setValue(box.getItems().getFirst());
        }
        return box;
    }

    private record Ref(long id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }

    private final class Form {
        private final Dialog<Void> dialog = new Dialog<>();
        private final GridPane grid;
        private final Map<String, Node> controls = new LinkedHashMap<>();
        private int row = 0;

        Form(String title) {
            try {
                grid = javafx.fxml.FXMLLoader.load(getClass().getResource("/fxml/form_view.fxml"));
            } catch (java.io.IOException error) {
                throw new IllegalStateException(error);
            }

            dialog.initOwner(stage);
            dialog.setTitle(title);
            dialog.getDialogPane()
                    .getStylesheets()
                    .add(getClass().getResource("/css/main_style.css").toExternalForm());
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            grid.setHgap(16);
            grid.setVgap(12);
            grid.setPadding(new Insets(18));
            ScrollPane scroll = new ScrollPane(grid);
            scroll.setFitToWidth(true);
            scroll.setPrefViewportWidth(660);
            scroll.setMaxHeight(610);
            dialog.getDialogPane().setContent(scroll);
        }

        void addNode(String label, Node node) {
            grid.add(new Label(label), 0, row);
            grid.add(node, 1, row++);
            GridPane.setHgrow(node, Priority.ALWAYS);
        }

        void text(String key, String title, String value) {
            TextField field = new TextField(value);
            controls.put(key, field);
            addNode(title, field);
        }

        void password(String key, String title) {
            PasswordField field = new PasswordField();
            controls.put(key, field);
            addNode(title, field);
        }

        void choice(String key, String title, String[] choices, String value) {
            ComboBox<String> box = new ComboBox<>(FXCollections.observableArrayList(choices));
            box.setValue(value == null ? choices[0] : value);
            controls.put(key, box);
            addNode(title, box);
        }

        void reference(String key, String title, String table, Object value, boolean optional) {
            var box = referenceBox(table, value, optional);
            controls.put(key, box);
            addNode(title, box);
        }

        void date(String key, String title, LocalDate value) {
            DatePicker picker = new DatePicker(value);
            controls.put(key, picker);
            addNode(title, picker);
        }

        void show(Consumer<Map<String, Object>> save) {
            Button ok = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
            ok.setText("Lưu");
            ok.getStyleClass().add("primary");
            ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Hủy");
            ok.addEventFilter(
                    javafx.event.ActionEvent.ACTION,
                    event -> {
                        event.consume();
                        try {
                            Map<String, Object> values = new LinkedHashMap<>();
                            for (var control : controls.entrySet()) {
                                Node node = control.getValue();
                                Object value =
                                        node instanceof TextField field
                                                ? field.getText()
                                                : node instanceof DatePicker picker
                                                        ? picker.getValue()
                                                        : ((ComboBox<?>) node).getValue();
                                if (value instanceof Ref ref) {
                                    value = ref.id;
                                }
                                values.put(control.getKey(), value);
                            }
                            save.accept(values);
                            dialog.close();
                        } catch (Exception failure) {
                            error(failure);
                        }
                    });
            dialog.showAndWait();
        }
    }

    private void reason(String title, Consumer<String> work) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setHeaderText(title);
        dialog.showAndWait().ifPresent(v -> safe(() -> work.accept(v)));
    }

    private VBox wrap(HBox box) {
        var items = new ArrayList<>(box.getChildren());
        box.getChildren().clear();
        VBox toolbar = new VBox(7);
        toolbar.getStyleClass().add("toolbar");
        if (!items.isEmpty() && items.getFirst() instanceof VBox searchBox) {
            items.removeFirst();
            toolbar.getChildren().add(searchBox);
        }
        FlowPane actions = new FlowPane(8, 6);
        actions.getChildren().addAll(items);
        toolbar.getChildren().add(actions);
        return toolbar;
    }

    private Button button(String text, String style, Runnable action) {
        Button button = new Button(text);
        if (!style.isEmpty()) {
            button.getStyleClass().add(style);
        }
        button.setOnAction(e -> safe(action));
        return button;
    }

    private Label label(String text, String style) {
        Label label = new Label(text);
        label.setWrapText(true);
        if (!style.isEmpty()) {
            label.getStyleClass().add(style);
        }
        return label;
    }

    private void safe(Runnable action) {
        try {
            action.run();
        } catch (Exception failure) {
            error(failure);
        }
    }

    private void error(Exception failure) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(stage);
        alert.setHeaderText("Không thể thực hiện");
        alert.setContentText(
                failure.getMessage() == null ? failure.toString() : failure.getMessage());
        alert.showAndWait();
    }

    private void info(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.initOwner(stage);
        alert.setHeaderText("NOVA Smart");
        alert.showAndWait();
    }

    private boolean confirm(String message) {
        Alert alert =
                new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO);
        alert.initOwner(stage);
        alert.setHeaderText("Xác nhận thao tác");
        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    private LocalDate date(Object value) {
        return value == null ? null : LocalDate.parse(value.toString().substring(0, 10));
    }

    private void export(List<Map<String, Object>> rows) {
        check(!rows.isEmpty(), "Không có dữ liệu để xuất.");
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName("nova-" + LocalDate.now() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV UTF-8", "*.csv"));
        var file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }
        StringBuilder output = new StringBuilder("\ufeff");
        var columns = rows.stream().flatMap(row -> row.keySet().stream()).distinct().toList();
        output.append(csv(columns)).append('\n');
        for (var row : rows) {
            output.append(csv(columns.stream().map(row::get).toList())).append('\n');
        }
        try {
            Files.writeString(file.toPath(), output, StandardCharsets.UTF_8);
            info("Đã xuất báo cáo.");
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private String csv(List<?> values) {
        return String.join(
                ",",
                values.stream()
                        .map(
                                v -> {
                                    String s = format(v);
                                    if (s.startsWith("=")
                                            || s.startsWith("+")
                                            || s.startsWith("-")
                                            || s.startsWith("@")) {
                                        s = "'" + s;
                                    }
                                    return "\"" + s.replace("\"", "\"\"") + "\"";
                                })
                        .toList());
    }

    private void print(String title, Map<String, Object> header, List<Map<String, Object>> rows) {
        PrinterJob job = PrinterJob.createPrinterJob();
        check(job != null, "Không tìm thấy máy in. Hãy cài máy in hoặc máy in PDF.");
        if (!job.showPrintDialog(stage)) {
            return;
        }
        double width = job.getJobSettings().getPageLayout().getPrintableWidth();
        double height = job.getJobSettings().getPageLayout().getPrintableHeight();
        StringBuilder text = new StringBuilder(title + "\nNOVA Retail Store\n\n");
        for (var entry : header.entrySet()) {
            if (!entry.getKey().endsWith("_id")) {
                text.append(labels.getOrDefault(entry.getKey(), entry.getKey()))
                        .append(": ")
                        .append(format(entry.getValue()))
                        .append('\n');
            }
        }
        if (!rows.isEmpty()) text.append("\nCHI TIẾT\n");
        for (var row : rows) {
            text.append(row.getOrDefault("name", ""))
                    .append(" | SL ")
                    .append(format(row.get("quantity")))
                    .append(" | Đơn giá ")
                    .append(format(row.get("unit_price")))
                    .append(" | Giảm ")
                    .append(format(row.get("discount_amount")))
                    .append(" | Thành tiền ")
                    .append(format(row.get("net_amount")))
                    .append('\n');
        }
        String[] lines = text.toString().split("\n");
        int perPage = Math.max(10, (int) (height / 22) - 3);
        boolean ok = true;
        for (int offset = 0; offset < lines.length; offset += perPage) {
            VBox paper = new VBox(5);
            paper.setPadding(new Insets(12));
            paper.setPrefWidth(width);
            for (int i = offset; i < Math.min(lines.length, offset + perPage); i++) {
                Label line = new Label(lines[i]);
                line.setWrapText(true);
                line.setMaxWidth(width - 24);
                paper.getChildren().add(line);
            }
            ok &= job.printPage(paper);
            if (!ok) {
                break;
            }
        }
        if (ok) {
            job.endJob();
        } else {
            job.cancelJob();
            throw new IllegalStateException("In không thành công.");
        }
    }
}
