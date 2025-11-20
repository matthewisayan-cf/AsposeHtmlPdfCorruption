package com.example;

import com.aspose.html.Configuration;
import com.aspose.html.HTMLDocument;
import com.aspose.html.converters.Converter;
import com.aspose.html.drawing.Page;
import com.aspose.html.drawing.Size;
import com.aspose.html.drawing.Unit;
import com.aspose.html.saving.PdfSaveOptions;
import com.aspose.html.services.IUserAgentService;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Simplified HTML to PDF converter using Aspose.HTML.
 * This is a minimal version without internal dependencies for reproducing issues.
 */
public class HtmlToPdfConverter {
    private static final Logger LOGGER = LoggerFactory.getLogger(HtmlToPdfConverter.class);

    /**
     * Converts HTML string to PDF and writes to the provided OutputStream.
     *
     * @param html HTML content to convert
     * @param out  OutputStream to write PDF bytes to
     * @throws Exception if conversion fails
     */
    public void htmlToPdf(String html, OutputStream out) throws Exception {
        Configuration configuration = null;
        HTMLDocument document = null;

        try {
            LOGGER.debug("Starting HTML to PDF conversion (HTML length: {} bytes)", html.length());

            // Extract title using Jsoup (don't re-serialize HTML)
            Document jsoupDoc = Jsoup.parse(html);
            String title = jsoupDoc.title().isEmpty() ? "Untitled Document" : jsoupDoc.title();
            LOGGER.debug("Document title: {}", title);

            // Create new Configuration for each conversion
            configuration = new Configuration();

            // Configure User Agent service
            IUserAgentService userAgentService = configuration.getService(IUserAgentService.class);
            if (userAgentService != null) {
                userAgentService.setCharSet(StandardCharsets.UTF_8.name());
                LOGGER.debug("User Agent service configured with UTF-8");
            }

            // Create HTML document (using empty string as base URL)
            document = new HTMLDocument(html, "", configuration);

            // Configure PDF save options
            PdfSaveOptions saveOptions = new PdfSaveOptions();

            // Set US Letter page size (8.5 x 11 inches)
            Size usPageLetterSize = new Size(Unit.fromInches(8.5), Unit.fromInches(11));
            saveOptions.getPageSetup().setAnyPage(new Page(usPageLetterSize));

            // Set document title
            saveOptions.getDocumentInfo().setTitle(title);

            // Convert HTML to PDF
            Converter.convertHTML(document, saveOptions, out);

            LOGGER.debug("HTML to PDF conversion completed successfully");

        } catch (Exception ex) {
            LOGGER.error("Failed to convert HTML to PDF", ex);
            throw new Exception("Failed to convert HTML to PDF using Aspose HTML", ex);
        } finally {
            // Clean up resources in reverse order of creation
            if (document != null) {
                try {
                    document.dispose();
                    LOGGER.debug("HTMLDocument disposed");
                } catch (Exception e) {
                    LOGGER.warn("Error disposing HTMLDocument", e);
                }
            }
            if (configuration != null) {
                try {
                    configuration.dispose();
                    LOGGER.debug("Configuration disposed");
                } catch (Exception e) {
                    LOGGER.warn("Error disposing Configuration", e);
                }
            }
        }
    }

    /**
     * Converts HTML string to PDF and returns as ByteArrayOutputStream.
     *
     * @param html HTML content to convert
     * @return ByteArrayOutputStream containing PDF bytes
     * @throws Exception if conversion fails
     */
    public ByteArrayOutputStream htmlToPdfOutputStream(String html) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        htmlToPdf(html, out);
        return out;
    }
}

