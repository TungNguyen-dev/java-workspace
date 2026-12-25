# Plan: tạo phụ đề cho video

> Trạng thái: Active · Cập nhật: 2026-12-25 · Module: `modules/tool/tool-core/tool-subtitle-core`

**Đã chốt:** engine `whisper.cpp` chạy local sau interface `SpeechToTextEngine`; không ghi cứng phụ đề, mà ghép video và phụ đề thành một file (soft subtitle, bật/tắt được).

**Giả định (chờ xác nhận)**
- Đầu vào là file video trên máy; chưa hỗ trợ link YouTube.
- Đầu ra là video đã ghép, kèm `.srt` và `.vtt`; khi có dịch thì ghép cả track gốc và track tiếng Việt.

**Thiết kế trong `tool-subtitle-core`**
- `SpeechToTextEngine`: `Transcript transcribe(Path wavFile, TranscribeOptions options)`.
- `Transcript`: ngôn ngữ và danh sách `Cue(start, end, text)`; `TranscribeOptions`: ngôn ngữ nguồn (mặc định tự nhận).
- `WhisperCppEngine`: gọi `whisper-cli`; đường dẫn binary và model lấy từ cấu hình.
- `AudioExtractor`: dùng `ffmpeg` tách WAV 16 kHz mono; `SubtitleWriter`: ghi SRT/VTT.
- `SubtitleMuxer`: dùng `ffmpeg -c copy` thêm track phụ đề, không encode lại hình và tiếng.
- Giữ container gốc: MP4/MOV dùng codec `mov_text`, MKV dùng `srt`; ghi ra file mới, không đè file gốc.
- `SubtitleService` nối các bước; video không có audio thì báo lỗi rõ.

**Các bước**
1. Thử nghiệm: cài `ffmpeg`, `whisper.cpp`; so model `base`, `small`, `medium` trên đoạn 5 phút bạn chọn; thử ghép và mở bằng trình phát bạn dùng.
2. PR 1: module, interface, engine, tách audio, ghi SRT/VTT, ghép video, CLI.
3. PR 2: dịch cue theo lô bằng `LlmClient`, giữ timestamp, ghép thêm track tiếng Việt.
4. PR 3: `plugin-subtitle` cho Dev Desk, trả video và file phụ đề để tải về.

**Kiểm thử:** engine và process runner giả; kiểm tra output parse và tham số `ffmpeg`, không cần binary khi chạy test.
**Tài liệu:** cập nhật `layers.properties`, README, `.env.example` theo từng PR.

**Chia việc:** làm lần lượt PR 1, 2, 3; `slot-planner` gán slot.

**Rủi ro:** chậm trên CPU, nghe sai thuật ngữ, một số trình phát và trình duyệt không hiện track nhúng, upload video lớn trên Dev Desk (chưa kiểm tra).

## Tiến độ (2026-12-25)
- Bước 1: làm một phần. Đã chạy đạt trên MP4, MKV, WebM, MOV và so model trên 20 giây tiếng Việt do máy đọc; chưa thử video thật và trình phát.
- PR 1: đã merge (#30).
- PR 2, PR 3: chưa làm.
- Trên máy này `whisper-cli` cần build với `-DGGML_METAL=OFF`, vì chạy qua Metal cho ra chữ rác.
- Dòng phụ đề còn dài tới khoảng 8 giây, code chưa giới hạn độ dài.
