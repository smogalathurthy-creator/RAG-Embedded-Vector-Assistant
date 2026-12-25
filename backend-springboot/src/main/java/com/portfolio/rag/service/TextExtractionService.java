package com.portfolio.rag.service;

import com.portfolio.rag.exception.DocumentProcessingException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBrType;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Extracts page-aware text from PDF (Apache PDFBox), DOCX (Apache POI) and TXT files.
 */
@Slf4j
@Service
public class TextExtractionService {

    /**
     * @param file      stored file
     * @param extension pdf, docx or txt
     * @return text per page (1-based page numbers)
     */
    public List<PageText> extract(Path file, String extension) {
        try {
            return switch (extension.toLowerCase(Locale.ROOT)) {
                case "pdf" -> extractPdf(file);
                case "docx" -> extractDocx(file);
                case "txt" -> extractTxt(file);
                default -> throw new DocumentProcessingException("Unsupported file type: " + extension);
            };
        } catch (IOException ex) {
            throw new DocumentProcessingException("Unable to read document content", ex);
        }
    }

    /** One {@link PageText} per PDF page. */
    List<PageText> extractPdf(Path file) throws IOException {
        List<PageText> pages = new ArrayList<>();
        try (PDDocument pdf = Loader.loadPDF(file.toFile())) {
            if (pdf.isEncrypted()) {
                throw new DocumentProcessingException("Encrypted PDF documents are not supported");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                pages.add(new PageText(page, stripper.getText(pdf)));
            }
        }
        return pages;
    }

    /** DOCX has no fixed pagination; explicit page breaks start a new page. Tables are included. */
    List<PageText> extractDocx(Path file) throws IOException {
        List<PageText> pages = new ArrayList<>();
        try (InputStream in = Files.newInputStream(file); XWPFDocument docx = new XWPFDocument(in)) {
            StringBuilder current = new StringBuilder();
            int page = 1;
            for (IBodyElement element : docx.getBodyElements()) {
                if (element instanceof XWPFParagraph paragraph) {
                    if (paragraph.isPageBreak() && !current.isEmpty()) {
                        pages.add(new PageText(page++, current.toString()));
                        current.setLength(0);
                    }
                    current.append(paragraph.getText()).append('\n');
                    if (hasTrailingPageBreak(paragraph)) {
                        pages.add(new PageText(page++, current.toString()));
                        current.setLength(0);
                    }
                } else if (element instanceof XWPFTable table) {
                    current.append(table.getText()).append('\n');
                }
            }
            if (!current.isEmpty()) {
                pages.add(new PageText(page, current.toString()));
            }
        }
        return pages;
    }

    private static boolean hasTrailingPageBreak(XWPFParagraph paragraph) {
        for (XWPFRun run : paragraph.getRuns()) {
            for (CTBr br : run.getCTR().getBrList()) {
                if (br.getType() == STBrType.PAGE) {
                    return true;
                }
            }
        }
        return false;
    }

    /** UTF-8 text; form feed characters act as page separators. Malformed bytes are replaced. */
    List<PageText> extractTxt(Path file) throws IOException {
        String content = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
                .decode(java.nio.ByteBuffer.wrap(Files.readAllBytes(file)))
                .toString();
        String[] sections = content.split("\f");
        List<PageText> pages = new ArrayList<>(sections.length);
        for (int i = 0; i < sections.length; i++) {
            pages.add(new PageText(i + 1, sections[i]));
        }
        return pages;
    }
}
