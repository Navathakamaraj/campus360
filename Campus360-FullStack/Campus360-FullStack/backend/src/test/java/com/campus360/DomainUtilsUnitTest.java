package com.campus360;

import com.campus360.util.ApplicationTransitions;
import com.campus360.util.DocxPreviewConverter;
import com.campus360.util.MaaIdGenerator;
import com.campus360.util.ZoneResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainUtilsUnitTest {

    @Test
    void maaIdAndApplicationNumberFollowFormat() {
        assertThat(MaaIdGenerator.forApplicant(2024, 10066)).isEqualTo("MAA2410066");
        assertThat(MaaIdGenerator.forApplicant(2026, 7)).isEqualTo("MAA2600007");
        assertThat(MaaIdGenerator.applicationNumber("2026-27", 42)).isEqualTo("MH2600042");
        assertThatThrownBy(() -> MaaIdGenerator.forApplicant(1999, 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void applicationTransitionsEnforceRules() {
        assertThat(ApplicationTransitions.canTransition("SUBMITTED", "UNDER_REVIEW")).isTrue();
        assertThat(ApplicationTransitions.canTransition("SUBMITTED", "SELECTED")).isFalse();
        assertThat(ApplicationTransitions.canTransition("SHORTLISTED", "SELECTED")).isTrue();
        assertThat(ApplicationTransitions.canTransition("REJECTED", "SELECTED")).isFalse();
        assertThat(ApplicationTransitions.canTransition("SELECTED", "REJECTED")).isFalse();
    }

    @Test
    void zoneResolverMapsAllRegions() {
        assertThat(ZoneResolver.resolve("Chennai").id()).isEqualTo("ZONE_1");
        assertThat(ZoneResolver.resolve("Coimbatore").id()).isEqualTo("ZONE_2");
        assertThat(ZoneResolver.resolve("Tiruchirappalli").id()).isEqualTo("ZONE_3");
        assertThat(ZoneResolver.resolve("Madurai").id()).isEqualTo("ZONE_4");
        assertThat(ZoneResolver.resolve("Unknown")).isNull();
    }

    @Test
    void docxPreviewConverterEscapesHtmlAndRendersContent(@TempDir Path tempDir) throws Exception {
        Path docx = tempDir.resolve("sample.docx");
        String xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Campus360 Report</w:t></w:r></w:p>
                <w:p><w:r><w:rPr><w:b/></w:rPr><w:t>Hello &lt;script&gt;alert(1)&lt;/script&gt;</w:t></w:r></w:p>
              </w:body>
            </w:document>
            """.stripLeading();
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(docx.toFile()))) {
            zos.putNextEntry(new ZipEntry("word/document.xml"));
            zos.write(xml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        String html = new DocxPreviewConverter().convertToSafeHtml(docx, "sample.docx");
        assertThat(html).contains("<h1>Campus360 Report</h1>");
        assertThat(html).contains("<strong>Hello &lt;script&gt;alert(1)&lt;/script&gt;</strong>");
        assertThat(html).doesNotContain("<script>");
    }
}
