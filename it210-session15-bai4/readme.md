## Phân tích (I/O)

### 1. Input (Dữ liệu từ Controller truyền xuống Service)

Controller sẽ truyền xuống Service các tham số sau:

- `categoryName` (String):
    - Tên danh mục cần áp dụng giảm giá
    - Ví dụ: "Laptop"

- `discountPercentage` (double hoặc int):
    - Phần trăm giảm giá
    - Ví dụ: 10, 15, 20

---

### 2. Output (Kết quả trả về từ Service lên Controller)

Service cần trả về kết quả để Controller xử lý hiển thị:

- `updatedCount` (int):
    - Số lượng sản phẩm đã được cập nhật giá thành công

- `message` (String):
    - Thông báo kết quả:
        - "Cập nhật thành công X sản phẩm"
        - "Không tìm thấy sản phẩm nào để cập nhật"

---

### 3. Trường hợp lỗi (Exception / Validation)

Service cần xử lý và trả về lỗi trong các trường hợp:

- Nếu `discountPercentage < 0` hoặc `> 100`:
    - Ném Exception hoặc trả message:
        - "Phần trăm giảm giá không hợp lệ"

- Nếu không có sản phẩm nào thuộc danh mục hoặc không có sản phẩm ACTIVE:
    - Trả message:
        - "Không tìm thấy sản phẩm nào để cập nhật"

---

### 4. Ý nghĩa

- Input: cung cấp dữ liệu để Service xử lý logic giảm giá
- Output: giúp Controller hiển thị kết quả rõ ràng cho Admin
- Validation: đảm bảo hệ thống không cập nhật sai dữ liệu hoặc gây lỗi

# Phân tích 2 giải pháp cập nhật giá 50.000 sản phẩm (Spring Data JPA)

## Bài toán
- Input:
    - `categoryName` (String)
    - `discountPercentage` (double)
- Điều kiện:
    - Chỉ update sản phẩm có status = ACTIVE
    - Công thức: newPrice = oldPrice - (oldPrice * discountPercentage / 100)
- Quy mô: ~50.000 bản ghi

---

## Giải pháp 1: Load entity -> xử lý trong RAM

### Cách hoạt động
- Query lấy toàn bộ sản phẩm thỏa điều kiện
- Hibernate map thành ~50.000 entity trong Persistence Context
- Duyệt vòng lặp (for/stream) để set lại giá
- Khi transaction commit:
    - Hibernate thực hiện Dirty Checking
    - Sinh ra nhiều câu lệnh UPDATE

### Đặc điểm kỹ thuật
- Số lượng query:
    - 1 SELECT (lấy 50.000 record)
    - ~50.000 UPDATE (mỗi entity 1 câu lệnh)
- Bộ nhớ:
    - Cao (do giữ toàn bộ entity trong RAM + Persistence Context)
- Transaction:
    - Dài, dễ gây lock lâu
- CPU:
    - Tốn do phải iterate và quản lý entity state

### Rủi ro
- Dễ gây OutOfMemory nếu data lớn hơn nữa
- Persistence Context phình to → giảm hiệu năng
- Có thể gặp vấn đề concurrency nếu transaction kéo dài

### Khi nên dùng
- Khi cần xử lý logic phức tạp trên từng entity
- Khi cần validate/trigger business logic riêng từng record

---

## Giải pháp 2: JPQL UPDATE trực tiếp DB

### Cách hoạt động
- Không load entity
- Dùng JPQL với @Modifying để update trực tiếp trong DB
- Database tự xử lý phép toán

### Ví dụ logic query
```sql
UPDATE Product p
SET p.price = p.price - (p.price * :discount / 100)
WHERE p.category.name = :categoryName
AND p.status = 'ACTIVE'

# So sánh 2 giải pháp cập nhật giá 50.000 sản phẩm (Spring Data JPA)

## Bảng so sánh

| Tiêu chí | Giải pháp 1: Load entity vào RAM | Giải pháp 2: JPQL UPDATE trực tiếp DB |
|----------|----------------------------------|----------------------------------------|
| Memory Footprint | Rất cao (load ~50.000 entity vào Persistence Context) | Rất thấp (không load entity) |
| Performance / SQL | 1 SELECT + ~50.000 UPDATE (mỗi entity 1 câu lệnh) → chậm | 1 câu UPDATE duy nhất → rất nhanh |
| Transaction time | Dài (do xử lý nhiều bước và nhiều query) | Ngắn (thực thi trực tiếp DB) |
| CPU xử lý | Tốn CPU phía application (loop + dirty checking) | Chủ yếu DB xử lý (tối ưu hơn) |
| Persistence Context | Đồng bộ tốt (entity được manage) | Có nguy cơ stale data (cache không sync) |
| Rủi ro đồng bộ dữ liệu | Thấp | Trung bình (cần clear persistence context) |
| Khả năng mở rộng | Kém (data lớn dễ quá tải RAM) | Rất tốt (phù hợp batch lớn) |
| Linh hoạt business logic | Cao (xử lý từng entity) | Thấp (chỉ xử lý theo query) |

---

## Kết luận lựa chọn

Với bài toán có **50.000 bản ghi**, Giải pháp 1 bộc lộ nhiều vấn đề:
- Tốn RAM lớn do load toàn bộ entity
- Sinh ra hàng chục nghìn câu lệnh UPDATE
- Transaction kéo dài → ảnh hưởng hiệu năng hệ thống
- Nguy cơ nghẽn tài nguyên khi scale

Trong khi đó, Giải pháp 2:
- Chỉ cần **1 câu lệnh UPDATE duy nhất**
- Không tiêu tốn bộ nhớ cho entity
- Thời gian xử lý nhanh, phù hợp batch lớn
- Tối ưu tài nguyên hệ thống

=> **Lựa chọn tối ưu: Giải pháp 2 (JPQL UPDATE trực tiếp Database)**

# Luồng logic xử lý tại tầng Service (Giải pháp JPQL UPDATE)

- Nhận request từ Controller:
  - categoryName
  - discountPercentage

- Bước 1: Validate dữ liệu đầu vào (Chặn Bẫy 1)
  - Nếu discountPercentage < 0 hoặc discountPercentage > 100
    → Ném Exception: "Phần trăm giảm giá không hợp lệ (0 - 100)"
  - Nếu categoryName == null hoặc rỗng
    → Ném Exception: "Tên danh mục không được để trống"

- Bước 2: Chuẩn hóa dữ liệu
  - categoryName = categoryName.trim()

- Bước 3: Kiểm tra dữ liệu tồn tại (Chặn Bẫy 2)
  - Gọi repository.countByCategoryNameAndStatus(categoryName, ACTIVE)
  - Nếu kết quả = 0
    → Ném Exception: "Không tìm thấy sản phẩm nào để cập nhật"

- Bước 4: Thực hiện cập nhật
  - Gọi repository.updatePriceByCategory(categoryName, ACTIVE, discountPercentage)

- Bước 5: Nhận kết quả
  - Nhận số bản ghi được cập nhật (updatedRows)

- Bước 6: Trả kết quả
  - Trả về thông báo thành công kèm số lượng sản phẩm đã cập nhật
