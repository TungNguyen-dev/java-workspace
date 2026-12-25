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
2. Phase 1: module, interface, engine, tách audio, ghi SRT/VTT, ghép video, CLI.
3. Phase 2: dịch cue theo lô bằng `LlmClient`, giữ timestamp, ghép thêm track tiếng Việt, và thêm tùy chọn dịch vào `plugin-subtitle`.

> **Comment (2026-12-25, từ Phase 3):** `plugin-subtitle` dựng service bằng `SubtitleService.create(config, runner)`; phần nối dịch nên đi qua factory này để CLI và plugin dùng chung.
>
> **Comment (2026-12-25, từ Phase 3):** plugin gói file tải về từ `srt()`, `vtt()`, `muxedVideo()` của `SubtitleResult`. Khi có thêm file đã dịch phải đưa vào zip và tính vào ngưỡng 200 MB (`SubtitleTool.response`).
>
> **Comment (2026-12-25, từ Phase 3):** file phụ đề đặt tên theo `<tên>.<ngôn ngữ>.srt`; nguồn đã là tiếng Việt thì bản dịch sẽ trùng tên, cần bỏ qua dịch hoặc đặt tên khác.
>
> **Comment (2026-12-25, từ Phase 3):** tham số LLM của plugin cần thêm phụ thuộc `tool-llm-core` và làm theo mục "Tham số LLM" ở [guide](../guides/add-dev-desk-plugin.md#điều-cần-chú-ý).
>
> **Comment (2026-12-25, từ Phase 2):** phần dịch trong core và tùy chọn dịch trong `plugin-subtitle` đã code ở `java-workspace-4`, trên nền `feat/subtitle-plugin` (PR #34), `mvn install` đạt, đã mở PR #35.
>
> **Comment (2026-12-25, từ Phase 2):** plugin gọi `LlmCueTranslator.create(LlmChoice, env)`, `SubtitleService.create(config, runner, translator)`, và `SubtitleRequest` với tham số thứ năm `translateTo` (`null` là không dịch); kết quả thêm `translation()`, `translatedSrt()`, `translatedVtt()`.
>
> **Comment (2026-12-25, từ Phase 2):** `tool-subtitle-core` nay kéo theo `tool-llm-core`, `java-ai` và Spring AI. Zip của `plugin-subtitle` khoảng 176 MB, ngang `plugin-llm-chat`; `lib/` chỉ thêm `tool-subtitle-core` và `java-jackson`, không có SLF4J/Log4j. Chưa nạp thử zip vào Dev Desk.
>
> **Comment (2026-12-25, từ Phase 2):** dịch lỗi thì không tạo video dù nhận giọng đã xong; `.srt` gốc được giữ lại và chạy lại sẽ nhận giọng từ đầu.
>
> **Comment (2026-12-25, từ Phase 2):** trong plugin, dịch lỗi vẫn trả zip gồm `.srt`/`.vtt` gốc (kết quả `incomplete`), dựa trên `TranslationFailedException`.
>
> **Comment (2026-12-25, từ Phase 2):** trùng tên file khi nguồn đã là ngôn ngữ đích: đã xử lý bằng cách bỏ qua dịch và báo trong kết quả.
>
> **Comment (2026-12-25, từ Phase 2):** CLI dùng `--llm-model` cho model LLM vì `--model` đã là model whisper.cpp. Biến `SUBTITLE_LLM_*` chỉ áp dụng cho CLI; plugin dùng `DEV_DESK_DEFAULT_*`.
>
> **Comment (2026-12-25, từ Phase 2):** sau PR #33, `LlmCatalogUtils.modelKeysByProvider()` không còn tham số; code dịch đã chỉnh theo.
>
> **Comment (2026-12-25, từ Phase 2):** chưa thử dịch thật và chưa ghép hai track bằng `ffmpeg` thật. Bước kiểm tra phản hồi không phát hiện được chữ bị chuyển sang cue bên cạnh.
4. Phase 3: `plugin-subtitle` cho Dev Desk, trả video và file phụ đề để tải về. Làm trước Phase 2 (chốt ngày 2026-12-25), nên phase này chỉ tạo phụ đề theo ngôn ngữ trong video; tùy chọn dịch thêm ở Phase 2.

**Kiểm thử:** engine và process runner giả; kiểm tra output parse và tham số `ffmpeg`, không cần binary khi chạy test.
**Tài liệu:** cập nhật `layers.properties`, README, `.env.example` theo từng phase.

**Chia việc:** làm lần lượt Phase 1, 3, 2; `slot-planner` gán slot.

**Rủi ro:** chậm trên CPU, nghe sai thuật ngữ, một số trình phát và trình duyệt không hiện track nhúng, video lớn trên Dev Desk (upload giới hạn 20 MB nên dùng đường dẫn; zip quá 200 MB thì không kèm video; thư mục kết quả không tự xóa).

## Tiến độ (2026-12-25)
- Bước 1: làm một phần. Đã chạy đạt trên MP4, MKV, WebM, MOV và so model trên 20 giây tiếng Việt do máy đọc; chưa thử video thật và trình phát.
- Phase 1: đã merge (PR #30).
- Phase 3: đã merge (PR #34); chưa chạy thử trên Dev Desk với `ffmpeg` và `whisper.cpp` thật.
- Phase 2: đã code phần core và tùy chọn dịch trong plugin (trên nền PR #34), test với fake đạt, PR #35 đã merge vào `feat/subtitle-plugin` sau khi PR #34 vào `master`, nên được đưa lại vào `master` bằng PR riêng; chưa thử dịch thật.
- Trên máy này `whisper-cli` cần build với `-DGGML_METAL=OFF`, vì chạy qua Metal cho ra chữ rác.
- Dòng phụ đề còn dài tới khoảng 8 giây, code chưa giới hạn độ dài.
