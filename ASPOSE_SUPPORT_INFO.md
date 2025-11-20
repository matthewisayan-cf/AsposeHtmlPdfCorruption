# For Aspose Support Team

## Issue Description

This reproducer demonstrates potential PDF corruption issues when performing repeated HTML to PDF conversions using Aspose.HTML for Java.

## Environment

- **Java Version**: JDK 17+
- **Aspose.HTML Version**: 25.10 (see `build.gradle`)
- **Aspose.PDF Version**: 24.1 (used for validation)
- **Build Tool**: Gradle 8.0+

## Observed Behavior

When repeatedly converting the same HTML content to PDF:
- Some iterations produce significantly smaller PDF files (< 1KB vs ~15KB)
- Text extraction from small PDFs returns empty or minimal content
- Issue appears intermittently and may be related to resource cleanup or threading

## Expected Behavior

Each conversion iteration should:
- Produce consistent PDF file sizes (within normal variance)
- Generate PDFs with complete, extractable text content
- Properly clean up resources after each conversion

## Reproduction Steps

1. **Place your Aspose license** (optional but recommended):
   ```bash
   # Place Aspose.Total.lic in project root
   # This removes trial limitations
   ```

2. **Build the project**:
   ```bash
   gradle clean shadowJar
   ```

3. **Run the reproducer** with multiple iterations:
   ```bash
   # Run with default sample.html, 10 iterations
   java -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar
   
   # Run with specific HTML file
   java -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar sample.html
   
   # Run with specific HTML file and 100 iterations
   java -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar sample.html 100
   ```

4. **Review results**:
   - Check `output_*/corruption_report_*.csv` for corrupted PDFs
   - Look for PDFs flagged with corruption reasons like:
     - "PDF size dramatically smaller than baseline"
     - "Text content dramatically shorter than baseline"
     - "Page count mismatch"
   - Compare file sizes of generated PDFs against baseline
   - Examine PDFs marked as "Corrupted: YES"

## Code Structure

### HtmlToPdfConverter.java

Simplified HTML to PDF converter that:
- Creates a new `Configuration` instance per conversion (avoiding shared state)
- Properly disposes `HTMLDocument` and `Configuration` in finally block
- Uses UTF-8 encoding consistently
- Sets US Letter page size (8.5 x 11 inches)

Key method: `htmlToPdf(String html, OutputStream out)`

### CorruptionReproducer.java

Runner that:
- Reads HTML file once
- Performs N iterations of conversion (single-threaded)
- Validates each PDF for corruption indicators:
  - File size < 1KB
  - No extractable text content
  - Text length < 50 characters
- Generates detailed CSV report

## Corruption Detection Logic

The tool uses intelligent baseline comparison:

```java
private PdfValidation validatePdf(byte[] pdfBytes) {
    // 1. Establish baseline from first successful PDF
    if (first_iteration && success) {
        baselinePdfSize = pdfBytes.length;
        baselineTextLength = extractedText.length();
        baselinePageCount = pageCount;
    }
    
    // 2. Compare subsequent PDFs against baseline
    if (baseline_exists) {
        // Flag if >50% smaller than baseline
        if (size < baseline * 0.5) → corrupted
        
        // Flag if >70% less text than baseline
        if (textLength < baseline * 0.3) → corrupted
        
        // Flag if page count doesn't match
        if (pageCount != baselinePageCount) → corrupted
    }
    
    // 3. Absolute checks for complete failures
    if (pdfBytes.length < 500 || no_text) → corrupted
}
```

This approach:
- Handles trial watermarks gracefully (they're consistent across iterations)
- Detects relative corruption (deviation from expected)
- Focuses on structural and rendering failures

## Key Questions for Aspose Support

1. **Resource Management**: Are we properly disposing of Aspose resources? Should we handle anything differently?

2. **Thread Safety**: Even though this is single-threaded, could there be internal threading issues in Aspose.HTML?

3. **Configuration**: Should we reuse `Configuration` objects across conversions, or create new ones each time (current approach)?

4. **Memory**: Could this be a memory pressure issue? Should we add explicit garbage collection between iterations?

5. **Known Issues**: Are there any known issues with repeated conversions in Aspose.HTML 25.10?

## Files to Review

- `src/main/java/com/example/HtmlToPdfConverter.java` - Conversion logic
- `src/main/java/com/example/CorruptionReproducer.java` - Test harness
- `sample.html` - Test input (can be replaced with any HTML)
- Output CSV reports showing corruption patterns

## Additional Notes

- No custom fonts or external resources are used
- No multi-threading is involved
- Each conversion uses a fresh `Configuration` instance
- Resources are explicitly disposed in finally blocks
- Issue occurs with various HTML inputs (not specific to sample.html)

## Contact

[Your contact information here]

---

**Thank you for your support in investigating this issue!**

