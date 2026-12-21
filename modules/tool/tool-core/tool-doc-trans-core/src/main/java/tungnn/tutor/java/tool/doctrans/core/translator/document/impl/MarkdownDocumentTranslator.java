package tungnn.tutor.java.tool.doctrans.core.translator.document.impl;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement;
import tungnn.tutor.java.tool.doctrans.core.cache.TranslationCache;
import tungnn.tutor.java.tool.doctrans.core.translator.document.AbstractDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentText;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchPolicy;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslator;

public class MarkdownDocumentTranslator extends AbstractDocumentTranslator<MarkdownDocumentTranslator.MarkdownWorkingCopy> {
    private static final BatchPolicy DEFAULT_BATCH_POLICY =
            new BatchPolicy(20, 3000);

    public MarkdownDocumentTranslator(TextTranslator textTranslator, TranslationCache textTranslationCache) {
        super(textTranslator, textTranslationCache);
    }

    public MarkdownDocumentTranslator(
            TextTranslator textTranslator,
            TranslationCache textTranslationCache,
            BatchOverride batchOverride) {
        super(textTranslator, textTranslationCache, batchOverride);
    }

    @Override
    protected BatchPolicy defaultBatchPolicy() {
        return DEFAULT_BATCH_POLICY;
    }

    @Override
    protected MarkdownWorkingCopy openDocument(DocumentTranslationRequest.Single request) {
        try {
            return new MarkdownWorkingCopy(
                    MarkdownDocumentUtils.readDocument(request.documentSource().path()), new IdentityHashMap<>());
        } catch (IOException e) {
            throw new RuntimeException("Failed to open Markdown document: " + e.getMessage(), e);
        }
    }

    @Override
    protected List<DocumentText.Segment> collectSegments(MarkdownWorkingCopy workingCopy) {
        var document = workingCopy.document();
        var blockMapping = workingCopy.mapping();
        var segments = new ArrayList<DocumentText.Segment>();
        var current = new ArrayList<DocumentText.Block>();
        for (var block : document.blocks()) {
            DocumentText.Block textBlock;
            if (block instanceof MarkdownBlock.Heading heading) {
                // A heading opens a new segment: it stays together with the paragraphs under it.
                DocumentText.Segment.flush(segments, current);
                textBlock = new HeadingBlock(heading);
                current.add(textBlock);
                blockMapping.put(heading, textBlock);
            } else if (block instanceof MarkdownBlock.Paragraph paragraph) {
                textBlock = new ParagraphBlock(paragraph);
                current.add(textBlock);
                blockMapping.put(paragraph, textBlock);
            }
            // CodeBlock and other elements are preserved intact (source code is not translated)
        }
        DocumentText.Segment.flush(segments, current);
        return segments;
    }

    @Override
    protected void saveDocument(Path translationPath, MarkdownWorkingCopy workingCopy) {
        var document = workingCopy.document();
        var blockMapping = workingCopy.mapping();
        List<MarkdownBlock> translatedBlocks = new ArrayList<>();
        for (var block : document.blocks()) {
            var textBlock = blockMapping.get(block);
            if (textBlock != null) {
                if (block instanceof MarkdownBlock.Heading h) {
                    translatedBlocks.add(new MarkdownBlock.Heading(h.level(), textBlock.content()));
                } else if (block instanceof MarkdownBlock.Paragraph p) {
                    translatedBlocks.add(new MarkdownBlock.Paragraph(textBlock.content()));
                } else {
                    translatedBlocks.add(block);
                }
            } else {
                translatedBlocks.add(block);
            }
        }
        var translatedDoc = new MarkdownElement.MarkdownDocument(translatedBlocks);
        try {
            MarkdownDocumentUtils.writeDocument(translatedDoc, translationPath);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save Markdown document: " + e.getMessage(), e);
        }
    }

    protected record MarkdownWorkingCopy(
            MarkdownElement.MarkdownDocument document, Map<MarkdownBlock, DocumentText.Block> mapping) {}

    // --- Implementations of DocumentText.Block ---
    private static class HeadingBlock implements DocumentText.Block {
        private final MarkdownBlock.Heading heading;
        private String content;

        public HeadingBlock(MarkdownBlock.Heading heading) {
            this.heading = heading;
            this.content = heading.text();
        }

        @Override
        public String content() {
            return content;
        }

        @Override
        public void setContent(String content) {
            this.content = content;
        }
    }

    private static class ParagraphBlock implements DocumentText.Block {
        private final MarkdownBlock.Paragraph paragraph;
        private String content;

        public ParagraphBlock(MarkdownBlock.Paragraph paragraph) {
            this.paragraph = paragraph;
            this.content = paragraph.text();
        }

        @Override
        public String content() {
            return content;
        }

        @Override
        public void setContent(String content) {
            this.content = content;
        }
    }
}
