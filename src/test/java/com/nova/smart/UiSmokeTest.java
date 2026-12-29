package com.nova.smart;

import static org.junit.jupiter.api.Assertions.*;

import com.nova.smart.config.Database;
import com.nova.smart.controller.MainController;
import com.nova.smart.service.AuthService;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

/** Opt-in JavaFX component smoke test; requires a graphical desktop. */
@EnabledIfSystemProperty(named = "nova.ui.smoke", matches = "true")
class UiSmokeTest {
    @Test
    void buildsEveryRoleScreenAndCapturesLayouts() throws Exception {
        CompletableFuture<Void> completed = new CompletableFuture<>();
        Platform.startup(() -> {});
        Platform.runLater(
                () -> {
                    try {
                        Database database =
                                new Database(
                                        "jdbc:h2:mem:ui;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
                        database.initialize();
                        FXMLLoader loader =
                                new FXMLLoader(App.class.getResource("/fxml/main_view.fxml"));
                        Parent view = loader.load();
                        MainController controller = loader.getController();
                        Stage stage = new Stage();
                        Scene scene = new Scene(view, 1366, 708);
                        scene.getStylesheets()
                                .add(App.class.getResource("/css/main_style.css").toExternalForm());
                        stage.setScene(scene);
                        controller.initializeApplication(database, stage);
                        stage.show();
                        capture(view, "login");
                        var staff = new AuthService(database).login("sales", "Nova@12345");
                        var sales = new com.nova.smart.service.SalesService(database);
                        long invoice =
                                sales.checkout(
                                        staff,
                                        java.util.List.of(
                                                new com.nova.smart.model.CartItem(
                                                        1, new java.math.BigDecimal("3")),
                                                new com.nova.smart.model.CartItem(
                                                        3, new java.math.BigDecimal("4"))),
                                        "CASH",
                                        new java.math.BigDecimal("200000"));
                        sales.saveReturn(
                                staff,
                                null,
                                com.nova.smart.util.Rules.id(
                                        sales.invoiceLines(staff, invoice).getFirst(),
                                        "invoice_line_id"),
                                java.math.BigDecimal.ONE,
                                "Đổi ý",
                                "SELLABLE");
                        var cartField = MainController.class.getDeclaredField("cart");
                        cartField.setAccessible(true);
                        @SuppressWarnings("unchecked")
                        var cart =
                                (java.util.List<com.nova.smart.model.CartItem>)
                                        cartField.get(controller);
                        String[][] pages = {
                            {
                                "admin",
                                "Sản phẩm",
                                "Danh mục",
                                "Đơn vị tính",
                                "Tài khoản & phân quyền",
                                "Biến động giá"
                            },
                            {"sales", "Bán hàng tại quầy", "Hóa đơn", "Trả hàng & hoàn tiền"},
                            {
                                "inventory",
                                "Tồn kho & lô hàng",
                                "Phiếu nhập hàng",
                                "Nhà cung cấp",
                                "Kiểm kê kho",
                                "Lịch sử biến động",
                                "Chất lượng nhà cung cấp",
                                "Nhập hàng theo lô",
                                "Lịch sử nhận hàng",
                                "Mức tồn kho",
                                "Cảnh báo hạn dùng"
                            },
                            {
                                "manager",
                                "Chương trình khuyến mãi",
                                "Sản phẩm bán chạy",
                                "Doanh thu ròng"
                            }
                        };
                        for (String[] role : pages) {
                            ((javafx.scene.control.TextField) view.lookup("#txtUsername"))
                                    .setText(role[0]);
                            ((javafx.scene.control.PasswordField) view.lookup("#pwdPassword"))
                                    .setText("Nova@12345");
                            ((javafx.scene.control.Button) view.lookup("#btnLogin")).fire();
                            if (role[0].equals("sales")) {
                                cart.add(
                                        new com.nova.smart.model.CartItem(
                                                1, new java.math.BigDecimal("2")));
                                cart.add(
                                        new com.nova.smart.model.CartItem(
                                                3, java.math.BigDecimal.ONE));
                            }
                            capture(view, role[0] + "-overview");
                            for (int i = 1; i < role.length; i++) {
                                navButton(view, role[i]).fire();
                                assertTrue(
                                        navButton(view, role[i])
                                                .getStyleClass()
                                                .contains("active"));
                                capture(view, role[0] + "-" + i);
                                if (role[i].equals("Doanh thu ròng")
                                        || role[i].equals("Mức tồn kho")) {
                                    assertNotNull(view.lookup(".chart"));
                                    assertFalse(
                                            ((javafx.scene.control.TableView<?>)
                                                            view.lookup(".table-view"))
                                                    .getItems()
                                                    .isEmpty());
                                }
                            }
                            navButton(view, "Đăng xuất").fire();
                            assertNotNull(view.lookup("#btnLogin"));
                        }
                        stage.close();
                        completed.complete(null);
                    } catch (Throwable failure) {
                        completed.completeExceptionally(failure);
                    } finally {
                        Platform.exit();
                    }
                });
        completed.get(90, TimeUnit.SECONDS);
    }

    private javafx.scene.control.Button navButton(Parent view, String title) {
        return view.lookupAll(".sidebar .button").stream()
                .map(javafx.scene.control.Button.class::cast)
                .filter(button -> button.getText().equals(title))
                .findFirst()
                .orElseThrow();
    }

    private void capture(Parent view, String name) throws Exception {
        view.applyCss();
        view.layout();
        WritableImage image = view.snapshot(null, null);
        BufferedImage png =
                new BufferedImage(
                        (int) image.getWidth(),
                        (int) image.getHeight(),
                        BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < png.getHeight(); y++) {
            for (int x = 0; x < png.getWidth(); x++) {
                png.setRGB(x, y, image.getPixelReader().getArgb(x, y));
            }
        }
        Path folder = Path.of(System.getProperty("nova.ui.output", "target/ui-smoke"));
        Files.createDirectories(folder);
        ImageIO.write(png, "png", folder.resolve(name + ".png").toFile());
    }
}
