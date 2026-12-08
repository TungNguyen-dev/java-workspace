package tungnn.tutor.java.tool.doctrans.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationErrorCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;
import tungnn.tutor.java.tool.doctrans.core.cache.CsvFileTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.cache.NoOpTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.impl.DummyTextTranslator;

class DefaultTranslationServiceTest {

    @TempDir
    Path dir;

    private static TextTranslator counting(AtomicInteger calls) {
        var delegate = new DummyTextTranslator();
        return request -> {
            calls.incrementAndGet();
            return delegate.translate(request);
        };
    }

    private static TranslationService dummy() {
        return TranslationService.create(new DummyTextTranslator(), NoOpTranslationCache.INSTANCE, BatchOverride.NONE);
    }

    private static String translatedText(TextTranslationResult.Single result) {
        return ((TextTranslationResult.Success) result).translatedText().translatedContent();
    }

    @Test
    void shouldNotCallTheTranslatorOnAMemoryHit() {
        var calls = new AtomicInteger();
        var service = TranslationService.create(counting(calls), new CsvFileTranslationCache(dir), BatchOverride.NONE);

        var first = service.translateText("hello", LanguageCode.VI, null);
        var second = service.translateText("hello", LanguageCode.VI, null);

        assertThat(calls).hasValue(1);
        assertThat(((TextTranslationResult.Success) first).translatedText().fromMemory())
                .isFalse();
        assertThat(((TextTranslationResult.Success) second).translatedText().fromMemory())
                .isTrue();
        assertThat(translatedText(second)).isEqualTo(translatedText(first));
    }

    @Test
    void shouldKeepTheMemoryOfEachProfileApart() throws IOException {
        var calls = new AtomicInteger();
        var service = TranslationService.create(counting(calls), new CsvFileTranslationCache(dir), BatchOverride.NONE);
        var legal = new TranslationOptions("legal", List.of("legal rules"));
        var medical = new TranslationOptions("medical", List.of());
        var file = Files.writeString(dir.resolve("book.md"), "hello\n");

        service.translateText("hello", LanguageCode.VI, null);
        service.translateText("hello", LanguageCode.VI, legal);
        service.translateText("hello", LanguageCode.VI, medical);
        service.translateText("hello", LanguageCode.VI, legal);
        var document = service.translateDocument(file, LanguageCode.VI, medical);

        assertThat(calls).hasValue(3);
        assertThat(document)
                .isInstanceOfSatisfying(
                        DocumentTranslationResult.Success.class,
                        success -> assertThat(success.stats().fromMemory()).isEqualTo(1));
        assertThat(dir.resolve("text-translation-memory_VI.csv")).exists();
        assertThat(dir.resolve("text-translation-memory_legal_VI.csv")).exists();
        assertThat(dir.resolve("text-translation-memory_medical_VI.csv")).exists();
    }

    @Test
    void shouldSkipTheMemoryForInstructionsWithoutAProfile() throws IOException {
        var calls = new AtomicInteger();
        var cache = new CsvFileTranslationCache(dir.resolve("memory"));
        cache.save(LanguageCode.VI, "hello", "remembered");
        var service = TranslationService.create(counting(calls), cache, BatchOverride.NONE);
        var options = TranslationOptions.of(List.of("one-off rule"));
        var file = Files.writeString(dir.resolve("book.md"), "hello\n");

        service.translateText("hello", LanguageCode.VI, options);
        service.translateText("hello", LanguageCode.VI, options);
        service.translateText("other", LanguageCode.VI, options);
        service.translateDocument(file, LanguageCode.VI, options);

        assertThat(calls).hasValue(4);
        assertThat(cache.find(LanguageCode.VI, "other")).isEmpty();
        assertThat(cache.find(LanguageCode.VI, "hello")).contains("remembered");
    }

    @Test
    void shouldRouteMarkdownExtensionAndCountUniqueAndMemorizedUnits() throws IOException {
        var cache = new CsvFileTranslationCache(dir.resolve("memory"));
        cache.save(LanguageCode.VI, "known", "da biet");
        var file = Files.writeString(dir.resolve("book.markdown"), "# known\n\nsame\n\nsame\n");
        var service = TranslationService.create(new DummyTextTranslator(), cache, BatchOverride.NONE);

        var result = service.translateDocument(file, LanguageCode.VI);

        assertThat(result).isInstanceOfSatisfying(DocumentTranslationResult.Success.class, success -> {
            assertThat(success.stats().translated()).isEqualTo(1);
            assertThat(success.stats().fromMemory()).isEqualTo(1);
            assertThat(success.stats().failed()).isZero();
        });
    }

    @Test
    void shouldReportFailedUnitsWithTheFirstError() throws IOException {
        TextTranslator failing = new TextTranslator() {
            @Override
            public TextTranslationResult.Single translate(TextTranslationRequest.Single request) {
                throw new IllegalStateException("boom");
            }
        };
        var file = Files.writeString(dir.resolve("book.md"), "one\n");
        var service = TranslationService.create(failing, NoOpTranslationCache.INSTANCE, BatchOverride.NONE);

        var result = service.translateDocument(file, LanguageCode.VI);

        assertThat(result).isInstanceOfSatisfying(DocumentTranslationResult.Success.class, success -> {
            assertThat(success.stats().failed()).isEqualTo(1);
            assertThat(success.stats().firstError()).isNotBlank();
        });
    }

    @Test
    void shouldFailWithACodeForAnUnsupportedFormat() throws IOException {
        var file = Files.write(dir.resolve("data.bin"), new byte[] {0, 1, 2, 3});

        var result = dummy().translateDocument(file, LanguageCode.VI);

        assertThat(result)
                .isInstanceOfSatisfying(
                        DocumentTranslationResult.Failure.class,
                        failure -> assertThat(failure.error().code())
                                .isEqualTo(TranslationErrorCode.UNSUPPORTED_FORMAT.code()));
    }

    @Test
    void shouldFailWithAnIoCodeForABrokenDocument() throws IOException {
        var file = Files.writeString(dir.resolve("broken.docx"), "not a zip");

        var result = dummy().translateDocument(file, LanguageCode.VI);

        assertThat(result)
                .isInstanceOfSatisfying(
                        DocumentTranslationResult.Failure.class,
                        failure -> assertThat(failure.error().code()).isEqualTo(TranslationErrorCode.IO_ERROR.code()));
    }

    @Test
    void shouldKeepConcurrentMarkdownDocumentsApart() throws Exception {
        var service = dummy();
        var files = IntStream.range(0, 16)
                .mapToObj(i -> {
                    try {
                        var folder = Files.createDirectories(dir.resolve("doc" + i));
                        return Files.writeString(folder.resolve("book.md"), "# title " + i + "\n\nbody " + i + "\n");
                    } catch (IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                })
                .toList();

        try (var executor = Executors.newFixedThreadPool(8)) {
            var futures = files.stream()
                    .map(file -> executor.submit(() -> service.translateDocument(file, LanguageCode.VI)))
                    .toList();
            for (int i = 0; i < futures.size(); i++) {
                var success = (DocumentTranslationResult.Success) futures.get(i).get();
                assertThat(success.translatedDocument().path())
                        .content()
                        .contains("[DUMMY - VI] title " + i, "[DUMMY - VI] body " + i);
            }
        }
    }

    @Test
    void shouldPassThroughTheResultOfAGivenTranslator() {
        var request = new DocumentTranslationRequest.Single(
                new DocumentTranslationRequest.DocumentSource(Path.of("book.md")), LanguageCode.VI, null, null);
        var failure = new DocumentTranslationResult.Failure(
                new TranslationError("code", "boom"), new IllegalStateException("boom"));

        var result = TranslationService.withoutTextTranslator().translateDocument(given -> failure, request);

        assertThat(result).isSameAs(failure);
    }
}
