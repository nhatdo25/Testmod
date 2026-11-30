# RegionLock — Minecraft 1.20.1 / Forge 47.4.28

## Tính năng
- Nhấn **K** để mở GUI cấu hình vùng.
- Nhập tên, rộng/cao/dài, item ID và số lượng yêu cầu.
- Chọn **Xem trước vùng** để hiện khung 3D theo hướng nhìn (tâm cách mắt 5 block).
- Xoay camera để chỉnh vị trí; nhấn **J** để tạo vùng và đặt thùng truy cập.
- Chủ vùng luôn có quyền. Người khác phải nộp đủ vật phẩm vào thùng để được cấp quyền vĩnh viễn.
- Dữ liệu lưu trong SavedData của từng dimension.

## Build
Yêu cầu JDK 17 và kết nối Internet để Gradle tải ForgeGradle/Forge dependencies.

```bash
gradle build
```

File mod sau khi build:
`build/libs/RegionLock-1.0.0.jar`

## Lưu ý
- Dùng barrel vanilla làm điểm nộp vật phẩm, tránh phụ thuộc block entity tùy chỉnh.
- Khi đủ vật phẩm, mod trừ đúng số lượng và cấp quyền cho người chơi chưa có quyền đứng gần thùng nhất.
- Cài mod ở cả client và server để dùng đầy đủ GUI, phím tắt và đồng bộ.
- Đây là project source; cần chạy Gradle build trên máy có JDK 17 và mạng để tạo JAR.
