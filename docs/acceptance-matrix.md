# Đối chiếu NOVA Smart 1.1.0

Phạm vi theo tài liệu NOVA_SMART_Full_Project_English. Form 2A mô tả 16 ca sử dụng, Form 2B có 20 tiêu chí và Form 5 mô tả 26 màn hình. Bảng dưới đây chỉ ra nơi nhóm có thể thử từng yêu cầu.

| Ca sử dụng | Vai trò | Tiêu chí | Thao tác đối chiếu |
|---|---|---|---|
| UC01 Đăng nhập | Cả bốn | 1 | Đăng nhập đúng vai trò. Thử tài khoản khóa và xem lịch sử lần đăng nhập trong CSDL. |
| UC02 Đăng xuất | Cả bốn | 20 | Đăng xuất, kiểm tra màn hình đăng nhập và việc từ chối phiên cũ. |
| UC03 Tài khoản | Quản trị | 2 | Tạo, gán vai trò, khóa, mở lại và đặt lại mật khẩu. Bảo vệ quản trị viên cuối cùng. |
| UC04 Danh mục và đơn vị | Quản trị | 3 | Thử đơn vị nguyên và thập phân, xóa bản ghi chưa dùng, ngừng bản ghi có tham chiếu. |
| UC05 Sản phẩm và giá | Quản trị | 4, 5 | Thử mã sản phẩm và mã vạch trùng, đổi giá có thời điểm hiệu lực, đối chiếu hóa đơn cũ. |
| UC06 Biến động giá | Quản trị | 5 | Chọn sản phẩm từ bảng sản phẩm để xem lịch sử. Chọn tất cả để xem các đường giá riêng. |
| UC07 Nhà cung cấp | Kho | 6 | Sửa thông tin liên hệ, ngừng nhà cung cấp rồi tra lịch sử nhập. |
| UC08 Phiếu nhập | Kho | 7 | Nhập số giao và số hỏng. Lưu nháp rồi xác nhận và đối chiếu số nhận tốt. |
| UC09 Phân tích nhập | Kho | 8, 9, 10 | Kiểm tra tỷ lệ hỏng 5%, lượng nhận theo lô, số phiếu và giá trị nhập theo nhà cung cấp. |
| UC10 Tồn và kiểm kê | Kho | 11, 12 | Kiểm kê theo lô, so sánh số đếm với ảnh chụp và truy vết điều chỉnh trong sổ kho. |
| UC11 Lô và hạn dùng | Kho | 11, 13 | Kiểm tra ngày sản xuất, hạn dùng, ghi giảm hàng hỏng và giới hạn lượng còn tồn. |
| UC12 Phân tích kho | Kho | 14 | So sánh tồn thực tế và tồn bán được. Tách đơn vị, tách hàng đã hết hạn khỏi các nhóm sắp hết hạn. |
| UC13 Bán hàng và hóa đơn | Bán hàng | 15, 16 | Tạo giỏ, thanh toán, in, hủy hợp lệ và đối chiếu giá, chiết khấu, tồn kho. |
| UC14 Trả hàng | Bán hàng | 17 | Chọn dòng hóa đơn, lập phiếu trả, xác nhận hoàn theo giá thực trả và kiểm tra điều kiện nhập lại. |
| UC15 Khuyến mãi | Quản lý bán hàng | 18 | Thiết lập sản phẩm, mức giảm, kỳ áp dụng, lượng tối thiểu. Kiểm tra mua dưới và trên ngưỡng. |
| UC16 Báo cáo bán hàng | Quản lý bán hàng | 19 | Xếp hạng số bán ròng theo đơn vị. Xem doanh thu ròng theo kỳ, thử cả phiếu trả khác kỳ và hóa đơn hủy. |

## Đối soát xuyên suốt

Trong WorkflowTest, kịch bản teamScenarioReconcilesReceiptsSalesReturnsAndReports tạo sản phẩm 20.000 đồng, nhận 20 đơn vị có 2 hỏng, bán 3 với mức giảm 10% rồi nhận lại 1 đơn vị còn bán được. Kết quả cần khớp ở cả kho, hóa đơn và báo cáo là tồn 16, hóa đơn 54.000 đồng, hoàn 18.000 đồng, bán ròng 2 đơn vị và doanh thu ròng 36.000 đồng.

## Dữ liệu phiên bản trước

Ứng dụng thêm cột effective_at vào bảng price_history nếu cần. Với bản ghi cũ, changed_at là thời điểm hiệu lực. Màn hình để trống thời điểm ghi nhận khi dữ liệu cũ thiếu thông tin này. Khi nâng cấp MySQL, tài khoản thực hiện lần mở đầu tiên cần quyền ALTER trên bảng price_history hoặc người quản trị có thể thêm cột effective_at TIMESTAMP(3) NULL trước. Các tài khoản bị khóa từ bản trước tiếp tục dùng mã lưu trữ LOCKED. Sản phẩm mới bắt buộc có mã vạch. Khi sửa sản phẩm cũ thiếu mã vạch, nhập mã trước khi lưu.

## Phạm vi kiểm tra

Các tệp trong docs/test-results ghi kết quả thực thi trên dữ liệu thử. UiSmokeTest mở 26 màn hình qua đăng nhập và thanh điều hướng ở kích thước 1366 × 708. Nghiệm thu tại cửa hàng còn gồm cài và chạy trên Windows, in chứng từ và thử với máy quét thực.
