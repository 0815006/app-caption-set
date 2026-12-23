package com.caption.server.modules.ops.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.caption.server.config.CaptionFileProperties;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileTextExtractorTest {
    @TempDir Path root;

    @Test
    void extractsUtf8AndGbkText() throws Exception {
        CaptionFileProperties props = new CaptionFileProperties();
        props.setMaxExtractedChars(100);
        FileTextExtractor extractor = new FileTextExtractor(props);
        Path utf8 = root.resolve("utf8.log");
        Files.writeString(utf8, "CPU 峰值 88%", StandardCharsets.UTF_8);
        Path gbk = root.resolve("gbk.log");
        Files.write(gbk, "内存峰值 90%".getBytes(Charset.forName("GB18030")));

        assertThat(extractor.extract(utf8, "utf8.log")).contains("CPU 峰值 88%");
        assertThat(extractor.extract(gbk, "gbk.log")).contains("内存峰值 90%");
    }

    @Test
    void extractsDocxAndXlsx() throws Exception {
        CaptionFileProperties props = new CaptionFileProperties();
        props.setMaxExtractedChars(10_000);
        FileTextExtractor extractor = new FileTextExtractor(props);

        Path docx = root.resolve("report.docx");
        try (XWPFDocument document = new XWPFDocument()) {
            document.createParagraph().createRun().setText("容量诊断 DOCX 正文");
            try (var out = Files.newOutputStream(docx)) {
                document.write(out);
            }
        }

        Path xlsx = root.resolve("metrics.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var row = workbook.createSheet("指标").createRow(0);
            row.createCell(0).setCellValue("TPS");
            row.createCell(1).setCellValue(5180);
            try (var out = Files.newOutputStream(xlsx)) {
                workbook.write(out);
            }
        }

        assertThat(extractor.extract(docx, "report.docx")).contains("容量诊断 DOCX 正文");
        assertThat(extractor.extract(xlsx, "metrics.xlsx")).contains("TPS");
        assertThat(extractor.extract(xlsx, "metrics.xlsx")).contains("5180");
    }

    @Test
    void extractsPdf() throws Exception {
        CaptionFileProperties props = new CaptionFileProperties();
        props.setMaxExtractedChars(10_000);
        FileTextExtractor extractor = new FileTextExtractor(props);
        Path pdf = root.resolve("capacity.pdf");
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(50, 700);
                stream.showText("Capacity PDF 88%");
                stream.endText();
            }
            document.save(pdf.toFile());
        }

        assertThat(extractor.extract(pdf, "capacity.pdf")).contains("Capacity PDF 88%");
    }
}
