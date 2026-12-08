# Dịch văn bản và tài liệu

> Trạng thái: Active · Cập nhật: 2026-12-08 · Module: `modules/java-tool/tool-document-translation-core`, `plugin-docs-trans`, `tool-document-translation-app`, `tool-med-doc-trans-core`

`tool-document-translation-core` là thư viện dịch dùng chung. Mọi action dịch đi qua `TranslationService`. Bảng class: [README core](../../modules/java-tool/tool-document-translation-core/README.md).

| Hàm | Dùng bởi |
| --- | --- |
| `translateText` (tra translation memory trước, chỉ gọi `TextTranslator` khi miss) | `TextTranslateTool` của `docs-trans` |
| `translateDocument` (chọn translator theo `DocumentFormat`, Tika chỉ là fallback) | `DocumentTranslateTool` của `docs-trans`, `tool-document-translation-app` |
| `translateDocument(DocumentTranslator, request)` (translator do caller mang tới) | `TranslateStepRunner` của `tool-med-doc-trans-core` |

`tool-med-doc-trans-core` có hai engine: `LlmMarkdownTranslator` (LLM và Claude session) và `ClaudeSkillTranslator`. Lỗi của engine được ném nguyên vẹn để runner đọc được chi phí đã trả. Bước `polish-target` không phải dịch nên không đi qua `TranslationService`. Workflow chi tiết (nhiều bước, cổng chất lượng, prompt) nằm ở [README med-doc-trans](../../modules/java-tool/tool-med-doc-trans-core/README.md).

## Hai tầng trừu tượng

```mermaid
flowchart TD
    subgraph doc[Tầng tài liệu]
        dt[DocumentTranslator]
        adt[AbstractDocumentTranslator&lt;D&gt;]
        impl[Word / Excel / PowerPoint / Markdown translator]
    end
    subgraph text[Tầng văn bản]
        tt[TextTranslator]
        att[AbstractTextTranslator]
        llm[LlmTextTranslator]
        dummy[DummyTextTranslator]
    end
    cache[TranslationCache]
    client[LlmClient từ java-ai]

    dt --> adt --> impl
    adt --> tt
    adt --> cache
    tt --> att
    att --> llm
    att --> dummy
    llm --> client
```

- **Tầng văn bản**: `TextTranslator` có `translate(Single)`, `translateBatch(Batch)` (mặc định gọi `translate` từng đơn vị) và `maxConcurrency()` (mặc định 5). `LlmTextTranslator` dùng `LlmClient`, nạp prompt hệ thống chung từ resource (`prompts/translate-text.md` cho đơn lẻ, `prompts/translate-text-batch.md` cho batch) và nối thêm chỉ dẫn riêng từ `DOCTRANS_PROMPT_DIR` / `DOCTRANS_PROMPT` nếu có. `DummyTextTranslator` không gọi LLM, để thử công cụ.
- **Tầng tài liệu**: `AbstractDocumentTranslator<D>` là template method. Lớp con chỉ cài `openDocument`, `collectSegments`, `saveDocument`, `defaultBatchPolicy`; phần còn lại dùng chung.

## Luồng dịch một tài liệu

`AbstractDocumentTranslator.translate(request)`:

1. `openDocument` → `collectSegments` gom các `DocumentText.Segment` và `Block` cần dịch.
2. `translateSegments` gom đơn vị văn bản (loại bỏ trùng), tra `TranslationCache`, rồi chia phần còn lại thành chunk theo `BatchPolicy` (mặc định của từng loại tài liệu, có thể bị `BatchOverride` ghi đè).
3. Mỗi chunk gọi `textTranslator.translateBatch`. Nếu cả chunk ném lỗi, nó dịch lại từng đơn vị một (`translateUnitByUnit`). Kết quả được căn lại theo thứ tự đầu vào (`TextTranslationResult.Batch.alignedTo`).
4. Đơn vị dịch lỗi giữ nguyên nội dung gốc. Kết quả thành công và không rỗng được ghi vào cache.
5. `applyTranslation` ghi bản dịch vào các block, `saveDocument` lưu file mới, và `DocumentTranslationResult.Success` trả đường dẫn và `TranslationStats`. Mọi ngoại lệ thành `Failure` có `TranslationErrorCode`; tài liệu luôn được đóng ở `finally`.

`TranslationCache` có hai cài đặt: `NoOpTranslationCache` (mặc định) và `CsvFileTranslationCache` (CSV phân vùng theo ngôn ngữ).

## Chọn provider

Cả ba nơi dưới đây dùng cùng `LlmProvider` của `java-ai`, nhưng cách chọn khác nhau (dòng cuối là pipeline y văn, không đi qua `TextTranslator`):

| Nơi dùng | Chọn provider ở đâu |
| --- | --- |
| `plugin-docs-trans` | Trường provider trên form; mặc định `DOCTRANS_TRANSLATOR_PROVIDER`, nếu thiếu thì provider đầu tiên có API key. `TranslatorFactory.PROVIDERS` thêm giá trị `dummy`. Giới hạn song song/batch: `DOCTRANS_MAX_CONCURRENCY`, `DOCTRANS_MAX_BATCH_UNITS`, `DOCTRANS_MAX_BATCH_CHARS` |
| `tool-document-translation-app` | `TranslatorConfig` (`doctrans.translator.provider`, mặc định `google-genai`, hoặc `dummy`) và `doctrans.translator.llm.<provider>.*` cho từng provider; `AppConfig` dựng `TextTranslator`, `TranslationCache` và `TranslationService` |
| `tool-med-doc-trans-core` | `ChatSpecUtils`: `--llm`, rồi `DOCTRANS_LLM_<STEP>`, rồi `DOCTRANS_LLM_DEFAULT`, rồi `DOCTRANS_TRANSLATOR_PROVIDER` (mặc định `deepseek`) |

Hugging Face không có translator riêng; nó chỉ là một `LlmProvider` (`HUGGING_FACE`). Translator riêng `HuggingFaceTextTranslator` từng có rồi đã được gộp vào `LlmTextTranslator` (commit `af1797b`); plan cũ: [../plans/2026-10-24-huggingface-text-translator.md](../plans/2026-10-24-huggingface-text-translator.md).

## Bẫy thường gặp

- Prompt hệ thống không gắn lĩnh vực nào. Muốn dịch tài liệu Đông y như trước, đặt `DOCTRANS_PROMPT_DIR` trỏ tới [../prompts/doctrans-dongy](../prompts/doctrans-dongy/dongy.md). Translation memory chỉ khoá theo ngôn ngữ đích và câu nguồn, nên đổi prompt không dịch lại các câu đã cache.
- `TranslatorFactory.PROVIDERS` là danh sách viết tay, có thể lệch với `LlmEnvConfig.PROVIDERS`. Khi thêm provider, xem [../guides/add-llm-provider.md](../guides/add-llm-provider.md).
- Cache dịch phân vùng theo ngôn ngữ đích; đổi ngôn ngữ không dùng lại bản dịch của ngôn ngữ khác.
