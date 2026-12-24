# Lộ trình phát triển

Kế hoạch đưa project từ mức hiện tại lên gần với một app quản lý nhân sự thực tế.
Lập ngày 2026-12-24, dựa trên việc đọc code (chưa chạy app).

**Cách dùng:** làm lần lượt từ trên xuống, mỗi mục là một nhánh hoặc một commit riêng. Xong mục nào thì đánh dấu `[x]` và ghi lại quyết định quan trọng ở cuối file. Phần "Hướng làm" là đề xuất, có thể đổi khi bắt tay vào làm.

## Hiện trạng

Bốn giai đoạn đã xong, phát hành ở bản 1.0.0. Đã chạy trọn luồng: hồ sơ nhân viên → nhập chấm công từ máy chấm công hoặc Excel → tính lương → nhân viên tự xem lương.

- Đăng nhập bằng session, 3 vai trò `ADMIN` / `HR` / `EMPLOYEE`, quyền khai báo trong `SecurityConfig`.
- Database quản lý bằng Flyway (`backend/src/main/resources/db/migration`), mới nhất là V22.
- Frontend là React, đã vào `main`.

## Giai đoạn 0: Dọn dẹp

- [x] Kiểm tra và commit phần frontend React.
- [x] Cập nhật `CLAUDE.md`. Bản hiện tại còn ghi frontend không dùng framework, app chưa có đăng nhập và schema nằm ở `QuanLyNhanVien.sql`; cả ba đều đã cũ.
- [x] Bổ sung vào bảng API của `README.md` các nhóm `/auth`, `/accounts`, `/me`.

## Giai đoạn 1: Sửa lỗi nền tảng

### 1.1 Cho nghỉ việc thay vì xóa

- [x] **Vấn đề:** xóa nhân viên làm mất luôn lịch sử chấm công và lương, do `ON DELETE CASCADE` trong V1.
- **Hướng làm:** thêm trạng thái (thử việc, chính thức, đã nghỉ) và ngày nghỉ việc vào `employees`. Nút "Xóa" trên giao diện đổi thành "Cho nghỉ việc". Chỉ cho xóa hẳn khi nhân viên chưa có chấm công và lương.
- **Lưu ý:**
  - Khóa tài khoản `EMPLOYEE` khi người đó nghỉ việc.
  - Bảng chấm công và lương lấy tên từ `/employees`, nên vẫn phải trả về cả người đã nghỉ.
  - Trang Tổng quan không được báo thiếu chấm công của người đã nghỉ.
  - Test `deletingAnEmployeeRemovesOnlyTheirEmployeeAccount` cần sửa theo.
- **Xong khi:** cho nghỉ việc một người mà bảng lương các tháng cũ vẫn còn đủ tên và số tiền.

### 1.2 Lịch sử lương cơ bản

- [x] **Vấn đề:** tính lại lương tháng cũ sẽ dùng lương cơ bản hiện tại, nên ra số sai.
- **Hướng làm:** thêm bảng lưu mức lương theo ngày bắt đầu áp dụng. `SalaryService` lấy mức lương có hiệu lực trong tháng đang tính.
- **Lưu ý:** mức lương trước đây chỉ còn dấu vết trong `salary_monthly.base_salary`. Cần quyết định cách tính khi đổi lương giữa tháng.
- **Xong khi:** tăng lương từ tháng 12 rồi tính lại tháng 11, kết quả tháng 11 không đổi.

### 1.3 Chốt bảng lương

- [x] **Vấn đề:** bảng lương đã trả vẫn có thể bị tính lại hoặc ghi đè.
- **Hướng làm:** lưu trạng thái của từng tháng (nháp, đã chốt), kèm người chốt và thời điểm. Tháng đã chốt thì chặn cả tính lương lẫn tải lại chấm công. Chỉ `ADMIN` được mở lại.
- **Xong khi:** backend từ chối cả hai thao tác trên tháng đã chốt, có test.

### 1.4 Chặn chấm công trùng ngày

- [x] **Vấn đề:** file Excel có hai dòng cùng nhân viên, cùng ngày thì bị cộng hai lần.
- **Hướng làm:** kiểm tra trong `AttendanceService.processAttendance`, báo rõ nhân viên và ngày bị trùng. Tiện thể chặn giờ tăng ca âm.
- **Xong khi:** file trùng bị từ chối và dữ liệu cũ của tháng giữ nguyên, có test.

### 1.5 Phòng ban

- [x] Thêm bảng phòng ban, gắn nhân viên với phòng ban và trưởng phòng.
- [x] Trang quản lý phòng ban, lọc nhân viên theo phòng ban.

Quan hệ trưởng phòng là điều kiện để duyệt đơn ở giai đoạn 2.

## Giai đoạn 2: Nghỉ phép có duyệt đơn

- [x] **2.1 Chấm công theo ngày:** lưu từng ngày thay vì chỉ lưu tổng tháng, tổng tháng tính từ dữ liệu ngày. Tháng cũ chỉ có số tổng, phải giữ lại được.
- [x] **2.2 Ngày lễ:** danh sách ngày nghỉ lễ theo năm.
- [x] **2.3 Vai trò quản lý:** chỉ xem và duyệt đơn của người trong phòng mình. Kiểm tra ở backend, không chỉ ẩn trên giao diện. Phần duyệt đơn làm cùng 2.4, dùng `TeamAccessService.requireManagedEmployee`.
- [x] **2.4 Đơn nghỉ phép:** nhân viên gửi → quản lý duyệt hoặc từ chối kèm lý do → đơn được duyệt tự vào chấm công.
- [x] **2.5 Số phép còn lại:** cấp theo năm, trừ khi đơn được duyệt.
  - Làm tiếp: nghỉ nửa ngày (số ngày công đang là số nguyên), nghỉ không lương và nghỉ việc riêng có lương, chuyển phép sang năm sau.
- [x] **2.6 Đơn tăng ca:** cùng quy trình với đơn nghỉ phép. Chỉ trả giờ được duyệt và thực sự có làm.
- [x] **2.7 Nhập từ máy chấm công:** đọc các lần chấm, ghép với giờ làm việc thành ngày công, nhân sự chỉ xử lý ngày bất thường. File Excel đã tổng hợp vẫn dùng được.
  - Làm tiếp: nghỉ nửa ngày, ca đêm, nhập nhanh cả tháng cho người không dùng máy chấm công.

**Đã quyết định:** khi file chấm công mâu thuẫn với đơn đã duyệt, xem nhật ký bên dưới.

## Giai đoạn 3: Tính lương sát thực tế

> Các con số dưới đây ghi theo hiểu biết lúc lập kế hoạch. **Phải tra lại văn bản hiện hành trước khi viết code.**

- [x] **3.1 Đưa hằng số ra cấu hình:** 26 ngày công, đơn giá tăng ca và phụ cấp đang viết cứng trong `SalaryService`. Lưu theo thời gian hiệu lực để tính lại tháng cũ vẫn đúng.
- [x] **3.2 Tăng ca theo hệ số:** ít nhất 150% ngày thường, 200% ngày nghỉ hằng tuần và ngày nghỉ bù, 300% ngày lễ. Đi làm ngày nghỉ trong tuần có giờ tăng ca thì chỉ trả theo giờ.
- [x] **3.3 Bỏ khoản phạt nghỉ không phép:** ngày đó vốn đã không được trả lương, và Bộ luật Lao động cấm phạt tiền thay cho kỷ luật lao động.
- [x] **3.4 Bảo hiểm bắt buộc:** người lao động đóng 10,5% (BHXH 8%, BHYT 1,5%, BHTN 1%), có mức trần.
  - Phần công ty đóng (bảo hiểm 21,5%, kinh phí công đoàn 2%) lưu ở `employer_costs`.
  - Làm tiếp: đánh dấu người được miễn đóng (như người đã nghỉ hưu).
- [x] **3.5 Thuế TNCN:** biểu lũy tiến, giảm trừ bản thân và người phụ thuộc. Hợp đồng thử việc hoặc dưới 3 tháng khấu trừ 10%.
  - Làm tiếp: thuế của giờ tăng ca vượt mức luật cho phép, bản cam kết không khấu trừ 10%, quyết toán cuối năm.
- [x] **3.6 Phụ cấp, thưởng, khấu trừ:** lưu thành từng dòng của bảng lương (`salary_lines`), khai theo tháng cho từng người (`pay_items`).
  - [x] Nhập một khoản cho nhiều người cùng lúc, như thưởng Tết: bằng nhau, theo phần trăm lương cơ bản, hoặc sửa riêng từng người.
- [x] **3.7 Đổi kiểu tiền:** dùng `BigDecimal` thay cho `Double`.
- [x] **3.8 Xuất dữ liệu:** phiếu lương PDF cho nhân viên, bảng lương Excel cho HR.

**Xong khi:** có test với vài hồ sơ mẫu đã tính tay (lương thấp, lương vượt trần bảo hiểm, có người phụ thuộc, có tăng ca ngày lễ).

## Giai đoạn 4: Hoàn thiện

- [x] Hợp đồng lao động: loại, thời hạn, nhắc sắp hết hạn.
- [x] Hồ sơ đầy đủ hơn: email, CCCD, tài khoản ngân hàng, mã số thuế, người phụ thuộc. Người phụ thuộc cần có trước khi làm 3.5.
- [x] Nhật ký thao tác: ai sửa lương, chốt lương, đổi quyền, vào lúc nào.
- [x] Quên mật khẩu và thông báo qua email: link đặt lại dùng một lần trong 30 phút; báo khi đơn được duyệt, bị từ chối hoặc bị hủy, và khi có phiếu lương.
  - Làm tiếp: gửi thư xác nhận khi đổi email, báo cho người duyệt khi có đơn mới, chọn loại thông báo muốn nhận.
- [x] Nhân viên gửi yêu cầu sửa thông tin cá nhân, nhân sự duyệt thì hồ sơ mới đổi.

## Chưa làm

Tuyển dụng, KPI, đào tạo, quản lý tài sản, chấm công GPS hoặc khuôn mặt. Chỉ xem lại khi bốn giai đoạn trên đã xong.

## Lưu ý kỹ thuật

- **Migration:** không sửa file đã chạy, luôn thêm file mới (tiếp theo là V23). Test chạy cùng migration trên H2, nên SQL phải hợp lệ ở cả PostgreSQL lẫn H2. Các khóa ngoại trong V1 không đặt tên, nên tên tự sinh khác nhau giữa hai database; cẩn thận khi cần gỡ chúng ở mục 1.1.
- **Đường dẫn API mới:** khai báo quyền trong `SecurityConfig` (mặc định bị chặn), rồi thêm vào proxy ở `frontend/vite.config.js` và `frontend/nginx.conf`.
- **Trang mới:** thêm một dòng vào nhóm phù hợp của `MENU` trong `frontend/src/App.jsx`.
- Giao diện, thông báo lỗi và comment viết bằng tiếng Việt.

## Nhật ký quyết định

Ghi theo dạng `YYYY-MM-DD: quyết định, lý do`.

- 2026-12-24: Ngày làm việc cuối cùng không được ở tương lai, vì cho nghỉ việc sẽ khóa tài khoản ngay lập tức.
- 2026-12-24: Cho nghỉ việc chỉ tự khóa tài khoản `EMPLOYEE`. Tài khoản `ADMIN` và `HR` do quản trị viên tự khóa, để không vô tình khóa mất người quản trị cuối cùng.
- 2026-12-24: Lương cơ bản đổi theo tháng, không theo ngày. Hệ thống chưa lưu công từng ngày nên không chia được lương khi đổi giữa tháng; xem lại sau khi làm 2.1.
- 2026-12-24: Migration V5 dựng lại lịch sử lương từ các bảng lương đã tính. Mức hiện tại nếu khác lần trả gần nhất thì áp dụng từ tháng kế tiếp.
- 2026-12-24: `HR` được chốt lương, chỉ `ADMIN` được mở lại. Bảng lương đã cũ so với chấm công hoặc lương cơ bản thì không cho chốt.
- 2026-12-24: Trưởng phòng không bắt buộc thuộc phòng mình quản lý, để một người kiêm được nhiều phòng. Người nghỉ việc tự mất chức trưởng phòng.
- 2026-12-24: Giữ `ON DELETE CASCADE` trong V1 vì khóa ngoại không có tên. `EmployeeService.deleteEmployee` chặn xóa khi còn chấm công hoặc lương.
- 2026-12-24: Giữ bảng tổng tháng bên cạnh bảng chấm công từng ngày. Tháng cũ chỉ có số tổng, và bảng lương tiếp tục đọc số tổng nên không phải đổi.
- 2026-12-24: Project dùng để xin việc nhưng phải sát thực tế, nên làm đơn nghỉ phép (giai đoạn 2) trước phần tính lương (giai đoạn 3).
- 2026-12-24: Ngày lễ thuộc tháng đã chốt lương thì không thêm, sửa, xóa được, vì sẽ dùng để tính hệ số tăng ca. Chỉ chép tự động các ngày cố định theo dương lịch: 1/1, 30/4, 1/5, 2/9, 24/11 (từ năm 2026, Nghị quyết 28/2026/QH16) và 27/7 (từ năm 2027, Luật 52/2026/QH16). Ngày mới phải nhập tay ở năm đầu tiên. Ngày âm lịch và ngày nghỉ thứ hai của Quốc khánh luôn phải tự nhập.
- 2026-12-24: Cấu hình lương đổi theo trọn tháng như lương cơ bản, chỉ `ADMIN` sửa, `HR` xem. Mức đầu tiên không xóa được. Không đổi được mức của tháng đã chốt.
- 2026-12-24: Phiếu lương tính phụ cấp đi lại bằng phép trừ, vì khoản này chưa có cột riêng.
- 2026-12-24: Hợp đồng chỉ chặn trong code mức 36 tháng và 180 ngày thử việc. Số lần ký và các mức thử việc khác tùy trường hợp nên không chặn.
- 2026-12-24: Còn hợp đồng thì không xóa được nhân viên. Cho nghỉ việc không tự ghi ngày chấm dứt hợp đồng. Người còn làm mà hợp đồng đã chấm dứt và chưa ký mới vẫn được nhắc.
- 2026-12-24: Giấy tờ để ở bảng riêng `employee_profiles`, không trả về trong `/employees`. PUT hồ sơ thay toàn bộ. Nhân viên chỉ xem được 4 số cuối.
- 2026-12-24: Người không có lần chấm nào trong file thì không ghi gì, chỉ liệt kê. Họ có thể không dùng máy, và tính vắng sẽ trừ tiền của họ.
- 2026-12-24: File của máy có thể gồm nhiều tháng, chỉ lấy tháng đang chọn. Ngày lễ không chấm công được ghi là nghỉ có phép, trong khoảng từ lần chấm đầu đến lần chấm cuối của tháng và các ngày lễ liền kề khoảng đó; ngày lễ ở xa hơn được nhắc khi xem trước.
- 2026-12-24: Đi muộn, về sớm chỉ ghi lại để xem, không trừ lương. Về muộn từ 30 phút thì hỏi nhân sự, vì tăng ca chỉ được trả khi đã duyệt.
- 2026-12-24: Nhập lại từ máy không ghi đè ngày đã sửa tay. Ngày đã xác nhận mà giờ chấm không đổi thì không hỏi lại.
- 2026-12-24: Chỉ có một lần chấm thì coi là giờ vào hoặc giờ ra tùy nó gần giờ nào hơn, để người quên chấm vào không bị ghi muộn cả ngày.
- 2026-12-24: Còn ngày cần kiểm tra thì không cho chốt lương. Tháng chỉ có số tổng thì không sửa từng ngày và không nhập từ máy, vì số tổng cũ sẽ mất.
- 2026-12-24: Trưởng phòng không phải một `Role`. Quyền đi theo `departments.manager_id` và đọc từ database ở mỗi request, nên đổi trưởng phòng là có hiệu lực ngay. Người ngoài phòng và người không tồn tại báo cùng một lỗi 404.
- 2026-12-24: Trưởng phòng xem được chấm công của phòng, kể cả của người đã nghỉ, nhưng không xem được lương, giấy tờ, hợp đồng và số điện thoại. Chưa lưu lịch sử phòng ban, nên trưởng phòng mới thấy cả chấm công cũ của người chuyển đến.
- 2026-12-24: Nhật ký thao tác ghi trong cùng transaction với thao tác, không có khóa ngoại và không sửa, xóa được qua API. Chưa ghi ngày lễ (thêm khi làm 3.2), người phụ thuộc (3.5) và việc chuyển phòng ban.
- 2026-12-24: File chấm công ghi vắng hoặc không có dữ liệu thì theo đơn đã duyệt. File ghi có đi làm thì ngày đó cần kiểm tra; nhân sự xác nhận có đi làm thì ngày phép được trả lại.
- 2026-12-24: File Excel ghi nghỉ có phép mà không có đơn thì phải xác nhận trước khi chốt lương. Xác nhận xong vẫn được trả lương nhưng không trừ phép năm, vì có thể là nghỉ việc riêng có lương.
- 2026-12-24: Trưởng phòng duyệt đơn của phòng mình, `HR` và `ADMIN` duyệt được đơn của mọi người, không ai tự duyệt đơn của mình. Nhân viên tự rút đơn đã duyệt khi chưa đến ngày nghỉ, sau đó phải nhờ nhân sự thu hồi.
- 2026-12-24: Đơn chỉ dành cho phép năm, nghỉ cả ngày, nằm trong một năm và không vượt số phép còn lại. Tháng đã chốt lương thì không gửi, duyệt hay thu hồi đơn được.
- 2026-12-24: Số phép tự tính: 12 ngày, thêm 1 ngày cho mỗi 5 năm (Điều 113, 114 Bộ luật Lao động), chưa đủ năm thì theo số tháng (Điều 66 Nghị định 145/2020/NĐ-CP). Quy định không nói cách làm tròn nên làm tròn từ nửa ngày trở lên. Số phép đã dùng luôn tính lại từ `leave_days` và chấm công, không lưu sẵn.
- 2026-12-24: Bỏ tiền phạt nghỉ không phép từ tháng sau tháng chốt lương gần nhất (V16). Tháng đã chốt giữ mức phạt cũ, để mở lại rồi tính lại vẫn ra số đã trả. Tháng đã tính mà chưa chốt thì phải tính lại.
- 2026-12-24: Giờ tăng ca được trả là số nhỏ hơn giữa giờ được duyệt và giờ ở lại theo máy chấm công. Làm quá số được duyệt thì phần thừa không trả; ở lại mà không có đơn thì nhân sự kiểm tra như trước.
- 2026-12-24: File Excel ghi giờ tăng ca nhiều hơn đơn được duyệt thì giữ số trong file nhưng phải xác nhận trước khi chốt lương, giống nghỉ phép không có đơn.
- 2026-12-24: Đi làm ngày nghỉ trong tuần vẫn để nhân sự quyết định dù có đơn, vì đang được tính một ngày công, cộng thêm giờ là trả hai lần. Làm lại ở 3.2.
- 2026-12-24: Giới hạn giờ làm thêm chỉ cảnh báo khi duyệt: 4 giờ ngày làm việc, 12 giờ ngày nghỉ, 40 giờ/tháng, 200 giờ/năm (Điều 107 Bộ luật Lao động, Điều 60 Nghị định 145/2020/NĐ-CP). Không chặn vì một số ngành được 300 giờ/năm. Mức 60 giờ/tháng của Nghị quyết 17/2022 chỉ áp dụng đến hết năm 2022 theo Công văn 1312/LĐTBXH-ATLĐ.
- 2026-12-24: Cách tính lương mới (3.2, 3.4, 3.5) áp dụng từ tháng sau tháng chốt lương gần nhất và không sớm hơn 7/2026, vì mức trần bảo hiểm đang dùng có hiệu lực từ lúc đó (V19). Mức cấu hình cũ giữ `overtime_rate`, mức mới để trống cột này; không quay lại cách tính cũ được. Các mức luật định là cấu hình, còn tỷ lệ đóng bảo hiểm và biểu thuế nằm trong `PayCalculator`.
- 2026-12-24: Các dòng của bảng lương cũ được dựng lại từ số đã lưu (V18), phụ cấp đi lại là phần còn lại. Cách tính mới làm tròn từng khoản đến đồng, cách cũ giữ 2 chữ số thập phân để tính lại ra đúng số đã trả.
- 2026-12-24: Đi làm ngày nghỉ trong tuần có giờ tăng ca thì không tính ngày công, chỉ trả giờ × 200% (300% nếu là ngày lễ). Không có giờ tăng ca là đi làm bù, trả một ngày công. Đơn tăng ca đã duyệt cho ngày nghỉ nay tự ghi giờ, trừ các tháng theo cách tính cũ.
- 2026-12-24: Lương đóng bảo hiểm và lương giờ tăng ca dùng chung một cờ "phụ cấp lương" (`part_of_wage`). Hai quy định loại trừ gần như cùng các khoản (tiền ăn, xăng xe, thưởng), nên không tách để nhân sự đỡ phải chọn hai lần. Phụ cấp đi lại chung chịu thuế nhưng không đóng bảo hiểm.
- 2026-12-24: Bảo hiểm và cách tính thuế theo hợp đồng có hiệu lực trong tháng, không theo trạng thái nhân viên vì trạng thái không có lịch sử. Chưa có hợp đồng thì coi là hợp đồng dài hạn.
- 2026-12-24: Phụ cấp, người phụ thuộc và hợp đồng không sửa được nếu làm đổi bảo hiểm, thuế hay các khoản của tháng đã chốt (`ClosedMonthGuard`). Lịch làm việc thì vẫn đổi được, vì tháng đã chốt giữ bản sao trong `payroll_months.working_days`.
- 2026-12-24: Khấu trừ vượt quá tiền thực nhận thì không cho tính lương và nêu tên mã nhân viên, vì không thể trả lương âm.
- 2026-12-24: Mỗi người chỉ có một yêu cầu sửa thông tin đang chờ. `HR` và `ADMIN` duyệt, không ai tự duyệt yêu cầu của mình. Trưởng phòng không thấy, vì yêu cầu có giấy tờ và số tài khoản.
- 2026-12-24: Yêu cầu chỉ lưu những thông tin khác với hồ sơ. Khi duyệt thì ghép vào hồ sơ hiện tại, nên không ghi đè phần nhân sự đã sửa trong lúc chờ. Xử lý xong thì số giấy tờ và số tài khoản trong yêu cầu chỉ còn 4 số cuối.
- 2026-12-24: Số CCCD hoặc mã số thuế trùng với người khác chỉ báo cho nhân sự lúc duyệt, để nhân viên không dò được số nào đã có trong hệ thống. Người phụ thuộc chưa xin sửa qua yêu cầu được, chỉ ghi vào lời nhắn.
- 2026-12-24: Thêm một khoản cho nhiều người thì lưu tất cả hoặc không lưu gì. Ai đã có khoản cùng loại, cùng tên trong thời gian đó thì cả lần gửi bị từ chối, để bấm hai lần không thành trả hai lần. Khai cho từng người thì không chặn, vì có thể cố ý trả hai khoản giống nhau.
- 2026-12-24: Phần trăm lương cơ bản chỉ là cách điền nhanh trên giao diện. Hệ thống lưu số tiền đã hiện cho nhân sự xem, nên đổi lương cơ bản về sau không làm khoản đó đổi theo.
- 2026-12-24: Phần công ty đóng để ở bảng riêng, vì các dòng của `salary_lines` phải cộng lại đúng bằng thực nhận. Chỉ nhân sự xem được. Tháng đã tính mà chưa chốt thì phải tính lại để có phần này, thực nhận không đổi; tháng đã chốt thì để trống.
- 2026-12-24: Email nhận thư nằm ở `accounts.email`, tách khỏi email trong hồ sơ. Nhân sự sửa được hồ sơ, nên dùng chung thì nhân sự đặt lại được mật khẩu của quản trị viên. Chỉ `ADMIN` hoặc chủ tài khoản (nhập mật khẩu hiện tại) đổi được, và đổi thì báo cho cả địa chỉ cũ lẫn mới.
- 2026-12-24: Quên mật khẩu thì nhập tên đăng nhập, không nhập email, và câu trả lời luôn giống nhau để không lộ tài khoản nào tồn tại. Mỗi tài khoản tối đa 3 link một giờ. Database chỉ lưu mã băm của link.
- 2026-12-24: Thư không ghi số tiền, giấy tờ hay lý do từ chối, chỉ có link về trang web. Gửi sau khi thao tác đã lưu xong và ở luồng khác; gửi hỏng thì chỉ ghi log, không gửi lại. Chưa cấu hình máy chủ thư thì mọi thứ khác vẫn chạy.
