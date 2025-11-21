package com.example;

import com.aspose.pdf.Document;
import com.aspose.pdf.TextAbsorber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal reproducer for PDF corruption issues with repeated HTML to PDF conversions.
 * 
 * This tool:
 * 1. Reads an HTML file
 * 2. Converts it to PDF multiple times (configurable iterations)
 * 3. Validates each PDF for corruption
 * 4. Generates a CSV report with results
 * 
 * Usage:
 *   java -jar aspose-pdf-corruption-reproducer.jar [input-html-file] [iterations]
 * 
 * Arguments:
 *   input-html-file: Path to HTML file (default: sample.html)
 *   iterations: Number of conversion iterations (default: 10)
 * 
 * @author matthew.isayan
 */
public class CorruptionReproducer {
    private static final Logger LOGGER = LoggerFactory.getLogger(CorruptionReproducer.class);
    
    // Configurable fields with defaults
    private String inputHtmlPath = "form-html_2fbff3ac.html";
    private int iterations = 200;
    
    // Baseline metrics for comparison (set from first successful PDF)
    private Long baselinePdfSize = null;
    private Integer baselineTextLength = null;
    private Integer baselinePageCount = null;

    public static void main(String[] args) {
        LOGGER.info("=".repeat(80));
        LOGGER.info("Aspose PDF Corruption Reproducer");
        LOGGER.info("=".repeat(80));

        try {
            // Load Aspose licenses if available
            loadAsposeLicenses();
            
            CorruptionReproducer reproducer = new CorruptionReproducer();
            
            // Parse command line arguments to override defaults
            if (args.length > 0) {
                reproducer.inputHtmlPath = args[0];
            }
            if (args.length > 1) {
                try {
                    reproducer.iterations = Integer.parseInt(args[1]);
                    if (reproducer.iterations <= 0) {
                        LOGGER.error("Iterations must be positive, using default: 10");
                        reproducer.iterations = 10;
                    }
                } catch (NumberFormatException e) {
                    LOGGER.error("Invalid iterations argument '{}', using default: 10", args[1]);
                    reproducer.iterations = 10;
                }
            }
            
            reproducer.run();

            LOGGER.info("=".repeat(80));
            LOGGER.info("Reproducer completed successfully");
            LOGGER.info("=".repeat(80));

        } catch (Exception e) {
            LOGGER.error("Error running reproducer", e);
            System.exit(1);
        }
    }

    private void run() throws IOException {
        // Validate input file
        Path inputPath = Paths.get(inputHtmlPath);
        if (!Files.exists(inputPath)) {
            throw new IllegalArgumentException("Input HTML file does not exist: " + inputHtmlPath);
        }
        if (!Files.isRegularFile(inputPath)) {
            throw new IllegalArgumentException("Input path is not a file: " + inputHtmlPath);
        }

        LOGGER.info("Input HTML file: {}", inputPath.toAbsolutePath());

        // Determine output directory
        Path outputDir = getOutputDirectory();
        Files.createDirectories(outputDir);
        LOGGER.info("Output directory: {}", outputDir.toAbsolutePath());

        // Log number of iterations
        LOGGER.info("Running {} iterations", iterations);
        LOGGER.info("=".repeat(80));

        // Read HTML content once
        LOGGER.info("Reading HTML file...");
        String htmlContent = Files.readString(inputPath, StandardCharsets.UTF_8);
        LOGGER.info("HTML file read successfully. Size: {} bytes", htmlContent.length());
        LOGGER.info("=".repeat(80));

        // Run iterations
        List<IterationResult> results = new ArrayList<>();
        
        // Use batched isolated converter: reuses ClassLoader for batches of N conversions
        // Then creates a fresh ClassLoader for the next batch
        // Batch size of 25 means: fast for 24 conversions, one slow reset every 25
        BatchedIsolatedConverter converter = new BatchedIsolatedConverter(25);

        for (int i = 1; i <= iterations; i++) {
            LOGGER.info("");
            LOGGER.info("ITERATION {}/{}", i, iterations);
            LOGGER.info("-".repeat(80));

            long startTime = System.currentTimeMillis();
            IterationResult result = runIteration(i, htmlContent, outputDir, converter);
            long duration = System.currentTimeMillis() - startTime;
            result.durationMs = duration;

            results.add(result);

            LOGGER.info("Iteration {} completed in {} ms", i, duration);
            if (result.isCorrupted) {
                LOGGER.warn("⚠ CORRUPTION DETECTED: {}", result.corruptionReason);
            } else {
                LOGGER.info("✓ PDF appears valid");
                
                // Set baseline from first successful, non-corrupted PDF
                if (baselinePdfSize == null && result.success && !result.isCorrupted) {
                    baselinePdfSize = (long) result.pdfSize;
                    baselineTextLength = result.textLength;
                    baselinePageCount = result.pageCount;
                    LOGGER.info("📊 Baseline established: {} bytes, {} chars, {} pages", 
                            baselinePdfSize, baselineTextLength, baselinePageCount);
                }
            }
            LOGGER.info("-".repeat(80));

            // Small delay between iterations
            if (i < iterations) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        // Generate summary
        LOGGER.info("");
        LOGGER.info("=".repeat(80));
        LOGGER.info("SUMMARY");
        LOGGER.info("=".repeat(80));
        generateSummary(results);

        // Generate CSV report
        generateCsvReport(results, outputDir);
    }

    private IterationResult runIteration(int iterationNumber, String htmlContent, 
                                        Path outputDir, BatchedIsolatedConverter converter) {
        IterationResult result = new IterationResult(iterationNumber);

        try {
            // Convert HTML to PDF using batched isolated ClassLoaders
            LOGGER.info("Converting HTML to PDF...");
            byte[] pdfBytes = converter.htmlToPdfOutputStream(htmlContent).toByteArray();
            result.pdfSize = pdfBytes.length;
            LOGGER.info("PDF generated. Size: {} bytes", pdfBytes.length);

            // Save PDF
            String pdfFilename = String.format("iteration_%03d.pdf", iterationNumber);
            Path pdfPath = outputDir.resolve(pdfFilename);
            try (FileOutputStream fos = new FileOutputStream(pdfPath.toFile())) {
                fos.write(pdfBytes);
            }
            LOGGER.info("PDF saved: {}", pdfFilename);

            // Validate PDF for corruption
            PdfValidation validation = validatePdf(pdfBytes);
            result.isCorrupted = validation.isCorrupted;
            result.corruptionReason = validation.reason;
            result.textLength = validation.textLength;
            result.pageCount = validation.pageCount;
            result.success = true;

        } catch (Exception e) {
            LOGGER.error("Error in iteration {}", iterationNumber, e);
            result.success = false;
            result.errorMessage = e.getMessage();
        }

        return result;
    }

    private PdfValidation validatePdf(byte[] pdfBytes) {
        PdfValidation validation = new PdfValidation();
        List<String> issues = new ArrayList<>();

        // Check 1: File size validation
        final int MIN_ABSOLUTE_SIZE = 500; // Very low threshold - below this is definitely broken
        if (pdfBytes.length < MIN_ABSOLUTE_SIZE) {
            issues.add(String.format("Critically small file size (%d bytes)", pdfBytes.length));
        }

        // Check 2: Extract text and metadata to verify content was rendered
        try (ByteArrayInputStream pdfInputStream = new ByteArrayInputStream(pdfBytes)) {
            Document pdfDocument = new Document(pdfInputStream);
            
            validation.pageCount = pdfDocument.getPages().size();
            LOGGER.debug("PDF has {} page(s)", validation.pageCount);

            TextAbsorber textAbsorber = new TextAbsorber();
            pdfDocument.getPages().accept(textAbsorber);
            String extractedText = textAbsorber.getText();

            if (extractedText != null) {
                validation.textLength = extractedText.trim().length();
                LOGGER.debug("Extracted text length: {} characters", validation.textLength);
            }

            // Check if PDF is completely empty (no text at all)
            if (extractedText == null || extractedText.trim().isEmpty()) {
                issues.add("No text content extracted - complete rendering failure");
            }
            
            // If we have a baseline, compare against it
            if (baselinePdfSize != null) {
                // Check for significant size deviation (>50% smaller is suspicious)
                double sizeRatio = (double) pdfBytes.length / baselinePdfSize;
                if (sizeRatio < 0.5) {
                    issues.add(String.format("PDF size dramatically smaller than baseline (%.1f%% of expected)", 
                            sizeRatio * 100));
                }
                
                // Check for significant text length deviation (>70% smaller is suspicious)
                if (baselineTextLength != null && validation.textLength > 0) {
                    double textRatio = (double) validation.textLength / baselineTextLength;
                    if (textRatio < 0.3) {
                        issues.add(String.format("Text content dramatically shorter than baseline (%.1f%% of expected)", 
                                textRatio * 100));
                    }
                }
                
                // Check page count consistency
                if (baselinePageCount != null && validation.pageCount != baselinePageCount) {
                    issues.add(String.format("Page count mismatch: expected %d, got %d", 
                            baselinePageCount, validation.pageCount));
                }
            }

            pdfDocument.close();

        } catch (Exception e) {
            issues.add("Failed to read PDF structure: " + e.getMessage());
            LOGGER.error("Error validating PDF", e);
        }

        if (!issues.isEmpty()) {
            validation.isCorrupted = true;
            validation.reason = String.join("; ", issues);
        }

        return validation;
    }
    
    /**
     * Load Aspose licenses from common locations.
     * Supports both combined license (Aspose.Total.Java.lic) and separate licenses.
     */
    private static void loadAsposeLicenses() {
        // Try common license locations
        String[] licensePaths = {
            "Aspose.Total.lic",
        };
        
        boolean htmlLicenseLoaded = false;
        boolean pdfLicenseLoaded = false;
        
        for (String licensePath : licensePaths) {
            Path path = Paths.get(licensePath);
            if (Files.exists(path)) {
                try {
                    com.aspose.html.License htmlLicense = new com.aspose.html.License();
                    htmlLicense.setLicense(licensePath);
                    htmlLicenseLoaded = true;
                    LOGGER.info("✓ Aspose.HTML license loaded from: {}", licensePath);

                    com.aspose.pdf.License pdfLicense = new com.aspose.pdf.License();
                    pdfLicense.setLicense(licensePath);
                    pdfLicenseLoaded = true;
                    LOGGER.info("✓ Aspose.PDF license loaded from: {}", licensePath);

                    break; // Total license covers both, no need to continue
                } catch (Exception e) {
                    LOGGER.warn("Failed to load license from {}: {}", licensePath, e.getMessage());
                }
            }
        }
        
        if (!htmlLicenseLoaded) {
            LOGGER.warn("⚠ No Aspose.HTML license found - trial limitations will apply");
            LOGGER.info("Place license file as 'Aspose.Total.Java.lic' in project root");
        }
        
        if (!pdfLicenseLoaded) {
            LOGGER.warn("⚠ No Aspose.PDF license found - trial limitations will apply");
        }
    }

    private Path getOutputDirectory() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        return Paths.get("output_" + timestamp);
    }

    private void generateSummary(List<IterationResult> results) {
        int totalSuccess = 0;
        int totalCorrupted = 0;
        int totalErrors = 0;
        long totalDuration = 0;

        for (IterationResult result : results) {
            if (result.success) {
                totalSuccess++;
                if (result.isCorrupted) {
                    totalCorrupted++;
                }
            } else {
                totalErrors++;
            }
            totalDuration += result.durationMs;
        }

        LOGGER.info("Total iterations: {}", results.size());
        LOGGER.info("Successful conversions: {}", totalSuccess);
        LOGGER.info("Failed conversions: {}", totalErrors);
        LOGGER.info("Corrupted PDFs detected: {}", totalCorrupted);
        LOGGER.info("Total time: {} ms", totalDuration);
        LOGGER.info("Average time per iteration: {} ms", totalDuration / results.size());
        LOGGER.info("=".repeat(80));
    }

    private void generateCsvReport(List<IterationResult> results, Path outputDir) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path csvPath = outputDir.resolve("corruption_report_" + timestamp + ".csv");

        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(csvPath))) {
            // Write header
            writer.println("Iteration,Timestamp,Success,PDF Size (bytes),Page Count,Text Length (chars),Corrupted,Corruption Reason,Duration (ms),Error Message");

            // Write each iteration
            for (IterationResult result : results) {
                writer.printf("%d,%s,%s,%d,%d,%d,%s,\"%s\",%d,\"%s\"%n",
                        result.iterationNumber,
                        result.timestamp,
                        result.success ? "YES" : "NO",
                        result.pdfSize,
                        result.pageCount,
                        result.textLength,
                        result.isCorrupted ? "YES" : "NO",
                        escapeForCsv(result.corruptionReason),
                        result.durationMs,
                        escapeForCsv(result.errorMessage));
            }

            LOGGER.info("CSV report generated: {}", csvPath.getFileName());

        } catch (IOException e) {
            LOGGER.error("Failed to generate CSV report", e);
        }
    }

    private String escapeForCsv(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\"", "\"\"");
    }

    /**
     * Holds results from a single iteration.
     */
    private static class IterationResult {
        final int iterationNumber;
        final String timestamp;
        boolean success = false;
        int pdfSize = 0;
        int pageCount = 0;
        int textLength = 0;
        boolean isCorrupted = false;
        String corruptionReason = null;
        long durationMs = 0;
        String errorMessage = null;

        IterationResult(int iterationNumber) {
            this.iterationNumber = iterationNumber;
            this.timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
    }

    /**
     * Holds PDF validation results.
     */
    private static class PdfValidation {
        boolean isCorrupted = false;
        String reason = null;
        int pageCount = 0;
        int textLength = 0;
    }
}

