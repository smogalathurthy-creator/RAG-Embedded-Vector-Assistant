package com.portfolio.rag.service;

import com.portfolio.rag.exception.DocumentProcessingException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.BreakType;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextExtractionServiceTest {

    private final TextExtractionService service = new TextExtractionService();

    @TempDir
    Path tmp;

    @Test
    void extractsTxtPagesSplitByFormFeed() throws Exception {
        Path file = tmp.resolve("a.txt");
        Files.writeString(file, "page one\fpage two");
        List<PageText> pages = service.extract(file, "txt");
        assertThat(pages).extracting(PageText::pageNumber).containsExactly(1, 2);
        assertThat(pages.get(1).text()).isEqualTo("page two");
    }

    @Test
    void extractsPdfPerPage() throws Exception {
        Path file = tmp.resolve("a.pdf");
        try (PDDocument pdf = new PDDocument()) {
            for (String text : List.of("First page PTO", "Second page parental leave")) {
                PDPage page = new PDPage();
                pdf.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(pdf, page)) {
                    cs.beginText();
                    cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    cs.newLineAtOffset(50, 700);
                    cs.showText(text);
                    cs.endText();
                }
            }
            pdf.save(file.toFile());
        }
        List<PageText> pages = service.extract(file, "pdf");
        assertThat(pages).hasSize(2);
        assertThat(pages.get(0).text()).contains("First page PTO");
        assertThat(pages.get(1).pageNumber()).isEqualTo(2);
        assertThat(pages.get(1).text()).contains("parental leave");
    }

    @Test
    void extractsDocxWithPageBreaks() throws Exception {
        Path file = tmp.resolve("a.docx");
        try (XWPFDocument doc = new XWPFDocument(); OutputStream out = Files.newOutputStream(file)) {
            doc.createParagraph().createRun().setText("Intro paragraph");
            var run = doc.createParagraph().createRun();
            run.setText("End of page one");
            run.addBreak(BreakType.PAGE);
            doc.createParagraph().createRun().setText("Page two content");
            doc.write(out);
        }
        List<PageText> pages = service.extract(file, "docx");
        assertThat(pages).hasSize(2);
        assertThat(pages.get(0).text()).contains("Intro paragraph").contains("End of page one");
        assertThat(pages.get(1).text()).contains("Page two content");
    }

    @Test
    void rejectsUnsupportedType() {
        assertThatThrownBy(() -> service.extract(tmp.resolve("x.exe"), "exe"))
                .isInstanceOf(DocumentProcessingException.class);
    }
}
